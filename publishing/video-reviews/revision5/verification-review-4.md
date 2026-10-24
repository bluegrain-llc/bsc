# Verification — independent review and fix cycle 4/5

**Result: 0 verified owned discrepancies. No chapter or Kotlin edits needed.** Both scenes, beat IDs, order and coverage remain stable. This review inspected current source and assertions; no Android execution is claimed.

## Scope and evidence

Read repository `AGENTS.md`, `README.md` current scope, website/distribution boundaries and integration guidance, `feature-specs/README.md`, `feature-specs/ui/README.md`, and applied `.agents/skills/audit-ui-contracts/SKILL.md`.

Read affected `session-and-login.md` and `bank-authorization.md` Behavior, Invariants, Entry Points and Test Places; traced `authorize-login`, `login-challenge` layout and enrollment boundary against implementation. No new pilot or production behavior change is requested.

Reviewed current owned `chapters/verification.json` and full `scripts/capture/ShowcaseVerificationChapterTest.kt`, plus shared `scripts/capture/video-scripts.json` global policy, pacing rules, verification entries and overview anchor. Reviewed capture preparation, `ShowcaseScript.kt`, `ShowcasePacing.kt` and login capture examples.

Actual implementation inspected:

- `LiveBankScreen.kt`: saved-access entry, explicit unlock callback, restore-login state, combined challenge fields and masked input, Verify enablement/submission, device requirement/consent dialog, enrollment restart-login handling and native account loading.
- `AutomaticBankCode.kt`: `manualEntry = true`, bank-offered SMS selection, one delivery per selection/generation and explicit submission separation. Current combined flow needs no obsolete Continue interaction.
- `BankSmsCodeReader.kt`: current eligible AutofillTree node, numeric-code validation, empty-input protection, fill-only system callback, lifecycle and disposal. Keyboard/service autofill does not represent one-message Android consent.
- `MobileBankClient.kt`: enrollment request, provisional/private session boundary, successful enrollment invalidation and required fresh login. `SavedLogin` and `TokenStore` signatures checked against owned implementations.

Mapped test assertions inspected:

- `LiveScreenTest.systemSmsAutofillKeepsCombinedQuestionAndWaitsForVerify` and `registrationReturnsToExplicitBiometricLoginWithoutReusingPassword`.
- `BankSmsCodeReaderTest.systemOtpFillsVisibleFieldWithoutSubmittingOrOverwritingManualInput` and `staleScopeDisabledFieldAndMalformedCodesCannotFill`.
- `MobileBankClientTest.untrustedDeviceCannotReadAccountsOrAccessBusinessEndpoints`, `explicitEnrollmentOtpReplaysEnrollmentThenRequiresFreshLogin`, `combinedChallengeMetadataAndAnswersRemainSeparate` and `combinedValidationDoesNotSendIncompleteAnswersOrDiscardChallenge`.

## Scene agreement

1. `verification-01` → `ShowcaseVerificationChapterTest.combinedQuestionSmsAutofillWaitsForExplicitVerify` (`requiresSmsAutofill: true`). Hidden fictional manual login reaches the combined challenge. Question/OTP stay separate; only the fictional question answer is entered. Test asserts an empty code and disabled Verify, invokes the actual current AutofillTree callback, then checks both masked fields, one initial login, zero private-account reads and no challenge replay before explicit Verify. Exact separate posted answers and one delivery are asserted after the tap. Production native accounts receive an 8-second result hold. Direction correctly disclaims an Android one-message consent dialog.
2. `verification-02` → `ShowcaseVerificationChapterTest.registrationReturnsToLoginBeforeExplicitSavedAccess` (`requiresSmsAutofill: false`). Hidden saved-access login reaches device validation. Explicit registration follows an 8-second requirement hold and 10-second consent hold. Successful fictional enrollment returns through production handling to signed-out entry. After an 8-second hold, assertions require one login/unlock, zero account reads and no automatic pending unlock or Activity exit. Explicit saved-access tap precedes the second simulated approval; the 6-second pending-callback hold makes that boundary readable. Fresh login loads native fictional accounts, held 8 seconds. No native biometric prompt or enrollment-as-authentication claim appears.

No obsolete money dialog, visible token OTP, storage checkbox, startup biometric request or registration auto-return-to-accounts interaction is present. Standalone fictional transport/signing/device/customer/account data require no inherited integration config. Unexpected routes throw. No result UI is fabricated.

Source timing remains approximately 52 seconds and 74 seconds, excluding hidden setup and short asynchronous work; comfortably below the approximately 175-second scenario budget. These are estimates, not measured recordings. No caption remapping or scenario split needed.

## Validation and resolved concern

- `python3 scripts/check-feature-specs.py`: passed; 12 features and 0 explicit coverage gaps. Structural/reference validation only.
- Read-only Python checks: owned JSON schema, two stable beat/scene bindings, concrete current `@Test` methods and shared overview scenario-2 `receipt` anchor passed.
- In-memory `instrument_fixture` check: exactly two enter/finish wrappers, one lifecycle rule, all raw click/text/scroll calls rewritten, actual OTP callback preserved, and one empty/filled SMS pair retained.

Raw setup/scroll calls initially raised a provenance concern. Current shared preparation rewrites them to capture wrappers; therefore no missing-event finding is warranted. Parent lifecycle finishes the visible scene before teardown; owned cleanup restores SMS and has no destructive preference clearing.

Owned source hashes stayed unchanged:

- `verification.json`: `ede48d0fdb33b50995eee7fd65cc502b127bf08cba3c7313771d0b964564aed5`
- `ShowcaseVerificationChapterTest.kt`: `33ebad7843a167205e32143b016ee52b49334409fdaaca2709407f96fd77ea0a`

## Shared preparation request

Parent must replace the entire shared `video-scripts.json` verification chapter with the owned fragment before preparation. Shared file still selects `LiveScreenTest.systemSmsAutofillKeepsCombinedQuestionAndWaitsForVerify` and obsolete/absent `registrationResumesThroughBiometricsWithoutExitingOrReusingPassword`. Replace them with the two owned `ShowcaseVerificationChapterTest` methods above and merge current goal, directions and entry. Preserve chapter position, two scenarios and overview scenario-2 `receipt` anchor. This is pending parent integration, not an owned-fragment defect. No other shared or production fix requested.

## Limits and changes

Only this report was written. No subagents, Gradle, emulator/device actions, APK installation, bank contact, commits or pushes. Compilation, runtime assertions, actual viewport visibility, native-speed timing and final-video readability remain parent checks. Markdown source was inspected; rendered Markdown and Android UI were unavailable for this review. No live-bank compatibility, biometric platform round trip or real SMS-service recognition is established by these fixtures.
