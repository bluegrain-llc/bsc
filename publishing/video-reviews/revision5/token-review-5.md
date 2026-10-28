# Token — independent review + fix cycle 5 of 5

Result: **0 new verified findings within chapter ownership.** All three current scenarios received an independent source-based review. No justified edits to the chapter fragment or capture class. This report is the only intentional write in this cycle. No agents spawned.

## Evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, native completion, website ownership and integration boundaries; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md`, native-token Behavior/Invariants/Entry Points/Test Places, bank-authorization Behavior/Invariants, account layout token rows and accounts-to-token boundary transitions. Token internals remain outside the linked pilot.
- Current production `NativeTokenScreen.kt`, `TokenContractContent.kt`, `TokenBscHelp.kt`, `LiveBankScreen.kt`, `BankSmsCodeReader.kt`, `LiveToken.kt`, and `BankingApp.kt:Page`. Traced actual controls, visibility, consent/scroll gates, callback branches, proof polling, activation/management differences, revocation confirmation and Settings return.
- Mapped `NativeTokenScreenTest` consent/proof, stopped-proof/recheck, browser-return, contract-end, keyboard autofill, approved-message continuation, activation-completion, revocation and uncertain-revocation cases. Also inspected `LiveScreenTest:activeTokenIsHiddenOnHomeAndOnlySettingsCanRevokeIt` and `signedOutSettingsRevocationReturnsToSettingsAfterLoginWithoutRevokingOnCancel`.
- Current owned fragment and complete `ShowcaseTokenChapterTest.kt`; shared `video-scripts.json`, `ShowcaseScript.kt`, `ShowcasePacing.kt`, capture preparation lifecycle transform and existing fixture helper signatures. Consulted cycle-4 report after the initial source review to retain outstanding shared requests.

## Exact scene review

All scenes bind to existing `@Test` methods in `ShowcaseTokenChapterTest`:

| Scene / beat | Method | Evidence and conclusion |
| --- | --- | --- |
| 1 / token-01 | `contractEndAndBankProofPrecedeActivatedCompletion` | Lines 243–284 exercise actual authenticated home entry, contract agreement, pending proof, preserved bank reason, explicit approved recheck, production Activated/Done and home with setup hidden. No confirmation request before bank approval. |
| 2 / token-02 | `settingsStatusAndExplicitRevocationShowRevokedCompletion` | Lines 286–330 exercise toolbar Settings, active status/Revoke, cancellation preserving ACTIVE without a disable request, explicit confirmation, one successful disable, distinct Revoked/Done and inactive Settings without a new contract. |
| 3 / token-03 | `enrollmentKeyboardSmsAutofillWaitsForExplicitVerifyAndProof` | Lines 332–373 use hidden standalone fake authentication and direct production token entry. Actual registered AutofillTree callback fills the masked field. Request-count assertions prove keyboard autofill does not replay enrollment; explicit Verify does. Scene ends at proof, without claiming activation. |

Shared owned helper `readAndAcceptContract` (lines 216–241) checks initially disabled agreement, no enrollment before consent, actual contract-end scrolling, enabled agreement and absence of obsolete checkbox/open-contract controls. Each owning beat has 10-second contract and consent holds. Real swipe wrappers provide pacing and provenance. Result/completion holds remain 8 seconds; shared proof-check pacing supplies the paused-result hold.

Production agreement gate requires readable terms, layout and no remaining forward scroll (`TokenContractContent.kt:TokenActivationContract`). Production keyboard autofill and approved-message callbacks are separate (`BankSmsCodeReader.kt`); only the latter can invoke eligible activation continuation (`NativeTokenScreen.kt:226`). The third scene accurately describes its keyboard callback and explicit Verify; it claims no Android consent dialog.

Proof polling can also perform read-only checks during native-speed holds (`NativeTokenScreen.kt:125`). Fixture approval remains false until explicitly changed, so these checks cannot activate early. No artificial exact proof-read count is imposed. Activation and revocation completion screens come from production state, not a test-built result screen.

No obsolete visible code/copy/unlock flow, extra storage checkbox, old navigation, typed bank SMS, browser-return-as-approval claim or fabricated production result found. Fixture types are nested and uniquely named; unexpected transport routes fail and are checked at scene end. All identities, account data, credentials, contract, seed, enrollment ID and HTTPS launch are fictional. Storage is explicitly in memory.

Three scenes, methods, SMS flags, beat IDs and order remain unchanged. No further caption replacement or split warranted. Existing mapping remains contract/activation → separate Settings revocation → SMS enrollment.

## Checks performed

- `python3 scripts/check-feature-specs.py` passed: 12 features; zero explicit declared coverage gaps. This checks structure and references, not test execution or semantic completeness.
- Read-only Python checks passed for required chapter/scene/beat schema fields, stable IDs/order, SMS flags `[false, false, true]` and all three actual method bindings.
- Applied current `instrument_fixture` in memory. Verified three `enterTest()` calls, three `finish()` wrappers, lifecycle rule and preserved actual AutofillTree callback. No generated checkout or source written.
- Verified shared `native-token-check-proof` rule retains `afterMs: 8000`.

Reviewed owned file hashes:

- `chapters/token.json`: `6915bd93196f486fbcde4256729ee3c495cfb5ff2f90c0a10b3dfb9d0fcf44c6`
- `scripts/capture/ShowcaseTokenChapterTest.kt`: `27d8099bc42964e267f4c11d7d113940484a13b70d5fecad314a7a35846255e3`

## Shared fixes retained for parent

No shared file edited. Existing requests remain:

1. Merge current token fragment into shared policy/docs before preparation. Shared token entry still references the obsolete `NativeTokenScreenTest:contractConsentAndBankProofPrecedeCodeDisplayAndUnlinkNeedsConfirmation`, uses two scenes and describes visible codes. Replace with this fragment's three methods, directions and user-focused goal.
2. Correct shared `smsPolicy.automaticSubmission`, which currently limits approved-message continuation to login. Suggested text: “Only an approved one-message SMS-only login or eligible Token BSC activation/confirmation; keyboard autofill, combined questions, revocation and operations retain explicit Verify.” Current production callbacks and native-token/bank-authorization Behavior support this. Owned keyboard-autofill scene already remains explicit.

## Limits and remaining parent checks

No Gradle, emulator/device commands, APK installation, live bank contact, recording, commit or push. Kotlin compilation and instrumentation assertions remain unexecuted. Parent must compile, rehearse and record these exact methods, measure each native-speed scenario against approximately 175 seconds including shared holds/swipes, and verify contract/consent, paused reason and completion readability in footage.

No rendered Markdown, screenshot or video inspection; no new linked-pilot acceptance claimed. Fake transport and intercepted identity-page launch prove neither live owner-account compatibility nor an external browser/identity-capture experience. Direct-mounted SMS scene does not prove dialog-root autofill or show actual Android one-message consent. In-memory storage does not verify encrypted-vault persistence.
