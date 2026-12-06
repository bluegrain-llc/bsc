# Santa Cruz Modern — Android

This public repository owns the Android source, signed-release workflow and website.
See [DISTRIBUTION.md](DISTRIBUTION.md) for integration and distribution boundaries,
and [publishing/UPDATES.md](publishing/UPDATES.md) for verified owner updates.

Independent native Android client for Banco Múltiple Santa Cruz, Dominican Republic. Kotlin and Jetpack Compose replace the original Cordova/AngularJS presentation. Offline Spanish, English, German, French, Russian, Ukrainian and Portuguese interface, forest/ivory palette, accessible forms and separate DOP/USD balances.

## Current scope

Banking-edition launches enter live banking after terms acceptance and ignore stored demo sessions. Debug and Play-release builds without independently issued bank integration credentials stop at connection setup. Debug retains its non-exported QA demo. The separately signed offline `demo` distribution has its own `.demo` launcher; the experimental `live` sideload variant alone may use explicitly staged historical shared configuration. See [distribution boundaries](DISTRIBUTION.md).

- **Demo:** fictional local accounts, history/search, own/saved-beneficiary transfers, service/card payments, review + test authorization, receipts/share, beneficiary management, profile editing, balance privacy and CSV export. Transactions persist atomically and cannot debit twice for the same operation ID. Demo code `123456` applies only to this mode.
- **Live:** compatible signed mobile transport, real personal login (including combined security question/token), bank challenges/device enrollment and approval, explicit bank-offered OTP delivery, memory-only session, native account/history reads and live public FAQ. History supports search, direction filters, privacy, account-number disclosure/copy and CSV attachments. Same-bank/other-bank beneficiaries support lookup, validation, review, save and delete. Transfers and card/service/tax payments use server-selected payer/payee data, bank balances/preflight, reviewed amounts/costs, explicit real-money confirmation and bank authorization. No live operation silently falls back to fixtures.

Live Pay includes **Impuestos**: select a bank-provided tax authority, validate its reference, then review the bank-returned fixed amount before explicit payment authorization. Authority/reference changes require fresh validation. This flow has fake-transport coverage; current bank-account eligibility remains unverified.

Every transaction in demo, live account and card history can open a formatted PDF
receipt with page navigation and zoom, including incoming transactions. **Print** opens
Android’s print dialog. Receipt labels support all seven app languages; bank-supplied
text stays unchanged. History copies show recorded details and do not certify settlement.
**Save PDF** opens Android’s file picker; **Share PDF** sends the same document as
an attachment. PDFs retain bank-reported status, references, amounts and costs,
with explicit unresolved-result or demo warnings. Saving and sharing make no
bank requests. Saved copies persist at the selected location.

Personal account stages require validation on the owner's device. Anonymous session and FAQ were verified against the actual server; this does **not** establish that personal authentication, device enrollment, account reads or money transfers work for a particular account. The bank's exchange-rate endpoint returned an internal error during research. Additional original workflows (Express, international/SIP, scheduled operations, loans, NCF and others) are documented in the research inventory; documentation does not imply implemented native support.

The signed-out home opens manual username/password entry when no credentials are saved. With saved access, its primary login action names the saved username when a preview is available; otherwise it uses a generic login label. Both saved-access labels request biometrics only after an explicit tap; approval submits login once. A separate other-account action opens blank manual entry with remembering off. Startup never prompts or logs in; closing the dialog discards manual credentials.

The account Home keeps one selected balance card, expandable account details, four shortcuts and recent activity. Its account/card selector replaces Products. The QR-code icon opens account-only sharing with Share, Print, Download and Open; scanning is available inside Transfer and Add beneficiary and preserves the invoking draft. The configured signed-out landing page shows one bank identity without a toolbar Back arrow. Home, Services and More are the three banking destinations. Loaded history and filters survive Back until refresh, a completed or uncertain money operation or session closure invalidates them. Settings, Help and Logout live in More; language is in Settings. Transfers combine own and saved recipients in one searchable destination list. Review keeps the payer, recipient, amount, costs and total debit visible with one explicit Send action; toolbar and system Back restore the populated draft and require a fresh quote. Beneficiary registration similarly uses explicit Save on its validated review; deletion keeps a separate confirmation.

