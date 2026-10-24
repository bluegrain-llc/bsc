# Token chapter — initial revision

Completed initial revision only. Parent owns the five independent review/fix cycles, compilation, emulator rehearsals and final recordings. No agents spawned, Gradle run, APK installed, device accessed, real bank contacted, commit created or shared source edited.

## Owned deliverables

- `/extra/dkropachev/bsc-video-revision5-work/chapters/token.json`
- `scripts/capture/ShowcaseTokenChapterTest.kt`

Chapter ID, quiet setup, schema fields and three beat IDs/order remain stable. All scene methods now exist in the capture-only class. Two former scene slots become three scenes: activation and revocation are separated for timing, followed by the separate SMS example. Caption intent must follow the revised beat directions below.

## Evidence inspected

- `AGENTS.md`; `README.md` current scope, website ownership/publishing boundaries, native token description and integration limitations.
- `.agents/skills/audit-ui-contracts/SKILL.md`; `feature-specs/README.md`; `feature-specs/ui/README.md`; native-token Behavior, Invariants, Entry Points and mapped Test Places.
- `feature-specs/ui/layouts.md` accounts/token-help boundaries, glossary token-status definition and session/login token boundaries. Native token is explicitly outside the linked-flow pilot.
- Actual `NativeTokenScreen.kt`, `TokenContractContent.kt`, `TokenBscHelp.kt`, `SmsSettings.kt`, `LiveBankScreen.kt` token overlay/Settings return handling and authenticated-home layout; `BankingApp.kt` actual Page scrolling.
- `LiveToken.kt` durable enrollment/challenge/proof/confirmation/revocation transitions; `BankSmsCodeReader.kt` actual autofill callback and `AutomaticBankCode.kt` direct-SMS delivery coordination; `BankTotp.kt` record/store signatures.
- `NativeTokenScreenTest.kt`, especially `contractConsentAndBankProofPrecedeActiveCompletion`, `contractAgreementWaitsForReadableTermsToReachTheirEnd`, `bankStoppedProofShowsReasonAndExplicitRecheckCanActivate`, `nativeTokenSmsAutofillStillRequiresVerify`, `genericSmsActivationStartsListenerBeforeDeliveryAndSubmitsApprovedMessageOnce`, `activeCompletionHasDoneWithoutSetupCodeOrRevocationActions`, `settingsRevocationRequiresConfirmationAndShowsRevokedWithoutRestartingSetup` and uncertain-result tests.
- `LiveScreenTest.kt:activeTokenIsHiddenOnHomeAndOnlySettingsCanRevokeIt` and Settings return/cancellation coverage.
- Full shared `scripts/capture/video-scripts.json`; pacing/lifecycle wrappers; capture preparation and event validation; current accounts/verification/first-use capture examples; shared Spanish fixture signatures. Spanish result wording verified in `values/onboarding.xml`, without changing resources.

## Findings and fixes

1. Old activation scene referenced nonexistent `contractConsentAndBankProofPrecedeCodeDisplayAndUnlinkNeedsConfirmation`. Replaced with concrete current capture methods.
2. Old goal and beat 2 promised a generated token code on screen. Current UI keeps generated OTPs internal and exposes no code viewer, copy action or biometric code unlock. Replaced with active status in Settings and explicit revocation. Tests assert legacy code/copy/unlock nodes absent.
3. Current setup loads the contract directly and uses one end-gated Agree and activate action for bank terms and encrypted storage. No separate contract-opening action or storage checkbox exists. Four explicitly fictional clauses force actual inner scrolling; tests assert disabled agreement before reaching the end, perform physical capture swipes, check the real scroll range, and hold terms and consent for 10 seconds each.
4. Identity browser return is not bank approval. Activation scene intercepts the fictional HTTPS launch, keeps the real pending-proof UI, explicitly checks a pending bank response, then simulates approved status and explicitly checks again. Confirmation must occur exactly once after approval, with the original enrollment retained. No browser page or Android permission dialog is fabricated.
5. Current activation has Activated + Done; Done returns to banking and hides setup/help. Scene 1 exercises this through actual `LiveBankScreen` navigation.
6. Persistent active status/Revoke belong in Settings, reached through toolbar menu. Scene 2 cancels once, asserts no revocation request and active record retained, then confirms exactly one successful bank revocation, holds distinct Revoked + Done, and returns to inactive Settings without loading another contract.
7. SMS scene uses the actual exposed `AutofillTree` callback, not typing/pasting. It shows empty/disabled Verify, fills a masked code, proves no enrollment replay/confirmation, then explicitly verifies. Correct original challenge identity and fictional code are checked in the fake transport. The resulting state is pending proof, with zero activation confirmations. Direct SMS causes no redundant `askToken` request.
8. SMS scene mounts the production `NativeTokenScreen` directly after hidden fake-client authentication. This keeps the captured autofill tree in the same Android root as its field rather than assuming the activity tree serves a token overlay Dialog. Scenes 1 and 2 exercise full banking navigation. All factories and stores are private/nested and use standalone fictional signing/device/owner data.

