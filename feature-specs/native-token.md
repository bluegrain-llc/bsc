# Native Token BSC

## Summary

Enroll and manage a native Token BSC using the source-established bank protocol,
retain its seed securely and authorize a matching current SII-TOTP challenge once.
Actual enrollment eligibility and owner-account acceptance remain unverified.

## Behavior

Home shows a compact Token BSC status and an always available native-management
entry. Visible and accessible status text distinguishes four states. Signed-out
Guidance reads neither the private owner nor enrollment storage. Ready requires
an authenticated exact owner/device matching ACTIVE enrollment. A readable absent,
non-active or mismatched enrollment needs attention. An unavailable owner or
unreadable store reports Unavailable and never claims enrollment is absent.
Global SESSION_EXPIRED, SESSION_CLOSED or LOGIN_REQUIRED errors from this
deferred local check instead propagate to the existing parent session-closure
handling, remove private UI, show the actual session message and retain opaque
money protection. TOKEN_LOGIN_REQUIRED eligibility and other owner/storage
failures remain Unavailable; they do not acquire a new enrollment status.
Cancellation does not become a status result. The full bank notice stays available on expansion; opening management
or expanding it never enrolls or authorizes automatically. Closing management
refreshes local status without repeating the interrupted bank request.

The single Set up Token BSC action preserves setup intent through existing manual/saved login or an already pending bank challenge. Trusted authentication automatically loads the actual bank contract. Cancelling login discards that return intent. Existing active tokens retain offline viewing; saved login still requires Android biometric approval. At the contract end, Agree and activate explicitly accepts the bank contract and encrypted seed storage and starts enrollment. There is no separate contract-opening action or checkbox. Agreement requires readable terms laid out and scrolled to their end. Disagree and toolbar/system Back leave without enrollment. A failed contract read retains an explicit retry.

Token management opens over the banking composition, preserving an interrupted
operation. Enrollment requires a trusted personal session, exact customer identity,
the actual TOTP_CONTRACT and explicit contract/encrypted-storage consent. The
app enrolls its own device ID. Where requested, identity/facial proof occurs on
the bank's HTTPS browser page, opened automatically once after consented enrollment; a failed launch retains an explicit retry. No identity images enter app storage. Returning from the browser is not proof: check bank status immediately on return, then at ten-second intervals for at most two minutes, stopping on failure or the bank's instruction;
explicit checking remains available. Stopped checks display a paused explanation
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
challenges never persist. Uncertain/corrupt state requires bank reconciliation
before explicit local deletion and new enrollment.

Confirmed tokens show a renewing code in a bank session. Offline viewing requires
strong biometric approval and closes after one minute, on backgrounding or leaving.
Explicit copying marks the clipboard sensitive where supported and clears this
app's code on renewal/background/close without clearing unrelated clipboard data.
Unlink requires explicit confirmation and a successful bank response.

An owner-initiated login or operation receiving exactly SII-TOTP may replay once
with a confirmed matching seed. Match username and device for login and bank
customer identity for authenticated operations, including challenge identity when
present. Preserve original request/opaque data and sign the replay afresh. Missing
or unreadable seeds, account mismatches, other mechanisms and renewed/rejected
challenges retain manual handling. This never bypasses financial review or guards.

Activation and login share bank-offered delivery coordination. Activation defaults to eligible SMS and requests a code once; an already delivered direct SMS challenge never sends again automatically. An explicit alternative or resend advances the delivery attempt while retaining logical challenge identity. Start Android SMS User Consent before enrollment, delivery, challenge replay or confirmation can produce a message. Android-approved unambiguous SMS for the visible empty current SMS-only enrollment/confirmation field submits once, including generic token challenges delivered by SMS. Combined questions and unlinking remain explicit. Keyboard autofill only fills. Denial, disabled/unavailable assistance, timeout and ambiguous messages retain manual entry; inline enabling needs no Settings detour. Rejected answers stop automatic continuation, and unknown outcomes remain recovery-only. Hidden, cancelled, renewed and expired flows reject stale callbacks without modifying token state or independent operation markers.

Additional SEC-0003 contracts automatically load and use the bank's generic contract reader/signature
service and preserve the original token request. Reading and explicit consent
precede signing; the durable in-flight token phase protects uncertain signatures.

## Entry Points

- [LiveToken.kt](../app/src/main/java/com/santacruz/modern/network/LiveToken.kt)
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
- Exact matching login challenges receive one generated answer without delivery: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:enrolledTokenAnswersExactLoginChallengeOnceWithoutDelivery,renewedTotpChallengeNeverLoopsOrAutomaticallyRetriesManualAnswer,privateTotpAuthorizationRequiresMatchingBankCustomer

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Compute the local token notice status without banking requests, distinguish
unreadable state from absence and retain cancellation semantics.

#### Test cases

- Signed-out guidance reads no private data, and Ready requires exact active owner/device binding: app/src/test/java/com/santacruz/modern/ui/TokenNoticeStatusTest.kt:signedOutGuidanceDoesNotReadPrivateOwnerOrEnrollment,readyRequiresActiveEnrollmentForTheExactOwnerAndDevice
- Unavailable owner/storage and token-specific TOKEN_LOGIN_REQUIRED eligibility cannot claim absence or global session closure; cancellation is propagated: app/src/test/java/com/santacruz/modern/ui/TokenNoticeStatusTest.kt:unreadableEnrollmentOrUnavailableOwnerCannotClaimEnrollmentIsAbsent,cancellationDoesNotBecomeAnEnrollmentStatus

