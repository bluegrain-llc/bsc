# Beneficiaries

## Summary

Look up, review, register and delete same-bank/other-bank recipients using the
bank's own catalogues and acknowledgments. Recipient validation is distinct from
saving and from sending money.

## Behavior

Management uses its dedicated list/catalogue endpoints and retains raw bank
recipient objects. Same-bank validation explicitly looks up the entered account
and stages a review; it never registers immediately. Where a same-bank card
requires currency selection, the owner selects actual offered currencies before
the source-established batch registration.

Other-bank entry uses bank-returned bank/account-type/currency options and the
packaged source-established document catalogue and format/length rules. Document
types are not presented as a freshly queried bank eligibility list.
Cédula validation uses the intended document and returned name. A passport/manual
identity flow must not claim that the destination account was verified. Explicit
bank rejection, invalid documents, malformed lookup and unsupported currencies
cannot stage a successful registration review.

Scanned recipients can prefill a draft, preserving request details, but never
validate/save automatically. After review, explicit confirmation sends exactly the
staged registration. Display actual acknowledgments, including positional partial
batch results, without inventing an ID or a new list row. Reload bank lists as
needed to establish registered recipients. A subsequent transfer selects a
bank-offered payee and follows [transfers-and-payments](transfers-and-payments.md).

Delete starts from a currently listed raw recipient, reviews its identity and
requires final confirmation. It uses the actual destination number rather than an
invented registration-result ID. Bank questions/tokens/contracts resume the same
validation or reviewed write; validation challenges never register a recipient.

An independent beneficiary guard persists before administrative writes. Timeouts,
server failures, missing batch results and canceled writes remain unknown, with
no automatic retry. Reconciliation requires fresh relevant lists and explicit
owner acknowledgment. After recreation, when kind was not retained, both lists
must be refreshed. Clearing this guard cannot change money/card protection.

## Entry Points

- [LiveBeneficiaries.kt](../app/src/main/java/com/santacruz/modern/network/LiveBeneficiaries.kt)
- [LiveBeneficiariesScreen.kt](../app/src/main/java/com/santacruz/modern/ui/LiveBeneficiariesScreen.kt)
- [SubmissionGuard.kt](../app/src/main/java/com/santacruz/modern/network/SubmissionGuard.kt)
- [Beneficiary protocol evidence](../research/API-BENEFICIARIES.md)

## Subfeatures

### Reviewed identity

Bank-owned choices and the current review identity bind each write. Currency,
document or recipient changes invalidate the old review. Bank-owned labels and
validation results remain bank text.

### Return to transfers

Leaving management invalidates prefetched recipient contexts. Successful
registration permits explicit navigation to transfers; registration itself
does not prove that the next context offers that recipient.

## Invariants

- Lookup, registration, deletion and money transfer remain separate actions.
- No guessed document eligibility, recipient IDs or success rows enter live state.
- Partial results and unknown outcomes retain their actual meaning.
- Logout/cancellation invalidates old callbacks while retaining unresolved markers.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Local demo beneficiary persistence belongs to demo-and-persistence; live beneficiary
identity/validation belongs to bank service state machines.

#### Status

Not covered

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Verify lookup/review separation, exact registration/delete contracts and uncertainty.

#### Test cases

- Same-bank validation stages only review and add preserves the reviewed body: app/src/test/java/com/santacruz/modern/network/LiveBeneficiariesTest.kt:sameBankValidationIsExplicitUsesActualEndpointAndStagesReviewOnly,singleBankAddUsesReviewedBodyWithoutInventingRegistrationIdOrListEntry,sameBankCardRequiresExplicitCurrencyChoiceAndUsesBatchContract
- Other-bank identity follows actual document rules without overstating account validation: app/src/test/java/com/santacruz/modern/network/LiveBeneficiariesTest.kt:otherBankPassportReviewDoesNotPretendAccountWasValidated,cedulaValidationUsesOnlyIntendedDocumentAndActualReturnedName,explicitDocumentRejectionIsNotTurnedIntoSuccessByInvalidoSubstring
- Catalogue routes preserve bank identifiers and packaged document rules: app/src/test/java/com/santacruz/modern/network/LiveBeneficiariesTest.kt:catalogRoutesKeepDedicatedBankIdentifiersAndPackagedDocumentRules
- Delete uses listed identity and partial batch results retain actual acknowledgments: app/src/test/java/com/santacruz/modern/network/LiveBeneficiariesTest.kt:deleteRequiresListedRawRecipientAndExplicitReviewUsingNumberNotAddResultId,positionalBatchErrorsRemainActualRawAcknowledgmentsIncludingPartialResults
- Unknown writes block retries and require fresh lists across recreation: app/src/test/java/com/santacruz/modern/network/LiveBeneficiariesTest.kt:writeTimeoutAndServer500RemainUnknownWithNoRetryUntilFreshListAndExplicitCheck,durableUnknownAcrossRecreationRequiresBothListsSinceKindWasNotPersisted,missingBatchEntriesAndMalformedWriteResponsesAreUnknown
- Validation/write challenges resume only their original reviewed stage: app/src/test/java/com/santacruz/modern/network/LiveBeneficiariesTest.kt:validationChallengeReplaysValidationAndNeverRegistersUntilReviewed,combinedWriteChallengeUsesSeparateQuestionAndOtpFieldsAndExactReviewedRequest

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Searchable payee summaries are specified by transfers-and-payments. Beneficiary
management has no additional standalone JVM presentation helper contract.

#### Status

Not covered

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Verify scan prefill, explicit delete review and current-step authorization.

#### Test cases

- Scanning only prefills and deletion requires review/final confirmation: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:scannedOtherBankRecipientPrefillsBeneficiaryFormWithoutValidatingOrSavingAutomatically,bankBeneficiaryDeletionRequiresReviewAndFinalConfirmationThenReloadsList
- System SMS autofill requires explicit verification after beneficiary deletion review: app/src/androidTest/java/com/santacruz/modern/AutomaticOperationCodeTest.kt:beneficiaryDeletionRetainsReviewAndExplicitSmsVerification

## Test Generation Notes

Cover same suffix/different bank, preserved leading zeros, forged catalogues,
multi-currency partial acknowledgments, document-response wrappers and cancellation
at validation, review and final write. Prove money markers stay outstanding when
administrative reconciliation succeeds. Use fictitious identities only.
