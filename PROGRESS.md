# Santa Cruz Modern — work checkpoint

Updated: 2026-10-14. Installed and opened 1.4.3 on the connected phone; logout, loading and saved-login presentation updated.

## Current build

- Version: **1.4.3**, version code **13**; package `com.santacruz.modern`.
- Installed and launched successfully on **Samsung SM-G996B / Android 15**, primary user 0.
- APK: `app/build/outputs/apk/debug/app-debug.apk`. Retained release: `artifacts/santacruz-modern-1.4.3-dev.apk`; latest alias: `artifacts/santacruz-modern-dev.apk`.
- SHA-256: `27e3e1c8d5abe6a1bc293ee44d36d7806d6504e4206da1ca90d887a4562c949e`.
- Current development signing key is retained in the current user’s Android home. Future updates preserve the installed signature.
- Workspace has no Git metadata; no commits or pushes made.

## Completed in this session

### Optional SMS code reading (1.1.1)

- Added runtime `READ_SMS` permission request through **Leer código por SMS** on supported live login, beneficiary, transfer and payment verification screens.
- Reads recent inbox messages received since the verification screen opened, while that screen is resumed and the user enabled reading, for at most five minutes.
- Suggests an unambiguous 4–6 digit code when sender or message identifies Banco Santa Cruz. Actual bank SMS format has not been validated on the owner's phone.
- **Usar código del SMS** fills the appropriate code field. Submission remains an explicit action. Combined question/token challenges retain separate fields.
- Permission denial leaves manual entry available. SMS bodies and codes are not logged or persisted.
- Implementation: `data/BankSmsCode.kt`, `ui/BankSmsCodeReader.kt`, and integrations in the three live verification screens.

### Optional saved biometric login (1.2.0)

- Previously, credentials were memory-only. Added explicit **Recordar usuario y contraseña con huella** opt-in on the live login screen.
- Entered username/password are encrypted before login submission, after biometric approval. Saving does not establish that the bank accepted those credentials.
- AES-256-GCM blob lives in private preferences; Android Keystore key requires strong biometric authentication for every use and is invalidated by changes to biometric enrollment. Plaintext credentials are not persisted or logged. Backup remains disabled.
- With saved credentials, launch opens the live screen and attempts one automatic biometric unlock. Successful unlock submits a normal bank login automatically.
- Cancellation, unavailable biometrics or lockout leaves manual login available. **Eliminar acceso guardado** removes the encrypted blob and key. Logout closes the bank session but retains opted-in saved credentials.
- Bank SMS challenges and device approval remain enforced. Biometric login does not fix the reported code-verification failure.
- Added `security/BiometricCredentialStore.kt` and `security/BiometricLogin.kt`; changed `MainActivity` to `FragmentActivity`; added AndroidX Biometric 1.1.0.
- Updated welcome/login wording, README and DESIGN to describe optional encrypted credential storage.

## Verification completed

- APK assembly and all **162 unit tests** passed on the final build.
- **11 live-screen emulator tests** passed, including four new cases for automatic biometric submission, cancellation/manual fallback, explicit save opt-in and forgetting access. Bank transport is fake.
- **2 credential-store emulator tests** passed: encrypted persistence/recreation and Keystore rejection without biometric approval.
- **1 real system biometric prompt test** passed: encryption followed by decryption after two emulator fingerprint authentications. No bank login was sent by this test.
- Earlier SMS inbox integration test passed after fixing synthetic-message insertion permissions and shell quoting in the test fixture.
- Final APK installed and launched on the emulator. HTTPS download bytes matched the APK hash above.
- Emulator fingerprint/PIN enrollment created for biometric testing was removed afterward.
- No personal bank credentials or codes were requested, captured or used for tests. No real bank monetary operations were performed.

## Download serving

Stable LAN URL requested by the user:

`http://192.168.0.100:8081/app-debug.apk`

It serves the current APK at the build path when the HTTP server is running. Rebuilding replaces that file; the link does not need to change. Device must reach this computer on the local network.

