#!/usr/bin/env python3
"""Validate feature contracts and declared Kotlin JUnit targets; no bank access."""

from pathlib import Path
import re
import sys
import argparse
import json
import subprocess
import errno
from urllib.parse import unquote, urlsplit


SECTIONS = (
    "Summary", "Behavior", "Entry Points", "Subfeatures", "Invariants",
    "Test Places", "Test Generation Notes",
)
HEADINGS = re.compile(r"^### ([a-z][a-z0-9-]*) \(([^\n]+)\)$", re.MULTILINE)
LINKS = re.compile(r"\[[^\]\n]+\]\(([^)\n]+)\)")
TARGET = re.compile(r"([\w./-]+\.kt):([A-Za-z_]\w*(?:,[A-Za-z_]\w*)*)", re.ASCII)
# Recognize ordinary Kotlin literals/comments, with nested block comments handled
# below. This is a declaration locator, not a Kotlin compiler or test runner.
KOTLIN_NONCODE = re.compile(
    r'"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\''
    r"|//[^\n]*|/\*"
)
TEST_METHOD = re.compile(
    r"^\s*@Test(?:\s*\([^()]*\))?\s+"
    r"(?:@[\w.:]+(?:\s*\([^()]*\))?\s+)*"
    r"(?:(?:public|internal|final)\s+)*fun\s+([A-Za-z_]\w*)\s*\(",
    re.MULTILINE,
)


def kotlin_code(source):
    """Mask literals/comments without changing line boundaries."""
    parts, cursor = [], 0
    while match := KOTLIN_NONCODE.search(source, cursor):
        parts.append(source[cursor:match.start()])
        end = match.end()
        if match.group() == "/*":
            depth = 1
            while depth:
                boundary = re.search(r"/\*|\*/", source[end:])
                if boundary is None:
                    end = len(source)
                    break
                depth += 1 if boundary.group() == "/*" else -1
                end += boundary.end()
        parts.append(re.sub(r"[^\n]", " ", source[match.start():end]))
        cursor = end
    parts.append(source[cursor:])
    return "".join(parts)


def section(text, title, level):
    marker = "#" * level
    match = re.search(rf"^{marker} {re.escape(title)}\n(.*?)(?=^#{{1,{level}}} |\Z)",
                      markdown_blocks(text), re.MULTILINE | re.DOTALL)
    return text[match.start(1):match.end(1)].strip() if match else None


def groups(text):
    matches = list(HEADINGS.finditer(text))
    return [(m.group(1), m.group(0)[4:],
             text[m.end():matches[i + 1].start() if i + 1 < len(matches) else len(text)])
            for i, m in enumerate(matches)]


def inside(root, path):
    return path.resolve().is_relative_to(root.resolve())


def parse_link(file, link, fail):
    try:
        return urlsplit(link)
    except ValueError as failure:
        fail(file, f"malformed link {link}: {failure}")
        return None


def local_link_target(file, parsed, link, fail):
    """Decode a local reference without letting invalid path text abort reports."""
    try:
        return (file.parent / unquote(parsed.path)).resolve() if parsed.path else file
    except ValueError as failure:
        fail(file, f"invalid local link {link}: {failure}")
        return None
    except OSError as failure:
        if failure.errno != errno.ENAMETOOLONG:
            raise
        fail(file, f"invalid local link {link}: {failure.strerror}")
        return None


def local_link_exists(file, target, link, fail):
    try:
        return target.exists()
    except OSError as failure:
        if failure.errno != errno.ENAMETOOLONG:
            raise
        fail(file, f"invalid local link {link}: {failure.strerror}")
        return False


