# Verification chapter — initial revision

Completed initial revision of both verification scenarios. Chapter ID, two-scene order, two beat IDs/titles, quiet setup, scene schema and SMS flags remain stable. Only the owned chapter fragment and new capture-only Kotlin class changed. No production, shared helper, resource, website or existing app-test file changed.

## Inspected evidence

- `AGENTS.md`; `README.md` current scope, signed-out entry, current registration behavior and separate `bsc-pages` ownership.
- `.agents/skills/audit-ui-contracts/SKILL.md`, `feature-specs/README.md`, `feature-specs/ui/README.md`.
- `feature-specs/session-and-login.md`: Behavior, explicit login/biometric flow, setup boundary, Entry Points, Invariants and mapped Android/network tests.
- `feature-specs/bank-authorization.md`: combined challenge, delivery, autofill versus verification, callback boundaries, Entry Points, Invariants and mapped tests.
- `feature-specs/ui/layouts.md#login-challenge` and `bank-authorization.md#authorize-login`: separate question/token fields, explicit Verify and conditional Android consent surface. Device enrollment remains an explicit behavior boundary in the UI pilot.
- Actual `LiveBankScreen.kt`: saved-access entry, unlock callback, registration confirmation, `handleLogin` restart behavior, device-pending composables, separate masked combined fields and Verify enablement.
- Actual `MobileBankClient.kt`: pending combined challenge and delivery IDs, enrollment request, `finishEnrollment` session clearing/revocation, fresh trusted login, account-access boundary. Also read `LiveTransferOptionsCache.kt`, `LiveCards.kt`, `BankSmsCodeReader.kt`, `AutomaticBankCode.kt`, `BiometricLogin.kt` and `TokenStore` signatures.
- Existing `LiveScreenTest.kt`: `systemSmsAutofillKeepsCombinedQuestionAndWaitsForVerify`, `registrationReturnsToExplicitBiometricLoginWithoutReusingPassword`, fake transport, saved-access implementation and masked field assertion pattern.
- Existing network tests `combinedChallengeMetadataAndAnswersRemainSeparate`, `combinedValidationDoesNotSendIncompleteAnswersOrDiscardChallenge`, combined enrollment test; `BankSmsCodeReaderTest` current autofill callback signature.
- Full `scripts/capture/video-scripts.json`, `ShowcaseScript.kt`, `ShowcasePacing.kt`, `ShowcaseMoneyUxTest.kt`, `ShowcaseSmsSettingsTest.kt`, and `scripts/prepare-showcase-capture.py` lifecycle and rewrite rules.

## Findings and fixes

1. Old second-scene binding referenced nonexistent `registrationResumesThroughBiometricsWithoutExitingOrReusingPassword`. Current mapped test is named `registrationReturnsToExplicitBiometricLoginWithoutReusingPassword`; current production flow returns to signed-out login without another automatic unlock. New capture method demonstrates the return, holds it, asserts no extra login/unlock/private read, then taps saved access and approves an injected callback explicitly.
2. Old second direction skipped the required saved-access tap and could imply enrollment grants authentication or automatically reopens biometrics. Rewritten direction separates registration confirmation, completed registration, explicit fresh sign-in, simulated biometric approval and successful trusted-bank account read.
3. Existing combined test has correct basic behavior but no chapter-specific assertions/holds for empty/filled masked fields or result pacing. Dedicated first scene shows the actual question and separate SMS field, injects the current `AutofillTree` node callback, checks Verify disabled while empty, checks no submission/read after fill, and checks the posted primary and secondary answers after explicit Verify.
4. Password-transformed fields expose masked semantics. New tests assert bullet counts, matching current instrumentation patterns; they never require visible OTP digits.
5. Biometric fixture has no real system prompt. Direction explicitly labels callback simulation; event provenance logs the injected callback. Android keyboard/service autofill is likewise described as an injected callback and never as a native one-message consent dialog.
6. No old navigation-more entry, token-code display, token-storage checkbox, separate money confirmation or production behavior workaround introduced. New fake transport errors on unexpected routes and supports only authentication, offered delivery, device registration, account reads and current read-only home preloads/catalogues. Token vault and saved access are isolated in private fixture types.

