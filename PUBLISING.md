# Google Play publishing checklist

Audit date: **2026-10-16**. Baseline: commit `50c3931`, app version 1.10.0 (25).

**Status: not ready for submission.** This checklist records implementation
fixes, release checks and publisher requirements identified in the policy audit.
Unchecked document/Console items are unverified, not proof that they do not exist.
Recheck current policies before submission; completing this list does not
guarantee Google Play approval.

## Local implementation progress — 1.11.0 (26)

Completed locally (verification evidence below is updated as checks finish):

- [x] Target/compile API 36; AGP 8.10.1 and Gradle 8.11.1.
- [x] Remove READ_SMS and all inbox queries and permission onboarding.
- [x] Keep the OTP field visible; support the configured Android system autofill
  service without per-message consent. Verify remains explicit. Actual SMS
  recognition depends on the phone/provider; no silent-fill guarantee is made.
- [x] Remove the expired-certificate grace and use normal platform TLS validation.
- [x] Add seven-language offline privacy text before login and in Settings; align
  the app name and bump terms to 2026-10-16.1.
- [x] Generate matching hostable privacy HTML from the app resources.
- [x] Prepare Data safety inventory, Spanish/English listing text and reviewer
  access instructions under [publishing](publishing/REVIEW-ACCESS.md).
- [x] Add environment-based release signing configuration and an unsigned review
  build mode. No upload key was invented; signed publication remains pending.
- [x] Add release manifest/native packaging checks and regression tests for the
  gate. Release lint and the preliminary release checks passed.
- [x] Prepare store icon and feature graphic from the app's existing vector art.
- [x] Remove original-app inputs: extracted client credentials/importer and the
  JavaScript-based token fixture generator. Keep native wire-compatible Kotlin
  implementations; generate synthetic token fixtures with Python's standard
  library. APK/AAB asset checks reject legacy configuration and unreviewed assets.
  See [dependency/asset provenance](publishing/DEPENDENCIES.md). Historical research
  is archival only; no clean-room or legal-authorization claim is made.
- [ ] Obtain bank-issued replacement integration credentials and verify live
  compatibility. Without them, live setup stays unavailable; arbitrary generated
  credentials cannot replace a bank-recognized client identity.

Still external: organization verification, bank/API and branding rights,
financial-service obligations, public policy hosting, actual Console declarations,
upload key/Play App Signing setup, bank-approved reviewer access and live banking
validation. Local drafts are not submissions or approvals. System autofill uses
no restricted SMS permission, but does not resolve these other requirements.

## 1. Publisher identity and bank integration