Remembering username and password defaults on for a first login when strong biometrics are available. The owner can uncheck it. Credentials are saved only after approval of the system biometric prompt, as an AES-GCM encrypted blob protected by an Android Keystore key that requires strong biometric authentication for every use. With remembering disabled or biometrics unavailable, credentials stay in memory. Native Token BSC enrollment separately persists its seed, owner/device binding and recovery phase encrypted with an Android Keystore key after explicit contract/storage consent. Generated OTPs and bank session tokens are never written to storage or logs; credentials are never logged. Account/recipient data stays in memory and is never automatically persisted. Explicit statement previews use a separate private cache and are removed on closure or the next launch after interruption. Explicit PDF saving writes persistent copies to the location selected through Android’s file picker; these copies may be synchronized by the selected provider and survive logout/cache cleanup. Explicit PDF sharing and CSV exports create temporary files in the private export cache; files older than a day are removed on the next launch/export. The FileProvider exposes only that export directory to the receiving app selected by the user. Real-bank screens disable screenshots. Login credentials are excluded from autofill; only the current SMS-code field can accept system autofill. Separate durable opaque markers protect money, beneficiary and card writes with uncertain outcomes; administrative reconciliation never clears a money marker. The owner must check actual bank history or recipient lists/status before clearing a marker.

Pay and Transfer opened from account details use that account directly and hide the source picker. The chosen account must resolve to one eligible bank payer; unavailable or ambiguous funding blocks continuation. General entry and card-detail funding retain selection.

Transfer and payment account pickers support tapping to choose or typing to search by name, alias, account digits, currency or bank, ignoring accents and letter case. Own accounts show a short type, the last four to six digits, currency and available balance (respecting balance privacy); recipients show their name, bank when supplied, masked account digits and currency. Packed account, holder and service labels use readable separated parts rather than slash-delimited strings. Registered services show their actual masked contract number separately from the holder/provider, without replacing bank registration IDs. Available-balance lookup accepts equivalent full account numbers and known currency aliases while rejecting ambiguous or suffix-only matches; picker text wraps at enlarged font sizes. Typing clears the selection until a result is chosen. Own/same-bank/other-bank transfer contexts preload after the first account read, without a loading modal. Opening a picker joins its pending read with inline progress; Back and completed categories remain usable while other choices load. Refreshing accounts or returning from beneficiary management invalidates the contexts; logout cancels and clears them. Preloading performs reads only and never requests recipient validation, authorization or a transfer.

## Native completion work

Live card administration currently opens an unavailable-services explanation rather
than sending activation, blocking, loss/theft or travel requests. Read-only cards
retain bank-supplied status, balances, dates and holder name. Card numbers always
show only their last four digits, including after opening details. Explicit copy
actions retain exact bank identifiers and complete numbers only when supplied. Historical fake
administration fixtures remain engineering evidence, not supported live behavior.
Required password/security setup and device enrollment require fresh bank login.
After registration the app stays open and returns to the login entry; saved
access requires explicit login and biometric approval before submitting again. Recovery uses the official site.
Use the [owner-device validation checklist](research/LIVE-VALIDATION.md) to record
login, token and read-only account/statement checks against the exact installed APK.

## Website and public distribution

