# App BSC API investigation

Investigated 2026-10-14 UTC. Scope: original Android package, its bundled web application, network protocol, public data, and personal-account workflows. No personal credentials were submitted, no account data was requested, and no banking transaction or device enrollment was performed by this investigation.

## Evidence and provenance

The requested package is Banco Multiple Santa Cruz's **App BSC**, package `dom.com.santacruz`. Google Play HTML was retrieved directly and preserved at `apk/play.html`. Google Play does not expose a public anonymous APK download URL, so the binary was obtained from Aptoide's exact-package metadata and CDN.

| Item | Evidence |
| --- | --- |
| Source listing | https://santa-cruz-banco-multiple-santa-cruz.en.aptoide.com/app |
| Source metadata | https://ws75.aptoide.com/api/7/app/get/package_name=dom.com.santacruz |
| Download | `apk/dom.com.santacruz-2.0.11.apk` |
| Android version | `2.0.11`, version code `20075` |
| Size | 36,784,528 bytes |
| SHA-256 | `2ad237fe420e4eb12262ffcc0cee11ea1b1e77f64350b2e3d359abed6f32c00a` |
| MD5 | `51cad3658752486fdcc0631644062c46`, matched source metadata |
| Locally verified signer SHA-1 | `EF:4B:69:5E:73:CA:07:74:81:A7:B1:52:65:65:D6:E8:5B:77:A8:F0` |
| Locally verified signer | `CN=ICBanking, OU=Banking, O=Infocorp, L=Montevideo, ST=Montevideo, C=UY` |
| Source's validation claim | Google Play third-party validation and matching market signature, 2026-07-14 |
| APK manifest | `apk/jadx/resources/AndroidManifest.xml` independently confirms package/version |
| Full provenance | `apk/provenance.json` and `apk/aptoide_api.json` |

Aptoide's validation claim alone does not prove that the binary matches today's Google Play download. Independent local `apksigner verify --verbose --print-certs` succeeded for APK Signature Schemes v2 and v3 and verified a Google Android source stamp. The signer SHA-1/DN match Aptoide metadata; signer SHA-256 is `4c1fe8283768396923b310ae452854545df386972e98d9e490f391954e5158a4`. Source stamp signer is `CN=Android, OU=Android, O=Google Inc., L=Mountain View, ST=California, C=US`, SHA-256 `3257d599a49d2c961a471ca9843f59d341a405884583fc087df4237b733bbd6d`. Evidence: `apk/signature-verification.txt`. This verifies the downloaded binary's signatures and source stamp; it does not assert this is the latest Play build available to every device today.

The binary was unpacked for static inspection. JADX 1.5.6 decoded native sources/resources; it reported 35 decompilation errors across 6,453 units, so native coverage is incomplete. The principal banking client is not native Java: it is **AngularJS + Apache Cordova + Bootstrap**, implemented by Sistemas Integrados de Informática, with Infocorp-related signing identity. See `apk/native-findings.md` for native versions, permissions, TLS/pinning scope and limitations.

The original bundled client is `apk/extracted/assets/www/SIIMobileApp.min.js` (5,074,707 bytes). Its obfuscated string table was decoded statically: 14,488 literals, numeric rotation 218, decoder offset `0xD2`, 77,834 literal calls replaced. No application code was executed for this operation. Readable, credential-redacted evidence is `apk/analysis/SIIMobileApp.deobfuscated.js`; `deobfuscation.json` records the method. The obsolete decoder table and embedded credential expressions are omitted from that derivative. Raw forensic assets remain local and are not production source.

An AST inventory found 454 HTTP action definitions, 303 with statically resolved URLs, and 265 unique resolved method/URL pairs. `apk/analysis/endpoints.json` records action, route/expression, response-shape hints and source line. Presence in a shared bundle does not prove a feature is enabled for every customer.

## Verification status

