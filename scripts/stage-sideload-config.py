#!/usr/bin/env python3
"""Stage shared original configuration privately for the experimental sideload build.

The input APK is retained outside the clean source repository. Read static literal
configuration without executing original JavaScript. Never echo extracted values.
"""
import argparse,ast,base64,json,os,re,zipfile
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('--apk',type=Path,required=True);p.add_argument('--output',type=Path,required=True);a=p.parse_args()
root=Path(__file__).resolve().parents[1];out=a.output.resolve()
if out==root or root in out.parents:raise SystemExit('Private staging must be outside source checkout')
with zipfile.ZipFile(a.apk) as z:source=z.read('assets/www/SIIMobileApp.min.js').decode()
start=source.index('var _0x401d84=[')+len('var _0x401d84=');end=source.index('];',start)+1
strings=ast.literal_eval(source[start:end]);indices=[0x20A8,0x1190,0x289,0xEE8,0x427,0x488,0x2B35,0x1A99,0xA0F]
def integer(s):
 m=re.match(r'^\s*([+-]?\d+)',s);return int(m[1]) if m else float('nan')
for offset in range(len(strings)):
 v=[integer(strings[(i-0xD2+offset)%len(strings)]) for i in indices]
 if v[0]-v[1]/2-v[2]/3*(v[3]/4)+v[4]/5*(-v[5]/6)+v[6]/7+v[7]/8+v[8]/9==0x54EC9:break
else:raise SystemExit('Unsupported original string table; no configuration written')
strings=strings[offset:]+strings[:offset]
def decode(expression):
 result=[]
 for term in expression.split('+'):
  match=re.fullmatch(r'atob\((.*)\)',term)
  if not match:raise SystemExit('Unsupported static configuration; executable terms rejected')
  lookup=re.fullmatch(r'_0x333985\((0x[0-9a-f]+)\)',match[1])
  literal=strings[int(lookup[1],16)-0xD2] if lookup else ast.literal_eval(match[1])
  if not isinstance(literal,str):raise SystemExit('Expected a static string literal')
  result.append(base64.b64decode(literal,validate=True).decode('ascii'))
 return ''.join(result)
app=re.search(r'_0x381641=(.*?),_0xf0fe3d=',source);secret=re.search(r"'secret':(.*?),'",source)
if not app or not secret:raise SystemExit('Unsupported original configuration layout')
config={'appId':decode(app[1]),'signingSecret':decode(secret[1])};assert all(config.values())
out.parent.mkdir(mode=0o700,parents=True,exist_ok=True)
with os.fdopen(os.open(out,os.O_WRONLY|os.O_CREAT|os.O_TRUNC,0o600),'w') as f:json.dump(config,f);f.write('\n')
out.chmod(0o600);print('Private experimental sideload configuration staged; values omitted.')
