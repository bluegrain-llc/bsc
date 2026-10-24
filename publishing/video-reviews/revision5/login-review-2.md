# Login independent review and fix — cycle 2 of 5

Result: **0 verified findings.** Independently traced the current revised chapter against current production composables, service paths, UI contracts and mapped tests. No scenario or Kotlin changes needed. Only this report was written; no findings invented.

## Evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, integration restrictions and separate website/media publishing boundaries; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`; read `feature-specs/ui/README.md`, affected session/login and bank-authorization Behavior, Invariants, Entry Points and Test Places. Inspected login/authorization transition tables and signed-out, credentials, biometric and login-challenge semantic layout rows.
- Current owned `chapters/login.json` fragment and complete `scripts/capture/ShowcaseLoginChapterTest.kt`. Read shared `scripts/capture/video-scripts.json`, including global SMS policy, timing/rules, old login scene bindings and overview excerpt requirements. Shared policy still awaits the parent's fragment merge.
- Production `LiveBankScreen.kt`: standalone client injection, token-store injection, signed-out primary/other-account actions, manual dialog, `unlockSavedLogin`, `submitLogin`, `handleLogin`, current answer-field/Verify conditions and approved-message automatic continuation, account reads and optional background reads.
- Production `SmsUserConsent.kt`, `BankSmsCodeReader.kt`, `AutomaticBankCode.kt`, `BiometricLogin.kt`, `MobileBankClient.kt`, `TokenBscHelp.kt`, `LiveCards.kt`, and `LiveTransferOptionsCache.kt` for callback, delivery, authentication and post-login boundaries.
- Existing `LiveScreenTest.kt` cases: `homeSavedUsernameWaitsForDialogAndExplicitBiometricLogin`, `useAnotherAccountOpensEditableManualLoginWithoutBiometrics`, `savedLoginWaitsForBiometricsThenSubmitsAutomatically`, `approvedSmsMessageCompletesOnlyTheCurrentSmsLoginWithoutAnExtraVerifyTap`, `staleOrDeclinedSmsConsentCannotSubmitALogin`, `systemSmsAutofillRequiresExplicitLoginVerification`, and `systemSmsAutofillKeepsCombinedQuestionAndWaitsForVerify`.
- `SpanishTestTheme.kt` helper signatures and `ShowcaseScript.kt` / `ShowcasePacing.kt` quiet setup, holds, event metadata and wrappers. Inspected capture preparation's lifecycle and action-wrapper injection.

## Scene agreement

| Beat | Concrete scene | Review conclusion |
| --- | --- | --- |
| `login-01` | `ShowcaseLoginChapterTest#approvedOneMessageSmsContinuesCurrentLoginOnce` | Quiet native credential entry leads to the current empty SMS-only field and disabled Verify. Uses the actual `SmsConsentSession.receive` callback boundary, with the current target, rather than typing SMS. Production may continue once after approval. Assertions check exact challenge/code replay, two authentication calls, one account read and duplicate-callback suppression. Accounts receive an 8-second hold. |
| `login-02` | `ShowcaseLoginChapterTest#savedAccessStartsOnlyAfterExplicitTapThenBankLogin` | Starts on signed-out welcome with saved fictional username and other-account action. Asserts zero startup unlocks/requests, then one unlock from the explicit primary tap. Simulated approval triggers one normal bank authentication and one account read. No credential dialog or extra login action is claimed. Accounts receive an 8-second hold. |

The current code field and Verify action remain visible (`BankCodeVerification.manualEntry` is true), even for eligible approved-message automatic continuation. System autofill uses a distinct non-submitting callback. Combined questions and operations retain explicit verification; the chapter neither changes nor claims to demonstrate automatic submission for them.

The fake transport's exact method/path branches match anonymous authentication, personal authentication, account summary, transfer-context preloads and read-only card catalogue requests. `ShowTokenMediaOption:false` suppresses the optional media endpoint for this direct SMS challenge. Unknown routes throw and are collected for assertions. Fictional trusted-device metadata permits the genuine account composable; no fabricated result screen or production override is used. Saved-access and token-store helper types are uniquely named and private. No private signing/integration configuration is needed.

Both chapter scenes, beat IDs and order remain unchanged. No caption mapping replacement/addition required. Scene 1 retains the `sms-autofill` event required by the overview. Events explicitly identify synthetic approved-message and saved-login approval callbacks and set `systemDialogShown:false`; no native Android consent/biometric dialog is claimed.

## Checks performed

- `python3 scripts/check-feature-specs.py` passed: 12 feature contracts validated, zero explicit missing expectations. Structural evidence only; no Android tests ran.
- Read-only Python checks passed: required JSON shape, stable two-scene count and beat IDs/order, Boolean SMS flags, existing concrete `@Test` scene targets, callback provenance, absence of manual SMS wrapper input, and fail-closed route assertions.
- Static comparison of helper/API signatures, fake routes and response shapes against current production and mapped test code.

Estimated scripted footage remains roughly 30–45 seconds per scenario, comfortably below the approximately 175-second budget. This is an estimate, not measured execution. Opening/ending holds, empty SMS hold, callback explanation, pending simulated biometric hold and result holds are present.

## Limits and parent handoff

No Gradle, emulator, device/ADB action, APK installation, bank contact, production/resource/translation/website/shared-file edit, commit, push or subagent was performed. Work stayed in this installed agent process; no alternate Codex binary was invoked.

No rendered Markdown or captured UI was reviewed; semantic layout/flow review used Markdown source. No new pilot was accepted. Compilation, runtime assertions, exact scroll/framing behavior, measured native-speed duration and video output remain unverified. Android consent presentation, physical biometric authentication, Keystore storage and owner-account compatibility are outside these simulated scenes.

**Shared-fix requests: none.** Parent owns fragment merge, compilation, both exact-scene rehearsals, framing/duration inspection and recording. Existing simulation disclosures must remain in captions. This report completes independent review cycle 2 only.
