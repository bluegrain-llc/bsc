"""Only recognized website inputs may bypass Android verification."""
import re
import subprocess


def website_path(path):
    return path.startswith(('src/', 'docs/', 'website/')) or path in {
        'scripts/build.py', 'scripts/check.py', 'scripts/translation_catalog.py',
    }


def changed_paths(base, source):
    if not all(re.fullmatch('[0-9a-f]{40}', value or '') and value != '0' * 40
               for value in [base, source]):
        return None
    result = subprocess.run(['git', 'diff', '--name-only', '--no-renames', '-z', base, source],
                            capture_output=True, check=True)
    return result.stdout.decode().rstrip('\0').split('\0') if result.stdout else []


def selection(event, extended, base, source):
    # Explicit checks and release candidates always retain the full Android gate.
    if extended or event not in ('pull_request', 'push'):
        return dict(android=True, website=True)
    paths = changed_paths(base, source)
    if not paths:
        return dict(android=True, website=True)
    return dict(android=not all(map(website_path, paths)), website=any(map(website_path, paths)))
