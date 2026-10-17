# Bank Authorization

## Summary

Resolve the bank's current login, enrollment or operation challenge without
starting a new operation or removing its review and consent requirements.

## Behavior

Keep the original endpoint, body and opaque challenge data. A question, token,
combined question/token, bank contract and unsupported mechanism remain distinct
states. Combined answers use separate fields and cannot be sent incomplete.
Unknown mechanisms do not receive guessed scalar answers. Preflight challenges
resume preflight; they cannot submit money.

Bank-offered delivery choices control eligibility. Supported SMS/email preference
may be remembered without contact/account identifiers. An offered TOKEN takes
precedence over saved SMS preference, shows manual entry and never calls delivery
or reads SMS. A generic token challenge with no delivery choices does not imply
SMS. Contact-specific delivery remains unsupported. Delivery response identifiers
replace only the corresponding opaque IDs and never authorize replay by themselves.

The shared coordinator requests delivery once for its current supported bank-offered
selection. Explicitly choosing a delivery method can request another code;
recomposition and delivery-ID updates cannot resend by themselves. A direct SMS
challenge never invents a delivery request.

An early one-message consent intent may wait in memory for at most 30 seconds
until its empty current code field is ready and the app is foregrounded. It cannot
move from a replaced field to another challenge. A new delivery/login request,
opt-out or closure discards pending consent; no message text is parsed before
Android approval. Already entered codes are never replaced or interrupted by a
new consent prompt.

The code field and Verify action remain visible. Optional assistance starts Android
SMS User Consent before asking the bank to send a code. Android asks to share one
message; no inbox permission is requested. Only the current eligible SMS-only login
may auto-verify after consent. Combined security questions and other operations retain
explicit Verify. Disabled/declined/unavailable assistance leaves manual entry and
system keyboard/service autofill available. Keyboard/service autofill alone never submits.
[Native Token BSC](native-token.md) can still supply one matching exact SII-TOTP
answer for the already owner-initiated operation.

Bank contracts require the actual readable terms, explicit acceptance and a
successful bank signature record before the interrupted request resumes. Optional
contract translation never accepts or repeats a bank action. Unsupported steps
offer an official-channel continuation with visible browser failures.

## Entry Points

- [AutomaticBankCode.kt](../app/src/main/java/com/santacruz/modern/ui/AutomaticBankCode.kt)
- [BankSmsCodeReader.kt](../app/src/main/java/com/santacruz/modern/ui/BankSmsCodeReader.kt)
- [BankSmsCode.kt](../app/src/main/java/com/santacruz/modern/data/BankSmsCode.kt)
- [SmsSettings.kt](../app/src/main/java/com/santacruz/modern/ui/SmsSettings.kt)
- [MobileBankClient.kt](../app/src/main/java/com/santacruz/modern/network/MobileBankClient.kt)
- [LivePayments.kt](../app/src/main/java/com/santacruz/modern/network/LivePayments.kt)
- [Extended authentication evidence](../research/API-AUTH-EXTENDED.md)

## Subfeatures

### Current challenge identity

An opaque local episode key survives delivery-ID changes but changes when the
actual challenge renews. Session/generation checks discard callbacks for old
challenges, canceled operations, replaced selections and logout.

### System autofill boundary

Android's configured autofill service owns SMS-code recognition and any suggestion
UI. Support is not guaranteed on every phone. This app exposes only the current
OTP node; password/username fields remain excluded. Closing/replacing a challenge
removes its node. No SMS body enters through keyboard/service autofill. User Consent supplies one approved message transiently; it is parsed conservatively for a bank code and never retained or logged.

## Invariants

- System SMS autofill never submits a verification request; Verify is explicit.
- Transfer/payment review, real-money confirmation, beneficiary/card confirmation
  and independent uncertainty guards remain enforced.
- Code delivery is bounded by current bank eligibility; no automatic resend occurs.
- Language changes and opening token help never restart authentication or writes.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Recognize bank-marked codes without confusing account numbers or unrelated messages.

#### Test cases

