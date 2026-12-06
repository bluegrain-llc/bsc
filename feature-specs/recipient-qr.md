# Recipient QR and Payment Requests

## Summary

Share readable account details or a payment request, and scan compatible recipient
codes into an explicitly reviewed beneficiary draft. Codes never authorize writes.

## Behavior

Read-only scanned holder and service/purpose previews use readable separated label parts. Editable text, encoded QR identity/request fields and explicit shared/exported QR data keep their original contents.

Home account details have a QR-code icon alongside number reveal/copy. It opens
an account-only sharing sheet for the exact selected account and currency. The
readable QR card and every export include the bank, unchanged bank-authored account
label when present, currency and full account number, with holder only when
explicitly supplied. Missing holder/type are not inferred; balances and activity
are excluded. Account-only Home
sharing has no payment-request mode or scanner. Closing retains Home selection,
expansion and scroll. The demo's separate My QR/request-payment screen retains
its explicit version-2 request mode and optional holder editing.

All QR views use the shared icon-only document row: Share, Print, Download, Open,
with localized accessible names and tooltips. All four operate on the same QR
card snapshot including readable account/request details. Share uses Android
sharing; Print opens Android printing; Download uses the file picker to save a
persistent PNG; Open grants a read-only temporary PNG to an external image
viewer. Missing viewers or other local failures show explicit retryable feedback.
Actions are disabled for invalid data or while a save snapshot is pending. Cancel
writes nothing. Account-details sharing preserves the strict version-1
`santacruz-modern-recipient` payload. Demo Request payment uses version 2, adding
a nonblank service/purpose up to 100 characters and an exact positive integer
amount in hundredths of the account currency. Mode switching excludes request
fields from account-details exports. No action submits banking operations.

Scanning is available only after the action is known: inside Transfer's
recipient choice or inside the Add beneficiary form. Scanner cancellation,
failure and Back restore the invoking draft, including funding, amount, memo or
beneficiary inputs. Transfer scans return a uniquely matching existing same-bank
payee from actual bank choices, or enter explicit beneficiary validation and
registration before continuing the original transfer. Other-bank identity must
be resolved through bank-provided beneficiary options; QR text cannot establish
bank identity. Add beneficiary scans prefill that same form, without validation,
saving or redirecting to transfer. QR amount/purpose stays informational; scanning
does not overwrite entered transfer amounts or authorize funds.

Codes include Dominican recipient bank kind/name, account number as a string,
currency, optional holder and demo/live identity. Preserve leading zeros. Reject
unknown fields/versions, invalid amounts/text, unsupported countries/currencies,
credential fields/URL inputs and demo/live mismatches. Encoded input is limited
to 2,048 characters; account numbers retain 6–34 digits, and holder/bank fields
allow at most 100 characters without control characters. Numeric account barcodes can provide
only account digits; bank and currency require explicit selection. International
and unknown third-party/bill formats stay unsupported.

Entering scanning opens the on-device Google Play Services scanner once. Cancel,
missing services/module download failure or timeout retains manual entry and
retry; Scan another code immediately reopens the scanner. Leaving cancels it and
discards late results. The scanner module may need a first-use download.

A decoded result first shows account/request details and requires explicit
continuation to its invoking Transfer or Add beneficiary flow under
[beneficiaries](beneficiaries.md). Requests retain their currency
and show purpose/amount; untrusted QR content never automatically fills/submits a
transfer or validates/registers a recipient. Bank validation, registration review
and subsequent transfer selection/review/authorization remain separate.

Saving and printing are explicit. Saved PNGs remain in the selected location until
the owner deletes them; print destinations are controlled by Android. The save
picker retains the card selected when it opened, even if the form changes. Its Activity-scoped in-memory snapshot and always-mounted result handler survive Activity recreation and closure of the private banking screen, without retaining bank authentication. Cancellation discards the snapshot. A missing snapshot or failed write reports an error and attempts deletion of the newly created destination.
Sharing is explicit and creates a temporary private PNG export with read-only
FileProvider grant and one-day cleanup. No password, OTP, token seed or session
belongs in QR data, image or accompanying text.

## Entry Points

- [RecipientQrSaving.kt](../app/src/main/java/com/santacruz/modern/ui/RecipientQrSaving.kt)

- [PaymentRecipientCode.kt](../app/src/main/java/com/santacruz/modern/data/PaymentRecipientCode.kt)
- [RecipientCodes.kt](../app/src/main/java/com/santacruz/modern/ui/RecipientCodes.kt)
- [LiveBeneficiariesScreen.kt](../app/src/main/java/com/santacruz/modern/ui/LiveBeneficiariesScreen.kt)
- [QR/payment-request design](../DESIGN.md)

## Subfeatures

### Versioned requests

Version 2 makes the purpose and amount mandatory together. Older decoders must
reject unknown versions instead of dropping payment information. Wire values stay
stable across language changes; display formatting remains localized.

### Manual fallback

Manual account/code input remains usable after scanner cancellation/failure.
Choosing bank/currency for a plain barcode is not evidence of bank validation.

## Invariants

