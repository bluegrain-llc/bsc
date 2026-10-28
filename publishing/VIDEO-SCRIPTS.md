# Current native UI videos — revision 6

Record each chapter separately in all seven languages. Native interface text,
fictional transport copy, narration, captions and surrounding page text must
match the selected language. Revision 6 localizes the revision 5 scenarios;
the independent chapter reviews below describe the revision 5 baseline.

These recording scenarios follow the current Android implementation. All identities,
accounts, documents, bank responses and system-result callbacks are fictional.
Only a disposable capture checkout permits screenshots; production banking screens
retain screenshot protection. No personal device or bank connection is used.

Each chapter was revised against current composables and behavior contracts, then
received five review-and-fix cycles in separate `dkropachev/codex` CLI sessions.
The [review ledger](VIDEO-REVIEW.json) identifies every session and retained report.
Runtime compilation, emulator rehearsals, capture and visual review remain separate
evidence; the review ledger alone does not establish those checks passed.

## Recording rules

Non-authentication chapters begin inside the authenticated feature. Fixture login
is excluded from footage. Saved access starts only after an explicit login tap.
Device registration returns to login and needs fresh explicit login.

Show bank-supplied review data and the current explicit Send/Save/Verify controls.
Do not add a confirmation dialog absent from the current UI. SMS codes arrive
through synthetic platform callbacks, never typing/pasting. Keyboard autofill
only fills; approved one-message results can continue eligible login or token
activation steps once. Money operations and combined challenges retain Verify.
Native token codes stay internal. Activation and revocation have distinct outcomes.

Keep native action speed, readable review/results and explicit consent. Pacing:
5-second opening, 1.5 seconds before ordinary actions, 3.5 after navigation,
3 seconds of empty SMS and 5.5 filled, 8-second reviews/results, 10–12 seconds
for important consent and uncertain outcomes. Capture complete scene endings.

## first-use

Understand the independent-app notice, privacy and separate choices before starting bank login.

Entry: First-use notice before consent; scenario 2 ends at signed-out welcome without opening login.

### first-use-01 — Privacy before consent

Start on the independent-app notice, with agreement and Continue disabled. Hold the notice for 8 seconds. Open the offline privacy policy and hold its opening for 10 seconds. Return with Back; hold disabled Continue for 8 seconds. Privacy viewing must leave terms unaccepted and banking closed.

### first-use-02 — Terms are a separate choice

Start before consent. Open app terms and hold the opening explanation for 10 seconds. Return with Back; hold unchecked agreement and disabled Continue for 5 seconds. Check agreement, pause 5 seconds, then explicitly Continue. Read the separate SMS-assistance choice for 10 seconds, including its manual alternative. Enable assistance explicitly and hold the signed-out welcome for 8 seconds. No login, biometric prompt, incoming SMS or Android message-sharing dialog is demonstrated.

### first-use-03 — Language selection

Start on the first-use notice in the selected recording language, before acceptance. Open its language list directly and hold the opening options, including Follow system, for 6 seconds. Scroll each of the seven language rows into view with a 3.5-second reading hold per row; the list need not fit on one screen. Return to the selected recording language, select it and hold the matching notice and language setting for 5 seconds. Verify language choice left agreement unchecked, Continue disabled and banking closed. No demo entry or Settings navigation.

Fixtures:

- `ShowcaseFirstUseChapterTest.privacyBeforeConsentLeavesBankingClosed`.
- `ShowcaseFirstUseChapterTest.explicitTermsAcceptanceThenSeparateSmsChoice`.
- `ShowcaseFirstUseChapterTest.languageChoiceOnNoticeDoesNotAcceptTerms`.

## login

Continue with approved SMS, or choose saved access and approve biometrics before bank login.

Entry: Authentication/setup only.

### login-01 — SMS arrives; access continues

