# Owner-device validation

Historical checklist prepared for the Android 1.11.0 (26) development build.
The bounded read-only 1.12.3 session appended below supersedes the earlier
not-run statement only for its explicitly listed checks. Emulator tests use fictitious identities and fake bank transports;
their results do not establish account eligibility or server compatibility.

## Build and installation

Build from this checkout with `./scripts/build-debug.sh`. The APK is
`app/build/outputs/apk/debug/app-debug.apk` (package `com.santacruz.modern`).
Record its SHA-256 with `sha256sum app/build/outputs/apk/debug/app-debug.apk` so
results identify the exact binary. The prepared build's SHA-256 is
`b0c9afc0524e8da3500b676325905357abe359dcd7ec2950bc83d32a8c2d5cf5`;
recompute it after rebuilding. Automated verification details are recorded
in [the implementation audit](IMPLEMENTATION-GAPS.md).

The owner can transfer and open the APK on the phone. For an explicitly selected,
authorized USB installation, replace `OWNER_DEVICE_SERIAL` with the chosen serial:

```sh
adb -s OWNER_DEVICE_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
```

Do not uninstall or clear app data to solve an installation problem: that can remove remembered access, Token BSC
state and unresolved-operation markers. A signature mismatch requires diagnosis.
This package is separate from the official Banco Santa Cruz app.

## Read-only validation session

The owner enters credentials, challenge answers and biometric approvals directly
on the phone. Record only the build hash, Android version, flow, outcome, time
and a sanitized bank error identifier. Do not copy passwords, OTPs, token seeds,
account numbers, balances, statement contents or session data into reports.
Keep real-bank screenshot protection enabled.

| Check | Owner action and expected result | Result |
| --- | --- | --- |
| Startup | Open the app. Read/accept terms if requested, choose language, and open the privacy policy. No SMS permission is requested. Real login appears; no demo balances appear. | Not run |
| Login | Enter credentials on the phone. Complete only the bank-requested challenge. The account list appears after bank approval; an error stays visible without a fabricated success. | Not run |
| Device approval | If offered, record that approval is required. Stop before requesting registration; arrange a separate owner-approved enrollment session. A pending device must not reveal accounts. | Not run |
| SMS verification | When an SMS challenge appears, the editable code field and Verify button remain visible. Check whether the phone’s configured autofill service offers the code; type it manually if not. Autofill alone must not send it. | Not run |
| Account reads | Refresh once. Compare the offered accounts, currencies and balances with the official channel on the phone. Hidden balances remain hidden when privacy is enabled. | Not run |
| Account history | Open an account, then its history. Check dates, debit/credit direction, search and filters against the official channel. No transfer is submitted. | Not run |
| Statements | On a bank-supported product, open the statement list and an offered closed period. Check account/period identity and PDF rendering on the phone. Missing eligibility must be explicit. | Not run |
| Save statement | Explicitly save one PDF to a chosen local folder; verify the file opens. Cancel a second save and verify it creates no file. Delete the validation copy when finished if no longer wanted. | Not run |
| Existing Token BSC | If this app already has an active token for the same owner/device, open it and verify renewal. Background the app and verify the code disappears. Do not enroll, unlink or expose the code in a report. | Not run |
| Offline token | If an active token exists, log out and open offline viewing. Cancel biometric unlock once: no code appears. Approve once: code appears, then closes after one minute or on backgrounding and requires a new unlock. | Not run |
| Logout and relaunch | Log out, relaunch and verify protected account/history/PDF content is gone. Remembered credentials and enrolled token state follow the owner's existing choices. A bank logout failure is reported accurately. | Not run |

A displayed local token is not proof that the bank accepts it. Bank acceptance
can be recorded if the owner-initiated login itself requests and accepts that
specific token. Otherwise leave acceptance unverified.

## Separately approved state-changing checks

These are outside the initial read-only session. Record an explicit owner choice
before starting each relevant flow, its intended effect and its final result.

- Device registration or Token BSC enrollment: bank contract/storage consent,
  bank-hosted identity verification if requested, final bank confirmation and
  recovery after interruption. Returning from a browser is not confirmation.
