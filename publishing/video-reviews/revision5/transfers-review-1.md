# Transfers — independent review and fix, cycle 1 of 5

Result: one verified capture discrepancy fixed. Four scenes, four beat IDs and their order preserved. No production or shared files edited.

## Evidence inspected

- `AGENTS.md`, `README.md` current scope/integration boundaries, `DISTRIBUTION.md` website/publication boundary, `feature-specs/README.md`, `feature-specs/ui/README.md` and `.agents/skills/audit-ui-contracts/SKILL.md`.
- Startup rule hook failed. Ran dk-config refresh through retained dk-workflows 1.1.17 runtime; refresh succeeded and returned the private index. Read relevant guidance directly and relevant detailed summaries. No stale-index fallback needed.
- Complete owned `chapters/transfers.json`, shared `scripts/capture/video-scripts.json` including global timing/SMS rules, `publishing/VIDEO-SCRIPTS.md`, current owned capture class, existing capture examples and shared pacing/lifecycle/preparation signatures.
- Transfers/payments Behavior, Invariants, Entry Points, declared Test Places and own-transfer/general/review/result flows; bank-authorization Behavior/Invariants and operation/preflight boundaries; linked transfer/review/operation-challenge/result layouts.
- Actual production `LiveTransferScreen.kt`: current fixed/general funding, unified destination selection, bank-network policy, positive costs, single Send consent, operation SMS input/Verify and receipt rendering. Supporting `AccountPicker.kt`, `Operations.kt` ChoiceField, Page, `UiText.kt`, `LivePayments.kt`, `SubmissionGuard.kt`, `MobileBankClient.kt`, `BankSmsCodeReader.kt` and Spanish instrumentation theme.
- Mapped instrumentation evidence: `AutomaticOperationCodeTest.transferRetainsExplicitReviewThenFillsSmsAndWaitsForVerify`, `AccountSourceScreenTest.accountEntryKeepsSamePayerAcrossOwnSameBankAndOtherBankTransfers`, `toolbarAndAndroidBackRestoreDraftAndEditsRequestNewQuoteWithoutSending`, general funding cases, and `LiveScreenTest.beneficiaryPreloadWaitsOnlyWhenPickerOpensAndSearchSelectsExactRecipient`.

## Verified finding and fix

### T-R1-01: review cost hold did not provide the requested readable consent hold

Before this review, `transferWithSms` held costs for eight seconds, revealed Send and clicked it. The shared Send rule supplies only a six-second pre-action pause. No explicit hold targeted the complete consequence naming total debit, payer, recipient and debit of funds. This misses the requested approximately ten-second consent treatment and cannot establish that the complete warning was visible during that pause.

Production `LiveTransferScreen.kt:351` renders that consequence immediately before its single Send action (`:354`), matching `feature-specs/ui/layouts.md#review-warning` and `#review-send`. A separate confirmation dialog would be false footage.

Fix in `ShowcaseTransfersChapterTest.kt:227`: construct the exact expected fictional consequence, reveal the entire text with existing bounds-aware real swipes, assert displayed, assert no writes or outstanding money guard, then hold `transfers-0N-money-consent` for 10,000 ms before revealing/clicking Send. Applied to all three money scenes. Updated each corresponding JSON direction to require this same hold and no-submission assertion.

Additional evidence hardening, not counted as separate demonstrated UI failures:

- Assert/reveal exact fixed payer before its reading beat (`:185`).
- Other-bank scene reveals/asserts supplied ACH policy and gives it a 3.5-second reading beat (`:212`).
- Search scene asserts bank, masked suffix and currency are displayed while holding the unique recipient result (`:295`).

## Scene agreement

| Beat | Exact capture method | Reviewed behavior |
| --- | --- | --- |
| transfers-01 | `ShowcaseTransfersChapterTest.ownAccountsSms` | Fixed fictional payer, distinct own destination, exact DOP 10.00 quote, DOP 0.15 tax + 2.50 commission = 12.65 debit, single explicit Send, real OTP-node callback, explicit Verify, fictional receipt. |
| transfers-02 | `ShowcaseTransfersChapterTest.sameBankSms` | Same sequence with distinct saved Santa Cruz recipient and correct same-bank transaction type. |
| transfers-03 | `ShowcaseTransfersChapterTest.otherBankSms` | Distinct other-bank recipient, disabled Send until ACH selection, supplied policy, selected network retained through exact challenge replay. |
| transfers-04 | `ShowcaseTransfersChapterTest.searchExactRecipientWithoutSubmitting` | General entry with two eligible payers and no funding selection; accent-insensitive all-term query, exact saved recipient, zero quotes/deliveries/writes. |

No scenario replacement, addition, split or caption-ID remapping. Existing receipt and SMS holds retained. Callback remains keyboard/service autofill, not a native one-message approval dialog. Existing assertions retain one delivery, two guarded writes (initial submission and explicit answer), unchanged reviewed envelope and preserved opaque challenge metadata. All transport fallthroughs fail; fixtures contain fictional identities only.

## Validation and limits

- `python3 scripts/check-feature-specs.py`: passed; declared references valid, no tests or bank requests executed.
- Read-only in-memory preparation check: all four JSON scene methods exist; stable schema/IDs/order; `instrument_fixture` creates four enter/finish wrappers and one lifecycle rule; direct capture wrappers preserved; 10-second consequence directions and executable hold present. Passed.
- No Gradle, Kotlin compilation, emulator/device action, APK install, bank access, recording, commit or push. Runtime viewport visibility, exact Android rendering and native-speed duration remain unverified. Parent must compile and rehearse all four exact methods, particularly the extra consequence/policy holds against the approximately 175-second budget.
- Markdown tables and generated source diagrams inspected as text; no rendered Markdown/UI inspection performed. No new pilot or production contract accepted or changed.

## Shared integration requests

Parent must merge `chapters/transfers.json` into the shared policy and refresh the transfers section of `publishing/VIDEO-SCRIPTS.md`. Their current transfers entries still name the superseded `ShowcaseMoneyUxTest` methods/search test and separate confirmation dialog. Use the four methods above and the owned directions. This is the expected fragment merge, not permission to edit another chapter. No shared-helper change requested by this review.
