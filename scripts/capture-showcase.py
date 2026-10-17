#!/usr/bin/env python3
"""Record the reviewed video scripts on an explicit fictional-data emulator."""
import argparse,hashlib,json,re,subprocess,time
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1];SCRIPT=ROOT/'scripts/capture/video-scripts.json'
policy=json.loads(SCRIPT.read_text());script_hash=hashlib.sha256(SCRIPT.read_bytes()).hexdigest()
chapters={c['id']:c for c in policy['chapters']}
p=argparse.ArgumentParser();p.add_argument('--serial',required=True);p.add_argument('--checkout',type=Path,required=True);p.add_argument('--output',type=Path,required=True);p.add_argument('--chapter',choices=list(chapters),action='append');p.add_argument('--only-test',action='append');a=p.parse_args()
if not re.fullmatch(r'emulator-\d+',a.serial):raise SystemExit('Select an explicit emulator')
adb=str(Path.home()/'.local/share/santacruz-tools/android-sdk/platform-tools/adb');base=[adb,'-s',a.serial]
def run(*args,**kw):return subprocess.run(base+list(args),check=True,**kw)
def shell(*args,**kw):return run('shell',*args,**kw)
a.output.mkdir(parents=True,exist_ok=True)
for apk in ('app/build/outputs/apk/debug/app-debug.apk','app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk'):run('install','-r',str(a.checkout/apk),stdout=subprocess.DEVNULL)
shell('wm','dismiss-keyguard');shell('settings','put','system','screen_off_timeout','2147483647')
for chapter in a.chapter or chapters:
 for index,scene in enumerate(chapters[chapter]['scenes'],1):
  cls,method=scene['class'],scene['method']
  if a.only_test and method not in a.only_test:continue
  dest=a.output/f'{chapter}-{index:02d}'
  if (dest/'complete.json').exists() and json.loads((dest/'complete.json').read_text()).get('scriptSha256')==script_hash:
   print('Retained',dest.name,flush=True);continue
  if dest.exists():
   attempts=a.output/'.attempts';attempts.mkdir(exist_ok=True);dest.rename(attempts/f'{dest.name}-{time.time_ns()}')
  dest.mkdir();shell('pm','clear','com.santacruz.modern',stdout=subprocess.DEVNULL)
  shell('cmd','locale','set-app-locales','com.santacruz.modern','--user','0','--locales','es',stdout=subprocess.DEVNULL)
  epoch=int(subprocess.check_output(base+['shell','date','+%s%3N']).decode().strip());remote=f'/sdcard/showcase-{chapter}-{index}.mp4'
  recorder=subprocess.Popen(base+['shell','screenrecord','--size','540x1200','--bit-rate','1800000','--time-limit','180',remote],stdout=subprocess.DEVNULL,stderr=open(dest/'recorder.log','w'))
  time.sleep(.7);print('Recording',dest.name,cls+'#'+method,flush=True)
  try:
   result=subprocess.run(base+['shell','am','instrument','-w','-r','-e','showcaseChapter',chapter,'-e','class',f'com.santacruz.modern.{cls}#{method}','com.santacruz.modern.test/androidx.test.runner.AndroidJUnitRunner'],capture_output=True,text=True,timeout=175)
  except subprocess.TimeoutExpired as error:
   result=subprocess.CompletedProcess([],124,(error.stdout or b'').decode() if isinstance(error.stdout,bytes) else error.stdout or '', 'Storyboard exceeded recording budget')
   subprocess.run(base+['shell','am','force-stop','com.santacruz.modern'],capture_output=True)
  (dest/'instrumentation.txt').write_text(result.stdout+result.stderr)
  time.sleep(.6);subprocess.run(base+['shell','pkill','-2','screenrecord'],capture_output=True)
  try:recorder.wait(timeout=10)
  except subprocess.TimeoutExpired:recorder.terminate();recorder.wait(timeout=5)
  raw=subprocess.run(base+['pull',remote,str(dest/'raw.mp4')],capture_output=True)
  captures=subprocess.run(base+['pull','/sdcard/Android/data/com.santacruz.modern/files/showcase',str(dest/'captures')],capture_output=True)
  shell('rm','-f',remote,stdout=subprocess.DEVNULL)
  event_file=dest/'captures/events.jsonl';events=[json.loads(s) for s in event_file.read_text().splitlines()] if event_file.exists() else []
  configuration=next((e for e in events if e['type']=='configuration'),{})
  ends=[e for e in events if e['type']=='scene-end'];autofills=[e for e in events if e['type']=='sms-autofill']
  valid=(raw.returncode==0 and captures.returncode==0 and 'OK (1 test)' in result.stdout and 'INSTRUMENTATION_STATUS_CODE: -2' not in result.stdout and configuration.get('recordingMode')=='recording' and configuration.get('preferredMedium')=='SMS' and configuration.get('scriptSha256')==script_hash and bool(ends) and ends[-1].get('preferredMedium')=='SMS' and (chapter=='first-use' or ends[-1].get('smsAssistanceEnabled') is True) and (not scene['requiresSmsAutofill'] or bool(autofills)))
  info={'chapter':chapter,'scenario':index,'test':cls+'#'+method,'recordingStartEpochMs':epoch,'passed':valid,'emulator':a.serial,'fictional':True,'nativeTapOverlay':True,'inputMarkerVersion':2,'storyboardRevision':policy['revision'],'scriptSha256':script_hash,'smsPreference':'SMS','smsAssistanceEnabled':bool(ends[-1].get('smsAssistanceEnabled')) if ends else False,'captureBuildSha256':hashlib.sha256((a.checkout/'app/build/outputs/apk/debug/app-debug.apk').read_bytes()).hexdigest(),'requiresSmsAutofill':scene['requiresSmsAutofill'],'smsAutofillEvents':len(autofills),'loginInputEvents':sum(e.get('action') in ('live-username','live-password','live-login','welcome-enter') for e in events),'recordingMode':configuration.get('recordingMode'),'manualBankSmsTyping':False,'source':'scripted isolated debug instrumentation; fake bank transports only'}
  (dest/('complete.json' if valid else 'failed.json')).write_text(json.dumps(info,indent=2)+'\n')
  print('PASS' if valid else 'FAILED',dest.name,flush=True)
  if not valid:print(result.stdout[-2000:]+result.stderr,flush=True)
