#!/usr/bin/env python3
"""Generate capture instrumentation in a disposable, offline checkout.

Only shared, checked transforms belong here. Chapter direction belongs in fixtures.
"""
import argparse
import json
import re
import shutil
from pathlib import Path
from capture_localization import catalogue, localize_fixture

ROOT = Path(__file__).resolve().parents[1]
TESTS = Path('app/src/androidTest/java/com/santacruz/modern')


class PreparationError(ValueError):
    pass


def kotlin_code(source):
    """Mask Kotlin comments/literals without changing offsets or line boundaries."""
    chars = list(source)
    i = 0
    while i < len(source):
        start = i
        if source.startswith('//', i):
            i = source.find('\n', i)
            if i < 0:
                i = len(source)
        elif source.startswith('/*', i):
            depth = 1
            i += 2
            while i < len(source) and depth:
                if source.startswith('/*', i):
                    depth += 1
                    i += 2
                elif source.startswith('*/', i):
                    depth -= 1
                    i += 2
                else:
                    i += 1
            if depth:
                raise PreparationError('Unterminated Kotlin comment')
        elif source.startswith('"""', i):
            end = source.find('"""', i + 3)
            if end < 0:
                raise PreparationError('Unterminated Kotlin raw string')
            i = end + 3
        elif source[i] in ('"', "'"):
            quote = source[i]
            i += 1
            while i < len(source):
                if source[i] == '\\':
                    i += 2
                elif source[i] == quote:
                    i += 1
                    break
                else:
                    i += 1
            else:
                raise PreparationError('Unterminated Kotlin literal')
        else:
            i += 1
            continue
        for j in range(start, i):
            if chars[j] != '\n':
                chars[j] = ' '
    return ''.join(chars)


def closing(code, opening, left='{', right='}'):
    depth = 0
    for pos in range(opening, len(code)):
        if code[pos] == left:
            depth += 1
        elif code[pos] == right:
            depth -= 1
            if depth == 0:
                return pos
    raise PreparationError(f'Unbalanced Kotlin {left}{right}')


def replace_once(source, old, new, label):
    count = source.count(old)
    if count != 1:
        raise PreparationError(f'{label}: expected one supported anchor, found {count}')
    return source.replace(old, new, 1)


INTERACTIONS = {
    'performClick': 'showcaseClick',
    'performTextInput': 'showcaseTextInput',
    'performTextReplacement': 'showcaseTextReplacement',
    'performTextClearance': 'showcaseTextClearance',
    'performImeAction': 'showcaseImeAction',
    'performScrollTo': 'showcaseScrollTo',
    'performScrollToNode': 'showcaseScrollToNode',
    'performScrollToIndex': 'showcaseScrollToIndex',
    'performGlobalAction': 'showcaseGlobalAction',
    'onBackPressed': 'showcaseBackPressed',
}


def instrument_interactions(source):
    code = kotlin_code(source)
    edits = []
    for match in re.finditer(r'\.\s*(' + '|'.join(INTERACTIONS) + r')\s*(?=\()', code):
        edits.append((match.start(1), match.end(1), INTERACTIONS[match.group(1)]))
    for start, end, replacement in reversed(edits):
        source = source[:start] + replacement + source[end:]
    return source


def instrument_fixture(source, name, methods):
    """Wrap test bodies so finish precedes every @After and rule teardown."""
    code = kotlin_code(source)
    declaration = list(re.finditer(r'\bclass\s+' + re.escape(name) + r'\s*\{', code))
    if len(declaration) != 1:
        raise PreparationError(f'{name}: unsupported fixture declaration')
    tests = list(re.finditer(r'@(?:org\.junit\.)?Test\s+fun\s+(\w+)\s*\(\s*\)\s*(?::\s*Unit\s*)?([={])', code))
    found = {match.group(1) for match in tests}
    if not methods <= found:
        raise PreparationError(f'{name}: missing/unsupported @Test methods: {sorted(methods - found)}')
    edits = []
    for match in tests:
        body = match.end() - 1
        if code[body] == '{':
            end = closing(code, body)
            original = source[body + 1:end]
        else:
            # Expression-bodied fixture helpers are supported through balanced calls/lambdas.
            end = body + 1
            stack = []
            for end in range(body + 1, len(code)):
                char = code[end]
                if char == '\n' and not stack:
                    break
                if char in '({[':
                    stack.append(char)
                elif char in ')}]':
                    if not stack:
                        raise PreparationError(f'{name}: unsupported expression body')
                    stack.pop()
            original = source[body + 1:end].strip()
            end -= 1  # Replacement below includes a block's closing brace.
        wrapped = ('{\n        ShowcaseScript.enterTest()\n        try {\n' + original +
                   '\n        } catch (failure: Throwable) {\n'
                   '            ShowcaseScript.fail(failure)\n            throw failure\n'
                   '        } finally { ShowcaseScript.finish() }\n    }')
        edits.append((body, end + 1, wrapped))
    # An outer rule starts before fixture setup, and verifies teardown also succeeded.
    offset = declaration[0].end()
    edits.append((offset, offset, '\n    @get:org.junit.Rule(order = Int.MIN_VALUE)\n'
                  '    val showcaseLifecycle = ShowcaseScript.lifecycleRule()\n'))
    for start, end, replacement in sorted(edits, reverse=True):
        source = source[:start] + replacement + source[end:]
    return instrument_interactions(source)


