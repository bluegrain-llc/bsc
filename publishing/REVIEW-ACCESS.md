# Release and reviewer handoff

This document is preparation only; no reviewer account, bank authorization,
upload key or public policy host has been supplied or created.

## Local release builds

Run `./scripts/setup-android.sh` for API 36 and build tools, then:

```sh
./scripts/build-release.sh --unsigned
```

This builds a non-debuggable review APK and bundle and runs release lint plus
manifest/native-packaging checks. **Unsigned outputs are not upload-ready.**
For a signed build, provide these environment variables privately and run the
script without `--unsigned`: `BSC_UPLOAD_KEYSTORE`, `BSC_UPLOAD_STORE_PASSWORD`,
`BSC_UPLOAD_KEY_ALIAS`, `BSC_UPLOAD_KEY_PASSWORD`. Do not commit keys/passwords.
Keep secure backups and configure Play App Signing in the owner’s Console.

Regenerate the static privacy pages with `python3 scripts/export-privacy-policy.py`.
Host the resulting directory at a public HTTPS URL and use that actual URL in
Play Console. No hosting or external account is configured here.

## Independent bank integration

Original-app configuration is no longer imported or packaged. Set
`BSC_BANK_INTEGRATION_CONFIG` to a private JSON file outside `app/src` and
`research` with exactly `appId` and `signingSecret` strings, independently issued
by the bank for this client. Gradle stages it as `bank-integration.json` for both
build types. It is embedded in the installable artifact, so the bank must approve
it for a public mobile client; do not supply server secrets or personal credentials.
Omitting the variable removes stale staged credentials and leaves live setup
unavailable. No replacement bank-issued credentials have been supplied.
The upload keystore authorizes Play uploads; it cannot authorize bank requests.

Historical APKs, decompiled files and original screenshots are archival research,
never build/test/store inputs. The release gate checks both APK and AAB assets
against the reviewed inventory. Do not distribute old artifacts that embedded the
legacy configuration; only the newly verified outputs reflect this change.

## Reviewer access requirements

Obtain bank-approved test/sandbox access that covers the functionality submitted
for review. Provide reusable credentials, English navigation instructions,
representative test products and a workable route through authentication/device
approval. Do not share a production user’s credentials or disable real-bank
security checks. Any demo must be disclosed and accurately represent the release;
there is no reviewer-only hidden behavior in this build.

The existing development DemoActivity is not in the release manifest and cannot
serve as release review access. A safe full-feature bank sandbox cannot be
invented locally. This remains blocked on the bank/publisher.

## Final gate

- Validate the signed Play-generated installation, Android 16, biometrics,
  accessibility and a 16 KB device/emulator.
- Complete `research/LIVE-VALIDATION.md` on the owner's device; separately
  authorize state-changing tests and reconcile any uncertain outcomes.
- Confirm permissions, privacy disclosures, app identity and store screenshots
  match the exact uploaded artifact.
- Supply verified publisher, bank/branding rights, privacy hosting, declarations,
  review access and any required Play testing evidence.
- Keep support/reviewer access available and update disclosures when behavior changes.
