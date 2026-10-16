# Santa Cruz Modern Android

## Objective

Build an independent native Android client with compatible bank API behavior, without using original-app code, libraries or images as application or test inputs. Extracted credentials are excluded except for the explicit, isolated experimental sideload exception described below. Historical protocol research remains archival; it is not a build dependency. Native Kotlin + Jetpack Compose, seven-language offline UI with Spanish fallback, Dominican context, DOP and USD handled separately. Debug and Play-release live access require credentials independently issued by the bank for this client. The explicitly authorized experimental `live` sideload distribution is a separate exception: it stages the retained original shared configuration privately, without original code/assets or any proof of bank authorization or compatibility. The `demo` distribution contains no integration configuration or Internet permission; see [DISTRIBUTION.md](DISTRIBUTION.md). This is not an official bank release.

## Product direction

Calm premium banking: warm ivory background, deep forest/teal surfaces, lime accent, generous spacing, clear hierarchy, restrained motion. Readable account balances, masked numbers, visible loading/error states, accessible controls, phone-first layouts, keyboard-safe forms. Five navigation destinations: Inicio, Movimientos, Transferir, Pagos, Más. Typography uses native fonts; icons follow one Material system.

## Trust and data modes

User selected Android and requires live support for their own personal account. Initial screen explicitly separates real-bank access from a local demonstration with fictitious data. Never request real bank credentials in demonstration mode. Show a persistent concise “Modo de prueba” label there. Demo monetary actions affect only local sample state. Demo confirmation and receipt state that no real money moved. Test authorization code is explicitly shown as `123456` only in demo. Real integration remains a separate adapter and cannot silently fall back to demo state. The current owner requirement forbids original-app code, libraries and images as application or test inputs. Extracted credentials remain excluded except for the explicitly authorized experimental sideload build described in DISTRIBUTION.md. Keep wire-compatible native implementations and independently supplied bank-issued client credentials; historical research is archival only. The build ignores legacy asset directories, and credentials stay excluded from Git, reports and tool output. Debug and Play-release setup remains unavailable until bank-issued replacement credentials are supplied; the isolated live sideload configuration does not establish authorization or compatibility. Personal credentials and tokens are never logged. The owner requested remembered username/password and automatic biometric login by default. Remembering defaults on when no access is saved and strong biometrics are available; the owner can uncheck it. Approval of the system biometric prompt is still required before encrypted storage. With remembering disabled or biometrics unavailable, credentials remain memory-only. Only the username/password approved through that biometric prompt may persist as an AES-GCM encrypted blob, using an Android Keystore key with strong biometric authentication required for every cryptographic use and invalidation on biometric enrollment changes. Generated OTPs and bank session tokens never persist. The owner’s subsequent native Token BSC request separately authorizes encrypted persistence of the generation seed and enrollment state, subject to explicit activation/storage consent as described below. A successful biometric unlock submits a normal bank login; cancellation or unavailable biometrics leaves manual login, and the owner can delete the saved blob/key. Bank authentication remains separate from local biometric unlock. Preserve bank authentication/device/CAPTCHA/OTP checks; no bypass. No probes of private user data or financial writes to the bank during research/testing.

## Core workflows

- Welcome and entry into demo, logout/reset with confirmation.
- Dashboard showing DOP and USD accounts, privacy toggle, quick actions, recent movements, credit card summary.
- Account details with masked/full account data, filtered ledger, statement CSV export through Android Sharesheet.
- History filter by account/type/search; transaction detail and receipt.
- Transfer own accounts / saved same-bank and other-bank beneficiaries: origin, recipient, amount, concept, review, explicit test authorization, result/receipt. Validate amount, currency, available funds, recipient, and duplicate operation ID. Other discovered transfer variants stay documented; never imply live support when absent.
- Registered service payment and own card payment: selection, amount, review, test authorization, receipt; update bill/card and account/ledger atomically.
- Beneficiary add/delete with validation and clear impact.
- Profile, security information, registered demo devices, help, official-bank contact/location links.
- Persistence across process restarts; deterministic reset.

## Domain contract

Pure Kotlin package `com.santacruz.modern.data`, kotlinx.serialization; integer minor units only.