**At this checkpoint, port 8081 is not listening.** Earlier server process has stopped. Restart when download serving is needed:

```sh
python3 -m http.server 8081 --bind 0.0.0.0 \
  --directory /extra/dkropachev/bsc/app/build/outputs/apk/debug
```

Chrome warned about the unencrypted HTTP APK download. A private Tailscale HTTPS proxy was configured using:

```sh
sudo tailscale serve --bg --https=8443 http://127.0.0.1:8081
```

Previously verified HTTPS URL:

`https://dkropachev-ai-rig.tail62c9f9.ts.net:8443/app-debug.apk`

It requires the phone to be connected to the same Tailscale network and the local HTTP backend to be running. Recheck `tailscale serve status` when resuming. An unrelated public Funnel on port 443 already existed and was left intact; the APK was not published through it.

## Outstanding issues and last interaction

### Bank code submission fails on the owner's phone — explicitly deferred

User reported that entering a code did not let them in, then asked to set that problem aside.

- Exact bank error, challenge type and resulting screen remain unknown.
- Asked whether the button was disabled, an error appeared, or the app returned to login; no answer was received.
- Inspected login challenge mapping and repeated all 44 `MobileBankClientTest` cases successfully. These synthetic tests do not establish that the owner's real login works.
- Client preserves leading zeros and replay challenge data. Device enrollment/approval can remain required after code entry. Do not assume that either explains the actual failure without the phone's response.
- No fix for this failure was claimed or implemented. Resume only when the user requests it; ask for the visible message or a redacted screenshot, never credentials or OTPs.

### Google Play Protect blocks browser installation

User saw **App blocked to protect your device**. `READ_SMS` is the likely trigger; actual device classification has not been independently confirmed.

- Google's guidance says browser-installed APKs declaring sensitive SMS permissions can be blocked in supported markets.
- Suggested USB development installation; it is not a guaranteed exemption from Play Protect checks.
- Recommended longer-term change: replace broad `READ_SMS` access with SMS User Consent for individual incoming code messages. **This replacement has not been implemented or specifically approved.** Keep biometric login intact if pursuing it.
- Reference: https://developers.google.com/android/play-protect/warning-dev-guidance

User enabled USB debugging and said the phone was connected. Both checks found only `emulator-5554`; `lsusb` showed no phone. **No physical phone installation occurred.**

When resuming USB installation:

```sh
. ./scripts/android-env.sh
adb devices -l
```

Resolve physical connection/authorization first. Do not mistake the emulator for the phone. Once a single physical USB device is authorized, target it explicitly:

```sh
./scripts/install-debug.sh -d
```

The script rebuilds, installs and launches the app. Use `-s <serial>` if multiple physical devices are connected. Avoid reading the owner's SMS inbox, private app data or full logs during troubleshooting unless the task explicitly requires and authorizes it.

## Useful commands

```sh
./gradlew --console=plain :app:assembleDebug :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.santacruz.modern.LiveScreenTest
```

Interactive biometric round-trip test requires an enrolled strong biometric and explicit test argument:

```sh
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.santacruz.modern.BiometricPromptTest \
  -Pandroid.testInstrumentationRunnerArguments.biometricTouchTest=true
# Authenticate each of the two prompts; on an enrolled emulator:
adb emu finger touch 1
```

Keep APK artifacts in sync after future builds. Continue respecting the bank's challenge/device/session controls and the existing separation between live banking and demo data.

## USB installation follow-up — 2026-10-14

