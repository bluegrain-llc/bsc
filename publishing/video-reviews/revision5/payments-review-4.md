# Payments — independent review and fix cycle 4 of 5

## Result

**0 verified findings in the owned chapter and capture test.** No changes to `chapters/payments.json` or `scripts/capture/ShowcasePaymentsChapterTest.kt` were necessary. This report is the only file written during this cycle. Two scenarios, their order, IDs and titles remain unchanged.

## Evidence inspected

- Repository `AGENTS.md`, `README.md` current scope, website ownership and integration boundaries; `feature-specs/README.md` and `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read affected Behavior, Invariants, Entry Points and Test Places in `feature-specs/transfers-and-payments.md` and `feature-specs/bank-authorization.md`; checked the linked `review` and `operation-challenge` layouts, `authorize-submit` flow and explicit payment boundary. Payments remain outside the own-account pilot; this review does not expand that pilot.
- Current owned JSON and full shared `scripts/capture/video-scripts.json`, including SMS policy, timing/rules and overview receipt anchor; current shared `ShowcaseScript.kt` and `ShowcasePacing.kt` signatures and lifecycle behavior.
- Actual production `LiveTransferScreen.kt`: account-locked source, card/service context changes, balance lookup and amount buttons, quote review, single Send payment action, challenge, receipt and result-status rendering. Also inspected `AccountPicker.kt`, `BankSmsCodeReader.kt`, `Page` and `DetailLine` implementations, and `LivePayments.kt` context/balance, quote, submit, challenge-delivery and replay paths.
- Mapped instrumentation evidence in `AccountSourceScreenTest`: `accountEntryKeepsSamePayerForCardAndServicePayments`, `cardBalanceButtonsFillExactAmountsWithoutSubmitting`, `serviceBalanceButtonsFillExactAmountsWithoutSubmitting`, service identity presentation, and `toolbarAndAndroidBackRestoreDraftAndEditsRequestNewQuoteWithoutSending`.
- `AutomaticOperationCodeTest.paymentRetainsExplicitReviewThenFillsSmsAndWaitsForVerify`; mapped `LivePaymentsTest` card/service balance identity, reviewed-envelope submission and exact challenge replay assertions. These were source inspections, not test executions.

## Scene agreement

| Beat | Existing concrete capture method | Verified agreement |
| --- | --- | --- |
| `payments-01` | `ShowcasePaymentsChapterTest.servicePaymentBalanceReviewSmsAndExplicitVerify` | Direct fake-client login precedes footage. Services shows separate masked contract; cutoff balance fills DOP 100.00 without quoting or submitting. Quote retains registration ID separately from resolved contract and company ID; positive bank costs produce DOP 101.70 total debit. |
| `payments-02` | `ShowcasePaymentsChapterTest.creditCardMinimumReviewSmsAndExplicitVerify` | Fixed fictional payer and masked card; explicit scroll/8-second hold on DOP 150.00 total balance, then DOP 15.00 minimum choice. Choice only fills amount; quote totals DOP 16.70 including bank costs. |

Both methods assert no money submission during amount selection or quote review. One review Send triggers the challenge. The production current OTP node receives the synthetic autofill callback; the empty and masked filled field are checked. Submission count remains one until explicit Verify; delivery occurs once. Replay preserves the reviewed envelope and opaque challenge data with the delivered challenge ID. Fictional reference/status come from the fake transport through production result handling, followed by separate 8-second holds. Completion clears the money guard and OTP target. No code is typed, no platform SMS-consent dialog is claimed, and no receipt is presented as settlement. Unexpected routes fail. Client configuration, identities and all bank data are fictional.

## Checks and limits

- `python3 scripts/check-feature-specs.py`: passed; 12 feature reference sets validated, zero explicit coverage gaps. Structural validation does not prove runtime behavior.
- Read-only Python checks: owned schema fields, two stable beat IDs/order, both actual `@Test` method bindings, SMS flags and absence of manual text entry passed.
- Recomputed native-speed scripted delays using current shared first-match pacing rules: **123 seconds service; 126 seconds card**. Includes opening/ending holds, review and SMS waits. Excludes asynchronous work, screenshot overhead and scrolling; parent must measure actual runs against the approximately 175-second budget.
- No Gradle, Android compilation, emulator/device access, installation, live bank calls, recording or rendered Markdown/UI inspection performed. Parent retains compilation, viewport/readability, rehearsal and video proof. No new pilot is being accepted.

## Shared preparation requests

No new shared helper or production fix requested. Parent must merge the existing payments fragment into shared `video-scripts.json` before preparation: replace its older `ShowcaseMoneyUxTest` bindings and separate-confirmation directions with the fragment's two dedicated methods and current single-Send directions. Preserve the overview's scenario-1 `hold`/`receipt` anchor, which these methods emit. This is the already assigned fragment-merge boundary, not an additional owned-file finding.