| Contract | Evidence status |
| --- | --- |
| API hostname, TLS connectivity | Confirmed by HTTPS requests |
| HMAC signing, anonymous init | Confirmed: one signed anonymous init returned HTTP 200, `Code="0000"`, `Data.Token` |
| Anonymous token and signed GET | Confirmed: same anonymous session fetched FAQ, HTTP 200 |
| FAQ response | Confirmed: 7 groups and 89 FAQs, schema below |
| Exchange-rate endpoint | Route confirmed statically; signed read returned HTTP 500 / `W9914`; no rate data obtained |
| Password login, challenge response, device enrollment | Contract recovered from code; no personal login executed |
| Accounts, history, beneficiaries | Routes and consuming fields recovered from code/views; authenticated response not sampled |
| Transfer/payment preflight and execution | Payloads recovered from code; neither endpoint called |
| Desktop banking | Separate browser contract; inspected public assets only, see `public/desktop/public-form-audit.json` |

Read-only unsigned probes are recorded in `apk/analysis/public-read-probes.json`. Signed anonymous/public probes are recorded in `apk/analysis/signed-public-probes.json`. Evidence stores schemas and status fields, never session tokens, signatures, credentials or cookie values.

## Transport and authentication

```text
Origin:       https://mobile.bscenlinea.com.do:8443
Bank API:     /wsapp/api/v1/
Auth API:     /auth/api/auth/
Desktop UI:   https://mobile.bscenlinea.com.do/onlinebanking  (HTTPS port 443)
```

The packaged configuration enables `HttpHMACInterceptor` and `HttpAuthHeaderInjector`. It disables RSA payload encryption and the optional JWT interceptor (`enableRSAEncription=false`, `SII_JWT_ENABLED="false"`). Therefore this version sends compact JSON bodies over TLS and signs requests using HMAC; do not implement the dormant JWT/RSA paths as its active protocol. Evidence: readable bundle lines 103895, 104162–104177, 114375, 119890.

Required request headers:

```text
Accept: application/json
Content-Type: application/json;charset=utf-8
language: es-do
deviceID: stable client device ID
Authorization: hmacauth {appId}:{signature}:{epochMillis}:{nonce}
X-SII-Authorization: {anonymous-or-private-Token}  # absent for initAnonymous
```

The `language` value comes from user/device language. The configured default is `es-do`; the UI supports Spanish and English. The timeout is 120,000 ms. `deviceID` is also part of HMAC key derivation and must remain consistent with the login/enrollment device ID.

### Exact HMAC construction

Evidence: `SIIMobileApp.deobfuscated.js` lines 114375–114503. Parameters must preserve insertion order for this signer. This is the shipped algorithm, including its historical MD5 body digest:

1. Let `entity` be `{}` for GET, otherwise `request.data || {}`.
2. Serialize `entity` with compact JavaScript `JSON.stringify` semantics. Do not add whitespace or reorder fields between signing and sending.
3. `bodyDigest = ""` when serialized entity is exactly `{}`; otherwise `Base64(MD5(UTF8(serializedEntity)))`.
4. Start with `new URL(request.url).pathname`, replacing the first `//` with `/`.
5. For GET with `request.params`, append `?` and `URLSearchParams(params).toString()`. The client appends keys in object insertion order; spaces encode as `+`. Then lowercase the entire pathname/query, including parameter values. URI spelling/query order remain protocol-sensitive; include the same effective parameters when computing the signature.
6. `epochMillis = Date.now()` as a decimal string. The client nonce is an uppercase base-36 random string. A compatible client can use cryptographically random uppercase alphanumeric values.
7. `canonical = appId + UPPERCASE(method) + lowercasePathAndQuery + epochMillis + nonce + bodyDigest`, with **no separators**.
8. `hmacKey = UTF8(signingSecret + deviceID)`, string concatenation. Do **not** Base64-decode `signingSecret`.
9. `signature = Base64(HMAC-SHA256(UTF8(canonical), hmacKey))`.
10. Send `Authorization: hmacauth appId:signature:epochMillis:nonce`.

The publicly distributed APK embeds shared client configuration separate from personal passwords, user-specific device tokens and session tokens. Under the user's personal compatible-client request, that configuration was extracted locally to `apk/analysis/client-config.json` with mode `0600`. It must remain ignored and absent from documentation, logs and public source control. Reproducible extraction: `python3 research/apk/analysis/extract-client-config.py`; this parses only literals/string lookups/`atob` terms and does not evaluate application code. Native code should retain all bank login, device and challenge controls. Authorization to inspect a personal account does not establish ability to validate that account without its owner's interactive login.

