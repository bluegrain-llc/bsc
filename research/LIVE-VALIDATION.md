# Owner-device validation

Prepared for the Android 1.11.0 (26) development build. **Live checks have not
been run.** Emulator tests use fictitious identities and fake bank transports;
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
