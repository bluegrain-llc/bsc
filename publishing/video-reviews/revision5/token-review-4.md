# Token — independent review + fix cycle 4 of 5

Result: **0 new verified findings within chapter ownership.** Reviewed all three current scenarios against current production code, protocol state transitions and mapped tests. No justified change to `chapters/token.json` or `scripts/capture/ShowcaseTokenChapterTest.kt`. This report is the only intentional write in this cycle. No agents spawned.

## Evidence inspected

- `AGENTS.md`, `README.md` current scope, native completion, website/public distribution and integration boundaries; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md`, native-token Behavior/Invariants/Entry Points/Test Places, bank-authorization Behavior, relevant account-home token layout/glossary entries and accounts-to-token boundary transitions. Native-token internals remain explicitly outside the linked UI pilot.
- Current production `NativeTokenScreen.kt`, `TokenContractContent.kt`, `TokenBscHelp.kt`, `LiveBankScreen.kt` management/dialog return path, `BankSmsCodeReader.kt` and `LiveToken.kt`. Traced consent gates, enrollment/challenge replay, foreground proof polling, stopped proof, bank approval/confirmation, active presentation and confirmed revocation.
- Current mapped `NativeTokenScreenTest` cases: `contractConsentAndBankProofPrecedeActiveCompletion`, `bankStoppedProofShowsReasonAndExplicitRecheckCanActivate`, `explicitProofRetryRestartsPollingAfterReadFailure`, `enrollmentChallengeDeliveryThenBrowserReturnConfirmsOnlyAfterBankApproval`, `contractAgreementWaitsForReadableTermsToReachTheirEnd`, `activeCompletionHasDoneWithoutSetupCodeOrRevocationActions`, `settingsRevocationRequiresConfirmationAndShowsRevokedWithoutRestartingSetup` and uncertain-result cases. Read `LiveScreenTest:activeTokenIsHiddenOnHomeAndOnlySettingsCanRevokeIt` for actual Settings navigation and return assertions. Tests were inspected, not run.
- Current owned fragment and full capture class; full shared `scripts/capture/video-scripts.json`; `ShowcaseScript.kt`, `ShowcasePacing.kt` and `prepare-showcase-capture.py`. Earlier cycle reports were consulted after the initial implementation review to retain shared requests.

## Exact scenes reviewed

All methods belong to `ShowcaseTokenChapterTest`.

| Scene / beat | Method | Static agreement |
| --- | --- | --- |
| 1 / token-01 | `contractEndAndBankProofPrecedeActivatedCompletion` | Hidden fictional login; authenticated home setup; automatically loaded fictional contract; actual scroll-end gate; one explicit agreement covering bank terms/encrypted storage; intercepted fictional identity-page launch; pending bank proof and paused reason; explicit recheck after fixture approval; production Activated/Done; quiet returned accounts. |
| 2 / token-02 | `settingsStatusAndExplicitRevocationShowRevokedCompletion` | Matching ACTIVE fixture; no home setup prompts; toolbar Settings; active status/Revoke; cancel preserves ACTIVE with zero disable requests; explicit confirmation sends one disable; production Revoked/Done; inactive Settings without a new contract. |
| 3 / token-03 | `enrollmentKeyboardSmsAutofillWaitsForExplicitVerifyAndProof` | Hidden fake authentication then direct production token entry; contract-end consent; direct SMS challenge; empty disabled Verify; actual registered AutofillTree callback; masked filled field without enrollment replay; explicit Verify; pending identity proof without activation claim. |

The keyboard callback uses the production fill-only branch in `bankSmsAutofill`; approved one-message consent uses a separate callback. The third scene accurately claims keyboard/service autofill, not a native Android consent dialog. Direct feature mounting obtains its actual root's AutofillTree.

Contract reading and consent have owning token-01/token-03 cues and 10-second holds. Global `native-token-check-proof` pacing supplies the pending-result 8-second hold; completion holds are explicit. Foreground proof polling may also read status during pacing; the fixture correctly keeps approval false until explicitly changed and does not assert an artificial exact count of read-only status checks. Confirmation remains blocked before approval.

No obsolete code viewer/unlock, extra storage checkbox, separate contract-opening step, old navigation, typed bank SMS, fabricated result composable or browser-return-as-approval claim found. Dedicated nested fixture types are unique. Transport rejects unexpected routes and final assertions check that rejection list. Identities, accounts, credentials, seed, enrollment ID, contract and URL are fictional. In-memory store makes no encrypted-persistence claim.

Three scenes, methods, order, SMS flags and token-01/token-02/token-03 beat IDs/order remain intact. No further replacement, split or caption mapping change warranted. Existing old-to-new coverage mapping remains activation, separate Settings revocation, then SMS enrollment.

## Validation performed

- `python3 scripts/check-feature-specs.py` passed: 12 features, zero explicit declared coverage gaps. Structural/reference verification only; no Android/JVM test execution.
- Read-only Python validation passed for required chapter/scene/beat fields, three actual `@Test` method bindings, beat order and SMS flags `[false, false, true]`.
- Ran current `instrument_fixture` in memory for all three named methods. Verified three `enterTest` calls, three `finally { ShowcaseScript.finish() }` wrappers, lifecycle rule, preserved actual AutofillTree callback and owning contract beat arguments. No generated checkout or source files written.
- Verified matching proof-check policy has `afterMs: 8000`.

## Shared requests retained for parent

Existing requests remain outside ownership; no shared file edited:

1. Merge revised token fragment into shared policy/docs before capture preparation. Shared token entry still references obsolete `NativeTokenScreenTest:contractConsentAndBankProofPrecedeCodeDisplayAndUnlinkNeedsConfirmation`, two scenes and visible-code/unlink wording. Use this fragment's three current methods and directions.
2. Update shared `smsPolicy.automaticSubmission`, currently limited to SMS-only login. Exact suggested replacement: “Only an approved one-message SMS-only login or eligible Token BSC activation/confirmation; keyboard autofill, combined questions, revocation and operations retain explicit Verify.” Current `NativeTokenScreen.kt:onConsentFill`, separate callbacks in `BankSmsCodeReader.kt` and native-token/bank-authorization Behavior support this. Owned third scene remains correct because keyboard autofill requires explicit Verify.

## Limits and remaining parent checks

No Gradle, emulator/device commands, APK installation, bank contact, recording, commit or push. Kotlin compilation and instrumentation assertions remain unexecuted. Parent must compile/rehearse/record these exact methods and measure each native-speed scene against approximately 175 seconds, including shared holds and real swipes. Confirm complete contract/consent, paused reason and completion readability at recording size.

No rendered Markdown, screenshot or video inspection; no new linked-pilot acceptance claimed. Simulated bank responses and intercepted launch establish neither live eligibility/owner-account acceptance nor external browser/identity capture behavior. Direct-mounted SMS scene does not prove token-dialog-root autofill or show an actual Android one-message consent prompt. In-memory token storage does not verify encrypted vault persistence.