### Anonymous initialization

`POST /auth/api/auth/initAnonymous`

```json
{
  "AppId": "<local client app ID>",
  "UserName": "Anonymous",
  "DeviceModel": "<device model>",
  "DeviceID": "<stable device ID>",
  "DeviceType": "<manufacturer>-<model>"
}
```

The header injector lazily requests this anonymous session when no private/public token exists, then retries the original request with `X-SII-Authorization`. The init route itself is excluded from token injection. Evidence: lines 119890–119965 and 197660.

**Observed quirk:** successful anonymous initialization returned `Code="0000"`, `Message="OK"`, `Success=false`, and a nonempty `Data.Token`. A client must use the endpoint-specific success contract, not reject this response solely on `Success=false`.

Observed response envelope:

```json
{
  "Code": "0000",
  "Message": "OK",
  "Description": "<string>",
  "Success": false,
  "MessageDetail": {},
  "Data": {
    "Token": "<session token; never log>",
    "DeviceToken": null,
    "SessionTimeout": "<number>",
    "isDeviceSecure": "<boolean>",
    "IsPersonalUser": "<boolean>",
    "AuthSuccess": "<boolean>",
    "mustValidateInsecureLogin": "<boolean>",
    "mustChangePassword": "<boolean>",
    "ShowTokenMediaOption": "<boolean>",
    "totpIsEnabled": "<boolean>",
    "hasTotpEnrolled": "<boolean>",
    "IsTOTPAssociatedWithDeviceId": "<boolean>",
    "Menu": null,
    "Medias": null,
    "pendingDeviceInfo": null,
    "customerInformation": null
  }
}
```

The full type-only response is in signed probe evidence. Anonymous data is not authenticated customer data.

### Personal username/password login

`POST /auth/api/auth/init/` — note the trailing slash and that ordinary password login uses `init`, not `initLogin`.

```json
{
  "AppId": "<local client app ID>",
  "Password": "<user-entered password>",
  "deviceID": "<stable device ID>",
  "deviceModel": "<device model>",
  "applicationVersion": "<client/application version>",
  "deviceType": "<manufacturer>-<model>",
  "OSVersion": "<platform value>",
  "phoneNumber": "",
  "latitude": "",
  "longitude": "",
  "UserName": "<user-entered personal username>"
}
```

Exact field casing is shown. Native `org/apache/cordova/device/Device.java` confirms the original `applicationVersion` is the Android OS release (`Build.VERSION.RELEASE`) and `OSVersion` is the platform name (`Android`); despite their misleading names, preserve that mapping. Its device UUID is `Settings.Secure.android_id`. A replacement app has its own app/signing-scoped device identity and should expect enrollment. The original permits blank coordinates when permission, location or timeout fails. Evidence: lines 151544–151683.

Password-login success is `Code="0000"` with `Data.Token`, subject to the pending approval/device/security-question states below. The original redirects `completeChallengeQuestion=true` to security-question setup before normal account navigation (line 151843); it does not use `AuthSuccess` as the ordinary successful-login gate. `requestToken` and `requestUserNamePassword` appear in server schemas but their distinct behavior was not established. Do not infer that an intermediate token grants full access. Other useful fields read by the app include `DeviceToken`, `analyticId`, `Menu`, `IsPersonalUser`, `isDeviceSecure`, `allowTransaction`, `mustChangePassword`, `mustValidateInsecureLogin`, `SessionTimeout`, `CustomerCif`, `customerId`, `customerInformation`, `Medias`, `Mobiles`, `hasTotpEnrolled`, and `homeLandingPage`. These names come from code, not an authenticated sample. The menu is server-controlled; it determines visible permissions and navigation.

The original stores the private response in memory (`AUTHMEMORY.auth`) and public response separately (`publicAuth`). Browser builds use session storage instead. `DeviceToken` is kept as `PreviewSesToken` for subsequent biometric/PIN login. No explicit banking-cookie contract was found in this client; the API uses custom token headers. Probe evidence records any cookie names, not their values.

