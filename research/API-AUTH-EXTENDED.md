# Extended authentication challenge contracts

Static evidence from the downloaded `dom.com.santacruz` Android 2.0.11 APK. No personal login, SMS/email send, device enrollment, TOTP enrollment or monetary request was made during this work. Values below are field names or synthetic examples, never real credentials, challenge IDs, seeds or tokens.

## Combined question and token

The original resolver recognizes `Data.__type = CHALLENGE-QUESTIONS-PLUS-TOKEN` and opens `app/commons/modals/CHALLENGE-QUESTIONS-PLUS-TOKEN.html`. Its data model separates these fields:

| Server content | User input | Original view |
| --- | --- | --- |
| `Data.__challengeContent` | `challenge.__answerChallengeId` | Required text answer, maximum 100 characters |
| `Data.__challengeContentExt` | `challenge.__answerChallengeIdExt` | Required numeric security code, maximum 6 digits |

Evidence: `research/apk/extracted/assets/www/app/commons/modals/CHALLENGE-QUESTIONS-PLUS-TOKEN.html:12`; readable bundle `research/apk/analysis/SIIMobileApp.deobfuscated.js:109572` dispatches this view. The generic challenge controller reads the complete response `Data`, preserves its opaque fields and returns that same object after filling answers. Its final normalization only copies one answer into the other when a field is missing (`109279`–`109299`). The original response handler repeats the original request with `body.challenge` replaced by the returned object (`109625`). Login and device enrollment therefore repeat their own endpoint; neither becomes a distinct universal token-verification request.

The combined view contains an `ng-change` assignment that overwrites the question answer when its token input changes. That contradicts the view's two separately labeled bindings. The replacement preserves the independent question/token values rather than reproducing that assignment. This is an inference about the intended wire contract from the two bindings and the controller's preservation of both populated fields; no authenticated combined response has been sampled to verify server behavior.

The compatible native API now exposes:

```kotlin
suspend fun answerChallenge(answer: String, acceptedContract: Boolean = false): LoginResult
suspend fun answerChallenge(questionAnswer: String, tokenAnswer: String): LoginResult
```

The one-answer method retains its behavior for ordinary supported scalar challenges. It rejects combined challenges with `COMBINED_ANSWER_REQUIRED`, retaining the pending challenge so the owner can fill both inputs. The combined method requires a nonblank question answer within 100 characters and a numeric code of one to six digits, matching the source's required/max-six constraint. The bank still checks the actual valid code and any stricter requirement communicated in its prompt. Leading zeroes remain intact. It sends:

```json
{
  "challenge": {
    "__type": "CHALLENGE-QUESTIONS-PLUS-TOKEN",
    "__challengeId": "<bank-owned question challenge ID>",
    "__challengeIdExt": "<bank-owned token challenge ID>",
    "__challengeContent": "<bank question>",
    "__challengeContentExt": "<bank token instructions>",
    "__answerChallengeId": "<question answer>",
    "__answerChallengeIdExt": "<security code>",
    "otherOpaqueBankFields": "<preserved unchanged>"
  }
}
```

This fragment is added to the exact pending login/enrollment body and endpoint, with a newly calculated request signature. It does not remove or replace other bank challenge data. Successful token delivery is not successful login or successful enrollment. Only the bank's subsequent response can advance the state. A renewed `SEC-0002` challenge replaces the old opaque challenge object and prompts before another explicit owner submission.

`LoginResult.Challenge` has optional `tokenPrompt` and optional `BankChallengeMetadata`. Metadata contains type, question/token prompts, whether the challenge is combined and whether its mechanism is supported. Its string representation redacts prompts. Unknown mechanisms remain explicit and cannot trigger guessed answer submission or token delivery. Contracts are not accepted through a boolean; the bank's actual contract workflow remains required. No TOTP seed or liveness check is synthesized.

## Delivery methods and contact selection

The original challenge controller does not automatically call `askToken` on entry. For an untrusted device it reads `Medias` from the bank's provisional auth data. For a trusted session it reads `GET /wsapp/api/v1/customer/GetCustomerAllowedMedias?motive=<UI state>`. `ShowTokenMediaOption=false` suppresses those choices.

