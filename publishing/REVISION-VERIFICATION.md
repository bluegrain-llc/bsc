# 1.12.0 (27) verification

All banking UI tests use fictional identities and fake transports. Emulator targets
are explicit; no connected personal phone, credentials or bank operation was used.
Bank authorization and owner-account validation remain unresolved.

- `check-translations.py`: 1,046 entries with context/placeholder/plural parity,
  all seven languages.
- `check-feature-specs.py`: all 12 feature contracts and declared test references.
- Debug, demo and live JVM suites: 281 tests each, zero failures.
- Debug/demo/live/release builds and lint: passed; no Error/Fatal lint findings.
- Unsigned Play APK/AAB: restricted-permission, asset and native alignment checks
  passed. No sideload configuration inherited by debug/Play.
- Dedicated-key demo/live APKs: non-debuggable, isolated credentials, matching
  retained signer and ZIP alignment verified by `check-distribution.py`.
- Android run: 87 targeted cases across FirstUseNoticeTest, LiveScreenTest,
  LiveCardsScreenTest, LoginPrerequisitesScreenTest, SmsPermissionFlowTest,
  AutomaticOperationCodeTest and LanguageIntegrationTest. Five initial stale
  expectations (logout exit, body Refresh, offscreen card actions, setup-only
  launch) were corrected; all affected cases passed their reruns. The original
  unaffected cases passed. Card actions now scroll to the actual target before
  clicking, including within a card-details item taller than the viewport.
- Added language case: first SMS choice, SMS Settings, revealed card identifier/
  full-number controls and unavailable card services passed in all seven
  languages at normal and 150% text size. 56 fictional native screenshots were
  retained outside source and visually reviewed in two contact sheets.
- SMS regressions verify approved-message SMS-only login completes once, stale/
  declined/edited callbacks cannot submit, and keyboard autofill still requires
  Verify. Registration cannot read accounts before a fresh biometric login.
- Card regressions copy exact fictional bank ID and supplied test PAN, keep
  masked numbers unavailable and prove Manage card sends no administration call.

Local evidence: `/tmp/bsc-revision-build.log`,
`/tmp/bsc-revision-distribution-build.log`, `/tmp/bsc-revision-play-build.log`,
`/tmp/bsc-revision-android.log`, `/tmp/bsc-regression-rerun.log`,
`/tmp/bsc-card-regression-4.log`, `/tmp/bsc-revision-language.log` and
`/extra/dkropachev/bsc-revision-language-qa`.

One-message Android consent is a platform requirement, not a permanent inbox
permission. Real SMS recognition/consent UI on the owner's phone remains
unvalidated; the tests inject a clearly labeled synthetic approval result.
Native-speaker and independent legal review are not certified by these checks.

Signed demo and live APK installation and native startup also passed on
`emulator-5560` with networking disabled. The demo showed fictional accounts;
the live app completed terms and SMS-assistance setup and showed login without
submitting credentials. Evidence: `/extra/dkropachev/bsc-revision-signed-smoke`.

The scripted enabled-assistance retake exposed a delivery effect cancellation while
Google listener startup suspended. Delivery now uses a composition-owned job with
current challenge/generation/foreground checks. A delayed-listener regression and
remembered-SMS-delivery case passed together (2 tests, no duplicate delivery). This
fix changes no bank authentication or financial confirmation boundary.

After the listener fix, all eight AutomaticOperationCodeTest cases passed again.
Final signed demo/live and unsigned Play builds/lint and all 281 JVM tests per
variant passed again; source/debug/Play credential boundaries remain intact.

Final card-copy regression: both card-service/copy and app-switch privacy cases
passed. Explicit copies now survive switching apps while the screen re-hides card
data. Own clipboard content is cleared when hiding/leaving or, best effort while
the process lives, after one minute; unique markers protect later clipboard data.

Final signed APKs were installed and started again on `emulator-5560`, offline,
and the installed package SHA-256 values exactly match the final demo/live builds.
Evidence: `/extra/dkropachev/bsc-final-card-signed-smoke/installed-hashes.json`.

Early-message consent is now bounded to 30 seconds and waits until the empty
current field is ready in the foreground. New requests, opt-out, expiry and a
replaced field cannot transfer consent to a different challenge. Eighteen targeted
Android cases passed together, covering early/expired consent, switching assistance,
explicit keyboard verification, delayed delivery, SMS-only auto-login and operation
guards. Message text is still unavailable until Android approval.

The final signed APKs passed offline installation/startup again after the pending-
consent changes. Installed package hashes match the final distribution files.
Evidence: `/extra/dkropachev/bsc-published-signed-smoke/installed-hashes.json`.
The final fixture mask and supplied test PAN use the same last four digits.
