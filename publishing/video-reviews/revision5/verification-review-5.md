# Verification — independent review and fix cycle 5/5

Result: **1 verified capture-readability discrepancy fixed.** Two scenes, their order, beat IDs, method names and coverage remain unchanged. No production behavior or linked UI contract changed.

## Finding and fix

Reading holds were anchored to nearby controls rather than the content promised by the storyboard. The question hold followed scrolling to its answer field; device-validation followed scrolling to Register. Account-result readiness checked only semantics-tree presence. These checks did not establish that the question, bank requirement or account card was visible during its named reading hold. The combined scene also scrolled to disabled Verify and immediately back to the code before autofill, an unnecessary on-camera detour.

Fixed in `scripts/capture/ShowcaseVerificationChapterTest.kt`:

- Lines 187–193: bring the actual fictional question text into view and assert it is displayed before its 8-second hold. Scroll to the answer only when entering it. Check disabled Verify without scrolling to it; bring the empty SMS field into view and assert display before the 3-second empty hold and 5.5-second filled hold.
- Lines 230–237: bring the actual bank registration-requirement text into view before its 8-second hold; scroll to Register when acting. Assert the consent explanation is displayed before the 10-second consent hold.
- Lines 158–165: after account loading, assert the native account catalogue is displayed and bring the fictional account card into view before either 8-second result hold.
- Use capture wrappers directly for every owned click, text entry and semantic scroll, including quiet setup. Existing shared preparation already instrumented raw calls, so missing provenance is **not** a separate finding. No fabricated physical swipe added.

Updated both owned JSON beat directions to describe these exact visibility anchors and the removed detour. This is assertion/recording alignment; no prior runtime occlusion is claimed without a rehearsal.

## Evidence inspected

Read `AGENTS.md`, `README.md` current scope and separate website/media ownership, `TRANSLATIONS.md`, `feature-specs/README.md`, `feature-specs/ui/README.md`; applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read affected Session and Login / Bank Authorization Behavior, Invariants, Entry Points and Test Places. Traced `authorize-login`, `login-challenge`, `signed-out` and `biometric` layouts and the explicit enrollment boundary. Markdown source inspected; rendered Markdown unavailable. No new pilot acceptance claimed.

Read the current owned fragment/test, full shared `video-scripts.json`, capture preparation, `ShowcaseScript.kt`, `ShowcasePacing.kt` and current capture examples.

Actual implementation inspected:

- `LiveBankScreen.kt`: manual/saved login entry, explicit unlock callback, combined masked fields, current Verify enablement, registration consent, restart-login state handling and native accounts.
- `MobileBankClient.kt`: provisional sessions, separate challenge answers and delivery-ID updates, explicit device enrollment, successful enrollment revocation and mandatory fresh authentication.
- `AutomaticBankCode.kt`: current `manualEntry = true`, eligible SMS delivery once per attempt and separation from submission. No obsolete Continue step introduced.
- `BankSmsCodeReader.kt`: the actual current eligible AutofillTree callback, empty-field protection, masking-independent input value, lifecycle/disposal and fill-only behavior.
- `SavedLogin` and `TokenStore` interfaces: owned private fake implementations retain current signatures and use no real credential/token vault.

Mapped tests inspected, not executed:

- `LiveScreenTest.systemSmsAutofillKeepsCombinedQuestionAndWaitsForVerify`, `combinedQuestionAndTokenRemainSeparateBeforeBankAuthentication`, `registrationReturnsToExplicitBiometricLoginWithoutReusingPassword`.
- `BankSmsCodeReaderTest.systemOtpFillsVisibleFieldWithoutSubmittingOrOverwritingManualInput`, `staleScopeDisabledFieldAndMalformedCodesCannotFill`.
- `MobileBankClientTest.untrustedDeviceCannotReadAccountsOrAccessBusinessEndpoints`, `explicitEnrollmentOtpReplaysEnrollmentThenRequiresFreshLogin`, `combinedChallengeMetadataAndAnswersRemainSeparate`, `combinedValidationDoesNotSendIncompleteAnswersOrDiscardChallenge`.

## Exact scenes and boundaries

1. `verification-01` → `ShowcaseVerificationChapterTest.combinedQuestionSmsAutofillWaitsForExplicitVerify`, SMS autofill required. Hidden fictional login; visible question; only question-answer typing; actual current autofill callback; masked question and OTP; no login replay or private-account read during autofill; explicit Verify; exact separate posted answers; one delivery; native fictional account result. No Android one-message consent dialog claimed.
2. `verification-02` → `ShowcaseVerificationChapterTest.registrationReturnsToLoginBeforeExplicitSavedAccess`, no SMS callback. Hidden explicit saved-access login; bank requirement and consent; explicit registration; returned in-app login with no automatic unlock, new login, private read or exit; explicit saved-access tap; 6-second pending simulated biometric callback; fresh successful login; native fictional account result and Activity-open assertion. No native biometric prompt claimed.

Every network response/identity/account is fictional, client factory standalone, unexpected transport routes fail. Registration does not grant access. No result screen is manufactured. Source-defined holds/actions estimate about 52 and 66 seconds respectively before short asynchronous/rendering overhead; unmeasured, comfortably below the approximately 175-second budget. No scenario split or caption remapping required. `receipt` remains a historical capture cue for account-result footage, not a transaction-receipt claim.

## Checks completed

- `python3 scripts/check-feature-specs.py`: passed; 12 features, 0 explicit coverage gaps. Read-only structural/reference validation, not Android test execution.
- `python3 scripts/check-translations.py`: passed; 1090 entries across all seven languages. No production resources, resource call sites or translations edited.
- Read-only Python validation: exact owned JSON schema, stable two-scene/two-beat bindings, concrete current `@Test` methods, direct wrappers, one actual autofill callback and empty/filled pair, two `receipt` holds, overview scenario-2 anchor.
- In-memory `instrument_fixture` validation: exactly two test entry/finish wrappers and one outer lifecycle rule. No capture checkout created. Parent preparation finishes scenes before teardown; owned cleanup restores SMS without clearing app data.

Installed CLI resolved to `/home/dmitry.kropachev/.local/bin/codex`, reporting `codex-cli 0.163.0`. No separate CLI/reviewer process launched.

## Shared integration request and remaining verification

Parent must replace the entire shared `video-scripts.json` verification chapter with the owned fragment before preparation. It still references `LiveScreenTest.systemSmsAutofillKeepsCombinedQuestionAndWaitsForVerify` and absent obsolete `registrationResumesThroughBiometricsWithoutExitingOrReusingPassword`. Merge both owned `ShowcaseVerificationChapterTest` methods plus current goal/directions/entry. Preserve chapter position, scenario order and overview scenario-2 `receipt` anchor. No other shared fix requested.

Only the two owned source files and this report were edited. No agents spawned, Gradle run, emulator/device accessed, APK installed, bank contacted, commit created or push performed. Kotlin compilation, executed display/assertion checks, native-speed timing and final-video readability remain parent work. No real-bank compatibility, platform biometric round trip or real SMS-service recognition established.

Final SHA-256:

- `verification.json`: `5ee30cbe6e5388636d9da3ea70b7ed0280332817587e077e797ae6b7b482d0ab`
- `ShowcaseVerificationChapterTest.kt`: `dd13f3ed59bf465ce85518843e9a40d01ec9db348ee0b57f2e8c74ba5559ebdb`