Selecting a non-`TOKEN` medium calls `requestTokenVia`. Only the branch where `ContactInfos` exists and is an empty array calls the original `POST /wsapp/api/v1/device/askToken` helper. The exact payload is:

```json
{
  "mechanismType": "<current bank challenge __type>",
  "media": "<bank-offered ShortName>",
  "mobileId": 0,
  "contactInfo": "",
  "contactInfoValue": "",
  "motive": "<original UI state>"
}
```

Evidence: readable bundle `109309`–`109351`; view `SOFT_TOKEN_V2.html:22`. The global helper is type-agnostic, so it can submit the combined mechanism name when the bank offers a delivery method. The combined view itself does not include the delivery picker. The replacement may expose the same server-offered methods through its explicit send-code action; it never assumes that SMS/email has already been sent.

For password login and the original in-login device-enrollment stage, UI state is `login`. It becomes `NEW_DEVICE` only when that state is `login` and provisional auth says `isDeviceSecure=false`. Private monetary workflows retain these exact state names, without `priv.`:

| Workflow | Original `motive` |
| --- | --- |
| Own accounts | `TRANSFERS_INDIVIDUAL` |
| Same-bank third party | `TRANSFERS_THIRDPARTY` |
| Other local bank | `TRANSFERS_INTERBANKING_LOCAL` |
| Credit card | `PAYMENTS_INDIVIDUAL_CC` |
| Services | `PAYMENTS_INDIVIDUAL_SERVICES` |

The root state handler uses `$getRealStateName`, which splits the state name on `.` and returns its last segment (`201530`); the query and delivery helper consume this value. Delivery replies update `__challengeId` and `__challengeIdExt`. When the extension ID is absent, the original assignment produces `undefined` and JSON serialization omits it; the replacement removes the old extension ID rather than reusing a stale one.

### Why nonempty `ContactInfos` remains unsupported

`SOFT_TOKEN_V2.html:40` displays each contact's `Value` and calls `selectOption`. That handler (`109353`–`109361`) only clears/sets local selection flags and assigns `model.selectedMediaOption`. It makes no network request. No additional consumer of that selected object was found in the bundled main application code. Consequently the field mapping needed to send to a selected authenticated contact is not established.

A separate `emailValidationController` (`129920` onward) sends `askTokenAnonymous` for customer/contact validation. Its fields include `contactInfoValue = selectedEmail.Id`, uppercase `ContactInfo = selectedPhone.Type`, customer/document information and a fixed email mechanism; it also uses a different token-validation contract. It does not consume the authenticated challenge's `selectedMediaOption` and is not evidence that those fields can be transplanted into private `askToken`. The reference to a selected phone in this email controller is another source inconsistency, not a reason to guess a contact payload.

The native client therefore returns bank-offered contact-specific methods with `supported=false`; the UI explains the limitation and offers the official bank channel. It does not fabricate a recipient, choose a default hidden contact or show a simulated delivery confirmation. Physical/app token methods can be entered by the owner from the official bank token; the replacement does not generate them from packaged configuration.

## State and verification boundaries

Pending auth/enrollment bodies, answers and provisional tokens remain memory-only. Unknown challenge mechanisms cannot reach answer or delivery endpoints. Combined validation errors do not discard the current challenge, while cancellation, logout and monotonic session expiry clear pending secret state. A late response cannot recreate a cleared session. Normal account/business access still requires a trusted device and a complete bank-authenticated state; answering one part of a challenge does not grant that state.

Synthetic mock tests cover independent answers, leading-zero codes, opaque challenge preservation, missing/invalid inputs without network calls, explicit bank-offered delivery, enrollment endpoint replay, renewed challenge IDs/prompts, unsupported mechanisms, scalar/combined mismatch, expiry and cancellation. Root owns compilation and the final complete test run. Actual owner-account combined authentication and contact-specific delivery remain unverified.

## Automatic delivery and verification presentation — 1.6.0

