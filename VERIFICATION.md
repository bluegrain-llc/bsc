# Verification — 14 October 2026

The original package was downloaded and inspected, and a native Android development app was built. The goal is blocked on verification of the owner's authenticated banking stages on their Android device; all independent implementation and research work is ready for that check.

| Requirement | Evidence | Status |
| --- | --- | --- |
| Download requested app | `research/apk/dom.com.santacruz-2.0.11.apk`, provenance, SHA-256, verified APK signatures/source stamp | Verified; downloaded from documented mirror |
| Investigate underlying API | `research/API.md`, static controllers/templates, signed anonymous session and FAQ response | Verified investigation; private contracts inferred from shipped code |
| Investigate app workflows | `research/WORKFLOWS.md`, official manual, 18 official screenshots, 28 original-runtime PNG/XML files | Verified public/static evidence |
| Build modern Android app | Kotlin/Compose source, assembled and signed `artifacts/santacruz-modern-dev.apk` | Verified build |
| Core demo behavior | Three emulator tests covering review/authorization, payments, errors and persistent balances; screenshots | Verified with fictional data |
| Native live UI behavior | Seven emulator tests using injected bank simulator: question/combined challenge, device gating, account/history search/details, error isolation, public FAQ and reviewed beneficiary deletion | Verified against simulated responses |
| Export and write-scope isolation | Two emulator checks: FileProvider exposes only explicit export cache; beneficiary reconciliation cannot clear money markers | Verified |
| Real native public API | `artifacts/native-public-api-qa.json`: actual Android anonymous session and live FAQ render in the final v1.1 APK, bound to its version and SHA-256; secure-window flag | Verified without personal login |
| Real personal-account login, enrollment, account/history reads | Owner must sign in on their Android device | Unverified |
| Real transfer/payment quotes, OTP delivery and accepted instructions | Owner-specific backend responses and explicit on-device actions needed | Unverified; no money or OTP delivery sent during research/tests |

Current version: **1.1.0, version code 2**. Final unit suite: **159 tests, 0 failures, 0 errors**. Device suite: **12 tests, 0 failures, 0 errors**, API 35 emulator. Copied JUnit results are under `artifacts/test-results/`. After removing backend category codes from the public FAQ UI, the existing FAQ emulator test passed again (1 test, no failures/errors); `device-final-faq/` records that targeted recheck. The final APK then loaded actual public FAQ content without personal login or OTP delivery, as recorded in `artifacts/native-public-api-qa.json`. Domain/transport tests verify integer money, atomic persistence, idempotency, HMAC vectors, session/device gates, separate question/token answers, opaque challenge replay, recipient validation/add/delete contracts, bank quote integrity and durable uncertain-outcome protection. Statement export tests check exact signed cents, quoted text, spreadsheet formula protection and account isolation.

Visual checks cover welcome, dashboard, transfer form, review, demo receipt, history, payments and enlarged text. Secondary text was darkened to give 5.33:1 contrast against the ivory background. Screenshots contain fictional data; real-bank screens disable screenshots. Keyboard-safe scrolling and explicit confirmation were exercised by the emulator tests.

Live mode never replaces a failed bank response with sample balances. App credentials/OTPs/session tokens remain in memory. Durable live-operation records are opaque UUID markers for money and beneficiary writes; clearing requires explicit reconciliation and separate scopes. Explicit CSV exports use the private export cache; old files are removed on the next launch/export after a day. Financial transport has no automatic retries.

Known boundaries: native support currently covers personal login/device challenges (including combined question/token), account details/history filters/export, same-bank/other-bank beneficiary management, saved-recipient transfers and own card/registered-service payments. Extended original workflows remain documented. Contact-specific OTP delivery, virtual-token/liveness activation and some account-specific contract steps use the official channel until their full native protocol is proven. The bank's exchange-rate API returned an internal error during research. All private stages still need owner-specific backend verification.

Private verification starts with login/account display only. Share status/error codes with the developer; keep passwords and OTPs on the device. This is an independent development build, not an official bank release.


