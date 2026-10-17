#!/usr/bin/env python3
"""Install a clearly labeled fictional share receiver on one selected QA emulator.

It gives the real Android Sharesheet a CSV/PDF target; capture tests never claim
that a real external recipient received a file. This APK is never a release asset.
"""
import argparse,os,subprocess,tempfile,zipfile
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('--serial',required=True);p.add_argument('--output',type=Path,required=True);a=p.parse_args()
if not a.serial.startswith('emulator-') or not a.serial[9:].isdigit():raise SystemExit('Explicit emulator serial required')
root=Path(__file__).resolve().parents[1];out=a.output.resolve()
jdk=Path('/usr/lib/jvm/java-17-openjdk-amd64');env=os.environ.copy();env['JAVA_HOME']=str(jdk);env['PATH']=str(jdk/'bin')+os.pathsep+env['PATH']
if out==root or root in out.parents:raise SystemExit('QA APK must stay outside source')
sdk=Path.home()/'.local/share/santacruz-tools/android-sdk';tools=sdk/'build-tools/36.0.0';jar=sdk/'platforms/android-36/android.jar'
with tempfile.TemporaryDirectory(prefix='bsc-share-fixture-') as folder:
 folder=Path(folder);(folder/'classes').mkdir();(folder/'dex').mkdir()
 source=folder/'ShareReceiver.java';source.write_text('''package com.bluegrain.bsc.showcase;
public class ShareReceiver extends android.app.Activity {
 @Override public void onCreate(android.os.Bundle state) {
  super.onCreate(state);
  android.widget.TextView text=new android.widget.TextView(this);
  text.setText("Receptor de prueba: archivo ficticio. No se envía a ninguna persona.");
  text.setPadding(32,64,32,32);text.setTextSize(20);setContentView(text);
 }
}''')
 manifest=folder/'AndroidManifest.xml';manifest.write_text('''<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.bluegrain.bsc.showcase.share" android:versionCode="1" android:versionName="1"><uses-sdk android:minSdkVersion="26" android:targetSdkVersion="36"/><application android:label="Receptor de prueba" android:allowBackup="false"><activity android:name="com.bluegrain.bsc.showcase.ShareReceiver" android:exported="true"><intent-filter><action android:name="android.intent.action.SEND"/><category android:name="android.intent.category.DEFAULT"/><data android:mimeType="text/csv"/><data android:mimeType="application/pdf"/><data android:mimeType="image/png"/></intent-filter></activity><activity-alias android:name="com.bluegrain.bsc.showcase.SecondShareReceiver" android:targetActivity="com.bluegrain.bsc.showcase.ShareReceiver" android:exported="true" android:label="Otro destino de prueba"><intent-filter><action android:name="android.intent.action.SEND"/><category android:name="android.intent.category.DEFAULT"/><data android:mimeType="text/csv"/><data android:mimeType="application/pdf"/><data android:mimeType="image/png"/></intent-filter></activity-alias></application></manifest>''')
 def run(*args):subprocess.run(list(map(str,args)),check=True,stdout=subprocess.DEVNULL,env=env)
 run('javac','-source','8','-target','8','-classpath',jar,'-d',folder/'classes',source)
 run(tools/'d8','--lib',jar,'--output',folder/'dex',folder/'classes/com/bluegrain/bsc/showcase/ShareReceiver.class')
 unsigned=folder/'unsigned.apk';run(tools/'aapt2','link','--manifest',manifest,'-I',jar,'-o',unsigned)
 with zipfile.ZipFile(unsigned,'a') as apk:apk.write(folder/'dex/classes.dex','classes.dex')
 aligned=folder/'aligned.apk';run(tools/'zipalign','-f','4',unsigned,aligned)
 out.parent.mkdir(parents=True,exist_ok=True)
 run(tools/'apksigner','sign','--ks',Path.home()/'.android/debug.keystore','--ks-pass','pass:android','--out',out,aligned)
 run(sdk/'platform-tools/adb','-s',a.serial,'install','-r',out)
print('Installed fictional Sharesheet target on',a.serial)