`Currency { DOP, USD }`, `TransactionKind { CREDIT, TRANSFER, PAYMENT }`, `BeneficiaryKind { SAME_BANK, OTHER_BANK }`.

Serializable models:

- `Account(id, name, number, currency, balanceMinor: Long)`
- `Transaction(id, accountId, title, detail, amountMinor: Long [signed], kind, timestamp: Long, reference)`
- `Beneficiary(id, name, bank, accountNumber, currency, kind)`
- `CreditCard(id, name, number, currency, limitMinor, outstandingMinor, minimumMinor, dueDate)`
- `Bill(id, name, contract, category, amountMinor, currency, paid: Boolean)`
- `Profile(name, email, phone)`
- `Receipt(id, reference, title, sourceAccountId, destination, amountMinor, feeMinor, currency, timestamp, note)`
- `BankState(accounts, transactions, beneficiaries, cards, bills, receipts, profile)`
- `TransferCommand(operationId, sourceAccountId, destinationAccountId: String?, beneficiaryId: String?, amountMinor, note)`
- `PaymentCommand(operationId, sourceAccountId, billId: String?, cardId: String?, amountMinor, note)`

`BankRepository(persistence: Persistence)`:

- `snapshot(): BankState`
- `transfer(command: TransferCommand): Receipt`
- `pay(command: PaymentCommand): Receipt`
- `addBeneficiary(name, bank, accountNumber, currency, kind): Beneficiary`
- `deleteBeneficiary(id)`
- `updateProfile(name, email, phone)`
- `reset(): BankState`

All mutations synchronized, validated before commit, persist atomically, and throw `BankException` with locale-independent display-message keys on expected failures. Reusing operation ID returns original receipt; never deduct twice. Same-currency own-account transfer credits destination. Cross-currency operation is rejected until an explicit quoted exchange contract exists. Payments never exceed outstanding amount. Successful commands update journal, balances, receipts in one state write. Persistence failure preserves prior in-memory state.

`Persistence { fun read(): String?; fun write(value: String) }`, `MemoryPersistence` for tests. UI worker owns Android SharedPreferences persistence, ViewModel, MainActivity and ui package. Root owns network client, API transport tests, instrumentation QA and final live integration. Domain worker owns repository/models/tests. Setup worker owns Gradle/manifests/resources/scripts. Research workers own research outputs.

## Verification

Live core extensions: real same-bank/other-bank recipient validation and reviewed add/delete, combined question/token authentication, balance privacy, account-number disclosure/copy, loaded-history search/direction filters and CSV attachments. Bank data stays in memory except explicit user exports; export provider exposes only its private cache directory. Beneficiary administrative writes use a separate opaque uncertainty marker so their reconciliation cannot clear money protections. Unsupported protocol branches remain visible and documented until proven.

APK provenance/hash and static-analysis findings, source-linked workflow inventory, domain unit tests for money and persistence invariants, debug APK assembly, emulator installation/launch, representative flows and screenshots, state persistence, errors and accessibility/keyboard checks. Deliver source, installable APK, screenshots, and research. Report unverified live banking integration explicitly.

## Searchable account and recipient choices

Transfer/payment origins and destinations use editable dropdowns. Own choices show a short account type, the final four to six digits, currency and bank-reported available money; summary balances may supplement a choice only on a unique full-account-number and currency match. Balance privacy also hides picker balances. Recipient choices prefer the holder name and include bank when available, masked number and currency. Search includes aliases, full account digits and currency codes, ignores case/accents and requires every search term to match. Editing clears the selected identity until an actual result is chosen.

Own, same-bank and other-bank eligible transfer contexts preload in memory after account loading. A session-scoped cache shares each pending read with its picker; no modal appears for preloading or merely entering a transfer form. Opening a pending picker shows the existing bank loading modal, then opens the results. Failures remain retryable through an explicit picker action. Account refreshes and beneficiary-management exits invalidate cached contexts, and session closure cancels and clears all reads. Raw bank payer/payee records remain the service's authoritative selection and preflight inputs. No preload performs validation, sends authorization codes or submits money/administrative writes.

## Account-linked cards — 1.5.0