`POST /auth/api/auth/initLogin` supports biometric login with fields including `AppId`, `UserName`, empty `Password`, `deviceID`, `Language`, `DeviceModel`, `DeviceType`, empty `Pin`, `applicationVersion`, `PreviewSesToken`, `AuthMecanismMethod="TOUCHID"`, `OSVersion`, empty `phoneNumber`, coordinates and `deviceDetails`. A new app must enroll its own device/biometric credentials; it cannot claim compatibility by copying a different app's saved device token.

### Challenges, OTP and contracts

Evidence: lines 108830–108920, 109155–109675. For `Code="SEC-0001"` or `SEC-0002`, the response `Data` is a challenge, with `__type`, `__challengeId`, `__challengeIdExt`, `__challengeContent` and other opaque server fields.

The original keeps the exact original request and endpoint, sets `body.challenge` to the returned challenge, and repeats the same request after signing the new body. Single-answer mechanisms put the same answer/OTP in both `__answerChallengeId` and `__answerChallengeIdExt`. **Combined question/token challenges preserve two distinct values:** question answer in `__answerChallengeId`, token in `__answerChallengeIdExt`. The controller copies one into the other only when a value is missing; the replacement requires both for the combined type. Preserve all other challenge fields. This is not a separate universal verify endpoint. See [extended authentication evidence](API-AUTH-EXTENDED.md) for the source mapping and original view inconsistency.

Types handled include `SOFT_TOKEN`, `CHALLENGE-SOFT_TOKEN`, `SOFT-TOKEN-AGILISA`, `SYMANTEC-TOKEN`, `CHALLENGE-TOKEN`, `SOFT-TOKEN-SBANKING`, `SYMANTEC-SOFT-TOKEN`, `QUESTIONS`, `CHALLENGE-QUESTIONS`, `SII-TOTP`, and `CHALLENGE-QUESTIONS-PLUS-TOKEN`. Unknown challenge types must remain unsupported or display the bank's requirements, not silently proceed.

When token delivery is offered:

- `GET /wsapp/api/v1/customer/GetCustomerAllowedMedias?motive=<current state>` returns an object with `Medias`. Media entries use `ShortName`, `ContactInfos`, and server-owned contact identifiers.
- `POST /wsapp/api/v1/device/askToken` uses `{mechanismType,media,mobileId:0,contactInfo:"",contactInfoValue:"",motive}` for a medium without contact options. `motive` becomes `NEW_DEVICE` during untrusted-device login.
- The response replaces `challenge.__challengeId` and `challenge.__challengeIdExt`. Contact-specific variants require the corresponding server-provided option; do not invent contacts.
- `SII-TOTP` uses legitimately enrolled user-specific TOTP settings. Packaged code defaults to 6 digits, SHA-1, 30-second step; the enrolled response can override settings. No user TOTP secret was obtained.

`Code="SEC-0003"` invokes a contract UI. The generic handler fetches `GET /wsapp/api/v1/digitalWallet/GetContract` (response `Contract` HTML), then after user acceptance calls `POST /wsapp/api/v1/digitalWallet/RecordSignedContract` with `{}`. It repeats the original request with `challenge = original response.Data` preserved as an opaque object. The shipped controller continues even on contract-record error; a replacement must stop on failed acceptance rather than reproduce that behavior. Evidence: lines 109436–109483, 192927–192950.

`Code="0003"` or `Data.mustChangePassword=true` triggers forced password change. Auth route: `POST /auth/api/auth/changepassword`; a separate authorizer change route exists. No password change was attempted.

### Untrusted device and pending approval

Evidence: lines 151698–151743 and 190405–190474.

After successful auth, if `Data.isDeviceSecure=false`, the original calls `POST /wsapp/api/v1/device/enrollment` with:

```json
{
  "languaje": "<language; original misspelling>",
  "deviceID": "<stable device ID>",
  "enrollmentToken": "",
  "phoneNumber": "",
  "deviceModel": "<model>",
  "applicationVersion": "<version>",
  "deviceType": "<manufacturer>-<model>",
  "OSVersion": "<platform>"
}
```