## Physical phone follow-up — 14 October 2026

Installed the retained **1.2.0 (4)** APK on **Samsung SM-G996B / Android 15** by authorized USB ADB. Installation and cold launch succeeded. `artifacts/phone-public-api-qa.json` records real public FAQ rendering in that installed APK without personal login.

Fresh unit suite: **162 tests passed**. Initial phone UI suite: **12/14 passed**; two history checks assumed transaction rows were visible without scrolling. The phone already showed one loaded transaction. Updated the tests to scroll and verify displayed rows/filter counts. All **14 UI checks passed** in a separate QA package containing unchanged production source. Results are under `artifacts/test-results/phone-usb/`; fresh unit XML is under `artifacts/test-results/unit-usb-followup/`. Temporary QA/instrumentation apps were removed, leaving the original signed main app installed.

Personal login, OTP verification, actual account/history reads and real fingerprint-backed saved login on this phone remain unverified. No automated check requested/read bank credentials, read the SMS inbox, sent money/OTP instructions, enrolled the phone or changed live-operation safety markers.


## Default remembered login — 1.2.1

Remembering username/password now defaults on for a first login with available strong biometrics; the owner can opt out. Saving still waits for the real system biometric prompt, and launch still unlocks saved access before automatic bank login. Existing saved access/manual login and unavailable biometrics retain their fallback behavior.

Build, 162 unit tests, and 16 physical-phone checks in the isolated QA package passed. Evidence: `artifacts/test-results/default-login/`. The new APK is `artifacts/santacruz-modern-1.2.1-dev.apk`, SHA-256 `145a090d22d6c6adc102ab1b784c949950cfddb9e64590a44eef943dadec1a3a`. Direct update of the installed 1.2.0 failed because its original signing key is unavailable. The phone retains 1.2.0 pending owner approval for replacement/data migration; saved Keystore access would require credentials again.


## Version 1.3.0 — installed for owner testing

Final APK SHA-256: `5a2bd3cb8db9d6cf0ecb54f015b0f8e39994ce3cc8f7dc2a3eb5e93df3e0ba86`. USB update and cold launch succeeded on Samsung SM-G996B / Android 15. **171 unit tests and 30 phone checks passed** in the isolated QA app; records are under `artifacts/test-results/features-1.3.0/`. The version-label-only follow-up rebuilt successfully and the resulting APK was installed afterward. QA apps were removed; main app data/current Keystore access preserved.

Verified: first-use notice and explicit versioned terms acceptance before banking access; default remembered biometric login and fallback; action-focused account details with deferred history; bank-offered source selection; recipient QR codec and leading-zero preservation; QR/barcode preview before beneficiary validation/save; separate same-/other-bank routing; real Keystore authorization rejection; scoped exports and uncertainty markers; actual Google camera scanner opening/cancellation. International/IBAN and unknown QR formats remain unsupported. Camera optical decoding of a physical printed sample and owner-specific bank writes were not performed.

Support contact: bluegrain.lcc@gmail.com; developer name withheld as requested. Terms limit liability only where permitted and preserve mandatory consumer rights. No public app-store listing was provided. Personal login/OTP and live beneficiary/transfer completion remain unverified; no real monetary or OTP-delivery instruction was sent by these tests.


## Real-login launch — 1.3.1

Installed and opened 1.3.1 (8), SHA-256 `48afd447f45d77cb7d6cf71004d3ab03ab764b386f65932f955713c4a682e9bf`, preserving existing app data and current Keystore access. Normal launch now enters real-bank login after consent; saved demo state is ignored and demo lives only in an internal non-exported debug activity. Existing checks completed before the owner requested stopping testing. Further testing is left to the owner unless explicitly requested again.

## API feedback and SMS setup — 1.4.0

Debug assembly passed. Installed 1.4.0 (10) on Samsung SM-G996B, primary user 0, with `adb install -r --user 0`; ADB reported Success. MainActivity cold launch returned Status: ok. Existing app data retained. No automated tests run. Personal login, SMS autofill and account loading await private owner interaction on the phone.