def validate(root):
    root = Path(root).resolve()
    directory = root / "feature-specs"
    errors, report = [], {}
    readme = directory / "README.md"
    def fail(file, message):
        errors.append(f"{file.relative_to(root)}: {message}")

    texts = {p: MarkdownSource(p.read_text(encoding="utf-8")) for p in directory.rglob("*.md")}
    validate_markdown_links(root, texts, fail)
    if not readme.is_file():
        return [*errors, "feature-specs/README.md is missing"], report

    def test_places(file, body):
        for heading in re.findall(r"^### .+$", body, re.MULTILINE):
            if not HEADINGS.fullmatch(heading):
                fail(file, f"invalid test-place heading {heading}")
        return groups(body)

    readme_text = readme.read_text(encoding="utf-8")
    catalog = {}
    for name, heading, body in test_places(readme, section(readme_text, "Test Places", 2) or ""):
        if name in catalog:
            fail(readme, f"duplicate test place {name}")
        roots = re.findall(r"^- `([^`]+)`$", section(body, "Path Ownership Rules", 4) or "", re.MULTILINE)
        if not roots:
            fail(readme, f"{name} has no path ownership rules")
        for owner in roots:
            if Path(owner).is_absolute() or not inside(root, root / owner) or not (root / owner).is_dir():
                fail(readme, f"invalid test root {owner}")
        catalog[name] = (heading, roots)
    if not catalog:
        fail(readme, "test-place catalog is empty")
    owners = [(name, (root / owner).resolve())
              for name, (_, roots) in catalog.items() for owner in roots]
    for i, (name, path) in enumerate(owners):
        for other, other_path in owners[i + 1:]:
            if path.is_relative_to(other_path) or other_path.is_relative_to(path):
                fail(readme, f"overlapping test roots for {name} and {other}")

    specs = sorted(p for p in directory.glob("*.md") if p.name not in {"README.md", "TEMPLATE.md"})
    if not specs:
        fail(readme, "feature index has no specs")
    indexed = LINKS.findall(section(readme_text, "Feature Index", 2) or "")
    expected = [p.name for p in specs]
    if sorted(indexed) != sorted(expected):
        fail(readme, "Feature Index must list every spec exactly once")

    for file in [readme, directory / "TEMPLATE.md", *specs]:
        if not file.is_file():
            fail(file, "file is missing")
            continue
        content = file.read_text(encoding="utf-8")
        if file == readme:
            continue
        is_template = file.name == "TEMPLATE.md"
        if not is_template and not re.fullmatch(r"[a-z][a-z0-9]*(?:-[a-z0-9]+)*", file.stem):
            fail(file, "filename must be kebab-case")
        if re.search(r"^.*Feature ID\s*:", content, re.MULTILINE | re.IGNORECASE):
            fail(file, "feature identity comes from the filename")
        headings = re.findall(r"^## (.+)$", markdown_blocks(content), re.MULTILINE)
        expected_sections = list(SECTIONS)
        if "User Flows" in headings:
            expected_sections.insert(2, "User Flows")
        if headings != expected_sections:
            fail(file, "required sections must appear once in template order")
        for title in SECTIONS:
            if not section(content, title, 2):
                fail(file, f"empty or missing {title}")
        places = test_places(file, section(content, "Test Places", 2) or "")
        if sorted(name for name, _, _ in places) != sorted(catalog):
            fail(file, "Test Places must include every catalog entry exactly once")
        place_report = {}
        if not is_template:
            report[file.stem] = place_report
        for name, heading, body in places:
            if name not in catalog:
                fail(file, f"unknown test place {name}")
                continue
            if heading != catalog[name][0]:
                fail(file, f"{name} heading must match the catalog")
            description = section(body, "Description", 4)
            cases = section(body, "Test cases", 4)
            status = section(body, "Status", 4)
            if not description:
                fail(file, f"{name} needs a Description")
            children = re.findall(r"^#### (.+)$", body, re.MULTILINE)
            if status is not None:
                if status != "Not covered" or children != ["Description", "Status"]:
                    fail(file, f"{name} non-applicability needs only Description and Status: Not covered")
                place_report[name] = None
                continue
            if children != ["Description", "Test cases"] or not cases:
                fail(file, f"{name} needs Description and nonempty Test cases")
            declared, missing = set(), 0
            for case in (cases or "").splitlines():
                if not case.strip():
                    continue
                if not case.startswith("- ") or ": " not in case:
                    fail(file, f"{name} invalid test case {case}")
                    continue
                behavior, target = case[2:].rsplit(": ", 1)
                if not behavior.strip():
                    fail(file, f"{name} test case needs a behavior expectation")
                if target == "missing":
                    missing += 1
                    continue
                match = TARGET.fullmatch(target)
                if not match:
                    fail(file, f"{name} invalid test target {target}")
                    continue
                path, functions = match.groups()
                if Path(path).is_absolute():
                    fail(file, f"test target must be repository-relative: {path}")
                    continue
                source = root / path
                if not inside(root, source) or not source.is_file():
                    fail(file, f"{name} missing or outside-repository test file {path}")
                    continue
                if not any(source.resolve().is_relative_to((root / owner).resolve())
                           for owner in catalog[name][1]):
                    fail(file, f"{path} does not belong to {name}")
                code = kotlin_code(source.read_text(encoding="utf-8"))
                methods = set(TEST_METHOD.findall(code))
                for function in functions.split(","):
                    if function not in methods:
                        fail(file, f"missing @Test fun {path}:{function}")
                    if (path, function) in declared:
                        fail(file, f"duplicate target {path}:{function} in {name}")
                    declared.add((path, function))
            place_report[name] = (len(declared), missing)
    return errors, report


# UI contracts deliberately use a small Markdown dialect, documented in ui/README.md.
ID = r"[a-z][a-z0-9-]*"
CATEGORIES = {"concept", "page", "widget", "action", "event", "state"}
ANCHOR = re.compile(r'<a id="(' + ID + r')"></a>')
REFERENCE = re.compile(r"\[([^\]\n]+)\](?:\((<[^>\n]*>|(?:[^()\n]|\([^()\n]*\))+)\)|\[([^\]\n]*)\])?")
REFERENCE_DEFINITION = re.compile(r"^ {0,3}\[([^\]\n]+)\]:[ \t]*(?:\n[ \t]*)?(<[^>\n]*>|\S+)(?:[ \t]+[^\n]*)?$", re.M)
GENERATED = re.compile(r"<!-- ui-diagram:(" + ID + r"):start -->\n.*?<!-- ui-diagram:\1:end -->", re.DOTALL)
GLOSSARY_COLUMNS = ("ID", "Name", "Category", "Definition")
LAYOUT_COLUMNS = ("Element", "Parent", "Concept", "Widget", "Actions", "Content", "Visible in")
STATE_COLUMNS = ("State", "Meaning", "Layout")
TRANSITION_COLUMNS = ("From", "Trigger", "Element", "Outcome", "To")