This is a real device-binding mutation, not a read-only login query. A replacement should show the user the enrollment action and wait for their confirmation. If `availableOnline=false`, the original shows a pending/new-device state. Otherwise it signs out and repeats password login. `Code="9934"` also navigates to a pending device-link page; the server provides `Data.pendingDeviceInfo.timeLeftPendingDeviceHoursLabel` (UI fallback: 8 hours).

If successful login has `mustValidateInsecureLogin=true`, the app polls `POST /auth/api/auth/checkInsecureLogin` every 10 seconds, maximum 200 seconds, and proceeds only when response `Status="TRUE"`. This is a post-login approval state, not proof password login is ready to reveal account data.

Other device routes present: `askTokenMobile`, `enrollmentWithMobile`, `pushenrollment`, `asignDevicePIN`, `asignDeviceGadgetPIN`, `enabledDeviceTouchId`, `gadgetEnrollment`, and `delete`. They were not called.

### Session expiration and logout

`POST /wsapp/api/v1/home/signOut` signs out. The app clears private token/memory after success or error. The expiry controller uses server `SessionTimeout` in minutes, falling back to 30 if missing, with a warning before expiry. On resume it checks session age. Keep private tokens memory-only, clear them on logout/expiry, and never present demo balances as live-account results when a request fails.

## Public data routes

All routes below use `/wsapp/api/v1/` and the ordinary signer plus anonymous token. Route definitions: lines 198820–199030; exchange-rate resource lines 198365–198390.

| Method | Relative route | Result shape / notes |
| --- | --- | --- |
| GET | `home/getFAQ` | **Live verified** object `{groups:[{description,groupName}],faqs:[{question,answer,groupName}]}` |
| GET | `home/getNews` | Array; views use `outStandingNews` and article properties |
| GET | `home/contactUs` | Array |
| GET | `home/getBanners` | Array, client filters/transforms placement |
| GET | `home/getATMBranches` | Array; supports latitude/longitude, zero coordinates for all locations |
| POST | `home/atm/near` | Array; location query |
| POST | `home/branches/near` | Array; location query |
| GET | `home/offers/categories/:id` | Array |
| GET | `home/offers/category/:id` | Array |
| GET | `home/addresses/merchant/:id` | Array |
| GET | `home/getCountries` / `home/getCities` | Arrays |
| GET | `home/getLoanCalculatorInfo` | Array |
| GET | `rate/getExchangeRate` | Array by code; **live read failed HTTP 500 `W9914`** |

Public product requests (`home/requestNewProduct`) are POST mutations and were not tested. Shared bundled modules also include loans/onboarding, but their enablement cannot be inferred solely from presence.

## Personal account reads

Evidence: resource lines 199573–199670; consuming history controller lines 184740–185160; bundled `app/module/showAccountHistory` views.

| Method | Relative route | Expected shape |
| --- | --- | --- |
| GET | `summary/accountsStats` | Object |
| GET | `summary/summary/accounts` | Array; repeated `summary` is literal packaged route |
| GET | `summary/accountList` | Array; payer/account-list form data |
| GET | `summary/summary/account/detail/:id` | Object |
| GET | `account/searchTransactions` | Object with `transactions` and `maxResults` |
| GET | `account/getRecentTransactions` | Object; credit-card history variant |
| GET | `account/getStatementDates` | Array |
| GET | `account/getCreditCardStatementDates` | Array |
| GET | `account/getCreditCardStatement` | Object |
| GET | `account/getAccountStatementDownloadFile` | PDF/file, account/date parameters |

Summary views consume `accountNumber`, `accountType`, `accountCurrency`, `alias`, `productName`, `maskedNumber`, `currentBalance`, `availableBalance`, `duePayment`, `openAmount`, and `functions.{showPaymentButton,showTransferButton}`. Transfer payer lists instead use `number`, `currency`, `typeShortName`, `alias`, `maskedNumber`, `availableBalance`; keep these distinct DTOs or map deliberately.

History query keys, in original construction order:

```text
accountNumber=<owned account identifier>
recordsPerPage=10
pageNumber=0                       # zero-based
startDate=<date>
endDate=<date>
```

