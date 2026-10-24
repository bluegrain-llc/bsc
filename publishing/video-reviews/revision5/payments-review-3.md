# Payments — independent review/fix cycle 3 of 5

Result: **1 verified scenario/capture agreement gap fixed; 0 remaining verified findings in this review.** No production behavior changes.

## Evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, native completion work, and website/public distribution boundaries.
- `.agents/skills/audit-ui-contracts/SKILL.md`, `feature-specs/README.md`, and `feature-specs/ui/README.md`. Payments remain an explicit pilot boundary; existing transfers/payments and authorization Behavior, Invariants, and mapped tests govern this chapter.
- `feature-specs/transfers-and-payments.md`, `feature-specs/bank-authorization.md`, and linked operation-challenge/result layouts and transfer/authorization flow rows.
- Actual production `LiveTransferScreen.kt`: fixed source, category switching, destination selection, balance choice buttons, quote review, one explicit Send action, masked SMS field, explicit Verify, and bank-evidence receipt.
- `LivePayments.kt`, `AccountPicker.kt`, `AutomaticBankCode.kt`, `BankSmsCodeReader.kt`, and `UiText.kt`: service registration versus contract identity, quote/submission envelope, bounded masks, localized decimal rendering, current OTP callback, and explicit operation verification.
- Mapped evidence in `AccountSourceScreenTest.kt`: service picker identity, balance choices/no-send assertions, and positive-cost review; `AutomaticOperationCodeTest.kt`: payment autofill and explicit Verify; `LivePaymentsTest.kt`: card/service recipient identity and reviewed-envelope submission.
- Complete owned chapter fragment and capture test; shared `video-scripts.json` policy/timing/rules and existing chapter bindings; `ShowcaseScript.kt`, `ShowcasePacing.kt`, and `ShowcaseMoneyUxTest.kt` helper patterns.

## Finding and fix

**P3-01 — Card beat promised both balance choices without an explicit capture step for total balance.**

Before this cycle, `payments-02` directed reading minimum and total balance options. `paymentJourney(false)` scrolled only to `live-balance-minPayment`, held that node, and selected it. It never explicitly displayed or asserted `live-balance-currentBalance`; scrolling to minimum alone does not ensure the lower total button is readable. Production `LiveBalanceCard` renders these as separate vertically stacked controls (`LiveTransferScreen.kt`, balance-card field list), and existing `paymentBalanceChoicesFitEveryLanguageAtNormalAndLargeText` also scrolls each choice individually.

Fixed in `scripts/capture/ShowcasePaymentsChapterTest.kt:204`: explicitly scroll to total, assert displayed/enabled and exact `DOP 150,00`, hold eight seconds, then return to minimum. Both service and card selected-choice assertions now require displayed/enabled and exact amount. Updated `payments.json:26` to describe this exact order and `payments.json:34` to include its eight-second budget increase. This fixes a guaranteed-capture gap; actual prior clipping was not observed on a device.

## Scene mapping and retained coverage

| Beat | Capture method in `ShowcasePaymentsChapterTest` | Coverage |
| --- | --- | --- |
| `payments-01` | `servicePaymentBalanceReviewSmsAndExplicitVerify` | Fixed payer, separate masked service contract, bank amount selection, quote/cost review, explicit Send, OTP autofill without submission, explicit Verify, fictional reference/status. |
| `payments-02` | `creditCardMinimumReviewSmsAndExplicitVerify` | Same flow for masked card; explicit total-balance reading before minimum selection. |

Chapter ID, scene count/order, beat IDs/titles, bindings and SMS flags stay stable. No replacement or additional scenario. Quiet direct fake-client login remains outside scene start. Transport rejects unexpected routes; identities, credentials, contracts and receipts are fictional. Existing assertions preserve one quote, no writes before Send, one delivery, unchanged reviewed replay, explicit Verify, and cleared guard/OTP target after completion. No manually typed bank SMS, consent-dialog claim, separate money dialog, or settlement claim.

## Validation and limits

- `python3 scripts/check-feature-specs.py`: passed read-only; 12 features, zero explicit declared coverage gaps. This checks references/targets, not test execution.
- Static JSON/schema-key, stable-ID, two-scene method-binding and capture-wrapper checks: passed. Added eight-second total hold present.
- `git diff --check -- scripts/capture/ShowcasePaymentsChapterTest.kt`: passed.
- Current shared scripted timing totals: service **123 s**, card **126 s**. Excludes asynchronous scheduling, screenshots and other runtime overhead; parent must rehearse against the approximately 175-second recorder budget.
- No Gradle, Kotlin compilation, instrumentation, emulator, device, APK install, live bank, signing configuration, video generation, commit or push performed. Runtime rendering, assertions and actual duration remain parent verification. Existing pilot Markdown inspected as source; no rendered Markdown or device footage inspected, and no new pilot accepted.

## Shared handoff

No new shared-code fix requested. Parent merges the owned fragment into shared scripts, applies existing capture lifecycle preparation, compiles, rehearses both exact methods above, and records both scenes. Shared `video-scripts.json` still carries the pre-merge payment entries; replacing them with this fragment remains the planned parent merge.
