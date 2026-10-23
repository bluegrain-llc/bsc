# Distribution boundaries

The private `dk-bluegrain/bsc` repository owns the application, committed release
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

The public showcase, fictional videos and historical public APK releases belong
to `dk-bluegrain/bsc-pages`. Website updates, media capture/publication and Google
Play delivery are outside this private pipeline. No source or CI change here
implicitly publishes any website or public APK.

Never replace an owner's installed application using historical build/install
scripts. Use the verified release APK and pinned manifest with `update-app.py`;
never uninstall, clear data, change signing identity, or substitute a QA APK to
make an installation succeed.