Begin at the current empty SMS-only challenge after quiet fictional credential entry in the native login dialog. Keep the code field and disabled Verify action visible for the opening hold plus 3 seconds; allow 4 seconds to explain the synthetic approved one-message result. Inject that actual callback, never type or paste a bank SMS. Let native automatic verification continue once, without tapping Verify; show the fictional accounts for at least 8 seconds. No Android consent dialog is shown or claimed. This approved one-message path differs from keyboard autofill, combined questions and operation challenges, which still require explicit Verify.

### login-02 — Remembered biometric access

Begin on the signed-out welcome with the saved fictional username in the primary login action and the separate other-account action. Hold before tapping; launch alone must neither request biometrics nor contact the bank. Tap the primary login action once. Hold its pending state for 6 seconds and identify the simulated SavedLogin biometric callback; do not draw or claim a native biometric prompt. Approve that callback, let one normal fake-bank login run, and hold the native fictional accounts for at least 8 seconds. No credential modal, extra login tap or automatic startup sign-in.

Fixtures:

- `ShowcaseLoginChapterTest.approvedOneMessageSmsContinuesCurrentLoginOnce` — SMS autofill required.
- `ShowcaseLoginChapterTest.savedAccessStartsOnlyAfterExplicitTapThenBankLogin`.

## verification

Answer the bank's security checks explicitly and sign in again after device registration.

Entry: Begin at security challenge or device validation after hidden login; show returned login only to explain the required explicit fresh sign-in.

### verification-01 — Question plus SMS

Begin at the current combined security challenge after hidden fictional login. Bring the question text into view and read it for 8 seconds; enter only the fictional answer. Check that Verify is disabled without scrolling away to it, then bring the separate empty SMS-code field into view for 3 seconds. Inject the real current Android autofill callback, then hold the filled field for 5.5 seconds. The fields remain masked. Assert the answer stays intact and no bank verification or account read occurs during autofill. Tap Verify explicitly, then bring the resulting fictional native account card into view and hold for 8 seconds. This callback does not display an Android one-message consent dialog.

### verification-02 — Registration return stays inside the app

Begin at device validation after hidden fictional login. Bring the bank-controlled registration requirement text into view and hold for 8 seconds, open registration consent and read its visible explanation for 10 seconds before explicitly requesting registration. The synthetic bank response returns to the in-app login entry; hold it for 8 seconds and assert no automatic biometric request, new login or private-account read. Tap saved access explicitly, hold 6 seconds while the simulated biometric callback is pending, then approve it. No system biometric prompt is claimed. Bring the native fictional account card into view and hold for 8 seconds after the fresh bank login succeeds; assert registration alone never grants access and the Activity remains open.

Fixtures:

- `ShowcaseVerificationChapterTest.combinedQuestionSmsAutofillWaitsForExplicitVerify` — SMS autofill required.
- `ShowcaseVerificationChapterTest.registrationReturnsToLoginBeforeExplicitSavedAccess`.

## accounts

Read each account's available balance and currency, control balance privacy, and find account actions.

Entry: Authenticated live account catalogue under standalone fictional transport; quiet login completes before the first capture event.

### accounts-01 — Orient

Begin after quiet fictional bank login at the current live account catalogue. Hold 5 seconds on the account heading, Transfer and Pay above the list, and the first account's masked number and available DOP balance. Keep the compact token notice as supplied by the app; no setup detour.

### accounts-02 — Privacy

Use toolbar balance privacy (live-balance-privacy). Hold hidden amounts 5 seconds, then reveal and hold 5 seconds. The separately masked account number stays masked throughout; privacy changes presentation without a bank request.

### accounts-03 — Separate currencies

Swipe up the real catalogue to the fictional USD account; continue real swipes until its direct History button is fully visible. Hold its own name, masked number, US$ balance, USD label and History button 6 seconds. Swipe down to the DOP account and hold its separate RD$ balance/DOP label 6 seconds. Each direction includes a recorded swipe even if the target was already visible. Current live UI uses currency-labelled cards, not currency tabs or a combined balance.