## SMS permission crash fix and resumed testing — 1.4.1

Testing was reauthorized by the owner. Reproduced the native startup permission crash on Samsung SM-G996B, traced it to transitive Fragment 1.2.5 rejecting Activity Result request codes, and explicitly selected Fragment 1.8.9. Debug assembly and all 172 unit tests passed. Installed 1.4.1 (11) with a data-preserving update; the actual phone now opens Android’s SMS permission dialog without another recorded crash. APK SHA-256: `154c1d6a2ee2c3307d12187f630cb2545e31da570ac79f32629802bfdafd1b6c`.

All 25 unique targeted native UI checks passed after correcting test fixture/assertion mismatches; none remain skipped or failing. These ran in an isolated Android 15 emulator with synthetic SMS, fake bank transports, placeholder client configuration and no INTERNET permission. They verify first-run permission denial/manual fallback/settings grant/persistence, terms gating, deferred history, biometric login behavior, loading/back blocking, repeated error acknowledgement, SMS message deduplication, automatic code filling without auto-submission, manual-code preservation, and combined question/token separation. These results do not validate actual bank-specific SMS formats or the owner’s personal login. Actual phone permission decision and private fingerprint/login input remain pending. No real money instructions or beneficiary changes were sent. Evidence: `artifacts/api-feedback-sms-1.4.1.json` and `artifacts/test-results/api-feedback-sms-1.4.1/`.

## Account actions and joined Transferir/QR control — 1.4.2

Debug assembly passed. Seven targeted UI checks passed in an isolated API 35 emulator with fake bank transport and no INTERNET permission: account actions/history, account-specific source selection, the QR-side beneficiary prefill without automatic writes, and four existing demo account/transfer/payment cases. Existing tests now enter transfers/payments through account details. No real bank transfers or beneficiary changes were made. Installed 1.4.2 (12) on Samsung SM-G996B, primary user 0, with a data-preserving update; ADB reported Success and MainActivity cold launch Status: ok. Installed version confirmed. APK SHA-256: `5865c09c15076d434e447fe3987010cea559c3a54ec6ef116f680a35c0f34514`.

## Logout and saved-login presentation — 1.4.3

Final debug build and all 174 unit tests passed. All 27 isolated emulator UI/Keystore checks passed, without skips. Regression coverage includes successful/null, offline and timed-out logout; local data removal; no automatic retry; session-specific warnings; a single modal progress indicator after biometric login and during account reads/logout; saved username/starred indicator/checked remembering after logout/reopen; fingerprint gating without submitting the mask; manual opt-out; encrypted username preview persistence, binding, migration and removal; top-bar FAQ and modal-only login errors. Tests used fictitious credentials/SMS and fake bank transports in a QA app without INTERNET permission. Actual owner-specific logout server response was not captured.

Installed 1.4.3 (13) with a data-preserving update on Samsung SM-G996B, primary user 0. ADB reported install Success and MainActivity launch Status: ok; installed version confirmed. Older saved logins populate their encrypted username preview after the next successful fingerprint unlock. APK SHA-256: `27e3e1c8d5abe6a1bc293ee44d36d7806d6504e4206da1ca90d887a4562c949e`. Evidence: artifacts/session-login-1.4.3.json and artifacts/test-results/session-login-1.4.3/.

## Account-linked cards — 1.5.0 (14)

Delivered `artifacts/santacruz-modern-1.5.0-dev.apk`, SHA-256 `ac42599ac7362de987f5b9050a152d6c30497e16746a92a3b39f8fc434ee24d1`. The same debug signing certificate verified before installation. Samsung SM-G996B accepted a normal `adb install -r`; launch returned `Status: ok` and installed version 1.5.0/code 14. The original installation timestamp remains `2026-10-14 10:14:48`. The retained 1.4.3 APK's hash matches the phone's previous installed APK. No app data, terms, saved login or Keystore records were cleared.