def markdown_escaped(content, start):
    # An odd run of backslashes escapes punctuation; even runs do not.
    cursor = start
    while cursor and content[cursor - 1] == "\\":
        cursor -= 1
    return (start - cursor) % 2 == 1


def markdown_mask(match):
    return re.sub(r"[^\n]", " ", match.group())


def markdown_fences(content):
    """Mask fenced literals using the opening delimiter's character and length."""
    opening = re.compile(r"^ {0,3}(`{3,}|~{3,})[^\n]*(?:\n|$)", re.M)
    parts, cursor = [], 0
    while match := opening.search(content, cursor):
        delimiter = match[1]
        closing = re.compile(r"^ {0,3}" + re.escape(delimiter[0]) +
                             "{" + str(len(delimiter)) + r",}[ \t]*(?:\n|$)", re.M)
        end_match = closing.search(content, match.end())
        end = end_match.end() if end_match else len(content)
        parts.extend((content[cursor:match.start()], re.sub(r"[^\n]", " ", content[match.start():end])))
        cursor = end
    return "".join(parts) + content[cursor:]


def markdown_blocks(content):
    # A block comment/fence can hide subsequent headings and whole tables.
    masked = re.sub(r"^ {0,3}<!--[\s\S]*?(?:-->|\Z)",
                    markdown_mask, markdown_fences(content), flags=re.M | re.S)
    parts, paragraph, table = [], False, False
    lines = list(zip(content.splitlines(keepends=True), masked.splitlines(keepends=True)))
    for i, (raw, line) in enumerate(lines):
        # Indented code cannot interrupt a paragraph. Headings and table rows
        # end paragraphs, so code after those blocks needs no separating blank.
        if raw.expandtabs(4).startswith("    ") and not paragraph:
            parts.append(re.sub(r"[^\n]", " ", line))
            table = False
        else:
            parts.append(line)
            header = i + 1 < len(lines) and re.fullmatch(
                r" {0,3}\|(?:[ \t]*:?-+:?[ \t]*\|)+[ \t]*\n?", lines[i + 1][1])
            table = markdown_table_row(line) and (table or bool(header))
            paragraph = bool(line.strip()) and not (table or re.match(
                r"^ {0,3}(?:#{1,6}(?:\s|$)|(?:=+|-+)[ \t]*$)", line))
    return "".join(parts)


def markdown_inline_source(content):
    literal = re.compile(r"<!--[\s\S]*?-->|(?<!`)(`+)(?!`).*?(?<!`)\1(?!`)", re.S)
    parts, cursor = [], 0
    while match := literal.search(content, cursor):
        if markdown_escaped(content, match.start()):
            end = match.start() + 1
            parts.append(content[cursor:end])
        else:
            end = match.end()
            parts.extend((content[cursor:match.start()], markdown_mask(match)))
        cursor = end
    visible = "".join(parts) + content[cursor:]
    # Links in image alternative text become plain text, not navigable controls.
    # Match balanced label brackets before hiding an actual inline image label.
    brackets, images = [], []
    for i, char in enumerate(visible):
        if char not in "[]" or markdown_escaped(content, i):
            continue
        if char == "[":
            brackets.append(i)
        elif brackets:
            start = brackets.pop()
            if (start and visible[start - 1] == "!" and not markdown_escaped(content, start - 1)
                    and re.match(r"\](?:\([^\n)]*\)|\[[^\]\n]*\])?", visible[i:])):
                images.append((start - 1, i + 1))
    for start, end in reversed(images):
        visible = visible[:start] + re.sub(r"[^\n]", " ", visible[start:end]) + visible[end:]
    return visible


def markdown_table_row(line):
    return re.match(r"^ {0,3}\|", line) is not None


def markdown_visible_source(content):
    """Keep document block context, then parse literals within paragraphs/cells."""
    blocks = markdown_blocks(content)
    parts = re.split(r"(^ {0,3}\|[^\n]*$|\n[ \t]*\n)", blocks, flags=re.M)
    visible = []
    for part in parts:
        if not markdown_table_row(part):
            visible.append(markdown_inline_source(part))
            continue
        cursor = 0
        for start, end in table_cell_spans(part):
            visible.extend((part[cursor:start], markdown_inline_source(part[start:end])))
            cursor = end
        visible.append(part[cursor:])
    return "".join(visible)


class MarkdownSource(str):
    """Original text with its document-level visible mask retained on slices."""
    def __new__(cls, content, visible=None, definitions=None, offset=0):
        result = super().__new__(cls, content)
        if visible is None:
            visible = content.visible if isinstance(content, cls) else markdown_visible_source(content)
        result.visible = visible
        if isinstance(content, cls):
            definitions = content.definitions if definitions is None else definitions
            offset = content.offset
        result.definitions = definitions if definitions is not None else {}
        if definitions is None:
            for match in REFERENCE_DEFINITION.finditer(markdown_blocks(content)):
                result.definitions.setdefault(reference_label(match[1]), link_destination(match[2]))
        result.offset = offset
        return result

    def slice(self, start, end):
        return MarkdownSource(self[start:end], self.visible[start:end], self.definitions, self.offset + start)

    def without(self, pattern):
        parts, masks, cursor = [], [], 0
        for match in pattern.finditer(self):
            parts.append(self[cursor:match.start()])
            masks.append(self.visible[cursor:match.start()])
            cursor = match.end()
        return MarkdownSource("".join(parts) + self[cursor:], "".join(masks) + self.visible[cursor:], self.definitions)


