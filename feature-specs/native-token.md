# Native Token BSC

## Summary

Enroll and manage a native Token BSC using the source-established bank protocol,
retain its seed securely and authorize a matching current SII-TOTP challenge once.
Actual enrollment eligibility and owner-account acceptance remain unverified.

## Behavior

Authenticated account home and bank verification screens show setup/help only while local enrollment is
absent, incomplete, uncertain or unavailable. Reading state starts hidden while
the encrypted local phase is checked, preventing a setup flash for an active
token. A readable bank-confirmed ACTIVE record with generation parameters hides
all app-owned token prompts/status outside Settings, while signed-out home always omits token notices and shortcuts. This local presentation read exposes no owner identifiers and never grants
a bank session or authorizes a token for another account. Actual automatic use and
revocation retain exact account/customer/device checks.

Settings is the persistent place for active status and Revoke. It shows explicit
active wording, without regulatory/setup advertising or generated codes. Its
Revoke action requires a trusted matching bank session (sign in explicitly if
needed), a separate confirmation and bank success. Cancel preserves the token; returning from management restores Settings even when sign-in was needed first.
Confirmed revocation shows a distinct Revoked result and Done, without opening a
new contract or enrollment. An uncertain revocation remains recovery-only and retains the encrypted record; the UI offers no local-deletion action or owner-declared unlink checkbox.

Pending proof/confirmation shows Not active yet and Finish setup. In-flight,
unknown/corrupt state shows Needs checking/recovery; unreadable state never claims
absence or success. Authenticated status checks still propagate global session
expiry to parent session closure while preserving independent uncertainty
markers. TOKEN_LOGIN_REQUIRED eligibility remains separate from global expiry.
Closing management refreshes local presentation without repeating bank requests.

The single Set up Token BSC action preserves setup intent through existing manual/saved login or an already pending bank challenge. Trusted authentication returns to the current token state; new or bank-reconciled seedless setup automatically loads the actual bank contract. Cancelling login discards that return intent. Saved login still requires Android biometric approval. A bank-confirmed activation shows an explicit Activated completion and Done; only then does normal banking hide setup. Existing tokens show status and revocation only in Settings. At the contract end, Agree and activate explicitly accepts the bank contract and encrypted seed storage and starts enrollment. There is no separate contract-opening action or checkbox. Agreement requires readable terms laid out and scrolled to their end. Disagree and toolbar/system Back leave without enrollment. A failed contract read retains an explicit retry.

Token management opens over the banking composition, preserving an interrupted
operation. Enrollment requires a trusted personal session, exact customer identity,
the actual TOTP_CONTRACT and explicit contract/encrypted-storage consent. The
app enrolls its own device ID. Where requested, identity/facial proof occurs on
the bank's HTTPS browser page, opened automatically once after consented enrollment; a failed launch retains an explicit retry. No identity images enter app storage. Returning from the browser is not proof: check bank status immediately on return, then at ten-second intervals for at most two minutes, stopping on failure or the bank's instruction;
explicit checking remains available. Reopening an existing pending proof also checks immediately rather than waiting for the first polling interval. Stopped checks display a paused explanation
and any bank-provided proof-status message without translating its contents.
An explicit successful retry or a new foreground run can resume bounded polling,
subject to the bank's KeepChecking instruction. Reopened proof without a temporary
browser link explains continuing the existing browser page or contacting the bank
before another enrollment. When proof is required, only bank-approved
proof permits confirmation. Confirmation with a fresh generated code follows
automatically when enrollment requires no proof or a status check approves it;
neither transition proves activation until the bank confirms enrollment.

Persist the seed/options, username/customer/device binding, TOTP ID, local
enrollment identity and phase in a separate backup-excluded AES-GCM Keystore
vault. Save each in-flight mutation phase before network activity. A write,
confirmation or unlink with an uncertain outcome never automatically retries or
displays an active code. Store recreation/process death retains recovery state;
same-owner login may resume a proof check, but its temporary URL and bank
challenges never persist. Uncertain/corrupt state preserves the record. A fresh trusted login captures the
bank’s optional `hasTotpEnrolled` status against the opaque local ID and phase
read before login began. For the exact owner/device, an explicitly false status
can enable renewed contract consent for a seedless REQUESTING/CHALLENGE attempt.
Reading or leaving the contract preserves it; Agree and activate atomically
replaces it with the new in-flight attempt. No local-delete action is exposed.
A true status instead explains existing bank enrollment and official unlinking,
then fresh login and activation here. Missing flags never imply absence; stale
attempt IDs/phases, another owner, proof, existing seeds and revocation records
cannot enter this replacement path. Responses reused after device approval do
not count as a fresh token-status observation.

