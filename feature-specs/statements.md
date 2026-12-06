# Statements

## Summary

Explicitly browse bank-offered statement periods, download original PDFs, preview
them privately and share or save selected documents through Android.

## Behavior

The document viewer uses the shared icon-only row in this order: Share, Print, Download, Open. All four controls use the same icons, localized accessible names and tooltips as receipts, with at least 48 dp targets on one line. Share and Open export the original bank bytes with temporary read-only grants; Print passes those original bytes to Android printing; Download retains explicit document saving. None performs a fresh bank read or changes the PDF. Session/selection validation applies before dispatch and during print writes; cancellation or viewer/print failure does not submit or change a bank operation.

A compact forest task bar identifies the statement screen. Account metadata and
refresh/selection controls lead the catalogue; each offered period has a PDF icon,
date range, availability and independent selection. Privacy information and the
existing bulk-save controls follow the periods. This explanation is informational,
not a consent gate; all session validation and explicit download/save actions remain.

The selected-account header uses readable separated name parts and a separate masked number/currency. Original account identifiers, statement selection, downloaded PDF contents, explicit copies and exports are unchanged.

Only owned bank-confirmed SAVINGS, CHECKING and CREDITCARD products have supported
catalogues. A card may open statements only through its verified product
relationship. An explicit statement action loads periods; there is no catalogue
or PDF prefetch. Use the corresponding deposit/credit catalogue and original
download endpoint. Only bank-exportable, non-post-cutoff periods may download.
Never invent periods, arbitrary dates or account identity from masked card digits.

Each selected period belongs to the exact account/catalogue/session. Refresh,
account reload and session closure invalidate old selections. Date-only fields
retain the bank calendar day; timestamps resolve in America/Santo_Domingo before
date serialization. Downloads retain bank-only signed HTTPS transport, reject
redirects and bound PDF bytes to 16 MiB. HTML/JSON errors, renewed challenges,
truncation and oversized bodies cannot become PDFs. Late/canceled reads cannot
create a preview or write to a destination. Recognized session failures from
catalogues, PDF downloads, save/share validation or preview checks close the
parent banking session, remove private preview files and cached accounts/history,
and show the actual session feedback. Durable money uncertainty remains guarded;
Back cannot restore private data after closure.

The native viewer renders one page at a time off the UI thread with bounded
bitmaps, previous/next controls and zoom; backgrounding hides the image. Protected
PDFs and documents over 200 pages remain available for explicit external sharing
without a fabricated preview or a request for the banking password. Malformed
documents fail visibly. Close/navigation/logout removes private preview files;
launch removes orphan previews after interruption.

Sharing copies original bytes into the private export cache and grants temporary
read access. Filenames identify account suffix and period-ending English month,
such as `statement-1234-2026-Sep.pdf`, with unique backing files. Preview files are
outside FileProvider; export cleanup removes files older than one day.

Single Save PDF requests ACTION_CREATE_DOCUMENT; selected-period saving requests
one ACTION_OPEN_DOCUMENT_TREE folder. Canceling either picker performs no downloads. Batch
downloads run sequentially with one PDF held at a time, using bank-offered periods
and original bytes. Saving a current preview reuses its bytes. No broad storage
permission or persistent folder grant is taken. Recheck session/selection before
downloads and destination writes; pending picker results cannot outlive the session.

A save completes after the provider closes successfully and the session/selection
validation still passes. Completed saves are counted and removed from selection
even if cancellation occurs during provider close or before returning to the UI. Completed saves remain in the
chosen provider and survive app logout/cache cleanup. Failure/cancel stops further work, reports
completed/requested counts, preserves completed copies and attempts removal only
of the current incomplete newly created file, including cancellation before IO dispatch after a blocking provider has created its URI. Uncompleted periods remain selected;
refresh clears selection. Copies may synchronize through the selected provider.
App terms explain persistence and that PDFs retain full bank data regardless of
balance masking.

## Entry Points

- [BankStatements.kt](../app/src/main/java/com/santacruz/modern/network/BankStatements.kt)
- [MobileBankClient.kt](../app/src/main/java/com/santacruz/modern/network/MobileBankClient.kt)
- [LiveStatementsScreen.kt](../app/src/main/java/com/santacruz/modern/ui/LiveStatementsScreen.kt)
- [DocumentActions.kt](../app/src/main/java/com/santacruz/modern/ui/DocumentActions.kt)
- [ReceiptPrinting.kt](../app/src/main/java/com/santacruz/modern/ui/ReceiptPrinting.kt)
- [StatementPdf.kt](../app/src/main/java/com/santacruz/modern/ui/StatementPdf.kt)
- [StatementSaving.kt](../app/src/main/java/com/santacruz/modern/ui/StatementSaving.kt)
- [Statement protocol evidence](../research/API.md)

## Subfeatures

### Catalogue ownership

Use current bank identities and dates throughout. Unsupported/unavailable exports
stay disabled. Opening a list or checking rows never downloads content.

### Retention boundaries

Private previews, temporary share files and provider-saved copies have distinct
lifetimes. Cleanup cannot revoke or remove copies owned by another provider/app.

## Invariants

- Statements are reads; selection or export never sends monetary instructions.
- Save/share preserves original PDF bytes and explicit full-data disclosure.
- No session/selection invalidation can be bypassed by a late picker callback.
- Batch cancellation never removes previously completed documents.
- Synthetic PDF tests do not prove current owner-account document availability.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

CSV encoding belongs to accounts-and-history; PDF bytes and bank period ownership
are checked through bank services and Android platform integration.

