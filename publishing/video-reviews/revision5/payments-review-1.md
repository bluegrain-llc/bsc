# Payments — independent review/fix cycle 1 of 5

**Result: 0 verified findings.** Reviewed the current revised fragment and dedicated capture fixture against current production composables, payment/authorization state machines and mapped tests. No chapter correction was justified. No scenario JSON or Kotlin change made; this report is the only task file written.

## Scope and instructions

- Owned inputs: `/extra/dkropachev/bsc-video-revision5-work/chapters/payments.json` and `scripts/capture/ShowcasePaymentsChapterTest.kt`.
- Read repository `AGENTS.md`, current `README.md` scope, website/distribution and integration boundaries, `feature-specs/README.md`, and `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read affected Behavior, Invariants, Entry Points and Test Places in `feature-specs/transfers-and-payments.md` and `feature-specs/bank-authorization.md`; inspected review and operation-challenge layouts and relevant review/authorization flows. Payments remain an explicit boundary of the linked own-transfer pilot; no new payment graph coverage is claimed.
- Required `dk-config` refresh succeeded; read returned repository rule index before completing review. No stale-index limitation remains.
- Installed `codex` resolved to `/home/dmitry.kropachev/.codex/packages/standalone/releases/dkropachev-0.163.0-x86_64-unknown-linux-musl/bin/codex`; version `codex-cli 0.163.0`. No separate agent or replacement CLI launched.

## Evidence inspected

- Full `scripts/capture/video-scripts.json`: SMS policy, timing rules, chapter and overview event anchors. Also inspected current `ShowcaseScript.kt`, `ShowcasePacing.kt`, `ShowcaseMoneyUxTest.kt`, `prepare-showcase-capture.py` and capture validation in `capture-showcase.py`.
- `app/src/main/java/com/santacruz/modern/ui/LiveTransferScreen.kt`: fixed-source resolution, card/service category switching, fresh balance lookup, amount-choice actions, quote/review costs, single Send authorization, challenge/Verify, contract gating and bank-result presentation.
- `app/src/main/java/com/santacruz/modern/ui/AccountPicker.kt`: actual editable picker/dropdown structure, packed-label cleanup, separate service contract detail, six-digit service suffix, four-digit card suffix and review summaries.
- `app/src/main/java/com/santacruz/modern/ui/BankSmsCodeReader.kt`: current `AutofillNode` callback eligibility, empty-field requirement, password masking and disposal. The fixture invokes that real callback; it does not type SMS or pretend to show Android one-message consent.
- `app/src/main/java/com/santacruz/modern/network/LivePayments.kt`: card/service balance routes and distinct identities, quote and submit envelopes, delivery-ID replacement with opaque-field preservation, exact pending-request continuation, valid bank reference requirement and durable write protection.
- Mapped `AccountSourceScreenTest` methods: `accountEntryKeepsSamePayerForCardAndServicePayments`, `servicePickerSeparatesPackedHolderAndContractAndQuotesOriginalBankIdentity`, `cardBalanceButtonsFillExactAmountsWithoutSubmitting`, `serviceBalanceButtonsFillExactAmountsWithoutSubmitting`, plus nearby balance and source-identity assertions.
- Mapped `AutomaticOperationCodeTest.paymentRetainsExplicitReviewThenFillsSmsAndWaitsForVerify` and its helper/transport; `LiveScreenTest` masked-code semantics assertion.
- Mapped `LivePaymentsTest` card/service context, balance/recipient, quote/submit and failure/guard assertions, including `cardBalanceQueriesContextIdentifierAndPaymentRetainsContextRecipient` and `serviceBalanceFlattensOriginalSectionsAndUsesBankResolvedTargetAndCompany`.

## Scene agreement

| Beat | Existing concrete capture method | Verified agreement |
| --- | --- | --- |
| `payments-01` | `ShowcasePaymentsChapterTest.servicePaymentBalanceReviewSmsAndExplicitVerify` | Quiet direct fake-client login; fixed fictional payer; switch to Services; separate masked contract; choose bank cutoff balance of DOP 100.00; Pay quotes; review shows DOP 101.70 debit; Send authorizes once; real OTP callback fills masked field; explicit Verify; fictional bank reference/status. |
| `payments-02` | `ShowcasePaymentsChapterTest.creditCardMinimumReviewSmsAndExplicitVerify` | Same fixed payer and quiet setup; card mask bounded to four digits; bank minimum/total choices supplied; choose DOP 15.00 minimum; review shows DOP 16.70 debit; single Send, OTP callback, explicit Verify and fictional bank result. |

The fixture asserts no quote or submission on balance selection, no submission before Send, no challenge submission on autofill, one SMS delivery, exact source/recipient/principal/cost values, unchanged reviewed envelope on Verify, preserved opaque challenge field, cleared successful money guard and removed OTP target. Unexpected routes throw. All credentials, identities, contracts and responses are fictional; standalone fake-client construction needs no private integration material.

No obsolete second money-confirmation dialog, manual bank SMS, visible native-token code or settlement claim remains in these revised payment beats. Service registration ID and actual contract destination retain their separate meanings. Scenario count/order, both beat IDs and titles remain unchanged; no old-to-new remapping needed in this cycle.

## Verification performed

- `python3 scripts/check-feature-specs.py` — passed; all 12 feature reference sets validated. Structural success is not semantic proof or a test-execution claim.
- Read-only Python check — passed: fragment schema keys, quiet setup, two stable beat IDs/titles/order, exact scene-to-`@Test` bindings and SMS flags.
- Applied the actual `instrument_fixture` function in memory — passed for both methods; lifecycle enter/finish/rule injection and delimiter smoke checks succeeded. No capture checkout created. This does not compile Kotlin.
- Recomputed scripted delays against current shared policy: service **123 seconds**, card **118 seconds**, including opening/ending, action, review/result and empty/filled-SMS holds. Both leave margin within ~175 seconds. Async scheduling, Compose synchronization, rendering and screenshot costs remain unmeasured.

## Parent handoff and limits

- Merge the owned payment fragment into the shared policy before preparation. The shared policy still contains the superseded `ShowcaseMoneyUxTest.servicePaymentSms` / `creditCardPaymentSms` bindings and separate-confirmation directions. Fragment replacement already supplies the exact corrected bindings and wording; no shared-helper fix requested.
- Parent should compile generated instrumentation, rehearse both exact methods, then record both scenarios at native speed. Confirm actual viewport readability, keyboard/dropdown behavior, receipt/status visibility, lifecycle evidence and wall-clock duration from the resulting artifacts.
- No Gradle, emulator/device access, APK install, recording, bank call, website edit, commit or push performed. No rendered Android or Markdown visual review performed. No owner-account compatibility or settlement claim made.