## Exact scenes

| Order / beat | Old binding | Revised binding |
| --- | --- | --- |
| 1 / `verification-01` | `LiveScreenTest#systemSmsAutofillKeepsCombinedQuestionAndWaitsForVerify` | `ShowcaseVerificationChapterTest#combinedQuestionSmsAutofillWaitsForExplicitVerify` |
| 2 / `verification-02` | `LiveScreenTest#registrationResumesThroughBiometricsWithoutExitingOrReusingPassword` | `ShowcaseVerificationChapterTest#registrationReturnsToLoginBeforeExplicitSavedAccess` |

`requiresSmsAutofill` remains true only for scene 1. Both methods are concrete `@Test` declarations in `scripts/capture/ShowcaseVerificationChapterTest.kt`. New helper uses nested private fixture types, its own Spanish composition and standalone fictional client signing/device configuration; no inherited integration assets or saved device state required.

Initial login executes before `scene-start`, so exported footage starts at combined verification or device validation. Scene 2 intentionally shows the returned signed-out entry and subsequent explicit saved-access tap because those are the behavior being explained. Visible interactions use capture wrappers; raw interactions only perform hidden setup. SMS callback uses `showcaseBeforeSms`/`showcaseAfterSms`, not text input. Settings remain enabled/SMS throughout and cleanup restores both without clearing them.

Scene 1 holds question 8 seconds, empty SMS 3 seconds, filled masked SMS 5.5 seconds and final accounts 8 seconds, plus normal capture pacing. Scene 2 holds device requirement 8 seconds, registration consent 10 seconds, returned login 8 seconds, simulated biometric callback pending 6 seconds and final accounts 8 seconds. Estimated scripted duration roughly 50–80 seconds per scene, below the ~175-second budget; actual run duration needs parent rehearsal. Both final account holds use `receipt` cue to preserve existing overview anchor (scene 2), without claiming that accounts constitute a financial receipt.

## Verification performed

- `python3 scripts/check-feature-specs.py` passed: 12 features, no structural/reference errors or declared explicit coverage gaps. This did not execute Android or bank tests.
- JSON parsed successfully with `python3 -m json.tool`.
- Read-only Python checks verified required schema values, stable scene/beat counts and IDs, exact scene-to-`@Test` bindings, lifecycle class marker, before/after SMS helpers, forbidden manual-SMS absence and strict unexpected-route branch.
- `git diff --check` passed. New Kotlin class also inspected against actual helper, Compose, fake transport, saved-access and token-store signatures.
- Installed executable resolves to `/home/dmitry.kropachev/.local/bin/codex`; reports `codex-cli 0.163.0`. This revision ran in the user-provided Codex process. No alternative agent/model process invoked.

No Gradle, Kotlin compilation, emulator, device, APK install, live bank call, recording, commit, push or sub-agent launch performed. These are parent-owned. Rendered Markdown/visual UI was not inspected; source/table trace and structural checker do not establish runtime layout, owner-account compatibility or final video quality. Five independent review/fix cycles and final videos remain parent workflow steps; this report covers initial chapter revision only.

## Parent preparation / shared requests

1. Merge the owned `verification.json` fragment into the shared storyboard and copy the new capture helper through normal preparation. Existing preparer detects the exact `class ShowcaseVerificationChapterTest {` marker and injects `ShowcaseScript` lifecycle; this file already uses wrappers and must not receive generic existing-test interaction rewrites.
2. Run compilation and both exact scene methods in the disposable capture checkout, followed by native-speed rehearsals/recording. Check empty/filled masked field viewport, readable registration dialog, fresh-login info visibility and result holds from actual screenshots/events.
3. Preserve exported-footage trim at `scene-start`; initial saved-access callback provenance precedes that boundary by design.

No shared code fix required by inspected evidence. No caption count/order migration needed; scene 2 caption meaning must include explicit saved-access tap and simulated biometrics, as recorded in the revised direction.