A saved CONFIRMING record with its seed and bank enrollment ID has an explicit
Confirm activation recovery only after a fresh trusted login began with that
same local ID/phase. It sends a fresh code for the same bank ID and does not
create or revoke a token. The request rotates only its local attempt ID,
consuming the login evidence once across service instances. It does not run on
entry. Only bank success makes it ACTIVE; another uncertain response preserves
the seed and requires another fresh login before an explicit retry. Other
unreconciled or corrupt state continues to block new enrollment. Unreconciled recovery omits setup instructions, unlink declarations and local-deletion controls; resumable states explain the exact next action. It explains that the supported protocol cannot automatically establish every uncertain mutation outcome and directs the owner to the bank; it never claims a status query happened. Pending proof instead uses the actual bank verification-status endpoint.

Generated token codes remain internal: no live or offline code viewer, clipboard
copy or manual-token biometric prompt is exposed. The encrypted seed and existing
bank authorization remain intact. Settings revocation requires explicit
confirmation and a successful bank response. The revised app terms are
2026-10-22.2.

An owner-initiated login or operation receiving exactly SII-TOTP may replay once
with a confirmed matching seed. Match username and device for login and bank
customer identity for authenticated operations, including challenge identity when
present. Preserve original request/opaque data and sign the replay afresh. Missing
or unreadable seeds, account mismatches, other mechanisms and renewed/rejected
challenges retain manual handling. This never bypasses financial review or guards.

A supported challenge received while the Activity is paused loads its delivery media after resume, once the current request finishes. Loaded or failed reads do not automatically repeat on later resumes.

Activation and login share bank-offered delivery coordination. Activation selects the eligible saved SMS/email choice, falling back to eligible SMS then TOKEN. SMS/email requests a code once; an already delivered direct SMS challenge never sends again automatically. An explicit alternative or resend advances the delivery attempt while retaining logical challenge identity. Start Android SMS User Consent before enrollment, delivery, challenge replay or confirmation can produce a message. Android-approved unambiguous SMS for the visible empty current SMS-only enrollment/confirmation field submits once, including generic token challenges delivered by SMS. Combined questions and unlinking remain explicit. Keyboard autofill only fills. Denial, disabled/unavailable assistance, timeout and ambiguous messages retain manual entry; inline enabling needs no Settings detour. Rejected answers stop automatic continuation, and unknown outcomes remain recovery-only. Hidden, cancelled, renewed and expired flows reject stale callbacks without modifying token state or independent operation markers.

Additional SEC-0003 contracts automatically load and use the bank's generic contract reader/signature
service and preserve the original token request. Reading and explicit consent
precede signing; the durable in-flight token phase protects uncertain signatures.

## Entry Points

- [LiveToken.kt](../app/src/main/java/com/santacruz/modern/network/LiveToken.kt)
- [Fresh bank enrollment status at login](../app/src/main/java/com/santacruz/modern/network/MobileBankClient.kt)
- [NativeTokenScreen.kt](../app/src/main/java/com/santacruz/modern/ui/NativeTokenScreen.kt)
- [Token entry and login return](../app/src/main/java/com/santacruz/modern/ui/LiveBankScreen.kt)
- [Token home status and notice](../app/src/main/java/com/santacruz/modern/ui/TokenBscHelp.kt)
- [EncryptedTokenStore.kt](../app/src/main/java/com/santacruz/modern/security/EncryptedTokenStore.kt)
- [BankTotp.kt](../app/src/main/java/com/santacruz/modern/security/BankTotp.kt)
- [Token contract display](../app/src/main/java/com/santacruz/modern/ui/TokenContractContent.kt)
- [Protocol and generator evidence](../research/API-AUTH-EXTENDED.md)

## Subfeatures

### Generator compatibility

Native JCA implements RFC 6238 with bank-compatible ASCII/hex key normalization,
including leading zeros and step boundaries. No original token library is loaded.
Python standard-library fixtures use synthetic seeds and no APK inputs; these
verify implementation consistency, not live bank acceptance.

### Vault ownership and recovery

Atomic expected-local-ID/phase transitions prevent concurrent instances and late
responses from replacing a newer enrollment. The vault key is app-bound; unlike
saved-login credentials, it does not claim per-use biometric authentication.

## Invariants

