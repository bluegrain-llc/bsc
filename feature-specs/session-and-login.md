# Session and Login

## Summary

Enter the independent banking client through versioned consent and bank-controlled
personal authentication. Optional biometric saved login unlocks credentials;
only the bank can establish an authenticated, trusted-device session.

## Behavior

Normal launch opens the independent-app notice until the current terms have been
opened, explicitly accepted and successfully saved. Opening or dismissing terms
alone grants nothing. Acceptance is versioned, independent of language. After acceptance, first banking use asks whether to enable SMS assistance. This
choice is persisted independently from terms. Declining continues to bank login.
Enabled assistance uses Android’s one-message User Consent, without broad SMS
permissions or inbox access. After message approval only an SMS-only login can
continue automatically; security questions and non-login operations retain explicit
verification. Keyboard autofill alone never submits. Manual entry remains available. Normal launch opens the live home even if a demo session was previously stored.
The home contains a separate Log in button and no connection/marketing widgets.
Only remembered credentials add the bound username preview to that button.
Tapping opens a secure, scrollable username/password/Remember login dialog,
without invoking biometrics or the bank. Closing it discards manual secrets.

Manual login uses the actual bank transport. With no saved access and strong
biometrics available, remembering username/password defaults on; it can be
unchecked. Saving requires approval of the system biometric prompt before bank
login. Saved credentials are the approved input, not proof of bank acceptance.
From the credential dialog, explicit login with saved access requests biometric
unlock; successful approval submits normal bank login once. Launch alone never
starts that prompt or a bank request.
Cancellation, lockout and unavailable biometrics leave manual access available.

An APK without bank connection configuration blocks login and biometric unlock
before any bank request. It explains that a configured version must be installed;
reopening the same unconfigured APK is not offered as a fix.

A login response may require a question/token, device enrollment, waiting for
approval, a bank contract, a required password change or initial security questions. Provisional sessions cannot read private
accounts. Device enrollment is explicit, cooldowns stay pending, and approval
checks only continue after actual bank confirmation. Follow
[bank-authorization](bank-authorization.md) for challenge handling.

SEC-0003 terms load with the pending session; actual reading and explicit acceptance
precede bank signature and replay. Required password changes collect current/new/
confirmation values and remove remembered old access before sending. Initial
security-question setup loads the bank catalogue, requires five distinct choices
and reviewed nonblank answers. Neither setup flow grants private access: bank
acknowledgment returns to fresh login and device validation. Unknown setup writes
cannot replay automatically. Secrets remain memory-only; answers are masked even
on review. The recovery action opens the official password-reset page directly.

Authenticated data and bank tokens remain in memory. Idle expiry uses monotonic
elapsed time and the bank's timeout. Logout attempts bank revocation once, clears
local session/challenge/private state even on failure, and reports incomplete
remote closure. Late responses cannot resurrect a logged-out session. Saved
biometric login remains until explicitly removed; uncertainty markers and token
vaults follow their own recovery contracts.

## Entry Points

- [MainActivity.kt](../app/src/main/java/com/santacruz/modern/MainActivity.kt)
- [FirstUseNotice.kt](../app/src/main/java/com/santacruz/modern/ui/FirstUseNotice.kt)
- [LiveBankScreen.kt](../app/src/main/java/com/santacruz/modern/ui/LiveBankScreen.kt)
- [MobileBankClient.kt](../app/src/main/java/com/santacruz/modern/network/MobileBankClient.kt)
- [BiometricCredentialStore.kt](../app/src/main/java/com/santacruz/modern/security/BiometricCredentialStore.kt)
- [BiometricLogin.kt](../app/src/main/java/com/santacruz/modern/security/BiometricLogin.kt)
- [Authentication evidence](../research/API.md)

## Subfeatures

### Consent and entry

Current terms acceptance gates banking and access to the login dialog. Acceptance
storage failure leaves the notice open. Recovery/registration and unsupported
personal-account steps use the official browser channel with visible open errors.

