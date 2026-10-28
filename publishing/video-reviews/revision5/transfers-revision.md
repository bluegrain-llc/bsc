# Transfers — initial chapter revision

Completed initial revision of all four transfer scenarios. Only the owned chapter fragment and new capture-only Kotlin file were changed; this report is the third authorized output. No production UI, existing app tests, translations, shared scripts, website files, devices, builds, commits or other chapter files were changed by this revision.

## Outputs and scene mapping

- `/extra/dkropachev/bsc-video-revision5-work/chapters/transfers.json`
- `scripts/capture/ShowcaseTransfersChapterTest.kt`

| Existing slot / beat | Old binding | New binding | Visible behavior |
| --- | --- | --- | --- |
| 1 / transfers-01 | ShowcaseMoneyUxTest.ownAccountsSms | ShowcaseTransfersChapterTest.ownAccountsSms | Fixed account payer, exact own reserve destination, amount, current review/Send, SMS autofill, explicit Verify, fictional bank receipt |
| 2 / transfers-02 | ShowcaseMoneyUxTest.sameBankSms | ShowcaseTransfersChapterTest.sameBankSms | Fixed payer, distinct saved Santa Cruz recipient, current review/Send, SMS autofill, explicit Verify, receipt |
| 3 / transfers-03 | ShowcaseMoneyUxTest.otherBankSms | ShowcaseTransfersChapterTest.otherBankSms | Fixed payer, distinct saved other-bank recipient, bank-offered ACH network/policy, current review/Send, SMS autofill, explicit Verify, receipt |
| 4 / transfers-04 | LiveScreenTest.beneficiaryPreloadWaitsOnlyWhenPickerOpensAndSearchSelectsExactRecipient | ShowcaseTransfersChapterTest.searchExactRecipientWithoutSubmitting | General transfer entry, visible payer picker, combined accent-insensitive recipient-name/account/currency search, explicit result selection, no quote/delivery/write |

Chapter ID, required schema, four scene slots, scene order, beat IDs, beat order, beat titles and SMS flags remain stable. Goal now describes choosing and authorizing the exact recipient. Slot 4 deliberately begins in the transfer form rather than showing account navigation and an artificially stalled preload; its useful search-only coverage remains. No added scenario or split is needed at this initial stage.

## Inspected evidence

Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read repository `AGENTS.md`, README current scope and website boundaries, `TRANSLATIONS.md`, `feature-specs/README.md`, `feature-specs/ui/README.md`, relevant transfer/payment and bank-authorization Behavior/Invariants, linked transfer/review/authorization/result layout and flow tables, and declared instrumentation mappings.

Inspected current implementation and helpers:

- `ui/LiveTransferScreen.kt`: initial/fixed funding, unified contexts and filters, exact destination selection, inline funding, quote details disclosure, costs/total debit, single Send, operation challenge, receipt and unknown-result branches.
- `ui/AccountPicker.kt`, `AmountField.kt`, `BankSmsCodeReader.kt`, `SmsSettings.kt`, `BankingApp.kt:Page` and `Operations.kt:ChoiceField`.
- `network/LivePayments.kt`: context routes, exact request envelopes, network selection, media/delivery routes, challenge replay and per-request durable guard lifecycle; `SubmissionGuard.kt` and transport API signatures.
- `AutomaticOperationCodeTest`, `BankSmsCodeReaderTest`, `LiveScreenTest:beneficiaryPreloadWaitsOnlyWhenPickerOpensAndSearchSelectsExactRecipient`, `AccountSourceScreenTest:toolbarAndAndroidBackRestoreDraftAndEditsRequestNewQuoteWithoutSending` and related funding/search tests; `SpanishTestTheme.kt`.
- Full global `scripts/capture/video-scripts.json`, original owned JSON fragment, `ShowcaseMoneyUxTest.kt`, `ShowcasePacing.kt`, `ShowcaseScript.kt`, current chapter examples and preparation parser/lifecycle logic.

## Concrete findings and fixes