- Seeds, generated OTPs, sessions and enrollment capabilities never enter logs.
- Only seed/binding/phase persist; generated codes and browser URLs do not.
- Local recovery never clears money, beneficiary or card uncertainty markers.
- Browser return, time elapsed or a local phase cannot establish activation.
- A token answer never starts a fresh transaction or loops on a rejected challenge.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Check independent vectors, bank compatibility and exact owner/device matching.

#### Test cases

- RFC vectors and independent Python fixtures preserve exact token generation: app/src/test/java/com/santacruz/modern/security/BankTotpTest.kt:rfc6238VectorsForAllSupportedAlgorithmsIncludingBeyond2038,nativeCodesMatchSixtyIndependentPythonVectors,bankDefaultsAndStepBoundariesPreserveLeadingZeros
- Only a confirmed matching token can authorize and invalid parameters redact secrets: app/src/test/java/com/santacruz/modern/security/BankTotpTest.kt:onlyConfirmedTokenForSameDeviceAndOwnerCanGenerateAnAuthorization,invalidParametersFailClosedAndSecretsAreRedacted

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Exercise consent, proof, durable phases, cancellation and one-answer replay.

#### Test cases

- Additional bank contracts require reading/signature before token replay: app/src/test/java/com/santacruz/modern/network/LiveTokenTest.kt:extraTokenContractRequiresReadingAndSignatureBeforeOriginalReplay,uncertainExtraContractSignatureKeepsDurableTokenGuard
- Stopped proof preserves the bank message and permits an explicit approval check; token management and client share one automatic unlink answer, limited to matching owner challenges: app/src/test/java/com/santacruz/modern/network/LiveTokenTest.kt:stoppedProofRetainsBankMessageAndExplicitCheckCanStillConfirm,bankClientAndTokenManagementShareASingleAutomaticUnlinkAnswer,unlinkChallengeForAnotherCustomerCannotUseLocalCode
- Activation requires contract consent, approved proof and fresh confirmation: app/src/test/java/com/santacruz/modern/network/LiveTokenTest.kt:activationRequiresActualContractConsentAndConfirmsFreshGeneratedCode,identityProofMustBeApprovedByBankBeforeConfirmationAndCanResumeAfterLogin
- Delivery identifiers retain logical identity while renewed challenges suppress automatic continuation: app/src/test/java/com/santacruz/modern/network/LiveTokenTest.kt:deliveryIdsRetainLogicalChallengeAndRenewalStopsAutomaticContinuation
- Unknown outcomes/storage failures cannot retry or claim activation: app/src/test/java/com/santacruz/modern/network/LiveTokenTest.kt:unknownConfirmationRetainsSeedAndBlocksAllAutomaticRetries,failedDurableStorageCannotSendEnrollmentOrClaimActivation,unlinkRequiresConfirmedActiveTokenAndRetainsRecordOnUncertainOutcome
- Replacement enrollments and account switches reject late responses: app/src/test/java/com/santacruz/modern/network/LiveTokenTest.kt:accountSwitchAndLateResponsesCannotInstallAnEnrollmentForAnotherSession,lateEnrollmentResponseCannotOverwriteANewerLocalEnrollment,staleChallengeCannotResumeAfterAnotherFlowReplacesTheRecord
- Exact matching login challenges receive one generated answer without delivery: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:enrolledTokenUsesProvisionalSessionForExactLoginReplay,renewedTotpChallengeNeverLoopsOrAutomaticallyRetriesManualAnswer,privateTotpAuthorizationRequiresMatchingBankCustomer

- An ACTIVE record missing generation parameters stays unknown without bank calls or local deletion: app/src/test/java/com/santacruz/modern/network/LiveTokenTest.kt:activeRecordWithoutGenerationParametersCannotClaimActivation

- Fresh bank absence permits only renewed, consented replacement of a seedless attempt; stale/missing/positive flags, existing seeds, phase changes and owner switches preserve the record: app/src/test/java/com/santacruz/modern/network/LiveTokenTest.kt:freshBankAbsenceAllowsOnlyConsentedReplacementOfTheSeedlessAttempt,staleMissingOrPositiveLoginStatusCannotReplaceTheAttemptOrAnExistingSeed,phaseChangesAndAccountSwitchesInvalidateFreshBankReconciliation
- Explicit confirmation recovery uses the same bank ID and retains its secret; uncertainty consumes fresh-login evidence once: app/src/test/java/com/santacruz/modern/network/LiveTokenTest.kt:explicitConfirmationRecoveryUsesTheSameBankEnrollmentAfterFreshLogin,uncertainRecoveryConfirmationConsumesLoginEvidenceAndRetainsTheSecret
- A login captures only the marker predating its request and missing bank status cannot prove absence: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:tokenEnrollmentStatusIsBoundToTheMarkerBeforeLoginAndClearedWithSession,missingTokenEnrollmentFlagNeverMeansNoTokenIsEnrolled

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Compute the local token notice status without banking requests, distinguish
unreadable state from absence and retain cancellation semantics.

