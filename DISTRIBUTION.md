# Distribution boundaries

The private `bluegrain-private/bsc` repository owns the application, committed release
version, automated checks, private APK candidates and explicit release promotion.
Follow [publishing/UPDATES.md](publishing/UPDATES.md) for setup, source reconciliation,
baseline maintenance, release recovery and guarded owner updates.

The adjacent historical distribution checkout and its edits are retained. Its
`main` was `ab11715dcc734e88e14b956e0b2163473f110f16` (1.12.2/29), with
uncommitted 1.12.3/30 changes. The owner APK registered as code 32 came from an
uncommitted build and reported 1.11.0. No reproducible source identity is claimed
for that APK. The committed baseline registry records exact artifact checksums
and the existing certificate, separate from fictional previous-source fixtures.

The `live` variant retains `com.santacruz.modern`, explicit private integration,
non-debuggable packaging and the existing distribution certificate. Play `release`
signing remains independent. The `demo` package is separate and offline. Ordinary
CI has no private key/configuration and cannot prepare a live distribution.

The public website at https://bsc.apps.bluegrain.org/ belongs to
`bluegrain-private/bsc-pages`. Distribution is through its signed APK downloads;
this process does not submit an app to Google Play. Promotion verifies the private
archive, then publishes an allowlisted public copy and updates the website.
The website verifies actual APK signatures against the retained distribution
certificate before publishing assets or download links. Historical signed demo
downloads retain their own version, tag and checksum.

Private signing inputs, configuration files, signed test instrumentation and
upgrade reports remain in the private pipeline. Only the application APK,
release notes, a public release manifest and checksums cross the public handoff.
Website/media-only updates reuse immutable signed APK assets. See
[publishing/UPDATES.md](publishing/UPDATES.md#signed-website-publication) for the
cross-repository token, rehearsal and recovery commands.

Never replace an owner's installed application using historical build/install
scripts. Use the verified release APK and pinned manifest with `update-app.py`;
never uninstall, clear data, change signing identity, or substitute a QA APK to
make an installation succeed.
