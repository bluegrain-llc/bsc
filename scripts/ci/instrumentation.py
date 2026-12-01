"""Parse raw AndroidJUnitRunner status, preserving failures and assumption skips."""
import re
import json
import math
import xml.etree.ElementTree as ET


def shard(selected, index, count, timings=None, split_classes=(), test_timings=None):
    """Balance classes, optionally splitting independent methods of large classes."""
    if count < 1 or not 0 <= index < count:
        raise ValueError('Use a positive shard count and an index within that count.')
    classes = {}
    for test in selected:
        name = test.split('#')[0]
        classes.setdefault(test if name in split_classes else name, []).append(test)
    if count > len(classes):
        raise ValueError('Each shard must contain at least one test class.')
    loads = [0] * count
    assignments = {}
    weights = {}
    for name, tests in classes.items():
        measured = (timings or {}).get(name.split('#')[0])
        method_costs = [(test_timings or {}).get(test) for test in tests]
        if any(cost is not None and (not math.isfinite(cost) or cost <= 0) for cost in method_costs):
            raise ValueError('Test duration weights must be finite and positive.')
        weights[name] = (sum(method_costs) if all(cost is not None for cost in method_costs) else
                         measured['seconds'] * len(tests) / measured['methods']
                         if measured else len(tests) * (2 if timings else 1))
        if not math.isfinite(weights[name]) or weights[name] <= 0:
            raise ValueError('Test duration weights must be finite and positive.')
    for name in sorted(classes, key=lambda name: (-weights[name], name)):
        target = min(range(count), key=lambda target: loads[target])
        assignments[name] = target
        loads[target] += weights[name]
    return [test for test in selected if assignments[test if test.split('#')[0] in split_classes else test.split('#')[0]] == index]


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
    timings = {}
    bundle = {}
    field = None
    for line in output.splitlines():
        match = re.match(r'INSTRUMENTATION_STATUS: ([^=]+)=(.*)', line)
        if match:
            field = match[1]
            bundle[field] = match[2]
            if field == 'ciTiming':
                timing = json.loads(match[2])
                seconds = timing['milliseconds'] / 1000
                if not math.isfinite(seconds) or seconds < 0:
                    raise ValueError('Invalid instrumentation duration.')
                timings[(timing['classname'], timing['name'])] = seconds
        elif line.startswith('INSTRUMENTATION_STATUS_CODE: '):
            code = int(line.split(':', 1)[1])
            if code <= 0 and 'test' in bundle and 'class' in bundle:
                cases.append(dict(classname=bundle['class'], name=bundle['test'],
                    outcome='passed' if code == 0 else 'skipped' if code in (-3, -4) else 'failed', stack=bundle.get('stack', '')))
            bundle = {}
            field = None
        elif field == 'stack':
            bundle[field] += '\n' + line
    for case in cases:
        key = (case['classname'], case['name'])
        if key in timings:
            case['seconds'] = timings[key]
    return cases


def junit(cases, path):
    root = ET.Element('testsuite', tests=str(len(cases)), failures=str(sum(c['outcome'] == 'failed' for c in cases)),
        skipped=str(sum(c['outcome'] == 'skipped' for c in cases)))
    for c in cases:
        node = ET.SubElement(root, 'testcase', classname=c['classname'], name=c['name'])
        if 'seconds' in c:
            node.set('time', str(c['seconds']))
        if c['outcome'] != 'passed':
            ET.SubElement(node, 'failure' if c['outcome'] == 'failed' else 'skipped').text = c['stack']
    ET.ElementTree(root).write(path, encoding='utf-8', xml_declaration=True)
