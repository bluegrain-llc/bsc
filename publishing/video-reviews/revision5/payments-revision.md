# Payments initial revision

Status: revised the entire chapter before review cycles. This pass did not run or substitute for any of the five requested independent review/fix cycles. Parent owns those cycles and recording.

## Owned changes

- `/extra/dkropachev/bsc-video-revision5-work/chapters/payments.json`
- `/extra/dkropachev/bsc/scripts/capture/ShowcasePaymentsChapterTest.kt`
- This report.

No shared manifest, generated script documentation, production code, resources, existing instrumentation tests, website files or other chapter fragments were changed. No agents, Gradle, emulator/device commands, installs, bank calls, commits or pushes were used.

## Inspected evidence

- `AGENTS.md`; `README.md` current scope, account-scoped funding and public website/distribution boundary; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`.
- `feature-specs/ui/README.md`; transfer/review layouts in `feature-specs/ui/layouts.md`; relevant flows, Behavior, Invariants, Entry Points and Test Places in `feature-specs/transfers-and-payments.md` and `feature-specs/bank-authorization.md`. Payments remain an explicit boundary of the linked own-transfer pilot, not a newly modeled pilot journey.
- Actual composables/state machines: `LiveTransferScreen.kt`, including initial payment category, fixed-source behavior, destination picker, bank balance choices, review, challenge and receipt; `AccountPicker.kt`; `AmountField.kt`; `Components.kt` (`DetailLine`, `LargeButton`); `BankingApp.kt` (`Page`); `AutomaticBankCode.kt`; `BankSmsCodeReader.kt`; `SmsSettings.kt`; `UiText.kt` decimal rendering; `LivePayments.kt`, `SubmissionGuard.kt`, and client constructor/login signatures in `MobileBankClient.kt`.
- Mapped tests: `AccountSourceScreenTest.kt` account-scoped payment funding, service identity presentation, balance buttons and no-write-before-quote assertions; `AutomaticOperationCodeTest.kt` real OTP callback, explicit Verify and exact challenge replay; `LivePaymentsTest.kt` payment routes, card identity, registered service contract/company identity and required balances.
- Capture sources: full `scripts/capture/video-scripts.json`, owned chapter fragment, old `ShowcaseMoneyUxTest.kt`, shared `ShowcasePacing.kt` and `ShowcaseScript.kt`, `ShowcaseAccountsChapterTest.kt`, `ShowcaseHistoryChapterTest.kt`, `ShowcaseVerificationChapterTest.kt`, `SpanishTestTheme.kt`, preparation/lifecycle transforms, recorder event requirements, and current payments text in `publishing/VIDEO-SCRIPTS.md:198`.

## Findings and fixes

1. Both old directions requested a separate money confirmation. Production review (`LiveTransferScreen.kt:303–360`) instead has the full payer/recipient, principal, costs, total debit and one explicit `live-payment-submit` action. Replaced the obsolete dialog step in both directions. New tests assert zero submissions through review, then use that single action.
2. Old capture helpers typed arbitrary `10.00` amounts and did not demonstrate current bank balance-choice buttons (`LiveBalanceCard`, `LiveTransferScreen.kt:589`). New service scene chooses the supplied cutoff balance, DOP 100.00; card scene chooses the supplied minimum, DOP 15.00, with the total-balance option also present. Tests assert choosing a balance neither quotes nor submits. Only Pay requests preflight.
3. Old service fixture used generic account-like payee data. New strict fake transport separates registration ID `200002`, service contract `7654321` and company `771234`, returns actual service-shaped balance sections, checks the lookup identifier and verifies exact preflight/submit identities. The picker shows the holder/name separately from the six-digit contract mask. Card fixture uses a separate card context and four-digit mask.
4. Source account is fixed for account-scoped payment entry. Both scenes now assert the absent source picker and exact fictional source on review. Quiet direct fake-client login runs before composition/scene-start, so no login screen exists in exported footage.
5. SMS fields remain password-masked. Both tests show/assert empty OTP and disabled Verify, invoke the production current `AutofillNode.onFill` callback with fictional OTP, hold the masked value, assert exactly one pending submission and outstanding money marker, then tap explicit Verify. No typed/pasted bank code and no claim of a native Android consent dialog. The second submission must preserve the original envelope and use the bank-delivery challenge ID. Completion clears guard and OTP target.
6. Receipt is rendered by production UI from a synthetic bank transport response. Both scenes hold its fictional reference for 8 seconds and its fictional bank response for 8 seconds. Directions state receipt does not prove settlement. No fake result composable or production behavior alteration.

## Scene mapping and pacing

Count/order/IDs/titles retained; no split or added scenario:

| Beat | Old scene | New scene |
| --- | --- | --- |
| `payments-01`, Service payment with autofill | `ShowcaseMoneyUxTest.servicePaymentSms` | `ShowcasePaymentsChapterTest.servicePaymentBalanceReviewSmsAndExplicitVerify` |
| `payments-02`, Credit-card payment with autofill | `ShowcaseMoneyUxTest.creditCardPaymentSms` | `ShowcasePaymentsChapterTest.creditCardMinimumReviewSmsAndExplicitVerify` |

Both retain `requiresSmsAutofill: true`. Dedicated tests directly use capture click/semantic-scroll wrappers, SMS event helpers and named `showcaseBeat` holds. Semantic scrolls log their actual provenance; no physical swipe is fabricated. Payer/recipient and costs receive separate 8-second review holds. Ordinary navigation uses shared 3.5-second pacing. There is no contract/consent screen in these two payment fixtures.

Calculated scripted baselines with current global timing/rules: service **123 seconds**, card **118 seconds**, including scene opening/ending and SMS holds, excluding scheduling, screenshots and asynchronous work. Both leave margin under 175 seconds, but actual native-speed durations require parent rehearsal. The generic review rule can hold the review before the test deliberately returns to its top; explicit subsequent holds ensure relevant content receives reading time.

## Checks and limits

- `python3 scripts/check-feature-specs.py`: passed; references valid, 12 features, zero declared gaps. Checker explicitly did not execute Android tests or contact a bank.
- Read-only Python checks: fragment parses; schema fields remain; two stable beat IDs/order and two concrete `@Test` bindings; both require SMS autofill; capture preparation `instrument_fixture` accepts the class and both methods; generated lifecycle has exactly two `enterTest` and two `finish` wrappers; delimiters balanced; no trailing whitespace or manual OTP input.
- Reviewed Kotlin calls against current production/helper signatures and mapped instrumentation examples. **Not compiled or run**; parent must compile generated capture instrumentation and rehearse both methods.
- No rendered Markdown review was performed; no new pilot tables or flows were added. Structural validation and source inspection are not pixel/interaction verification or owner-account compatibility evidence.

## Parent handoff / shared work

1. Merge the owned payments JSON fragment into `scripts/capture/video-scripts.json`; regenerate/update `publishing/VIDEO-SCRIPTS.md` payments text and scene bindings. Current shared documentation at lines 206/210 still describes a separate money confirmation and lines 214/215 still reference old helpers.
2. Preserve the existing payments overview anchor: new service method emits `showcaseBeat("receipt", 8000)`, supporting the existing `hold`/`receipt` scenario-1 excerpt.
3. When updating localized website captions, preserve the two existing scenario positions/titles but replace any separate-confirmation wording with the single explicit Send on review. Distinguish service cutoff-balance choice from card minimum choice, and OTP callback from Android one-message consent.
4. Parent preparation should inject its shared lifecycle into this class as usual. Settings are SMS/enabled before and throughout the body and restored in cleanup; no preference is cleared before `finish`.
5. Compile/rehearse both new scene methods and verify real capture duration, complete balance-choice/quote visibility, masked SMS empty/fill/Verify sequence and readable receipt. No shared-code fix is currently required by source inspection.