Live product/card metadata stays in memory beside the compatible persisted `Account` contract. Catalogues load once per session; failed card sources do not remove usable accounts. Home previews and `+N` have independent 48 dp tap targets, and details return to their actual entry screen. Unlinked cards remain in a compact separate group. Explicit bank identifiers establish relationships and deduplication; masked digits, names and currencies never do.

Credit products retain their identity and debt/credit labels. Card payments match the actual bank destination and preselect only a unique eligible deposit payer. Details and history keep currencies separate and honor balance privacy; history requires an explicit tap. Reopening payment options invalidates position-based selections and refreshes balances.

Verified scalar Visa usage controls show old/new settings and consequences before confirmation, preserve supported bank challenge data and require read-back before confirming completion. Card uncertainty has its own durable opaque `cards` guard and no automatic write retry. Logout invalidates card caches and pending memory state while keeping unresolved markers. Unproven issuance activation, classic blocking, loss/theft, travel, statements, debit management and nested controls use explicit official-channel handoffs. Full reveal/CVV/wallet enrollment remain outside this release. Exact source evidence and limitations are in `research/API-CARDS.md`.

### Card read presentation — 1.5.1

The owner's follow-up overrides the earlier visible card-loading/retry feedback requirement: optional catalogue, detail and usage-settings reads run in independent background jobs. Their failures remain silent, and unsuccessful/missing card data produces no widget, panel, placeholder or retry notice. Only successful catalogue records with masked details are displayed; product-only summaries do not create extra card previews. Missing detail fields are omitted. Account reads complete independently. Explicit account refresh restarts the background catalogue read. Generation checks and cancellation prevent responses from updating a departed card screen or logged-out session. Bank session invalidation still clears private state; explicit card changes retain their existing confirmation and uncertainty protections.

### QR entry and sharing — 1.5.2

Entering recipient scanning starts the existing native scanner exactly once without an intermediate camera-button tap. Cancellation and preparation failure retain manual input/retry, while leaving cancels pending scanner callbacks. Scanned values remain untrusted recipient drafts until explicit review/continuation and bank beneficiary validation. The receiving screen puts the QR first below compact navigation, then account/currency and the share action; holder editing is optional below the action. The original QR payload, private temporary PNG export and read-only FileProvider grant remain unchanged.

### Automatic current-step SMS verification — 1.6.0

The owner requested a code-free path when SMS access is enabled. All live challenge surfaces use one always-mounted coordinator: login/device validation, transfer/payment, beneficiaries and card changes. Supported bank delivery choices are remembered as SMS/email only, without contacts or bank identifiers. Each current challenge has an opaque local episode key that survives delivery-ID changes but changes on an actual renewed challenge. Delivery happens at most once automatically per episode and uses fresh bank eligibility. With no delivery choice offered, the coordinator can passively await a recent SMS for a supported OTP challenge; it never invents a delivery request.

The reader accepts only recent unambiguous bank-marked messages for the current request window, in the foreground. Automatic codes stay hidden and are submitted once to the current immutable bank pending operation. Code fields appear only for denied/disabled reading, read/delivery failure, timeout after one minute, non-SMS channels or unsuccessful/renewed automatic verification. The owner can choose manual entry immediately. Manual input stops automatic verification. Old callbacks cannot satisfy a new challenge, and failed automatic answers do not loop or retry uncertain writes.

Combined question/token flows keep the question manual and require explicit question completion before using a received SMS. Contracts, unsupported mechanisms/contact-selection protocols, original transaction review/confirmation and independent money/beneficiary/cards guards remain enforced. The actual bank response determines completion; automatic SMS verification never creates a fresh operation. Terms version 2026-10-14.3 and SMS settings describe this behavior. No message bodies, codes or challenge data persist or enter logs.

### Requested certificate expiration exception — 1.6.2

