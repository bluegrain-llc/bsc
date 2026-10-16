#!/usr/bin/env python3
"""Validate feature contracts and declared Kotlin JUnit targets; no bank access."""

from pathlib import Path
import re
import sys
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
                      text, re.MULTILINE | re.DOTALL)
    return match.group(1).strip() if match else None


def groups(text):
    matches = list(HEADINGS.finditer(text))
    return [(m.group(1), m.group(0)[4:],
             text[m.end():matches[i + 1].start() if i + 1 < len(matches) else len(text)])
            for i, m in enumerate(matches)]


def inside(root, path):
    return path.resolve().is_relative_to(root.resolve())


def validate(root):
    root = Path(root).resolve()
    directory = root / "feature-specs"
    errors, report = [], {}
    readme = directory / "README.md"
    if not readme.is_file():
        return ["feature-specs/README.md is missing"], report

    def fail(file, message):
        errors.append(f"{file.relative_to(root)}: {message}")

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
        for link in LINKS.findall(content):
            parsed = urlsplit(link)
            if parsed.scheme or parsed.netloc or not parsed.path:
                continue
            target = file.parent / unquote(parsed.path)
            if not inside(root, target) or not target.exists():
                fail(file, f"broken or outside-repository link {link}")
        if file == readme:
            continue
        is_template = file.name == "TEMPLATE.md"
        if not is_template and not re.fullmatch(r"[a-z][a-z0-9]*(?:-[a-z0-9]+)*", file.stem):
            fail(file, "filename must be kebab-case")
        if re.search(r"^.*Feature ID\s*:", content, re.MULTILINE | re.IGNORECASE):
            fail(file, "feature identity comes from the filename")
        if re.findall(r"^## (.+)$", content, re.MULTILINE) != list(SECTIONS):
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


def main():
    root = Path(__file__).resolve().parents[1]
    errors, report = validate(root)
    if errors:
        print("\n".join(errors), file=sys.stderr)
        return 1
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
    sys.exit(main())