- Global bank expiry propagates rather than becoming unavailable enrollment; token-specific eligibility remains unavailable in the existing local-failure case: app/src/test/java/com/santacruz/modern/ui/TokenNoticeStatusTest.kt:expiredBankSessionIsNotReportedAsUnavailableEnrollment

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Verify secure vault behavior and consent/recovery/offline screens with fake bank responses.

#### Test cases

- Vault recreation preserves encrypted binding/phases and rejects stale transitions: app/src/androidTest/java/com/santacruz/modern/EncryptedTokenStoreTest.kt:keystoreEncryptsSeedIdentityAndPendingPhaseAcrossStoreRecreation,separateVaultInstancesCannotStartTwoEnrollmentsOrOverwriteANewerPhase
- Consent/proof precede codes and uncertain confirmation remains recovery-only: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:contractConsentAndBankProofPrecedeCodeDisplayAndUnlinkNeedsConfirmation,uncertainConfirmationShowsRecoveryAndNeverDisplaysAnActiveCode
- Signed-out token management routes through manual/saved login and existing challenges, returning to activation only after trusted authentication; cancellation discards the return intent: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:signedOutTokenEntryOffersLoginAndReturnsToActivationAfterTrustedLogin,cancellingTokenLoginDoesNotReopenManagementOnALaterLogin,tokenLoginPreservesPendingBankChallengeUntilItIsVerified,tokenSavedLoginWaitsForBiometricsBeforeReturningToActivation
- Contract system Back declines without enrollment, stopped proof displays the bank reason, and explicit read retries/browser return can finish activation without new enrollment: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:systemBackFromContractDeclinesWithoutEnrollment,bankStoppedProofShowsReasonAndExplicitRecheckCanActivate,explicitProofRetryRestartsPollingAfterReadFailure,enrollmentChallengeDeliveryThenBrowserReturnConfirmsOnlyAfterBankApproval
- Offline display requires unlock and clears on backgrounding: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:offlineViewerRequiresUnlockAndClearsCodeWhenBackgrounded
- Automatic authorization preserves confirmed transfer and uncertain-payment protection: app/src/androidTest/java/com/santacruz/modern/AutomaticOperationCodeTest.kt:enrolledNativeTokenAuthorizesOnlyTheConfirmedTransfer,uncertainNativeTokenPaymentRetainsMoneyGuardWithoutRetry
- Clipboard renewal clears only the app's copied token and offline timeout closes display: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:renewalClearsOnlyTokenClipboardAndOfflineDeadlineRequiresAnotherUnlock

- Compact token status states have distinct visible/accessibility wording in every shipped language at normal and enlarged text: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:compactTokenStatusesRemainDistinctAndAccessibleAcrossLanguagesAndTextSizes

- Home token-status expiry closes private UI with actual session feedback and preserves money protection without an extra bank request: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:expiredBankSessionDuringHomeTokenStatusClosesPrivateUiAndKeepsMoneyGuard

- Automatic delivery and approved one-message continuation, manual fallback, rejection, decline and contract reading gates: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:earlyActivationSmsWaitsForItsFieldAndResendInvalidatesAnOpenPrompt,genericSmsActivationStartsListenerBeforeDeliveryAndSubmitsApprovedMessageOnce,deniedConsentAndManualTypingCannotSubmitOrOverwriteActivation,rejectedActivationStopsAutomaticDeliveryAndContinuation,disagreeLeavesWithoutEnrollment,contractAgreementWaitsForReadableTermsToReachTheirEnd
- Actual Play services prompt approval continues fake activation once and denial leaves manual activation usable; separate opt-in Google APIs emulator check: app/src/androidTest/java/com/santacruz/modern/SmsUserConsentDeviceTest.kt:actualAndroidApprovalContinuesFakeActivationOnce,actualAndroidDenialKeepsManualActivationUsable

- Contract/storage agreement and inline SMS fallbacks fit all seven languages at normal and 150% text size without repeating bank requests: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:tokenOnboardingContractAndSmsFallbackFitAllLanguagesAndTextSizes
- Identity page opens once, return checks immediately, and failed automatic browser launch retains retry: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:identityPageOpensOnceAndReturnChecksBeforePollingInterval,failedAutomaticIdentityLaunchKeepsExplicitRetryWithoutReenrollment

- Expired session at native entry closes private flow without a sign-in loop or recovery-state mutation: app/src/androidTest/java/com/santacruz/modern/NativeTokenScreenTest.kt:expiredSessionAtEntryClosesPrivateFlowWithoutLoopingSignInOrChangingRecoveryState

## Test Generation Notes

Inject time and synthetic seeds. Cover restart between each durable phase and bank
response, concurrent vault instances, biometric cancellation, token management
opened from pending payment, rejected identity URLs, and code renewal while another
app owns the clipboard. Never automate actual enrollment or identity capture.