The owner explicitly requested ignoring the bank's certificate error after its certificate expired. Only the observed leaf certificate's full SHA-256 fingerprint may use a seven-day expiration grace period, ending October 21, 2026 at 23:59:59 UTC. Platform trust runs first, so a normally trusted renewal works without the exception. Fallback handles expiration or Android generic path/anchor failures only when that exact leaf is expired within the grace window. Explicit revocation and other specific validation failures are rejected. It verifies the complete certificate path against platform roots at the moment before leaf expiry, checks issuer/root validity at the current time and checks TLS server/key usage. Other trust failures and certificates are rejected. The existing fixed HTTPS bank origin and platform hostname verification remain enforced; no process-wide TLS defaults are changed. This validation happens within the original TLS handshake and does not resend HTTP requests, authentication or financial submissions.

### Language and presentation

AppCompat 1.7.1 owns persistent app locales, including Android 13+ synchronization. The manifest declares exactly es/en/de/fr/ru/uk and handles locale/layout-direction changes in place. An Activity-based context wrapper selects the first supported system preference (Spanish fallback), preserves regional formatting, and refreshes resources without replacing Compose state or effect keys. Configuration callbacks and picker changes invalidate presentation explicitly; the stable context preserves biometric hosts and coroutine/session lifetimes.

App-authored UI uses string/plural resource keys with unformatted arguments; bank and user text remains verbatim. Resolve text only at display, biometric-prompt, clipboard and sharing boundaries. Never interpolate keyed messages into Kotlin Strings or use their diagnostic `toString()` as visible text. Monetary presentation formats BigDecimal/integer minor units without converting to floating point. Protocol identifiers, server language, QR data and CSV values never use display localization. Legacy fictional journal descriptions have an explicit demo-only presentation mapping; saved records and exported data keep their original values.

### Native Token BSC — 1.8.0

The owner explicitly requested the official client’s activation, generation and
transaction-authorization behavior inside this app. Native token management is a
secure modal over the existing banking composition, retaining pending operations
and avoiding session destruction when opened from a challenge. Enrollment requires
a trusted personal session and exact bank customer identity. The client retrieves
the actual bank contract and requires explicit acceptance and seed-storage consent.
App terms 2026-10-15.4 separately describe the new data policy in all seven languages.

The vault is a private, backup-excluded AES-GCM record encrypted by Android Keystore.
It is distinct from biometric saved-login credentials and contains only the token
seed/options, username/customer/device binding, TOTP ID, opaque local enrollment ID
and enrollment phase. State transitions compare the expected local ID and phase
atomically across vault instances; late responses cannot replace a newer record. The
key is app-bound; bank authentication gates management and strong biometric approval
gates offline display. The vault key does not claim per-use biometric protection.
Generated codes and bank sessions never persist or enter logs. Code display clears
on backgrounding; offline display expires after one minute. Clipboard export is
explicit, marked sensitive on supported Android versions and cleared on code renewal,
backgrounding or screen closure without clearing unrelated clipboard content.

Each enrollment/confirmation/unlink mutation saves an in-flight phase before HTTP.
A failed response, cancellation, process restart or failed final storage cannot
become active or automatically retry that mutation. The account and client session
generation bind every request, including challenges and delivery. Confirmation
requires the bank-approved live-proof result where requested and a fresh TOTP; the
browser’s return alone never confirms it. Only the seed and phase survive restart,
not browser capability URLs or bank challenges. Same-owner login can resume a pending
proof check. Uncertain mutations require bank unlink reconciliation and explicit
local-record removal before a new enrollment. This never changes money guards.

A confirmed matching seed can answer exactly SII-TOTP automatically within the
already owner-initiated request. It preserves the original endpoint, body and opaque
challenge fields, signs the replay afresh and stops after one generated answer.
An authenticated operation additionally requires the bank customer ID to match;
login matches the explicitly submitted username and this app’s device ID, also
checking the challenge’s customer ID when supplied. Missing/unreadable state or a
renewed/rejected challenge uses manual handling. Financial services keep their
existing durable uncertainty guards around the entire original request and replay.

Document/face collection stays on the bank-issued HTTPS page. Only foreground proof
polling runs, at most twelve ten-second intervals, and failures or terminal statuses
stop it. No live account or enrollment is exercised in development tests. The known
original QR-import alternative and enterprise token variants are not implemented.

### Native statements and PDF downloads — 1.9.0