| Check | Evidence | Result |
| --- | --- | --- |
| Domain/network regression | 192 JUnit tests, including card catalogue and administration tests | Passed, no failures/errors |
| Live UI, feedback and guard regression | 34 API-35 emulator checks in `ui-regression.txt` / `ui-regression-results.xml` | Passed, no skips/failures |
| Final card UI after private-ID marker hardening | Six checks in `cards-ui-final.txt` / `cards-ui-final-results.xml` | Passed, no skips/failures |
| Zero/one/many cards, confirmed and unconfirmed relationships, duplicate identities and currencies | `LiveCardsTest` and fake-bank UI fixtures | Passed |
| Exact payment destination and eligible deposit funding; no masked-digit matching or stale list indices | `LiveCardsTest`, `LiveCardsScreenTest`, existing payment/transfer checks | Passed |
| Nested taps, `+N`, both Back paths, unlinked group, privacy, deferred history, 48 dp controls and 2x text scale | `LiveCardsScreenTest` | Passed |
| Supported scalar usage controls, suspend/enable, explicit confirmation and opaque single/combined challenges | `LiveCardAdministrationTest`, native UI flow | Passed against fictitious bank responses |
| Rejected/uncertain writes, failed/mismatched read-back, logout races, explicit reconciliation and scope isolation | Card unit tests and `ExportAndGuardTest` | Passed |
| Unsupported services and contract/challenge handoffs | Card tests and source evidence in `research/API-CARDS.md` | Explicit handoffs; no fabricated completion |
| Real account/card relationships, catalogue overlap, bank-specific eligibility and status | Owner phone login/biometric approval and read-only inspection | Pending owner confirmation |

Tests use fake signing inputs, fictitious cards and injected transports. They do not submit owner payments, card blocks or reports. The native card write test changes only a simulated control. Real-bank requests during the owner's final check must stay read-only. Activation, classic blocking/unblocking, loss/theft, travel, statement delivery and unproven/nested/debit protocols remain in the official channel; native support is limited to the verified usage-control contract. Full PAN/CVV reveal and wallet enrollment are excluded.

Release/install evidence: `artifacts/account-linked-cards-1.5.0.json`. Test artifacts: `artifacts/test-results/account-linked-cards-1.5.0/`.

## Background card reads — 1.5.1 (15)

The owner explicitly requested silent background card reads and no widget when card data is unavailable. Catalogue, detail and usage-setting metadata reads now use separate cancellable jobs instead of the blocking account/action loader. Ordinary read failures show no modal, banner, retry notice or empty panel. Only successfully discovered records with masked details are eligible for previews; product-only summaries do not produce card widgets. Missing detail fields and empty panels are omitted. Explicit account refresh restarts the background card catalogue. Logout, Back and generation changes invalidate late results; expired bank sessions clear private state.

193 unit tests and 38 API-35 emulator checks passed without skips, failures or errors. New checks cover partial/all card-read failures, delayed catalogues while account actions remain usable, absence of spinners/errors/placeholders, failed detail fields, filtering incomplete/product-only records and logout during a pending read. Existing native confirmation/challenge and independent guard checks also passed. Fake transports only; no real financial or card-state writes.

Installed through `adb install -r` on Samsung SM-G996B; launch `Status: ok`, version/code verified, first installation timestamp unchanged and previous 1.5.0 APK retained. SHA-256: `c69e566a4e331b55bbe55660611dadc833447043089a048ce6f520ae66deccac`. Evidence: `artifacts/background-cards-1.5.1.json`, `artifacts/test-results/background-cards-1.5.1/`.

## QR entry and sharing — 1.5.2 (16)

Scanner entry now starts the native QR/barcode scanner automatically once per screen entry. Explicit rescan starts it again directly; cancellation/failure retain manual input and leaving invalidates callbacks. The receiving QR is the first content below compact navigation, with account/currency and the share action next; holder editing is optional below the action.

