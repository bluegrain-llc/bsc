# Transfers and Payments

## Summary

Prepare, review and explicitly authorize supported own/saved-recipient transfers,
credit-card payments and registered-service payments using actual bank choices,
balances and quotes. Preserve uncertain outcomes without automatic resubmission.

## Behavior

Supported contexts are own accounts, same-bank recipients, other-bank recipients,
credit cards and services. Server-returned raw payer/payee records remain the
authoritative inputs. Reconstructed or stale selections cannot reach preflight.
Both card and service payments require a fresh balance lookup. Service payments
use its bank-resolved contract, account type and currency with the selected
service's company ID. When a registered biller omits identity fields from its
balance response, only explicit bank-supplied `payeeNumber`/`contractNumber`,
account type and currency from the same selected service may fill missing fields.
The registration ID never substitutes for a contract; returned balance identity
wins, and unresolved contracts still block quoting. Card payments retain the number/type/currency of the
bank-offered card context instead of replacing them with balance metadata.
Reward points are not monetary funding accounts.

Bank-calculated electronic tax may contain fractional minor units. Validate it
as a finite, nonnegative decimal within the existing monetary range and preserve
its exact JSON value through review and explicit submission, without rounding or
inventing a tax. Principal amounts still require exact integer minor units.
Missing required costs, malformed/negative/out-of-range tax and altered principal
amounts continue to block submission.

Each bank-provided payment balance is an amount-choice button showing its label,
exact amount and currency. Tapping one fills the amount field without requesting
a quote or submitting payment. Disabled bank options, nonpositive amounts and
amounts that cannot be represented exactly in minor units remain disabled. The
Pay button requests a quote for review; final confirmation remains separate.

Opening Pay or Transfer from an account fixes that account as the payer and hides
the source picker, including when changing transfer kind or switching between
cards and services. Resolve its complete account number and currency to exactly
one current bank-offered payer; equivalent zero-padded identifiers and currency
aliases do not require selection again. Missing, ambiguous or reward funding
blocks quoting instead of selecting another account. General entry without an
account and card-detail payments retain their funding selection. The review
still shows the exact bank payer before any submission. Demo account actions
also hide the source picker and never replace a missing selected account.

Origin/destination pickers support tapping or typing across names, aliases,
account digits, currency and bank with case/accent-insensitive all-term matching.
Own choices show short type, masked digits, currency and available money respecting
privacy. Recipients show holder, bank when supplied, masked digits and currency.
Identical slash-separated recipient names are displayed once, retaining distinct
names and the original bank record. A small add-beneficiary icon beside the live
transfer destination opens the new-beneficiary form. Returning refreshes bank
choices and retains the entered transfer amount and memo without submitting funds.
Editing clears identity until a result is chosen; pending preselection cannot
overwrite an active search.

Own/same-bank/other-bank contexts preload after accounts load, sharing pending
reads with an opened picker. Preloading/form entry shows no loading modal; opening
a pending picker shows it only while waiting. Failures remain quiet until explicit
retry. Account refresh or exit from beneficiary management invalidates contexts;
logout cancels them. Preload only reads, never validates, sends a code or writes.

Amounts use exact integer hundredths, dot/comma decimals, no thousands separators
and at most two fractional digits. The destination currency remains visible even
with empty input. The optional memo is trimmed; when supplied it has 3–100
characters and no control characters. Preflight must return valid amounts/costs.
A review may still await network selection or charges; submission requires the
commission and electronic tax to be known. Missing fees are not zero.
An omitted, null or empty `networks` field means no network selection is offered;
non-array network metadata remains invalid. A null network field never supplies
missing fees or changes the selected recipient, amount or currency. Malformed
quote diagnostics may identify a fixed schema field or preparation phase, while
keeping the `INVALID_RESPONSE` classification and never exposing bank values.
Cross-currency operations require an actual bank quote and source debit;
the demo rejects them. Choosing a network updates its actual fee and invalidates
earlier review identity.

Review shows the selected source/recipient, amount, currency, costs and consequences.
Only explicit real-money confirmation submits the reviewed envelope. Bank
challenges and contracts resume that exact pending request under
[bank-authorization](bank-authorization.md). Successful results use actual bank
evidence and preserves the bank's reported status/reference; receipt display does
not establish final settlement. Rejection preserves bank code/meaning.
Malformed final receipts, post-send
timeouts/server failures, cancellation or logout may leave the result unknown.

Before monetary submission, persist an opaque money marker. Storage failure prevents
the write. Unknown outcomes block further money submissions across service/process
recreation until the owner checks actual bank history/status and explicitly
acknowledges reconciliation. This neither repeats nor cancels the old transaction.
For money operations, acknowledgment records the owner's check; the app does not
automatically prove that the prior operation settled or was canceled.
The live acknowledgment action is available only after an account's history has
loaded and requires a checked confirmation that the owner has verified the status
with the bank. Loading history alone never clears the marker.
Cleanup failure preserves received bank evidence while retaining the block.