- Physical phone: **Samsung SM-G996B, Android 15**, primary Android user 0. USB RSA authorization succeeded after the owner revoked debugging authorizations and approved the new prompt.
- Installed the retained **1.2.0 / version code 4** APK with `adb install -r`; installation and cold launch succeeded. Package `com.santacruz.modern`; original APK/signing identity preserved. Hash remains the value recorded above.
- Original SDK path is unavailable to the current local user. Installed the pinned SDK under `/home/dmitry.kropachev/.local/share/santacruz-tools`; ignored `local.properties` now points there. Standard project scripts work with this toolchain.
- Fresh `./gradlew --console=plain :app:testDebugUnitTest --rerun` passed: **162 tests, 0 failures, 0 errors, 0 skipped**. Reports: `artifacts/test-results/unit-usb-followup/`.
- Initial physical-device run: **12/14 UI tests passed**. Two history tests timed out because the transaction row was below the visible area. Inspection showed **1 visible / 1 loaded**; history had loaded correctly.
- Updated only `LiveScreenTest.kt`: wait for loaded history, scroll the lazy list to transaction rows, and verify filter result counts plus actual row visibility. Production app code is unchanged.
- Rebuilt identical app source plus updated checks in a separate temporary QA package, `com.santacruz.modern.qa`, since the original APK signing key is unavailable. **All 14 UI tests passed on the phone**: three demo transaction tests and eleven simulated live-screen tests. Evidence: `artifacts/test-results/phone-usb/qa-instrumentation.txt`. The QA app and both instrumentation packages were removed afterward; the owner's main app remains installed.
- Actual installed main app opened a real anonymous bank session and rendered five visible public FAQ questions. Evidence: `artifacts/phone-public-api-qa.json`. No personal login, money instructions, OTP delivery or device enrollment were submitted by these checks.
- SMS permission remains denied. No SMS inbox, personal credentials, account data, stored access or live-operation safety markers were read/changed by these checks. Credential-store/guard/SMS-fixture tests were excluded from the owner's main installation.
- Personal login/OTP and saved biometric system-prompt round trip on this phone remain unverified. The earlier reported code-submission failure has not been fixed or claimed resolved.

## Default remembered login — 1.2.1

- User explicitly requested remembering username/password by default. The first login now defaults the remember checkbox on when strong biometrics are available and no access is already saved. The owner can uncheck it. Credentials still require system biometric approval before AES-GCM storage; every future unlock requires biometrics and then submits normal bank login. Bank OTP/device checks remain intact.
- Keep the remember choice enabled after saving so a corrected manual retry can save corrected credentials. Existing saved access is not overwritten by a manual login unless remembering is selected.
- Updated README/DESIGN, version 1.2.1 (5), and live-screen tests for default saving, explicit opt-out, and unavailable biometrics.
- Build and **162 unit tests passed**. **16 phone UI tests passed** in the isolated QA package. Reports: `artifacts/test-results/default-login/`.
- Current APK/new signing key certificate differs from the originally installed 1.2.0. Direct USB update was attempted and Android rejected it with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. The original APK signing key could not be found in this environment. The new development key is retained in the current user's Android home for future updates.
- Phone still has original 1.2.0. A replacement needs explicit owner approval before removing it. Preserve local demo state, pending-operation markers and explicit exports during migration. Android Keystore access cannot migrate across uninstall; require credentials again, and the changed signing identity can cause bank device approval again. No phone replacement has occurred.

## Completed follow-up — 1.3.0 installed for owner testing

