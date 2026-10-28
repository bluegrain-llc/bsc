# Token — independent review + fix cycle 2 of 5

**Result: 0 new verified findings within chapter ownership.** All three current scenarios were independently reviewed against production UI and service behavior. No change to `chapters/token.json` or `scripts/capture/ShowcaseTokenChapterTest.kt` was warranted. This report is the only intentional file change from this cycle. No agents were spawned.

## Evidence inspected

- `AGENTS.md`, `README.md` current scope, native completion, website/public distribution and integration boundaries, and `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`; read `feature-specs/ui/README.md`, native-token Behavior/Invariants/Entry Points/Test Places, bank-authorization behavior and login/token boundary flow, and token glossary/account-layout boundary declarations. Native-token internals remain an explicitly unmigrated journey, not a claimed pilot graph.
- Current `NativeTokenScreen.kt`, `TokenContractContent.kt`, `TokenBscHelp.kt`, `SmsSettings.kt`, `LiveBankScreen.kt` token dialog/Settings return paths, and `BankingApp.kt:Page` scrolling. Traced `LiveToken.kt` contract, enrollment, proof checking, confirmation, SMS challenge replay and revocation, plus `AutomaticBankCode.kt` and `BankSmsCodeReader.kt` callback eligibility.
- Current mapped assertions in `NativeTokenScreenTest`: contract agreement/end gate, contract/proof before active completion, keyboard SMS autofill waiting for Verify, approved-message continuation, and Settings revocation/cancellation/completion. Also inspected `LiveScreenTest:activeTokenIsHiddenOnHomeAndOnlySettingsCanRevokeIt` and `LiveTokenTest` consent/proof and stopped-proof approval tests. These tests were read, not executed.
- Current owned JSON and complete capture class, global `scripts/capture/video-scripts.json`, shared `ShowcaseScript.kt`/`ShowcasePacing.kt`, and the preparation transformation in `scripts/prepare-showcase-capture.py`. Cycle 1 report was read after the implementation review to check retained shared requests.

## Exact scenarios reviewed

| Beat / scene | Existing method in `ShowcaseTokenChapterTest` | Agreement with current implementation |
| --- | --- | --- |
| token-01 / 1 | `contractEndAndBankProofPrecedeActivatedCompletion` | Hidden fictional login; authenticated home setup action; automatically loaded fictional bank contract; real contract-end gate and combined agreement/storage consent; intercepted identity-page launch; bank-reported pending reason/paused checks; explicit check after simulated bank approval; production Activated/Done; setup/help absent on returned home. |
| token-02 / 2 | `settingsStatusAndExplicitRevocationShowRevokedCompletion` | Separate matching ACTIVE fixture; no home setup prompts; toolbar menu to Settings; status/Revoke; cancellation preserves ACTIVE and sends no revocation; explicit confirmation sends one bank revocation; production Revoked/Done; inactive Settings without a contract request. |
| token-03 / 3 | `enrollmentKeyboardSmsAutofillWaitsForExplicitVerifyAndProof` | Direct production token feature after hidden fictional authentication; contract-end agreement; direct bank SMS challenge; empty masked field with disabled Verify; actual registered AutofillTree callback; no replay before explicit Verify; proof required afterward, with no active completion claim. |

All class/method references exist. Three scenes, scene order, SMS flags, token-01/token-02/token-03 IDs and beat order remain unchanged. Cycle 1's owning beat prefix is correctly passed for both contract-reading calls. No additional replacement/split or caption mapping change is needed in this cycle.

The chapter correctly avoids visible generated OTPs, an extra storage checkbox, a separate contract-open action, biometrics for code viewing, old navigation, typed bank SMS, browser-return-as-approval and custom fake result screens. It uses the production token UI and service with a standalone fictional client, in-memory store, fictional data and a transport that rejects unexpected routes. The SMS callback is accurately described as keyboard/service autofill, not an Android consent dialog. Global proof-check pacing already supplies the stated 8-second pending-result hold; no extra delay was added.

## Validation performed

- `python3 scripts/check-feature-specs.py` passed: 12 features, zero explicit declared coverage gaps. This is structural/reference validation, not evidence of runtime coverage or bank acceptance.
- Read-only fragment validation passed: required chapter/scene/beat fields, three actual `@Test` bindings, stable beat order, and SMS flags `[false, false, true]`.
- Ran `instrument_fixture` in memory against the current source and all three named methods. It generated three `enterTest` calls and three `finally { ShowcaseScript.finish() }` wrappers, preserved the token-03 contract beat argument and the actual AutofillTree callback, and required no source/disposable-checkout writes.
- Confirmed the matching global `native-token-check-proof` rule has `afterMs: 8000`. Shared wrappers account for navigation/confirmation pacing in addition to explicit chapter holds.

## Shared requests retained for parent

These are existing merge/policy work outside chapter ownership, not newly introduced token defects:

1. Merge the revised token fragment into global policy/docs before preparing captures. The shared JSON still names obsolete `NativeTokenScreenTest` behavior and visible-code directions; this chapter's three methods and directions supersede that pending entry.
2. Correct global `smsPolicy.automaticSubmission`. Current wording limits approved one-message continuation to SMS-only login, while current native token activation/confirmation also permits eligible approved-message continuation. Suggested replacement: “Only an approved one-message SMS-only login or eligible Token BSC activation/confirmation; keyboard autofill, combined questions, revocation and operations retain explicit Verify.” Evidence: `NativeTokenScreen.kt:onConsentFill`, `BankSmsCodeReader.kt` separate consent/autofill callbacks, and native-token/bank-authorization Behavior. The owned third scene remains correct because it uses the keyboard callback and explicitly taps Verify.

## Limits and remaining parent validation

No Gradle, emulator/device interaction, APK installation, bank contact, recording, commit or push occurred. Kotlin compilation and Android assertions remain unexecuted in this cycle. Parent must compile/rehearse/record these exact three methods and measure each native-speed result against the approximately 175-second budget, including opening/ending holds, global wrapper delays and real swipes. Full contract/consent and pending/activated/revoked-result readability must be checked at the actual capture size.

No rendered Markdown, screenshot or video inspection was performed; no new pilot acceptance is claimed. Fictional bank status and intercepted HTTPS launch do not establish live eligibility, real identity verification/browser behavior, encrypted-vault persistence or owner-account compatibility. The direct-mounted SMS scene does not establish token-dialog-root autofill or demonstrate an actual Android one-message consent prompt.
