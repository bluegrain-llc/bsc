# Payments — independent review and fix cycle 5 of 5

Result: **0 new verified findings.** No changes needed to the current payments fragment or capture fixture. This report is the only file written in this cycle.

## Scope and evidence inspected

- Repository `AGENTS.md`, README current scope, website ownership/handoff and integration boundaries; `feature-specs/README.md` and `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read affected Behavior, Invariants, Entry Points and mapped Test Places in `feature-specs/transfers-and-payments.md` and `feature-specs/bank-authorization.md`; inspected linked `review`, `operation-challenge` and result declarations and the own-transfer review/submit authorization transitions. Payments remain an explicit boundary of the linked own-transfer pilot; no new pilot coverage is claimed.
- Current owned `/extra/dkropachev/bsc-video-revision5-work/chapters/payments.json` and full `scripts/capture/video-scripts.json`, including SMS policy, timing, matching rules and overview anchors.
- Production `ui/LiveTransferScreen.kt`: fixed-source resolution, card/service switch, current picker integration, fresh balance read, amount-choice actions, quote/review, one explicit Send, masked challenge/Verify and actual response rendering. Inspected `ui/AccountPicker.kt`, `ui/BankingApp.kt` Page, `ui/Components.kt` DetailLine/LargeButton, `ui/AutomaticBankCode.kt`, and `ui/BankSmsCodeReader.kt` current autofill callback and disposal.
- Production `network/LivePayments.kt`: raw context identities, service balance flattening, registration versus resolved contract, preflight/submit state and reviewed request handling.
- Mapped assertions: `AccountSourceScreenTest.accountEntryKeepsSamePayerForCardAndServicePayments`, service picker identity and balance-choice helpers, `cardBalanceButtonsFillExactAmountsWithoutSubmitting`, `serviceBalanceButtonsFillExactAmountsWithoutSubmitting`, and multilingual balance visibility. `AutomaticOperationCodeTest.paymentRetainsExplicitReviewThenFillsSmsAndWaitsForVerify` and its fake transport/current OTP helper. `LivePaymentsTest.cardBalanceQueriesContextIdentifierAndPaymentRetainsContextRecipient`, `serviceBalanceFlattensOriginalSectionsAndUsesBankResolvedTargetAndCompany`, `explicitSubmitUsesReviewedEnvelopeAndReturnsActualReceiptAndCode`, and `challengeReplayPreservesExactSubmittedBodyAndBothAnswerFields`.
- Shared capture `ShowcaseScript.kt`, `ShowcasePacing.kt` and actual `prepare-showcase-capture.py` transformation.

## Current scenario agreement

| Stable beat | Existing concrete scene method on ShowcasePaymentsChapterTest | Verified source agreement |
| --- | --- | --- |
| payments-01 | servicePaymentBalanceReviewSmsAndExplicitVerify | Quiet standalone fake-client login; fixed payer; Services; separate masked contract; DOP 100.00 cutoff choice; Pay requests quote; DOP 101.70 reviewed debit; one Send; empty then masked autofilled OTP; explicit Verify; fictional reference and status. |
| payments-02 | creditCardMinimumReviewSmsAndExplicitVerify | Same fixed payer and quiet setup; masked card; explicitly display/hold DOP 150.00 total before DOP 15.00 minimum selection; DOP 16.70 reviewed debit; one Send; current OTP callback; explicit Verify; fictional reference and status. |

Both scenes assert no quote or money submission from balance selection, no submission before review Send, one SMS delivery, no verification from autofill, exact payer/recipient/principal/cost values, original submitted-envelope preservation and opaque challenge preservation after delivery-ID replacement. Completion asserts cleared money guard and removed OTP target. Unexpected fake routes fail. All identities, credentials, accounts, contracts and bank responses are fictional. Client construction supplies its own fake signing configuration and transport.

No obsolete separate confirmation dialog, typed bank SMS, exposed OTP, Android consent-dialog claim or settlement claim remains in the owned chapter. Two scenes and beat IDs/titles/order stay unchanged; no replacement mapping needed this cycle. Eight-second review/result holds remain, with explicit total/minimum reading for cards. Static configured sleep baselines remain approximately 123 seconds for service and 126 seconds for card, before async work/screenshots.

## Verification performed

- `python3 scripts/check-feature-specs.py`: passed; 12 features, zero explicit declared coverage gaps. This verifies references and declared targets, not runtime behavior or complete semantic coverage.
- Read-only Python checks: JSON schema fields; two stable beat IDs/order; both concrete `@Test` bindings and SMS flags; actual `instrument_fixture` transform in memory; exactly one lifecycle rule and two enter/finish wrappers; balanced transformed Kotlin delimiters; no manual text injection. Passed.
- No Gradle, Kotlin compilation, instrumentation, emulator/device, APK installation, bank contact, commit or push performed, per task constraints. No rendered Markdown/UI inspection occurred; no new linked pilot accepted. Physical visibility, actual elapsed native-speed duration and final footage remain parent rehearsal/recording checks.

## Shared preparation requests

No new shared helper or production fix requested. Parent must still merge the owned payments fragment into `scripts/capture/video-scripts.json`: its current payments entry binds old `ShowcaseMoneyUxTest.servicePaymentSms` / `creditCardPaymentSms` and describes a separate money confirmation. Replace that entire chapter with the owned fragment and regenerate shared written directions/captions through the parent workflow. Preserve scenario-1 overview `hold`/`receipt` anchor, emitted by the dedicated service scene. Parent owns compilation, rehearsal and video re-recording.

## Reviewed file hashes

- payments.json: `f43f37dfa0369b1c23212b306ca3ed00eb7d4331575a47da315dc12de3345377`
- ShowcasePaymentsChapterTest.kt: `97735d329b51559f72f4a2562f973a2bdc4db83fa4b8cfb74cb2b5cadf828619`
