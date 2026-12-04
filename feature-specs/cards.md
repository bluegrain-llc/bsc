# Cards

## Summary

Display successfully discovered masked debit/credit cards beside verified account
relationships, support exact card-payment selection, useful read-only details and an explicit
unavailable-services explanation for unimplemented administration.

## Behavior

Linked-account names and statement actions use the same readable account-label formatting as account lists and payment selectors. Card funding choices show known available funds through unique full account-number/currency matching, including equivalent leading zeros and currency aliases; privacy, card-number bounds and exact bank-owned funding identity remain unchanged.

Optional catalogue/detail reads run independently in the background.
Their delays/failures show no loading modal, error, retry banner, placeholder or
empty card panel. Accounts remain usable. Only successful catalogue records with
masked details appear; product-only summaries do not create previews and missing
fields stay absent. Account refresh restarts background reads; logout/Back reject
late private updates. Opening unavailable administration never sends a bank request.

Bank identifiers establish card/account relationships and deduplication. Names,
currency and masked digits never establish identity. Linked cards appear on account
previews/details; unconfirmed relationships stay in a compact other-cards group.
Card previews and additional-card actions have separate accessible 48 dp tap
targets, returning to their actual entry screen. Keep currencies separate and
credit-product debt labels accurate. History requires an explicit tap. Initial
history entry and explicit currency changes use the same read/retry behavior:
a failed read shows bank-provided message/code inline when available, otherwise
localized read feedback, with explicit Retry,
without a modal acknowledgment, empty-success result or automatic reread. Toolbar
Refresh reloads the currently displayed card history using its selected account
and currency, replacing stale rows without reloading account summaries. Retry
repeats the requested card/currency read only; no payment or administration write
is implied. Session-required failures retain prominent session closure.