def reference_label(label):
    return " ".join(label.split()).casefold()


def link_destination(target):
    # Optional CommonMark titles are metadata, not part of a path or fragment.
    match = re.fullmatch(r'''\s*(<[^>\n]*>|\S+?)(?:\s+(?:"[^"\n]*"|'[^'\n]*'|\([^\n]*\)))?\s*''', target)
    destination = match[1] if match else target
    return destination[1:-1] if destination.startswith("<") and destination.endswith(">") else destination


def markdown_references(content):
    source = MarkdownSource(content)
    visible = source.visible
    for match in REFERENCE.finditer(content):
        start = match.start()
        if visible[start] != "[" or markdown_escaped(content, start):
            continue
        if match.end() < len(content) and content[match.end()] == ":":
            continue  # A reference definition is not a navigable link.
        if match[2] is not None:
            if visible[match.end(1):match.start(2)] == "](":
                yield match[1], link_destination(match[2])
        else:
            label = match[3] or match[1]
            if reference_label(label) in source.definitions:
                yield match[1], source.definitions[reference_label(label)]


def markdown_anchors(content):
    """GitHub-style ordinary headings, including duplicate heading suffixes."""
    seen = {}
    rendered = markdown_visible_source(content)
    anchors = [match.group(1) for match in ANCHOR.finditer(rendered)
               if not markdown_escaped(content, match.start())]
    content = markdown_blocks(content)
    for heading in re.findall(r"^#{1,6} (.+)$", content, re.M):
        heading = re.sub(r"\s+#+\s*$", "", heading).strip()
        heading = REFERENCE.sub(lambda match: match[1], heading)
        heading = re.sub(r"<[^>]*>", "", heading)
        slug = re.sub(r"[^\w\s-]", "", heading.lower()).replace(" ", "-")
        count = seen.get(slug, 0)
        seen[slug] = count + 1
        anchors.append(f"{slug}-{count}" if count else slug)
    return anchors


def validate_markdown_links(root, texts, fail):
    """One visible-reference model for legacy specs and linked UI contracts."""
    anchors = {p: markdown_anchors(t) for p, t in texts.items()}
    for file, content in texts.items():
        for _, link in markdown_references(content.without(GENERATED)):
            parsed = parse_link(file, link, fail)
            if parsed is None or parsed.scheme or parsed.netloc:
                continue
            target = local_link_target(file, parsed, link, fail)
            if target is None:
                continue
            if not inside(root, target) or not local_link_exists(file, target, link, fail):
                fail(file, f"broken or outside-repository link {link}")
            elif parsed.fragment:
                target_anchors = anchors.get(target)
                if target_anchors is None and target.suffix == ".md":
                    target_anchors = markdown_anchors(target.read_text(encoding="utf-8"))
                if target_anchors is not None and unquote(parsed.fragment) not in target_anchors:
                    fail(file, f"broken anchor {link}")


def table_cell_spans(line):
    """GFM escapes a pipe even inside a code span; keep source offsets intact."""
    boundaries = [i for i, char in enumerate(line) if char == "|" and not markdown_escaped(line, i)]
    end = len(line.rstrip())
    if boundaries and boundaries[-1] == end - 1:
        end -= 1
    starts = boundaries[1:] if boundaries else []
    cursor = boundaries[0] + 1 if boundaries else 0
    for stop in [i for i in starts if i < end] + [end]:
        value = line[cursor:stop]
        yield cursor + len(value) - len(value.lstrip()), cursor + len(value.rstrip())
        cursor = stop + 1


def table_rows(content, columns, fail, companion_columns=()):
    tables = []
    # Generated references are not maintained rows. A flow's other declared
    # table owns its rows; every remaining pipe row must be diagnosed.
    # With no primary schema, check ownership only (preambles/generated output).
    source = MarkdownSource(content).without(GENERATED)
    lines = source.splitlines()
    visible_lines = source.visible.splitlines()
    row_lines = lines if columns else visible_lines
    covered = set()

    def cells(line):
        return tuple(line[start:end] for start, end in table_cell_spans(line))

    def source_cells(line, visible):
        return tuple(MarkdownSource(line[start:stop], visible[start:stop], source.definitions)
                     for start, stop in table_cell_spans(line))

    def separator(line, width):
        values = cells(line)
        return (markdown_table_row(line) and line.rstrip().endswith("|") and
                len(values) == width and all(re.fullmatch(r":?-+:?", value) for value in values))

    for i, line in enumerate(lines):
        if not markdown_table_row(row_lines[i]):
            continue
        header = cells(line)
        if header not in (columns, *companion_columns):
            continue
        if i + 1 >= len(lines) or not separator(lines[i + 1], len(header)):
            if header == columns:
                fail("table needs a Markdown separator")
            continue
        covered.update((i, i + 1))
        rows = []
        for j, row in enumerate(lines[i + 2:], i + 2):
            if not markdown_table_row(row_lines[j]):
                break
            covered.add(j)
            values = source_cells(row, visible_lines[j])
            if header == ("Node", "Reference") and (len(values) != 2 or not re.fullmatch(r"[nx]\d+", values[0])):
                fail(f"invalid generated reference row: {row}")
            if header == columns:
                if len(values) != len(columns) or any(not value for value in values):
                    fail(f"invalid {columns[0]} table row: {row}")
                else:
                    rows.append(values)
        if header == columns:
            tables.append(rows)
    for i, line in enumerate(lines):
        if i not in covered and markdown_table_row(row_lines[i]):
            label = columns[0] if columns else "unowned"
            fail(f"orphan {label} row outside its maintained table: {line}")
    if columns and (len(tables) != 1 or not tables[0]):
        fail(f"needs exactly one nonempty {' / '.join(columns)} table")
    return tables[0] if tables else []


