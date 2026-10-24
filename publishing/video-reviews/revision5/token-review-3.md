# Token — independent review + fix cycle 3 of 5

Result: **0 new verified findings within chapter ownership.** Current chapter and capture class agree with inspected production behavior. No justified change to either owned implementation file. This report is the only intentional write in this cycle.

## Evidence inspected

- `AGENTS.md`; `README.md` current scope, native completion, integration limits and separate website/media ownership; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md`, native-token Behavior/Invariants/Entry Points/Test Places, and relevant bank-authorization behavior and token handoff boundary. Native token remains an explicitly unmigrated journey; pilot declarations do not establish coverage of its internals.
- Current `NativeTokenScreen.kt`, `TokenContractContent.kt`, `TokenBscHelp.kt`, `SmsSettings.kt`, `LiveBankScreen.kt` token dialog and Settings return paths, `BankingApp.kt:Page`, `BankSmsCodeReader.kt` and `AutomaticBankCode.kt`.
- Current `LiveToken.kt`: actual contract request, consented enrollment, preserved challenge replay, bank proof checks, automatic confirmation after bank approval, and confirmed revocation.
- Mapped `NativeTokenScreenTest` assertions for contract/end consent, proof before activation, stopped-proof reason/retry, browser return, cancellation, and Settings revocation/completion. Inspected `LiveScreenTest:activeTokenIsHiddenOnHomeAndOnlySettingsCanRevokeIt` and `signedOutSettingsRevocationReturnsToSettingsAfterLoginWithoutRevokingOnCancel`. Inspected `LiveTokenTest` consent/proof and stopped-proof tests. Existing tests were read, not run.
- Current owned `chapters/token.json` and complete `ShowcaseTokenChapterTest.kt`; shared `video-scripts.json` policy, `ShowcasePacing.kt`, `ShowcaseScript.kt` and preparation transform. Read cycle 2 report after tracing current implementation to retain outstanding parent requests.

## Exact scenarios reviewed

All methods below belong to `ShowcaseTokenChapterTest`.

| Scene / beat | Method | Verified static agreement |
| --- | --- | --- |
| 1 / token-01 | `contractEndAndBankProofPrecedeActivatedCompletion` | Hidden fictional login; authenticated home setup; automatically loaded contract; real scroll-end gate; single explicit contract/encrypted-storage agreement; intercepted fictional identity-page launch; bank pending reason and paused checks; bank-approved confirmation; Activated/Done; returned accounts without setup/help. |
| 2 / token-02 | `settingsStatusAndExplicitRevocationShowRevokedCompletion` | Matching active fixture; quiet account home; toolbar menu to Settings; active status/Revoke; cancellation preserves active record and sends no revocation; explicit confirmation; one successful revocation; distinct Revoked/Done; inactive Settings without new contract/enrollment. |
| 3 / token-03 | `enrollmentKeyboardSmsAutofillWaitsForExplicitVerifyAndProof` | Hidden fictional authentication and direct native contract entry; end-of-contract agreement; direct SMS challenge; empty disabled Verify; registered Android AutofillTree callback; masked field and no replay before explicit Verify; pending bank proof afterward without activation claim. |

No obsolete visible OTP/code-unlock flow, storage checkbox, separate contract-open step, old navigation, manually typed bank SMS, fabricated result composable, or browser-return-as-approval found. SMS scene captures the callback from its actual mounted root. Keyboard autofill invokes the production fill-only path; approved one-message consent has a separate callback and is not claimed here.

Transport rejects unexpected routes. Fixture identities, accounts, credentials, enrollment ID, HTTPS URL and seed are fictional. In-memory token store does not claim encrypted-vault persistence. Activation/revocation screens are production composables driven by fake protocol responses.

Three scenes, scene order, scene methods, beat IDs/order and SMS flags remain unchanged. No additional replacement/split or localized-caption mapping change required.

## Validation

- `python3 scripts/check-feature-specs.py` passed: 12 features, zero explicit declared coverage gaps. Structural/reference check only; no Android/JVM tests or bank requests executed.
- Read-only Python checks passed for required chapter/scene/beat fields, stable token-01/02/03 order, three existing `@Test` bindings and SMS flags `[false, false, true]`.
- Ran `instrument_fixture` in memory with the exact three scene methods. Generated three `enterTest` calls, three `finally { ShowcaseScript.finish() }` wrappers and lifecycle rule; preserved actual autofill callback and token-01/token-03 contract beat arguments. No disposable checkout or generated fixture files written.
- Confirmed global `native-token-check-proof` action supplies an 8-second post-action hold, matching pending-result direction. Contract/consent holds remain 10 seconds; completion holds remain 8 seconds. Actual elapsed times remain unmeasured.

## Shared requests for parent

These remain outside ownership and were already reported in earlier cycles:

1. Merge `chapters/token.json` into shared policy/docs before capture preparation. Current shared token entry still references obsolete `NativeTokenScreenTest:contractConsentAndBankProofPrecedeCodeDisplayAndUnlinkNeedsConfirmation`, two scenes and visible-code/unlink wording. Revised fragment supplies the three current scenes above and preserves token-01/02/03 coverage order.
2. Correct shared `smsPolicy.automaticSubmission`, currently limited to SMS-only login. Current native token enrollment/confirmation also supports eligible approved one-message continuation. Suggested wording: “Only an approved one-message SMS-only login or eligible Token BSC activation/confirmation; keyboard autofill, combined questions, revocation and operations retain explicit Verify.” Evidence: `NativeTokenScreen.kt:onConsentFill`, `BankSmsCodeReader.kt` separate callbacks, native-token and bank-authorization Behavior. Owned third scene remains correct: keyboard callback plus explicit Verify.

## Limits / remaining parent checks

No agents spawned, Gradle, device/emulator access, installation, bank contact, recording, commit or push. Kotlin compilation and instrumentation assertions remain unexecuted. Parent must compile, rehearse and record the exact methods above; measure each native-speed scene against approximately 175 seconds, including global holds and real swipes. Check full contract/consent visibility, pending reason and completion readability at capture resolution.

No rendered Markdown, screenshots or videos inspected; no new pilot acceptance claimed. Simulated bank approval and intercepted HTTPS launch do not prove live eligibility, external browser/identity capture, owner-account compatibility or durable encrypted storage. Direct-mounted SMS scene does not demonstrate dialog-root autofill or an actual Android one-message consent prompt.