### accounts-04 — Scroll and details

Keep swipe direction and 3.5-second navigation pauses visible. Open the DOP account card; hold its name, available balance, DOP currency and separately masked number 8 seconds. Explicitly reveal the fictional full number for 5 seconds, then mask it again. Swipe as needed until History is fully visible; hold Transfer, Pay and History actions 8 seconds. Do not open History or submit an operation: detail entry alone must fetch no transaction history.

Fixtures:

- `ShowcaseAccountsChapterTest.accountsOverviewPrivacyCurrenciesAndDetails`.

## history

Find activity in the loaded account history and share only the filtered rows, with the CSV scope clear.

Entry: Already in the feature; login excluded from exported footage.

### history-01 — Read/search/filter

Begin at authenticated fictional accounts; setup/login stays outside scene-start. Use the direct History action on the account card. Read the partial list count (2 loaded of 5) for 8 seconds; it is not complete account history. Reveal the fictional account number, pause 4 seconds, then mask it again. Search compra; hold the one visible result count for 4 seconds. Select incoming: read zero matches and disabled Export for 8 seconds. Select outgoing, swipe to the matching purchase and hold 8 seconds. Back returns to account details; reopen History, showing the retained query/direction/count for 8 seconds without a second history request.

### history-02 — Export

A second fake-transport scene starts already in loaded current live history, not the offline demo. Hold loaded/total counts for 8 seconds. Select outgoing so only the fictional purchase is visible, then hide balances and swipe to its masked amount for 8 seconds. Return to Export visible movements; the account number remains masked. Open the real Android Sharesheet and hold 8 seconds, then dismiss with system Back and hold retained history/filter/count for 8 seconds. The emitted CSV contains only that one loaded outgoing row, with original account number, DOP currency and signed -25.75 amount despite screen privacy. Export makes no extra history read. No recipient is chosen and no external delivery, official statement, or complete-history claim is made.

Fixtures:

- `ShowcaseHistoryChapterTest.loadedHistorySearchDirectionAndRetainedFilters`.
- `ShowcaseHistoryChapterTest.exportOnlyVisibleLoadedRowsToAndroidSharesheet`.

## statements

Browse available statements, read a PDF, and explicitly share or save chosen periods.

Entry: Authenticated fictional account prepared off-screen; both scenarios begin inside its statements catalogue.

### statements-01 — Catalogue

Begin inside the authenticated account's statement catalogue. Hold privacy/retention guidance for 8 seconds, then show the unavailable period and its disabled checkbox/open action for 6 seconds. Use native swipes when needed. Opening the catalogue and selecting rows must not download a PDF; only opening an available period does.

### statements-02 — PDF

Open the available fictional PDF; hold page 1 for 8 seconds, move to page 2, wait for its rendered page indicator, and zoom with 5-second action holds. Keep Save PDF and Share visible as separate explicit actions. Tap Share and hold the unchanged preview for 8 seconds: the Android chooser request is intercepted and its original PDF bytes/read grant are asserted; no chooser or receiving app is shown. Back closes the temporary preview and returns to the catalogue.

### statements-03 — Save selection

In the second scenario, hold selection/retention help for 6 seconds, show the disabled unavailable period, then select all available periods and hold Save selected (2) for 6 seconds. Tap Save selected; inject a canceled folder callback and show that selection remains with no download. Retry, hold 5 seconds before the synthetic folder callback, then hold the app's saved 2 of 2 result for 8 seconds with selection cleared. Folder picker UI is not shown; destination writes are in memory with exact original PDF bytes and descriptive filenames asserted. Explain that real provider-saved copies persist independently of preview cleanup.

Fixtures:

- `ShowcaseStatementsChapterTest.cataloguePreviewPagesZoomAndExplicitShare`.
- `ShowcaseStatementsChapterTest.selectedPeriodsCancelThenSaveExactPdfsAfterFolderCallback`.