- Recipient data is untrusted input until explicit review and bank validation.
- QR purpose/amount is informational; it never authorizes automatic payment.
- Account-details sharing cannot accidentally retain payment fields.
- Live and fictional recipient payloads cannot cross modes.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Verify strict round trips, compatibility, input rejection and standard-reader decoding.

#### Test cases

- Account and routing/currency data preserve leading zeros and mode boundaries: app/src/test/java/com/santacruz/modern/data/PaymentRecipientCodeTest.kt:roundTripRetainsSameBankAccountLeadingZerosAndCurrency,otherBankKeepsRoutingSeparate,plainBarcodeDoesNotInventBankOrCurrency,demoAndRealCodesCannotCrossModes
- Unknown versions/fields, secrets, international and malformed codes are rejected: app/src/test/java/com/santacruz/modern/data/PaymentRecipientCodeTest.kt:numericJsonAccountsAndUnknownVersionsAreRejected,loginSecretsUnknownFieldsAndUrlsAreRejected,unsupportedCountryCannotFallBackToDomesticRouting,malformedOversizedAndShortCodesAreRejected
- Requests retain exact purpose/hundredths and reject invalid request shapes: app/src/test/java/com/santacruz/modern/data/PaymentRecipientCodeTest.kt:paymentRequestRoundTripPreservesServiceAndExactHundredths,paymentRequestRejectsUnknownFieldsInvalidMoneyAndMissingPurpose,qrCanBeDecodedByStandardReaderAndPreservesRecipientPayload

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Code parsing/sharing/scanning never calls the bank. Subsequent beneficiary and
transfer requests belong to their respective contracts.

#### Status

Not covered

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Strict wire encoding is domain coverage; image/Compose presentation requires Android.

#### Status

Not covered

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Exercise fake scanner callbacks, reviewed continuation and readable shared content.
The native scanner smoke test separately requires the Play Services module.

#### Test cases

- Pending QR exports survive screen disposal and Activity recreation: app/src/androidTest/java/com/santacruz/modern/RecipientShareScreenTest.kt:pendingSaveCompletesAfterTheBankingScreenIsDisposed,requestedQrSnapshotSurvivesActivityRecreation
- Scan results remain drafts until review and plain barcodes need bank/currency: app/src/androidTest/java/com/santacruz/modern/RecipientScanScreenTest.kt:cameraResultOnlyBecomesRecipientAfterExplicitReviewAction,paymentRequestShowsAmountAndPurposeBeforeExplicitRecipientReview,plainBarcodeRequiresBankAndCurrencyBeforeProceeding
- Scanner starts once, retries directly and ignores results after leaving: app/src/androidTest/java/com/santacruz/modern/RecipientScanScreenTest.kt:automaticScannerLaunchRunsOnceAndKeepsManualFallback,scanAnotherCodeStartsCameraWithoutAnotherEntryTap,leavingCancelsScannerAndIgnoresLateCameraResult
- Shared request image/text agree and account-details mode excludes request fields: app/src/androidTest/java/com/santacruz/modern/RecipientShareScreenTest.kt:paymentModeEncodesServiceAndExactAmountAndAccountModeClearsRequest,sharedPaymentImageAndTextContainTheSameRequest,optionalHolderUpdatesReadableQrWithoutChangingAccountOrCurrency
- Saving preserves the selected payment request; cancel/error allows retry, and print opens Android preview: app/src/androidTest/java/com/santacruz/modern/RecipientShareScreenTest.kt:savePreservesSelectedRequestAndCancelAllowsRetry,failedSaveReportsErrorAndAllowsRetry,printOpensAndroidPrintPreview
- All seven languages retain accessible export actions at normal and 150% text size: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:qrPaymentRequestRetainsServiceAndAmountAcrossLanguages
- QR/share actions remain prominent at normal and large text sizes: app/src/androidTest/java/com/santacruz/modern/RecipientShareScreenTest.kt:qrIsFirstContentAndShareActionIsVisible,qrStaysAboveAccountDetailsWithLargeText
- Live account QR sharing keeps bank/currency and empty request labels readable inside the account-only sheet: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:liveQrShareKeepsAccountAndRequestLabelsReadable

- Contextual scanning retains its invoking draft without writes: app/src/androidTest/java/com/santacruz/modern/TransferBeneficiaryRoundTripTest.kt:transferScanSelectsOnlyExistingBankRecipientAndRetainsDraftWithoutQuoting,cancellingTransferScannerRestoresSourceAmountAndMemo,addBeneficiaryScanPrefillsTheSameFormWithoutValidationOrSaving

- Four QR document actions and external PNG identity: app/src/androidTest/java/com/santacruz/modern/RecipientShareScreenTest.kt:accountOnlyQrOpensTheSameReadablePngAndKeepsTheFourDocumentActions


## Test Generation Notes

Cover longest purpose/holder, Unicode/control characters, zero/overflow/overprecise
amounts, mismatched currencies, repeated scanner callbacks and locale changes
during request entry. Assert zero bank requests before explicit continuation and
do not automatically reuse a requested amount in a money form.
