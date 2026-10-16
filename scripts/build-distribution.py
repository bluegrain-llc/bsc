#!/usr/bin/env python3
"""Build both signed sideload editions using private environment JSON outside source."""
import argparse,hashlib,json,os,subprocess,shutil,re
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('--environment',type=Path,default=Path.home()/'.local/share/bsc-distribution/build-environment.json');a=p.parse_args()
root=Path(__file__).resolve().parents[1];config=a.environment.resolve()
if root==config or root in config.parents:raise SystemExit('Private environment must be outside source checkout')
values=json.loads(config.read_text());required={'BSC_DISTRIBUTION_KEYSTORE','BSC_DISTRIBUTION_STORE_PASSWORD','BSC_DISTRIBUTION_KEY_PASSWORD','BSC_SIDELOAD_INTEGRATION_CONFIG'}
if set(values)!=required or not all(isinstance(x,str) and x for x in values.values()):raise SystemExit('Invalid distribution environment')
env=os.environ.copy();env.update(values)
# Never pass shared sideload configuration through the independently issued Play path.
env.pop('BSC_BANK_INTEGRATION_CONFIG',None)
subprocess.run(['./gradlew','--console=plain',':app:assembleDemo',':app:assembleLive',':app:lintDemo',':app:lintLive'],cwd=root,env=env,check=True)
out=root/'distribution';out.mkdir(exist_ok=True)
version=re.search(r'versionName = "([^"]+)"',(root/'app/build.gradle.kts').read_text())[1]
for edition in ('demo','live'):
 shutil.copy2(root/f'app/build/outputs/apk/{edition}/app-{edition}.apk',out/f'santa-cruz-modern-{version}-{edition}.apk')
(out/'SHA256SUMS').write_text(''.join(f'{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.name}\n' for p in sorted(out.glob(f'santa-cruz-modern-{version}-*.apk'))))
subprocess.run(['python3','scripts/check-distribution.py'],cwd=root,check=True)
print('Signed APKs and checksums:',out)