def declared_id(cell):
    match = re.fullmatch(r'<a id="(' + ID + r')"></a>\1', cell)
    return match.group(1) if match else None


def mermaid_label(text):
    # Mermaid entities, not HTML entities (which Mermaid decodes too early).
    return "".join(f"#{ord(c)};" if c in '&<>"|\\`\n\r[]{}' else c for c in text)


def generated_block(identifier, nodes, edges, references):
    lines = [f"<!-- ui-diagram:{identifier}:start -->", "```mermaid", "flowchart TD"]
    for key, label in nodes:
        lines.append(f'    {key}["{mermaid_label(label)}"]')
    for source, target, label in edges:
        arrow = f' -->|"{mermaid_label(label)}"| ' if label else " --> "
        lines.append(f"    {source}{arrow}{target}")
    lines.extend(["```", "", "| Node | Reference |", "| --- | --- |"])
    lines.extend(f"| {key} | {reference} |" for key, reference in references)
    lines.append(f"<!-- ui-diagram:{identifier}:end -->")
    return "\n".join(lines)


def validate_ui(root, write_diagrams=False, check_links=True):
    """Validate references before writing anything; rewrite only marked blocks."""
    root = Path(root).resolve()
    docs = root / "feature-specs"
    ui = docs / "ui"
    if not ui.exists() and not any("## User Flows" in p.read_text() for p in docs.glob("*.md")):
        return [], {"modeled": [], "unmigrated": sorted(p.stem for p in docs.glob('*.md')
                 if p.name not in {'README.md', 'TEMPLATE.md'})}
    errors = []
    def fail(file, message):
        errors.append(f"{file.relative_to(root)}: {message}")
    files = sorted(docs.rglob("*.md"))
    texts = {p: MarkdownSource(p.read_text(encoding="utf-8")) for p in files}
    anchors = {p: markdown_anchors(t) for p, t in texts.items()}
    for file, names in anchors.items():
        for name in sorted(set(names)):
            if names.count(name) > 1:
                fail(file, f"duplicate ID {name}")
    if check_links:
        validate_markdown_links(root, texts, fail)
    glossary = ui / "glossary.md"
    terms = {}
    for identifier, name, category, definition in table_rows(
            texts.get(glossary, ""), GLOSSARY_COLUMNS, lambda msg: fail(glossary, msg)):
        key = declared_id(identifier)
        if key is None:
            fail(glossary, f"invalid glossary ID {identifier}")
            continue
        if key in terms:
            fail(glossary, f"duplicate ID {key}")
        if category not in CATEGORIES:
            fail(glossary, f"invalid glossary category {category}")
        terms[key] = (name, category)

    def resolve(file, cell, required_local=True):
        refs = []
        for label, link in markdown_references(cell):
            parsed = parse_link(file, link, fail)
            if parsed is None:
                continue
            if parsed.scheme or parsed.netloc:
                if required_local:
                    fail(file, f"contract reference must be local: {link}")
                continue
            target = local_link_target(file, parsed, link, fail)
            if target is None:
                continue
            refs.append((target, unquote(parsed.fragment), label))
        return refs

    def semantic(file, cell, categories=None, required=True):
        found = []
        for target, key, _ in resolve(file, cell):
            if target != glossary:
                continue
            if key not in terms:
                fail(file, f"undefined term {key}")
            elif categories and terms[key][1] not in categories:
                fail(file, f"{key} must reference category {'/'.join(sorted(categories))}")
            else:
                found.append(key)
        if required and not found:
            fail(file, f"semantic cell needs glossary reference: {cell}")
        return found

    def dependencies(file, content, layer):
        for target, key, _ in resolve(file, content, required_local=False):
            if layer == "glossary" and target != glossary:
                fail(file, "prohibited dependency: glossary may reference only glossary terms")
            if layer == "layout" and target != glossary and target != file:
                fail(file, "prohibited dependency: layouts may reference only glossary and their own elements")
            if layer == "layout" and target == file and key not in ANCHOR.findall(content):
                fail(file, "prohibited dependency: layout navigation is not allowed")

    dependencies(glossary, texts.get(glossary, ""), "glossary")
    for _, _, _, definition in table_rows(texts.get(glossary, ""), GLOSSARY_COLUMNS, lambda msg: None):
        semantic(glossary, definition, required=False)

    layouts, elements, blocks = {}, {}, []
    for file in sorted(ui.glob("*.md")):
        if file.name in {"README.md", "glossary.md"}:
            continue
        content = texts[file]
        dependencies(file, content.without(GENERATED), "layout")
        headings = list(re.finditer(r"^## (" + ID + r")$", content.visible, re.M))
        table_rows(content.slice(0, headings[0].start() if headings else len(content)),
                   None, lambda msg: fail(file, f"before layout heading: {msg}"))
        if not headings:
            fail(file, "layout document needs kebab-case level-two layout headings")
        for i, heading in enumerate(headings):
            key = heading.group(1)
            body = content.slice(heading.end(), headings[i + 1].start() if i + 1 < len(headings) else len(content))
            dependencies(file, body.without(GENERATED), "layout")
            rows = table_rows(body, LAYOUT_COLUMNS, lambda msg: fail(file, f"{key}: {msg}"))
            layout_elements = {}
            for row in rows:
                eid = declared_id(row[0])
                if not eid:
                    fail(file, f"invalid element ID {row[0]}")
                    continue
                if eid in elements:
                    fail(file, f"duplicate ID {eid}")
                concepts = semantic(file, row[2], {"concept", "page"})
                semantic(file, row[3], {"widget"})
                actions = semantic(file, row[4], {"action"}, required=row[4] != "—")
                semantic(file, row[5])
                visible = semantic(file, row[6], {"state"}, required=row[6] != "always")
                layout_elements[eid] = (row, concepts, actions, visible)
                elements[eid] = (file, key)
            roots = [eid for eid, (row, _, _, _) in layout_elements.items() if row[1] == "—"]
            if len(roots) != 1:
                fail(file, f"{key}: layout needs one root")
            elif not any(terms[c][1] == "page" for c in layout_elements[roots[0]][1]):
                fail(file, f"{key}: layout root must reference a page")
            for eid, (row, _, _, _) in layout_elements.items():
                if row[1] != "—" and row[1] not in layout_elements:
                    fail(file, f"{eid}: invalid layout parent {row[1]}")
                trail, cursor = set(), eid
                while cursor in layout_elements:
                    if cursor in trail:
                        fail(file, f"{key}: containment cycle at {cursor}")
                        break
                    trail.add(cursor)
                    cursor = layout_elements[cursor][0][1]
            layouts[(file, key)] = layout_elements
            node_ids = {eid: f"n{i}" for i, eid in enumerate(layout_elements)}
            nodes, edges, refs = [], [], []
            for eid, (row, concepts, _, _) in layout_elements.items():
                nodes.append((node_ids[eid], " / ".join(terms[c][0] for c in concepts)))
                refs.append((node_ids[eid], f"[{eid}](#{eid}) · {row[2]} · {row[3]}"))
                if row[1] in node_ids:
                    edges.append((node_ids[row[1]], node_ids[eid], ""))
            blocks.append((file, key, body, generated_block(key, nodes, edges, refs)))

    flows, states, modeled = {}, {}, []
    for file in sorted(docs.glob("*.md")):
        content = texts[file]
        flow_section = re.search(r"^## User Flows\n(.*?)(?=^#{1,2} |\Z)", content.visible, re.M | re.S)
        # No layout references in Behavior, Entry Points or other legacy sections.
        outside = content
        if flow_section:
            outside = MarkdownSource(content[:flow_section.start()] + content[flow_section.end():],
                                     content.visible[:flow_section.start()] + content.visible[flow_section.end():],
                                     content.definitions)
        if any(target in {p for p, _ in layouts} for target, _, _ in resolve(file, outside, required_local=False)):
            fail(file, "prohibited dependency: only User Flows may reference layouts")
        if flow_section is None:
            continue
        flow_body = content.slice(flow_section.start(1), flow_section.end(1))
        modeled.append(file.stem)
        headings = list(re.finditer(r"^### (" + ID + r")$", flow_body.visible, re.M))
        table_rows(flow_body.slice(0, headings[0].start() if headings else len(flow_body)),
                   None, lambda msg: fail(file, f"before flow heading: {msg}"))
        if not headings:
            fail(file, "User Flows needs kebab-case level-three flow headings")
        for i, heading in enumerate(headings):
            key = heading.group(1)
            body = flow_body.slice(heading.end(), headings[i + 1].start() if i + 1 < len(headings) else len(flow_body))
            rows = table_rows(body, STATE_COLUMNS, lambda msg: fail(file, f"{key}: {msg}"),
                              (TRANSITION_COLUMNS,))
            transitions = table_rows(body, TRANSITION_COLUMNS, lambda msg: fail(file, f"{key}: {msg}"),
                                     (STATE_COLUMNS,))
            local = {}
            for idcell, meaning, layout in rows:
                sid = declared_id(idcell)
                if not sid:
                    fail(file, f"invalid state ID {idcell}")
                    continue
                if (file, sid) in states:
                    fail(file, f"duplicate ID {sid}")
                concepts = semantic(file, meaning, {"state"})
                linked = resolve(file, layout)
                target = (linked[0][0], linked[0][1]) if len(linked) == 1 else None
                if layout == "—":
                    boundaries = [(p, a) for p, a, _ in resolve(file, meaning) if p != glossary]
                    if len(boundaries) != 1 or boundaries[0][1] != "behavior" or boundaries[0][0] not in texts or boundaries[0][0].parent != docs:
                        fail(file, f"{sid}: boundary needs one existing behavior spec link")
                elif target not in layouts:
                    fail(file, f"{sid}: unresolved layout {layout}")
                local[sid] = (meaning, target, concepts)
                states[(file, sid)] = (file, key)
            flows[(file, key)] = (body, local, transitions)

    for (file, key), (body, local, transitions) in flows.items():
        nodes, edges, refs = [], [], []
        node_ids = {sid: f"n{i}" for i, sid in enumerate(local)}
        for sid, (meaning, _, concepts) in local.items():
            nodes.append((node_ids[sid], " / ".join(terms[c][0] for c in concepts)))
            refs.append((node_ids[sid], f"[{sid}](#{sid}) · {meaning}"))
        external = {}
        for source, trigger, element, outcome, destination in transitions:
            if source not in local:
                fail(file, f"invalid transition source {source}")
                continue
            action_terms = semantic(file, trigger, {"action", "event"})
            semantic(file, outcome)
            layout_key = local[source][1]
            if element == "—":
                if any(terms[t][1] == "action" for t in action_terms):
                    fail(file, f"{source}: action requires a layout control")
            else:
                linked = resolve(file, element)
                control = linked[0] if len(linked) == 1 else None
                layout = layouts.get(layout_key, {})
                if not control or control[0] != (layout_key or (None,))[0] or control[1] not in layout:
                    fail(file, f"{source}: unresolved control {element} within current layout")
                else:
                    row, _, actions, visible = layout[control[1]]
                    for term in action_terms:
                        if terms[term][1] != "action" or term not in actions:
                            fail(file, f"{source}: trigger {term} is not an action of {control[1]}")
                    if visible and not set(visible).intersection(local[source][2]):
                        fail(file, f"{source}: control {control[1]} is not visible in this state")
            linked = resolve(file, destination)
            target = (linked[0][0], linked[0][1]) if len(linked) == 1 else None
            if target not in flows and target not in states:
                fail(file, f"invalid transition destination {destination}; use a declared state or linked flow")
                continue
            if target == (file, key):
                fail(file, f"ambiguous transition to own flow {key}; use a state")
                continue
            if target[0] == file and target[1] in local:
                dest_node = node_ids[target[1]]
            else:
                if target not in external:
                    dest_node = f"x{len(external)}"
                    external[target] = dest_node
                    target_flow = states.get(target, target)
                    target_states = flows.get(target_flow, (None, {}, None))[1]
                    entry = target_states.get(target[1]) if target in states else next(iter(target_states.values()), None)
                    concepts = entry[2] if entry else []
                    nodes.append((dest_node, " / ".join(terms[c][0] for c in concepts)))
                    refs.append((dest_node, destination))
                dest_node = external[target]
            edges.append((node_ids[source], dest_node, " / ".join(terms[t][0] for t in action_terms)))
        blocks.append((file, key, body, generated_block(key, nodes, edges, refs)))
    expected_keys = {}
    for file, key, _, _ in blocks:
        expected_keys.setdefault(file, set()).add(key)
    for file, content in texts.items():
        # Keep marker comments, but exclude markers shown in literal code blocks.
        unfenced = markdown_fences(content)
        actual = GENERATED.findall(unfenced)
        if len(actual) != len(set(actual)) or set(actual) != expected_keys.get(file, set()):
            fail(file, "generated diagram markers must match declared layouts/flows exactly once")
        # Catch malformed/unpaired markers rather than silently ignoring them.
        if unfenced.count("<!-- ui-diagram:") != 2 * len(actual):
            fail(file, "malformed generated diagram markers")
    updates = {}
    for file, key, body, expected in blocks:
        unfenced = markdown_fences(body)
        matches = [m for m in GENERATED.finditer(body) if m.group(1) == key and unfenced[m.start()] == "<"]
        if len(matches) != 1:
            fail(file, f"{key}: needs one marked generated diagram section")
            continue
        match = matches[0]
        # Only the generated reference table owns pipe rows here. Preserve
        # malformed source of any width; document masks exclude literal examples.
        generated_source = body.slice(match.start() + len(f"<!-- ui-diagram:{key}:start -->\n"),
                                      match.end() - len(f"<!-- ui-diagram:{key}:end -->"))
        table_rows(generated_source, None,
                   lambda msg: fail(file, f"{key}: generated diagram encloses maintained table rows: {msg}"),
                   (("Node", "Reference"),))
        if match.group() != expected:
            if write_diagrams:
                updates.setdefault(file, []).append((body.offset + match.start(), body.offset + match.end(), expected))
            else:
                fail(file, f"stale diagram {key}; run --write-diagrams")
    if not errors and write_diagrams:
        for file, replacements in updates.items():
            content = texts[file]
            for start, end, expected in sorted(replacements, reverse=True):
                content = content[:start] + expected + content[end:]
            file.write_text(content, encoding="utf-8")
    features = sorted(p.stem for p in docs.glob("*.md") if p.name not in {"README.md", "TEMPLATE.md"})
    return errors, {"modeled": modeled, "unmigrated": sorted(set(features) - set(modeled)),
                    "terms": len(terms), "layouts": len(layouts), "flows": len(flows), "states": len(states)}