- Bank names/accents are recognized and unrelated or ambiguous codes rejected: app/src/test/java/com/santacruz/modern/data/BankSmsCodeTest.kt:recognizesBankNameAndSpanishAccents,ignoresOtherBanksAndOrdinaryNotifications,rejectsAmbiguousAndUnsupportedCodes,labeledCodeIsDistinctFromAccountOrPhoneNumbers

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Verify exact challenge replay, separate answers, delivery eligibility and contract consent.

#### Test cases

- Login retains opaque challenge data and separate combined answers: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:otpReplaysExactOriginalEndpointPreservesOpaqueBankChallenge,combinedChallengeMetadataAndAnswersRemainSeparate,combinedValidationDoesNotSendIncompleteAnswersOrDiscardChallenge
- Invented delivery and unknown mechanisms never make send requests: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:inventedOrContactSpecificDeliveryCannotCallBankSendEndpoint,unknownChallengeMechanismCannotGuessAnswerOrSendToken
- Preflight replay cannot submit funds and contracts require actual signature evidence: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:preflightChallengeReplaysPreflightRatherThanSubmittingFunds,contractRequiresActualTermsExplicitAcceptanceAndSuccessfulSignatureRecord,missingTermsOrRejectedContractSignatureNeverReplaysTransfer
- Delivery updates opaque IDs without silently replaying money: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:deliveredCodeUpdatesIdsPreservesOpaqueChallengeAndReplaysOnlyOnAnswer,codeMediaCannotSurviveCancelOrAnotherChallengeEvenWithIdenticalIds

### presentation-unit (locale, formatting and presentation helpers)

#### Description

The coordinator needs Compose lifecycle and Android autofill; no independent
JVM presentation helper contract belongs to this feature.

#### Status

Not covered

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Exercise automatic/manual transitions, current-episode isolation and reviewed operations.

#### Test cases

- Early SMS consent waits for the current field without pre-approval authorization; expired/replaced requests cannot migrate: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:earlySmsConsentWaitsForItsFieldAndCannotAuthorizeBeforeApproval,expiredOrReplacedSmsConsentCannotMoveToAnotherChallenge
- Assistance toggles rebind only an empty field and preserve manual Verify: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:smsAssistanceToggleRebindsOnlyAnEmptyCurrentField

- Suspended Android listener startup cannot cancel or duplicate a pending bank SMS delivery: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:delayedSmsListenerDoesNotCancelTheSingleBankDelivery

- Bank-offered channels retain explicit entry, one delivery and stale-callback rejection: app/src/androidTest/java/com/santacruz/modern/AutomaticBankCodeTest.kt:savedChannelRequestsDeliveryOnceAndAlwaysKeepsManualEntry,absentOrUnsupportedChannelsNeverInventDelivery,switchingChallengeDiscardsOldDeliveryCompletion,directSmsHasEditableEntryWithoutSendingOrReadingSms
- System OTP autofill never overwrites manual input or fills stale/disabled fields: app/src/androidTest/java/com/santacruz/modern/BankSmsCodeReaderTest.kt:systemOtpFillsVisibleFieldWithoutSubmittingOrOverwritingManualInput,staleScopeDisabledFieldAndMalformedCodesCannotFill
- Login and combined questions require explicit verification after autofill: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:systemSmsAutofillRequiresExplicitLoginVerification,systemSmsAutofillKeepsCombinedQuestionAndWaitsForVerify,rememberedSmsChannelRequestsDeliveryThenWaitsForExplicitVerification,manualFallbackNeverOverwritesOrAutomaticallySubmitsEnteredCode
- Reviewed transfers/payments require Verify after autofill and retain uncertain outcomes: app/src/androidTest/java/com/santacruz/modern/AutomaticOperationCodeTest.kt:transferRetainsExplicitReviewThenFillsSmsAndWaitsForVerify,paymentRetainsExplicitReviewThenFillsSmsAndWaitsForVerify,uncertainExplicitAnswerKeepsMoneyGuardWithoutRetry
- Startup and Settings never request SMS permissions: app/src/androidTest/java/com/santacruz/modern/SmsPermissionFlowTest.kt:launchAndSettingsNeverRequestBroadSmsPermission

## Test Generation Notes

Use fictitious bank transports and injected system autofill callbacks. Do not read
or insert SMS messages. These tests establish safe field filling and explicit
submission, not whether a particular phone's autofill service recognizes bank SMS.