## transfers

Choose the exact recipient, review the total debit, and explicitly authorize the transfer.

Entry: Already in the feature; login excluded from exported footage.

### transfers-01 — Own accounts, SMS assisted

Begin in the authenticated account-scoped native transfer form; fixture login stays outside footage. Read the fixed payer; its source picker is hidden. Choose the own fictional reserve account from the unified destination list and enter 10.00 DOP. Hold the review parties/amount, then swipe to read electronic tax, commission and total debit for about 8 seconds. Reveal the complete consequence naming total debit, payer and recipient; hold it fully readable for 10 seconds. The review’s single Send action is explicit money consent. Assert no submission before tapping Send to reach bank authorization. Show the empty masked SMS field and disabled Verify; inject the actual current Android OTP autofill callback, hold the filled field about 5.5 seconds, assert no answer was sent, then explicitly Verify. Return to the receipt heading/reference and hold about 8 seconds. This is a fictional transport response, not proof of settlement or a native one-message consent dialog.

### transfers-02 — Same bank, SMS assisted

Begin in the authenticated account-scoped native transfer form; fixture login stays outside footage. Read the fixed payer; its source picker is hidden. Choose the saved fictional Santa Cruz recipient from the unified destination list and enter 10.00 DOP. Hold the review parties/amount, then swipe to read electronic tax, commission and total debit for about 8 seconds. Reveal the complete consequence naming total debit, payer and recipient; hold it fully readable for 10 seconds. The review’s single Send action is explicit money consent. Assert no submission before tapping Send to reach bank authorization. Show the empty masked SMS field and disabled Verify; inject the actual current Android OTP autofill callback, hold the filled field about 5.5 seconds, assert no answer was sent, then explicitly Verify. Return to the receipt heading/reference and hold about 8 seconds. This is a fictional transport response, not proof of settlement or a native one-message consent dialog.

### transfers-03 — Other bank, SMS assisted

Begin in the authenticated account-scoped native transfer form; fixture login stays outside footage. Read the fixed payer; its source picker is hidden. Choose the saved fictional other-bank recipient from the unified destination list and enter 10.00 DOP. Choose the fake bank-offered ACH network; Send stays disabled until selection. Read its supplied policy. Hold the review parties/amount, then swipe to read electronic tax, commission and total debit for about 8 seconds. Reveal the complete consequence naming total debit, payer and recipient; hold it fully readable for 10 seconds. The review’s single Send action is explicit money consent. Assert no submission before tapping Send to reach bank authorization. Show the empty masked SMS field and disabled Verify; inject the actual current Android OTP autofill callback, hold the filled field about 5.5 seconds, assert no answer was sent, then explicitly Verify. Return to the receipt heading/reference and hold about 8 seconds. This is a fictional transport response, not proof of settlement or a native one-message consent dialog.

### transfers-04 — Search the exact recipient

Begin already authenticated in the general native transfer form with its source picker visible. Open the unified destination picker and type “maria 0003 RD”. Hold the unique accented María Ficticia result, supplied bank, masked account suffix and currency for about 8 seconds. Choose that exact result and hold the selected recipient for about 8 seconds. Assert no extra context read, quote, SMS delivery or transfer submission; this search-only scene leaves funding and amount unset.

Fixtures:

- `ShowcaseTransfersChapterTest.ownAccountsSms` — SMS autofill required.
- `ShowcaseTransfersChapterTest.sameBankSms` — SMS autofill required.
- `ShowcaseTransfersChapterTest.otherBankSms` — SMS autofill required.
- `ShowcaseTransfersChapterTest.searchExactRecipientWithoutSubmitting`.

## payments

Choose a bank-provided payment amount, review the recipient and total debit, then explicitly authorize and verify.

Entry: Authenticated payment form with a fixed fictional source account; direct fake-client login completes before scene-start.

### payments-01 — Service payment with autofill

