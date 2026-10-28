# Verification — independent review and fix cycle 3/5

Result: **0 verified discrepancies in the current owned chapter.** No Kotlin or scenario edits required. Both scenarios, methods, beat IDs and their order remain unchanged.

## Evidence reviewed

- `AGENTS.md`; `README.md` current Android scope, website ownership and integration boundaries; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md`, session/login and bank-authorization Behavior, Invariants, Entry Points and mapped Test Places, the `authorize-login` flow and `login-challenge` layout. Device enrollment remains an explicit boundary in the UI pilot.
- Owned `chapters/verification.json` and `scripts/capture/ShowcaseVerificationChapterTest.kt`; shared `scripts/capture/video-scripts.json`, including global SMS rules, timing, chapter bindings and overview anchors.
- Actual `LiveBankScreen.kt`: saved-access tap/unlock, combined question/token fields, Verify enablement and submission, delivery callback, registration dialog, restart-login handling, private-account loading and Activity return behavior.
- Actual `AutomaticBankCode.kt`: always-visible manual fields, bank-offered SMS selection and bounded delivery. Actual `BankSmsCodeReader.kt`: current eligible OTP node, guarded fill-only callback and node disposal. No obsolete Continue step is needed with the current coordinator.
- `MobileBankClient.kt`: combined-answer replay, supported media and delivery-ID updates, provisional/trusted device gating, enrollment and fresh-login return. Checked `SavedLogin` and `TokenStore` signatures against the capture implementations.
- Mapped instrumentation assertions in `LiveScreenTest.systemSmsAutofillKeepsCombinedQuestionAndWaitsForVerify`, `systemSmsAutofillRequiresExplicitLoginVerification`, and `registrationReturnsToExplicitBiometricLoginWithoutReusingPassword`; both `BankSmsCodeReaderTest` cases. Mapped JVM assertions in `MobileBankClientTest.untrustedDeviceCannotReadAccountsOrAccessBusinessEndpoints`, `explicitEnrollmentOtpReplaysEnrollmentThenRequiresFreshLogin`, `combinedChallengeMetadataAndAnswersRemainSeparate`, and `combinedValidationDoesNotSendIncompleteAnswersOrDiscardChallenge`.
- Capture helper and preparation behavior in `ShowcaseScript.kt`, `ShowcasePacing.kt`, `ShowcaseLoginChapterTest.kt` and `prepare-showcase-capture.py`.

These are inspected source assertions, not executed Android/JVM test results.

## Exact scenes and semantic agreement

1. **verification-01 — `ShowcaseVerificationChapterTest.combinedQuestionSmsAutofillWaitsForExplicitVerify`** (`requiresSmsAutofill: true`). Hidden manual login reaches the current combined bank challenge. The scene enters only the fictional question answer. Empty OTP and disabled Verify are asserted before invoking the actual current `AutofillTree` callback. After the fill, the scenario asserts masked answer/code fields, no login replay and no account read. Only explicit Verify submits; the resulting request is checked for separate exact question/OTP answers and one delivery. Native fictional accounts receive an 8-second result hold. The direction correctly distinguishes this injected autofill callback from an Android one-message consent dialog.
2. **verification-02 — `ShowcaseVerificationChapterTest.registrationReturnsToLoginBeforeExplicitSavedAccess`** (`requiresSmsAutofill: false`). Hidden initial saved-access login reaches untrusted-device validation. Registration remains explicit, with an 8-second requirement hold and a 10-second consent hold. Production enrollment handling returns to signed-out entry. During the returned-login hold, assertions forbid automatic biometric unlock, another login, account reads and Activity exit. Explicit saved-access tap precedes the second simulated biometric approval; fresh bank login then loads accounts, held for 8 seconds. The scenario does not claim a native biometric prompt is shown or that registration itself authenticates.

Both directions match the actual current UI. Fixture signing/device values, customer, username and account are fictional; a standalone client factory needs no private integration configuration. Unexpected transport routes fail. Result screens come from production state transitions. No token codes, obsolete money dialog or synthetic result composable is introduced.

No scenario replacement/addition or caption remapping is needed. Approximate scripted durations remain about 52 seconds and 74 seconds respectively, excluding hidden setup and short asynchronous work; both fit the approximately 175-second budget. These are source estimates, not measured recordings.

## Checks and findings

- `python3 scripts/check-feature-specs.py`: passed; 12 features, 0 explicit coverage gaps. Read-only structural/reference check.
- Read-only Python validation: fragment schema, two stable scene/beat bindings, concrete `@Test` methods and shared overview scenario 2 / `receipt` anchor passed.
- In-memory `instrument_fixture` transform: both test lifecycle wrappers and pre-teardown finishes injected, raw click/text/scroll calls rewritten to capture wrappers, actual OTP callback retained, and exactly one SMS empty/filled pair preserved. Thus the raw setup/scroll calls in the owned source do not constitute a missing-provenance finding in prepared capture.
- Current file hashes:
  - `verification.json`: `ede48d0fdb33b50995eee7fd65cc502b127bf08cba3c7313771d0b964564aed5`
  - `ShowcaseVerificationChapterTest.kt`: `33ebad7843a167205e32143b016ee52b49334409fdaaca2709407f96fd77ea0a`

**Verified owned findings: 0. Fixes: none required.**

## Shared preparation request

Merge the owned verification fragment into shared `video-scripts.json` before preparation. The shared file still selects old `LiveScreenTest` entries, including absent `registrationResumesThroughBiometricsWithoutExitingOrReusingPassword`, and describes the obsolete registration return. Replace the entire verification chapter with the current fragment. Preserve chapter position, two scenarios and the scenario-2 `receipt` overview anchor. This is pending parent-owned integration, not an owned-fragment defect. Keep the existing parent lifecycle injection and finish ordering; no additional shared helper or production fix requested.

## Limits and edits

Only this report was written. No other agent's files changed. No subagents, Gradle, emulator/device actions, APK installation, bank contact, commits or pushes. Kotlin compilation, runtime assertions, viewport visibility, native-speed duration and final-video readability remain parent checks. Markdown source was inspected; rendered Markdown and rendered Android UI were not inspected. No new pilot acceptance or live-bank compatibility is claimed.