- Owner approved replacing the original 1.2.0 because its signing key was unavailable. Encrypted local-data backup was validated; four files were restored and verified byte-for-byte before 1.2.1 launch. Old biometric ciphertext was excluded because uninstall destroys its Keystore key. Temporary backup/key were removed after verified restoration. Evidence: `artifacts/default-login-migration.json`.
- Updated normally from 1.2.1 to 1.3.0 with the new stable signing key; app data and current Keystore access are preserved.
- Remembered biometric login defaults on for the first login when strong biometrics are available; opt-out and manual fallback remain supported.
- Account-card details show actions; history is a separate explicit action with no automatic transaction request. Demo and live navigation return from history to account details.
- Full-screen first-use independent-app notice, terms reading plus explicit acceptance before any banking access, and persistent versioned acceptance. Contact `bluegrain.lcc@gmail.com`; no developer name or invented store listing. Liability clause preserves mandatory rights.
- Account-recipient QR sharing, QR/numeric-barcode scanning and preview, beneficiary validation/review/save first, then same-bank/other-bank transfer entry. No passwords/OTPs/session tokens in recipient QR payloads. International/IBAN and unknown third-party formats are explicitly unsupported.
- **171 unit tests and 30 physical-phone checks passed**, including consent persistence/gating, deferred history, bank-owned source selection, scanned other-bank form prefill without automatic writes, real Keystore protection, provider/safety-scope isolation, and actual native camera opening/cancellation. All destructive fixtures ran only in `com.santacruz.modern.qa`; QA apps were removed afterward.
- The final version-footer fix reads installed package metadata instead of showing hardcoded 1.1.0; final APK was rebuilt and reinstalled successfully afterward.
- Owner’s first-use notice was visible after launch. Acceptance was left to the owner. No personal banking credentials or SMS inbox were captured and no real money/OTP delivery was sent by these checks. Personal login, original code-verification failure and accepted live beneficiary/transfer instructions remain owner-specific and unverified.
- Evidence: `artifacts/test-results/features-1.3.0/`, `artifacts/features-1.3.0-qa.json`.

## Real-login launch fix — 1.3.1

- Owner found fictional data from the preserved demo session and requested real login. Normal MainActivity now always opens LiveBankScreen after terms acceptance, regardless of demo preferences or whether biometric access has been saved. Exiting real login closes the activity; it never switches to demo.
- Demo moved into a non-exported, debug-only DemoActivity for internal QA; no launcher or normal-app navigation enters it. Logout remains bounded and can finish independently of activity closure.
- Existing build/unit and 31 isolated phone checks completed before the owner requested stopping tests. No further testing is authorized unless the owner asks again.
- User requested to test personally. Installed 1.3.1 with a normal data-preserving update, removed QA apps and opened MainActivity. No owner credentials or live account data inspected.

## API feedback and SMS setup — 1.4.0 installed

- Installed 1.4.0 (10) on Samsung SM-G996B, primary user 0, with a data-preserving update. ADB reported install Success and MainActivity cold launch Status: ok.
- Audited native bank calls: login and chained account/challenge reads, OTP delivery/channel reads/verification, device enrollment/approval, account/history/FAQ reads, beneficiary lists/catalogs/validation/save/delete/challenges/contracts/reconciliation reads, payment payer/payee/balance/quote/network-fee/challenge/contract/submit/reconciliation flows, and logout. Each uses current-action loading labels and secure viewport-level feedback.
- Added API error/uncertain-outcome dialogs with explicit acknowledgement, retaining inline details. Uncertain writes preserve existing safety markers and never suggest automatic retry. Logout waits for the client-bounded request; failure is acknowledged before app exit.
- Added first-setup READ_SMS request after terms acceptance; Configuración provides permission/automatic-fill controls. Denial/revocation/manual entry remain supported. Removed permission/use-code buttons from verification screens. Always-mounted foreground-only readers fill empty code fields and preserve manual input, with a five-minute limit and per-message deduplication. SMS bodies/codes never logged, stored or forwarded. Context-labeled OTPs can be recognized despite other numeric text in the same message.
- Updated SMS privacy terms/version before the new permission prompt. No developer name displayed; support contact unchanged.
- Debug assembly passed. No synthetic/unit/device tests were run, respecting the owner's stop-testing request. The owner subsequently explicitly requested real phone/credential validation of login/SMS/account flow; that targeted validation remains pending private owner input/fingerprint. Never ask for credentials/codes in chat or send money for validation.

## Resumed testing and SMS permission crash fix — 1.4.1