## Entry Points

- [LivePayments.kt](../app/src/main/java/com/santacruz/modern/network/LivePayments.kt)
- [SubmissionGuard.kt](../app/src/main/java/com/santacruz/modern/network/SubmissionGuard.kt)
- [LiveTransferOptionsCache.kt](../app/src/main/java/com/santacruz/modern/network/LiveTransferOptionsCache.kt)
- [LiveTransferScreen.kt](../app/src/main/java/com/santacruz/modern/ui/LiveTransferScreen.kt)
- [AccountPicker.kt](../app/src/main/java/com/santacruz/modern/ui/AccountPicker.kt)
- [AmountField.kt](../app/src/main/java/com/santacruz/modern/ui/AmountField.kt)
- [Preflight and execute evidence](../research/API.md)

## Subfeatures

### Selection and quote identity

Options, balances, quotes and pending challenges belong to the current context and
session. Refresh, cancellation and new selection invalidate old identities. A late
preflight response cannot restore a canceled review.

### Independent write protection

The money marker contains no account, amount or bank token. Beneficiary/card
reconciliation cannot clear it. A definitively unsent request differs from a
possibly accepted submission; never downgrade uncertainty to retryable failure.

## Invariants

- UI entry, picker opening, preloading and language changes never submit funds.
- Bank responses cannot silently change the reviewed recipient or principal.
- No guessed exchange rate, fee, receipt or local demo fallback enters live flows.
- Automatic current-step authorization retains original confirmation and uncertainty.
- Scheduled, international/SIP, Express and other research-only flows are outside
  this native contract unless separately implemented and specified.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Validate exact amount parsing before any banking request.

#### Test cases

- Decimal separators retain cents and invalid/overflow amounts fail: app/src/test/java/com/santacruz/modern/data/MoneyTest.kt:parsesDecimalSeparatorsWithoutLosingMinorUnits,rejectsZeroNegativeAmbiguousAndOverpreciseAmounts,rejectsOverflowAndAcceptsLongMaximumExactly

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Verify raw selections, balances, quotes, exact submission and durable uncertainty.

#### Test cases

- Context/balance inputs remain bank-owned and forged selections fail before network: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:loadsExactBankContextsWithoutInventingRecipients,paymentBalanceIsRequiredAndContextRefreshInvalidatesOldBalance,rejectsUnloadedOrReconstructedBankSelectionsBeforeNetworkCalls
- Card and service balance lookups retain their distinct destination contracts: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:cardBalanceQueriesContextIdentifierAndPaymentRetainsContextRecipient,serviceBalanceFlattensOriginalSectionsAndUsesBankResolvedTargetAndCompany,malformedServiceBalanceReportsOnlySchemaFieldAndNeverStartsPayment,registeredServiceUsesExplicitContextContractWhenBalanceOmitsIdentity,balanceContractAliasesTakePriorityOverRegisteredMetadata,resolvedBalanceIdentityWinsOverRegisteredContextMetadata
- Quotes retain exact amounts and require real fees/source FX debit: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:preflightDoesNotRoundLongMaximumThroughDouble,missingFeesRejectQuoteRatherThanDefaultingToZero,crossCurrencyRequiresAndPreservesActualBankExchangeQuote,crossCurrencyQuoteWithoutBankDebitNeverInheritsDestinationAmount
- Null network choices retain bank costs and malformed quote diagnostics contain only fixed fields: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:serviceQuoteAcceptsAbsentNullAndEmptyNetworkChoicesWithoutChangingBankAmounts,nullNetworksNeverSubstituteForUnreportedCosts,malformedQuoteDiagnosticsIdentifyOnlyTheFieldAndNeverStartPayment,quoteShapeDiagnosticsDistinguishResponseRootEnvelopeAndDataWithoutBankValues,invalidPreparationInputsAndTransportShapesHaveSeparateDiagnostics
- Explicit submission preserves review and malformed receipts stay unknown: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:explicitSubmitUsesReviewedEnvelopeAndReturnsActualReceiptAndCode,bankCannotChangeReviewedRecipientNumberOrSameCurrencyPrincipal,malformedFinalReceiptIsUnknownRatherThanFabricatedSuccessOrRetry
- Durable guards prevent retries across recreation/storage failure: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:submitTimeoutLatchesUnknownWithoutRetryUntilExplicitReconciliation,durableGuardRetainsUnknownAcrossServiceRecreation,guardStorageFailurePreventsAnyMonetaryNetworkCall,guardCleanupFailureRetainsAcknowledgedBankReceiptAndBlocksFurtherSubmission
- Canceled quote/submit responses cannot restore review or erase uncertainty: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:cancellationWhileQuoteRequestRunsCannotRestoreReview,cancellationWhileSubmitRunsConservativelyLatchesUnknown
- Picker reads share preloads and session clearing rejects late results: app/src/test/java/com/santacruz/modern/network/LiveTransferOptionsCacheTest.kt:preloadStartsAllTransferKindsAndPickerJoinsPendingRequest,preloadFailureIsQuietAndExplicitRetryCanLoadAgain,clearingCancelsPendingReadsAndCannotRestorePreviousSessionData
- Memo length and control-character boundaries fail before preflight network activity: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:memoBoundariesRejectBeforeAnyPreflightRequestAndPreserveValidText

