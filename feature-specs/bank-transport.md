# Bank Transport

## Summary

Implement the compatible bank wire protocol in native Kotlin within a fixed bank
HTTPS boundary, without bundling original-app code, libraries or assets. Debug and
Play builds exclude original credentials; the experimental sideload exception is
defined below.

## Behavior

Debug and Play-release live setup require independently issued bank integration credentials staged from
`BSC_BANK_INTEGRATION_CONFIG` as `bank-integration.json`. The legacy extracted
`client-config.json` is neither packaged nor loaded. Missing configuration fails
visibly before requests; its values are excluded from Git/reports/tool output.
It is distinct from personal credentials and cannot establish an authenticated
account. Research documents source-derived request contracts and verification limits.

Sign the original method, lowercased path/encoded query, exact JSON bytes where
required and device-derived key material. Preserve insertion order/form query
encoding and the empty-object body-digest behavior. Requests use only the fixed
HTTPS `mobile.bscenlinea.com.do:8443` bank origin. Reject foreign/credential-bearing
URLs; never follow redirects carrying private headers. Bank sessions stay memory-only. An automatic SII-TOTP challenge replay uses the challenge’s provisional token when supplied, preserving opaque challenge fields and the one-replay limit.

Transport uses platform hostname verification and scoped TLS configuration,
bounded connect/read timeouts, disabled response caching and response size limits:
4 MiB for JSON/text, 16 MiB for statement PDFs. Binary responses stay out of text
decoding/diagnostics. Protocol result codes/envelopes and challenge state, rather
than HTTP status alone, determine application results. Cancellation and session
generation checks prevent late responses from restoring private state.
JSON requests use `Accept: application/json, text/plain, */*` and
`Content-Type: application/json;charset=utf-8`. The authenticated Token BSC proof
check has a 120-second complete-request deadline, including connection, sending
and reading, matching the official app. Timeout and caller cancellation disconnect
the connection; the deadline reports a network timeout without retrying or
changing the pending enrollment. Other calls retain their existing socket limits;
PDF requests retain their PDF-specific Accept header.

Platform certificate-chain, validity and hostname checks apply without exceptions.
Expired certificates fail closed, including the bank certificate previously covered
by a development-only grace period. No alternate validation date, trust-all manager,
process-wide TLS modification or HTTP fallback is used.

Connection errors distinguish expired certificates, other TLS errors, DNS and
timeouts without exposing exception details. They do not automatically retry
authentication, code delivery or uncertain writes. Real-bank reads/writes cannot
silently fall back to fixtures.

## Entry Points

- [BankProtocol.kt](../app/src/main/java/com/santacruz/modern/network/BankProtocol.kt)
- [BankTransport.kt](../app/src/main/java/com/santacruz/modern/network/BankTransport.kt)
- [BankTls.kt](../app/src/main/java/com/santacruz/modern/network/BankTls.kt)
- [MobileBankClient.kt](../app/src/main/java/com/santacruz/modern/network/MobileBankClient.kt)
- [BankConnectionError.kt](../app/src/main/java/com/santacruz/modern/ui/BankConnectionError.kt)
- [API investigation](../research/API.md)
- [Retained public TLS evidence](../artifacts/bank-tls-2026-10-15.json)

## Subfeatures

### Diagnostic boundaries

Request/response models redact sensitive representations. Do not log credentials,
tokens, seeds, OTPs, full bank payloads or binary PDFs. Token enrollment, proof
checks and confirmation emit only an allowlisted step name, send/response stage,
HTTP status and numeric/SEC result codes to local diagnostics; arbitrary codes,
messages, URLs, session/customer/device identifiers and payloads are excluded.
Diagnostic failures cannot alter the operation or its uncertainty state. Opaque uncertainty markers
persist separately under the relevant operation contract.

### Evidence and external services

Signing/TLS compatibility does not prove personal authentication or transaction
eligibility. Browser handoffs, scanner modules and on-device translation models
have separate legitimate origins; the fixed bank-origin policy governs bank
transport rather than rewriting those external service contracts.

### Experimental sideload integration

The experimental `live` sideload variant is an explicit distribution exception:
it may stage the locally retained original shared configuration from a private
file outside the clean repository. Only that source set includes the staged
asset. The `.demo` distribution has neither integration assets nor Internet
permission. Debug/Play source sets cannot inherit sideload configuration or its
signing key. The exception changes no TLS, login, approval, token or confirmation
control, and establishes no bank authorization or owner-account compatibility.
See [DISTRIBUTION.md](../DISTRIBUTION.md) for packaging checks and procedures.

## Invariants