## Exact scene mapping

| Beat | Capture method in `ShowcaseTokenChapterTest` | Main assertions |
| --- | --- | --- |
| `token-01` Contract and proof | `contractEndAndBankProofPrecedeActivatedCompletion` | End-gated contract consent; pending response cannot activate; single enrollment and confirmation after fake approval; Activated/Done; setup disappears on accounts. |
| `token-02` Active status and revocation | `settingsStatusAndExplicitRevocationShowRevokedCompletion` | No token home prompt; Settings status; cancellation preserves record; one explicit successful revoke; Revoked/Done; inactive Settings without new contract. |
| `token-03` SMS enrollment step | `enrollmentKeyboardSmsAutofillWaitsForExplicitVerifyAndProof` | Empty/disabled Verify; actual autofill; masked filled field; no automatic replay; explicit Verify; same challenge; pending proof, not activated. |

Old → new: first combined activation/code/unlink scene becomes methods 1 and 2. Original SMS scene becomes method 3. Beat 2 changes from obsolete code viewing/unlink terminology to current Settings status/revocation. Beat IDs/order remain `token-01`, `token-02`, `token-03`; scene count changes 2 → 3.

## Validation and limits

- `python3 scripts/check-feature-specs.py`: passed, 12 features, all references verified. This is structural validation, not runtime coverage proof.
- Loaded token fragment as JSON; checked chapter ID, required scene fields, all three referenced `@Test` methods, stable beat IDs/order and quiet setup.
- Ran the existing preparation module's `instrument_fixture` in memory against this class and its three referenced methods: passed; three lifecycle entries and finish-before-teardown blocks produced; interaction conversion completed. No generated checkout or build written.
- Checked owned Kotlin source whitespace, capture-wrapper use and standalone fake-client factories. No production client factory, encrypted persistent token store, manual bank-SMS typing, raw clicks or sleeps introduced.
- Compile, instrumentation assertions, rendered frames, exact clipping/scroll gestures and real native-speed budgets remain unverified. Parent must compile/rehearse all three scenes. Rough budgets: activation 130–165 s, revocation 85–115 s, SMS enrollment 105–140 s; these are estimates, not measurements. Contract length deliberately bounded to four clauses to avoid an overlong capture.
- No rendered Markdown pilot acceptance or screenshot review performed. No new linked pilot added. No live-bank enrollment compatibility, real identity verification, native SMS consent prompt, automatic approved-message submission, real biometric interaction or Keystore encryption evidence claimed by these videos.
- SMS settings are not toggled by these tests; shared lifecycle configures SMS assistance/preference and verifies restoration before teardown. No fixture cleanup ordering change required.

## Parent/shared follow-ups

1. Merge this fragment into shared `video-scripts.json`, update generated `VIDEO-SCRIPTS.md`, and include `ShowcaseTokenChapterTest.kt` through existing preparation. Keep other chapters' fragments intact.
2. Website localized captions for `token-02` must describe active Settings status and revocation rather than a visible generated code. Preserve three beat identifiers while accounting for three source recordings.
3. Optional documentation audit follow-up outside owned scope: `feature-specs/ui/layouts.md` row `accounts-token-status` still contains residual “visible and accessible Ready only for the readable matching active owner/device” wording, although the same row excludes confirmed active status and `TokenBscNotice` returns immediately for ACTIVE/READY. Reconcile that stale content phrase with current hidden-on-home behavior. No production change needed for capture.
4. No required shared helper or production fixes identified. Legacy shared pacing matches `native-token-read-contract`/`native-token-consent` are unused by these methods; removing them is optional cleanup. Existing enroll/check-proof/disable/confirm/answer-submit pacing is reused.