Begin in the authenticated account-scoped payment form; login stays outside footage and the source account is fixed. Switch to Services, choose Agua ficticia and read its separate masked contract number. Hold the fake bank's cutoff-balance choice for 8 seconds, tap it to fill DOP 100.00 without quoting or sending, then tap Pay to request the quote. Read recipient/source for 8 seconds and tax, commission and DOP 101.70 total debit for 8 seconds. The single Send payment action on review grants money consent. Show the empty SMS field, inject the current Android OTP autofill callback, hold the masked filled field, then explicitly Verify. Hold the fictional bank reference for 8 seconds and response for 8 seconds. Receipt records a fake bank response; it does not prove settlement. No manual SMS entry or Android consent-dialog claim.

### payments-02 — Credit-card payment with autofill

Begin in the authenticated account-scoped payment form; login stays outside footage and the source account is fixed. Choose Tarjeta ficticia with its four-digit mask. Scroll to the fake bank's DOP 150.00 total balance option and hold it for 8 seconds. Return to the DOP 15.00 minimum choice and hold it for 8 seconds, then tap it to fill the amount without quoting or sending. Tap Pay for the quote. Read recipient/source for 8 seconds and tax, commission and DOP 16.70 total debit for 8 seconds. Authorize with the single Send payment action on review. Show empty SMS, inject the actual current OTP autofill callback and hold the masked filled field; autofill leaves Verify explicit. Verify once, hold the fictional reference for 8 seconds and response for 8 seconds. No separate money dialog, manual bank code, claimed Android SMS consent UI or settlement claim.

Fixtures:

- `ShowcasePaymentsChapterTest.servicePaymentBalanceReviewSmsAndExplicitVerify` — SMS autofill required.
- `ShowcasePaymentsChapterTest.creditCardMinimumReviewSmsAndExplicitVerify` — SMS autofill required.

## beneficiaries

Review recipient identity before validating, saving or deleting a saved destination.

Entry: Already in the feature after fake-client authentication; login excluded from exported footage.

### beneficiaries-01 — Code review

Begin at the native scanner's manual fallback after an injected scanner cancellation; no camera capture is claimed. Paste one fictional other-bank USD recipient payload in one action. Bring the decoded account and holder fully into view, then hold their review for 8 seconds before explicit Continue to beneficiaries. Show the current other-bank form with matching bank and USD preselected, preserved leading-zero account and holder, and still-required account/document fields. Hold the unvalidated draft for 8 seconds. No validation, save or transfer request occurs.

### beneficiaries-02 — Deletion with SMS

Begin at the authenticated fictional bank's native beneficiary list. Select Rosa Ficticia's listed destination, hold its deletion review for 8 seconds, then read and accept the separate deletion confirmation. Show the empty SMS code with Verify disabled, inject the actual current Android autofill callback, and hold the filled field for 5.5 seconds. Autofill sends nothing: tap Verify explicitly. Bring the native fictional bank acknowledgment fully into view and hold for 8 seconds; no money movement, transfer continuation or invented refreshed-list success is shown. This callback is not an Android one-message consent dialog.

### beneficiaries-03 — Validate, review and save

Begin in the authenticated native same-bank beneficiary form. Enter a fictional account preserving leading zeros. Open Additional details and enter an optional alias. Tap Validate; bring the reviewed account and alias fully into view and hold for 8 seconds, then bring the returned fictional bank identity fully into view and hold for 8 seconds before Save. One explicit Save submits the staged registration directly, with no second confirmation dialog. Bring the actual native acknowledgment fully into view and hold for 8 seconds and show Continue transfer as a separate available action without tapping it. Registration does not send money or automatically add a guessed list row.

Fixtures:

- `ShowcaseBeneficiariesChapterTest.pastedRecipientNeedsReviewAndOnlyPrefillsOtherBankDraft`.
- `ShowcaseBeneficiariesChapterTest.deletionReviewsIdentityThenSmsAutofillWaitsForVerify` — SMS autofill required.
- `ShowcaseBeneficiariesChapterTest.validatedRecipientReviewSavesOnceWithoutSecondDialog`.