193 unit tests and 34 relevant emulator checks passed without skips or failures. QR checks cover automatic entry without a button tap, no relaunch on recomposition, rescan, manual bank/currency requirements, disposal/late results, explicit beneficiary review, top-first QR layout at normal/2x text scale, and decoding the displayed QR after a holder edit. Tests use fictitious recipients and fake bank transports.

The initial mixed device run had one environmental failure in NativeScannerSmokeTest because the AOSP emulator has no Google Play Services; the 34 applicable emulator checks passed again independently. An isolated `com.santacruz.modern.qrqa` build was prepared with INTERNET and READ_SMS explicitly removed, but the owner phone disconnected before native-camera validation/install could run. Native-camera validation and the production phone update remain pending reconnection. The original scanner SDK implementation is unchanged.

APK: `artifacts/santacruz-modern-1.5.2-dev.apk`, SHA-256 `f3546aefb455e9f95256f41d8026baad4a0f89350c9547cfcf8620b933c226d5`. Version 1.5.1 is retained. Evidence: `artifacts/qr-entry-1.5.2.json` and `artifacts/test-results/qr-entry-1.5.2/`.

## Automatic current-step SMS verification — 1.6.0 (17)

Installed a normal data-preserving update on Samsung SM-G996B; launch/version/code confirmed and the original installation timestamp is unchanged. Earlier signed APKs remain retained. SHA-256: `6ceffeb589515399a83aea2c433c30a14755841e141f24a3b1d5ea42e591ec43`. Updated terms version 2026-10-14.3 and settings explain automatic verification and remembered channel choice.

193 unit tests, 58 emulator UI/inbox/operation checks and one isolated SMS-permission QA check passed with no skips/failures in their final runs. Cases include remembered SMS/email selection, exact bank delivery IDs, automatic code-less login, combined question completion, duplicate/stale callbacks, direct and rescan-independent reading, timeout, unsupported contact methods, provider/metadata failures, manual overrides, failed automatic answers, explicit confirmation before automatic transfer/payment/beneficiary/card OTP continuation, and preservation of the money guard after an uncertain automatic answer. The displayed OTP retains leading zeroes in the wire payload; codes are not displayed in the automatic path, persisted or logged.

Permission denial/settings grant/restart was tested in a separate emulator package with dummy signing configuration and INTERNET explicitly removed. Inbox fixtures were synthetic emulator messages; bank transports were fake. No owner SMS inbox or real financial/card-state endpoint was used by tests. A separate attempt to validate the earlier native QR feature on the phone did not reach the camera window while device input was restricted; that check is inconclusive, and its isolated QA packages were removed. The scanner implementation is unchanged by this SMS release. Actual account-specific bank MFA still requires owner verification.

Evidence: `artifacts/automatic-sms-1.6.0.json` and `artifacts/test-results/automatic-sms-1.6.0/`.

## Expired mobile-bank certificate — 1.6.1 (18)

The owner-phone dialog showed the generic connection error. A separate public TLS-only handshake against `mobile.bscenlinea.com.do:8443` returned certificate validation error 10: the leaf certificate expired at October 14, 2026 23:59:59 UTC (19:59:59 Dominican time). The phone's current UTC clock matched the investigation clock. No HTTP authentication request, bank code request, owner inbox access or financial instruction was performed during diagnosis. Public certificate dates, identity and fingerprint are in `artifacts/bank-tls-2026-10-15.json`.

The login modal now distinguishes certificate expiration from other TLS, DNS and timeout failures using fixed messages and diagnostic codes. Neither exception messages nor private request details are exposed. Certificate validation remains enabled. This changes error reporting; successful personal login cannot be verified until the bank renews its certificate.

197 unit tests and 28 emulator login-screen checks passed with zero failures or skips. The new fake-transport UI test injects an Android-style expired-certificate handshake, asserts the bank-renewal explanation, excludes raw diagnostic details and verifies exactly one anonymous request with no retries or OTP delivery. Existing automatic-SMS login checks also passed. Evidence: `artifacts/test-results/login-tls-1.6.1/`.