1. **Removed money dialog:** all three old directions required a separate money-confirmation screen. Current `LiveTransferScreen` review keeps parties, amount, electronic tax, commission and total debit visible; its single `live-transfer-submit` action grants money consent directly. Revised directions/tests follow that behavior. Positive synthetic costs are 2.50 commission and 0.15 electronic tax on 10.00 principal, giving 12.65 total debit. Assertions verify the displayed localized amounts and total.
2. **Kind does not choose recipient:** old `ShowcaseMoneyUxTest` returns the same recipient label/number in all transfer contexts and relies on `initialKind`. Current transfer UI merges all three contexts without an initial filter; that approach can select the wrong context or fail on duplicate matches. New transport gives each context a unique fictional identity. Assertions inspect the preflight transaction type, payer, exact recipient number and principal, then verify that the actual submission preserves that envelope.
3. **Fixed payer has no selector:** old text said to select payer and payee in every scene. First three scenes now start at the account-scoped transfer form after off-screen authenticated fixture setup and assert the source picker is absent. Fourth scene truthfully shows general entry with its payer picker visible and leaves payer/amount unset.
4. **Current operation SMS remains explicit:** dedicated tests expose the empty masked field with Verify disabled, invoke the actual current `AutofillTree` SMS OTP callback, assert the received value and that no challenge answer was sent, then tap Verify. No SMS typing/pasting, invented native Android consent dialog, real inbox access or offline demo-code detour occurs.
5. **Exact challenge and duplicate protection:** fake transport checks that the production money marker exists at both submit request boundaries. Definite challenge responses resolve each request's marker, as current service code requires. Assertions check one SMS delivery, two exact submission requests (initial challenge plus explicit answer), updated delivered challenge ID, preserved opaque metadata, identical transaction/payee envelopes and cleared marker after acknowledged completion.
6. **Other-bank network:** fixture offers ACH and supplied fictional policy text. Send is asserted disabled before selection and enabled after; submitted network code must be ACH. Costs remain bank-response data.
7. **Search capture was over-scoped:** reused app test includes hidden login, account navigation and a suspended preload gate. Dedicated capture begins directly in the already-authenticated transfer form, searches `maria 0003 RD`, shows only accented `María Ficticia`, then chooses that result. Assertions check actual bank/masked suffix/currency, untouched funding/amount, exactly three context reads, no quote, no delivery and no money request.
8. **Readable pacing/provenance:** ordinary interactions use showcase click/text wrappers; viewport changes use real `showcaseSwipe` with fully-readable bounds checks. Review costs and receipt reference each get explicit 8-second holds; shared wrappers retain initial review reading, 3-second empty SMS, 5.5-second filled SMS and explicit Verify pacing. First three journeys each contain one transfer only. Final receipt/reference comes from the fake transport through the unmodified production result UI.
9. **Cleanup and isolation:** standalone fake client factory supplies fictional signing values and device/user identity, with no inherited private configuration. Unexpected method/path pairs fail and are retained for explicit assertion so swallowed UI errors cannot silently pass. Helper types are private/nested under the uniquely named capture class. SMS preference/assistance stay enabled before shared finish and after cleanup.

## Verification completed

- `python3 scripts/check-feature-specs.py`: passed; 12 features, no declared coverage gaps. Structural/target evidence only; no app tests or bank requests executed.
- `python3 scripts/check-translations.py`: passed; 1090 entries and context/placeholders/plurals validated in all seven languages. No resource changes made.
- Read-only in-memory preparation through `instrument_fixture`: all four concrete methods resolve; lifecycle rule and four enterTest/finish wrappers are generated successfully. No prepared source was written into shared files.
- JSON parsed successfully; required fields, stable four beat IDs/order, unique methods and flags `[true, true, true, false]` verified.
- Static checks confirmed no manual click/text-input bypasses, production HTTPS transport or BuildConfig dependency in owned capture file; whitespace checked.

## Parent handoff, limitations and shared work

This is the INITIAL REVISION only. Five separate-agent review/fix cycles and final recording have not been performed by this agent and remain parent-owned. No Gradle, compiler, emulator, APK installation or device interaction was run, per task restrictions. Runtime, final viewport fit, click targets and the native-speed ~175-second budget therefore still require parent compilation/rehearsal. Current pacing targets roughly two-minute money scenes, with extra network interaction in slot 3; this is an estimate, not measured evidence.

No new pilot was accepted and no linked contract tables were changed. Contract comparison was source/table based; rendered UI/Markdown agreement was not visually verified. Fictional transport/callback evidence does not establish real bank compatibility, actual keyboard recognition, native one-message Android approval or settlement.

Shared actions required:

1. Merge the owned fragment into the shared video script using parent orchestration. All scenes bind to `ShowcaseTransfersChapterTest` now; retain automatic lifecycle instrumentation and existing `SpanishTestTheme` test helper.
2. Compile and rehearse all four named methods. Verify the review total/cost row fits together after the recorded swipe, ACH selector remains tappable, current OTP fills while preserving explicit Verify, and receipt heading/reference remain visible during the result hold.
3. When reconciling website captions, replace any localized separate-confirmation claim with review + explicit Send; slot 3 now explicitly chooses offered ACH, and slot 4 starts in transfer rather than accounts. Four caption slots/beat IDs remain stable.
4. Keep global overview `transfers` scenario 1 `sms-autofill` anchor: dedicated method logs that same event through `showcaseAfterSms`. No shared helper implementation change is requested.
