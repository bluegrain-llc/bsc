# Accounts and History

## Summary

Read bank-owned products and explicitly requested account activity, keeping DOP
and USD separate and providing deliberate disclosure, search and CSV export.

## Behavior

After trusted login, accounts load from the actual account response using available
balances. Failures are visible and never seed demo data. Accounts become usable
independently of optional background card reads. Refresh invalidates dependent
transfer contexts and statement selections; logout clears private memory.

The home screen omits the former “Your accounts” heading. Refresh is in the top
bar; accounts precede the Services section, and Recipients/Beneficiaries is last.

Tapping an account opens details/actions. History is fetched only after its explicit
history action; Back returns to details. Search over loaded title/reference/detail
and incoming/outgoing filters operate locally without additional bank calls. Show
visible and loaded counts and the bank-reported total where more records exist;
do not present a partial loaded list as complete history.

Balance privacy masks account/card summaries, history amounts and picker balances.
Entered/reviewed transaction amounts remain readable for authorization. Account
numbers are masked separately; reveal/hide and copy
are explicit actions. Live account details and history use a compact row with
eye and copy icon buttons, localized accessibility labels and 48 dp touch targets.
Copy marks account text sensitive on supported Android
versions. Neither setting redacts the original contents of explicitly shared
CSV/PDF documents.

CSV export includes only the current account's loaded, filtered rows. Preserve signed
minor units, explicit currency, stable machine-readable dates/columns and original
bank text. Quote embedded separators/newlines and neutralize spreadsheet formulas
in untrusted text while keeping signed amounts numeric. Exporting never fetches
additional transactions. Android Sharesheet receives a temporary read-only URI to
the private export cache; exports older than one day are removed on launch/export.

Public FAQ uses its public response without submitting personal login. Unknown bank
prose stays bank-authored; display conversion follows
[language-and-accessibility](language-and-accessibility.md).

## Entry Points

- [MobileBankClient.kt](../app/src/main/java/com/santacruz/modern/network/MobileBankClient.kt)
- [LiveBankScreen.kt](../app/src/main/java/com/santacruz/modern/ui/LiveBankScreen.kt)
- [LiveAccountTools.kt](../app/src/main/java/com/santacruz/modern/ui/LiveAccountTools.kt)
- [StatementExport.kt](../app/src/main/java/com/santacruz/modern/data/StatementExport.kt)
- [Export provider paths](../app/src/main/res/xml/export_paths.xml)
- [Account/history protocol evidence](../research/API.md)

## Subfeatures

### Account actions and preselection

Transfer/payment actions may preselect only a unique matching bank-offered payer;
summary account DTOs are not authoritative payment selections. Statements require
a supported owned product; see [statements](statements.md). QR actions follow
[recipient-qr](recipient-qr.md).

### Privacy and exports

Privacy is a presentation choice, not bank-data deletion or document redaction.
The FileProvider exposes only explicit exports, never preview files, preferences,
credentials or token vaults. Explicit export is the retention exception to
memory-only live account/history data.

## Invariants

- Never sum unlike currencies or turn missing/malformed values into invented money.
- Bank history, names, references and currency identities are preserved.
- Filtering, language changes, disclosure and sharing do not submit banking writes.
- Late account/history responses cannot restore a closed session.
- CSV export cannot mix another account's rows or imply a complete statement.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Verify exact monetary and CSV representations independently of Android sharing.

#### Test cases

- Formatting preserves large exact minor-unit values: app/src/test/java/com/santacruz/modern/data/MoneyTest.kt:formatsCurrencyAndLongWithoutFloatingPointRounding
- CSV preserves signed values/text and rejects unrelated-account rows: app/src/test/java/com/santacruz/modern/data/StatementExportTest.kt:exportPreservesSignedCentsCurrencyAccountAndQuotedDescriptions,exportRejectsAnotherAccountsMovementsInsteadOfMixingCurrencies
- Untrusted descriptions cannot become formulas: app/src/test/java/com/santacruz/modern/data/StatementExportTest.kt:untrustedTextCannotBecomeSpreadsheetFormulaButDebitRemainsNumeric

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Verify actual account envelopes, read failures and public FAQ separation.

#### Test cases

- Accounts use available money and retain separate currencies without fallback fixtures: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:actualAccountArrayUsesAvailableBalanceAndSeparateCurrency,failedAccountReadNeverSeedsDemo,expiredSessionBlocksFurtherAccountReads
- Public FAQ consumes its own response without private authentication fallback: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:faqConsumesRawObjectWithoutAuthenticationFallback

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Account summaries used by pickers must avoid ambiguous or fabricated balances.

#### Test cases

- Summary balance supplements a choice only on unique full-number/currency match: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:summaryBalanceRequiresUniqueFullNumberCurrencyAndAvailableAmount,missingOrMalformedBalanceNeverInventsMoney

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Exercise account actions, explicit history loading, local filters and export isolation.

#### Test cases

- Account details defer history until requested and filters make no extra bank calls: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions,loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls
- Public FAQ and failed reads do not initiate personal login or show demo balances: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:publicFaqDoesNotSubmitPersonalLogin,failedLiveReadShowsBankErrorWithoutDemoBalances
- FileProvider exposes only explicit export files: app/src/androidTest/java/com/santacruz/modern/ExportAndGuardTest.kt:exportProviderReadsOnlyExplicitExportCacheAndRejectsOtherPrivateFiles
- Stale CSV/PNG/PDF export cleanup preserves fresh files and never touches provider-saved documents: app/src/androidTest/java/com/santacruz/modern/ExportAndGuardTest.kt:staleExportsAreRemovedWhileFreshFilesAndSavedDocumentsSurvive,cleanupPreservesDocumentsSavedThroughAndroidsDownloadProvider

## Test Generation Notes

Use synthetic accounts with equal suffixes, differing currencies and large balances.
Cover partial history, no matches, zero values, diacritics and quoted/formula-like
descriptions. Verify copied numbers and share grants through emulator APIs without
real recipient apps or bank data. Keep PDF statement behavior in its own spec.