- Required password/security-question setup: only if the bank requires it;
  owner enters all values, then confirms fresh login works.
- Beneficiary, transfer, payment or card operations: agree the exact recipient,
  amount/currency or card/state first. Review fees and consequences on the phone,
  authorize explicitly, and verify the result in the official channel.
- Uncertain outcomes: stop retries. Check bank history or the corresponding
  recipient/card status before using reconciliation. Do not clear a marker just
  to continue testing.

## Result record

For each session retain a sanitized record with these fields:

- Date/time and timezone; APK SHA-256; app version; Android version.
- Checks attempted and passed, failed, unavailable or not attempted.
- Exact sanitized error code and the step where it appeared, if any.
- Whether the bank confirmed the result; any unresolved outcome and next step.

Unavailable products or challenges are not passes. Keep enrollment, token
acceptance, financial writes and card changes marked unverified until their
specific owner-device checks have actually completed.

## Authorized read-only account/service validation — 2026-10-18

Signed test update **1.12.3 (30)**, Android **15**, installed APK
SHA-256: `874dca79df6a57f9d1a734fa70e1ab9d99c4ebb1f682059013ac73c1d00496cc`. The installed file was pulled and its hash compared with
the signed local distribution APK. Existing app data was retained. The owner
authenticated using the phone's fingerprint prompt; credentials and codes were
not read or recorded. Screenshot protection stayed enabled.

- Reproduced DOP account → Pay → Services → registered service failure on the
  previous build (`INVALID_RESPONSE`); field-only diagnostics identified omitted
  balance-response `payeeNumber` (`SERVICE_BALANCE_PAYEENUMBER`).
- After correction, two registered services displayed their bank-returned balances
  without that parser error. Missing echoes use only explicit bank-owned contract
  metadata; a registration ID is never substituted for a contract number.
- Pay and Transfer opened from the selected DOP account both hid the source picker
  and retained that account. The account-list balance subtitle was absent.
- No amount was entered, quote requested, financial confirmation performed or
  operation submitted. The phone was left on the selected account's details.

This bounded read-only result does not establish payment/transfer success, token
acceptance, statement compatibility, settlement or general bank authorization.
Earlier checklist rows remain historical and must not be treated as passed.

## Owner-authorized service-payment reproduction — 2026-10-19

Private preview **1.12.4 (33)**, APK SHA-256
`b781b27fcb831ecbd49254dde83bde93809cf3f7eac113d9d10f534b9d1c7d7c`.
The owner authorized a registered service's total-balance payment from the
specified account and prepared its form on the phone. The agent pressed
**Continue and request quote** once. The app displayed its generic
`INVALID_RESPONSE` failure before a quote/review appeared.

No final confirmation, payment submission, challenge answer or financial retry
was performed. The installed error does not identify whether input preparation,
transport response validation or quote interpretation failed. It does not prove
that the bank declined the payment, and the exact failing field remains unknown.
The local null-network parser correction and field-only diagnostics require
verification in a new forward release before any claim of live compatibility.


## 2026-10-20 UTC: Dinno quote validation on owner 1.12.5 (34)

The promoted, exact signed 1.12.5 APK was installed through the guarded updater.
After owner authentication, the prepared registered-service form matched Dinno.
Selecting Total balance and requesting a quote once returned
`INVALID_RESPONSE [QUOTE_ELECTRONICTAXAMOUNT]`, before review. No payment was
submitted. The owner requested account ending 1409; the account-scoped form hides
the source selector, and the blocked preflight did not reach review to confirm
that payer independently. No raw bank response or credential was captured.

A separate fictional regression demonstrates that the previous parser rejected
fractional-cent electronic tax. The recovered reference client's
`getTotalDebigBalance` adds the bank tax as a decimal and carries that bank value
through submission; it does not require tax to be an integer number of cents.
The forward fix preserves numeric/string JSON tax exactly, retains monetary
range and nonnegative/type checks, and keeps principal amounts in exact minor
units. The owner response's actual value was not captured, so live quote success
remains an owner-device check after the update.
