# Login — independent review and fix cycle 4 of 5

## Result

**0 verified findings.** No changes required to the owned chapter fragment or capture fixture. Both scenes and both beat IDs remain in their current order. This review does not claim compilation, instrumentation execution, playback validation or live-bank compatibility.

## Evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, signed-out entry, SMS behavior and separate `bsc-pages` ownership/publishing boundaries; `feature-specs/README.md`.
- `.agents/skills/audit-ui-contracts/SKILL.md` and `feature-specs/ui/README.md`; session/login and bank-authorization Behavior, Invariants and mapped instrumentation targets; signed-out and login-challenge semantic layouts and login/authorize-login flow tables.
- Current `chapters/login.json`, full `scripts/capture/video-scripts.json`, `scripts/capture/ShowcaseLoginChapterTest.kt`, `ShowcaseScript.kt`, `ShowcasePacing.kt` and preparation interaction/lifecycle transforms.
- Actual production `LiveBankScreen.kt`: signed-out actions, credential dialog, `unlockSavedLogin`, `submitLogin`, challenge response handling, consent-fill callback and account loading. Also `AutomaticBankCode.kt`, `BankSmsCodeReader.kt`, `SmsUserConsent.kt`, `BiometricLogin.kt` and `MobileBankClient.kt` login/media handling.
- Existing `LiveScreenTest.kt` assertions for explicit saved access, other-account entry, approved SMS continuation and stale/declined SMS; `SpanishTestTheme.kt` fixture helper signatures. These were inspected, not executed.

## Scene agreement

| Beat / exact scene | Evidence and conclusion |
| --- | --- |
| `login-01` / `ShowcaseLoginChapterTest#approvedOneMessageSmsContinuesCurrentLoginOnce` | Current production `BankCodeVerification.manualEntry` remains true: empty field and disabled Verify are valid opening content. The fixture asserts both, verifies no account read before approval, sets the current `pendingTarget` and invokes production `SmsConsentSession.receive`. Production `onConsentFill` permits automatic continuation for this SMS-only LOGIN purpose. Assertions verify the exact challenge ID/answer, two total login requests, one account read and no second submission after a duplicate callback. No Verify tap or manual SMS entry occurs. The standalone fake response disables optional media lookup, consistent with `supportedMedia()` returning no alternatives when `ShowTokenMediaOption=false`. |
| `login-02` / `ShowcaseLoginChapterTest#savedAccessStartsOnlyAfterExplicitTapThenBankLogin` | Production primary action calls `unlockSavedLogin` only after tap. Fixture shows the saved fictional username and separate other-account action, asserts no unlock or network traffic on startup, then exactly one unlock with no bank traffic while approval is pending. Only its explicit synthetic approval supplies credentials. Assertions require one bank login, one account read and no credential modal or extra login action. |

The JSON directions correctly identify synthetic callback boundaries. Neither scene claims that Android's SMS consent dialog or biometric prompt is filmed. Keyboard autofill, combined-question verification and operation verification are distinguished from approved SMS-only login rather than silently generalized. The callback fixtures invoke production UI/state handling, not fake result screens.

Quiet setup hides the first scene's manual credential prelude. The second scene starts visibly before the saved-access tap through `showcaseBeat`, so chapter-wide `quietSetup=true` does not hide that action. The current preparation script instruments ordinary fixture-helper interactions and adds lifecycle handling around the concrete scene methods. All visible taps/text entry use capture wrappers directly or through that preparation transform. The fixture adds no shared preferences cleanup that could run after the lifecycle finish check.

Both scenes have eight-second account-result holds. Opening/SMS and pending-biometric holds fit the stated native-speed budget by static calculation (roughly 30–45 seconds per scene including final holds); runtime measurement remains required. No registration, token setup, token code display or money-result claim was introduced into this chapter.

Fake configuration, credentials, owner/device IDs and account data are standalone and fictional. Owned helper types are nested with unique names. Unexpected method/path pairs throw and are tracked for explicit empty-list assertions. The empty token store rejects enrollment and revocation writes.

## Checks

- `python3 scripts/check-feature-specs.py` — passed; 12 feature contracts validated, 0 declared missing expectations. This is structural evidence only.
- Read-only Python fragment check — passed: required chapter/schema fields, `login` ID, two scenes, `login-01`/`login-02` order and concrete matching `@Test` declarations.

## Parent handoff and limits

No additional shared fix requested. Parent still needs the already-planned merge of this owned fragment into the shared storyboard before capture preparation; the shared file currently retains its older login stanza. Keep the existing scene-1 `sms-autofill` event available for the overview excerpt.

Parent owns compilation, explicit-emulator rehearsal, native-speed measurement, visual framing and final video review. No Gradle, emulator, device, APK installation, bank access, commit, push or agent spawning occurred. No rendered Markdown/diagram inspection was performed; this pass read maintained tables and generated diagram text, and accepted no new pilot. System-dialog presentation and biometric encryption remain outside these simulated-callback scenes.