- Bank electronic-tax precision is preserved without relaxing principal precision or invalid-tax rejection: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:serviceQuoteRetainsFractionalElectronicTaxThroughExplicitSubmission,electronicTaxStillRejectsNegativeMalformedAndOutOfRangeValues,fractionalElectronicTaxNeverRelaxesPrincipalMinorUnitPrecision

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Verify bank choice labels, search and missing-balance handling.

#### Test cases

- Own/recipient summaries preserve masked identity/currency and accent-insensitive search: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:ownAccountShowsShortTypeMaskedDigitsCurrencyAndAvailableMoney,beneficiaryUsesNameBankCurrencyAndMaskedNumberWithAccentInsensitiveSearch,missingOrMalformedBalanceNeverInventsMoney
- Repeated recipient display names collapse without changing bank records or distinct names: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:repeatedRecipientNameIsCollapsedOnlyForDisplay

- Full account/currency matching never uses a suffix, ambiguous payer or reward funding: app/src/test/java/com/santacruz/modern/ui/AccountSourceTest.kt:matchesFullAccountAndCurrencyInsteadOfFirstPayerOrSuffix,bankFormattingDoesNotRequireReselectingTheAccount,missingAmbiguousOrRewardFundingNeverSelectsAnotherAccount


### android-instrumentation (Compose flows and Android platform integration)

#### Description

Exercise selection identity, review/confirmation, visible currency and independent markers.

#### Test cases

- Account-scoped form entry hides the payer picker, preserves it across transfer/payment kinds and blocks unavailable funding: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:accountEntryKeepsSamePayerAcrossOwnSameBankAndOtherBankTransfers,accountEntryKeepsSamePayerForCardAndServicePayments,unavailableAccountBlocksQuoteAndNeverFallsBackToOtherPayer,generalEntryStillOffersSourceSelection
- Adding a beneficiary opens its form, returns with the transfer amount intact and never submits money: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:addBeneficiaryOpensFormAndReturnsToTransferWithoutSubmittingMoney
- Typing invalidates selected identity and pending preselection cannot overwrite search: app/src/androidTest/java/com/santacruz/modern/AccountPickerScreenTest.kt:typingClearsSelectionAndOnlyChoosingAResultRestoresIt,pendingInitialSelectionCannotOverrideAnActiveSearch
- Destination currency follows transfers and resolved payment targets: app/src/androidTest/java/com/santacruz/modern/AmountCurrencyScreenTest.kt:ownTransferUsesRecipientCurrencyAndUpdatesOnSelection,cardPaymentShowsCardCurrencyInsteadOfFundingCurrency,servicePaymentUsesCurrencyResolvedByBillBalance,emptyAmountKeepsCurrencyVisibleAtLargeFontSize
- Reviewed operations require explicit verification after system SMS autofill: app/src/androidTest/java/com/santacruz/modern/AutomaticOperationCodeTest.kt:transferRetainsExplicitReviewThenFillsSmsAndWaitsForVerify,paymentRetainsExplicitReviewThenFillsSmsAndWaitsForVerify
- Administrative reconciliation and recreation cannot remove money protection: app/src/androidTest/java/com/santacruz/modern/ExportAndGuardTest.kt:moneyMarkerSurvivesIndependentAdministrativeReconciliationAndRecreation
- Money reconciliation requires loaded history and explicit checked owner confirmation: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:moneyReconciliationNeedsLoadedHistoryAndFreshCheckedConfirmation,failedHistoryReadCannotEnableMoneyReconciliation

- Payment balance buttons fill exact amounts, preserve the selected payer and never submit on selection: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:cardBalanceButtonsFillExactAmountsWithoutSubmitting,serviceBalanceButtonsFillExactAmountsWithoutSubmitting,unavailableOrInvalidBalanceChoicesStayDisabled,paymentBalanceChoicesFitEveryLanguageAtNormalAndLargeText

## Test Generation Notes

Use fake request logs to prove ordering and zero writes before confirmation. Cover
empty catalogues, identical suffixes, stale quotes, network changes, exact available
balance, negative fees, multi-currency quotes and logout at each suspension point.
Owner-account execution and settlement require separate validation.
