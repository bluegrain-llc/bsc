# Login initial revision

Status: entire owned chapter revised against current production UI. Ready for parent compilation/rehearsal and five separately assigned review/fix cycles. This report does not claim those cycles or recording completed.

## Owned changes

- `/extra/dkropachev/bsc-video-revision5-work/chapters/login.json`
- `scripts/capture/ShowcaseLoginChapterTest.kt`
- This report.

Chapter ID, `quietSetup`, entry, two-scene count/order, beat IDs and titles preserved. Every beat direction rewritten. Added evidence notes identifying callbacks, provenance and runtime limits. No shared scenario, caption, helper, production, translation or website edits.

## Sources inspected

- `AGENTS.md`; `README.md` current scope, signed-out/saved-access behavior, coding/testing rules and separate `bsc-pages` handoff boundary; `feature-specs/README.md`.
- `.agents/skills/audit-ui-contracts/SKILL.md`, applied; `feature-specs/ui/README.md`; session/login and bank-authorization Behavior, Invariants, linked login/authorization flows and mapped tests; `feature-specs/ui/layouts.md` signed-out, credentials, biometric and login-challenge rows.
- Current production `LiveBankScreen.kt`: explicit primary saved-login tap, native credential dialog, biometric callback gating, SMS challenge, automatic approved-message callback, accounts and background card/transfer reads.
- Current `SignedOutWelcome.kt`, `AutomaticBankCode.kt`, `BankSmsCodeReader.kt`, `SmsUserConsent.kt`, `TokenBscHelp.kt`, `BiometricLogin.kt`, `BankTotp.kt` and `EncryptedTokenStore.kt` boundaries.
- `MobileBankClient.kt`, `BankProtocol.kt`, `BankTransport.kt`, `LiveCards.kt`, `LiveTransferOptionsCache.kt` and transfer route declarations.
- Current `LiveScreenTest.kt`: approved SMS login, duplicate/stale consent, explicit saved-username entry, saved login approval, other-account entry and registration return tests. `SpanishTestTheme.kt` helper signatures.
- Full `scripts/capture/video-scripts.json` global policy/chapter context, `ShowcaseScript.kt`, `ShowcasePacing.kt`, `ShowcaseSmsSettingsTest.kt`, `ShowcaseExtraTest.kt`, preparation and recorder scripts.

## Findings and fixes

1. Existing saved-login scene used `LiveScreenTest.savedLoginWaitsForBiometricsThenSubmitsAutomatically`. Its launch helper taps entry before the central assertions. Dedicated capture now starts on signed-out home, asserts zero unlocks and zero bank requests across a visible hold, then records the explicit primary-action tap. The current UI has no intermediate credential modal for this saved-access path.
2. SMS approval and keyboard autofill are distinct. Dedicated SMS scene injects `SmsConsentSession.pendingTarget` plus `receive`, matching the approved one-message callback boundary. It never types/pastes an SMS or fabricates Android consent UI. Event provenance says `synthetic approved one-message result`, `manualTyping:false`, `systemDialogShown:false`.
3. Empty challenge and disabled Verify are asserted before the callback. Approved SMS-only continuation submits automatically once; exact challenge ID/code, two authentication requests total, one account read and duplicate-callback suppression are asserted. Keyboard autofill, combined questions and operation challenges remain explicitly described as requiring Verify, outside this scene's claimed coverage.
4. Biometric callback is explicitly simulated through `SavedLogin`; provenance never claims a filmed Android BiometricPrompt. After approval, one normal fictional bank login and one account read are asserted. No startup authentication or bank-approval bypass is shown.
5. Replaced dependence on the broad shared `LiveScreenTest` fixture with a capture-only class using current production composables. Its standalone fictional signing/client configuration, empty in-memory token store and injected no-op SMS listener need no private integration, stored owner state, real SMS or other test fixture classes. Unexpected method/path pairs throw, are retained and are asserted absent. Only expected login, accounts, card catalogue and read-only transfer preload routes are implemented.
6. Reading holds: opening plus 3 seconds on empty SMS; 4 seconds explaining the synthetic result; 6 seconds awaiting simulated biometric approval; 8 seconds on each accounts result; lifecycle adds normal 6-second ending. SMS response includes a 1.8-second fictional transport delay so native verification progress can appear. No production behavior changes or simulated result composables.

## Exact scene mapping

| Scenario | Old target | New target | Visible behavior |
| --- | --- | --- | --- |
| 1 / `login-01` | `LiveScreenTest#approvedSmsMessageCompletesOnlyTheCurrentSmsLoginWithoutAnExtraVerifyTap` | `ShowcaseLoginChapterTest#approvedOneMessageSmsContinuesCurrentLoginOnce` | Current empty SMS field and disabled Verify → injected approved one-message result → native fictional accounts. Credential entry remains quiet. |
| 2 / `login-02` | `LiveScreenTest#savedLoginWaitsForBiometricsThenSubmitsAutomatically` | `ShowcaseLoginChapterTest#savedAccessStartsOnlyAfterExplicitTapThenBankLogin` | Passive saved-username welcome → explicit primary tap → simulated biometric approval → normal fake-bank login → native fictional accounts. |

Both methods are concrete `@Test` declarations. Visible tap and credential prelude use capture wrappers; prelude fields/login stay quiet under existing policy. Raw helper navigation occurs only before scenario 1 begins. All new helper types are private nested `LoginCapture*` types. `SpanishTestTheme`, `openFixtureLogin` and `hideFixtureKeyboard` use existing signatures.

## Validation performed

- `python3 scripts/check-feature-specs.py`: passed; 12 features; no broken references or declared missing expectations. Structural result does not establish Android behavior.
- Read-only Python checks: passed chapter shape; stable IDs/order and scene count; concrete class/method declarations; `requiresSmsAutofill` types; current production UI tags; actual SMS callback constructor signature; provenance fields; no manual SMS wrapper input.
- `git diff --check -- scripts/capture/ShowcaseLoginChapterTest.kt`: passed. New Kotlin file also checked directly for trailing whitespace.
- Manually compared exact replay keys `__answerChallengeId`/`__challengeId` with client implementation and existing assertions; card and preload routes with current service code.
- Estimated native-speed duration approximately 30–45 seconds per scene including lifecycle holds, comfortably below 175 seconds. Measurement remains pending.

No Gradle, Kotlin compilation, Android execution, device/ADB action, install, emulator, bank request, commit, push or child agent. No rendered-screen or rendered-Markdown validation. Existing pilot tables/flows inspected as source; no new pilot or contract change accepted. Real one-message dialogs, physical biometrics, Keystore encryption, owner bank compatibility and localized website captions are outside demonstrated evidence.

## Parent/shared follow-through

No shared code fix required for these two scenes. Merge the owned login fragment into the shared policy before preparing the capture checkout; existing preparation copies capture Kotlin files and injects `ShowcaseScript` lifecycle for referenced classes. This class needs no extra lifecycle hook and never changes SMS settings.

Compile/rehearse both exact methods, inspect code-field/Verify visibility at scene start and account-result framing, measure runtime, then run the five independent review/fix cycles and final recordings. Retain original two-caption mapping; captions must call the SMS result and biometric callback simulated and must not imply filmed native dialogs. Overview's existing login scenario-1 `sms-autofill` anchor remains available.