Credit-card queries add `isPostDueTrans` and optional `searchType="STATEMENT"`. The default date range is 30 days. Dates in the controller are JavaScript Dates; precise query serialization/canonicalization must be confirmed for the chosen client date format. `SII_WS_OUT_DATE` uses the configured `WS_OUT_DATE` locale date format for explicit transfer dates. Numeric account identifiers are historically parsed as integers in transfers; preserve bank-returned identifiers and avoid loss of leading zeroes during general display/storage.

History response consumer expects:

```json
{
  "transactions": [
    {
      "postedDate": "<date>",
      "effectiveDate": "<date>",
      "description": "<string>",
      "type": "DEBIT or CREDIT",
      "amount": "<number>",
      "referenceNumber": "<identifier>",
      "checkNumber": "<optional>",
      "enableClaimRequest": "<optional boolean>",
      "allowSplit": "<optional boolean>",
      "hasImage": "<optional boolean>"
    }
  ],
  "maxResults": "<number>"
}
```

The UI derives page count from `ceil(maxResults/recordsPerPage)`. None of these authenticated fields has been verified against a real account response.

## Beneficiaries, transfers and payments

Evidence: routes lines 199122–199493; shared transaction controller lines 187607–189300; own/third-party route configuration lines 189973–190090.

Transfer/payments share a three-stage workflow: server-provided payer/payee data → `checkTransaction` preflight and review → explicit user confirmation → `submitTransaction`, possibly challenged → receipt. UI must show bank-calculated fees, taxes, currency/rate, recipient and debit amount before submitting. Challenge replay must preserve the exact reviewed transfer; a timeout after submission is an unknown outcome requiring reconciliation, not safe automatic resubmission.

### Beneficiary/context routes

`GET payee/getMyAccountsPayees` returns `{Accounts:[...],Payees:[...]}` for own transfers. `getAccountsThirdPartyPayees` is the same-bank beneficiary context; `getInterbankingPayees` is other-bank context. Objects consumed by forms include `number`, `currency`, `alias`, `maskedNumber`, `availableBalance`, `payeeType`, and possibly `contractNumber`, `JoinToAccount`, `name`, `email`.

Other reads include `getCreditCardPayees`, `getLoanPayees`, `getBankPayeesList`, `getBillPayeesList`, `getInterbankingPayees/list`, `getWirelessPayeesList`, `getInternacionalBeneficiaries/list`, `getSIPPayees`, `getWirelessPayees`, `getServiceBalance`, `getBillBalance`, `getLoanBalance`, and payment metadata `payments/getCurrencyList`, `getAccountTypeListTransfers`, `getBankList`.

POST beneficiary routes include `payee/validatePayeeMobile`, `validatePayee`, `addPayee`, `addPayees`, `editPayee`, `editPayeeInterbanking`, `editPayeeWireless`, `deletePayee`. Validation payloads can contain `{PayeesInfo:{payeeType,contractNumber,currency}}`; validation may reveal customer identity and must be restricted to the owner's intended recipient. No validation, adding, editing or deletion was tested.

### Transaction type constants

| Workflow | Packaged transaction type |
| --- | --- |
| Own accounts | `TRANSFER` |
| Same-bank third party | `THIRD-PARTY-PAYMENT` |
| Other local bank | `TRANSFER_LBTR_SEND` |
| International | `TRANSFER_INT_SEND` |
| Regional SIP | `TRANSFER_LBTR_SIP_SEND` |
| Credit card | `PAYCREDITCARD` |
| Loan | `PAYLOAN` |
| Utility/service | `PAYSERVICE` |
| Taxes | `PAYTAX` |
| Express payment | `PAYEXPRESS` / module-specific `PAYSERVICE-EXPRESS` |
| Airtime | `AIRTIME_RELOAD` |
| Donations | `DONATIONS_TRANSFER` |
| Stock market | `STOCK_MARKET_LBTR_SEND` |

These are concrete route-config constants, not an assertion every type is enabled for the personal account.

### Tax payments