#### Status

Not covered

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Verify exact catalogues/dates, owned selections, bounded binary responses and cancellation.

#### Test cases

- PDF reads use owned account and actual dates while credit catalogues retain product identity: app/src/test/java/com/santacruz/modern/network/BankStatementsTest.kt:exactBankDatesAndOwnedAccountReachSignedPdfReadOnlyAfterExplicitDownload,creditStatementsUseCreditDateCatalogueWithoutGuessingACardNumber,unownedUnsupportedAndForgedPeriodsNeverReachTheDownloadEndpoint
- Non-exportable/stale periods are rejected and dates preserve bank calendar semantics: app/src/test/java/com/santacruz/modern/network/BankStatementsTest.kt:nonExportableAndPostCutoffPeriodsCannotBeDownloaded,refreshingPeriodsOrAccountsInvalidatesOldSelection,malformedDatesAndDuplicatePeriodsAreRejectedAndTimestampsUseBankTimeZone
- Binary errors and late/canceled responses never become previews: app/src/test/java/com/santacruz/modern/network/BankStatementsTest.kt:htmlJsonRedirectsOversizedAndTruncatedResponsesNeverBecomePdf,logoutAndSessionExpiryRejectLateBinaryResponsesAndEraseReturnedBytes,canceledBinaryReadCannotReturnAPreview
- Export filenames use account suffix and period-ending English month: app/src/test/java/com/santacruz/modern/network/BankStatementsTest.kt:downloadedFilenameUsesLastFourDigitsAndEnglishPeriodEndMonth

### presentation-unit (locale, formatting and presentation helpers)

#### Description

PDF rendering/pickers require Android; no independent statement JVM presentation
helper contract is currently exposed.

#### Status

Not covered

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Use synthetic PDFs and fake bank responses for preview/share/save and interruption.
The real folder-picker test is opt-in (`statementStorageSmoke=true`) and requires
an emulator harness to choose a disposable folder in the system document picker;
the other save tests inject picker results and destinations.

#### Test cases

- Cancellation before IO dispatch cleans the provider-created destination: app/src/androidTest/java/com/santacruz/modern/ScanRegressionTest.kt:cancellationBeforeIoDispatchDeletesTheNewStatementDestination
- Catalogue HTTP 401, PDF HTTP 403 and preview session validation close the parent, clean previews and preserve money uncertainty: app/src/androidTest/java/com/santacruz/modern/StatementsScreenTest.kt:unauthorizedStatementCatalogueClosesParentAndKeepsMoneyUncertainty,forbiddenStatementDownloadClosesParentWithoutReturningToCachedAccounts,previewSessionValidationClosesParentAndDeletesPrivateFiles
- Listing defers downloads; viewing, sharing and external Open preserve original bytes and read-only grants: app/src/androidTest/java/com/santacruz/modern/StatementsScreenTest.kt:listDoesNotDownloadUntilSelectedAndViewerPagesAndSharesOriginalPdf,accountEntryLoadsStatementsOnlyWhenOpened,logoutClosesPreviewWithoutReissuingTheDownload
- Private/protected/damaged preview behavior remains explicit; print bytes equal the original and are unavailable after close: app/src/androidTest/java/com/santacruz/modern/StatementPdfTest.kt:previewIsPrivateAndOnlyExplicitExportPreservesOriginalBankBytes,damagedPdfDoesNotLeaveAPreviewFile,passwordProtectedPdfIsRetainedForExplicitExport
- Batch saving waits for folder choice, preserves bytes/names and retains partial results: app/src/androidTest/java/com/santacruz/modern/StatementSavingScreenTest.kt:bulkSelectionDoesNotDownloadUntilFolderChosenAndKeepsExactBytesAndNames,canceledFolderPickerDoesNotDownloadAndRefreshClearsChecks,partialFailureRetainsCompletedFilesAndRemainingSelection
- Cancel removes only incomplete output and expired single-picker results cannot write: app/src/androidTest/java/com/santacruz/modern/StatementSavingScreenTest.kt:cancelStopsTheBatchAndRemovesItsIncompleteFile,individualSaveUsesPreviewWithoutRedownloadingAndExpiredPickerCannotWrite
- Android provider receives exact bytes through the actual folder-picker integration: app/src/androidTest/java/com/santacruz/modern/StatementSavingScreenTest.kt:realFolderPickerSavesExactPdfBytesThroughAndroidProvider

- Cancellation after a provider write but before Main completion dispatch still counts it, removes its selection and retains the file: app/src/androidTest/java/com/santacruz/modern/ScanRegressionTest.kt:cancellationAfterStatementWriteStillRecordsCompletionAndKeepsTheFile

- Cancellation during successful provider close retains/counts the PDF, while expired post-close session validation removes it without counting: app/src/androidTest/java/com/santacruz/modern/ScanRegressionTest.kt:cancellationDuringSuccessfulProviderCloseKeepsAndCountsTheStatement,expiredSessionAfterProviderCloseDeletesTheStatementWithoutCountingIt

- Saving a checked period individually clears only its checkbox; a later batch downloads only the remaining selected period: app/src/androidTest/java/com/santacruz/modern/StatementSavingScreenTest.kt:individualSaveRemovesOnlyItsPreviouslyCheckedPeriodBeforeABulkSave

## Test Generation Notes

Cover maximum response/page boundaries, duplicate dates, timezone midnight,
provider create/write/delete failures, provider-synchronized copies, process death
with preview files and logout between batch periods. Keep original bytes in
fixtures; never use a real statement or download against an owner's account.
