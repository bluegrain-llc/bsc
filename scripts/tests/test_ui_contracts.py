"""UI contract graph regressions in isolated Markdown/Git fixtures; no bank access."""
import importlib.util
import errno
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

SPEC = importlib.util.spec_from_file_location(
    "ui_feature_specs", Path(__file__).resolve().parents[1] / "check-feature-specs.py")
CHECKER = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(CHECKER)


def anchor(identifier):
    return f'<a id="{identifier}"></a>{identifier}'


def table(columns, rows):
    return '\n'.join(['| ' + ' | '.join(columns) + ' |',
                      '| ' + ' | '.join(['---'] * len(columns)) + ' |'] +
                     ['| ' + ' | '.join(row) + ' |' for row in rows]) + '\n'


def marked(identifier):
    return f'<!-- ui-diagram:{identifier}:start -->\n<!-- ui-diagram:{identifier}:end -->\n'


class UIContractsTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.docs = self.root / 'feature-specs'
        self.ui = self.docs / 'ui'
        self.ui.mkdir(parents=True)
        self.glossary = self.ui / 'glossary.md'
        self.layout = self.ui / 'layouts.md'
        self.flow = self.docs / 'journey.md'
        self.glossary.write_text('# Glossary\n\n' + table(CHECKER.GLOSSARY_COLUMNS, [
            [anchor(key), name, category, definition] for key, name, category, definition in [
                ('page', 'Transfer "A" <B> & [C]', 'page', 'Test page.'),
                ('account', 'Account', 'concept', 'A bank-owned identity.'),
                ('picker', 'Account picker', 'widget', 'Reusable selection control.'),
                ('container', 'Container', 'widget', 'Ordered contents.'),
                ('choose', 'Choose account', 'action', 'Select a current result.'),
                ('arrived', 'Bank replied', 'event', 'Current response arrived.'),
                ('draft', 'Draft', 'state', 'Entering a transfer.'),
                ('error', 'Retryable error', 'state', 'Read failed; no write sent.'),
                ('boundary', 'Other journey', 'state', 'Explicit pilot boundary.'),
            ]]))
        self.layout.write_text('# Layouts\n\n## form\n\n' + table(CHECKER.LAYOUT_COLUMNS, [
            [anchor('form-root'), '—', self.ref('page'), self.ref('container'), '—', self.ref('page'), 'always'],
            [anchor('source'), 'form-root', self.ref('account'), self.ref('picker'), self.ref('choose'), self.ref('account'), 'always'],
            [anchor('destination'), 'form-root', self.ref('account'), self.ref('picker'), self.ref('choose'), self.ref('account'), self.ref('draft')],
        ]) + '\n' + marked('form'))
        self.flow.write_text('# Journey\n\n## Behavior\n\nCurrent behavior.\n\n## User Flows\n\n### enter\n\n' +
            table(CHECKER.STATE_COLUMNS, [
                [anchor('editing'), self.ref('draft', True), '[Form](ui/layouts.md#form)'],
                [anchor('failed'), self.ref('error', True), '[Form](ui/layouts.md#form)'],
                [anchor('external'), self.ref('boundary', True) + '; [Other](other.md#behavior)', '—'],
            ]) + '\n' + table(CHECKER.TRANSITION_COLUMNS, [
                ['editing', self.ref('choose', True), '[Source](ui/layouts.md#source)', self.ref('account', True), '[Retry](#failed)'],
                ['failed', self.ref('choose', True), '[Source](ui/layouts.md#source)', self.ref('account', True), '[Draft](#editing)'],
                ['editing', self.ref('choose', True), '[Destination](ui/layouts.md#destination)', self.ref('account', True), '[Authorize](other.md#authorize)'],
                ['editing', self.ref('arrived', True), '—', self.ref('boundary', True), '[Boundary](#external)'],
            ]) + '\n' + marked('enter'))
        (self.docs / 'other.md').write_text('# Other\n\n## Behavior\n\nSeparate boundary.\n\n## User Flows\n\n### authorize\n\n' +
            table(CHECKER.STATE_COLUMNS, [[anchor('checking'), self.ref('draft', True), '[Form](ui/layouts.md#form)']]) + '\n' +
            table(CHECKER.TRANSITION_COLUMNS, [['checking', self.ref('arrived', True), '—', self.ref('account', True), '[Draft](journey.md#editing)']]) + '\n' + marked('authorize'))
        self.assertEqual([], self.check(write=True)[0])

    def ref(self, identifier, flow=False):
        return f'[{identifier}]({"ui/" if flow else ""}glossary.md#{identifier})'

    def check(self, write=False):
        return CHECKER.validate_ui(self.root, write)

    def errors(self):
        return '\n'.join(self.check()[0])

    def replace(self, file, old, new):
        self.assertIn(old, file.read_text())
        file.write_text(file.read_text().replace(old, new, 1))

    def test_connected_shared_widget_conditional_retry_and_boundary(self):
        errors, report = self.check()
        self.assertEqual([], errors)
        self.assertEqual(2, report['flows'])
        self.assertEqual(1, report['layouts'])
        self.assertEqual(['journey', 'other'], report['modeled'])
        self.assertEqual([], report['unmigrated'])
        self.assertEqual(4, report['states'])

    def test_reference_links_resolve_in_cells_and_enforce_dependencies_and_anchors(self):
        self.replace(self.layout, self.ref('account'), '[Account][Bank identity]')
        with self.layout.open('a') as file:
            file.write('\n[bank identity]:\n  glossary.md#account "Account identity"\n'
                       '[bank identity]: missing.md\n')
        self.assertEqual([], self.check(write=True)[0])
        self.assertEqual([], self.check()[0])
        for use in ['[Flow][target]', '[target][]', '[target]']:
            with self.subTest(use=use):
                original = self.layout.read_text()
                self.layout.write_text(original + '\n' + use + '\n[target]: ../journey.md#absent\n')
                errors = self.errors()
                self.assertIn('broken anchor ../journey.md#absent', errors)
                self.assertIn('layouts may reference only glossary', errors)
                self.layout.write_text(original)
        with self.glossary.open('a') as file:
            file.write('\n[Layout][target]\n[target]: layouts.md#form\n')
        self.assertIn('glossary may reference only glossary', self.errors())

    def test_reference_images_and_literal_references_cannot_supply_semantics(self):
        with self.layout.open('a') as file:
            file.write('\n[target]: glossary.md#picker\n')
        original = self.layout.read_text()
        for use in ['![Picker][target]', '![target][]', '![target]', '`[target]`', '\\[target]']:
            with self.subTest(use=use):
                self.layout.write_text(original.replace(self.ref('picker'), use, 1))
                self.assertIn('semantic cell needs glossary reference', self.errors())

    def test_escaped_pipes_and_optional_link_titles_are_supported_in_tables(self):
        self.replace(self.layout, self.ref('account') + ' | always',
                     self.ref('account') + ' \\| visible label `literal \\| [hidden](missing.md)` | always')
        self.replace(self.layout, self.ref('picker'), '[Picker](glossary.md#picker "Control title")')
        self.replace(self.flow, '[Source](ui/layouts.md#source)', '[Source](<ui/layouts.md#source> \'Source title\')')
        self.replace(self.flow, '[Destination](ui/layouts.md#destination)', '[Destination](ui/layouts.md#destination (Picker title))')
        before = self.layout.read_text().split('<!-- ui-diagram:', 1)[0]
        self.assertEqual([], self.check(write=True)[0])
        self.assertEqual(before, self.layout.read_text().split('<!-- ui-diagram:', 1)[0])
        self.assertEqual([], self.check()[0])

    def test_literal_headings_do_not_declare_layouts_or_flows(self):
        for file, heading, literal in [(self.layout, '## form', '## example'),
                                       (self.flow, '### enter', '### example')]:
            self.replace(file, heading, '```text\n' + literal + '\n```\n\n'
                         '<!--\n' + literal + '\n-->\n\n' + heading)
        before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        errors, report = self.check(write=True)
        self.assertEqual([], errors)
        self.assertEqual(1, report['layouts'])
        self.assertEqual(2, report['flows'])
        self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_generated_reference_table_cannot_swallow_contiguous_maintained_rows(self):
        originals = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        for file, key, prefix in [(self.layout, 'form', '| ' + anchor('destination')),
                                  (self.flow, 'enter', '| ' + anchor('external')),
                                  (self.flow, 'enter', '| failed |')]:
            for width in [2, None]:
                with self.subTest(prefix=prefix, width=width):
                    for path, source in originals.items():
                        path.write_bytes(source)
                    original = file.read_text()
                    row = next(line for line in original.splitlines() if line.startswith(prefix))
                    moved = row if width is None else '| ' + ' | '.join(row.strip('|').split('|')[:width]) + ' |'
                    content = original.replace(row + '\n', '', 1)
                    file.write_text(content.replace(f'<!-- ui-diagram:{key}:end -->',
                                                    moved + f'\n<!-- ui-diagram:{key}:end -->'))
                    before = {p: p.read_bytes() for p in originals}
                    self.assertIn('invalid generated reference row', '\n'.join(self.check(write=True)[0]))
                    self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_regeneration_changes_only_the_owning_block_after_identical_literal(self):
        originals = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        for file, key, heading in [(self.layout, 'form', '## form'), (self.flow, 'enter', '### enter')]:
            for full_block in [False, True]:
                with self.subTest(file=file.name, full_block=full_block):
                    for path, source in originals.items():
                        path.write_bytes(source)
                    source = file.read_text()
                    block = CHECKER.GENERATED.search(source).group() if full_block else marked(key).rstrip()
                    source = CHECKER.GENERATED.sub(lambda match: block, source)
                    literal = '````html\n' + block + '\n````\n\n'
                    file.write_text(source.replace(heading, literal + heading + '\n\n' + literal, 1))
                    self.replace(self.glossary, 'Choose account', 'Select account')
                    self.assertEqual([], self.check(write=True)[0])
                    self.assertEqual(2, file.read_text().count(literal))
                    self.assertEqual([], self.check()[0])

    def test_heading_fragments_use_displayed_text_and_remove_closing_hashes(self):
        schema = self.ui / 'README.md'
        schema.write_text('# Schema\n\n## Foo ##\n\n## [Foo](glossary.md#account) bar\n')
        with self.flow.open('a') as file:
            file.write('\n[First](ui/README.md#foo) [Second](ui/README.md#foo-bar)\n')
        self.assertEqual([], self.check()[0])
        self.replace(self.flow, '#foo-bar)', '#fooglossarymdaccount-bar)')
        self.assertIn('broken anchor', self.errors())

    def test_read_only_staleness_and_deterministic_regeneration(self):
        self.replace(self.glossary, 'Choose account', 'Select account')
        before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        self.assertIn('stale diagram', self.errors())
        self.assertEqual(before, {p: p.read_bytes() for p in before})
        self.assertEqual([], self.check(write=True)[0])
        generated = {p: p.read_bytes() for p in before}
        self.assertNotEqual(before, generated)
        self.assertEqual([], self.check(write=True)[0])
        self.assertEqual(generated, {p: p.read_bytes() for p in before})
        self.assertIn('Select account', self.flow.read_text())

    def test_label_escaping_and_labels_derive_from_glossary(self):
        content = self.layout.read_text()
        self.assertIn('Transfer #34;A#34; #60;B#62; #38; #91;C#93;', content)
        self.assertIn('| n1 | [source](#source)', content)
        self.assertEqual('a#124;b#92;c#10;d', CHECKER.mermaid_label('a|b\\c\nd'))

    def test_missing_definition_and_invalid_category(self):
        self.replace(self.glossary, 'id="account"', 'id="absent"')
        self.assertIn('undefined term account', self.errors())
        self.replace(self.glossary, '| widget |', '| unknown-category |')
        self.assertIn('invalid glossary category', self.errors())

    def test_duplicate_ids_and_broken_fragments(self):
        self.replace(self.layout, anchor('destination'), anchor('source'))
        self.assertIn('duplicate ID source', self.errors())
        self.replace(self.flow, 'other.md#authorize', 'other.md#absent')
        self.assertIn('broken anchor', self.errors())

    def test_invalid_parents_and_containment_cycle(self):
        self.replace(self.layout, f'{anchor("source")} | form-root', f'{anchor("source")} | absent')
        self.assertIn('invalid layout parent', self.errors())
        self.replace(self.layout, f'{anchor("source")} | absent', f'{anchor("source")} | destination')
        self.replace(self.layout, f'{anchor("destination")} | form-root', f'{anchor("destination")} | source')
        self.assertIn('containment cycle', self.errors())

    def test_control_must_resolve_in_current_layout(self):
        self.replace(self.flow, '[Source](ui/layouts.md#source)', '[Missing](ui/layouts.md#missing)')
        self.assertIn('unresolved control', self.errors())

    def test_control_must_declare_action_and_be_visible(self):
        self.replace(self.flow, '| failed | ' + self.ref('choose', True) + ' | [Source](ui/layouts.md#source)',
                     '| failed | ' + self.ref('choose', True) + ' | [Destination](ui/layouts.md#destination)')
        self.assertIn('not visible in this state', self.errors())
        self.replace(self.layout, '| ' + self.ref('choose') + ' |', '| — |')
        self.assertIn('is not an action', self.errors())

    def test_invalid_transition_source_destination_and_missing_action_element(self):
        self.replace(self.flow, '| editing | ' + self.ref('choose', True), '| absent | ' + self.ref('choose', True))
        self.assertIn('invalid transition source', self.errors())
        self.replace(self.flow, '[Draft](#editing)', '[Not state](#behavior)')
        self.assertIn('invalid transition destination', self.errors())
        self.replace(self.flow, '[Destination](ui/layouts.md#destination)', '—')
        self.assertIn('action requires a layout control', self.errors())

    def test_reversed_dependencies_and_layout_navigation(self):
        with self.glossary.open('a') as file:
            file.write('\n[Layout](layouts.md#form)\n')
        with self.layout.open('a') as file:
            file.write('\n[Flow](../journey.md#enter)\n[Other layout](#form)\n')
        errors = self.errors()
        self.assertIn('glossary may reference only glossary', errors)
        self.assertIn('layouts may reference only glossary', errors)
        self.assertIn('layout navigation is not allowed', errors)

    def test_only_flow_sections_reference_layouts(self):
        self.replace(self.flow, 'Current behavior.', '[Form](ui/layouts.md#form)')
        self.assertIn('only User Flows may reference layouts', self.errors())

    def test_no_layout_boundary_requires_behavior_spec(self):
        self.replace(self.flow, '[Other](other.md#behavior)', '[Other](other.md#authorize)')
        self.assertIn('boundary needs one existing behavior spec link', self.errors())

    def test_semantic_cells_require_correct_glossary_categories(self):
        self.replace(self.layout, self.ref('picker'), self.ref('account'))
        self.assertIn('must reference category widget', self.errors())
        self.replace(self.flow, '| ' + self.ref('account', True) + ' |', '| Unlinked outcome |')
        self.assertIn('semantic cell needs glossary reference', self.errors())

    def test_bad_markers_and_invalid_graph_never_write(self):
        self.replace(self.glossary, 'Choose account', 'Changed name')
        self.replace(self.flow, 'ui-diagram:enter:end', 'ui-diagram:other:end')
        before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        errors = '\n'.join(self.check(write=True)[0])
        self.assertIn('malformed generated diagram markers', errors)
        self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_marker_must_stay_in_its_declaring_section(self):
        block = CHECKER.GENERATED.search(self.flow.read_text()).group()
        self.flow.write_text(self.flow.read_text().replace(block, '').replace('## Behavior', block + '\n\n## Behavior'))
        self.assertIn('needs one marked generated diagram section', self.errors())

    def test_generated_range_cannot_enclose_maintained_tables_or_rows(self):
        originals = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        for file, key, prefix in [
            (self.layout, 'form', '| Element |'),
            (self.layout, 'form', '| ' + anchor('source')),
            (self.flow, 'enter', '| State |'),
            (self.flow, 'enter', '| From |'),
        ]:
            with self.subTest(prefix=prefix):
                for path, source in originals.items():
                    path.write_bytes(source)
                original = file.read_text()
                marker = f'<!-- ui-diagram:{key}:start -->\n'
                content = original.replace(marker, '', 1)
                file.write_text(content.replace(prefix, marker + prefix, 1))
                before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
                self.assertIn('encloses maintained table rows', self.errors())
                self.assertIn('encloses maintained table rows', '\n'.join(self.check(write=True)[0]))
                self.assertEqual(before, {p: p.read_bytes() for p in before})
                file.write_text(original)

    def test_unowned_transition_rows_and_tables_before_first_flow_never_disappear(self):
        original = self.flow.read_text()
        row = next(line for line in original.splitlines() if line.startswith('| failed |'))
        for source in ['failed', 'absent']:
            for whole_table in [False, True]:
                with self.subTest(source=source, whole_table=whole_table):
                    moved = row.replace('| failed |', '| ' + source + ' |', 1)
                    if whole_table:
                        moved = table(CHECKER.TRANSITION_COLUMNS, [moved.strip('|').split('|')])
                    content = original.replace(row + '\n', '', 1)
                    self.flow.write_text(content.replace('### enter', moved + '\n\n### enter', 1))
                    before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
                    self.assertIn('before flow heading: orphan unowned row', self.errors())
                    errors, report = self.check(write=True)
                    self.assertIn('before flow heading: orphan unowned row', '\n'.join(errors))
                    self.assertEqual(4, report['states'])
                    self.assertEqual(before, {p: p.read_bytes() for p in before})
                    self.assertEqual(4, CHECKER.GENERATED.search(self.flow.read_text()).group().count(' -->|'))

    def test_unowned_layout_and_state_rows_include_malformed_or_missing_headings(self):
        originals = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        for file, heading, columns, prefix in [
            (self.layout, '## form', CHECKER.LAYOUT_COLUMNS, '| ' + anchor('destination')),
            (self.flow, '### enter', CHECKER.STATE_COLUMNS, '| ' + anchor('external')),
        ]:
            for keep_heading in [False, True]:
                for width in [1, len(columns), len(columns) + 1]:
                    with self.subTest(file=file.name, keep_heading=keep_heading, width=width):
                        for path, source in originals.items():
                            path.write_bytes(source)
                        original = file.read_text()
                        row = next(line for line in original.splitlines() if line.startswith(prefix))
                        values = [value.strip() for value in row.strip('|').split('|')]
                        if file == self.layout:
                            values[1] = 'invalid-parent'
                        values = values[:width] + ['extra'] * max(0, width - len(values))
                        moved = table(columns, [values])
                        content = original.replace(row + '\n', '', 1)
                        file.write_text(content.replace(heading, moved + ('\n' + heading if keep_heading else ''), 1))
                        before = {p: p.read_bytes() for p in originals}
                        self.assertIn('orphan unowned row', self.errors())
                        self.assertIn('orphan unowned row', '\n'.join(self.check(write=True)[0]))
                        self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_introductory_prose_and_literal_tables_do_not_declare_unowned_source(self):
        for file, heading in [(self.layout, '## form'), (self.flow, '### enter')]:
            self.replace(file, heading, 'Explanatory introduction.\n\n'
                         '```text\n| not | maintained | source |\n```\n\n'
                         '    | indented | literal |\n\n'
                         '<!--\n| hidden | table |\n-->\n\n' + heading)
        before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        self.assertEqual([], self.check()[0])
        self.assertEqual([], self.check(write=True)[0])
        self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_generated_range_preserves_malformed_source_regardless_of_width(self):
        originals = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        for file, key, prefix in [
            (self.layout, 'form', '| ' + anchor('destination')),
            (self.flow, 'enter', '| ' + anchor('external')),
            (self.flow, 'enter', '| failed |'),
        ]:
            for width in [1, 2, 6, 8, 10]:
                with self.subTest(prefix=prefix, width=width):
                    for path, source in originals.items():
                        path.write_bytes(source)
                    original = file.read_text()
                    row = next(line for line in original.splitlines() if line.startswith(prefix))
                    values = [value.strip() for value in row.strip('|').split('|')]
                    if prefix == '| failed |':
                        values[0] = 'absent'
                    elif file == self.layout:
                        values[1] = 'invalid-parent'
                    values = values[:width] + ['extra'] * max(0, width - len(values))
                    marker = f'<!-- ui-diagram:{key}:start -->\n'
                    content = original.replace(marker, '', 1)
                    file.write_text(content.replace(row, marker + '| ' + ' | '.join(values) + ' |', 1))
                    before = {p: p.read_bytes() for p in originals}
                    self.assertIn('encloses maintained table rows', self.errors())
                    self.assertIn('encloses maintained table rows', '\n'.join(self.check(write=True)[0]))
                    self.assertEqual(before, {p: p.read_bytes() for p in before})
                    self.assertEqual(4, CHECKER.GENERATED.search(self.flow.read_text()).group().count(' -->|'))

    def test_generated_reference_rows_and_literal_neighbors_regenerate_by_ownership(self):
        before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        self.replace(self.flow, '<!-- ui-diagram:enter:start -->',
                     '<!-- ui-diagram:enter:start -->\n'
                     '```text\n| one | two | three | four | five | six |\n```\n\n'
                     '    | one | two | three | four | five | six |\n\n'
                     '<!--\n| one | two | three | four | five | six |\n-->')
        # Stale generated references remain regenerable when they retain the
        # generated table schema; arbitrary maintained rows are not owned here.
        self.replace(self.flow, '| n0 | [editing](#editing)',
                     '| n99 | [removed](#removed)')
        self.assertEqual([], self.check(write=True)[0])
        self.assertEqual(before, {p: p.read_bytes() for p in before})
        self.assertEqual([], self.check()[0])

    def test_legacy_unmigrated_feature_is_reported_separately(self):
        (self.docs / 'legacy.md').write_text('# Legacy\n\n## Behavior\n\nUnmigrated.\n')
        errors, report = self.check()
        self.assertEqual([], errors)
        self.assertEqual(['legacy'], report['unmigrated'])

    def test_impact_report_handles_changed_and_renamed_files_using_old_mapping(self):
        def git(*args):
            return subprocess.run(['git', '-C', str(self.root), *args], check=True,
                                  capture_output=True, text=True).stdout.strip()
        source = self.root / 'app/src/main/Old.kt'
        source.parent.mkdir(parents=True)
        source.write_text('Original implementation\n' * 10)
        test = self.root / 'app/src/test/Test.kt'
        test.parent.mkdir(parents=True)
        test.write_text('@Test fun example() {}\n')
        with self.flow.open('a') as file:
            file.write('\n## Entry Points\n\n- [Old](../app/src/main/Old.kt)\n\n## Test Places\n\n- Works: app/src/test/Test.kt:example\n')
        git('init', '-q'); git('add', '.')
        git('-c', 'user.name=Fixture', '-c', 'user.email=fixture@example.invalid', 'commit', '-qm', 'fixture')
        base = git('rev-parse', 'HEAD')
        git('mv', 'app/src/main/Old.kt', 'app/src/main/New.kt')
        self.replace(self.flow, '../app/src/main/Old.kt', '../app/src/main/New.kt')
        test.write_text(test.read_text() + '// Changed test\n')
        unmapped = self.root / 'app/src/main/Unmapped.kt'
        unmapped.write_text('New implementation\n')
        report = CHECKER.impact_report(self.root, base)
        for name in ['app/src/main/Old.kt', 'app/src/main/New.kt', 'app/src/test/Test.kt']:
            self.assertEqual(['journey'], report['affected_contracts'][name])
        self.assertEqual(['app/src/main/Unmapped.kt'], report['unmapped_implementation_files'])
        self.assertEqual(base, report['base'])
        with self.assertRaises(subprocess.CalledProcessError):
            CHECKER.impact_report(self.root, '--bad-option')

    def test_blank_line_cannot_hide_transition_rows(self):
        self.replace(self.flow, '| failed | ' + self.ref('choose', True), '\n| failed | ' + self.ref('choose', True))
        self.assertIn('orphan From row', self.errors())

    def test_indented_maintained_tables_keep_all_rows_and_graph_edges(self):
        originals = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        for indent in [' ', '  ', '   ']:
            with self.subTest(indent=indent):
                for path, source in originals.items():
                    text = source.decode()
                    # Leave generated references alone; indent every maintained
                    # schema, including headers/separators and explicit IDs.
                    maintained = CHECKER.GENERATED.sub('', text)
                    for line in maintained.splitlines():
                        if line.startswith('|'):
                            text = text.replace(line + '\n', indent + line + '\n', 1)
                    path.write_text(text)
                self.replace(self.flow, '[Source](ui/layouts.md#source)', '[`Source`](ui/layouts.md#source)')
                before = {p: p.read_bytes() for p in originals}
                self.assertEqual([], self.check()[0])
                self.assertEqual([], self.check(write=True)[0])
                self.assertEqual(before, {p: p.read_bytes() for p in before})
                self.assertEqual(4, CHECKER.GENERATED.search(self.flow.read_text()).group().count(' -->|'))

    def test_indented_invalid_transition_source_fails_without_writing(self):
        original = self.flow.read_text()
        for indent in [' ', '  ', '   ']:
            with self.subTest(indent=indent):
                self.flow.write_text(original.replace('| failed |', indent + '| absent |', 1))
                before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
                self.assertIn('invalid transition source absent', self.errors())
                self.assertIn('invalid transition source absent', '\n'.join(self.check(write=True)[0]))
                self.assertEqual(before, {p: p.read_bytes() for p in before})
                self.assertEqual(4, CHECKER.GENERATED.search(self.flow.read_text()).group().count(' -->|'))

    def test_generated_range_cannot_remove_indented_maintained_rows(self):
        original = self.flow.read_text()
        for indent in [' ', '   ']:
            for source in ['failed', 'absent']:
                with self.subTest(indent=indent, source=source):
                    marker = '<!-- ui-diagram:enter:start -->\n'
                    content = original.replace(marker, '', 1)
                    self.flow.write_text(content.replace('| failed |', marker + indent + '| ' + source + ' |', 1))
                    before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
                    self.assertIn('encloses maintained table rows', self.errors())
                    self.assertIn('encloses maintained table rows', '\n'.join(self.check(write=True)[0]))
                    self.assertEqual(before, {p: p.read_bytes() for p in before})
                    self.assertEqual(4, CHECKER.GENERATED.search(self.flow.read_text()).group().count(' -->|'))

    def test_literal_rows_inside_generated_code_do_not_block_regeneration(self):
        before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        self.replace(self.flow, '<!-- ui-diagram:enter:start -->',
                     '<!-- ui-diagram:enter:start -->\n```text\n | literal | row | in | code | only |\n```')
        self.assertEqual([], self.check(write=True)[0])
        self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_orphan_transition_rows_do_not_depend_on_delimiter_spacing(self):
        original = self.flow.read_text()
        for prefix in ['|absent |', '| absent |', '|  absent |', ' |absent |', '   | absent |']:
            with self.subTest(prefix=prefix):
                self.flow.write_text(original.replace('| failed |', '\n' + prefix, 1))
                before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
                self.assertIn('orphan From row', self.errors())
                self.assertIn('orphan From row', '\n'.join(self.check(write=True)[0]))
                self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_nonblank_interruptions_cannot_hide_transition_rows(self):
        original = self.flow.read_text()
        for interruption in ['Source responses vary.', '<!-- explanation -->']:
            with self.subTest(interruption=interruption):
                self.flow.write_text(original.replace('| failed |', interruption + '\n| absent |', 1))
                before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
                self.assertIn('orphan From row', self.errors())
                self.assertIn('orphan From row', '\n'.join(self.check(write=True)[0]))
                self.assertEqual(before, {p: p.read_bytes() for p in before})
                self.assertEqual(4, CHECKER.GENERATED.search(self.flow.read_text()).group().count(' -->|'))

    def test_disconnected_malformed_rows_cannot_escape_any_maintained_schema(self):
        originals = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        for file, prefix, width in [(self.flow, '| failed |', 5),
                                    (self.flow, '| ' + anchor('failed') + ' |', 3),
                                    (self.layout, '| ' + anchor('destination') + ' |', 7)]:
            for count in [1, width - 1, width + 1, width + 3]:
                for interruption in ['\n', 'Source responses vary.\n', '<!-- explanation -->\n']:
                    with self.subTest(prefix=prefix, count=count, interruption=interruption):
                        for path, source in originals.items():
                            path.write_bytes(source)
                        lines = file.read_text().splitlines()
                        index = next(i for i, line in enumerate(lines) if line.startswith(prefix))
                        values = lines[index].strip('|').split('|')[:count]
                        values.extend([' extra '] * (count - len(values)))
                        lines[index] = interruption + '|' + '|'.join(values) + '|'
                        file.write_text('\n'.join(lines) + '\n')
                        before = {p: p.read_bytes() for p in originals}
                        self.assertIn(' row outside its maintained table:', self.errors())
                        self.assertIn(' row outside its maintained table:', '\n'.join(self.check(write=True)[0]))
                        self.assertEqual(before, {p: p.read_bytes() for p in before})
                        self.assertEqual(4, CHECKER.GENERATED.search(self.flow.read_text()).group().count(' -->|'))

    def test_prose_between_complete_tables_keeps_all_rows_and_generated_references(self):
        self.replace(self.flow, '| From |', 'Source responses vary.\n\n| From |')
        with self.layout.open('a') as file:
            file.write('\nLayout details remain explanatory prose.\n')
        before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        self.assertEqual([], self.check()[0])
        self.assertEqual([], self.check(write=True)[0])
        self.assertEqual(before, {p: p.read_bytes() for p in before})
        self.assertEqual(4, CHECKER.GENERATED.search(self.flow.read_text()).group().count(' -->|'))

    def test_separator_requires_exact_columns_and_a_delimiter_in_every_cell(self):
        original = self.flow.read_text()
        for separator in ['| --- |', '| --- | --- | --- | --- | --- | --- |',
                          '| --- | | --- | --- | --- |', '| --- | : | --- | --- | --- |',
                          '| --- | -:- | --- | --- | --- |', '|| --- | --- | --- | --- | --- ||']:
            with self.subTest(separator=separator):
                self.flow.write_text(original.replace('| --- | --- | --- | --- | --- |', separator, 1))
                before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
                self.assertIn('table needs a Markdown separator', self.errors())
                self.assertIn('table needs a Markdown separator', '\n'.join(self.check(write=True)[0]))
                self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_aligned_separator_formatting_is_preserved(self):
        self.replace(self.flow, '| --- | --- | --- | --- | --- |', '|:---|---:|:---:|----|-|')
        before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        self.assertEqual([], self.check()[0])
        self.assertEqual([], self.check(write=True)[0])
        self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_nested_image_label_spans_cannot_supply_partial_link_matches(self):
        reference = '[Source](ui/layouts.md#source)'
        for source in ['![note ' + reference + ']()',
                       '[text ![label](ui/layouts.md#source)](https://example.invalid)',
                       '![outer ![inner ' + reference + '](inner.png)](outer.png)']:
            with self.subTest(source=source):
                self.assertEqual([], list(CHECKER.markdown_references(source)))

    def test_external_transition_destination_is_not_a_local_state(self):
        self.replace(self.flow, '[Retry](#failed)', '[Retry](https://example.invalid#failed)')
        before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        self.assertIn('invalid transition destination', self.errors())
        self.assertIn('contract reference must be local', '\n'.join(self.check(write=True)[0]))
        self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_external_contract_references_cannot_alias_local_files(self):
        originals = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        for file, old, remote in [
            (self.glossary, 'A bank-owned identity.', 'https://example.invalid#account'),
            (self.layout, self.ref('account'), f'https://example.invalid{self.glossary}#account'),
            (self.flow, '[Form](ui/layouts.md#form)', f'https://example.invalid{self.layout}#form'),
            (self.flow, '[Source](ui/layouts.md#source)', f'https://example.invalid{self.layout}#source'),
            (self.flow, '[Other](other.md#behavior)', f'https://example.invalid{self.docs}/other.md#behavior'),
        ]:
            with self.subTest(old=old):
                for path, source in originals.items():
                    path.write_bytes(source)
                self.replace(file, old, f'[Remote]({remote})')
                self.assertIn('contract reference must be local', self.errors())

    def test_explanatory_prose_may_link_external_documents(self):
        for file in [self.glossary, self.layout, self.flow]:
            with file.open('a') as output:
                output.write('\nBackground: [reference](https://example.invalid#account).\n')
        self.assertEqual([], self.check()[0])

    def test_images_cannot_supply_required_navigable_contract_references(self):
        originals = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        for file, reference, error in [
            (self.flow, '[Source](ui/layouts.md#source)', 'unresolved control'),
            (self.flow, '[Retry](#failed)', 'invalid transition destination'),
            (self.flow, '[Form](ui/layouts.md#form)', 'unresolved layout'),
            (self.layout, self.ref('picker'), 'semantic cell needs glossary reference'),
        ]:
            with self.subTest(reference=reference):
                for path, source in originals.items():
                    path.write_bytes(source)
                self.replace(file, reference, '!' + reference)
                before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
                self.assertIn(error, self.errors())
                self.assertIn(error, '\n'.join(self.check(write=True)[0]))
                self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_links_inside_image_alternative_text_are_not_navigable(self):
        originals = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        for file, reference, error in [
            (self.flow, '[Source](ui/layouts.md#source)', 'unresolved control'),
            (self.flow, '[Retry](#failed)', 'invalid transition destination'),
            (self.layout, self.ref('picker'), 'semantic cell needs glossary reference'),
        ]:
            for prefix in ['![note ', '![`example` [nested] ', '\\\\![note ']:
                with self.subTest(reference=reference, prefix=prefix):
                    for path, source in originals.items():
                        path.write_bytes(source)
                    self.replace(file, reference, prefix + reference + '](https://example.invalid/image.png)')
                    before = {p: p.read_bytes() for p in originals}
                    self.assertIn(error, self.errors())
                    self.assertIn(error, '\n'.join(self.check(write=True)[0]))
                    self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_escaped_image_punctuation_preserves_real_links(self):
        for prefix in ['\\!', '\\\\\\!']:
            with self.subTest(prefix=prefix):
                reference = '[`Source`](ui/layouts.md#source)'
                self.assertEqual([('`Source`', 'ui/layouts.md#source')],
                                 list(CHECKER.markdown_references(prefix + reference)))
        self.replace(self.flow, '[Source](ui/layouts.md#source)', '\\![`Source`](ui/layouts.md#source)')
        before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        self.assertEqual([], self.check()[0])
        self.assertEqual([], self.check(write=True)[0])
        self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_literal_or_hidden_links_cannot_supply_required_contract_references(self):
        originals = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        for file, reference, error in [
            (self.flow, '[Source](ui/layouts.md#source)', 'unresolved control'),
            (self.flow, '[Retry](#failed)', 'invalid transition destination'),
            (self.flow, '[Form](ui/layouts.md#form)', 'unresolved layout'),
            (self.flow, '[Other](other.md#behavior)', 'boundary needs one existing behavior spec link'),
            (self.layout, self.ref('picker'), 'semantic cell needs glossary reference'),
        ]:
            for literal in ['`' + reference + '`', '`` ' + reference + ' `example` ``',
                            '\\' + reference, '\\\\\\' + reference, '<!-- ' + reference + ' -->']:
                with self.subTest(reference=reference, literal=literal):
                    for path, source in originals.items():
                        path.write_bytes(source)
                    self.replace(file, reference, literal)
                    before = {p: p.read_bytes() for p in originals}
                    self.assertIn(error, self.errors())
                    self.assertIn(error, '\n'.join(self.check(write=True)[0]))
                    self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_visible_links_keep_original_labels_and_even_backslash_escapes(self):
        self.replace(self.flow, '[Source](ui/layouts.md#source)', '[`Source`](ui/layouts.md#source)')
        self.replace(self.flow, '[Retry](#failed)', '\\\\[Retry](#failed)')
        self.assertEqual([], self.check()[0])
        self.assertEqual([('`Source`', 'ui/layouts.md#source')],
                         list(CHECKER.markdown_references('[`Source`](ui/layouts.md#source)')))
        self.assertEqual([('label', '#here')], list(CHECKER.markdown_references(
            '<!-- [hidden](#missing) --> [label](#here) `[literal](#missing)`')))
        for source in ['\\` [label](#here) \\`', '\\<!-- [label](#here) -->',
                       '\\` [label](#here) `[literal](#missing)`']:
            with self.subTest(source=source):
                self.assertEqual([('label', '#here')], list(CHECKER.markdown_references(source)))

    def test_inline_delimiters_in_other_cells_do_not_hide_navigable_links(self):
        original = self.flow.read_text()
        trigger = self.ref('choose', True)
        control = '[Source](ui/layouts.md#source)'
        for opening, closing in [('<!--', '-->'), ('`', '`'), ('``', '``')]:
            with self.subTest(opening=opening):
                self.flow.write_text(original)
                self.replace(self.flow, trigger + ' | ' + control,
                             trigger + ' ' + opening + ' | ' + control + ' ' + closing)
                before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
                self.assertEqual([], self.check()[0])
                self.assertEqual([], self.check(write=True)[0])
                self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_required_links_retain_document_block_context_before_contract_headings(self):
        originals = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        for file, heading, reference, error in [
            (self.flow, '### enter', '[Source](ui/layouts.md#source)', 'User Flows needs kebab-case'),
            (self.layout, '## form', self.ref('picker'), 'layout document needs kebab-case'),
        ]:
            for opening, closing in [('<!-- explanation', '-->'), ('```text', '\n```')]:
                with self.subTest(heading=heading, opening=opening):
                    for path, source in originals.items():
                        path.write_bytes(source)
                    self.replace(file, heading, opening + '\n' + heading)
                    if closing == '-->':
                        self.replace(file, reference, reference + closing)
                    else:
                        lines = file.read_text().splitlines()
                        index = next(i for i, line in enumerate(lines) if reference in line)
                        lines[index] += closing
                        file.write_text('\n'.join(lines) + '\n')
                    before = {p: p.read_bytes() for p in originals}
                    self.assertIn(error, self.errors())
                    self.assertIn(error, '\n'.join(self.check(write=True)[0]))
                    self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_literal_and_hidden_explanatory_links_are_not_resolved(self):
        with self.glossary.open('a') as file:
            file.write('\n`[literal](absent.md)` \\[escaped](absent.md) <!-- [hidden](absent.md) -->\n')
        self.assertEqual([], self.check()[0])

    def test_literal_anchor_examples_cannot_satisfy_fragment_references(self):
        schema = self.ui / 'README.md'
        with self.flow.open('a') as file:
            file.write('\n[Example](ui/README.md#example)\n')
        for example in ['`<a id="example"></a>`', '``<a id="example"></a> `text` ``',
                        '```html\n<a id="example"></a>\n```', '\\<a id="example"></a>',
                        '    <a id="example"></a>', '\t<a id="example"></a>',
                        '### Code example\n    <a id="example"></a>',
                        '| Example |\n| --- |\n    <a id="example"></a>']:
            with self.subTest(example=example):
                schema.write_text('# Schema\n\n' + example + '\n')
                before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
                self.assertIn('broken anchor ui/README.md#example', self.errors())
                self.assertIn('broken anchor ui/README.md#example', '\n'.join(self.check(write=True)[0]))
                self.assertEqual(before, {p: p.read_bytes() for p in before})
                with schema.open('a') as file:
                    file.write('\n<a id="example"></a>\n')
                self.assertEqual([], self.check()[0])

    def test_real_anchors_keep_paragraph_and_table_context(self):
        for source in ['<a id="example"></a>', '   <a id="example"></a>',
                       'Paragraph\n    <a id="example"></a>',
                       '| ordinary paragraph\n    <a id="example"></a>',
                       '| ID |\n| --- |\n | <a id="example"></a> |',
                       '\\\\<a id="example"></a>']:
            with self.subTest(source=source):
                self.assertIn('example', CHECKER.markdown_anchors(source))

    def test_malformed_glossary_url_retains_cli_report_and_source(self):
        with self.glossary.open('a') as file:
            file.write('\n[broken](https://[)\n')
        before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        script = self.root / 'scripts/check-feature-specs.py'
        script.parent.mkdir()
        script.write_bytes(Path(CHECKER.__file__).read_bytes())
        report = self.root / 'reports/specs.json'
        result = subprocess.run([sys.executable, str(script), '--write-diagrams', '--report', str(report)],
                                capture_output=True, text=True)
        self.assertEqual(1, result.returncode)
        self.assertNotIn('Traceback', result.stderr)
        self.assertIn('malformed link https://[', result.stderr)
        retained = json.loads(report.read_text())
        self.assertTrue(any('malformed link https://[' in error for error in retained['errors']))
        self.assertEqual(['journey', 'other'], retained['ui_pilot']['modeled'])
        self.assertEqual(4, retained['ui_pilot']['states'])
        self.assertIn('test_mappings', retained)
        self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_invalid_decoded_glossary_path_retains_cli_report_and_source(self):
        with self.glossary.open('a') as file:
            file.write('\n[broken](missing%00.md)\n')
        before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        script = self.root / 'scripts/check-feature-specs.py'
        script.parent.mkdir()
        script.write_bytes(Path(CHECKER.__file__).read_bytes())
        report = self.root / 'reports/specs.json'
        result = subprocess.run([sys.executable, str(script), '--write-diagrams', '--report', str(report)],
                                capture_output=True, text=True)
        self.assertEqual(1, result.returncode)
        self.assertNotIn('Traceback', result.stderr)
        self.assertIn('invalid local link missing%00.md', result.stderr)
        retained = json.loads(report.read_text())
        self.assertTrue(any('invalid local link missing%00.md' in error for error in retained['errors']))
        self.assertEqual(['journey', 'other'], retained['ui_pilot']['modeled'])
        self.assertEqual(4, retained['ui_pilot']['states'])
        self.assertIn('test_mappings', retained)
        self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_overlong_glossary_path_retains_cli_report_and_source(self):
        link = 'x' * 300 + '.md'
        with self.glossary.open('a') as file:
            file.write(f'\n[broken]({link})\n')
        before = {p: p.read_bytes() for p in self.docs.rglob('*.md')}
        script = self.root / 'scripts/check-feature-specs.py'
        script.parent.mkdir()
        script.write_bytes(Path(CHECKER.__file__).read_bytes())
        report = self.root / 'reports/specs.json'
        result = subprocess.run([sys.executable, str(script), '--write-diagrams', '--report', str(report)],
                                capture_output=True, text=True)
        self.assertEqual(1, result.returncode)
        self.assertNotIn('Traceback', result.stderr)
        self.assertIn('invalid local link ' + link, result.stderr)
        retained = json.loads(report.read_text())
        self.assertTrue(any('invalid local link ' + link in error for error in retained['errors']))
        self.assertEqual(['journey', 'other'], retained['ui_pilot']['modeled'])
        self.assertEqual(4, retained['ui_pilot']['states'])
        self.assertIn('test_mappings', retained)
        self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_local_reference_helpers_do_not_hide_unrelated_filesystem_errors(self):
        parsed = CHECKER.parse_link(self.flow, 'file.md', self.fail)
        for method, operation in [
            ('resolve', lambda: CHECKER.local_link_target(self.flow, parsed, 'file.md', self.fail)),
            ('exists', lambda: CHECKER.local_link_exists(self.flow, self.flow, 'file.md', self.fail)),
        ]:
            with self.subTest(method=method):
                with patch.object(Path, method, side_effect=OSError(errno.EIO, 'I/O failure')):
                    with self.assertRaises(OSError) as raised:
                        operation()
                self.assertEqual(errno.EIO, raised.exception.errno)

    def test_report_is_retained_when_validation_fails(self):
        from contextlib import redirect_stderr
        import io
        from unittest.mock import patch
        report = self.root / 'reports/specs.json'
        with patch.object(CHECKER, '__file__', str(self.root / 'scripts/check-feature-specs.py')):
            with redirect_stderr(io.StringIO()):
                self.assertEqual(1, CHECKER.main(['--report', str(report)]))
        result = json.loads(report.read_text())
        self.assertIn('feature-specs/README.md is missing', result['errors'])
        self.assertEqual(['journey', 'other'], result['ui_pilot']['modeled'])

    def test_documented_marker_examples_are_not_generated_sections(self):
        (self.ui / 'README.md').write_text('# Schema\n\n```html\n' + marked('example') + '```\n')
        self.assertEqual([], self.check()[0])

    def test_removed_elements_can_regenerate_despite_stale_generated_links(self):
        self.layout.write_text('\n'.join(line for line in self.layout.read_text().splitlines()
            if not line.startswith('| ' + anchor('destination') + ' |')) + '\n')
        self.flow.write_text('\n'.join(line for line in self.flow.read_text().splitlines()
            if not (line.startswith('| editing |') and '[Destination]' in line)) + '\n')
        self.assertEqual([], self.check(write=True)[0])
        self.assertEqual([], self.check()[0])
        self.assertNotIn('](#destination)', self.layout.read_text())

    def test_layout_cannot_link_to_another_layouts_element(self):
        second = self.layout.read_text().split('## form', 1)[1]
        second = CHECKER.GENERATED.sub('', second)
        second = second.replace('form-root', 'second-root').replace('source', 'second-source').replace('destination', 'second-destination')
        with self.layout.open('a') as file:
            file.write('\n## second\n' + second + '\n[Foreign element](#source)\n' + marked('second'))
        self.assertIn('layout navigation is not allowed', self.errors())