#### Test cases

- The ownership-aware helper skips signed-out owner reads; ready still requires a usable seed and exact active owner/device binding: app/src/test/java/com/santacruz/modern/ui/TokenNoticeStatusTest.kt:signedOutGuidanceDoesNotReadPrivateOwnerOrEnrollment,readyRequiresActiveEnrollmentForTheExactOwnerAndDevice
- Unavailable owner/storage and token-specific TOKEN_LOGIN_REQUIRED eligibility cannot claim absence or global session closure; cancellation is propagated: app/src/test/java/com/santacruz/modern/ui/TokenNoticeStatusTest.kt:unreadableEnrollmentOrUnavailableOwnerCannotClaimEnrollmentIsAbsent,cancellationDoesNotBecomeAnEnrollmentStatus

- Global bank expiry propagates rather than becoming unavailable enrollment; token-specific eligibility remains unavailable in the existing local-failure case: app/src/test/java/com/santacruz/modern/ui/TokenNoticeStatusTest.kt:expiredBankSessionIsNotReportedAsUnavailableEnrollment

- Confirmed/pending/unknown/missing-parameter presentation and cancellation remain distinct: app/src/test/java/com/santacruz/modern/ui/TokenNoticeStatusTest.kt:localPresentationDistinguishesConfirmedPendingAndUncertainEnrollment,localPresentationDoesNotSwallowCancellation

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Verify secure vault behavior and consent/recovery/offline screens with fake bank responses.

#### Test cases

- A challenge received while paused loads its delivery controls after resume: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:challengeArrivingWhilePausedLoadsDeliveryMediaAfterResume
- Vault recreation preserves encrypted binding/phases and rejects stale transitions: app/src/androidTest/java/com/santacruz/modern/EncryptedTokenStoreTest.kt:keystoreEncryptsSeedIdentityAndPendingPhaseAcrossStoreRecreation,separateVaultInstancesCannotStartTwoEnrollmentsOrOverwriteANewerPhase
- Consent/proof precede activation completion and uncertain confirmation remains recovery-only: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:contractConsentAndBankProofPrecedeActiveCompletion,uncertainConfirmationShowsRecoveryAndNeverDisplaysAnActiveCode
- Signed-out Settings token management routes through manual/saved login and existing challenges, returning to activation only after trusted authentication; cancellation discards the return intent: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:signedOutTokenSettingsOfferLoginAndReturnToActivationAfterTrustedLogin,cancellingTokenLoginDoesNotReopenManagementOnALaterLogin,tokenLoginPreservesPendingBankChallengeUntilItIsVerified,tokenSavedLoginWaitsForBiometricsBeforeReturningToActivation
- Contract system Back declines without enrollment, stopped proof displays the bank reason, and explicit read retries/browser return can finish activation without new enrollment: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:systemBackFromContractDeclinesWithoutEnrollment,bankStoppedProofShowsReasonAndExplicitRecheckCanActivate,explicitProofRetryRestartsPollingAfterReadFailure,enrollmentChallengeDeliveryThenBrowserReturnConfirmsOnlyAfterBankApproval
- Signed-out Settings shows active status and explicit sign-in for revocation without exposing codes: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:signedOutActiveTokenShowsStatusAndSignInForRevocationWithoutExposingCode
- Automatic authorization preserves confirmed transfer and uncertain-payment protection: app/src/androidTest/java/com/santacruz/modern/AutomaticOperationCodeTest.kt:enrolledNativeTokenAuthorizesOnlyTheConfirmedTransfer,uncertainNativeTokenPaymentRetainsMoneyGuardWithoutRetry
- Active completion has Done and omits setup, code and revocation actions: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:activeCompletionHasDoneWithoutSetupCodeOrRevocationActions

- Unconfirmed token status states have distinct visible/accessibility wording, while Ready is hidden outside Settings, in every shipped language at normal and enlarged text: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:compactTokenStatusesRemainDistinctAndAccessibleAcrossLanguagesAndTextSizes