- Never bypass hostname/chain checks or accept arbitrary expired certificates.
- No historical certificate grace, alternate validation date or trust fallback is allowed.
- Connection failures never repeat an HTTP operation.
- Post-send failures retain uncertainty evidence for service-level protection.
- Signing configuration and personal secrets cannot appear in diagnostics/spec fixtures.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Signing, TLS and transport state belong to bank-api rather than the local money
or token-generator domain.

#### Status

Not covered

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Verify deterministic signing, fixed origin, bounded TLS exception and failure evidence.

#### Test cases

- Signing preserves exact path/query/body behavior and rejects unsafe URLs: app/src/test/java/com/santacruz/modern/network/BankProtocolTest.kt:getSignsLowercasePathAndEncodedQueryWithoutBodyDigest,postSignsExactJsonBytesAndConcatenatedUtf8SecretDeviceKey,emptyObjectSkipsBodyDigest,queryUsesInsertionOrderAndFormEncoding,signingRejectsForeignHostAndCredentialBearingUrls
- Diagnostic representations redact credentials: app/src/test/java/com/santacruz/modern/network/BankProtocolTest.kt:objectsNeverExposeCredentialsInToString
- Final-write failures preserve evidence rather than suggesting an unsent retry: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:signedFinalSubmitPreservesHttp500AndUnknownOutcomeEvidence,finalSubmitWhoseResponseArrivesAfterLogoutIsMarkedUnknown,preRequestMissingSessionNeverClaimsTransferWasSent
- Platform TLS/hostname validation remains in force and expiry fails without retry: app/src/test/java/com/santacruz/modern/network/BankTlsTest.kt:transportUsesPlatformTrustAndHostnameVerification,expiredCertificateFailureClosesConnectionWithoutRetry
- JSON response-size and redirect limits are exercised through the actual HTTPS transport with a controlled connection: app/src/test/java/com/santacruz/modern/network/HttpsBankTransportTest.kt:jsonResponseLimitCountsUtf8BytesAndClosesSuccessAndErrorStreams,redirectsNeverOpenAnotherConnectionOrForwardPrivateHeaders,unapprovedOriginsAreRejectedBeforeOpeningAConnection

- Official JSON headers and the proof deadline are enforced through the actual transport, including stalled sending, response headers/body and caller cancellation without retry: app/src/test/java/com/santacruz/modern/network/HttpsBankTransportTest.kt:officialJsonHeadersAndProofSocketTimeoutsArePreserved,completeDeadlineDisconnectsBlockedSendHeadersAndBodyWithoutRetry,callerCancellationDisconnectsWithoutBecomingANetworkTimeout
- The proof call retains its empty body and private session while selecting the complete deadline: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:proofCheckUsesPrivateSessionAndOfficialCompleteDeadline

- Token troubleshooting excludes payloads, messages, arbitrary codes and unrelated operations: app/src/test/java/com/santacruz/modern/network/TokenRequestDiagnosticTest.kt:diagnosticContainsOnlyAllowedStepsStatusAndResultCodes,arbitraryValuesAndMalformedPayloadsNeverEnterDiagnostics

- Actual token response diagnostics run before generic rejection handling; sink failures never change a result or retry the request: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:proofRejectionReportsOnlySanitizedMetadataBeforeThrowing,diagnosticSinkFailureCannotChangeTheBankResultOrCauseARetry

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Connection failures map to safe category-specific UI messages.

#### Test cases

- Expired-certificate and general connection errors remain distinct without detail leakage: app/src/test/java/com/santacruz/modern/ui/BankConnectionErrorTest.kt:expiredCertificateThroughAndroidHandshakeExplainsBankRenewal,expiredValidatorReasonDoesNotNeedExpiredExceptionCause,otherTlsFailuresDoNotClaimCertificateExpiredOrExposeDetails,dnsTimeoutAndOtherFailuresHaveDistinctSafeMessages

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Fake TLS failures verify safe login behavior. The existing public TLS probe contacts
the public server and is deliberately not declared as offline implementation coverage.

#### Test cases

- Failed TLS login explains the blocked attempt without retry or OTP delivery: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:expiredBankCertificateExplainsBlockedLoginWithoutRetryOrOtpDelivery
- Missing independent integration credentials prevent login and saved-credential unlock through the actual asset loader: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:absentIntegrationConfigurationPreventsLoginAndBiometricUnlock

## Test Generation Notes

Use retained public certificate fixtures and injected times for expiry boundaries;
never replace global trust defaults. Test one millisecond before, exactly at and
after the deadline,
missing intermediates, generic Android path errors and revoked/foreign leaves.
Use fake transports for banking state. Live public TLS observations are dated
evidence and cannot certify future certificates or private-account workflows.
