# Login independent review and fix — cycle 1 of 5

Result: **0 verified findings.** Reviewed current revised chapter independently against production implementation and mapped tests. No scenario or Kotlin edits needed; no findings invented. Only this report written.

## Scope and evidence inspected

- `AGENTS.md`, `README.md` current scope, build/integration and website ownership boundaries; `feature-specs/README.md` and `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read session/login and bank-authorization Behavior, Invariants, Entry Points and Test Places; inspected linked login/authorization flow tables and signed-out/login-challenge layout rows as Markdown source.
- Owned `/extra/dkropachev/bsc-video-revision5-work/chapters/login.json` and complete `scripts/capture/ShowcaseLoginChapterTest.kt`; shared `scripts/capture/video-scripts.json` chapter context and all global policy/timing/rules.
- Production `LiveBankScreen.kt`: no automatic startup authentication, explicit saved-access entry, remembered/manual credential handling, `unlockSavedLogin`, `submitLogin`, `handleLogin`, current SMS field and Verify gate, automatic approved-message callback, authenticated accounts and background reads.
- Production `AutomaticBankCode.kt`, `BankSmsCodeReader.kt`, `SmsUserConsent.kt`, `TokenBscHelp.kt`, `BiometricLogin.kt`, `MobileBankClient.kt`, `BankProtocol.kt`, `LiveCards.kt`, `LiveTransferOptionsCache.kt` and transfer context route declarations.
- Mapped `LiveScreenTest.kt` saved-login, approved SMS/duplicate callback, stale/declined consent, assistance toggle and delayed listener cases, including launch helper behavior. Existing `SpanishTestTheme.kt`, `openFixtureLogin` and `hideFixtureKeyboard` signatures.
- Capture `ShowcaseScript.kt`, `ShowcasePacing.kt`, existing account capture fixture, plus preparation/recorder scene and SMS-event binding.

## Exact scenes reviewed

| Beat | Concrete test target | Verified agreement |
| --- | --- | --- |
| `login-01` | `ShowcaseLoginChapterTest#approvedOneMessageSmsContinuesCurrentLoginOnce` | Quiet fictional credential entry; visible empty current SMS field and disabled Verify; injected approved one-message result; automatic continuation without Verify tap; exact challenge/code replay, two authentication calls total, one accounts read and duplicate-callback suppression asserted; 8-second result hold. |
| `login-02` | `ShowcaseLoginChapterTest#savedAccessStartsOnlyAfterExplicitTapThenBankLogin` | Saved username and other-account action present; zero unlocks/requests before explicit primary tap; simulated pending SavedLogin approval; one normal fake-bank login and one accounts read after approval; no credential dialog; 8-second result hold. |

`BankCodeVerification.manualEntry` currently remains `true`, so visible code-field/Verify assertions agree with actual composables even though eligible approved-message continuation submits automatically. Keyboard autofill follows the separate non-submitting callback. Chapter does not claim combined-question or operation automatic submission.

SMS event identifies synthetic approved-message result, `manualTyping:false` and `systemDialogShown:false`. Biometric event identifies simulated `SavedLogin` callback and `systemDialogShown:false`. Neither direction claims filmed Android system prompts or Keystore proof. These limitations are already explicit in fragment evidence.

Transport routes match current anonymous/personal authentication, account summary, read-only card catalogue and transfer-preload calls. `ShowTokenMediaOption:false` prevents an unimplemented alternatives lookup for direct SMS. Successful fake authentication supplies trusted-device and fictional customer identity; accounts use real production composables. Unknown method/path pairs throw and are retained for final assertions. Helper types are uniquely named private nested types. Standalone client configuration contains only fictional values.

Both existing scenes and beat IDs/order remain intact. No replacement, addition or caption remapping required. Existing overview scenario-1 `sms-autofill` event remains emitted.

## Verification performed

- `python3 scripts/check-feature-specs.py`: passed; all 12 feature references validated; no declared missing expectations. This is structural evidence, not Android execution.
- Read-only targeted Python checks: passed required chapter shape, stable two-scene/two-beat order, Boolean autofill flags, concrete `@Test` methods, callback provenance, no manual SMS wrapper input and owned-file whitespace.
- Static route/response comparison against current client and service code; reviewed existing instrumentation assertions, without running them.

Estimated scripted duration remains well below the approximately 175-second recorder limit: about 30–45 seconds per scene with opening/ending and result holds. No measured runtime or successful compilation claimed.

## Claim limits and parent work

No Gradle, emulator/device/ADB action, APK install, bank contact, commit, push, subagent, production change, translation change, website change or shared-file edit performed. This review uses the current installed agent process; no alternate Codex runner launched.

No rendered Markdown, emulator rendering or visual framing validation performed. No new pilot accepted. Actual Android consent dialogs, physical biometrics, credential encryption, service autofill recognition, owner-account bank compatibility and localized caption rendering remain outside this source review.

**Shared-fix requests: none.** Parent still owns merging fragment into shared policy, compiling/rehearsing both exact targets, verifying start/result framing, measuring duration and re-recording. Captions must retain current explicit simulation boundaries. This report completes cycle 1 only; cycles 2–5 remain separately assigned work.