- Home token-status expiry closes private UI with actual session feedback and preserves money protection without an extra bank request: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:expiredBankSessionDuringHomeTokenStatusClosesPrivateUiAndKeepsMoneyGuard

- Automatic delivery and approved one-message continuation, manual fallback, rejection, decline and contract reading gates: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:earlyActivationSmsWaitsForItsFieldAndResendInvalidatesAnOpenPrompt,genericSmsActivationStartsListenerBeforeDeliveryAndSubmitsApprovedMessageOnce,deniedConsentAndManualTypingCannotSubmitOrOverwriteActivation,rejectedActivationStopsAutomaticDeliveryAndContinuation,disagreeLeavesWithoutEnrollment,contractAgreementWaitsForReadableTermsToReachTheirEnd
- Actual Play services prompt approval continues fake activation once and denial leaves manual activation usable; separate opt-in Google APIs emulator check: app/src/androidTest/java/com/santacruz/modern/SmsUserConsentDeviceTest.kt:actualAndroidApprovalContinuesFakeActivationOnce,actualAndroidDenialKeepsManualActivationUsable

- Contract/storage agreement and inline SMS fallbacks fit all seven languages at normal and 150% text size without repeating bank requests: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:tokenOnboardingContractAndSmsFallbackFitAllLanguagesAndTextSizes
- Identity page opens once, return checks immediately, and failed automatic browser launch retains retry: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:identityPageOpensOnceAndReturnChecksBeforePollingInterval,failedAutomaticIdentityLaunchKeepsExplicitRetryWithoutReenrollment

- Expired session at native entry closes private flow without a sign-in loop or recovery-state mutation: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:expiredSessionAtEntryClosesPrivateFlowWithoutLoopingSignInOrChangingRecoveryState

- Active signed-out/authenticated homes contain no token advertising; only Settings can revoke, with confirmation and a distinct bank-confirmed result: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:activeTokenIsHiddenOnHomeAndOnlySettingsCanRevokeIt
- Revocation never reopens setup and requires explicit confirmation: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:settingsRevocationRequiresConfirmationAndShowsRevokedWithoutRestartingSetup
- Quiet active homes and active Settings status/revocation fit all seven languages at normal/150% text: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:activeTokenHomeIsQuietAndSettingsStatusFitsAllLanguagesAndTextSizes

- Uncertain revocation stays recovery-only and an authenticated ineligible account never loops sign-in or claims activation: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:uncertainSettingsRevocationRetainsRecoveryAndNeverClaimsRevoked,authenticatedIneligibleAccountDoesNotLoopSignInOrClaimActivation

- Pending, recovery, unavailable and activated/revoked completion screens remain distinct and reachable across seven languages at normal/150% text: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:tokenSettingsDistinguishPendingRecoveryAndUnavailableAcrossLanguages,activationAndRevocationCompletionsRemainDistinctAcrossLanguagesAndTextSizes

- Settings revocation sign-in restores Settings and confirmation cancellation never revokes: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:signedOutSettingsRevocationReturnsToSettingsAfterLoginWithoutRevokingOnCancel

- Normal login leaves uncertain-token guidance below the account catalogue and shortcuts, without a signed-out shortcut or automatic management detour: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:normalLoginKeepsTokenRecoveryNoticeOnAccountsWithoutOpeningManagement
- Reopened proof checks the bank immediately without reenrollment; unknown outcomes retain their record without unlink/deletion controls: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:reopeningPendingProofChecksTheBankAndActivatesWithoutDeletingOrReenrolling,reopenedUnknownOutcomeKeepsRecordAndOffersNoUnlinkDeclarationOrDeletion

- Bank-confirmed absence reopens setup without replacing its marker until agreement; an existing enrollment explains the next steps, and saved confirmation remains explicit after fresh login: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:bankAbsenceReopensContractButKeepsTheOldAttemptUntilRenewedConsent,existingBankEnrollmentExplainsTheRequiredNextStepsWithoutChangingIt,savedEnrollmentIsConfirmedOnlyAfterTheOwnerTapsFollowingFreshLogin,failedSeedlessSetupNeedsANewLoginBeforeItCanReopenTheContract
- All recovery branches remain readable at normal/150% text in all seven languages without token mutations: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:tokenRecoveryBranchesFitAllLanguagesAndTextSizesWithoutMutations

## Test Generation Notes

Inject time and synthetic seeds. Cover restart between each durable phase and bank
response, concurrent vault instances, token-management cancellation, token management
opened from pending payment, rejected identity URLs, and active-versus-pending presentation across logout and Settings. Never automate actual enrollment or identity capture.
