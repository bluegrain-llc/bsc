# Verification chapter — independent review and fix cycle 1/5

Result: **0 verified discrepancies in the owned revised chapter.** No scenario or Kotlin edits needed. Both scenarios and beat IDs remain in their current order. No findings invented to fill a quota.

## Inspected evidence

- Repository `AGENTS.md`, `README.md` current scope, website/public-distribution ownership, integration boundaries, and `feature-specs/README.md` review/test rules.
- `.agents/skills/audit-ui-contracts/SKILL.md`, `feature-specs/ui/README.md`, bank authorization `authorize-login` flow, linked `login-challenge` layout, and session/login Behavior, Subfeatures, Invariants, Entry Points and Test Places. Enrollment remains an explicit boundary rather than a claim of full pilot coverage.
- Current production composables and state transitions: `LiveBankScreen.kt` (manual entry, saved-access unlock, combined fields, Verify enablement/submission, enrollment consent, restartLogin handling); `AutomaticBankCode.kt` (current `manualEntry = true`, bank-offered SMS selection, delivery generation); `BankSmsCodeReader.kt` (current eligible OTP node and fill-only autofill); `SmsUserConsent.kt` (distinct approved-message path).
- `MobileBankClient.kt` login, separate combined-answer replay, supported delivery/requestToken, enrollDevice, finishEnrollment and trusted-device gating; `SavedLogin` and `TokenStore` interface signatures.
- Mapped existing tests: `LiveScreenTest.systemSmsAutofillKeepsCombinedQuestionAndWaitsForVerify`, `systemSmsAutofillRequiresExplicitLoginVerification`, `registrationReturnsToExplicitBiometricLoginWithoutReusingPassword`, approved/stale SMS-consent tests; `AutomaticOperationCodeTest` fixture/autofill conventions. Existing mapped tests are evidence of intended coverage, not tests executed in this cycle.
- Full `scripts/capture/video-scripts.json` global policies and existing chapter set; dedicated owned Kotlin source; `ShowcaseScript.kt` and `ShowcasePacing.kt` wrappers, quiet setup, SMS event provenance, holds and lifecycle expectations.

## Reviewed exact scenes

1. `ShowcaseVerificationChapterTest.combinedQuestionSmsAutofillWaitsForExplicitVerify` / `verification-01`: hidden manual login; current separate question and OTP fields; fictional answer entered through pacing wrapper; empty field and disabled Verify asserted; actual current AutofillTree callback supplies OTP; no additional login/account read before explicit Verify; separate submitted answer/OTP values checked; native fictional accounts result held 8 seconds. No Android consent dialog claimed. Current production coordinator keeps manual fields visible, so no obsolete Continue interaction is needed.
2. `ShowcaseVerificationChapterTest.registrationReturnsToLoginBeforeExplicitSavedAccess` / `verification-02`: hidden first saved-access tap/callback; bank-controlled untrusted-device requirement; explicit registration action and 10-second consent read; enrollment response returns in-app login; no automatic unlock/login/private account read; explicit saved-access tap and simulated callback; fresh bank login then native accounts; Activity and onExit assertions preserve in-app return semantics. No genuine system biometric prompt claimed.

Fixtures use fictional credentials, account and customer/device IDs, fake signing values and a standalone MobileBankClient factory. Token store cannot enroll. Unexpected transport paths throw. Native result UI is populated through the real login/accounts state machine, rather than a fabricated result screen. Explicit enrollment and combined-question Verify gates remain intact. SMS settings restore before parent-owned finish handling. Unique owned helper types stay nested/private.

Pacing estimate from current helpers: combined scene approximately 52 seconds, registration scene approximately 74 seconds, excluding short asynchronous waits/hidden setup. Both leave ample room below the approximately 175-second native-speed budget. Final native accounts hold is 8 seconds; registration consent hold is 10 seconds. Timing estimates are source calculations, not measured recordings.

## Checks performed

- `python3 scripts/check-feature-specs.py`: passed; 12 features, 0 explicit coverage gaps; read-only structural/reference validation only.
- Read-only Python validation: owned JSON parses; expected schema fields/types, two scenes, two stable beat IDs and both concrete `@Test fun` bindings verified.
- Reviewed source snapshot SHA-256:
  - `verification.json`: `ede48d0fdb33b50995eee7fd65cc502b127bf08cba3c7313771d0b964564aed5`
  - `ShowcaseVerificationChapterTest.kt`: `33ebad7843a167205e32143b016ee52b49334409fdaaca2709407f96fd77ea0a`

## Shared preparation request

Parent must merge the verification fragment into shared `video-scripts.json` before preparation. Current shared JSON still selects old `LiveScreenTest` entries, including absent `registrationResumesThroughBiometricsWithoutExitingOrReusingPassword`. Replace both scene bindings and chapter text with this already revised fragment. Retain existing chapter/beat IDs and scenario order. This is the expected pending shared merge, not an owned-fragment defect. Parent also owns ShowcaseScript lifecycle injection and finish/cleanup ordering. No other shared fix identified.

## Limits

No Gradle, emulator, device, APK installation, bank contact, commit, push or subagent activity. Compilation, runtime assertions, precise viewport visibility, actual duration and exported-video readability remain parent compilation/rehearsal/recording checks. Contracts were reviewed as Markdown source; no rendered UI or rendered Markdown acceptance claimed. Synthetic fixtures establish no live-bank compatibility or owner-account access. Only this report was written; other agents' work untouched.
