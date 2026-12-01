# Demo and Persistence

## Summary

Provide an isolated offline distribution preview and development/QA demonstration
with fictional local data,
exact atomic financial mutations and deterministic recovery/reset. It is separate
from normal live-bank launch and never sends bank requests.

## Behavior

Debug exposes the demo through a non-exported QA activity without a launcher
entry. The separately signed `demo` distribution has a localized Demo launcher
label, its own `.demo` package and no Internet permission. A stored demo session cannot redirect normal MainActivity launch.
Demo screens show a persistent test-mode label; reviews, receipts and shared
outputs state that no real money moved. Only the demo accepts the published test
authorization code `123456`.

Demo receipts show a formatted PDF preview, reachable from every historical
transaction. Stored operation receipts retain their richer recipient/fee/memo details;
seeded entries and incoming credits use the recorded signed transaction data and never
invent missing fees or payees. Print opens Android print preview for the same PDF. Save PDF uses Android’s file picker; Share PDF sends the same PDF as an
attachment with temporary read access. Both retain the explicit fictional/no-real-money
notice, amount, fee, original reference and user memo. Canceling the picker writes
nothing. Local PDF/export failures do not change the ledger. Preview pagination and zoom
support long content. Saved copies persist at the chosen provider; shared copies use the
existing one-day private export cache.

Seed deterministic fictional accounts, history, beneficiaries, bills, card and
profile. Own/saved-recipient transfers and card/service payments validate source,
target, positive minor-unit amount, available balance and same currency before
commit. Own-account transfers debit/credit symmetric journal entries; bill/card
payments reduce outstanding amounts without overpayment. Review alone changes
nothing; explicit test authorization commits.

Repository mutations are synchronized. Separate demo Activities reload the latest
persisted ledger under a shared mutation lock before writing, so an older screen
cannot erase another Activity’s committed operation. Clearing a payment recipient
disables the total-balance shortcut until another result is chosen. Deleting the
just-added beneficiary also removes its transfer shortcut. Balances, journal, receipts and bill/card
state persist as one atomic update. A repeated operation ID returns its original
receipt, including across restart, concurrency or command-type reuse; it cannot
debit twice. Persistence failure leaves prior memory/storage state and the retry
identity intact. Overflow and invalid state fail visibly.

Beneficiary add/delete and profile edits validate and persist locally; deleting a
recipient does not erase historical receipts. A successful add keeps transfer
continuation for the trimmed persisted account number. Profile fields remain
editable during saving; completion confirms only the submitted edit revision,
so later unsaved edits never display a saved confirmation. Normal demo logout
retains fictional state. Confirmed reset restores deterministic fixtures. Corrupt serialization or
semantically inconsistent stored state is reported, never silently overwritten
with new fixtures; explicit reset is the recovery action.

## Entry Points

- [BankRepository.kt](../app/src/main/java/com/santacruz/modern/data/BankRepository.kt)
- [Models.kt](../app/src/main/java/com/santacruz/modern/data/Models.kt)
- [Money.kt](../app/src/main/java/com/santacruz/modern/data/Money.kt)
- [Persistence.kt](../app/src/main/java/com/santacruz/modern/data/Persistence.kt)
- [DemoFixtures.kt](../app/src/main/java/com/santacruz/modern/data/DemoFixtures.kt)
- [AppViewModel.kt](../app/src/main/java/com/santacruz/modern/AppViewModel.kt)
- [Operations.kt](../app/src/main/java/com/santacruz/modern/ui/Operations.kt)
- [ReceiptPdf.kt](../app/src/main/java/com/santacruz/modern/ui/ReceiptPdf.kt)
- [BankingApp.kt](../app/src/main/java/com/santacruz/modern/ui/BankingApp.kt)
- [People.kt](../app/src/main/java/com/santacruz/modern/ui/People.kt)
- [Demo distribution activity](../app/src/demo/java/com/santacruz/modern/DemoActivity.kt)
- [Demo QA activity](../app/src/debug/java/com/santacruz/modern/DemoActivity.kt)
- [Debug manifest](../app/src/debug/AndroidManifest.xml)

## Subfeatures

### Exact local domain

Represent money as signed integer minor units. Reject cross-currency operations
until an explicit exchange contract exists; live quote handling does not authorize
a locally invented demo conversion.

### Fictional presentation

Demo-specific translation maps fixture descriptions only at display. Persisted
records and CSV values remain stable; live bank text never uses that mapping.

### Offline distribution preview

The non-debuggable `demo` build uses `com.santacruz.modern.demo`, a localized
Demo launcher label and the existing fictional BankingApp after explicit terms
acceptance. Its manifest omits MainActivity and Internet permission, and its
assets contain no bank integration configuration. Official-channel browser
handoffs remain explicit external actions. The experimental `live` sideload
variant uses the normal package and separate private signing/configuration;
Play release and debug never inherit its shared configuration. The packaging
checks and capture/build procedure are documented in DISTRIBUTION.md.

## Invariants

- Demo entry, authorization, storage and receipts cannot affect real accounts.
- Failed validation or persistence cannot partially mutate financial state.
- An operation ID never deducts twice.
- Corruption never silently replaces user-modified fictional state.
- Demo exports and recipient codes retain explicit fictional-mode identity.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Verify deterministic data, atomic mutations, idempotency, rollback and corruption handling.

