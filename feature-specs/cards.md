# Cards

## Summary

Display successfully discovered masked debit/credit cards beside verified account
relationships, support exact card-payment selection and proven Visa usage controls,
and complete bank-eligible card administration with explicit review and authorization.

## Behavior

Optional catalogue/detail/usage-setting reads run independently in the background.
Their delays/failures show no loading modal, error, retry banner, placeholder or
empty card panel. Accounts remain usable. Only successful catalogue records with
masked details appear; product-only summaries do not create previews and missing
fields stay absent. Account refresh restarts background reads; logout/Back reject
late private updates. Explicit administrative changes retain normal visible feedback.

Bank identifiers establish card/account relationships and deduplication. Names,
currency and masked digits never establish identity. Linked cards appear on account
previews/details; unconfirmed relationships stay in a compact other-cards group.
Card previews and additional-card actions have separate accessible 48 dp tap
targets, returning to their actual entry screen. Keep currencies separate and
credit-product debt labels accurate. History requires an explicit tap.

Payments resolve the exact bank card destination and only uniquely matching eligible
deposit funding choices. Similar digits and reward-point products cannot select a
payee/payer. Reopening options invalidates positional selection and refreshes
balances. Linked card statements open only for a verified owned supported product
under [statements](statements.md).

Proven scalar Visa usage controls review the old/new state and consequences, then
require explicit confirmation and any bank-requested authorization. Preserve original action
payloads and supported question/token fields. Successful read-back must verify the
requested state before claiming completion. An independent durable cards guard
blocks retries after timeout, mismatch, failed read-back or unknown outcome until
fresh read and explicit owner acknowledgment. It never clears money protection.

The activation/blocking, loss/theft and travel buttons open native eligibility
selection. Read the corresponding CAB catalogue on entry; require explicit card
selection from that catalogue, never infer identity from masked digits or another
catalogue namespace. Activation/blocking reviews a bank-provided use and requires
fresh read-back of the exact id/number/currency and use state. Usage activation
does not establish first-time issuance activation. Loss and theft send separate
report reasons; travel requires bank-provided countries, valid calendar dates,
contact numbers and a review of all destinations. Report success is labeled bank
acknowledgment, not verified final card status. An uncertain write or contract
signature retains the shared cards guard until fresh reads and owner reconciliation.

Nested Visa controls use only the established getTransactionControlByCard route,
retain parent/global suspension gates and verify the exact changed child on read-back.
SEC-0003 contracts load actual terms and require reading, consent and a successful
bank signature before replaying the original change. Unknown functions, debit
contracts and unavailable identity relationships retain explicit official fallbacks.
Full number/CVV disclosure and wallet enrollment remain outside scope.

## Entry Points

- [LiveCards.kt](../app/src/main/java/com/santacruz/modern/network/LiveCards.kt)
- [LiveCardAdministration.kt](../app/src/main/java/com/santacruz/modern/network/LiveCardAdministration.kt)
- [Native card operations](../app/src/main/java/com/santacruz/modern/network/LiveCardOperations.kt)
- [Native card operation screen](../app/src/main/java/com/santacruz/modern/ui/LiveCardOperationsScreen.kt)
- [LiveCardsUi.kt](../app/src/main/java/com/santacruz/modern/ui/LiveCardsUi.kt)
- [Card request evidence and limits](../research/API-CARDS.md)

## Subfeatures

### Optional read presentation

The current quiet background-read contract overrides earlier visible card-loading
and retry requirements. A lower-level service retry capability does not authorize
adding a retry banner to the UI.

### Verified controls

Only source-proven controls reach their matching write endpoint. Unsupported
mechanisms hand off without replaying or reporting success. Known contracts require actual signature consent.

## Invariants

- Account availability does not depend on optional card catalogue success.
- Masked digits never authorize identity, linkage, payment or document selection.
- A write acknowledgment alone cannot replace verified control read-back.
- Session closure discards private caches while unresolved cards markers persist.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Demo card balances/payment mutations belong to demo-and-persistence. Live card
contracts are bank-response and Android UI behavior.

#### Status

Not covered

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Verify explicit identity, separate balances, exact payees and guarded control writes.

#### Test cases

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

Card composition, independent tap targets and quiet reads require instrumentation;
shared picker helper behavior belongs to transfers-and-payments.

#### Status

Not covered

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Exercise quiet reads, accessible navigation, privacy and explicit card changes.

#### Test cases

- Loss/theft and travel require complete drafts and explicit review before submission: app/src/androidTest/java/com/santacruz/modern/CardOperationsScreenTest.kt:lossAndTheftRequireSeparateReviewBeforeSubmitting,travelCollectsDestinationsBeforeReviewAndSendsOnlyOnConfirmation
- Native card review remains explicit across seven languages and font sizes: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:nativeCardOperationReviewRetainsConsentAcrossLanguagesAndFontSizes
- Optional failures/delays never block accounts or show placeholders/errors: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:partialCatalogueFailureIsSilentAndOnlySuccessfulCardsAppear,unavailableCardDataShowsNoWidgetsPanelsErrorsOrLoadingIndicator,delayedCatalogueDoesNotBlockAccountsOrShowPlaceholders,detailReadIsSilentAndFailedFieldsNeverAppear
- Previews have independent tap targets and history/privacy remain explicit: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:compactPreviewAndPanelHaveIndependentTapTargetsAndBothBackPaths,creditDetailsRespectPrivacyAndHistoryRequiresExplicitTap,zeroAndLargeTextCompactLayoutsKeepAccessibleTouchTargets
- Verified relationships alone open product statements: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:linkedDebitAndCreditCardsOpenStatementsForTheirActualOwnedProducts
- Usage-control review/challenge remains explicit and fallback follows returned controls: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:nativeUsageControlRequiresReviewThenExplicitChallengeAndOneLoadingModal,generalUsageControlHandoffAppearsOnlyWithoutReturnedControls,confirmedCardChangeUsesAutofillButRequiresVerify

## Test Generation Notes

Cover overlapping masked suffixes, unlinked cards, partial catalogue success,
background failure followed by explicit account refresh, read-back disagreement
and logout while a change is in flight. Do not infer control scope from an internal
identifier or treat fake read-back as live bank support.
