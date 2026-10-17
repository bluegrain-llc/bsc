#!/usr/bin/env python3
"""Generate storyboard-driven recording tests in a separate disposable checkout."""
import argparse,json,shutil
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('--output',type=Path,required=True);a=p.parse_args()
root=Path(__file__).resolve().parents[1];out=a.output.resolve()
if out==root or root in out.parents:raise SystemExit('Capture checkout must be outside source')
if out.exists():raise SystemExit('Refusing to replace an existing capture checkout')
script=json.loads((root/'scripts/capture/video-scripts.json').read_text())
shutil.copytree(root,out,ignore=shutil.ignore_patterns('.git','.gradle','.kotlin','build','distribution','media-work','__pycache__'))
p=out/'app/src/main/java/com/santacruz/modern/MainActivity.kt'
p.write_text(p.read_text().replace('window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)','window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)')
    .replace('LiveBankScreen(onExit = { finish() })', 'LiveBankScreen(onExit = { finish() }, clientFactory = ::showcaseFirstUseClient)') + """

// Generated only in this disposable capture checkout. There is no network transport.
private fun showcaseFirstUseClient(context: android.content.Context): com.santacruz.modern.network.MobileBankClient =
    com.santacruz.modern.network.MobileBankClient(
        com.santacruz.modern.network.ClientSigningConfiguration("fictional-showcase", "fictional-key"),
        com.santacruz.modern.network.DeviceIdentity("fictional-device", "Pixel", "Google", "Android"),
        object : com.santacruz.modern.network.BankTransport {
            override suspend fun execute(request: com.santacruz.modern.network.BankRequest): com.santacruz.modern.network.BankHttpResponse =
                error("The first-use capture fixture cannot contact a bank")
        })
""")
classes={scene['class'] for chapter in script['chapters'] for scene in chapter['scenes']}
helpers={p.name for p in (root/'scripts/capture').glob('*.kt')}
tests=out/'app/src/androidTest/java/com/santacruz/modern'
for helper in (root/'scripts/capture').glob('*.kt'):shutil.copy2(helper,tests/helper.name)
for p in tests.glob('*.kt'):
 s=p.read_text()
 if p.name not in helpers and p.stem in classes:
  s=s.replace('.performClick()', '.showcaseClick()').replace('.performTextInput(', '.showcaseTextInput(')
 if p.stem in classes:
  marker='class '+p.stem+' {'
  assert marker in s, 'Unsupported fixture declaration: '+p.name
  s=s.replace(marker,marker+'\n    @org.junit.Before fun showcaseStartScene() { ShowcaseScript.start() }\n    @org.junit.After fun showcaseEndScene() { ShowcaseScript.finish() }',1)
  s=s.replace('@After fun close() {','@After fun close() { ShowcaseScript.finish();')
  s=s.replace('@After fun cleanup() {','@After fun cleanup() { ShowcaseScript.finish();')
 if p.name=='FirstUseNoticeTest.kt':
  s=s.replace('context.getSharedPreferences("santacruz_sms_settings", 0).edit().clear().commit()', 'context.getSharedPreferences("santacruz_sms_settings", 0).edit().clear().commit()\n        com.santacruz.modern.ui.SmsAccessSettings(context).setPreferredMedium("SMS")')
 if p.name=='LiveScreenTest.kt':
  # A synthetic bank response pause keeps actual filled-code/automatic progress visible.
  s=s.replace('                answeredChallenge = BankProtocol.json.parseToJsonElement(request.body)', '                kotlinx.coroutines.delay(1800)\n                answeredChallenge = BankProtocol.json.parseToJsonElement(request.body)')
  s=s.replace('        compose.runOnIdle { savedLogin.pendingUnlock','        showcaseHold(6000)\n        compose.runOnIdle { savedLogin.pendingUnlock')
  s=s.replace('        waitForText("Cuenta del simulador")\n        assertEquals(1, savedLogin.unlockRequests)','        waitForText("Cuenta del simulador")\n        showcaseBeat("receipt",8000)\n        assertEquals(1, savedLogin.unlockRequests)')
  s=s.replace('        compose.runOnIdle { autofillTree.children.values.single().onFill!!(code) }','        showcaseBeforeSms()\n        compose.runOnIdle { autofillTree.children.values.single().onFill!!(code) }\n        compose.waitForIdle()\n        showcaseAfterSms()')
  s=s.replace('        consent.pendingTarget = consent.target\n        consent.receive("Banco Santa Cruz: código 042719")', '        consent.pendingTarget = consent.target\n        consent.receive("Banco Santa Cruz: código 042719")')
  s=s.replace('        compose.runOnIdle { receiveApprovedLoginSms(consent) }', '        showcaseBeforeSms()\n        showcaseBeat("sms-consent",4000)\n        compose.runOnIdle { receiveApprovedLoginSms(consent) }\n        compose.waitForIdle()\n        ShowcasePacing.log(org.json.JSONObject().put("type","sms-autofill").put("method","synthetic one-message consent result").put("manualTyping",false))\n        showcaseBeat("sms-login",2000)\n        compose.mainClock.advanceTimeBy(2000)\n        compose.waitForIdle()')
  s=s.replace('        compose.runOnIdle { saved.pendingUnlock!!', '        showcaseBeat("consent",6000)\n        compose.runOnIdle { saved.pendingUnlock!!')
  s=s.replace('        waitForText("Registrar este dispositivo")', '        waitForText("Registrar este dispositivo")\n        showcaseBeat("consent",10000)\n        compose.onNodeWithTag("live-enroll").performScrollTo().showcaseClick()\n        showcaseBeat("consent",10000)\n        compose.onNodeWithText("Cancelar").showcaseClick()')
 if p.name=='AutomaticOperationCodeTest.kt':
  s=s.replace('        compose.runOnIdle { autofillTree.children.values.single().onFill!!("042719") }','        showcaseBeforeSms()\n        compose.runOnIdle { autofillTree.children.values.single().onFill!!("042719") }\n        compose.waitForIdle()\n        showcaseAfterSms()')
 if p.name in ('LiveCardsScreenTest.kt','NativeTokenScreenTest.kt'):
  s=s.replace('        compose.runOnIdle { autofillTree.children.values.single().onFill!!("042719") }','        showcaseBeforeSms()\n        compose.runOnIdle { autofillTree.children.values.single().onFill!!("042719") }\n        compose.waitForIdle()\n        showcaseAfterSms()')
  if p.name=='LiveCardsScreenTest.kt':s=s.replace('compose.onNodeWithTag("live-card-copy-number").showcaseClick()', 'compose.onNodeWithTag("live-card-copy-number").showcaseClick(); showcaseBeat("cards-readonly",8000)')
  if p.name=='LiveCardsScreenTest.kt':s=s.replace('compose.onNodeWithText("Verificar cambio").showcaseClick()','compose.onNodeWithText("Verificar cambio").performScrollTo().showcaseClick()')
 if p.name=='NativeTokenScreenTest.kt':
  s=s.replace('        bank.approved = true','        showcaseBeat("token",8000)\n        bank.approved = true')
 if p.name=='StatementSavingScreenTest.kt':
  s=s.replace('        compose.runOnIdle { picker.result(Uri.parse("content://fictional-documents/tree/folder")) }','        showcaseBeat("review",5000)\n        compose.runOnIdle { picker.result(Uri.parse("content://fictional-documents/tree/folder")) }')
 p.write_text(s)
assets=out/'app/src/androidTest/assets';assets.mkdir(exist_ok=True)
shutil.copy2(root/'scripts/capture/video-scripts.json',assets/'showcase-script.json')
print(out)
