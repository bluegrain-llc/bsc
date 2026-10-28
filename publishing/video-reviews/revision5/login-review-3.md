# Login independent review and fix — cycle 3 of 5

Result: **0 verified findings.** Current revised login scenarios agree with inspected production behavior. No scenario or Kotlin changes needed. Wrote only this report.

## Evidence inspected

- `AGENTS.md`; `README.md`, including current scope and the separate `bsc-pages` website/media handoff; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md`, session/login and bank-authorization Behavior, Invariants, Entry Points and mapped tests. Compared login/authorize-login transition tables and signed-out, biometric and login-challenge layouts to current implementation. Reviewed Markdown source; no rendered Markdown or recorded screen was available. No new UI pilot was accepted.
- Current owned `chapters/login.json` and full `scripts/capture/ShowcaseLoginChapterTest.kt`; shared `scripts/capture/video-scripts.json` global SMS/timing rules, existing login chapter and overview excerpt requirements.
- Current `LiveBankScreen.kt`: client/token-store injection, manual credential entry, `unlockSavedLogin`, `submitLogin`, `handleLogin`, signed-out primary and other-account actions, OTP field/Verify gates, approved-message callback and account/result surface.
- `SmsUserConsent.kt`, `BankSmsCodeReader.kt`, `AutomaticBankCode.kt`: current-target binding, one-message receive boundary, lifecycle checks, automatic eligibility, direct-SMS selection and distinct non-submitting system-autofill callback.
- `MobileBankClient.kt`: authenticated account reads and suppression of media discovery when `ShowTokenMediaOption` is false.
- Existing `LiveScreenTest.kt` methods: `homeSavedUsernameWaitsForDialogAndExplicitBiometricLogin`, `useAnotherAccountOpensEditableManualLoginWithoutBiometrics`, `savedLoginWaitsForBiometricsThenSubmitsAutomatically`, `approvedSmsMessageCompletesOnlyTheCurrentSmsLoginWithoutAnExtraVerifyTap`, `staleOrDeclinedSmsConsentCannotSubmitALogin`, `systemSmsAutofillRequiresExplicitLoginVerification`, `systemSmsAutofillKeepsCombinedQuestionAndWaitsForVerify`.
- `SpanishTestTheme.kt` helpers and `ShowcaseScript.kt` / `ShowcasePacing.kt` for wrapper signatures, quiet credential setup, scene start, pacing, synthetic callback provenance and ending holds.

## Exact scenes and conclusions

| Beat | Scene | Evidence and conclusion |
| --- | --- | --- |
| `login-01` | `ShowcaseLoginChapterTest#approvedOneMessageSmsContinuesCurrentLoginOnce` | Real credential dialog uses fictional input during quiet setup. Visible scene begins at empty SMS-only field with disabled Verify. Injects `SmsConsentSession.pendingTarget` plus `receive`, matching the existing approved-message test boundary. Production callback performs automatic verification. Assertions require exact challenge/code replay, two login calls, one account read, disappearing challenge controls and no repeat submission on duplicate callback. Result gets 8 seconds. No manually typed SMS or claimed native consent dialog. |
| `login-02` | `ShowcaseLoginChapterTest#savedAccessStartsOnlyAfterExplicitTapThenBankLogin` | Signed-out native home shows fictional saved username and separate other-account action. Asserts zero startup unlocks/bank requests. Explicit primary tap requests exactly one unlock; pending callback still causes no request. Simulated approval submits normal fake-bank login once and loads native accounts once. No credential dialog or extra login tap. Result gets 8 seconds. No claimed native biometric prompt. |

The current production code keeps OTP entry and Verify visible even when approved-message continuation is eligible (`manualEntry = true`). Keyboard/service autofill uses a separate callback and does not auto-submit. Combined questions and operations retain explicit Verify; neither scene depicts them as automatic.

Both scenes use the production `LiveBankScreen`, standalone fictional `MobileBankClient`, injected no-op SMS listener and private uniquely named helpers. Empty in-memory token storage prevents inherited enrollment state. Transport branches are explicit method/path matches; unexpected routes throw and are asserted absent. Native account content comes from fictional bank responses, not a fabricated result composable. No inherited signing/integration file is required.

Scene/beat counts, IDs and order remain stable. Both beat directions describe current controls and callback boundaries. The SMS event retains `type: sms-autofill` for the existing overview excerpt and explicitly records synthetic approved-message provenance with `systemDialogShown: false`. Saved-access provenance likewise identifies the synthetic callback. Captions must retain these disclosures.

## Checks

- `python3 scripts/check-feature-specs.py`: passed. Twelve features validated; zero explicit missing expectations. Structural result only; no Android test execution.
- Read-only Python checks: passed required JSON shape, stable two-scene/beat order, concrete existing `@Test` targets, Boolean SMS flags, approved-message/saved-access callback calls, two 8-second result holds, no direct SMS text-input wrapper and unexpected-route assertions.
- Static helper/signature and implementation comparison completed. Timing remains approximately 30–45 seconds per scene, based on global opening/ending holds and local holds; below the approximately 175-second budget by inspection, not measured recording.

## Changes, limits and handoff

No changes to `chapters/login.json` or `scripts/capture/ShowcaseLoginChapterTest.kt`. No fixes invented to meet a quota. No shared-fix requests.

Shared `video-scripts.json` still references the earlier `LiveScreenTest` bindings. Parent already owns merging the revised fragment; use the two exact dedicated methods above before preparation, compilation and recording. This is the planned merge handoff, not a new chapter defect.

No Gradle, emulator/device/ADB operation, APK installation, bank contact, subagent, commit, push, production/resource/translation/website edit or shared-file edit performed. Used this installed agent process; no alternate Codex process invoked. Installed executable reports `/home/dmitry.kropachev/.local/bin/codex`, `codex-cli 0.163.0`; this check alone does not establish fork ancestry.

Parent must compile, rehearse both exact scenes, inspect scrolling/framing and actual native-speed duration, then record. Runtime assertions, native Android consent presentation, real biometrics/Keystore and owner-account compatibility remain unverified here. Review cycle 3 complete.
