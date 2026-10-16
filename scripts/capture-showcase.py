#!/usr/bin/env python3
"""Record paced fictional instrumentation on an explicitly selected emulator.

Run after prepare-showcase-capture.py and assembling its debug + test APKs.
Each run records native touch rings and timestamps, captures native screenshots,
and retains test output. A failed scenario never becomes approved website media.
"""
import argparse,json,os,re,subprocess,time,shutil
from pathlib import Path
SCENARIOS={
 'first-use':[('FirstUseNoticeTest','privacyIsAvailableBeforeTermsAndNeverAcceptsThem'),('FirstUseNoticeTest','bankingStaysBlockedUntilTermsOpenedAndExplicitlyAcceptedThenAcceptancePersists'),('ShowcaseExtraTest','languageSelection')],
 'login':[('LiveScreenTest','rememberingCredentialsDefaultsOnAndRequiresBiometricSaveBeforeLogin'),('LiveScreenTest','savedLoginWaitsForBiometricsThenSubmitsAutomatically')],
 'verification':[('LiveScreenTest','combinedQuestionAndTokenRemainSeparateBeforeBankAuthentication'),('LiveScreenTest','untrustedDeviceCannotFetchAccountsOrEnrollSilently'),('LoginPrerequisitesScreenTest','requiredPasswordIsConfirmedAndReturnsToLoginWithoutReadingAccounts')],
 'accounts':[('ShowcaseExtraTest','accountsAndPrivacy')],
 'history':[('LiveScreenTest','loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls'),('ShowcaseExtraTest','csvExport')],
 'statements':[('StatementsScreenTest','listDoesNotDownloadUntilSelectedAndViewerPagesAndSharesOriginalPdf'),('StatementSavingScreenTest','bulkSelectionDoesNotDownloadUntilFolderChosenAndKeepsExactBytesAndNames')],
 'transfers':[('BankingFlowTest','transferRequiresCorrectAuthorizationAndPersistsOnceAcrossActivityRestart'),('LiveScreenTest','beneficiaryPreloadWaitsOnlyWhenPickerOpensAndSearchSelectsExactRecipient'),('ShowcaseExtraTest','savedBeneficiaryTransfers')],
 'payments':[('BankingFlowTest','servicePaymentReviewDoesNotDebitUntilConfirmed'),('AutomaticOperationCodeTest','paymentRetainsExplicitReviewThenFillsSmsAndWaitsForVerify')],
 'beneficiaries':[('LiveScreenTest','scannedOtherBankRecipientPrefillsBeneficiaryFormWithoutValidatingOrSavingAutomatically'),('LiveScreenTest','bankBeneficiaryDeletionRequiresReviewAndFinalConfirmationThenReloadsList'),('ShowcaseExtraTest','saveFictionalBeneficiary')],
 'cards':[('LiveCardsScreenTest','nativeUsageControlRequiresReviewThenExplicitChallengeAndOneLoadingModal'),('CardOperationsScreenTest','lossAndTheftRequireSeparateReviewBeforeSubmitting'),('CardOperationsScreenTest','travelCollectsDestinationsBeforeReviewAndSendsOnlyOnConfirmation')],
 'token':[('NativeTokenScreenTest','contractConsentAndBankProofPrecedeCodeDisplayAndUnlinkNeedsConfirmation')],
 'qr':[('RecipientShareScreenTest','savePreservesSelectedRequestAndCancelAllowsRetry'),('RecipientScanScreenTest','paymentRequestShowsAmountAndPurposeBeforeExplicitRecipientReview'),('RecipientShareScreenTest','printOpensAndroidPrintPreview')],
 'settings':[('ShowcaseExtraTest','settingsProfileHelpAndLogout'),('LiveScreenTest','moneyReconciliationNeedsLoadedHistoryAndFreshCheckedConfirmation')]
}
p=argparse.ArgumentParser();p.add_argument('--serial',required=True);p.add_argument('--checkout',type=Path,required=True);p.add_argument('--output',type=Path,required=True);p.add_argument('--chapter',choices=list(SCENARIOS),action='append');p.add_argument('--only-test',action='append');a=p.parse_args()
if not re.fullmatch(r'emulator-\d+',a.serial):raise SystemExit('An explicit emulator serial is required')
adb=str(Path.home()/'.local/share/santacruz-tools/android-sdk/platform-tools/adb');base=[adb,'-s',a.serial]
def run(*args,**kw):return subprocess.run(base+list(args),check=True,**kw)
def shell(*args,**kw):return run('shell',*args,**kw)
a.output.mkdir(parents=True,exist_ok=True)
for apk in ('app/build/outputs/apk/debug/app-debug.apk','app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk'):run('install','-r',str(a.checkout/apk),stdout=subprocess.DEVNULL)
shell('wm','dismiss-keyguard');shell('settings','put','system','screen_off_timeout','2147483647')
for chapter in a.chapter or SCENARIOS:
 for index,(cls,method) in enumerate(SCENARIOS[chapter]):
  if a.only_test and method not in a.only_test:continue
  dest=a.output/f'{chapter}-{index+1:02d}'
  if (dest/'complete.json').exists():print('Retained',dest.name,flush=True);continue
  if dest.exists():
   attempts=a.output/'.attempts';attempts.mkdir(exist_ok=True)
   dest.rename(attempts/f'{dest.name}-{time.time_ns()}')
  dest.mkdir()
  shell('pm','clear','com.santacruz.modern',stdout=subprocess.DEVNULL)
  shell('cmd','locale','set-app-locales','com.santacruz.modern','--user','0','--locales','es',stdout=subprocess.DEVNULL)
  epoch=int(subprocess.check_output(base+['shell','date','+%s%3N']).decode().strip())
  remote=f'/sdcard/showcase-{chapter}-{index}.mp4'
  recorder=subprocess.Popen(base+['shell','screenrecord','--size','540x1200','--bit-rate','1800000','--time-limit','180',remote],stdout=subprocess.DEVNULL,stderr=open(dest/'recorder.log','w'))
  time.sleep(0.7)
  print('Recording',dest.name,cls+'#'+method,flush=True)
  result=subprocess.run(base+['shell','am','instrument','-w','-r','-e','class',f'com.santacruz.modern.{cls}#{method}','com.santacruz.modern.test/androidx.test.runner.AndroidJUnitRunner'],capture_output=True,text=True,timeout=175)
  (dest/'instrumentation.txt').write_text(result.stdout+result.stderr)
  time.sleep(1)
  subprocess.run(base+['shell','pkill','-2','screenrecord'],capture_output=True)
  try:recorder.wait(timeout=10)
  except subprocess.TimeoutExpired:recorder.terminate();recorder.wait(timeout=5)
  run('pull',remote,str(dest/'raw.mp4'),stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
  captures=subprocess.run(base+['pull','/sdcard/Android/data/com.santacruz.modern/files/showcase',str(dest/'captures')],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
  shell('rm',remote,stdout=subprocess.DEVNULL)
  valid=(captures.returncode==0 and 'OK (1 test)' in result.stdout and 'INSTRUMENTATION_STATUS_CODE: -2' not in result.stdout)
  info={'chapter':chapter,'scenario':index+1,'test':cls+'#'+method,'recordingStartEpochMs':epoch,'passed':valid,'emulator':a.serial,'fictional':True,'nativeTapOverlay':True,'inputMarkerVersion':2,'source':'isolated debug instrumentation; no live bank transport'}
  (dest/('complete.json' if valid else 'failed.json')).write_text(json.dumps(info,indent=2)+'\n')
  if valid:(dest/'failed.json').unlink(missing_ok=True)
  print('PASS' if valid else 'FAILED',dest.name,flush=True)
  if not valid:print(result.stdout[-2000:],flush=True)