Statement access is read-only and starts from a bank-confirmed product, including
verified debit/credit card relationships. Only SAVINGS, CHECKING and CREDITCARD
account types have a source-proven catalogue. Opening statements fetches available
periods; no catalogue or PDF is prefetched. Only bank-exportable, non-post-cutoff
periods can download. Selections belong to the exact catalogue/account/session and
become invalid on refresh or account reload. Date-only fields retain their calendar
date; ISO timestamps use America/Santo_Domingo before yyyy-MM-dd serialization.

Binary reads retain the bank-only transport boundary, TLS rules, signed request,
private session header, timeout and redirect rejection. A separate response mode
allows bounded PDF bytes without decoding them as JSON/text. Non-PDF content,
JSON errors, renewed auth requirements, truncation and oversize responses fail
explicitly. Session expiry or cancellation after HTTP prevents rendering/export.

A private preview directory is not exposed by FileProvider. Native PdfRenderer
owns its descriptor, closes each page, renders off the UI thread and caps bitmap
size. At most 200 pages are previewed; protected/long documents can be shared
explicitly without modifying them. The list is lazy, page controls remain outside
the scrollable/zoomable bitmap, and locale changes never repeat bank requests.
Preview files close on navigation/session end, with orphan cleanup at next launch.
Sharing creates a separate random-named export copy with a read-only URI grant,
retaining the existing one-day export cleanup. Terms 2026-10-15.5 explain that
bank PDFs contain full data regardless of balance masking elsewhere in the app.

Token contract display uses the shared bank-HTML converter: non-visible styles,
scripts and document metadata are removed before Android text rendering; encoded
HTML wrappers are decoded without reparsing rendered literal angle brackets.
Optional Google Translate/ML Kit translation runs locally after an explicit tap,
uses the app language, and retains the Spanish original. Wi-Fi model downloads
are separate from bank transport; no contract text goes to a translation server.
Models persist for offline reuse, while translated contract text is memory-only.
The UI labels the translation as an unofficial reading aid, retains the existing
contract acceptance flow, and cancels/discards work on viewer or language changes.
The official attribution badge comes unchanged from Google's attribution bundle:
https://docs.cloud.google.com/static/translate/images/google-translate-attribution.zip
PDF sharing supplies an Android FileProvider display name in the form
`statement-<last-four-digits>-<year>-<English-short-month>.pdf`; the ending date
of the bank-provided period determines year and month. Unique backing files
remain isolated and retain the existing one-day cleanup.

### Explicit statement saving and payment-request QR — 1.10.0

Single PDF saving uses ACTION_CREATE_DOCUMENT; bulk saving uses one
ACTION_OPEN_DOCUMENT_TREE result for the checked bank-offered periods. No broad
storage permission or persistable folder grant is taken. Every period is checked
against current account ownership and session before any batch download, and
again before/during destination writes. A single preview saves its original PDF
without downloading again. Batches hold one PDF at a time, preserve completed
copies and remove completed rows from the selection. Cancellation/failure stops
the batch; deletion is attempted only for its incomplete, newly created document.
Saved PDFs belong to the chosen provider and remain until the user removes them.
The app never applies private-cache cleanup to those saved copies.

QR account-details mode preserves version 1. Payment requests use strict version
2 with a service label and integer hundredths in the same account currency.
Decoders reject unknown fields, invalid amounts and demo/live mismatches. Scan
review displays the request without paying or changing its currency. Subsequent
beneficiary validation and transfer selection remain explicit owner actions.
Shared PNG cards include readable account/request information; the companion
share text and encoded QR carry the same values. Mode switching excludes payment
fields from account-details exports.


## Publishing preparation (1.11.0)

This version supersedes historical SMS inbox reading, automatic SMS submission
and the seven-day certificate exception. There are no SMS permissions or inbox
queries. Android's configured autofill service may fill an empty OTP-only field;
manual input is never overwritten, stale fields are unregistered, and Verify is
always explicit. Login credential fields remain excluded from autofill saving.
Normal platform TLS validation has no expiry grace. API 36 release preparation
includes offline privacy text, matching hostable pages and an unsigned review
bundle; public hosting, upload-key ownership, bank rights and reviewer sandbox
access remain external requirements. See PUBLISING.md for completion evidence.
