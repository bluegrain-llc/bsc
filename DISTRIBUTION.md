# Distribution boundaries

The public `bluegrain-llc/bsc` repository owns the application, committed release
version, automated checks, draft APK archives, signed public downloads and website.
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

The public website at https://bsc.apps.bluegrain.org/ is generated from this
repository's `src/` and `scripts/`; Pages serves `main:/docs`. Distribution uses
signed APK downloads and does not submit the app to Google Play. Original
`v<version>` app tags retain their complete archives as drafts, including
instrumentation and upgrade evidence. Approval verifies those original bytes and
records the expected manifest hash while leaving the archive unpublished.

The public handoff contains exactly the application APK, release notes, sanitized
public manifest and checksums under a separate `website-v<version>` tag. The
publisher verifies the retained distribution certificate, package, version and
bytes for every advertised edition before writing assets or links. Historical
demo downloads retain their own version and provenance in the public namespace.
Website/media updates reuse immutable signed APK assets.

Signing inputs and integration configuration remain outside Git and in trusted
Actions secrets. Draft archives require repository push access, even though the
source repository is public. Actions history is public; trusted signing jobs
mask their inputs and never upload configured build trees or private logs.
See [publishing/UPDATES.md](publishing/UPDATES.md#signed-website-publication).

Never replace an owner's installed application using historical build/install
scripts. Use the verified release APK and pinned manifest with `update-app.py`;
never uninstall, clear data, change signing identity, or substitute a QA APK to
make an installation succeed.
