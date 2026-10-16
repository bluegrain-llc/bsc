#!/usr/bin/env python3
"""Audit distributable source files, without echoing credential contents."""
from pathlib import Path
import argparse,json,subprocess,re
p=argparse.ArgumentParser();p.add_argument('--private-config',type=Path);a=p.parse_args()
root=Path(__file__).resolve().parents[1]
tracked=subprocess.check_output(['git','ls-files','-z'],cwd=root).decode().split('\0')
values=list(json.loads(a.private_config.read_text()).values()) if a.private_config else []
count=0
for name in filter(None,tracked):
 path=root/name
 assert path.is_file(),f'Missing tracked file: {name}'
 assert not name.startswith(('research/apk/','research/original-runtime/','research/public/')),f'Original material: {name}'
 assert path.suffix.lower() not in ('.apk','.aab','.zip','.jks','.p12','.keystore'),f'Excluded binary: {name}'
 assert path.name not in ('local.properties','bank-integration.json','client-config.json','sideload-integration.json','build-environment.json')
 assert not any(x in path.parts for x in ('build','.gradle','.kotlin','__pycache__'))
 raw=path.read_bytes()
 assert not any(str(value).encode() in raw for value in values),f'Private configuration found: {name}'
 assert not re.search(rb'-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----',raw),f'Private key in {name}'
 count+=1
print(f'Snapshot audit passed: {count} tracked source/tooling/test/documentation files; no excluded binaries, original material or private configuration values.')