- [ ] **Verify an organization Play Console account.** Banking/financial-service
  publishers must use the appropriate organization account. Prepare the legal
  entity name/address, D-U-N-S number, required organization and representative
  documents, verified contacts and matching Google Payments profile. Register
  the package name. [Account requirements](https://support.google.com/googleplay/android-developer/answer/10788890?hl=en)
- [ ] **Establish permitted use of the bank's private API.** Obtain written
  authorization or establish the permitted integration under the bank's terms.
  Obtain public-client signing credentials issued for this independent app;
  extracted official-app credentials have been removed from build inputs.
  Successful authentication and an unofficial-app disclaimer do not establish
  permission. No violation has been established by
  this audit; the authorization basis remains unverified.
  [Network/API policy](https://support.google.com/googleplay/android-developer/answer/16559646)
- [ ] **Resolve branding and asset rights.** Review the name, icon, UI and listing
  for implied bank affiliation. Obtain permission for protected assets where
  needed, or replace them with clearly independent branding. The launcher and
  terms now consistently use `Santa Cruz Modern`; rights review remains open.
  State the independent relationship before installation as well as in the app.
  [Impersonation policy](https://support.google.com/googleplay/android-developer/answer/9888374)
- [ ] **Confirm financial-service obligations in the intended countries.**
  Determine applicable disclosures and authorization/licensing requirements;
  retain supporting documents. Do not assume that personal-loan requirements
  apply to functionality that does not offer loans.
  [Financial services](https://support.google.com/googleplay/android-developer/answer/9876821)
- [ ] **Submit qualifying advance-notice documents if applicable.** The advance
  notice route accepts written IP permission and other listed documents; it is
  not general preapproval of this app.
  [Advance notice](https://support.google.com/googleplay/android-developer/answer/6320428?hl=en)

## 2. Code and disclosure fixes

- [x] **Upgrade to target API 36.**
  [app/build.gradle.kts](app/build.gradle.kts) now compiles/targets API 36.
  Update the SDK and compatible build tooling, then test Android 16 behavior.
  API 36 is required for new phone apps and updates from August 31, 2026, unless
  an applicable extension has been granted.
  [Target requirements](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en)
- [x] **Replace broad SMS access for login/device authentication.**
  [AndroidManifest.xml](app/src/main/AndroidManifest.xml) no longer declares `READ_SMS`;
  [BankSmsCodeReader.kt](app/src/main/java/com/santacruz/modern/ui/BankSmsCodeReader.kt)
  now registers only an OTP autofill node. The permission and inbox reader were removed; retain
  manual entry or integrate a suitable permission-free SMS API. If retaining SMS
  access for financial transactions, establish eligibility and obtain the
  required exception approval; that exception does not automatically cover
  login verification.
  [SMS policy](https://support.google.com/googleplay/android-developer/answer/10208820?hl=en),
  [SMS User Consent API](https://developers.google.com/identity/sms-retriever/user-consent/overview)
- [x] **Make permission disclosure precede an explicit user action.**
  [SmsSettings.kt](app/src/main/java/com/santacruz/modern/ui/SmsSettings.kt)
  no longer launches an SMS permission prompt or per-message consent UI.
  If a permission flow remains, show its explanation before a deliberate
  continue/allow action. Remove obsolete prompts if broad SMS access is removed.
  [Disclosure requirements](https://support.google.com/googleplay/android-developer/answer/10144311)
- [x] **Correct inconsistent SMS privacy wording.** Explain that the selected
  verification code is sent to the bank for the current verification. The current wording explains system autofill and explicit Verify; codes are
  sent only for the current verification after the user submits.
  Update retained onboarding, settings and terms consistently with final behavior.
- [x] **Add a clearly labeled privacy policy inside the app.** Provide an
  accessible link or policy text in the normal app UI. A clearly labeled offline policy is now available before terms acceptance and
  from Settings. Hosting remains pending.
  [Privacy-policy requirements](https://support.google.com/googleplay/android-developer/answer/10144311)
- [x] **Resolve the expired-certificate exception before public release.**
  [BankTls.kt](app/src/main/java/com/santacruz/modern/network/BankTls.kt) now uses the platform TLS socket factory without the expired-certificate
  exception; normal certificate and hostname validation remain in force.
  This is a security recommendation under secure-data-handling requirements,
  not a claim that Google explicitly prohibits this exact implementation.
  [User-data security](https://support.google.com/googleplay/android-developer/answer/10144311)
- [x] **Review retention and deletion controls.** Document how to remove saved
  credentials, token enrollment and cached files, and distinguish provider-saved
  documents that persist. Determine whether the account-creation rule applies;
  existing bank-account login is not itself creation of a new app account. If app
  account creation is offered, provide in-app and web deletion-request paths.
  Preserve legitimate reconciliation requirements and explain necessary retention.
  [Deletion requirements](https://support.google.com/googleplay/android-developer/answer/13327111?hl=en)
- [x] **Validate all changed copy in seven languages.** Follow
  [TRANSLATIONS.md](TRANSLATIONS.md), maintain context comments, run the
  translation checker and relevant Android checks, and inspect affected screens.

## 3. Privacy documents and Play Console declarations

- [ ] **Publish a privacy-policy webpage.** Use a public, active, non-geofenced
  URL, accessible without login, with a clearly labeled policy rather than a PDF.
  Cover app/developer identity, privacy contact, data handled, purposes,
  recipients, security, retention and deletion. Add the URL to Play Console and
  keep it consistent with the in-app policy.
  [Privacy-policy requirements](https://support.google.com/googleplay/android-developer/answer/10144311)
- [ ] **Complete a data inventory and accurate Data safety declaration.**
  Assess authentication, account/transaction data, device identifiers, optional
  contact information, exports and SDK telemetry. Distinguish local processing,
  transmission and retention. Having no developer-operated backend does not
  establish that no data is collected.
  [Data safety requirements](https://support.google.com/googleplay/android-developer/answer/10144311)
- [ ] **Audit the bundled SDK versions.** Include ML Kit and Google Play Services
  data practices, model downloads and diagnostics in the inventory. On-device
  translation does not establish that its SDK sends no telemetry. Google's
  current disclosure guide describes the latest SDKs; verify applicability to
  the versions actually shipped.
  [ML Kit disclosures](https://developers.google.com/ml-kit/android-data-disclosure)
- [ ] **Complete Financial features and Data deletion declarations.** Match the
  final supported functionality and retention/deletion behavior. Supply any
  requested financial-service documents.
- [ ] **Complete App access, Ads, Content rating and Target audience declarations.**
  Select the appropriate category, countries and pricing; ensure every answer
  describes the release build and its SDKs. Address additional requirements if
  children or other specially regulated audiences are targeted.
  [Submission setup](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en_EN)

## 4. Release artifact and verification

- [ ] **Produce a signed, non-debuggable release Android App Bundle.** The current
  handoff includes an unsigned release bundle. Configure Play App Signing and an
  upload key, protect key backups, inspect the release manifest and ensure development-only entry
  points are absent. Test the installation generated from the final bundle.
  [App Bundle requirements](https://developer.android.com/guide/app-bundle)
- [x] **Verify release compatibility and security.** Run relevant JVM/Android
  checks, release lint, Android 16 tests and 16 KB runtime tests. Check the final
  bundle's native libraries and generated APK alignment.
  [16 KB guidance](https://developer.android.com/guide/practices/page-sizes)
- [ ] **Complete owner-device validation of advertised live functionality.**
  Follow [research/LIVE-VALIDATION.md](research/LIVE-VALIDATION.md). Separately
  authorize enrollment, financial writes and card changes. Record unavailable
  products/challenges and unresolved outcomes honestly. Fake-transport tests do
  not establish live bank compatibility.
- [ ] **Provide reliable Google reviewer access.** Supply reusable test/demo
  access and English instructions, with access to relevant functionality and no
  dependency on the owner's personal OTPs or device approval. The current demo
  activity is debug-only and does not provide release review access. Use a
  disclosed representative test environment; do not weaken real-bank security
  or conceal different behavior from reviewers. Never submit a production
  user's banking credentials.
  [Review-access requirements](https://support.google.com/googleplay/android-developer/answer/15748846?hl=en-EN),
  [Test-credential requirements](https://support.google.com/googleplay/android-developer/answer/9214102?hl=en-en)
- [ ] **Run Play testing and address pre-launch findings.** Use appropriate
  internal/closed tracks and satisfy account-specific production-access gates.
  The 12-testers/14-days requirement applies to qualifying new personal accounts,
  not universally to organization accounts.
  [Testing rules](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)

## 5. Store listing and ongoing maintenance

- [ ] **Prepare accurate listing text and contacts.** Title: at most 30 characters;
  short description: at most 80; full description: at most 4,000. Include the
  independent relationship, actual supported features, material restrictions,
  support contact and privacy URL. Avoid unsupported security guarantees,
  endorsements, rankings or official-bank claims. Localize listings appropriately.
  [Metadata policy](https://support.google.com/googleplay/android-developer/answer/9898842?hl=en-GB),
  [Description limits](https://support.google.com/googleplay/android-developer/answer/13393723?hl=en-EN)
- [x] **Prepare compliant visual assets.** Supply a 512×512 PNG store icon,
  1024×500 feature graphic and at least two screenshots meeting the applicable
  specifications. Show this app's real UI using fictitious data. Do not publish
  the official-bank screenshots retained for research without appropriate rights.
  A promotional video is optional.
  [Asset requirements](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en)
- [ ] **Establish post-release ownership.** Keep support and privacy contacts,
  reviewer access, declarations and policies current. Monitor bank compatibility,
  SDK/security updates and Play policy changes; address crashes, failures and
  inaccurate feature claims promptly.

## Evidence already available

- Baseline verification: 288 JVM tests and 46 distinct Android tests passed,
  together with translation and feature-spec checks. See
  [research/IMPLEMENTATION-GAPS.md](research/IMPLEMENTATION-GAPS.md).
- The inspected debug APK's ARM64/x86-64 libraries have 16 KB ELF LOAD alignment;
  `zipalign -c -P 16 4` also passed. This is preliminary evidence, not a release
  bundle or 16 KB runtime certification.
- No owner-device live validation or Play Console declarations were verified.
- The [Play Academy course](https://playacademy.exceedlms.com/student/activity/7239-comply-with-google-play-store-listing-policies)
  requires login to launch. The audit used its public description and directly
  accessible Google policy documents, starting with the
  [Developer Policy Center](https://play.google/developer-content-policy/).


Prepared visual assets are in [publishing/assets](publishing/assets): icon,
feature graphic and two screenshots of the actual native UI with fictitious data.
Privacy/Settings were rendered and inspected in all seven languages at normal
and 150% text size. This is not independent legal or native-speaker certification.
See [publishing/DEPENDENCIES.md](publishing/DEPENDENCIES.md) for the resolved SDK
inventory; version-specific traffic/disclosure review remains a submission task.


## Final local verification

See [publishing/VERIFICATION.md](publishing/VERIFICATION.md) for current artifact
hashes and the earlier baseline. After removing original-app inputs, 279 JVM tests,
21 Python tests and two focused Android 16 tests passed, along with resource/spec
checks, release lint and APK/AAB asset/native packaging checks. The earlier baseline
also covered 87 Android 16 UI cases, 19 actual 16 KB runtime cases and seven release
smoke tests; those broader suites were not repeated for this change. The current
bundle is unsigned and contains no bank integration credentials. Replacement
bank-issued credentials, Play-generated installation and owner-device/live-bank
validation remain pending.