Every loaded card-history transaction opens a [history receipt](accounts-and-history.md#behavior)
for its selected account/currency, including incoming transactions and entries without
references. Back restores the card history. Preview, print, save and share are local,
preserve bank text and validate the original session for exports.

Payments resolve the exact bank card destination and only uniquely matching eligible
deposit funding choices. Similar digits and reward-point products cannot select a
payee/payer. Reopening options invalidates positional selection and refreshes
balances. After manual funding selection, toolbar and system Back from review
restore that payer and entered amount while invalidating the old quote. Fresh
preflight uses the uniquely matched current bank row; known identity constraints
survive missing intermediate metadata and reject later conflicts. Linked card statements open only for a verified owned supported product
under [statements](statements.md).

Card administration is unavailable in the live UI. Manage card opens an informative
placeholder without calling eligibility, control, activation, blocking, loss/theft,
travel or contract-write endpoints. It states no request was sent and provides
explicit official-channel links, including urgent loss/theft guidance. Protocol
implementations and standalone fake fixtures retained below are historical engineering
coverage; they do not establish a supported live feature.

Read-only details include bank-reported status, linked products, currency balances,
due dates and holder name when present. Exact bank card identifiers can be revealed
and copied separately from a full card number. Card numbers always display only
their last four digits; PAN-shaped identifiers stay masked too. Shared account
and destination pickers enforce that limit for explicit card contexts,
bank-reported card types and verified linked credit products, including an
overlong bank mask. Generated deposit picker masks keep six-digit suffixes; raw bank
identities remain intact for selection and submission. Review also remasks an
unbounded server-quoted destination mask to four card digits, including an
unnamed fallback label, while preserving name/alias precedence and the actual
reviewed request. A full card number
can be copied only if explicitly supplied by the bank; masked digits, product IDs and account
numbers never reconstruct a PAN. Missing data stays unavailable. Copy marks sensitive
content and clears this app’s card clipboard when hiding/leaving, with best-effort one-minute cleanup while the process lives. No CVV
or wallet enrollment is offered.

## Entry Points

- [LiveCards.kt](../app/src/main/java/com/santacruz/modern/network/LiveCards.kt)
- [LiveCardAdministration.kt](../app/src/main/java/com/santacruz/modern/network/LiveCardAdministration.kt)
- [Native card operations](../app/src/main/java/com/santacruz/modern/network/LiveCardOperations.kt)
- [Native card operation screen](../app/src/main/java/com/santacruz/modern/ui/LiveCardOperationsScreen.kt)
- [LiveCardsUi.kt](../app/src/main/java/com/santacruz/modern/ui/LiveCardsUi.kt)
- [Parent card-history reads and retry](../app/src/main/java/com/santacruz/modern/ui/LiveBankScreen.kt)
- [Shared card/account picker summaries](../app/src/main/java/com/santacruz/modern/ui/AccountPicker.kt)
- [Card request evidence and limits](../research/API-CARDS.md)

## Subfeatures

### Optional read presentation

The current quiet background-read contract overrides earlier visible card-loading
and retry requirements. A lower-level service retry capability does not authorize
adding a retry banner to the UI.

### Unavailable administration

Only read-only discovery and details are exposed. Card-service navigation explains
the implementation limit and routes explicit external actions to official channels.

## Invariants

- Live card management sends no administrative bank requests.
- Full numbers and holder names come only from explicit bank fields.

- Account availability does not depend on optional card catalogue success.
- Masked digits never authorize identity, linkage, payment or document selection.
- A write acknowledgment alone cannot replace verified control read-back.
- Session closure discards private caches while unresolved cards markers persist.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Not covered

#### Status

Not covered

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Verify explicit identity, separate balances, exact payees and guarded control writes.

#### Test cases

- Disclosure separates card identifiers, full numbers and masked data: app/src/test/java/com/santacruz/modern/network/CardDisclosureTest.kt:disclosureKeepsIdentifiersSeparateAndNeverReconstructsMaskedNumbers

- Classic activation/blocking uses exact eligibility and verified read-back: app/src/test/java/com/santacruz/modern/network/LiveCardOperationsTest.kt:activationAndBlockingUseExactCatalogueIdentityAndVerifiedReadBack,eligibilityAndIdentityCannotBeInventedFromMaskedDigits
- Reports and travel preserve distinct scopes and bank country/calendar values: app/src/test/java/com/santacruz/modern/network/LiveCardOperationsTest.kt:lossAndTheftRemainDistinctAcknowledgedReports,travelUsesBankCountryIdentifiersAndCalendarDates
- CAB challenges, contracts and uncertainty preserve the reviewed operation: app/src/test/java/com/santacruz/modern/network/LiveCardOperationsTest.kt:challengePreservesReviewedBodyAndRequiresExplicitAnswer,timeoutMalformedSuccessAndMismatchedReadBackRetainGuard,contractCannotBeSignedBeforeReadingAndPreservesChallenge,logoutDuringSubmittedRequestCannotRestoreStateOrClearUncertainty
- Nested Visa controls and contracts use allowlisted routes and explicit signature: app/src/test/java/com/santacruz/modern/network/LiveCardAdministrationTest.kt:nestedControlsUseAllowlistedReadAndVerifyTheSameChild,nestedServerFunctionCannotBecomeAnArbitraryRequestPath,cardContractRequiresReadAndExplicitSignatureBeforeReplay,failedOptionalNestedReadDoesNotDiscardSuccessfulScalarControls
- Card relationships require bank identity and preserve separate currency balances: app/src/test/java/com/santacruz/modern/network/LiveCardsTest.kt:currencyNamesAndLastDigitsNeverEstablishRelationshipsOrIdentity,confirmedDuplicateIdentitiesMergeButCurrencyBalancesRemainSeparate,cataloguesKeepNamespacesAndDebitCapabilitiesDistinct
- Display excludes incomplete/product-only rows and payment requires exact eligible matches: app/src/test/java/com/santacruz/modern/network/LiveCardsTest.kt:displayCatalogueExcludesProductOnlyAndIncompleteCardRecords,exactPayeeSelectionRejectsSimilarDigitsAndNonDepositFunding
- Usage changes preserve original actions and read back before completion: app/src/test/java/com/santacruz/modern/network/LiveCardAdministrationTest.kt:confirmationUsesOriginalActionsPayloadAndReadBackBeforeSuccess,debitAndUnknownControlsCannotReachCreditWriteEndpoint,totpChallengePreservesCardChangeAndRequiresExplicitTokenAnswer
- Unknown/mismatched writes require fresh reconciliation and cannot restore logged-out state: app/src/test/java/com/santacruz/modern/network/LiveCardAdministrationTest.kt:timeoutFailureMismatchAndRefreshFailurePreserveGuardAndProhibitRetries,reconciliationRequiresFreshReadAndExplicitOwnerAcknowledgment,logoutDuringSubmittedRequestCannotRestorePrivateStateAndKeepsUncertainty

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Keep card picker summaries within the four-digit display limit while preserving
raw bank identities and the separate deposit suffix limit.

#### Test cases

- Explicit card contexts, reported card types and linked credit products cap PAN and overlong bank-mask display at four digits; deposit suffixes retain six: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:explicitCardContextCapsPanAndOverlongBankMaskToFourDigits,reportedCardTypesAndLinkedCardProductsCapSuffixWhileDepositsKeepSix

- Passive card-recipient summaries enforce the same four-digit cap and preserve bank-provided names: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:passiveCardRecipientSummaryCapsExplicitAndBankReportedCardsToFourDigits

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Exercise quiet reads, accessible navigation, privacy and explicit card changes.

#### Test cases

- Explicit card copies remain usable across an app switch while fields hide and explicit hiding clears the app-owned clip: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:cardClipboardSurvivesAnAppSwitchWhileDetailsHideAgain

- Card services explain unavailability without administrative requests, and exact identifiers can be copied: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:cardServicesExplainUnavailabilityWithoutAdministrationRequests

- Loss/theft and travel require complete drafts and explicit review before submission: app/src/androidTest/java/com/santacruz/modern/CardOperationsScreenTest.kt:lossAndTheftRequireSeparateReviewBeforeSubmitting,travelCollectsDestinationsBeforeReviewAndSendsOnlyOnConfirmation
- Native card review remains explicit across seven languages and font sizes: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:nativeCardOperationReviewRetainsConsentAcrossLanguagesAndFontSizes
- Optional failures/delays never block accounts or show placeholders/errors: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:partialCatalogueFailureIsSilentAndOnlySuccessfulCardsAppear,unavailableCardDataShowsNoWidgetsPanelsErrorsOrLoadingIndicator,delayedCatalogueDoesNotBlockAccountsOrShowPlaceholders,detailReadIsSilentAndFailedFieldsNeverAppear
- Previews have independent tap targets and history/privacy remain explicit: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:compactPreviewAndPanelHaveIndependentTapTargetsAndBothBackPaths,creditDetailsRespectPrivacyAndHistoryRequiresExplicitTap,zeroAndLargeTextCompactLayoutsKeepAccessibleTouchTargets
- PAN values stay masked in visible/accessibility text even when opened or copied: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:panIdentifiersStayMaskedWhenCardDetailsAreOpened
- Verified relationships alone open product statements: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:linkedDebitAndCreditCardsOpenStatementsForTheirActualOwnedProducts

- Exact card payment requires manual eligible funding, remasks a plain-PAN quote destination to four displayed digits, and retains the payer/amount on toolbar and system Back without submitting money: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:selectedCreditCardUsesExactPayeeAndRequiresFundingSelection

- Card-detail unknown-result reconciliation requires a fresh checked acknowledgment, retains the guard/source evidence on cancellation or storage failure and clears manual funding only after stored success: app/src/androidTest/java/com/santacruz/modern/TransferReconciliationScreenTest.kt:cardDetailReconciliationClearsManualFundingChoice

- A card recipient hidden by another transfer category has no summary and cannot be quoted; All restores its bounded visible identity and exact bank destination without submission: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:passiveSourceAndFilteredCardRecipientSummariesNeverExposeUnboundedBankMasks

- Initial card-history and currency-change failures retain actual bank message/code inline; only explicit Retry loads history, without payment/admin writes: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:cardHistoryFailuresRetryInlineFromInitialAndCurrencyActionsWithoutWriting

- Card history receipts retain the selected currency/reference and return to loaded history without another read or payment quote: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:cardHistoryReceiptUsesSelectedCurrencyWithoutAdditionalReads

- Toolbar Refresh replaces the visible card history without account-summary reads or writes: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:refreshReloadsTheVisibleCardHistoryWithoutReadingAccountSummaries

## Test Generation Notes

Cover overlapping masked suffixes, unlinked cards, partial catalogue success,
background failure followed by explicit account refresh, read-back disagreement
and logout while a change is in flight. Do not infer control scope from an internal
identifier or treat fake read-back as live bank support.