Static original-client evidence: redacted bundle lines 168597–168637 (route),
199241–199246 and 199277–199281 (HTTP methods), 189321–189374 (validation),
189251–189274 (resolved destination); `module/paymentsIndividualTaxes/taxes.html`
(authority/reference controls, fixed amount), shared check/submit at 188443–188469
and 188690–188778. Rechecked against the retained local research archive; no
original code, assets or credentials are copied into application/test inputs.

- `GET payee/getPayTaxInfo`: `Accounts` and `Companies`. Company fields used by
  the original form: `id`, `name`, `shortName`, `currency`, `nicLabel`, `minDigits`,
  `maxDigits`, `allowLetters`.
- `POST payee/getTaxBalance`: `{PayeesInfo:{payeeType:"BILLER",companyID:<numeric
  selected id>,contractNumber:<exact entered reference>,currency:<company currency>}}`.
- Response `PayeesInfo` supplies `contractNumber`, `currency`, `balance`,
  `customerName`, `dueDate`. The original sets ad-hoc `payeeID=0`, `payeeType=GL`,
  resolved `payeeNumber`, company ID and the returned positive balance. The user
  does not choose an arbitrary amount in the tax form.
- `checkTransaction` includes `transactionType=PAYTAX`, `actionName=PAYTAX`, the
  actual bank payer, validated destination/currency, amount, `companyServiceID`
  and original entered `contractNumber` for ad-hoc ID zero. Standard submit
  partitions reviewed transaction and payee fields; lookup is never a payment.
- Token delivery uses the originating `PAYMENTS_INDIVIDUAL_TAXES` motive.

Native support follows this source-established contract with synthetic transport
and UI fixtures. Current account eligibility and authenticated response shapes
still require owner validation; no tax lookup or payment was sent to the bank.

### Preflight

`POST /wsapp/api/v1/payments/checkTransaction`

```json
{
  "transactionType": "TRANSFER",
  "accountFrom": "<number>",
  "amountFrom": "<number>",
  "payeeID": "<number>",
  "payeeNumber": "<number or string>",
  "payeeType": "<bank-returned payee type>",
  "payeeCurrency": "<bank-returned currency>",
  "amountTo": "<number>",
  "intertradeNumber": ""
}
```

International preflight adds `swiftCode`; ad-hoc contract payment adds `contractNumber` when `payeeID=0`; certain payments add `actionName` and `companyServiceID`. Form numbers above denote types, not literal strings to send. Original code casts `accountFrom` and `payeeID` with `parseInt`, and amounts with `Number`.

The controller merges the bank's preflight response into a separate review model. It consumes fees, taxes, exchange rate, `networks` choices and `commissionAmount`. Preserve the returned quoted values. Preflight response has not been sampled on a real account.

### Execute

`POST /wsapp/api/v1/payments/submitTransaction`

```json
{
  "transactionInfo": {
    "transactionType": "TRANSFER",
    "transactionDate": "<reviewed date>",
    "isSchedule": false,
    "isWireless": false,
    "accountFrom": "<owned account ID>",
    "amountFrom": "<quoted number>",
    "taxAmountFrom": "<quoted number>",
    "amountTo": "<quoted number>",
    "taxAmountTo": "<quoted number>",
    "exchangeRate": "<quoted number>",
    "electronicTaxAmount": "<quoted number>",
    "electronicTaxPercent": "<quoted number>",
    "commissionAmount": "<quoted number>",
    "comment": "<user note>",
    "approveRequired": false,
    "networkCode": "<selected bank-returned network>",
    "moneyMarketTermId": "",
    "intertradeNumber": ""
  },
  "payeeInfo": {
    "companyServiceID": "",
    "payeeNumber": "<recipient ID>",
    "payeeType": "<bank-returned type>",
    "payeeCurrency": "<bank-returned currency>",
    "alias": "<recipient label>",
    "name": "<recipient name>",
    "email": "",
    "saveForLater": "<form value>",
    "payeeID": "<recipient ID>",
    "swiftCode": "",
    "identificationType": "",
    "identificationNumber": ""
  },
  "coords": {}
}
```

The original fills the matching fields from form data first, then from the preflight review model. Optional recurrence adds `scheduleInfo` with the selected recurrence settings. A challenge response adds `challenge` to this same envelope and repeats the same route only after the user answers.

