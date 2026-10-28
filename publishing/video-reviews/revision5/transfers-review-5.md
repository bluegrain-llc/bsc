# Transfers — independent review and fix cycle 5 of 5

Result: **0 verified findings.** Current transfer scenarios agree with the production UI and the inspected state-machine/test evidence. No scenario or capture-code edit justified. Only this report was written.

## Evidence inspected

- `AGENTS.md`; `README.md` current scope, transfer entry/review behavior, fictional-versus-live boundaries and separate `bsc-pages` media ownership; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md`, affected transfer/review layout tables and general/account-scoped/review flows; transfer/payment Behavior, Invariants, Entry Points and Test Places; bank-authorization Behavior, current-challenge/autofill boundaries, Invariants and submit-authorization transitions. Saved-recipient journeys remain explicit boundaries beyond the own-transfer pilot.
- Complete owned `chapters/transfers.json` and `scripts/capture/ShowcaseTransfersChapterTest.kt`; shared `scripts/capture/video-scripts.json`, including global SMS policy, timing/rules, original transfer bindings and overview anchor. Shared JSON is still parent-owned and awaits fragment merge.
- Actual production `LiveTransferScreen.kt`: context reads, fixed/general payer, unified destinations, optional filters, amount/quote, network selection/policy, principal/costs/total, consequence and single Send, operation challenge/Verify, completed and uncertain results. Also `AccountPicker.kt` result/selected-field content and accent-insensitive all-term matching; `BankingApp.kt:Page`, `Components.kt:DetailLine,InfoBanner`, `Operations.kt:ChoiceField`, and `UiText.kt` money rendering.
- `LivePayments.kt`: exact context routes, quote/request identity, network fee update, durable guard before submit/replay, delivered challenge identifiers and opaque metadata. `AutomaticBankCode.kt` bank-offered medium selection and delivery; `BankSmsCodeReader.kt` current, enabled, empty OTP-node callback and lack of autofill submission.
- Mapped tests inspected: `AccountSourceScreenTest#accountEntryKeepsSamePayerAcrossOwnSameBankAndOtherBankTransfers`, `#toolbarAndAndroidBackRestoreDraftAndEditsRequestNewQuoteWithoutSending`; `LiveScreenTest#beneficiaryPreloadWaitsOnlyWhenPickerOpensAndSearchSelectsExactRecipient`; `AutomaticOperationCodeTest#transferRetainsExplicitReviewThenFillsSmsAndWaitsForVerify` and its fixture/flow helpers; `AccountPickerTest` identity/search/masking assertions. Also `SpanishTestTheme.kt` confirms es-DO formatting.
- Capture helpers `ShowcasePacing.kt`, `ShowcaseScript.kt` and shared preparation's `instrument_fixture`: wrapper signatures, actual swipe provenance, opening/navigation/read holds, SMS callback event, quiet setup, lifecycle/finish ordering. Shared files were read only.

## Scene agreement

| Beat | Exact scene | Evidence |
| --- | --- | --- |
| transfers-01 | `ShowcaseTransfersChapterTest#ownAccountsSms` | Fixed fictional source, own reserve destination, 10.00 DOP principal, 0.15 electronic tax, 2.50 commission, 12.65 total. Review's Send supplies consent; current OTP callback fills masked field; explicit Verify reaches fictional receipt. |
| transfers-02 | `ShowcaseTransfersChapterTest#sameBankSms` | Distinct saved María recipient; same production review/Send/Verify path. Quote and replay assertions retain exact source, recipient, amount, transaction type and challenge metadata. |
| transfers-03 | `ShowcaseTransfersChapterTest#otherBankSms` | Distinct saved Luis recipient; offered ACH required before Send enables. Supplied policy gets a visible reading hold; exact ACH selection survives submission/replay. |
| transfers-04 | `ShowcaseTransfersChapterTest#searchExactRecipientWithoutSubmitting` | General form retains visible source picker and two eligible sources, leaving funding unset. Search `maria 0003 RD` selects accented María with supplied bank/mask/currency; three context reads only, zero quotes, SMS deliveries or submissions. |

All four concrete `@Test` methods exist. Chapter ID, schema, four ordered beat IDs and scene count remain unchanged; no old-to-new remapping this cycle. Each transfer scene checks zero monetary writes before Send, exactly one write before Verify, no write caused by autofill, two writes after explicit Verify and duplicate protection before both writes. Fixture routes fail unexpected requests and require no private signing/integration configuration. Login occurs before feature composition, outside exported footage. No second money-confirmation dialog, visible generated token, typed SMS, native consent-dialog claim or settlement claim remains.

Existing pacing retained: 8-second cost and receipt holds, 10-second fully revealed money consequence, 5.5-second filled-SMS hold and ordinary 3.5-second navigation. Vertical-only reveal matcher excludes the draft's horizontal category scroller. Actual viewport and under-175-second runtime remain rehearsal checks rather than static-review claims.

## Validation

- `python3 scripts/check-feature-specs.py`: PASS; 12 feature specs, references verified, zero explicit declared coverage gaps. Checker does not execute Android tests or establish semantic completeness by itself.
- Read-only Python assertions: PASS for required JSON keys, four stable ordered IDs, exact class/method bindings, SMS flags, actual OTP callback injection, absence of manual OTP typing, 10-second consent/8-second cost/result holds and vertical scroll matcher.
- Installed executable resolves to `/home/dmitry.kropachev/.local/bin/codex`. No alternate runner or sub-agent launched.

## Limits and parent handoff

No Gradle, compilation, instrumentation, emulator/device access, APK installation, bank contact, video capture, commits or publishing performed. Static review does not prove recorder runtime, drawn-frame legibility, platform autofill eligibility, owner-account compatibility or settlement. No new UI pilot accepted; rendered Markdown/screens were not reviewed or claimed.

Shared-fix requests: **none identified**. Parent owns fragment merge, shared lifecycle/preparation, compilation, emulator rehearsals, frame/runtime inspection and re-recording.