## cards

Read card details safely, copy a supplied number explicitly, and find official help for unavailable card services.

Entry: Authenticated account catalogue with a linked fictional card preview; login excluded from exported footage.

### cards-01 — Masked details, explicit copy and official help

Begin at authenticated accounts with the fictional linked debit-card preview visible; login stays outside the exported scene. Open the preview and read the bank-supplied status and four-digit mask for 8 seconds before scrolling. Bring the supplied holder name fully into view and read it for 8 seconds. Show details, then explicitly copy the supplied card identifier and full number as separate actions. The number stays masked on screen and in accessibility text throughout; copying does not reveal a PAN. Hold the masked number after copying for 8 seconds. Hide details and verify the app-owned clipboard is cleared. Scroll to Manage card; hold the actual unavailable-services page for 12 seconds. Read its no-request explanation and official-channel/loss-report choices for 8 seconds without opening an external channel. Return to masked details with toolbar Back. No history, payment, activation, blocking, loss/theft or travel request is sent.

Fixtures:

- `ShowcaseCardsChapterTest.maskedDetailsCopyAndUnavailableServices`.

## token

Activate Token BSC after reading its contract and receiving bank approval; manage its status and revocation in Settings.

Entry: Authenticated fictional accounts for activation/Settings; authenticated native contract for SMS. Login excluded from exported footage.

### token-01 — Contract and proof

Begin at authenticated fictional accounts, then tap Set up Token BSC. The bank contract loads directly. Hold fictional original terms 10 seconds; show real swipes to the contract end and the now-enabled Agree and activate action. Hold the combined contract/encrypted-storage consent 10 seconds, then agree explicitly. The identity-page launch is intercepted by a fixture: no browser page or identity capture is shown. Hold pending proof 8 seconds, check once while the fictional bank still reports pending. Hold the bank-provided pending reason and paused-check explanation 8 seconds, then explicitly simulate bank approval and check again. Hold Activated and Done 8 seconds. Done returns to accounts, where token setup/help is now hidden. Generated token codes remain internal.

### token-02 — Active status and revocation

Use a separate authenticated fixture with an already active token. Show home without token setup prompts, then open the toolbar menu and Settings. Hold active status and Revoke 8 seconds; no code viewer or biometric code unlock exists. Open revocation confirmation and hold 8 seconds, cancel once to preserve the token, then reopen and confirm explicitly. Hold the distinct bank-confirmed Revoked completion and Done 8 seconds. Done returns to inactive status in Settings, without opening another contract.

### token-03 — SMS enrollment step

Begin directly in the native token feature after hidden fake-bank authentication. Read and reach the end of the fictional contract, hold contract and storage consent, then agree. This separate fixture returns a direct SMS enrollment challenge. Show empty code and disabled Verify for 3 seconds. Inject the actual Android autofill callback, hold the masked filled field 5.5 seconds, and prove enrollment has not replayed. Keyboard autofill is not a native Android consent dialog and does not submit. Tap Verify explicitly; hold the resulting pending identity-proof state 8 seconds. This scenario does not finish activation or display a generated token code.

Fixtures:

- `ShowcaseTokenChapterTest.contractEndAndBankProofPrecedeActivatedCompletion`.
- `ShowcaseTokenChapterTest.settingsStatusAndExplicitRevocationShowRevokedCompletion`.
- `ShowcaseTokenChapterTest.enrollmentKeyboardSmsAutofillWaitsForExplicitVerifyAndProof` — SMS autofill required.

## qr

Create a clear payment request and review scanned details before continuing.

Entry: Already in the feature; login excluded from exported footage.

### qr-01 — Create and save