### Biometric credential storage

The username/password credential blob uses a separate AES-GCM Android Keystore
key requiring strong biometric authentication for every cryptographic use.
A display-only username preview uses its own app-bound AES-GCM key without a
biometric prompt and is bound to the exact credential blob through authenticated
data. It can prefill the username but cannot unlock the password or authenticate
with the bank. Older saved logins gain a preview only after an authorized unlock.
Biometric enrollment changes invalidate the credential key. Forgetting access
deletes both blobs and keys without making a bank request. Live fields disable
autofill saving and real-bank
screens disable screenshots. Backup is disabled.

Successful device enrollment requires a new bank login; its response cannot grant
account access. Remain in the app and return to the explicit login entry.
Using saved access again requires biometric approval; manual passwords never replay.
Decline or unavailable biometrics leaves the login form. Explicit logout closes the
bank session and returns to login without finishing the Activity.

## Invariants

- Local biometrics, a successful HTTP response or a provisional token never
  substitute for bank authentication and trusted-device approval.
- Passwords, OTPs and bank sessions never enter logs; OTPs and sessions never persist.
- Bank login/read failures never introduce fictional balances or demo receipts.
- Logout and session expiry invalidate pending reads, writes and challenge callbacks.
- Saving credentials and accepting app terms do not accept a bank contract.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Authentication orchestration and Android biometric storage have no separate
pure domain contract here; token generation belongs to native-token.

#### Status

Not covered

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Exercise trusted/provisional session boundaries, expiry, logout and late responses.

#### Test cases

- Untrusted devices cannot access accounts or silently become trusted: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:untrustedDeviceCannotReadAccountsOrAccessBusinessEndpoints,pendingDeviceNeverBecomesPrivateSessionBeforeBankApproval,absentDeviceSecurityFlagDoesNotEstablishPrivateSession
- Enrollment approval and cooldown retain bank-controlled transitions: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:explicitEnrollmentOtpReplaysEnrollmentThenRequiresFreshLogin,enrollmentCooldownRemainsPendingWithoutAutomaticReplay,pendingApprovalResumesStoredLoginOnlyAfterBankReportsTrue
- Login contracts require actual reading/signature and do not replay after failure: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:loginContractReadsSignsThenReplaysOnlyOriginalChallenge,failedLoginContractSignatureCannotReplayLogin
- Required setup cannot grant access or retry uncertain writes: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:mandatoryPasswordChangeUsesPendingSessionAndRequiresFreshLogin,requiredQuestionsUseFiveDistinctBankChoicesBeforeFreshLogin,setupFailureClosesPendingSessionAndDoesNotRetryMutation,challengedSetupCannotRetryAfterUncertainReplay
- Idle expiry blocks later private work: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:monotonicIdleExpiryUsesMinutesAndResetsForRequests,pendingTokenExpiresBeforeEnrollmentCanMutateBank
- Logout clears locally even when revocation fails and rejects late resurrection: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:explicitSignOutRevokesOnceAndAlwaysClosesLocalSession,offlineBankSignOutStillClearsLocalPrivateAndChallengeState,closedSessionCannotBeResurrectedByLateNetworkResponse

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Connection failures produce distinct safe messages without exception details.

#### Test cases

- TLS, DNS and timeout messages preserve the actual failure category: app/src/test/java/com/santacruz/modern/ui/BankConnectionErrorTest.kt:otherTlsFailuresDoNotClaimCertificateExpiredOrExposeDetails,dnsTimeoutAndOtherFailuresHaveDistinctSafeMessages

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Verify consent, real-login defaults and biometric behavior with fake bank requests.
Keystore authentication tests require an enrolled strong emulator biometric; the
interactive system-prompt round trip is separately opt-in as documented in README.

#### Test cases

