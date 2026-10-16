#!/usr/bin/env python3
"""Check packaged variant boundaries, manifests and signatures without exposing configuration."""
from pathlib import Path
import json,os,subprocess,xml.etree.ElementTree as ET,zipfile
ROOT=Path(__file__).resolve().parents[1];A='{http://schemas.android.com/apk/res/android}'
sdk=Path(os.environ.get('ANDROID_HOME',str(Path.home()/'.local/share/santacruz-tools/android-sdk')))
certs=[]
for edition in ('demo','live'):
 apk=ROOT/f'app/build/outputs/apk/{edition}/app-{edition}.apk'
 manifest=ROOT/f'app/build/intermediates/merged_manifests/{edition}/process{edition.title()}Manifest/AndroidManifest.xml'
 tree=ET.parse(manifest).getroot();app=tree.find('application')
 assert tree.get('package')=='com.santacruz.modern'+('.demo' if edition=='demo' else '')
 assert app.get(A+'debuggable','false')=='false'
 assert app.get(A+'allowBackup')=='false' and app.get(A+'usesCleartextTraffic')=='false'
 assert not tree.findall('instrumentation')
 activities=app.findall('activity');names={x.get(A+'name') for x in activities}
 if edition=='demo':
  assert 'com.santacruz.modern.MainActivity' not in names
  assert 'android.permission.INTERNET' not in {x.get(A+'name') for x in tree.findall('uses-permission')}
 else:assert not any('DemoActivity' in x for x in names)
 with zipfile.ZipFile(apk) as z:
  present='assets/bank-integration.json' in z.namelist()
  assert present==(edition=='live'), 'Wrong integration credential boundary'
  assert not any(x.startswith(('assets/www/','assets/statements/')) for x in z.namelist())
  if present:
   value=json.loads(z.read('assets/bank-integration.json'));assert set(value)=={'appId','signingSecret'}
 verify=subprocess.run([str(sdk/'build-tools/36.0.0/apksigner'),'verify','--verbose','--print-certs',str(apk)],capture_output=True,text=True,check=True)
 cert=next(x for x in verify.stdout.splitlines() if 'certificate SHA-256 digest:' in x);certs.append(cert)
 subprocess.run([str(sdk/'build-tools/36.0.0/zipalign'),'-c','-P','16','4',str(apk)],check=True)
 print(edition+': signed, non-debuggable, variant isolation and ZIP alignment passed; '+cert)
assert certs[0]==certs[1]
# Even when a live build has staged shared values, Play/debug must not inherit them.
for edition in ('release','debug'):
 paths=list((ROOT/f'app/build/outputs/apk/{edition}').glob('*.apk'))
 if paths:
  with zipfile.ZipFile(paths[0]) as z:assert 'assets/bank-integration.json' not in z.namelist(),f'{edition} inherited sideload configuration'
print('Play/debug outputs did not inherit the sideload configuration.')