Begin on native My QR with fictional DOP account details. Hold account mode 3.5 seconds; choose Request payment. Show Share/Save/Print disabled until purpose and amount are valid. Enter Servicio ficticio and 123.45; hide keyboard; hold entered details 8 seconds. Swipe to the completed QR and hold 8 seconds. Use Save; document cancellation/destination callbacks are injected and must be labeled simulated, with no Android picker footage claimed. Show canceled selection leaves Save enabled, retry, write the real PNG to a disposable destination, and hold native saved feedback 8 seconds. Return to Account details; hold 8 seconds and verify request fields are excluded. No bank operation.

### qr-02 — Scanner review

Begin on native recipient review after a synthetic scanner callback, with no real camera claim. Read fictional account/holder, purpose Servicio ficticio, exact USD amount 123.45 and retained USD currency; hold purpose/amount 8 seconds, use visible swipes for lower content. Before explicit Continue to beneficiaries, assert no beneficiary reads/validation/save or money request. Continue once; hold actual native prefilled beneficiary draft 8 seconds, then show Validate recipient remains a separate untapped action. Only fictional catalogue reads occur. Request amount never becomes an authorized payment.

### qr-03 — Print

Begin on native My QR account-details card. Open the actual Android print preview with the print icon, wait for print spooler, and hold 8 seconds. Return with system Back and hold enabled QR actions 3.5 seconds. No physical printing, selected printer or delivered document is claimed.

Fixtures:

- `ShowcaseQrChapterTest.createRequestAndSaveAfterCanceledDestination`.
- `ShowcaseQrChapterTest.scannedPaymentNeedsExplicitContinuationToBeneficiaryDraft`.
- `ShowcaseQrChapterTest.accountQrOpensNativePrintPreviewThenReturns`.

## settings

Choose SMS assistance and delivery, read privacy and help, and acknowledge a checked uncertain operation without resending it.

Entry: Authenticated fictional banking accounts; credential setup stays outside scene-start and exported footage.

### settings-01 — SMS assistance and delivery

From authenticated accounts, open toolbar menu → Settings. Show language and Token BSC status as actual Settings content. Scroll to and read the app’s one-message SMS guidance for 10 seconds; this is guidance, not Android approval. Turn assistance off and hold 6 seconds, then on and hold 8 seconds. Choose Ask and Email with 6-second holds, restore SMS and read delivery guidance for 8 seconds. Preferences apply only when eligible: login and token activation still default to bank-offered SMS; other verification uses eligible remembered choices. No code is requested or typed. Restore assistance enabled and SMS before cleanup.

### settings-02 — Privacy, help and logout choice

Use current banking toolbar Settings, not the offline demo More menu. Show Settings for 5 seconds, open privacy and read 10 seconds, scroll and hold 6 seconds. Return to accounts. Open Help from the toolbar, expand the fictional bank FAQ answer and hold 8 seconds. Open logout confirmation, read consequences for 8 seconds, choose Continue here and hold retained accounts 5 seconds. This scene demonstrates canceling logout; it does not claim logout completed or bank-profile editing. No login screen appears.

### settings-03 — Review an uncertain operation

Begin after quiet fixture login with a synthetic pre-existing uncertain-operation marker. Hold actual warning 10 seconds; acknowledgement must be absent before history loads. Open the fictional source account’s history, read its loaded movement for 10 seconds. Open reconciliation, read both warnings and unchecked acknowledgement for 10 seconds while Confirm is disabled. Check only after reviewing with the bank, then confirm explicitly. Hold actual review-recorded feedback 8 seconds. This records the owner’s review and allows a new operation; it does not retry, cancel, reverse or prove settlement of the old operation. No financial submission occurs.

Fixtures:

- `ShowcaseSettingsChapterTest.deliveryPreferenceReturnsToSms`.
- `ShowcaseSettingsChapterTest.privacyFaqAndLogoutConfirmation`.
- `ShowcaseSettingsChapterTest.loadedHistoryAndExplicitReconciliation`.