The public showcase is [bsc.apps.bluegrain.org](https://bsc.apps.bluegrain.org/)
([English](https://bsc.apps.bluegrain.org/en/)). The Android application and the
seven-language website live together in [bluegrain-llc/bsc](https://github.com/bluegrain-llc/bsc).
Website content is in `src/`, generators and checks are in `scripts/`, and GitHub
Pages serves `docs/` from `main`. The site has no banking login or backend and is
not an Android build dependency.

```sh
python3 scripts/build.py
python3 scripts/check.py
```

[Website build and media guidance](website/README.md) covers fictional captures,
localized narration and browser checks. App privacy pages originate in the Android
resources; `scripts/export-privacy-policy.py` exports the released strings for
`docs/privacy/app/`. Capture provenance records the original Android source and
QA APK hashes separately from distributed APKs.

Only signed APKs, release notes, a sanitized manifest and checksums are published
as [public release downloads](https://github.com/bluegrain-llc/bsc/releases).
Public download tags use `website-v<version>`; original app-source `v<version>`
tags and their complete verification archives remain drafts. Signing keys,
integration inputs, test APKs and upgrade reports do not enter public releases.
The website publisher verifies every advertised APK's actual signature, package,
version and bytes before publishing assets or links. See
[publishing/UPDATES.md](publishing/UPDATES.md#signed-website-publication) for the
single-repository approval, publication and recovery process. This does not
remove Android's installation-source permission or establish Google registration.

## Build and run

The published release is **1.13.0 (52)** in `release/version.json`.
Its exact signed APK is registered as the previous shipped upgrade baseline.
[Signed release and update workflow](publishing/UPDATES.md) documents CI, exact
signed-APK upgrade tests, baseline imports, repository secrets and explicit draft
promotion. Prepare versions and release notes through a PR. Owner installation
uses `update-app.py` with a pinned manifest and preserves existing data. The
default path consumes the promoted archived APK. An explicit local-build request
uses the separately documented signed-build/emulator-proof procedure; it never
assigns a version from a phone. Owner build 1.12.17 (46) used that local path
for official-compatible proof-check headers and deadline, so the next private
candidate advances beyond its registered code. Its exact signed APK
passed fresh offline API 35 upgrades from owner-build-45 in pending and active
token states; this records the local scope, not the full release matrix.

The signed-out home has no Token BSC shortcut; the existing notice above accounts remains after normal login without a warning modal. Token BSC setup from Settings or verification help carries its intent through login directly to the bank contract. Pending identity verification checks with the bank immediately when reopened. Fresh bank login status can reopen setup for a seedless interrupted attempt only after the bank explicitly reports no enrollment and renewed contract consent. A saved confirmation can resume explicitly for the same bank enrollment ID after a matching fresh login; uncertainty consumes that login evidence and preserves the seed. Existing bank enrollment and missing/stale status have distinct next-step guidance. No unlink-acknowledgment checkbox or local deletion is offered. Agree and activate covers bank terms and encrypted storage after reaching the contract end; Disagree leaves without enrollment. The last chosen SMS/email delivery method is remembered and requests a code automatically when eligible; login/token activation fall back to SMS when no eligible preference exists, and Android-approved messages may continue the current SMS-only login or token activation step once. Identity verification opens the bank HTTPS page once and checks immediately on return. Manual entry, explicit resend/alternative selection and uncertain-outcome recovery remain available. Other operations retain explicit verification. Once activation is confirmed, normal home and verification screens hide token setup/help. Settings alone shows active status and explicit revocation; generated codes remain internal. Activation and revocation have distinct completion screens. Terms acceptance advances to **2026-10-22.2**.

The reconciled 1.12.x behavior includes optional one-message SMS consent, explicit
verification for operations, read-only card presentation and the current
seven-language resources. The following older version notes describe historical
behavior where later versions supersede it.

Version **1.12.2 (29)** corrects translations in all seven interface languages, including bank quote requests, loaded transaction history, recipient identity, saved login, token guidance and composed demo messages. Adjacent translator comments identify display context, arguments and current source references. Existing distribution SMS consent, read-only card services, signing and operation guards remain unchanged.

Version **1.12.1 (28)** keeps card numbers masked to their last four digits, even
when details or copy actions are opened. PAN-shaped bank identifiers are also
masked; full values remain available only through explicit sensitive copying.


Version **1.12.0 (27)** adds an optional first-use SMS-assistance choice and a
Settings switch using Android SMS User Consent. No broad SMS permission or inbox
access is requested. Android asks to share one incoming message; approval can
complete the current SMS-only login automatically. Combined security questions,
transfers, payments and other operations retain explicit Verify. Keyboard/service
autofill alone never submits. Manual fallback stays available. Support depends on
Google Play services and message eligibility; per-message approval cannot be
replaced by a permanent first-use grant. Terms version **2026-10-16.2** requires
renewed acceptance for this behavior change.


Version **1.11.0 (26)** targets Android 16/API 36 with Android Gradle Plugin
8.10.1 and Gradle 8.11.1. It removes broad SMS permissions, inbox reading and
SMS-code auto-submission. The code field remains visible and editable; the
configured Android autofill service may supply an OTP depending on the device
and its settings. Only tapping Verify sends it to the bank. Username/password
saving remains excluded from autofill, while the current OTP field is exposed
only for its challenge. No per-message SMS consent dialog is used.

The launcher and terms consistently use **Santa Cruz Modern**. A seven-language,
offline privacy policy is available before accepting terms and from Settings;
terms version **2026-10-16.1** documents system autofill, SDK diagnostics and
retention/deletion. The historical expired-certificate exception is removed:
normal platform certificate and hostname validation apply to every bank request.
Older version notes below describe superseded behavior.

For release preparation, use `./scripts/build-release.sh --unsigned` for local
review or provide the upload-key environment variables described in
[publishing/REVIEW-ACCESS.md](publishing/REVIEW-ACCESS.md) for a signed build.
The script runs release lint and manifest/native packaging checks. Unsigned
bundles are not upload-ready. [PUBLISING.md](PUBLISING.md) tracks remaining
publisher, bank, hosting, review-access and Play Console requirements.


Version **1.10.0 (25)** adds **Save PDF** beside statement sharing and checkbox selection with **Save selected**. Android asks for a file location for one PDF or a folder for a batch. Canceling the picker performs no downloads. Bulk downloads use bank-offered periods sequentially, keep original PDF bytes and descriptive filenames, and remove successfully saved periods from the selection. Unavailable exports stay disabled; refresh clears selections. A failed/canceled batch keeps completed files and reports the completed/requested counts; incomplete newly created files are removed when the provider allows it. Session closure prevents pending picker results or later downloads from writing. Saved copies persist in the selected provider independently of preview/export-cache cleanup; terms version **2026-10-15.6** documents that distinction.

**My QR** now offers **Account details** and **Request payment**. Account details retain the version-1 recipient payload; requests use version 2 with a service/purpose (up to 100 characters) and an exact positive amount in the account currency. Both the shared PNG card and accompanying text include readable details. **Share QR** includes download and print icons: save the same card as a PNG through Android’s file picker, or open Android’s print dialog. Saved PNGs remain in the selected location until deleted. The app scanner reviews request details and retains their currency before explicit continuation to beneficiary validation. It does not submit a payment or automatically fill a transfer from untrusted QR content. Passwords, token codes and sessions never enter either mode. Older clients reject version-2 requests instead of dropping the amount.

Version **1.9.1 (24)** removes stylesheet/script contents and escaped markup from bank-provided prose in token contracts, verification, FAQ, transfer, beneficiary and card screens. Display conversion preserves original bank wording and plain-text line breaks. Token contracts offer an explicit translation into the selected app language, with the Spanish original always available. Translation does not accept a contract or repeat a bank request. Google Translate powers this optional reading aid through [ML Kit on-device translation](https://developers.google.com/ml-kit/language/translation/android); contract text stays on the phone and translated text stays in memory. The first use downloads language models over Wi-Fi (about 30 MB per model), retained for offline reuse. Results are labeled machine translations, not bank-approved contracts. Leaving the viewer, changing its language or canceling discards pending results; failures keep the original readable. Google Translate attribution and service information are available at [Cloud Translation](https://cloud.google.com/translate). Translation quality is not a legal or native-speaker certification. PDF recipients now see names such as `statement-1234-2026-Sep.pdf`, using the account suffix and period-ending month in English; unique private export files prevent repeated shares from overwriting one another.

Version **1.9.0 (23)** adds native statements/PDF downloads for bank-confirmed savings, checking and credit-card products. Account details and cards with a verified product relationship open the statement catalogue only on an explicit tap. Periods and `ExportStatement` availability come from the bank; open/post-cutoff periods are excluded. Downloads use the selected account and bank calendar dates, never arbitrary dates or masked-card guesses. Card and deposit catalogues use their respective source-established routes, and both use the original PDF download endpoint.

PDF transport is bounded to 16 MiB, retains the existing bank-only HTTPS/TLS and request signing, rejects redirects and keeps binary content out of diagnostic text. JSON errors and extra challenges cannot become PDFs. Old selections are invalidated by refresh, account reload or session closure; late/canceled downloads cannot create a preview. The native viewer renders one page at a time off the UI thread, supports previous/next pages and zoom, and hides the image while backgrounded. Protected PDFs or documents over 200 pages remain available for explicit sharing with a compatible reader; malformed PDFs fail visibly. Preview files are separate from FileProvider exports and are removed on close/logout or the next launch after interruption. Sharing copies the original bank bytes into the existing private export cache with a temporary read grant and one-day cleanup. App terms version **2026-10-15.5** explains document retention, sharing and full bank-data visibility. This work uses synthetic PDF fixtures and fake transports; live statement availability and response compatibility still require owner-account validation.

Version **1.8.1 (22)** removes stale official-app token copy and unused launcher strings in all seven languages. Delivery errors point to an already enrolled native Token BSC or BSC en Línea. Card management shows the general external usage-controls action only when no control rows were returned; existing native and unsupported per-control actions retain their own behavior. Login/recovery and verification fallback links use the common browser-error handler instead of failing silently or crashing when no browser is available.

Version **1.8.0 (21)** implements native Token BSC enrollment, local code generation and automatic `SII-TOTP` authorization from the retained official 2.0.11 client protocol. **Token BSC** now opens management in this app. After personal bank login and device approval, the owner loads the actual `TOTP_CONTRACT`, reads it and explicitly accepts the bank contract and encrypted seed storage. The app calls `TOTPEnroll` with its own device ID. If required, identity-document/facial verification takes place on the bank-provided HTTPS page in the browser; returning from that page is not proof of success. Foreground status checks are bounded to two minutes; explicit status checking remains available. Only the bank’s approved status allows confirmation with a freshly generated code. No documents or facial images enter this app’s storage.

The seed and its exact username/customer/device binding live in a separate AES-GCM Android Keystore vault excluded from backup. Pending enrollment and confirmation phases survive process death; interrupted writes never restart automatically, never display an active code and never clear money/beneficiary/card guards. A pending identity check can resume after login to the same account; its short-lived URL is not persisted. Uncertain enrollment/confirmation/unlinking requires bank reconciliation before explicit local deletion. Confirmed tokens display a renewing code during a bank session; offline viewing requires strong biometric approval and closes after one minute, on backgrounding or when leaving. Copying marks the clipboard sensitive where Android supports it and clears this app’s token clipboard on code renewal, backgrounding or leaving. Unlinking requires an explicit confirmation and a successful bank response.

An owner-initiated login or operation that receives an exact `SII-TOTP` challenge may replay its original request once with a matching locally enrolled token. Other mechanisms, missing/unreadable seeds, account mismatches and renewed/rejected token challenges retain manual handling; the app does not loop on failures. Existing financial review and uncertain-outcome guards remain in force. The generator matches RFC 6238 vectors and 60 fictitious fixtures produced by the official APK’s isolated otplib module, including its ASCII/hex option mapping. App terms version **2026-10-15.4** documents seed storage, automatic current-operation authorization and clipboard behavior in all seven languages. **Live enrollment, OneSpan completion and token acceptance have not been tested against the owner’s bank account.** Fake transports and emulator tests establish implementation behavior, not current server eligibility.

Version **1.7.0 (20)** prepares for the bank notice supplied by the owner: from **November 9, 2026**, Token BSC becomes the only transaction authorization method on the bank’s digital channels. Login/accounts, Settings and supported code challenges provide activation/use guidance in all seven languages. The action opens the official `dom.com.santacruz` app, or its Play Store listing when absent, without passing banking data. Identity-document capture, facial validation, enrollment and token generation remain in the official app; returning here does not establish activation.

Bank-offered `TOKEN` choices now remain visible and take precedence over saved SMS/email preferences. Selecting a token shows manual entry and never calls `askToken` or reads SMS. An empty delivery list no longer implies SMS for generic token challenges; direct SMS reading requires the explicit `SMS` mechanism. Existing `SII-TOTP` answers preserve the bank challenge and original request; card usage controls now recognize that same scalar mechanism. Manual token answers still require explicit submission and all money reviews/uncertain-outcome guards remain in place. Available methods remain bank-controlled, without a device-clock cutoff that could break separate login/enrollment challenges. Compatibility of an official-app token with this client’s device binding still requires owner-device validation; rejected or unsupported steps continue in the official channel. The cutoff date comes from the supplied notice, not a newly verified public API contract.

Version **1.6.2 (19)** implements the owner's explicit request to ignore the current bank certificate's expiration. The temporary exception accepts only the exact observed October 2026 certificate (SHA-256 `e3194942badddbc2fcccd66faeebb4d11a385a69a445db4cc78e3511c9c62c7d`) until October 21, 2026 at 23:59:59 UTC (19:59:59 Dominican time). Normal platform trust is tried first. The fallback requires that exact expired leaf and still verifies the certificate chain against platform roots, issuer validity today, TLS server/key usage and the platform hostname check. Android can report this expiry as a generic missing-anchor failure; the fallback rebuilds the path against actual trusted roots. Explicit revocation and other specific validation failures remain rejected. Other certificate errors are rejected. A normally trusted renewed certificate works without this exception. TLS defaults for other connections, authentication/challenges and submission guards are unchanged.

Version **1.6.1 (18)** identifies expired bank certificates and other TLS, DNS and timeout failures in the login error dialog without exposing exception details. On October 14, 2026 at 20:00 Dominican time, the certificate presented by the mobile bank server expired; a public TLS-only probe confirmed the server still presented that certificate. Login requires the bank to renew it. Certificate validation remains enabled, and the app does not automatically retry authentication or code delivery after a connection failure. [Public certificate evidence](artifacts/bank-tls-2026-10-15.json).

Version **1.6.0 (17)** uses automatic SMS verification for the current bank step when SMS reading is enabled and permitted. A supported SMS/email choice is remembered; SMS delivery uses only bank-offered compatible channels, and an incoming code verifies the current challenge without a code field or submit-code button. If the SMS does not arrive within one minute, inbox reading fails, permission is unavailable or the bank rejects/renews automatic validation, manual entry appears. “No recibí el código” also opens manual entry immediately. Email and other non-SMS channels require manual codes. Combined security questions still require the owner to finish the answer before a received SMS is sent; transfers/payments and beneficiary/card changes retain their reviews and confirmations. No automatic resend or uncertain-write retry occurs. Updated versioned terms/settings explain automatic verification; OTPs, inbox bodies and bank challenge IDs stay in memory.


Version **1.5.2 (16)** opens the QR/barcode scanner automatically when entering the scan flow. Cancellation keeps a compact retry/manual-entry screen available; “Escanear otro código” opens the camera again directly. The receiving QR now appears immediately below a compact navigation bar, followed by the account/currency and share button. Optional holder editing stays below the share action. Recipient validation and explicit continuation to Beneficiarios remain required.


Version **1.5.1 (15)** loads optional card catalogues, details and usage-setting reads in the background. Card-read delays and failures show no loading modal, error, retry banner or empty card widget/panel. Accounts become usable as soon as their own request completes. Only successfully discovered cards with masked details appear; missing detail fields remain absent. Refreshing accounts also refreshes cards in the background, and logout/Back invalidate pending card reads.


Version **1.5.0 (14)** adds account-linked debit/credit card previews, separate card tap targets, a card panel in account details and a compact “Otras tarjetas” group for unconfirmed relationships. Masked card details show bank-provided status and separate currency balances; history loads only after an explicit tap. Card payments select only exact bank destinations and eligible deposit funding options. Supported Visa usage controls require review, explicit bank validation and verified read-back; uncertain changes use an independent `cards` guard. Issuance activation, classic blocking/unblocking, loss/theft reports, travel notices, statements and unproven controls explicitly continue in the official channel. Full number/CVV reveal and wallet enrollment remain excluded. [Card request contracts and verification boundaries](research/API-CARDS.md).


Version **1.4.3** separates session-closure notices from request errors and accepts a successful void (`null`) logout response. Bank requests use only the blocking loading modal; underlying buttons and pages have no duplicate spinners. FAQ is a top-bar help icon, and login errors appear only in a modal. Saved login restores the username, a fixed masked password indicator and checked **Recordar usuario**. The masked indicator never contains or submits a password; using it still requires fingerprint authentication. A separately encrypted, username-only preview supports display before authentication; it cannot decrypt the biometric-protected password. Older saved logins acquire this preview after their next successful fingerprint unlock. Forgetting access removes both encrypted records and their keys.

Version **1.4.2** moves transfer, payment and QR-transfer shortcuts from the main account list into account details. Transfer entry buttons use one joined control: the main segment opens a transfer and the right QR icon opens recipient QR/barcode scanning. The post-beneficiary transfer shortcut uses the same control.

Version **1.4.1** fixes a startup crash when Android requests SMS permission. It explicitly uses AndroidX Fragment 1.8.9, because the older Fragment library supplied by Biometric rejected modern Activity Result permission request codes.

Version **1.4.0** makes every native bank request visibly wait for completion using a secure, viewport-level spinner with the current action, plus progress in key action buttons. API failures are announced in a dismissible error dialog and remain beside the affected content. Uncertain financial/beneficiary writes are explicitly labeled **Resultado por confirmar**, preserving reconciliation guards and avoiding automatic resubmission. Logout clears local access immediately, shows its bounded bank request, and exposes an unconfirmed bank logout before closing.

SMS access is requested during initial setup after the updated terms are accepted. Permission denial keeps manual codes available. **Configuración** in the live header controls SMS permission and automatic filling. Verification screens have no SMS permission/use-code buttons: recent unambiguous bank codes fill empty fields automatically, never overwrite manually entered values, and are submitted only through the owner’s explicit verification action. Reading stays active even when the code field is below the visible part of a scrolling form, only in the foreground, for at most five minutes. Individual inbox message IDs prevent duplicate fills while allowing a newly delivered SMS with the same code.

Version **1.3.0** adds a full-screen independent-app notice and versioned terms acceptance before normal live login or automatic biometric unlock. The owner must open the terms, explicitly check acceptance, then continue. Support contact: **bluegrain.lcc@gmail.com**; no developer name is displayed. The notice invites feedback in this app’s store; no public listing URL has been supplied. Liability wording preserves non-waivable consumer rights rather than claiming blanket immunity.

Account cards now open account details and actions: transfer, payment, history, QR sharing and scanning. Transactions are fetched/displayed only after **Ver movimientos**; Back returns to details. Account actions preselect a matching server-offered payer when unambiguous.

**Compartir mi QR** exports account number, bank, currency and an optional holder name, using a versioned recipient format. **Transferir con QR o código** reads that format or a numeric account barcode, previews the result, and opens Beneficiarios first. Plain numeric codes require selecting bank and currency. Same-bank and other-bank recipients retain separate bank validation, document/catalog selection, review and confirmation. After successful registration, **Ir a transferir** opens the appropriate saved-recipient transfer flow; select the recipient offered by the bank and review/authorize normally. Codes never authorize beneficiary writes or money transfers automatically. Real/demo recipient QRs cannot cross modes. International recipients, IBAN codes and unrecognized third-party/bill QR formats remain unsupported.

Camera scanning uses Google Play Services and on-device processing. Its module may download on first use; cancellation, missing services, download failure or timeout leaves manual code/account entry available. Shared QR PNGs use the same private export cache and one-day cleanup as explicit CSV exports. Login passwords, bank codes and session tokens are never included in recipient QRs.

Version 1.2.1 enables **Recordar usuario y contraseña con huella** by default when there is no saved access and strong biometrics are available. Enter your username/password and tap **Acceder al banco**; uncheck the option to use a memory-only login. Existing saved access still unlocks automatically on launch and is not overwritten by manual entry unless remembering is selected. A system biometric prompt authorizes encrypted storage before submitting the login. These entered credentials are saved by your explicit choice; saving does not prove that the bank accepted them. Next launch opens the live screen and prompts once; a successful biometric unlock submits the saved credentials automatically. Cancellation, lockout or unsupported biometrics leaves manual entry available. **Eliminar acceso guardado** on the login screen removes the encrypted blob and its key. Logout closes the bank session but retains this opt-in device login until removed. Changing enrolled biometrics invalidates the key and requires entering/saving credentials again. Bank codes and device approval remain mandatory when requested; saved login does not resolve the previously reported code-verification failure.

Version 1.1.1 adds optional SMS code reading to supported live login, beneficiary and payment/transfer verification screens. This historical version used a **Leer código por SMS** button; version 1.4.0 replaces it with initial setup and Configuración controls. The app checks only recent inbox messages received since that verification screen opened, while the screen is in the foreground, for up to five minutes. It offers one unambiguous 4–6 digit code from messages identifying Banco Santa Cruz; tap **Usar código del SMS** to fill the field, then submit normally. Sender labels are not authenticated bank identity. SMS bodies and extracted codes are never logged, saved or forwarded; the selected code is sent only through the existing explicit bank verification action. Permission denial or installer/device restrictions leave manual entry available. Actual bank SMS formats and device permission availability require validation on the owner's phone.

Requires JDK 17 or 21, Python 3, Android SDK 36 and Linux tools `curl`/`unzip`. The wrapper selects a compatible installed JDK. SDK installation is local to `~/.local/share/santacruz-tools` by default:

```sh
./scripts/setup-android.sh
./scripts/build-debug.sh
./gradlew :app:testDebugUnitTest
./scripts/install-debug.sh
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. It uses package `com.santacruz.modern`, so it does not replace the official `dom.com.santacruz` app. Android 8.0/API 26 or newer is required.

For emulator checks:

```sh
./scripts/setup-android.sh --emulator
./scripts/start-emulator.sh
./gradlew :app:connectedDebugAndroidTest
```

Python tooling tests split individual test cases across persistent worker
processes, using Python's standard-library asyncio scheduler. The default
worker count is the available CPU count, capped at four:

```sh
python3 scripts/ci/python-tests.py
```

`scripts/ci/static-checks.sh` uses the same policy: the tightest detected CPU count,
affinity and visible Linux cgroup quota. Set `BSC_PYTHON_TEST_MAX_WORKERS=8`
to raise the automatic cap on a larger runner. An explicit `--workers` argument
or `BSC_PYTHON_TEST_WORKERS` value overrides automatic selection for benchmarks.
Use `BSC_PYTHON_TEST_WORKERS=1` to run one worker. Existing unittest
methods stay synchronous; concurrency comes from separate processes with
isolated mocks and module state. Each worker's output is retained and any
failing worker fails the check. Worker inventories must agree, and every
discovered test must execute exactly once. Android/JVM tests continue through Gradle.

Tests use fictitious data and fake transports. They never send personal credentials or monetary instructions to the bank. Biometric payload and Keystore tests run on an emulator/device; the key test requires an enrolled strong biometric. The interactive system-prompt round trip is opt-in:

```sh
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.santacruz.modern.BiometricPromptTest \
  -Pandroid.testInstrumentationRunnerArguments.biometricTouchTest=true
# Authenticate each of the two prompts, or inject an enrolled emulator fingerprint:
adb emu finger touch 1
```

The bank transport and token generator are native Kotlin implementations using
platform cryptography. Dependencies come from Google Maven/Maven Central, not the
original APK. Original-app code, libraries, images and extracted signing credentials
are not build inputs. Historical research remains separate from shipped content.

Live setup now requires integration credentials issued by the bank for this client.
Provide a private JSON file outside `app/src` and `research` containing exactly
`appId` and `signingSecret` (nonblank strings), then build with:

```sh
BSC_BANK_INTEGRATION_CONFIG=/private/path/bank-integration.json ./scripts/build-debug.sh
```

The same variable applies to release builds. Gradle stages only the validated fields
as `bank-integration.json`; the legacy `client-config.json` is never packaged or
loaded. Do not reuse credentials extracted from another app for general builds.
The owner explicitly authorized restoring the already retained private sideload
configuration for this personal installation. Supply it explicitly through
`BSC_BANK_INTEGRATION_CONFIG`; this exception does not make it bank-issued or
authorize publishing it, committing it, extracting new credentials or choosing it
automatically for other builds. The configuration is
embedded in the APK, so it must be a bank-approved public-client credential, never
a server secret or personal login. Without it, builds and fake-transport tests work,
but live setup fails visibly before bank requests. No usable bank-issued replacement
has been supplied. Signing-key setup for Play publication is a separate requirement.

Before installing an APK for live use, run
`python3 scripts/check-live-apk.py /path/to/candidate.apk`. It rejects missing,
malformed or legacy connection assets without printing their contents; it does
not verify credential provenance or server compatibility. Preserve the installed
signing certificate and use a strictly higher committed version code so app data survives
the update. An unconfigured QA build must not replace the owner's live build.
Use the [tested update protocol](publishing/UPDATES.md) and
`scripts/update-app.py` for owner-device updates; do not install ad hoc debug APKs.

Retain TLS hostname/chain verification and all bank challenge/device controls.
Native Token BSC implements the compatible wire behavior without loading the
original token library; test vectors use Python's standard library and synthetic
seeds. Regenerate them with `python3 scripts/generate-totp-vectors.py`.
Authenticated server compatibility still requires owner-device validation.

## App language

The first-use notice offers a language picker; the banking toolbar menu opens Settings for language selection before and after login. **Follow system** uses the first supported language in Android’s preferences, including regional variants, and falls back to Spanish. Manual selections persist through AppCompat on Android 8–12 and share Android’s app-language setting on Android 13+. Returning to Follow system clears the override.

Locale changes retain the Activity, Compose session, navigation, input and pending bank challenges. They never initiate authentication, code delivery or operations. App-generated messages retain resource keys and arguments until display. Numbers and dates use the selected locale, with exact decimal arithmetic and explicit currencies. Amount-entry rules, Spanish bank-request language, recipient payloads and CSV columns/date/decimal representations stay stable. Bank messages, names, descriptions, FAQ answers and contracts remain as received. The terms version and acceptance are independent of the chosen language.

All translations ship in the APK. The catalogs include translated app terms; these translations have not had an independent legal or native-speaker review.

Follow the [translation and UI-copy guide](TRANSLATIONS.md) when adding or changing text. It documents terminology, voice, UI-context comments, grammatical composition, placeholders, plurals, accessibility, bank-data boundaries and visual review. Every string and plural has an adjacent translator comment describing its context, presentation and arguments. [Agent guidance](AGENTS.md) makes this process part of repository work.

Run `python3 scripts/check-translations.py` for catalog completeness, context-comment coverage/consistency, documented placeholders, plural and whitespace checks. `LanguageIntegrationTest` exercises all seven languages, state retention without repeated fake banking requests, Android language-setting synchronization, persistence on Activity relaunch, exact formatting, compiled receipt spacing and nested arguments, and screens at 150% text size. Use emulator targets explicitly so tests never run on a personal banking device. Automated checks do not replace reading translations in the rendered UI.

## Research and evidence

- [Feature specs](feature-specs/README.md): current behavior contracts, invariants,
  implementation entry points and declared Android/JVM test coverage. Validate
  references with `python3 scripts/check-feature-specs.py`.

- [API investigation](research/API.md): package provenance, cryptographic request protocol, session/challenge/device handling, observed endpoints and payloads, signed public probe evidence, verification limits.
- [Workflow inventory](research/WORKFLOWS.md): primary sources, screenshots/manuals, core and extended workflows, security rules and UX rationale.
- [Extended authentication](research/API-AUTH-EXTENDED.md): separate question/token answer mapping and supported delivery boundaries.
- [Beneficiary contracts](research/API-BENEFICIARIES.md): exact same-bank/other-bank lookup, validation, save/delete and challenge contracts.
- [Design and ownership](DESIGN.md): product direction and money/persistence invariants.
- `research/public/`: 18 official screenshots, operational manuals and source snapshots.
- `research/original-runtime/`: original-app welcome/login/registration/public-directory/calculator/FAQ evidence from an isolated emulator, without personal credentials.
- `artifacts/screenshots/`: native app emulator captures using demo data.

The original APK (2.0.11, version code 20075) is retained locally at `research/apk/dom.com.santacruz-2.0.11.apk`. SHA-256: `2ad237fe420e4eb12262ffcc0cee11ea1b1e77f64350b2e3d359abed6f32c00a`. APK v2/v3 signatures and Google source stamp verify; this proves signature integrity, rather than independently proving that the mirror's publisher identity is authoritative.

## Integration boundaries

The bank's mobile API is private and undocumented publicly. Static source establishes shipped client behavior; only actual authenticated responses establish the current account-specific contract. Bank access permissions, device waiting periods, supported products, OTP channels, fees and settlement status remain server-controlled. The app must show errors and unsupported steps explicitly, preserve pending/unknown outcomes and never substitute a demo receipt for a real transaction.

This is an independent compatibility application and development build, not an official bank release. Official recovery/registration and unsupported bank steps open [BSC En Línea](https://bscenlinea.com.do/onlinebanking/) using the browser's legitimate session, CSRF and CAPTCHA flow.