- Owner explicitly requested testing again. On-phone startup reproduced the SMS permission crash, `IllegalArgumentException: Can only use lower 16 bits for requestCode`. AndroidX Biometric transitively selected Fragment 1.2.5, whose FragmentActivity rejects modern Activity Result request codes. Added explicit Fragment 1.8.9; rebuilt and updated the phone without clearing app data or Keystore.
- Android’s SMS permission dialog now opens on Samsung SM-G996B without another recorded crash. Owner permission decision and private login/fingerprint remain pending. Never automate terms acceptance or SMS grants in the owner’s main installation.
- All 172 unit tests passed. Updated SMS parser expectations for explicit OTP labels alongside account/phone numbers and rejection of conflicting labeled codes. Added native permission denial/settings-grant/restart regression, loading/error acknowledgement checks, and delayed-account API feedback checks. Synthetic inbox checks are restricted to emulators.
- All 25 targeted UI checks passed in an isolated Android 15 / API 35 QA emulator installation with placeholder configuration and no INTERNET permission. They cover native permission denial/settings grant/restart, terms gating, loading/back blocking, repeated API errors, deferred history/actions, saved-login behavior, and actual synthetic SMS-provider autofill including manual input preservation and separate question/token fields. Three initial assertions/fixtures were corrected: dialog versus inline duplicate text, masked field verification through fake-bank requests, and a supported SMS challenge type. Emulator identification was broadened for the default AOSP image; all final checks ran without skips. The owner’s phone inbox, credentials and bank-operation markers are untouched by synthetic checks. Evidence: `artifacts/api-feedback-sms-1.4.1.json` and `artifacts/test-results/api-feedback-sms-1.4.1/`.

## Account actions and joined Transferir/QR control — 1.4.2

- Removed Transferir, Pagar and standalone QR-transfer shortcuts from the main live account list; Beneficiarios remains. Account details provide payment and a shared Transferir control with two distinct accessible actions inside one rounded outline: normal transfer on the left, QR/barcode recipient scanning on the right. Existing account-source selection and beneficiary-first scan flow are preserved.
- Applied the same joined control to post-beneficiary transfer shortcuts and internal demo account actions; removed demo home transfer/payment/scan shortcuts and transfer/payment navigation tabs. Updated existing navigation checks to enter through account details.
- Debug build passed. All 7 targeted isolated emulator UI checks passed, covering account actions/history, account-specific payer selection, the QR-side beneficiary flow without bank writes, and existing demo transfer/payment/account flows. No broad test rerun or real bank instructions.
- Installed 1.4.2 (12) on Samsung SM-G996B, user 0, with a normal data-preserving update. ADB install Success, cold MainActivity launch Status: ok, installed version confirmed. Evidence: `artifacts/account-actions-1.4.2.json` and `artifacts/test-results/account-actions-1.4.2/`.

## Logout, loading, saved-login form and FAQ — 1.4.3

- Investigated native session closure and the retained original POST home/signOut contract. Local access was already cleared, but unconfirmed remote closure used the generic request-error heading; inactivity plus revocation failure did too. Dedicated session notices now say Sesión cerrada en este dispositivo, preserve the bank-side uncertainty warning, and exit after acknowledgement when needed. Old request errors clear when logout starts. Successful void JSON null responses are accepted; rejected, malformed, HTTP failures and timeouts remain unconfirmed. No retries. Actual owner-specific server reply was not captured.
- Removed bank-request spinners from buttons, page rows, balance cards and progress bars. The secure blocking modal is the sole bank-request progress indicator. SMS waiting status stops showing a spinner while the controller is disabled.
- Saved-login reopening restores the username, fixed eight-star password indicator and checked Recordar usuario. The indicator is not a credential and is never submitted. Both saved-login entry actions require biometrics; editing the password switches to manual input. A username-only AES-GCM preview uses a separate Android Keystore key and is authenticated against the exact encrypted credential blob. No username or password is stored in plaintext. The password key still requires strong biometric authentication per use. Old saved logins migrate the preview only after authorized decryption; forgetting removes both records/keys.
- Moved FAQ to an accessible help icon in the top bar. Login/API errors in LiveBankScreen use only the modal; embedded error cards removed.
- Final debug assembly and all 174 unit tests passed. All 27 final isolated emulator UI/Keystore checks passed with no skips or failures, covering successful/offline/timed-out logout, a single spinner, saved logout/reopen/biometric resubmission, encrypted preview persistence/binding/migration/removal, manual fallback, FAQ navigation and modal-only login errors. QA used fake bank transports and no INTERNET permission. No owner credentials/inbox were inspected and no real financial instructions were sent by tests.
- Installed 1.4.3 (13) on Samsung SM-G996B, user 0, with a normal data-preserving update; install Success, launch Status: ok, installed version confirmed. Existing saved records remain compatible; their preview appears after one successful fingerprint unlock. Evidence: artifacts/session-login-1.4.3.json and artifacts/test-results/session-login-1.4.3/.

