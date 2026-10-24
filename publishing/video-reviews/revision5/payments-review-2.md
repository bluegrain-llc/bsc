# Payments — independent review and fix cycle 2 of 5

**Result: 0 verified findings.** Current revised chapter agrees with inspected production UI, payment/authorization services and relevant mapped tests. No changes to payment JSON or capture Kotlin were justified. Only this report was written.

## Reviewed snapshot and scope

- Owned scenario: `/extra/dkropachev/bsc-video-revision5-work/chapters/payments.json`.
- Owned fixture: `scripts/capture/ShowcasePaymentsChapterTest.kt`.
- Read repository `AGENTS.md`, current `README.md` scope/integration/website boundaries, `feature-specs/README.md`, and `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`: compared affected transfers/payments and bank-authorization Behavior, Invariants, Entry Points and relevant Test Places with actual composables, state machines and assertions. Inspected linked `review` and `operation-challenge` layout tables and the `own-transfer-review` flow. Payment selection remains an explicit boundary of the linked own-transfer pilot; no expanded pilot coverage is claimed.
- Inspected shared `scripts/capture/video-scripts.json` policies, timing rules and payment/overview bindings, plus lifecycle/pacing helpers and the actual preparation transform.
- Installed `codex` resolves to `/home/dmitry.kropachev/.codex/packages/standalone/releases/dkropachev-0.163.0-x86_64-unknown-linux-musl/bin/codex`, version `codex-cli 0.163.0`. No alternate CLI or subagent launched.

## Concrete source and test evidence

- `ui/LiveTransferScreen.kt`: payment starts on cards, Services is a filter chip, account-scoped source is fixed and hidden from selection, destination triggers fresh bank balance lookup, bank amount choices fill the amount without sending, Pay requests preflight, review displays parties/costs/total, and one Send action grants money consent. Review details disclosure is optional; required commission/electronic tax/total remain outside it. Challenge uses masked editable input and explicit Verify. Completion renders bank reference and whitelisted bank fields.
- `ui/AccountPicker.kt`: editable input is a descendant of the tagged picker; dropdown rows expose a click action, packed service aliases split from the contract, service contract suffix uses six digits, card mask stays capped at four digits, and review summaries retain raw identities separately from display masks.
- `ui/BankingApp.kt:Page` and `ui/Components.kt:DetailLine`, plus `ui/AmountField.kt`: scene targets are within a scrollable Page; headings/details/amount semantics match fixture interactions and assertions.
- `ui/BankSmsCodeReader.kt` and `ui/AutomaticBankCode.kt`: eligible empty current OTP field registers the actual AutofillNode; callback fills only that field. Generic SOFT_TOKEN challenge with eligible saved SMS requests delivery once. Payment verification purpose stays explicit. Fixture injects the real callback, without manual code entry or claiming Android one-message consent UI.
- `network/LivePayments.kt`: separate registration ID and service contract destination, exact card-context identity, positive quoted costs, durable money marker, replacement delivery ID preserving opaque fields, unchanged pending monetary envelope on Verify, and bank-evidence completion.
- `AccountSourceScreenTest`: inspected `accountEntryKeepsSamePayerForCardAndServicePayments`, `servicePickerSeparatesPackedHolderAndContractAndQuotesOriginalBankIdentity`, `cardBalanceButtonsFillExactAmountsWithoutSubmitting`, and `serviceBalanceButtonsFillExactAmountsWithoutSubmitting` with their setup/transport.
- `AutomaticOperationCodeTest.paymentRetainsExplicitReviewThenFillsSmsAndWaitsForVerify`: inspected shared helper and fake transport; confirms explicit review, one initial write, callback fill without replay, and explicit verification.
- `LivePaymentsTest`: inspected `paymentContextsUseExactCardAndContractServiceRoutes`, `cardBalanceQueriesContextIdentifierAndPaymentRetainsContextRecipient`, `serviceBalanceFlattensOriginalSectionsAndUsesBankResolvedTargetAndCompany`, `deliveredCodeUpdatesIdsPreservesOpaqueChallengeAndReplaysOnlyOnAnswer`, and adjacent delivery-ID assertions.

## Exact scene agreement

| Beat | Concrete scene | Evidence |
| --- | --- | --- |
| `payments-01` | `ShowcasePaymentsChapterTest.servicePaymentBalanceReviewSmsAndExplicitVerify` | Quiet fake-client authentication; fixed fictional source; Services; separate masked contract `654321`; bank cutoff amount DOP 100.00; review DOP 101.70 total; single Send; empty/masked autofilled OTP; explicit Verify; fictional service reference/status. |
| `payments-02` | `ShowcasePaymentsChapterTest.creditCardMinimumReviewSmsAndExplicitVerify` | Quiet fake-client authentication; fixed fictional source; four-digit card mask `0003`; bank minimum DOP 15.00 and total balance offered; review DOP 16.70 total; single Send; current OTP callback; explicit Verify; fictional card reference/status. |

Both scenes assert no quote/write on balance selection, no money submission before Send, no verification on autofill, one delivery, exact payer/payee/principal/costs, opaque challenge preservation and replay of the original reviewed envelope. Completion asserts cleared money guard and removed OTP target. Fake transport throws on unexpected routes; all credentials, identities, accounts and bank responses are fictional. No private signing/integration configuration is used.

Two scenes, both beat IDs/titles and order remain unchanged. No old-to-new mapping needed in this cycle. No obsolete confirmation dialog, manual SMS, unmasked code or settlement claim remains in the owned chapter.

## Checks performed

- `python3 scripts/check-feature-specs.py` passed: 12 features validated, 0 explicit declared coverage gaps. This is structural validation, not test execution.
- Read-only Python schema/binding check passed: required keys, quiet setup, two stable beat IDs/titles/order, exact concrete `@Test` methods, and SMS flags.
- Actual `instrument_fixture` applied in memory passed for both methods: one lifecycle rule, enter/finish wrapping for both tests, balanced delimiter smoke check and wrapper-only interactions. No generated checkout or APK created. This does not compile Kotlin.
- Scripted delays recomputed from current shared policy: service **123 seconds**, card **118 seconds**. Includes opening/ending, action holds, explicit reading beats and empty/filled SMS holds; excludes asynchronous scheduling, rendering, screenshots and Compose synchronization. Both remain below the ~175-second limit on scripted delay alone.

## Shared handoff and limitations

No shared helper correction requested. Parent must merge the existing payment fragment into the shared policy: its current payment entry still references `ShowcaseMoneyUxTest.servicePaymentSms` / `creditCardPaymentSms` and obsolete separate-money-confirmation directions. Exact replacements are the two dedicated scenes and directions already present in the owned fragment.

Parent must compile generated instrumentation and rehearse/record both exact methods. Runtime selectors, dropdown/keyboard behavior, actual viewport readability and wall-clock duration remain unverified here. No rendered Markdown or Android visual review performed; no new linked pilot accepted. No Gradle, emulator/device access, APK installation, recording, bank contact, production/translation/website/shared-file edit, commit or push performed. Fake-transport agreement establishes neither owner-account compatibility nor settlement.

## Snapshot hashes

- `/extra/dkropachev/bsc-video-revision5-work/chapters/payments.json`: SHA-256 `0931d0d4436696b9684aaddb7794f229e821dfad694d79faa67d911d04a512f2`
- `/extra/dkropachev/bsc/scripts/capture/ShowcasePaymentsChapterTest.kt`: SHA-256 `13990e1240dc836b1b33a6e1b835ed7abbcf9c0bc12e94a9687011a60ca61d65`