OFFLINE_FACTORY = '''

// Generated only in this disposable checkout. Explicit fake transport; no bank access.
private fun showcaseFirstUseClient(context: android.content.Context): com.santacruz.modern.network.MobileBankClient =
    com.santacruz.modern.network.MobileBankClient(
        configuration = com.santacruz.modern.network.ClientSigningConfiguration("fictional-showcase", "fictional-key"),
        device = com.santacruz.modern.network.DeviceIdentity("fictional-device", "Pixel", "Google", "Android"),
        transport = com.santacruz.modern.network.BankTransport {
            error("The first-use capture fixture cannot contact a bank")
        },
        tokenCode = { _, _, _ -> null },
        tokenRecoveryMarker = { null })

private object ShowcaseFirstUseTokenStore : com.santacruz.modern.security.TokenStore {
    override fun read(): com.santacruz.modern.security.TokenRecord? = null
    override fun write(record: com.santacruz.modern.security.TokenRecord) { error("First-use cannot enroll a token") }
    override fun clear() { error("First-use cannot revoke a token") }
}
'''


def prepare(root, output):
    root, output = root.resolve(), output.resolve()
    if output == root or root in output.parents or output in root.parents:
        raise PreparationError('Capture checkout must be outside source, without overlapping paths')
    if output.exists():
        raise PreparationError('Refusing to replace an existing capture checkout')
    policy_path = root / 'scripts/capture/video-scripts.json'
    policy = json.loads(policy_path.read_text())
    classes = {}
    for chapter in policy['chapters']:
        for scene in chapter['scenes']:
            if not all(re.fullmatch(r'[A-Za-z_]\w*', scene[key]) for key in ('class', 'method')):
                raise PreparationError('Unsupported scene class/method identifier')
            classes.setdefault(scene['class'], set()).add(scene['method'])
    # Validate every source and transform before creating an output directory.
    activity_path = Path('app/src/main/java/com/santacruz/modern/MainActivity.kt')
    activity = (root / activity_path).read_text()
    activity = replace_once(activity, 'window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)',
                            'window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)', 'capture window protection')
    activity = replace_once(activity, 'LiveBankScreen(onExit = { finish() })',
                            'LiveBankScreen(onExit = { finish() }, clientFactory = ::showcaseFirstUseClient, '
                            'tokenStoreFactory = { ShowcaseFirstUseTokenStore })', 'first-use offline factory')
    generated = {activity_path: activity + OFFLINE_FACTORY}
    # The current credential and token surfaces use independent secure dialogs.
    # Clearing only MainActivity's window flag leaves their recorded pixels black.
    bank_path = Path('app/src/main/java/com/santacruz/modern/ui/LiveBankScreen.kt')
    if (root / bank_path).is_file():
        bank = (root / bank_path).read_text()
        bank = replace_once(bank,
                            'securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn',
                            'securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOff',
                            'capture token dialog protection')
        bank = replace_once(bank, 'securePolicy = SecureFlagPolicy.SecureOn',
                            'securePolicy = SecureFlagPolicy.SecureOff',
                            'capture credential dialog protection')
        if re.search(r'\bSecureFlagPolicy\s*\.\s*SecureOn\b', kotlin_code(bank)):
            raise PreparationError('Unsupported additional secure dialog in capture source')
        generated[bank_path] = bank
    helpers = {path.name: path for path in (root / 'scripts/capture').glob('*.kt')}
    localization = catalogue(root)
    for name, methods in classes.items():
        path = helpers.get(name + '.kt', root / TESTS / (name + '.kt'))
        if not path.is_file():
            raise PreparationError(f'Missing capture fixture: {name}')
        generated[TESTS / path.name] = instrument_fixture(
            localize_fixture(path.read_text(), localization['fixtures']), name, methods)
    # Shared production-test navigation must obey capture markers/quiet setup too.
    support = root / TESTS / 'SpanishTestTheme.kt'
    if support.exists():
        support_source = support.read_text().replace('Locale.forLanguageTag("es-DO")', 'ShowcaseLocale.locale')
        support_source = support_source.replace('setLocale(locale)', 'setLocale(ShowcaseLocale.locale)')
        support_source = support_source.replace('val host = LocalContext.current',
            'com.santacruz.modern.i18n.DisplayLocale.current = locale\n    val host = LocalContext.current')
        generated[TESTS / support.name] = instrument_interactions(support_source)
    def ignore(directory, names):
        excluded = {'.git', '.gradle', '.kotlin', 'build', 'distribution', 'media-work', '__pycache__'}
        # Private integration material must never enter a fictional capture APK.
        return [name for name in names if name in excluded or name in ('bank-integration.json', 'client-config.json')
                or name.startswith('.env') or Path(name).suffix in ('.jks', '.keystore', '.p12')
                or Path(directory, name).is_symlink()]
    try:
        shutil.copytree(root, output, ignore=ignore)
        for name, path in helpers.items():
            source = path.read_text()
            if name not in ('ShowcaseScript.kt', 'ShowcasePacing.kt'):
                source = instrument_interactions(source)
            (output / TESTS / name).write_text(source)
        for path, source in generated.items():
            (output / path).write_text(source)
        assets = output / 'app/src/androidTest/assets'
        assets.mkdir(parents=True, exist_ok=True)
        shutil.copy2(policy_path, assets / 'showcase-script.json')
        (assets / 'showcase-localization.json').write_text(json.dumps(localization, ensure_ascii=False) + '\n')
        (output / '.showcase-capture.json').write_text(json.dumps({'format': 1, 'source': str(root), 'fictional': True}) + '\n')
    except Exception:
        if output.exists():
            shutil.rmtree(output)
        raise
    return output


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    try:
        print(prepare(ROOT, args.output))
    except (PreparationError, OSError, KeyError, json.JSONDecodeError) as error:
        parser.exit(1, f'Capture preparation failed: {error}\n')


if __name__ == '__main__':
    main()
