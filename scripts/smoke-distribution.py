#!/usr/bin/env python3
"""Exercise signed demo and live startup on a fresh explicit emulator, with networking off.

Installs both packages. Never clears existing data, enters personal credentials,
or sends bank operations. Use a disposable emulator with English system locale.
"""
import argparse,json,re,subprocess,time,xml.etree.ElementTree as ET
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('--serial',required=True);p.add_argument('--output',type=Path,required=True);a=p.parse_args()
assert re.fullmatch(r'emulator-\d+',a.serial),'Select an explicit emulator'
a.output.mkdir(parents=True,exist_ok=True)
root=Path(__file__).resolve().parents[1];adb=Path.home()/'.local/share/santacruz-tools/android-sdk/platform-tools/adb';base=[str(adb),'-s',a.serial]
def run(*cmd):return subprocess.check_output(base+list(cmd),text=True)
def shell(*cmd):return run('shell',*cmd)
def tree():
 shell('uiautomator','dump','/sdcard/distribution-smoke.xml')
 return ET.fromstring(shell('cat','/sdcard/distribution-smoke.xml'))
def text(t):return [n for n in tree().iter('node') if n.get('text')==t or n.get('content-desc')==t]
def tap(t,scroll=False):
 for _ in range(40 if scroll else 1):
  nodes=text(t)
  if nodes:
   n=nodes[0];v=list(map(int,re.findall(r'\d+',n.get('bounds'))));shell('input','tap',str((v[0]+v[2])//2),str((v[1]+v[3])//2));time.sleep(.8);return
  shell('input','swipe','540','1900','540','600','450');time.sleep(.3)
 raise AssertionError('Missing native UI action: '+t)
for edition in ('demo','live'):run('install','-r',str(root/f'app/build/outputs/apk/{edition}/app-{edition}.apk'))
shell('svc','wifi','disable');shell('svc','data','disable');shell('wm','dismiss-keyguard')
for edition in ('demo','live'):
 package='com.santacruz.modern'+('.demo' if edition=='demo' else '')
 activity='DemoActivity' if edition=='demo' else 'MainActivity'
 shell('am','start','-W','-n',package+'/com.santacruz.modern.'+activity)
 if text('Read terms and conditions'):
  tap('Read terms and conditions');shell('input','keyevent','4');time.sleep(.8)
  nodes=[n for n in tree().iter('node') if n.get('checkable')=='true' and n.get('enabled')=='true']
  assert nodes, 'Terms checkbox must become enabled only after opening terms'
  v=list(map(int,re.findall(r'\d+',nodes[0].get('bounds'))));shell('input','tap',str((v[0]+v[2])//2),str((v[1]+v[3])//2))
  tap('Continue',True)
 if edition=='live':
  if text('Enable SMS assistance'):tap('Enable SMS assistance',True)
  state=tree();labels=[n.get('text') for n in state.iter('node')]
  assert any('username' in (t or '').lower() for t in labels),labels
  assert not any('demo' in (t or '').lower() for t in labels)
 else:
  state=tree();labels=[n.get('text') for n in state.iter('node')]
  if not any('Mariana' in (t or '') for t in labels):
   tap('Explore with test data',True)
  # The downloaded demo must reveal only fictional balances and privacy controls.
  state=tree();labels=[n.get('text') for n in state.iter('node')]
  assert any('Mariana' in (t or '') for t in labels),labels
  assert any('DOP' in (t or '') for t in labels)
 (a.output/f'{edition}-startup.xml').write_text(ET.tostring(state,encoding='unicode'))
 print(edition+': signed installation and native startup passed without network or banking credentials')
(a.output/'result.json').write_text(json.dumps({'emulator':a.serial,'demo':'passed','liveStartup':'passed','network':'disabled','realCredentials':False,'realBankOperations':False},indent=2)+'\n')