## Account-linked cards — 1.5.0 (14)

- Added memory-only bank product/card records while keeping persisted Account and MobileBankClient.accounts() compatible. Signed catalogue reads are cached once per session; partial card failures retain account usability and a card-specific retry. Associations, identity merging and payment matching use confirmed bank IDs; unconfirmed records remain separate. DOP/USD balances and credit-product identity/labels are preserved.
- Added compact home previews with independent taps and +N, a horizontal account card panel, a compact unlinked group, masked details, balance privacy, explicit history/currency reads, exact card payment selection and entry-aware Back navigation. Test/accessibility markers hash bank identities to avoid exposing a possible PAN.
- Implemented verified scalar Visa usage controls with reviewed settings/consequences, explicit supported challenges, read-back confirmation and an independent durable cards uncertainty guard. Unsupported activation, classic block/unblock, loss/theft, travel, statement delivery, nested settings and debit protocols use explicit official-channel handoffs. No full reveal/CVV/wallet enrollment support was added. Source evidence and limits: research/API-CARDS.md.
- Corrected two issues found by verification: confirmed catalogue/account links now project the credit-product profile identity into exact payment matching, and payment option reloads invalidate selection indices and refresh bank balances. UI fixtures exclude the read-only catalogue POST from financial-write assertions and target actual dropdown descendants/Back controls.
- All 192 unit tests, 34 emulator regression checks and six final card UI checks passed. Fake data/transports covered zero/one/many/duplicate cards, linked/unlinked and debit/credit records, separate currencies, exact payment/funding selection, nested taps, both Back paths, privacy, large text, 48 dp targets, a single modal, confirmation/challenges, rejected/uncertain writes, read-back, reconciliation and logout cleanup.
- Installed 1.5.0 (14) on Samsung SM-G996B through adb install -r; launch and version confirmed. The first installation timestamp remains unchanged. Retained 1.4.3 and verified its APK hash matches the phone's previous installation. No user data, credentials or Keystore records were cleared. Owner biometric/login and read-only bank relationship/eligibility confirmation remain pending. No real financial or card-state instructions were sent by tests.

## Silent background card reads — 1.5.1 (15)

- Implemented the owner's follow-up preference: card catalogues, details and usage-settings metadata load in separate background jobs. These reads do not affect the blocking account loader and do not produce loading/error/retry UI. Empty panels, product-only previews, incomplete masked records and unavailable detail fields remain hidden.
- Refreshing accounts also refreshes cards in the background. Independent generations/cancellation protect navigation/logout from late card responses, and expired sessions clear private state.
- All 193 unit tests and 38 emulator checks passed, including new delayed/partial/failed read and logout cases. Tests use fictitious data and fake transports, without real financial/card writes. Installed 1.5.1 (15) as a data-preserving update on the owner's phone, confirmed launch/version and unchanged first-install timestamp, and retained 1.5.0.

## QR entry and sharing — 1.5.2 (16)

- Added automatic native scanner launch on entry, direct rescan, compact retry/manual fallback and callback cancellation on leave. Explicit recipient/bank/currency review remains required before Beneficiarios.
- Moved the receiving QR to the first content below compact navigation, with account/currency and sharing next. Optional holder editing and concise guidance sit below the primary action. The PNG payload/export provider are unchanged.
- 193 unit tests and 34 QR/live emulator checks passed, including decoding the displayed QR after a holder edit and normal/2x text layout. Native smoke testing requires Google Play Services, unavailable in this emulator. Isolated phone QA and production installation could not run because the phone disconnected. Built signed 1.5.2 (16) and retained 1.5.1; phone installation remains pending reconnection.