def impact_report(root, base):
    """Advisory mapping from current and base contracts; include both rename paths."""
    root = Path(root).resolve()
    def git(*args):
        return subprocess.run(["git", "-C", str(root), *args], check=True,
                              capture_output=True).stdout.decode("utf-8")
    # Resolve once, before using the value in further commands. No revision options.
    sha = git("rev-parse", "--verify", "--end-of-options", base + "^{commit}").strip()
    status = git("diff", "--name-status", "-z", "--find-renames", sha, "--").split("\0")
    paths, cursor = set(), 0
    while cursor < len(status) and status[cursor]:
        kind = status[cursor]; cursor += 1
        count = 2 if kind.startswith(("R", "C")) else 1
        paths.update(status[cursor:cursor + count]); cursor += count
    paths.update(p for p in git("ls-files", "--others", "--exclude-standard", "-z").split("\0") if p)
    current = {str(p.relative_to(root)): p.read_text(encoding="utf-8")
               for p in (root / "feature-specs").glob("*.md") if p.name not in {"README.md", "TEMPLATE.md"}}
    old = {}
    for name in git("ls-tree", "-r", "--name-only", sha, "--", "feature-specs").splitlines():
        if name.endswith(".md") and name.count("/") == 1 and Path(name).name not in {"README.md", "TEMPLATE.md"}:
            old[name] = git("show", f"{sha}:{name}")
    mappings = {}
    for name in sorted(set(current) | set(old)):
        owned = set()
        for content in [current.get(name, ""), old.get(name, "")]:
            file = root / name
            for link in LINKS.findall(section(content, "Entry Points", 2) or ""):
                parsed = urlsplit(link)
                if parsed.scheme or parsed.netloc:
                    continue
                target = (file.parent / unquote(parsed.path)).resolve()
                if inside(root, target):
                    owned.add(str(target.relative_to(root)))
            owned.update(match[0] for match in TARGET.findall(section(content, "Test Places", 2) or ""))
        for path in sorted(paths & owned):
            mappings.setdefault(path, []).append(Path(name).stem)
    changed = sorted(p for p in paths if p.startswith(("app/", "scripts/", "gradle/"))
                     or p in {"build.gradle.kts", "settings.gradle.kts", "gradle.properties", "gradlew", "gradlew.bat"})
    return {"base": sha, "changed_implementation_files": changed,
            "affected_contracts": mappings, "unmapped_implementation_files": sorted(set(changed) - set(mappings)),
            "note": "Advisory declared entry-point/test mappings, not semantic coverage or required documentation edits."}


