# Transfers — independent review and fix cycle 4 of 5

Result: **0 verified findings.** Reviewed the current revised fragment and capture class against current production UI, service behavior and mapped tests. No scenario or Kotlin change justified. Only this report was written; concurrent work was left untouched.

## Evidence inspected

- `AGENTS.md`; `README.md` current scope, transfer UX, integration boundaries and separate website/media ownership; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md`, affected transfer/review/operation-challenge semantic layout tables and relevant general/account-scoped/review flows. Read transfer/payment Behavior, Invariants, Entry Points and Test Places, plus bank-authorization Behavior, current-challenge/autofill boundaries and Invariants. Saved-recipient transfers remain outside the own-transfer pilot's modeled journey boundary.
- Current `chapters/transfers.json` and complete owned `ShowcaseTransfersChapterTest.kt`. Inspected shared `scripts/capture/video-scripts.json` policies, timing, rules, overview anchors and original transfers entries; shared script remains parent-owned and still needs the planned fragment merge.
- Actual composables: `LiveTransferScreen.kt` context loading, category filters, fixed/general funding, unified recipient selection, quote, network policy, costs, money consequence, Send, challenge, masked answer and receipt; `AccountPicker.kt` searchable identity and selected-field behavior; `AutomaticBankCode.kt` delivery selection and explicit operation verification; `BankingApp.kt:Page`, `Operations.kt:ChoiceField`.
- `LivePayments.kt` preflight, network selection, exact submitted envelope, challenge answer and delivery methods. Fixture routes match these production paths and fail unexpected requests.
- Mapped tests: `AccountSourceScreenTest.kt:accountEntryKeepsSamePayerAcrossOwnSameBankAndOtherBankTransfers,generalEntryStillOffersSourceSelection,toolbarAndAndroidBackRestoreDraftAndEditsRequestNewQuoteWithoutSending`; `LiveScreenTest.kt:accountTransferPreselectsOnlyMatchingBankOfferedPayer,beneficiaryPreloadWaitsOnlyWhenPickerOpensAndSearchSelectsExactRecipient`; `AutomaticOperationCodeTest.kt` production transfer/OTP flow. Also inspected `SpanishTestTheme.kt` to verify the es-DO locale used by expected money formatting.
- Capture-only helper signatures and behavior in `ShowcaseScript.kt` and `ShowcasePacing.kt`: lifecycle, input wrappers, vertical swipe provenance, quiet setup, SMS empty/filled holds and timing rules.

## Scene review

| Beat | Exact scene binding | Verified static agreement |
| --- | --- | --- |
| transfers-01 | `ShowcaseTransfersChapterTest#ownAccountsSms` | Fixed fictional payer, distinct own destination, 10.00 DOP quote, commission 2.50, electronic tax 0.15, total debit 12.65; current review/Send; injected Android OTP callback; explicit Verify; fictional response receipt. |
| transfers-02 | `ShowcaseTransfersChapterTest#sameBankSms` | Same current authorization flow, distinct María recipient, exact recipient/context and submitted-envelope assertions. |
| transfers-03 | `ShowcaseTransfersChapterTest#otherBankSms` | Distinct Luis recipient, bank-offered ACH choice, Send disabled before choice, readable supplied policy, ACH preserved in submitted transaction. |
| transfers-04 | `ShowcaseTransfersChapterTest#searchExactRecipientWithoutSubmitting` | General form exposes funding picker; two payers leave it unset; case/accent-insensitive all-term search `maria 0003 RD`; exact María bank/mask/currency result; no quote, SMS delivery or transfer submission. |

All methods exist. Four scenario IDs/order, schema and user-focused goal stay unchanged. No old-to-new remapping required in this cycle. The three money scenes assert no write before Send and no challenge answer from autofill, check duplicate protection before writes, and preserve the reviewed request/challenge metadata. Receipt evidence is not presented as settlement. No obsolete separate money-confirmation dialog, typed SMS or native one-message consent claim remains. Login happens before feature composition. Fixtures use explicit fictional signing, identity and transport inputs without inherited private integration configuration.

Existing 8-second cost/result holds, 10-second complete money-consequence hold and global SMS/navigation pacing are retained. The swipe host explicitly selects the vertical Page scroller, excluding the horizontal category row.

## Checks

- `python3 scripts/check-feature-specs.py`: PASS. Twelve feature specs; declared references verified; zero explicit coverage gaps. This validates declarations, not execution or completeness by itself.
- Read-only Python assertions: PASS. Required chapter/beat keys; four stable ordered IDs and concrete `@Test` method bindings; correct per-scene SMS flags; injected OTP callback rather than manual SMS input; explicit 10-second consent hold; vertical-only scroll matcher.
- Installed executable resolves to `/home/dmitry.kropachev/.local/bin/codex`. No alternate agent runner or sub-agent was launched by this review.

## Limits and parent handoff

Per assignment, no Gradle, compilation, instrumentation, emulator/device actions, installation, bank contact, recording, commits or publishing. Static review cannot certify actual viewport placement, native-speed duration below approximately 175 seconds, Android autofill service eligibility, owner-account compatibility or settlement. Parent must compile, rehearse and inspect recorded frames. No new pilot was accepted; rendered Markdown/UI review was not performed or claimed.

Shared-fix requests: **none identified**. Parent retains shared preparation/lifecycle integration, fragment merge, compilation, rehearsal and recording.