#### Test cases

- Fixtures seed deterministically and own transfers update balances/journal/receipt atomically: app/src/test/java/com/santacruz/modern/data/BankRepositoryTest.kt:seedsDeterministicFictionalStateAndPersistsImmediately,fixtureHistoryMatchesExplicitFictionalOpeningBalances,ownTransferUpdatesTwoBalancesSymmetricJournalAndReceiptAtomically
- Operation identity prevents duplicate debits across restart/concurrency/command types: app/src/test/java/com/santacruz/modern/data/BankRepositoryTest.kt:repeatedOperationReturnsOriginalReceiptEvenAcrossRestart,reusedIdAcrossCommandTypesStillNeverDeductsTwice,concurrentRetriesCommitExactlyOnce
- Validation rejects invalid/cross-currency/overflow writes and overpayment: app/src/test/java/com/santacruz/modern/data/BankRepositoryTest.kt:rejectsNonpositiveInsufficientSameAccountAndAmbiguousDestinations,rejectsCrossCurrencyOwnBeneficiaryBillAndCardOperations,destinationBalanceOverflowRejectsEntireTransfer,overpayingBillOrCardDoesNotChangeState
- Payments update outstanding balances and beneficiaries/profile survive restart: app/src/test/java/com/santacruz/modern/data/BankRepositoryTest.kt:partialAndFullBillPaymentsTrackRemainingBalanceAndPaidState,cardPaymentsReduceOutstandingAndRemainingMinimumWithoutGoingNegative,beneficiaryAddDeletePersistsAndExistingReceiptSurvivesDeletion,profileValidationAndRestartRetainTrimmedDetails
- Failed persistence rolls back and corruption cannot silently reseed: app/src/test/java/com/santacruz/modern/data/BankRepositoryTest.kt:failedTransferPreservesMemoryStorageAndRetryId,failureRollsBackPaymentsBeneficiariesProfileAndReset,corruptSerializationNeverSilentlySeedsOrOverwritesStoredValue,semanticCorruptionRejectsNegativeDuplicateAndDanglingRecords
- Reset restores deterministic fictional state: app/src/test/java/com/santacruz/modern/data/BankRepositoryTest.kt:resetReturnsOriginalFixturesAndPersistsDeterministically
- CSV exports cannot be mistaken for bank-origin data: app/src/test/java/com/santacruz/modern/data/StatementExportTest.kt:demoExportCannotBeMistakenForBankData

### bank-api (bank protocol and service state machines with fake transports)

#### Description

The demo has no bank transport. Live no-fallback guarantees belong to session and
accounts specs, not a simulated API for demo operations.

#### Status

Not covered

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Shared locale helpers belong to language-and-accessibility; demo interaction and
disclaimers require compiled Android resources and Compose flows.

#### Status

Not covered

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Verify explicit test authorization, persistence and entry-mode isolation on an emulator.

#### Test cases

- Multiple Activity ViewModels preserve committed transfers, cleared payment choices disable amount shortcuts, and deleted recipients lose continuation: app/src/androidTest/java/com/santacruz/modern/ScanRegressionTest.kt:staleDemoViewModelCannotOverwriteAnotherActivitysTransfer,clearingDemoPayeeDisablesTotalBalanceUntilAChoiceIsMade,deletingTheNewDemoBeneficiaryRemovesItsTransferShortcut
- Trimmed beneficiary numbers retain exact transfer continuation, and an earlier profile save cannot confirm edits made while persistence was pending: app/src/androidTest/java/com/santacruz/modern/ScanRegressionTest.kt:whitespaceAroundSavedDemoAccountRetainsExactTransferContinuation,earlierProfileSaveCannotConfirmEditsMadeWhilePersistenceWasPending
- Demo transfers require correct authorization and persist exactly once across restart: app/src/androidTest/java/com/santacruz/modern/BankingFlowTest.kt:transferRequiresCorrectAuthorizationAndPersistsOnceAcrossActivityRestart
- Payment review/invalid amounts do not debit: app/src/androidTest/java/com/santacruz/modern/BankingFlowTest.kt:servicePaymentReviewDoesNotDebitUntilConfirmed,invalidAmountKeepsFormAndBalanceIntact
- Normal accepted launch ignores stored demo entry: app/src/androidTest/java/com/santacruz/modern/FirstUseNoticeTest.kt:acceptedLaunchIgnoresPersistedDemoSessionAndShowsRealLogin

- Demo PDF receipt preserves its no-real-money warning when saved/shared, and the export controls fit all languages and text sizes: app/src/androidTest/java/com/santacruz/modern/ReceiptPdfTest.kt:saveAndShareUseTheSamePdfAttachmentAndCancelWritesNothing
- Receipt preview and save/share controls fit all seven languages at normal and enlarged text size: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:receiptPdfFitsEveryLanguageAtNormalAndLargeText

## Test Generation Notes

Use MemoryPersistence/failure injection for rollback, corrupted references and
concurrent duplicates. Cover explicit reset from startup failure and receipt
sharing disclaimers. Keep the QA activity non-exported and never inject the demo
authorization code into live protocol tests as an accepted bank credential.
