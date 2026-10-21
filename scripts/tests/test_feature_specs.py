"""Contract checker regressions using an isolated synthetic repository."""

import importlib.util
from contextlib import redirect_stderr, redirect_stdout
import io
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch


SPEC = importlib.util.spec_from_file_location(
    "feature_specs", Path(__file__).resolve().parents[1] / "check-feature-specs.py"
)
CHECKER = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(CHECKER)


class FeatureSpecsTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        self.docs = self.root / "feature-specs"
        self.docs.mkdir()
        self.tests = self.root / "tests"
        self.tests.mkdir()
        self.test_file = self.tests / "ExampleTest.kt"
        self.test_file.write_text('class ExampleTest {\n @Test fun works() {}\n fun helper() {}\n}\n')
        (self.docs / "README.md").write_text(
            "# Specs\n\n## Test Places\n\n### unit (local behavior)\n\n"
            "#### Description\n\nLocal tests.\n\n#### Path Ownership Rules\n\n"
            "- `tests`\n\n## Feature Index\n\n- [example](example.md)\n"
        )
        (self.docs / "TEMPLATE.md").write_text("# Template\n")
        self.feature = self.docs / "example.md"
        parts = ["# Example\n"]
        for title in CHECKER.SECTIONS:
            body = "Contract."
            if title == "Entry Points":
                body = "- [Source](../tests/ExampleTest.kt)"
            if title == "Test Places":
                body = ("### unit (local behavior)\n\n#### Description\n\nLocal checks.\n\n"
                        "#### Test cases\n\n- Preserves behavior: tests/ExampleTest.kt:works\n"
                        "- Additional expectation: missing")
            parts.append(f"\n## {title}\n\n{body}\n")
        self.feature.write_text("".join(parts))
        (self.docs / "TEMPLATE.md").write_text(self.feature.read_text())

    def replace(self, before, after):
        self.feature.write_text(self.feature.read_text().replace(before, after))

    def errors(self):
        return "\n".join(CHECKER.validate(self.root)[0])

    def test_valid_targets_and_missing_expectations_are_reported(self):
        errors, report = CHECKER.validate(self.root)
        self.assertEqual([], errors)
        self.assertEqual((1, 1), report["example"]["unit"])

    def test_cli_uses_one_visible_link_validator_for_legacy_specs(self):
        with self.feature.open('a') as file:
            file.write('\n`[literal](absent.md)` <!-- [hidden](absent.md) -->\n'
                       '[broken][target]\n[target]: absent.md\n')
        with patch.object(CHECKER, '__file__', str(self.root / 'scripts/check-feature-specs.py')):
            error = io.StringIO()
            with redirect_stderr(error):
                self.assertEqual(1, CHECKER.main())
        self.assertEqual(1, error.getvalue().count('broken or outside-repository link absent.md'))

    def test_missing_function_and_unannotated_helper_are_rejected(self):
        self.replace(":works", ":absent,helper")
        self.assertIn("missing @Test fun tests/ExampleTest.kt:absent", self.errors())
        self.assertIn("missing @Test fun tests/ExampleTest.kt:helper", self.errors())

    def test_comments_and_literal_fake_declarations_do_not_count(self):
        self.test_file.write_text('/*\n @Test fun works() {}\n*/\nval text = """\n @Test fun works() {}\n"""')
        self.assertIn("missing @Test fun", self.errors())

    def test_wrong_place_and_outside_repository_target_are_rejected(self):
        other = self.root / "other"
        other.mkdir()
        (other / "ExampleTest.kt").write_text(self.test_file.read_text())
        self.replace("tests/ExampleTest.kt:works", "other/ExampleTest.kt:works")
        self.assertIn("does not belong to unit", self.errors())
        self.replace("other/ExampleTest.kt:works", "../ExampleTest.kt:works")
        self.assertIn("outside-repository test file", self.errors())

    def test_stale_index_broken_links_and_missing_test_file_fail(self):
        self.feature.rename(self.docs / "renamed.md")
        self.test_file.unlink()
        self.assertIn("Feature Index must list every spec exactly once", self.errors())
        self.assertIn("broken or outside-repository link", self.errors())
        self.assertIn("missing or outside-repository test file", self.errors())

    def test_duplicate_place_and_mismatched_heading_fail(self):
        self.replace("### unit (local behavior)", "### unit (different behavior)")
        self.assertIn("heading must match the catalog", self.errors())
        with self.feature.open("a") as file:
            file.write("\n## Test Places\n\n### unit (local behavior)\n")
        self.assertIn("required sections must appear once", self.errors())

    def test_missing_place_and_duplicate_target_fail(self):
        self.replace("### unit (local behavior)", "### other (local behavior)")
        self.assertIn("Test Places must include every catalog entry exactly once", self.errors())
        self.replace("### other (local behavior)", "### unit (local behavior)")
        self.replace("- Additional expectation: missing", "- Repeated target: tests/ExampleTest.kt:works")
        self.assertIn("duplicate target", self.errors())

    def test_overlapping_path_ownership_fails(self):
        readme = self.docs / "README.md"
        readme.write_text(readme.read_text().replace(
            "## Feature Index", "### other (overlapping behavior)\n\n"
            "#### Path Ownership Rules\n\n- `tests`\n\n## Feature Index"))
        self.assertIn("overlapping test roots", self.errors())

    def test_empty_behavior_and_linked_test_target_fail(self):
        self.replace("- Preserves behavior: tests/ExampleTest.kt:works",
                     "- : tests/ExampleTest.kt:works")
        self.assertIn("test case needs a behavior expectation", self.errors())
        self.replace("- : tests/ExampleTest.kt:works", "- Preserves behavior: [test](../tests/ExampleTest.kt)")
        self.assertIn("invalid test target", self.errors())

    def test_not_covered_cannot_have_test_cases(self):
        self.replace("#### Test cases", "#### Status\n\nNot covered\n\n#### Test cases")
        self.assertIn("non-applicability needs only Description and Status", self.errors())

    def test_non_applicable_place_is_allowed(self):
        self.replace("#### Test cases\n\n- Preserves behavior: tests/ExampleTest.kt:works\n"
                     "- Additional expectation: missing", "#### Status\n\nNot covered")
        errors, report = CHECKER.validate(self.root)
        self.assertEqual([], errors)
        self.assertIsNone(report["example"]["unit"])

    def test_nested_kotlin_comments_cannot_declare_coverage(self):
        self.test_file.write_text('/* outer /* inner */\n @Test fun works() {}\n*/\n')
        self.assertIn("missing @Test fun", self.errors())

    def test_junit_arguments_and_intervening_annotations_are_valid(self):
        self.test_file.write_text('class ExampleTest {\n @Test(timeout = 1000)\n'
                                  ' @Suppress("unused")\n fun works() {}\n}\n')
        self.assertEqual("", self.errors())

    def test_malformed_test_place_heading_is_not_silently_ignored(self):
        self.replace("### unit (local behavior)", "### invalid\n\n### unit (local behavior)")
        self.assertIn("invalid test-place heading", self.errors())

    def test_absolute_test_target_is_not_repository_relative(self):
        self.replace("tests/ExampleTest.kt:works", f"{self.test_file}:works")
        self.assertIn("repository-relative", self.errors())

    def test_template_catalog_drift_is_rejected(self):
        template = self.docs / "TEMPLATE.md"
        template.write_text(template.read_text().replace(
            "### unit (local behavior)", "### unit (stale behavior)"))
        self.assertIn("TEMPLATE.md: unit heading must match the catalog", self.errors())

    def test_cli_reports_actionable_gaps_and_rejects_broken_references(self):
        with patch.object(CHECKER, "__file__", str(self.root / "scripts/check-feature-specs.py")):
            output = io.StringIO()
            with redirect_stdout(output):
                self.assertEqual(0, CHECKER.main())
            self.assertIn("example/unit: Additional expectation", output.getvalue())
            self.replace(":works", ":absent")
            error = io.StringIO()
            with redirect_stderr(error):
                self.assertEqual(1, CHECKER.main())
            self.assertIn("missing @Test fun", error.getvalue())

    def test_stale_generated_links_do_not_block_source_validation(self):
        self.replace('## Entry Points', '## User Flows\n\n'
            '<!-- ui-diagram:example:start -->\n[Old state](#removed)\n'
            '[Old layout](ui/removed.md#old)\n<!-- ui-diagram:example:end -->\n\n## Entry Points')
        # UI validation owns generated staleness; the legacy pass must allow it
        # to regenerate after maintained rows remove a state or layout.
        self.assertEqual('', self.errors())

    def test_malformed_legacy_url_retains_cli_errors_and_test_mappings(self):
        self.replace('Contract.', 'Contract. [broken](https://[)')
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
        self.assertEqual({'example': {'unit': [1, 1]}}, retained['test_mappings'])
        self.assertEqual(['example'], retained['ui_pilot']['unmigrated'])
        self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_optional_user_flows_must_follow_behavior(self):
        self.replace('## Entry Points', '## User Flows\n\nPilot.\n\n## Entry Points')
        self.assertEqual('', self.errors())
        self.replace('## User Flows\n\nPilot.\n\n', '')
        self.replace('## Invariants', '## User Flows\n\nPilot.\n\n## Invariants')
        self.assertIn('required sections must appear once', self.errors())

    def test_invalid_decoded_legacy_path_retains_cli_errors_and_test_mappings(self):
        self.replace('../tests/ExampleTest.kt)', 'missing%00.md)')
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
        self.assertEqual({'example': {'unit': [1, 1]}}, retained['test_mappings'])
        self.assertEqual(['example'], retained['ui_pilot']['unmigrated'])
        self.assertEqual(before, {p: p.read_bytes() for p in before})

    def test_overlong_legacy_path_retains_cli_errors_and_test_mappings(self):
        link = 'x' * 300 + '.md'
        self.replace('Contract.', f'Contract. [broken]({link})')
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
        self.assertEqual({'example': {'unit': [1, 1]}}, retained['test_mappings'])
        self.assertEqual(['example'], retained['ui_pilot']['unmigrated'])
        self.assertEqual(before, {p: p.read_bytes() for p in before})


if __name__ == "__main__":
    unittest.main()