Installed 1.6.1 (18) on the owner phone using a data-preserving update; package version and unchanged first-install timestamp were confirmed. No application launch, login retry or SMS request was performed. Retained 1.6.0. APK SHA-256: `aaea4174b86532e66badf265caddc2ada9e7cfb9cf70144666c7310f74d79657`. Installation evidence: `artifacts/login-tls-1.6.1.json`. The final public TLS check still reported certificate expiration.

## Owner-requested expiry exception — 1.6.2 (19)

The owner explicitly requested ignoring the certificate error. The implementation permits only the exact previously inspected bank certificate through a seven-day expiry grace window, ending October 21, 2026 at 23:59:59 UTC. Normal platform trust remains the first path. The fallback requires the pinned expired leaf within the window and validates the complete chain against platform roots at the moment before leaf expiry, while issuer/root dates are checked against the current time. TLS server/key usage, the fixed bank origin and the platform hostname check remain enforced. Explicit revocation and other specific validation failures are rejected; no process-wide trust defaults change.

208 unit tests passed with no failures/skips, including 11 TLS checks using captured public certificates and fake platform trust results. Coverage includes the real bank certificate's cryptographic chain, omitted roots, missing/wrong issuers, untrusted roots, different leaves, the exact seven-day cutoff, explicit/nested revocation, unrelated platform errors, normal trusted renewal and rejection of foreign origins before a connection is made.

The first Android probe revealed that Conscrypt described the expired leaf as a generic missing-anchor error. A bounded fallback now rebuilds that path against actual platform roots, and the final opt-in Android public-endpoint probe passed. It issued only an unsigned GET to the public server root: no customer credentials, signing headers, anonymous/authenticated sessions, SMS requests, owner inbox reads or financial instructions. Global hostname-verifier/socket-factory defaults remained unchanged. Personal login still requires owner verification. Evidence: `artifacts/test-results/tls-grace-1.6.2/`.

Installed 1.6.2 (19) through `adb install -r`, confirmed version and unchanged first-install timestamp, and retained 1.6.1. No owner app launch/login attempt was made. APK SHA-256: `64b140cf7dd667c6d9259fd5e866a68ac230638cfd26b69447b1bde28de25a4c`. Installation evidence: `artifacts/tls-grace-1.6.2.json`.

## 22 October 2026 — streamlined Token BSC onboarding, owner build 42

Delivered **1.12.13 (42)** through the owner-authorized local-update path.
Application source: `cc60c1b039d4bbaa5cb4b880b6abb145c5f42df7`.
Exact signed APK SHA-256:
`2d28d02a9547e41135ec56a5809c0200795052511ee18095e869f4f008e5f69a`.
The original is registered as `owner-build-42`; the next committed candidate
is **1.12.14 (43)**.

The configured non-debuggable live build passed packaging, manifest restrictions,
16 KB native alignment, retained signing/integration checks and full live lint.
Only guarded upgrade instrumentation was distribution-signed. The exact installed
owner-build-41 original was replaced by those exact candidate bytes on two fresh,
network-blocked API 35 emulators: pending PROOF and ACTIVE token states. Both passed
saved-access ciphertext/key binding, seed/owner/device/phase, locale, settings,
terms, independent uncertainty-marker and UID preservation plus seven negative
update checks. The phone updater pinned the local manifest, used replacement
installation, and verified exact APK/signing/configuration, unchanged UID and
English locale. No bank action or biometric approval was automated. Versioned
terms renewal remains an owner action; saved-access/token availability behind
that notice is established by the upgrade fixtures, not by unlocking owner data.

Validation: **331 JVM tests**, **142 Python tooling tests**, and **135 distinct
successful Android cases** across retained API 35 runs, with no selected skips.
`artifacts/ci/token-onboarding-summary.json` reconciles later passing cases
against earlier fixture failures; original reports remain retained. The expiry
fixture was corrected to exceed the actual 30-minute default session timeout.
The separate Google APIs emulator exercised Android's actual one-message prompt
with synthetic SMS and fake banking: approval continued activation once, while
denial retained usable manual verification. This harness is external to the
ordinary offline inventory.