- SMS opt-in and decline persist across recreation: app/src/androidTest/java/com/santacruz/modern/FirstUseNoticeTest.kt:optionalSmsDeclinePersistsWithoutBlockingLogin
- Registration resumes via biometric re-entry without early accounts or Activity exit: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:registrationReturnsToExplicitBiometricLoginWithoutReusingPassword
- Approved SMS-only login completes once; stale, declined or edited fields never submit: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:approvedSmsMessageCompletesOnlyTheCurrentSmsLoginWithoutAnExtraVerifyTap,staleOrDeclinedSmsConsentCannotSubmitALogin

- Required password confirmation and five-question review return to login without account reads: app/src/androidTest/java/com/santacruz/modern/LoginPrerequisitesScreenTest.kt:requiredPasswordIsConfirmedAndReturnsToLoginWithoutReadingAccounts,fiveQuestionsRequireReviewAndExplicitConfirmation

- Terms require opening and explicit acceptance, and stored demo entry is ignored: app/src/androidTest/java/com/santacruz/modern/FirstUseNoticeTest.kt:bankingStaysBlockedUntilTermsOpenedAndExplicitlyAcceptedThenAcceptancePersists,openingTermsAndGoingBackDoesNotAcceptThem,acceptedLaunchIgnoresPersistedDemoSessionAndShowsRealLogin
- Saved login waits for biometrics and cancellation preserves manual entry: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:savedLoginWaitsForBiometricsThenSubmitsAutomatically,cancelledBiometricsLeaveManualLoginAvailable,rememberingCredentialsDefaultsOnAndRequiresBiometricSaveBeforeLogin,disablingRememberingLeavesManualLoginWithoutSavingCredentials
- Missing bank connection configuration blocks login and biometric unlock and explains the installation remedy: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:absentIntegrationConfigurationPreventsLoginAndBiometricUnlock
- Real APK upgrades retain saved credential ciphertext/preview keys, token keys/phases, settings, language, terms and independent uncertainty markers: app/src/androidTest/java/com/santacruz/modern/UpgradeStateTest.kt:persistedStateSurvivesApkReplacement
- Credential key use requires biometric authentication: app/src/androidTest/java/com/santacruz/modern/BiometricCredentialStoreTest.kt:keystoreRejectsUseWithoutBiometricAuthentication
- Encrypted payload/username preview survive recreation, reject preview binding changes and migrate after unlock: app/src/androidTest/java/com/santacruz/modern/BiometricCredentialStoreTest.kt:persistedBlobContainsNoPlaintextAndSurvivesStoreRecreation
- Remote logout failure still closes locally and reports the outcome: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:offlineLogoutShowsClosureNoticeAndKeepsLoginAfterAcknowledgement,timedOutLogoutClosesLocallyAndShowsSessionNoticeWithoutRetrying
- Real-bank window security and autofill-saving restrictions survive activity lifecycle changes: app/src/androidTest/java/com/santacruz/modern/FirstUseNoticeTest.kt:liveWindowSecurityAndAutofillExclusionSurviveBackgroundAndRecreation

- Privacy is readable before consent without accepting terms: app/src/androidTest/java/com/santacruz/modern/FirstUseNoticeTest.kt:privacyIsAvailableBeforeTermsAndNeverAcceptsThem

## Test Generation Notes

Cover failed terms persistence and terms-version upgrades, biometric invalidation,
backgrounding during prompts, unavailable browsers, bank security-question setup
and account switches during slow login. Verify request counts and erased private
state. Do not treat emulator biometric storage tests as owner-login validation.

- Home login entry, saved username preview, explicit biometric submission and cancellation of manual secrets: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:homeLoginOpensCredentialModalAndCancelDiscardsManualSecrets,homeSavedUsernameWaitsForDialogAndExplicitBiometricLogin

- The credential dialog remains reachable in all seven languages at normal and 150% text size, retaining input without requests: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:loginDialogFitsEveryLanguageAtNormalAndLargeTextWithoutRequests
