# Beneficiaries

## Summary

Look up, review, register and delete same-bank/other-bank recipients using the
bank's own catalogues and acknowledgments. Recipient validation is distinct from
saving and from sending money.

## Behavior

Recipient lists, validated names, bank/type choices and review labels separate slash-packed text into readable parts. Repeated names collapse and complete known account identifiers stay separate. Editable fields, raw records, staged validation and write payloads retain their original values; presentation formatting never changes recipient identity.

Optional beneficiary fields start collapsed, while required bank/document fields
remain visible. Opening or closing optional details preserves their values and
does not alter validation or reviewed registration. Optional alias, comment,
notification and email values stay intact; an invalid optional field opens its
disclosure so the owner can correct it. When opened from a transfer, the visible
Other banks filter seeds the other-bank add form only; entry still only reads
catalogues, and canceling retains the transfer draft/filter without validation,
registration or a money operation.

Management uses its dedicated list/catalogue endpoints and retains raw bank
recipient objects. If the initial add-form options read fails, show the actual
bank error and code inline alongside explicit Retry options; unavailable required
fields and validation stay absent until a successful read. Do not replace the
failure with a quiet unavailable-options message, retry automatically, validate
a recipient or make a write. Only an explicit retry repeats that catalogue read. Same-bank validation explicitly looks up the entered account
and stages a review; it never registers immediately. Where a same-bank card
requires currency selection, the owner selects actual offered currencies before
the source-established batch registration. After editing and validating again, restored card selections use the current card-specific currency rows; review checkboxes and the staged submission always contain the same currencies.

Other-bank entry uses bank-returned bank/account-type/currency options and the
packaged source-established document catalogue and format/length rules. Document
types are not presented as a freshly queried bank eligibility list.
Cédula validation uses the intended document and returned name. A passport/manual
identity flow must not claim that the destination account was verified. Explicit
bank rejection, invalid documents, malformed lookup and unsupported currencies
cannot stage a successful registration review.

The Add beneficiary form contains its own Scan QR action. It retains the form
while scanning; cancellation returns without input loss. Reviewed scanned
recipients prefill that same draft, preserving optional owner inputs and request
details, but never validate/save automatically. No generic scanner entry exists
on account Home or the beneficiary list. On a successful bank-validated registration review, one explicit Save sends
exactly the staged registration; registration has no redundant second dialog.
Returning from review to edit cancels the old review, reloads bank catalogues and
restores equal current bank/type/document catalogue rows and typed fields;
missing rows remain unselected, and currencies are restored by their bank codes.
This catalogue-value restoration does not claim uniqueness of option rows or
relax the separate unique fresh payer/payee requirements for money transfers. A fresh
validation is required before Save. Display actual acknowledgments, including positional partial
batch results, without inventing an ID or a new list row. Reload bank lists as
needed to establish registered recipients. Only a fully acknowledged ADD offers explicit continuation to transfer; partial,
unknown, rejected or delete outcomes never do. Continuation derives its identity
from the staged account, currencies and bank/type, retained through bank
challenges; an acknowledgment ID cannot replace that identity. A subsequent
transfer selects a bank-offered payee and follows [transfers-and-payments](transfers-and-payments.md).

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
- [BeneficiaryTransferTarget.kt](../app/src/main/java/com/santacruz/modern/ui/BeneficiaryTransferTarget.kt)
- [Fresh transfer identity matching](../app/src/main/java/com/santacruz/modern/ui/TransferSelection.kt)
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
does not prove that the next context offers that recipient. Returning to an
existing transfer through ordinary Completed Back or unsaved cancellation
retains its prior visible recipient when still offered, together with payer,
amount and memo; it does not request the newly registered target. Only explicit
Continue after full registration hands off that new target: clear the previous
recipient before fresh bank reads, then preselect only a unique exact match.
Missing or ambiguous target matches leave selection explicit instead of falling
back to the old recipient. None of these returns validates, quotes or sends money
automatically; partial, unknown, rejected and delete outcomes still cannot offer
transfer continuation.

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

