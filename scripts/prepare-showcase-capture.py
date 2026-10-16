#!/usr/bin/env python3
"""Prepare a separate QA checkout from current source; production files remain untouched."""
import argparse, shutil
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('--output',type=Path,required=True);a=p.parse_args()
root=Path(__file__).resolve().parents[1];out=a.output.resolve()
if out==root or root in out.parents:raise SystemExit('Capture checkout must be outside source')
if out.exists():raise SystemExit('Refusing to replace an existing capture checkout')
shutil.copytree(root,out,ignore=shutil.ignore_patterns('.git','.gradle','.kotlin','build','distribution','media-work','__pycache__'))
# Only this disposable harness allows screenshots. No distribution build uses it.
p=out/'app/src/main/java/com/santacruz/modern/MainActivity.kt'
p.write_text(p.read_text().replace('window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)','window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)'))
for p in (out/'app/src/androidTest/java/com/santacruz/modern').glob('*.kt'):
 s=p.read_text().replace('.performClick()', '.showcaseClick()').replace('.performTextInput(', '.showcaseTextInput(')
 if p.name=='LiveScreenTest.kt':
  s=s.replace('        compose.runOnIdle { savedLogin.pendingUnlock', '        showcaseHold()\n        compose.runOnIdle { savedLogin.pendingUnlock')
  s=s.replace('        waitForText("Cuenta del simulador")\n        assertEquals(1, savedLogin.unlockRequests)', '        waitForText("Cuenta del simulador")\n        showcaseHold()\n        assertEquals(1, savedLogin.unlockRequests)')
 p.write_text(s)
for helper in (root/'scripts/capture').glob('*.kt'):
 shutil.copy2(helper,out/'app/src/androidTest/java/com/santacruz/modern'/helper.name)
print(out)