The owner's follow-up authorizes automatic current-step SMS verification instead of autofill plus a second code-submit tap. Wire contracts above are unchanged. The UI can reuse a remembered supported SMS/email choice, refreshing bank eligibility before each delivery request. Empty-contact methods are the only automated send protocol; contact-specific delivery remains unsupported. With no methods offered, an eligible OTP flow may passively wait for a recent SMS without claiming or requesting delivery.

Local episode IDs distinguish actual bank challenge responses from delivery-ID replacements. The receipt window begins before the bank request so a fast SMS arriving before UI rendering is not missed; explicit delivery resets that window. Only the current foreground episode can consume a code, once. Timeout, reader/permission failure, non-SMS selection and an unsuccessful/renewed answer fall back to manual entry; no automatic resend occurs. Combined challenges preserve independent question/OTP values and require explicit question completion. Money and administrative writes still require the existing owner review/confirmation, and their durable uncertainty guards remain independent. Tests use fake bank responses and synthetic emulator messages, never owner financial writes or inbox data.

## Token BSC migration preparation (October 2026)

The owner supplied a bank notice announcing Token BSC as the sole digital-channel
transaction authorization method from November 9, 2026. This is notice evidence,
not a sampled authenticated response or a new enrollment contract.

The native media lists now retain bank-offered `TOKEN` entries as manual-entry
choices, preferred over saved SMS/email delivery choices. `supported` on
`BankTokenMedium` means selectable; it does not imply deliverable. All three
`requestToken` services explicitly reject `TOKEN` without an HTTP request.
Missing delivery choices never establish SMS delivery for generic mechanisms;
only an explicit `SMS` challenge may use direct inbox reading without a delivery
choice. `SII-TOTP` continues to replay the owner-entered code in both scalar
answer fields. Card usage-control challenges use this same proven generic
challenge contract, keeping read-back and uncertain-write guards.

Static evidence: `SIIMobileApp.deobfuscated.js:109364` generates an enrolled
TOTP and passes it to the generic challenge-answer normalization. Its original
`app/module/publicToken/modals/SII-TOTP.html` also retains a commented manual-code
view binding the two scalar answer fields. This establishes answer shape, not
cross-app/device acceptance. Tests use fake tokens and transports only.

Activation guidance opens the official app launcher (or public Play listing)
without extras. Document capture and facial validation follow the owner-supplied
notice. This client neither enrolls nor stores a TOTP seed, and returning from
the official app never changes enrollment state or submits a pending operation.

## Native Token BSC contract — 1.8.0

The following is static evidence from the same retained 2.0.11 APK; no enrollment,
identity verification, seed retrieval or bank token mutation was made during this
implementation. These sections supersede the earlier native-enrollment boundary.

- `SIIMobileApp.deobfuscated.js:179980`: GET
  `customer/getTemplateContractFilled?contractName=TOTP_CONTRACT`; display `Contract`
  and require acceptance before activation.
- `179993`: POST `device/TOTPEnroll` with `{deviceId, contractSigned:true}`.
  The response supplies `secretB32`, `totpId`, algorithm/digits/step options,
  `requiresLiveProof` and, when required, `liveProofLink`.
- `180124`: POST `live-proof/oneSpan/checkLiveProofStatus` with `{}`. Domain code
  `200` permits confirmation. Codes `500`, `501`, `502`, `204` continue only when
  `KeepChecking` is exactly true. An HTTP error is not a successful proof response.
- `180224`: POST `device/TOTPEnrollmentConfirm` with the original typed `TOTPId`
  and a freshly generated `TOTPValue`. Persist active status only on success.
- `179833`: POST `device/TOTPDisable` with a current `TOTPValue`, then remove local
  enrollment only on success. No unproven `TOTPValidate` recovery call is inferred
  merely from its resource declaration.
- `180494` generates display codes locally; `109364` does the same inside SII-TOTP
  challenge handling. Original request/challenge replay remains the generic contract.

