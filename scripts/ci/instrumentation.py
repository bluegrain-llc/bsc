"""Parse raw AndroidJUnitRunner status, preserving failures and assumption skips."""
import re
import xml.etree.ElementTree as ET


def shard(selected, index, count):
    """Balance whole classes by method count, keeping their process state together."""
    if count < 1 or not 0 <= index < count:
        raise ValueError('Use a positive shard count and an index within that count.')
    classes = {}
    for test in selected:
        classes.setdefault(test.split('#')[0], []).append(test)
    if count > len(classes):
        raise ValueError('Each shard must contain at least one test class.')
    loads = [0] * count
    assignments = {}
    for name in sorted(classes, key=lambda name: (-len(classes[name]), name)):
        target = min(range(count), key=lambda target: loads[target])
        assignments[name] = target
        loads[target] += len(classes[name])
    return [test for test in selected if assignments[test.split('#')[0]] == index]


def batches(selected, api):
    """Keep normal test classes together; isolate the legacy native PDF process state."""
    isolated = {'StatementPdfTest', 'StatementSavingScreenTest', 'StatementsScreenTest'} if api < 28 else set()
    result = []
    classes = {}
    for test in selected:
        name = test.split('#')[0]
        if name in isolated:
            result.append([test])
        elif name in classes:
            result[classes[name]].append(test)
        else:
            classes[name] = len(result)
            result.append([test])
    return result


def results(output):
    cases = []
    bundle = {}
    field = None
    for line in output.splitlines():
        match = re.match(r'INSTRUMENTATION_STATUS: ([^=]+)=(.*)', line)
        if match:
            field = match[1]
            bundle[field] = match[2]
        elif line.startswith('INSTRUMENTATION_STATUS_CODE: '):
            code = int(line.split(':', 1)[1])
            if code <= 0 and 'test' in bundle and 'class' in bundle:
                cases.append(dict(classname=bundle['class'], name=bundle['test'],
                    outcome='passed' if code == 0 else 'skipped' if code in (-3, -4) else 'failed', stack=bundle.get('stack', '')))
            bundle = {}
            field = None
        elif field == 'stack':
            bundle[field] += '\n' + line
    return cases


def junit(cases, path):
    root = ET.Element('testsuite', tests=str(len(cases)), failures=str(sum(c['outcome'] == 'failed' for c in cases)),
        skipped=str(sum(c['outcome'] == 'skipped' for c in cases)))
    for c in cases:
        node = ET.SubElement(root, 'testcase', classname=c['classname'], name=c['name'])
        if c['outcome'] != 'passed':
            ET.SubElement(node, 'failure' if c['outcome'] == 'failed' else 'skipped').text = c['stack']
    ET.ElementTree(root).write(path, encoding='utf-8', xml_declaration=True)