Receipt consumers use `transactionID`, `transactionDate`, amounts and other server receipt data. `payments/sendReceipt` sends a receipt; it is a separate mutation. The receipt send payload is `{transactionID,mediaType:"email",mediaInfo:<user-selected address>}` (line 189145). The reconciliation/idempotency contracts remain unverified. Never fabricate a transaction ID or state that a transfer completed when it did not.

## Native security and integration limits

`apk/native-findings.md` records effective manifest and source evidence:

- Min SDK 26, target/compile SDK 35; Cordova Android 11 and Cordova JS 6.1.0.
- Manifest disables backup and cleartext traffic, with no `networkSecurityConfig` or debuggable flag.
- Retained Cordova configuration has an insecure file-access mode; a replacement native app should not replicate it.
- Certificate pinning is proven inside a Thales token-provisioning SDK, not proven for the banking API WebView. Do not claim the main host was pinned or bypassed.
- Biometrics use Android Keystore. User-specific tokens/settings are different from shared client signing configuration.
- A Thales plugin logs token-related argument arrays; replacement code must not log bank tokens or personal credentials.

The official desktop portal is a separate ASP.NET MVC browser flow, not an unsigned equivalent of these mobile routes. Public form evidence shows `POST /onlinebanking/Welcome/LogOnPersonal?Length=7`, CSRF `__RequestVerificationToken`, browser fingerprint `fp`, reCAPTCHA v3 `captchaTokenV3`, coordinates, `UserName`, and `Password`. Browser login should retain the bank's own CAPTCHA/session/device controls. Public desktop assets do not establish an authenticated native API contract or automatic account scraping path.

## What a replacement can honestly claim now

The downloaded app and its workflows/API have been investigated. A compatible native transport can implement the **verified** shared signer, anonymous handshake and FAQ requests, while using the recovered personal login, device/challenge and account/transaction contracts. Real personal-account integration still requires the owner to log in interactively, satisfy the bank's device/OTP requirements, and verify responses against that account. No successful personal login, account retrieval, device registration, OTP, transfer or payment has been established by this investigation. Keep that verification gap explicit until completed.

## Native statement/PDF implementation — 1.9.0

Read-only static contract from retained APK 2.0.11:

- `SIIMobileApp.deobfuscated.js:185207` / `185224`: GET
  `account/getCreditCardStatementDates` / `account/getStatementDates`, with the
  selected bank `accountNumber`. Fields: `DateStart`, `DateEnd`, `PostDueDate`,
  `ExportStatement`. The original selector (`185310`) excludes post-cutoff rows;
  the download action is present only for `ExportStatement` in
  `app/module/queryBankDetail/products/history/statementsDates.html:22`.
- `185128–185167`: parses the bank period dates, then formats download parameters
  using `inputTypeDate`; the bundled locale defines this as `yyyy-MM-dd` (`84867`).
- `199679–199723`: `getAccountStatementDocument` downloads GET
  `account/getAccountStatementDownloadFile?accountNumber=...&startDate=...&endDate=...`.
  The same helper is used for deposit and credit-card statement periods. It passes
  the private session, language and device headers to the native file handler.
  The replacement additionally uses the existing compatible GET request signature.
- The original opens the resulting `application/pdf` in an external reader. The
  replacement uses Android's [PdfRenderer](https://developer.android.com/reference/android/graphics/pdf/PdfRenderer)
  for a private native preview and exposes an export copy only through an explicit
  share action. Protected files remain intact for a compatible external reader.

The replacement accepts only an account from the current summary and a period
object issued by the latest catalogue read. It preserves ISO date-only values and
converts timestamps to Dominican banking calendar dates. No arbitrary range,
masked card identifier, user-supplied URL, HTML page or JSON response can become
a statement PDF. Limits are 600 returned periods, 16 MiB per PDF and 200 preview
pages. Large/protected valid PDFs can still be explicitly shared. Catalogues,
session cancellation and ownership are tested with fake transports; Android tests
use synthetic plain/password-protected PDFs generated from fixture.ps. No real
account statement was fetched during implementation. Actual current server
eligibility, formats and document availability remain unverified.