`requiresLiveProof` must be an explicit boolean in the native parser; unsupported
or missing parameters fail closed. Only personal enrollment is implemented. Live
API eligibility, device binding and the hosted identity page still need owner-device
validation. Opening the browser never substitutes for a bank status response.

### Generator compatibility and independent vectors

The implementation is checked against [RFC 6238 Appendix B](https://www.rfc-editor.org/rfc/rfc6238.html#appendix-B),
including SHA-1/SHA-256/SHA-512 and timestamps after 2038. Official-client compatibility
also requires its option mapping, not merely the standard algorithm: the enrollment
mapper (`180186`) sets `encoding=ascii` when absent, but omits a provided encoding,
leaving the authenticator’s hex default. The bundled key decoder (`179699`) and short
key expansion (`179076`) therefore affect non-ASCII or short synthetic secrets.

`node scripts/generate-totp-vectors.cjs` isolates only the shipped otplib module
and regenerates `app/src/test/resources/totp/official-vectors.json` using 60 fictitious
cases. It makes no network requests and executes no banking controllers. Tests verify
all resulting codes, along with standard vectors and owner/phase restrictions.

### Persistence and recovery

The independent client does not copy the original client’s encoded local settings
or extract an existing token from another app. It enrolls its own device, stores
its returned seed/options encrypted by Android Keystore and excludes them from
backup. The app-bound encryption key is independent of the biometric saved-login
key; offline reveal additionally requires strong biometric approval. The key is
not described as requiring a biometric for every cryptographic use.

The encrypted record marks mutations before sending. An opaque local enrollment ID
and atomic phase transitions prevent competing instances or late responses from
replacing a newer enrollment; browser capability links are tied to that same ID. In-flight enrollment,
confirmation or unlinking after interruption is uncertain and cannot generate a
usable code or restart automatically. Pending proof can resume for the same owner
in a new trusted session without repeating enrollment. A local record is cleared
after confirmed unlinking, or after explicit owner acknowledgment of bank unlink
reconciliation. Opaque bank challenges and capability URLs stay in memory.

### Google Play provenance and interrupted native setup

On 2026-10-23 the owner phone reported App BSC `dom.com.santacruz` 2.0.11,
code 20075, installed and initiated by `com.android.vending`. Its copied base
APK SHA-256 is `2ad237fe420e4eb12262ffcc0cee11ea1b1e77f64350b2e3d359abed6f32c00a`,
identical to the retained APK. No private app data or token seed was copied.
An offline emulator launch did not expose the authenticated activation UI.
Controller traces below use the shipped code with synthetic resource callbacks,
not a real enrollment or proof of current account-specific bank acceptance.

The normal activation controller (`179914–180242`) reads the contract, enrolls,
opens identity proof when requested, checks until the bank permits confirmation,
and sends `TOTPEnrollmentConfirm` with the same `TOTPId` and a fresh `TOTPValue`.
Only its success callback stores the local token and advances to completion.
Withheld confirmation and unapproved proof never reach storage/completion in the
synthetic trace. No generic status query or owner-declared unlink checkbox is
part of that sequence. `TOTPValidate` remains only a resource declaration.

The login controller (`151848–151897`) removes a saved token for the matching
customer when the authenticated bank response reports `hasTotpEnrolled` false.
Synthetic execution confirms that true retains it and another customer cannot
clear it. Native recovery uses this bank fact more narrowly: a fresh trusted
login may enable renewed contract consent for a seedless interrupted enrollment
of the same exact owner/device and local attempt. It keeps that marker until
consented enrollment atomically replaces it. Missing flags and stale responses
never prove absence; proof, saved seeds and revocation records are retained.

Explicit native confirmation recovery is an extension derived from the confirmed
wire operation, not an observed recovery control in the official UI. After a
fresh login that began with the same saved CONFIRMING revision, the owner can
send a fresh code for that same bank enrollment ID. It never requests another
enrollment, bypasses proof or assumes the bank will accept a repeated ID. A new
local attempt identity consumes that login evidence once; failure preserves the
seed and requires another login before another explicit retry. Real bank
acceptance or rejection still controls whether the record becomes ACTIVE.