The contract and SMS fallback screenshots cover all seven languages at normal
and 150% text size; agreement/decline, scrolling and fallback controls remain
reachable. Updated terms/privacy text, translation contexts, linked glossary,
layouts/flows and generated diagrams pass their checkers. The semantic audit
keeps native-token setup as an explicit pilot boundary and preserves explicit
financial, unlink, device-registration and security-setup verification. Visual
inspection is not independent linguistic or legal certification.

Private build, manifest, upgrade and installation receipts are retained under
`~/.local/share/bsc-owner-updates/local-1.12.13-42-delivery`. This establishes
the recorded local API 35 upgrade scope, not the full CI/API 26/36 matrix or
owner-account bank acceptance. Authenticated banking remains owner-validated.

## 22 October 2026 — active-token presentation revision for 1.12.14

Confirmed local activation now hides app-owned token setup/help on signed-out
and authenticated home and normal verification screens. Settings retains only
active status and Revoke. Generated codes are internal; manual/offline viewing
and copying are retired. Activated and bank-confirmed Revoked completions have
separate headings and Done. Pending and uncertain states never claim success.
Management restores Settings after a required sign-in, and cancellation preserves
the token. Terms acceptance advances to 2026-10-22.2.

Local checks passed: **334 JVM tests**, **142 Python tooling tests**, debug build
and lint, translation/context validation, and linked UI contract validation.
The retained API 35 fake-bank runs contain **144 distinct successful Android
cases**, including the final dialog-Back return regression and the actual Play
services SMS approval/denial check. Selected skips are zero. Reports are in
`artifacts/ci/token-presentation-flows`,
`artifacts/ci/token-presentation-languages`,
`artifacts/ci/token-presentation-final-return`, and
`artifacts/ci/token-presentation-real-sms`. Earlier failed fixture output is
retained separately; the final return test uses the dialog's Back control rather
than the parent Activity dispatcher.

Visual inspection covers all seven languages at normal and 150% text size:
quiet active homes, active Settings, pending/recovery/unavailable Settings, and
distinct activation/revocation completions. This is fixture and presentation
evidence; it does not establish owner-account bank acceptance. The requested
merged-source signed build/install follows green PR CI and its own exact signed
upgrade checks; it is not claimed by these UI results.

## 22 October 2026 — merged-source local owner build 43

Delivered **1.12.14 (43)** from merged PR #26 source
`4c6534d62cb8891a46051a66648f894be9bf3ffb` after its exact PR revision passed CI.
Exact signed APK SHA-256:
`f65b5bbee7fe13a858ac15dd79e50828ec55dad76026d95a7b241fe6e7d5bf15`.
The original is registered as `owner-build-43`; the next committed version is
**1.12.15 (44)**. This is an owner-authorized local build, not a promoted GitHub
candidate.

Exact PR CI reports record 334 JVM tests and 261 API 35 offline Android cases
with no failures or selected skips, plus successful fixture upgrade checks.
The configured live build passed lint and packaging checks with the retained
signing and integration identity. Only guarded upgrade instrumentation was
signed for verification. The exact installed owner-build-42 original was
replaced with these exact APK bytes on fresh, network-blocked API 35 emulators
in PROOF and ACTIVE token states. Both reports passed saved-access/token/locale/
settings/terms/independent uncertainty-marker and UID preservation plus all seven
negative update checks. This establishes the recorded local upgrade scope,
not the full API 26/36 release matrix.

The manifest-pinned guarded phone updater verified installed bytes, signing,
integration, unchanged UID and app language. App startup was confirmed.
Terms 2026-10-22.2 require the owner’s acceptance; no owner vault, bank operation
or biometric approval was automated. Fake-bank presentation and real Android
SMS-prompt coverage are recorded above, not claimed as owner-account acceptance.

Build, packaging, manifest, exact signed-upgrade and installation receipts are
retained privately in `~/.local/share/bsc-owner-updates/local-1.12.14-43`.
