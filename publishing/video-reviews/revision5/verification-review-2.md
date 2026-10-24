# Verification — independent review and fix cycle 2/5

Result: **0 verified discrepancies in the current owned chapter.** No Kotlin or JSON changes required. Both scenes and stable beat IDs retain their order. This report records an independent source review, not a repeated execution of cycle 1.

## Scope and evidence inspected

- Repository `AGENTS.md`; `README.md` current Android scope, website/public distribution ownership and integration boundaries; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md`, session/login and bank-authorization Behavior, Invariants and mapped test places, `authorize-login` flow, and `login-challenge` semantic layout. Read native-token Behavior/Invariants to verify that this chapter does not introduce obsolete token controls or disclose generated codes. Enrollment remains an explicit pilot boundary.
- Owned `verification.json` and `ShowcaseVerificationChapterTest.kt`; full shared `scripts/capture/video-scripts.json`, including SMS policy, quiet setup, timing/rules, chapter ordering and overview anchors.
- Actual current `LiveBankScreen.kt`: saved-access entry and unlock, manual dialog, combined challenge fields and explicit Verify, SMS-delivery continuation, registration confirmation, DevicePending.restartLogin handling and native accounts loading.
- Actual current `AutomaticBankCode.kt`: `manualEntry = true`, eligibility/channel selection and bounded delivery; `BankSmsCodeReader.kt`: current AutofillTree node and fill-only callback; `MobileBankClient.kt`: combined-answer replay, delivery media, enrollment, fresh-login return and trusted-device gating.
- `SavedLogin` and `TokenStore` interface declarations; capture examples in `ShowcaseLoginChapterTest.kt`; `ShowcasePacing.kt`, `ShowcaseScript.kt` and `prepare-showcase-capture.py`.
- Mapped instrumentation evidence: `LiveScreenTest.systemSmsAutofillKeepsCombinedQuestionAndWaitsForVerify`, `systemSmsAutofillRequiresExplicitLoginVerification`, `combinedQuestionAndTokenRemainSeparateBeforeBankAuthentication`, `registrationReturnsToExplicitBiometricLoginWithoutReusingPassword`; `BankSmsCodeReaderTest.systemOtpFillsVisibleFieldWithoutSubmittingOrOverwritingManualInput` and `staleScopeDisabledFieldAndMalformedCodesCannotFill`.
- Mapped JVM evidence: `MobileBankClientTest.combinedChallengeMetadataAndAnswersRemainSeparate`, `combinedValidationDoesNotSendIncompleteAnswersOrDiscardChallenge`, `untrustedDeviceCannotReadAccountsOrAccessBusinessEndpoints`, `explicitEnrollmentOtpReplaysEnrollmentThenRequiresFreshLogin`.

Mapped test names establish inspected assertions and intended coverage only; no Kotlin test execution is claimed.

## Exact scene review

### verification-01 — combinedQuestionSmsAutofillWaitsForExplicitVerify

Binding: `ShowcaseVerificationChapterTest.combinedQuestionSmsAutofillWaitsForExplicitVerify`, `requiresSmsAutofill: true`.

Hidden fictional login reaches the actual combined challenge. Current code always keeps manual fields visible; no obsolete Continue step is required. Scenario enters only the fictional security answer, asserts empty OTP and disabled Verify, then supplies the OTP through the actual eligible `AutofillTree` callback. It holds the empty/filled states and checks that autofill neither replays login nor reads accounts. Masked semantics are checked; the subsequent real client replay separately checks the exact answer and OTP values. Only the explicit Verify tap reaches native accounts. One delivery and no enrollment are asserted. Result hold is 8 seconds. No Android one-message consent dialog is claimed.

### verification-02 — registrationReturnsToLoginBeforeExplicitSavedAccess

Binding: `ShowcaseVerificationChapterTest.registrationReturnsToLoginBeforeExplicitSavedAccess`, `requiresSmsAutofill: false`.

Initial saved-access tap and simulated approval remain hidden. Actual untrusted-device UI opens registration confirmation, held for 10 seconds before explicit request. Synthetic bank completion follows the production restartLogin path, returns to signed-out entry and cannot grant accounts. During the 8-second returned-login hold, assertions forbid automatic biometric unlock, fresh login, account read or Activity exit. Explicit saved-access tap precedes the second simulated approval; only the resulting fresh bank login reaches native accounts. Accounts stay visible for 8 seconds. Neither actual system biometric UI nor owner/bank compatibility is claimed.

Transport/data are fictional, standalone client factories supply signing/device values, unexpected routes throw, token store cannot enroll, and result screens come through production state transitions. No fake bank-result composable or demo fallback is introduced. Existing receipt hold cue remains stable for the shared overview anchor; the held screen is accounts, not a financial receipt.

Both scenarios remain comfortably below the approximately 175-second budget by source timing: roughly 52 seconds combined and 74 seconds registration, plus short asynchronous work/hidden setup. These are estimates, not measured recordings. Counts/order/caption mapping are unchanged.

## Potential issue checked and dismissed

Raw semantic scroll calls initially appeared to omit capture provenance. Inspection of `prepare-showcase-capture.py` confirmed that `instrument_fixture` rewrites interactions for capture helper classes as well as reused app tests. An in-memory transform of this exact owned class confirmed all raw click/text/scroll calls become logging wrappers while preserving the real autofill callback. No recording discrepancy or source fix remains. Hidden login actions still use quiet-setup handling; semantic scrolling is logged honestly without fabricated swipe rings.

## Checks performed

- `python3 scripts/check-feature-specs.py` passed: 12 features, 0 explicit coverage gaps. Structural/reference validation only.
- Read-only Python validation passed: fragment schema, two scenes, stable `verification-01`/`verification-02` beat IDs, expected scene class and both concrete `@Test fun` bindings.
- Read-only in-memory call to current `instrument_fixture` passed: both lifecycle test-body wrappers and finishes present; capture lifecycle rule injected; raw click/text/scroll calls rewritten; one SMS-before/after pair and actual `onFill` callback preserved. No disposable checkout or generated file written.
- Reviewed snapshots:
  - `verification.json`: `ede48d0fdb33b50995eee7fd65cc502b127bf08cba3c7313771d0b964564aed5`
  - `ShowcaseVerificationChapterTest.kt`: `33ebad7843a167205e32143b016ee52b49334409fdaaca2709407f96fd77ea0a`

## Shared preparation requests

1. Merge the owned verification fragment into shared `video-scripts.json` before preparing capture. Shared JSON still binds old `LiveScreenTest` methods, including absent `registrationResumesThroughBiometricsWithoutExitingOrReusingPassword`. Replace the verification chapter with the fragment, preserving chapter position and overview scenario 2 / receipt anchor. No other shared edit requested.
2. Keep parent-owned lifecycle injection and SMS restoration/finish ordering. This fixture already enables/restores assistance and SMS before parent finish; teardown restoration remains a fallback.

## Limits and edits

Only this report was written. Owned Kotlin and JSON are unchanged; other agents' work untouched. No agents spawned, commits, pushes, bank requests, Gradle, device/emulator access or APK installation. Compilation, runtime assertions, precise viewport visibility, native-speed duration and exported video readability remain parent checks. Markdown source was inspected; no rendered Markdown or rendered Android UI acceptance is claimed. Synthetic fixtures establish no owner-account or live-bank compatibility.