def main(argv=None):
    root = Path(__file__).resolve().parents[1]
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--write-diagrams", action="store_true", help="regenerate marked UI diagram sections")
    parser.add_argument("--base", help="Git commit for an advisory implementation impact report")
    parser.add_argument("--report", type=Path, help="write validation and optional impact JSON (also on failure)")
    args = parser.parse_args([] if argv is None else argv)
    errors, report = validate(root)
    ui_errors, ui_report = validate_ui(root, args.write_diagrams and not errors, check_links=False)
    errors.extend(ui_errors)
    result = {"errors": errors, "test_mappings": report, "ui_pilot": ui_report}
    if args.base:
        try:
            result["impact"] = impact_report(root, args.base)
        except (ValueError, OSError, subprocess.CalledProcessError) as failure:
            errors.append(f"cannot compute impact for base {args.base}: {type(failure).__name__}")
    if args.report:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(json.dumps(result, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    if errors:
        print("\n".join(errors), file=sys.stderr)
        return 1
    print("UI pilot: " + ", ".join(ui_report["modeled"]))
    print("UI unmigrated: " + ", ".join(ui_report["unmigrated"]))
    if "impact" in result:
        print("Advisory implementation impact:")
        print(json.dumps(result["impact"], indent=2, sort_keys=True))
    print("Feature spec references verified (declared functions / missing expectations):")
    for feature, places in report.items():
        counts = [f"{place}={value[0]}/{value[1]}" if value else f"{place}=n/a"
                  for place, value in places.items()]
        print(f"  {feature}: " + ", ".join(counts))
    missing = sum(value[1] for places in report.values() for value in places.values() if value)
    if missing:
        print("Coverage backlog (expected behavior without a declared test):")
        for feature in report:
            content = (root / "feature-specs" / f"{feature}.md").read_text(encoding="utf-8")
            for name, _, body in groups(section(content, "Test Places", 2) or ""):
                for case in (section(body, "Test cases", 4) or "").splitlines():
                    if case.endswith(": missing"):
                        print(f"  {feature}/{name}: {case[2:-len(': missing')]}")
    print(f"{len(report)} features; {missing} explicit coverage gaps. No tests or bank requests executed.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