- Revalidated card selections use the same currency rows as review checkboxes: app/src/test/java/com/santacruz/modern/network/LiveBeneficiariesTest.kt:revalidatedCardCurrenciesUseTheSameRowsAsTheirReviewCheckboxes
- Same-bank validation stages only review and add preserves the reviewed body: app/src/test/java/com/santacruz/modern/network/LiveBeneficiariesTest.kt:sameBankValidationIsExplicitUsesActualEndpointAndStagesReviewOnly,singleBankAddUsesReviewedBodyWithoutInventingRegistrationIdOrListEntry,sameBankCardRequiresExplicitCurrencyChoiceAndUsesBatchContract
- Other-bank identity follows actual document rules without overstating account validation: app/src/test/java/com/santacruz/modern/network/LiveBeneficiariesTest.kt:otherBankPassportReviewDoesNotPretendAccountWasValidated,cedulaValidationUsesOnlyIntendedDocumentAndActualReturnedName,explicitDocumentRejectionIsNotTurnedIntoSuccessByInvalidoSubstring
- Catalogue routes preserve bank identifiers and packaged document rules: app/src/test/java/com/santacruz/modern/network/LiveBeneficiariesTest.kt:catalogRoutesKeepDedicatedBankIdentifiersAndPackagedDocumentRules
- Delete uses listed identity and partial batch results retain actual acknowledgments: app/src/test/java/com/santacruz/modern/network/LiveBeneficiariesTest.kt:deleteRequiresListedRawRecipientAndExplicitReviewUsingNumberNotAddResultId,positionalBatchErrorsRemainActualRawAcknowledgmentsIncludingPartialResults
- Unknown writes block retries and require fresh lists across recreation: app/src/test/java/com/santacruz/modern/network/LiveBeneficiariesTest.kt:writeTimeoutAndServer500RemainUnknownWithNoRetryUntilFreshListAndExplicitCheck,durableUnknownAcrossRecreationRequiresBothListsSinceKindWasNotPersisted,missingBatchEntriesAndMalformedWriteResponsesAreUnknown
- Validation/write challenges resume only their original reviewed stage: app/src/test/java/com/santacruz/modern/network/LiveBeneficiariesTest.kt:validationChallengeReplaysValidationAndNeverRegistersUntilReviewed,combinedWriteChallengeUsesSeparateQuestionAndOtpFieldsAndExactReviewedRequest

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Extract the exact staged registration identity for explicit transfer continuation,
without treating acknowledgment IDs as recipient identities.

#### Test cases

- Staged bank identity, selected currencies and full-registration eligibility bind transfer continuation: app/src/test/java/com/santacruz/modern/ui/BeneficiaryTransferTargetTest.kt:stagedBodySuppliesExactIdentityAndAllSelectedCurrencies,acknowledgmentIdsNeverReplaceStagedIdentityAndOnlyFullAddMayContinue,malformedOrAmbiguousStagedIdentitiesCannotContinue,sameBankBuilderSentinelIsNotATransferBankIdentity

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Verify scan prefill, explicit delete review and current-step authorization.

#### Test cases

- Scanning only prefills and deletion requires review/final confirmation: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:scannedOtherBankRecipientPrefillsBeneficiaryFormWithoutValidatingOrSavingAutomatically,bankBeneficiaryDeletionRequiresReviewAndFinalConfirmationThenReloadsList
- System SMS autofill requires explicit verification after beneficiary deletion review: app/src/androidTest/java/com/santacruz/modern/AutomaticOperationCodeTest.kt:beneficiaryDeletionRetainsReviewAndExplicitSmsVerification

- Reviewed Save submits once, and only explicit continuation hands off staged identity after full success or completed verification: app/src/androidTest/java/com/santacruz/modern/BeneficiaryContinuationTest.kt:reviewedSaveSubmitsOnceAndOnlyExplicitContinuationHandsOffStagedIdentity,partialMultiCurrencyRegistrationCannotOfferTransferContinuation,registrationChallengeRetainsStagedIdentityUntilExplicitVerificationAndContinuation
- Visible localized account/email validation feedback requires no modal acknowledgment or bank validation/write; correction and review Back retain optional inputs: app/src/androidTest/java/com/santacruz/modern/BeneficiaryContinuationTest.kt:invalidAccountCanBeCorrectedInlineAndReviewBackRetainsOptionalInputs,invalidNotificationEmailReopensOptionalDetailsWithoutAnAcknowledgmentDialog

- Registration form, review and explicit continuation fit all seven languages at normal and large text without repeating validation or saving: app/src/androidTest/java/com/santacruz/modern/BeneficiaryContinuationTest.kt:beneficiaryFormReviewAndContinuationFitEveryLanguageAtNormalAndLargeTextWithoutRepeatingBankActions
- Successful parent transfer continuation retains payer, amount and memo and uses fresh raw destination/registration identities: app/src/androidTest/java/com/santacruz/modern/TransferBeneficiaryRoundTripTest.kt:successfulSaveReturnsToPopulatedGeneralTransferAndQuotesFreshRegisteredIdentityAfterReordering
- Missing or ambiguous recipient/payer matches cannot quote through a substitute identity after registration: app/src/androidTest/java/com/santacruz/modern/TransferBeneficiaryRoundTripTest.kt:ambiguousRegisteredRecipientCannotSelectAnotherDestination,unavailableRegisteredRecipientCannotSelectSameSuffixDestination,ambiguousRetainedGeneralPayerCannotQuoteAfterBeneficiarySave,unavailableRetainedGeneralPayerCannotSwitchToSoleOtherPayerAfterBeneficiarySave

- Initial add-form catalogue failure shows the actual bank error/code and explicit retry; time alone makes no new requests, and successful retry enables fields without validation or writes: app/src/androidTest/java/com/santacruz/modern/BeneficiaryReadErrorTest.kt:initialOptionsFailureShowsActualBankErrorAndOnlyExplicitRetryRestoresForm

- A transfer's explicit Other banks filter seeds the other-bank form default and cancellation preserves draft/filter without validation, quote or write: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:addBeneficiaryDefaultsToExplicitOtherBankFilterWithoutWritingAndRetainsDraftOnCancel

## Test Generation Notes

Cover same suffix/different bank, preserved leading zeros, forged catalogues,
multi-currency partial acknowledgments, document-response wrappers and cancellation
at validation, review and final write. Prove money markers stay outstanding when
administrative reconciliation succeeds. Use fictitious identities only.
