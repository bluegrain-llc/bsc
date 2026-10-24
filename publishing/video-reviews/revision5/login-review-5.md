# Login — independent review and fix cycle 5 of 5

Result: **0 verified findings.** No changes needed in `chapters/login.json` or `scripts/capture/ShowcaseLoginChapterTest.kt`. This cycle writes only this report.

## Evidence inspected

- Repository `AGENTS.md`, README current scope, website handoff and integration boundaries, `feature-specs/README.md`, `feature-specs/ui/README.md`, and `.agents/skills/audit-ui-contracts/SKILL.md`.
- Current owned login fragment and full `scripts/capture/video-scripts.json`, including SMS policy, timing rules and overview's login SMS event anchor.
- Session/login Behavior, Invariants, login flow and mapped tests; bank-authorization Behavior, Invariants and login challenge transitions. Compared signed-out, credentials and login-challenge layouts with actual controls. This was a source/table audit; no rendered Markdown or app-screen review occurred. No new pilot was accepted.
- Production `LiveBankScreen.kt`: explicit saved-access unlock, manual dialog, challenge submission, approved-message callback, trusted-login handling, account loading and transfer-context preloads.
- Production `SmsUserConsent.kt`, `BankSmsCodeReader.kt`, `AutomaticBankCode.kt`, `BiometricLogin.kt`, `MobileBankClient.supportedMedia()` and `LiveTransferOptionsCache.kt`.
- Mapped `LiveScreenTest` cases for manual-dialog cancellation, saved username/explicit biometric entry, other-account entry, saved-login approval, approved SMS-only continuation, duplicate/stale/declined callbacks and combined question/token separation. Inspected `BankSmsCodeReaderTest` keyboard/service autofill boundaries.
- Current capture helpers `ShowcaseScript.kt`, `ShowcasePacing.kt` and existing `SpanishTestTheme.kt` helper signatures.

## Scene checks

1. `login-01` → `ShowcaseLoginChapterTest.approvedOneMessageSmsContinuesCurrentLoginOnce`.
   Quiet manual prelude reaches the real production SMS-only challenge. Test asserts empty code, disabled Verify and zero account reads before approval. Injection uses the production `SmsConsentSession.pendingTarget`/`receive` boundary, matching the mapped app test, without typing/pasting SMS. Production consent fill submits once; test verifies challenge ID/code, two total login requests, one account read and no duplicate request after repeated callback. Opening/SMS/explanation holds precede injection; native accounts remain for eight seconds plus lifecycle ending hold. Description explicitly excludes a filmed Android consent dialog and distinguishes keyboard autofill, combined questions and operations.
2. `login-02` → `ShowcaseLoginChapterTest.savedAccessStartsOnlyAfterExplicitTapThenBankLogin`.
   Starts on current signed-out home with fictional username preview and other-account action. Assertions prove startup/initial hold produce no unlock or bank request. One primary tap requests unlock; no credential modal opens and no bank request occurs before simulated approval. Approval submits one normal fake-bank login and loads accounts once, followed by eight-second result hold. Simulated callback disclosure correctly excludes a native biometric prompt or encrypted-storage demonstration.

Both methods exist with `@Test`. Chapter ID, two scene entries, beat IDs/order and schema stay intact. Local private helper types avoid shared-name collisions. Standalone client, empty in-memory token store and no-op SMS listener require no private integration or signing configuration. Transport matches explicit method/path pairs, fails unexpected routes and asserts its unexpected-route list remains empty. `ShowTokenMediaOption=false` correctly avoids inventing a delivery/media request for the direct SMS challenge. Accounts use production rendering of fictional transport data. No bank result surface is fabricated.

## Verification and limits

- `python3 scripts/check-feature-specs.py` passed: references verified for all 12 features; no tests or bank requests executed.
- Read-only Python checks passed for JSON parsing, required login keys, stable scene/beat counts and order, both exact `@Test` bindings, boolean SMS flags and absence of direct SMS typing in capture source.
- Static pacing remains consistent with the fragment's estimated 30–45 seconds per scene, well below the approximately 175-second recorder budget. Runtime timing is not measured here.
- No Gradle, instrumentation, emulator, device, APK installation, bank contact, commit, push or sub-agent invocation occurred. Compilation correctness and actual footage remain unverified; parent owns compilation, rehearsals and recording.
- Native SMS-consent and biometric system dialogs, real encrypted credential storage and live-bank compatibility are outside these simulated callback scenes. Website captions must retain those already documented simulation boundaries.

## Shared preparation

No new shared-code fix requested. Parent still needs the planned fragment merge into global policy and automatic lifecycle instrumentation before rehearsal/recording. Existing global login entries reference older `LiveScreenTest` methods until that merge; this review intentionally leaves the parent-owned shared file untouched. Overview's login `sms-autofill` anchor is supplied by the dedicated SMS scene.
