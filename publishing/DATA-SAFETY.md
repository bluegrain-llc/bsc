# Data safety preparation

Draft for 1.12.0. This is a source inventory, not a submitted or approved Play
Console declaration. Validate the final release artifact, SDK versions and
publisher/bank relationships before answering the form.

| Data or activity | Purpose / destination | Retention and user control |
| --- | --- | --- |
| Username, password, security answers and OTPs | Owner-initiated authentication/verification sent directly to Banco Santa Cruz | Bank session and OTPs in memory; optional remembered username/password encrypted with biometric-gated Android Keystore; explicit removal available |
| Account/customer identity, balances, history and recipients | Bank reads and owner-reviewed operations, directly with the bank | In-memory app state; bank retains its own records |
| Payment amounts, recipient details and optional memo/contact data | Explicit beneficiary, payment, transfer or card/travel actions sent to the bank | In-memory app state; opaque durable uncertainty markers contain no operation details |
| Android ID, device model/manufacturer and OS version | Bank device binding and signed API compatibility | Android-provided identifier; encrypted token binding may retain its value |
| Native Token BSC seed, binding and recovery phase | Local OTP generation; seed originates from bank enrollment | Encrypted Keystore storage excluded from backup; bank-confirmed unlink or reconciled local deletion |
| Approved SMS message or Android autofill code | Optional one-message User Consent parses a bank code transiently; approved SMS-only login can auto-verify, other operations and keyboard autofill require Verify | No broad SMS permission or inbox query; Android approves each eligible message, no message/code storage or logging; switch and manual fallback |
| Statements, CSV and QR exports | Explicit local preview, save, share or print | Preview closure/next-launch cleanup; temporary export cleanup after one day on next launch/export; saved-provider copies persist |
| Clipboard | Explicit copy to the owner's clipboard | Token clipboard marked sensitive and cleared on renewal/exit; card clipboard marked sensitive and cleared when hiding/leaving, with best-effort one-minute cleanup while the process lives; other copied information follows platform behavior |
| Contract translation | ML Kit translation on-device; model download from Google | Translated text in memory; downloaded models persist for reuse |
| SDK diagnostic/device/installation/usage data | Google Play Services code scanner 16.1.0, auth-api-phone 18.2.0 and ML Kit translation 17.0.3 | Verify installed SDK data disclosures and dependency tree; do not claim zero collection merely because processing is on-device |
| Identity-document/facial verification | Bank/provider website opened by the owner when bank enrollment requires it | Separate website flow; no native capture or storage in this app |
| Language, terms acceptance and channel preference | Local user settings | Local preferences until app data is cleared |

Source entry points: `LiveBankScreen.kt`, `MobileBankClient.kt`,
`BiometricCredentialStore.kt`, `EncryptedTokenStore.kt`, `BankSmsCodeReader.kt`,
`TokenContractContent.kt`, `StatementPdf.kt`, `RecipientCodes.kt` and
`LiveAccountTools.kt` under `app/src/main/java/com/santacruz/modern`.

Before submission:

- Resolve the publisher's legal identity and any bank authorization/contractual role.
- Map each transmitted data type to the current form, including ephemeral processing
  and applicable sharing exceptions; do not equate direct-to-bank transport with
  no collection. Verify optional/required collection for each feature.
- Audit resolved SDK dependencies and traffic using fictitious data. Google's
  guide describes latest SDKs; it is not version-specific proof for these pins.
- Confirm no ads/monetization or developer analytics have been added to the final build.
- Declare deletion accurately: this app uses existing bank accounts and has no
  developer account-registration service; deleting local data does not close a
  bank account or delete bank records/provider-saved files.
- Publish the generated policy, insert its real URL into Play Console and keep
  privacy policy, listing, declarations and runtime behavior consistent.

References: [User Data](https://support.google.com/googleplay/android-developer/answer/10144311),
[ML Kit disclosure guide](https://developers.google.com/ml-kit/android-data-disclosure).