## Automatic SMS verification — 1.6.0 (17)

- Replaced live autofill-plus-submit flows with shared automatic current-challenge SMS verification for login/device checks, payments/transfers, beneficiaries and card management. Supported SMS/email choices are remembered without bank contacts or OTP data. Fresh bank-offered eligibility is checked before delivery, while absent delivery choices permit passive waiting only, without inventing a send request.
- Automatic mode hides OTP fields/buttons. A one-minute timeout, read/permission/delivery/metadata failure, non-SMS method or unsuccessful automatic answer enables manual entry; manual editing stops automation. Scoped keys, original-request timestamps and callback checks prevent duplicate or stale answers. Combined security questions still require explicit completion. Contracts and original operation confirmations/independent uncertainty guards remain enforced.
- Updated settings/onboarding and versioned terms to describe automatic code submission. Fixed a shared-method layout overlap discovered by the controller tests and added a manual fallback for failed method lookups.
- 193 unit tests, 58 final emulator checks and one isolated permission QA check passed. Synthetic SMS/fake transports exercised actual automatic login, transfer/payment, beneficiary deletion and confirmed card-change state machines, including uncertain outcomes without retries. No owner inbox or real financial instructions were used.
- Installed 1.6.0 (17) through a data-preserving update, confirmed version/launch and unchanged first-install timestamp, and retained earlier APKs. A separate native QR camera smoke attempt remained inconclusive with restricted phone input; temporary QA packages were removed.

## Login connection diagnosis — 1.6.1 (18)

- Read the existing owner-phone error dialog without submitting credentials or requesting a code. Its generic connection message was independently explained by a TLS-only probe: the mobile server's DigiCert certificate expired at 2026-10-14 23:59:59 UTC (19:59:59 Dominican time) and remained in service. OpenSSL validation returned error 10. Public certificate metadata is retained in `artifacts/bank-tls-2026-10-15.json`.
- Added fixed, privacy-safe login error messages for expired certificates, other TLS failures, DNS failures and timeouts. Nested Android certificate exceptions are recognized. TLS verification, signed requests, automatic SMS behavior and independent submission guards remain unchanged. The app cannot repair the bank's certificate; personal login remains blocked until bank-side renewal.
- 197 unit tests and all 28 login-screen emulator checks passed, including expired-certificate feedback without retries or OTP delivery and the existing automatic SMS cases. Installed 1.6.1 (18) with `adb install -r`, confirmed version and unchanged first-install timestamp, and retained 1.6.0. No owner login attempt was made. A final TLS check still returned expiration error 10.

## Requested certificate expiry exception — 1.6.2 (19)

- Implemented the owner's subsequent request to ignore the certificate error through a seven-day exception for the exact observed bank leaf certificate. The exception stops October 21 at 23:59:59 UTC. Platform trust is tried first; the fallback verifies the full path against platform roots with only the pinned leaf's expiration relaxed, and retains hostname, issuer validity, TLS usage and explicit revocation checks. No global TLS defaults or HTTP retry behavior change.
- Real Android probing exposed Conscrypt reporting this expired leaf as a generic missing-anchor error. The fallback handles that case only when it can rebuild a valid path to an actual platform root; untrusted chains still fail.
- All 208 unit tests passed, including 11 TLS cases for exact identity, trusted/missing/untrusted issuers, expiration boundaries, revocation, unrelated trust failures, normal platform acceptance and foreign-origin rejection. An explicitly enabled Android public-endpoint probe passed with no credentials, signatures, login, OTP or account requests. This verifies connectivity, not personal authentication.
- Installed 1.6.2 (19) via `adb install -r`, verified version and unchanged first-install timestamp, and retained 1.6.1. No owner app launch or login attempt was made. Installation and certificate scope are recorded in `artifacts/tls-grace-1.6.2.json`.
