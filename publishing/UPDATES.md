# Signed releases and data-preserving updates

The committed `release/version.json` is the sole version source. The first
pipeline version is **1.12.4 (33)**, above registered owner build 32 and shipped
1.12.2 (29). Prepare a version-and-changelog PR for every subsequent candidate:
advance both fields and add `release/notes/<versionName>.md`. Never derive a
release version from an individual phone. Register every out-of-band owner build
in `release/baselines.json` before preparing another release. The pipeline also
checks all existing app archive drafts; unknown/incomplete version
records fail closed. A reserved code is never reused for different source/bytes.

The current registry requires the promoted **1.13.1 (53)** APK as the
previous shipped release. Retain owner build 32 and all older shipped and owner
compatibility/persistence boundaries when preparing the next forward update.
The **1.13.1 (53)** classic native design release is published without a
persisted-state migration. Its sealed evidence covers all 114 signed upgrade
scenarios from the nineteen baselines registered at its source. Independent
visual review approved all 31 captures from the exact signed candidate across
light, dark, enlarged narrow and tablet states. The anonymous public APK matches
SHA-256 `d53f572f87af4e7c492de17100d78e333da00d096c33cb3b2e2ccf465860bd46`.
The updated registry adds that original APK for future upgrade matrices, retaining
1.13.0, 1.12.22, 1.12.21, 1.12.19, 1.12.18 and all earlier originals. It now requires
120 signed scenarios across twenty baselines; the published release's original
114-scenario evidence remains unchanged.

Version **1.12.20 (49)** was reserved at
`dbb5b6d6b9ae56ec38c454e3822223fa19fca13a`, but its trusted configured
build failed before any APK or lock was archived. Its original tag and empty
private draft remain intact. `release/consumed-versions.json` pins that source,
draft and failed Actions attempt/job. Code 49 is permanently consumed; it is
neither a shipped baseline nor a promotable archive.

The explicitly requested local owner update **1.12.8 (37)** is also registered
as `owner-build-37`, with its exact signed APK retained in the private baseline
container. Code 37 is consumed; a future candidate needs a higher committed
version even though this local update has no promoted version tag.
The subsequent local owner update **1.12.10 (39)** is registered as
`owner-build-39`, with exact source and signed original retained. Code 39 is
consumed. That update’s local upgrade scope covers the previously installed
owner build 37 on API 35 in both token states; this does not claim the full GitHub release matrix.
The centered-home local owner update **1.12.11 (40)** is registered as
`owner-build-40`, with exact merged source and signed original retained. The
exact APK replaced owner build 39 on fresh offline API 35 emulators in both
pending and active token states, preserving saved access, token state and UID.
This records local verification only. Code 40 is consumed.
The Token BSC local owner update **1.12.12 (41)** is registered as
`owner-build-41`, with exact committed source and signed original retained.
The exact APK replaced owner build 40 on fresh offline API 35 emulators in both
pending and active token states, preserving saved access, token state, settings,
language and UID. The guarded owner installation preserved signing, integration,
UID and language. This records local verification only; live bank identity
approval remains unverified. Code 41 is consumed.
The streamlined Token BSC local owner update **1.12.13 (42)** is registered as
`owner-build-42`, with exact source and signed original retained. Its exact APK
replaced owner build 41 on fresh offline API 35 emulators with pending and active
tokens, passing state preservation and all seven rejection checks. The guarded
phone updater preserved signing, integration, UID and English app language.
Terms 2026-10-22.1 require renewed owner acceptance; startup does not accept them
or initiate bank/biometric actions. This is local evidence only. Code 42 is
consumed; its next committed candidate was **1.12.14 (43)**.

The active-token presentation owner update **1.12.14 (43)** is registered as
`owner-build-43`, built locally from the merged PR #26 commit. The exact signed
APK replaced owner-build-42 on fresh network-blocked API 35 emulators with pending
and active tokens. Both state-preservation checks and all seven rejection checks
passed. The guarded phone update preserved signing, integration, UID and language.
Terms 2026-10-22.2 still require owner acceptance; no bank or biometric action was
automated. This is local verification only. Code 43 is consumed; the next
committed candidate is **1.12.15 (44)**.

The token-recovery/login-entry owner update **1.12.15 (44)** is registered as
`owner-build-44`, built locally from its exact committed source. The exact signed
APK replaced owner-build-43 on fresh network-blocked API 35 emulators in pending
and active token states. State-preservation checks and all seven rejection checks
passed for both. Guarded phone installation preserved signing, integration, UID
and English app language, and startup was confirmed without bank or biometric
actions. This is local evidence only. Code 44 is consumed; the next committed
candidate is **1.12.16 (45)**.

The bank-reconciled token-recovery owner update **1.12.16 (45)** is registered
as `owner-build-45` with its exact signed original and committed source. The APK
replaced owner-build-44 on fresh network-blocked API 35 emulators with pending
and active tokens, preserving state and passing all seven rejection checks in
each case. Guarded phone installation preserved signing, integration, UID and
app language; startup succeeded without bank actions or biometric approval.
This is local evidence only. Code 45 is consumed; the next committed candidate
is **1.12.17 (46)**.

The proof-check request parity owner update **1.12.17 (46)** is registered as
`owner-build-46`, retaining its exact signed original and committed source. The
APK replaced owner-build-45 on fresh network-blocked API 35 emulators with pending
and active tokens, preserving state and passing all seven rejection checks in
both cases. Guarded phone installation preserved signing, configuration, UID and
app language; startup succeeded without bank actions or biometric approval.
JSON headers and the complete proof-check deadline match the official request
contract. This local evidence does not establish live bank verification success.
Code 46 is consumed; the next committed candidate is **1.12.18 (47)**.

## Source reconciliation

`release/reconciliation.json` identifies the local history and original private GitHub
`main`/adjacent distribution checkout. The histories originally differed: this
workspace retained 1.11.0 plus local changes; GitHub/distribution retained 1.12.x.
Application and feature contracts are reconciled here, including SMS consent,
card disclosure, all seven languages, account-source selection and picker work.
The historical adjacent checkout is preserved. Website source, generators and
approved media are now in this repository, with original capture provenance.
The public signed APK website has an explicit approval and publication handoff.
This process does not publish to Google Play. Changes enter the public
`bluegrain-llc/bsc` repository through a PR based on its existing `main`; do not force-push the older
local history over GitHub.

## CI and its verification boundary

`.github/workflows/ci.yml` runs on PRs and `main`, nightly, manually and as an
extended pre-release check. Ubuntu 24.04, JDK 17, the checksum-pinned Gradle wrapper
and SHA-pinned Actions are used. Job timeouts bound failures. New PR updates and
main pushes cancel superseded CI runs. Pinned release compatibility calls finish
for their requested source. Explicit reports and fictional screenshots are
uploaded for 14 days. A fictional fixture APK bundle and its ephemeral test key
are shared between jobs with one-day retention; they contain no private integration
or distribution signing material. Ordinary CI receives no distribution key or
private integration config.

One independent job assembles the unconfigured debug APK and instrumentation APK
for all offline UI and 16 KB guests. That hosted producer uses `-PciAbi=x86_64`
to package only the guest architecture. The option is restricted to unconfigured
debug builds; release, demo and live variants retain their normal architectures.
Consumers verify the requested ABI profile, recorded source SHA, checksums and
absence of connection assets before installing. Static checks, JVM
tests and release packaging run independently; their hosted invocation skips only
the debug APK assembly owned by that producer. Local `checks.sh` still assembles
both debug APKs by default.

Python tests, feature references, translations and version checks run in their own
required `static-checks` job without Java, Android SDK or Gradle setup. Hosted
Android checks omit this already-independent work; local `checks.sh` still runs
it by default. The final gate requires both static and Android checks to succeed.

Every PR/main run checks all Python checker tests, translations and feature
references; assembles debug and its tests; runs JVM tests, release lint and APK/AAB
manifest/asset/16 KB alignment checks. API 35 runs the reviewed allowlist in
`scripts/ci/offline-tests.json`, including seven languages and large text. Previous
committed source is built with fictional configuration and a temporary signing
key, then replaced with candidate source for pending and active token cases.
When the committed version is still the shipped version, only the temporary-key
candidate fixture receives a test-only code above its previous-source fixtures.
`fixtures.json` records both the unchanged committed version and simulated code;
production builds, tags, release manifests and owner installs use committed metadata.
Ordinary CI may match the registered shipped code; preparation of a new private
candidate always requires a strictly greater committed code.

Historical fixture sources compile across five independent build jobs using one
ephemeral fictional key for the workflow. The current eighteen sources are
partitioned across those producers; each uploads its original APKs and a small
source index. Each disposable
producer reuses its Gradle daemon for the unconfigured and fictional builds, with
the existing two-worker and 2 GiB limits and configured output cache exclusion.
An independent
candidate job compiles alongside those sources. A metadata-only join checks all
source assignments, signing-key identity, APK hashes and actual recorded version
codes, then checks the candidate's simulated version against all historical codes.
Upgrade workers download original producer artifacts and the candidate directly,
verify every received APK hash and the selected APKs' actual version codes before
staging their inputs. The join downloads no APKs and invokes no Java or SDK tools.
Only an explicit candidate rehearsal collects the complete APK bundle in one job.

Historical fixture sources first build with every `BSC_*` environment variable
removed, reusing cached unconfigured compilation outputs. That APK must contain
no connection assets. The same checkout then builds with fictional integration,
a fresh temporary key and `--no-build-cache`; only that configured APK enters the
upgrade tests. Configured task outputs never enter the shared cache.

The four invalid candidate APKs used for rejection checks are prepared once per
fixture-test worker or signed candidate, then bound to that candidate by checksums.
Workers reuse their local variants across scenarios, avoiding an extra four large
APK transfers per worker.
Every source/API/token-state case still exercises all seven rejection checks and
verifies persisted state after each rejection. Signed-candidate variants stay in
the trusted job's private temporary directory; they are never public downloads.

Ordinary fixture CI tests each distinct `fixtureSource` once per token state,
using a fresh emulator for each source/state. Fixtures build once per workflow;
ten upgrade shards per API partition all source/state pairs. With the current
eighteen distinct sources, workers run three or four source/state scenarios. Phase-major
ordering keeps every source/state pair exactly once as the baseline registry grows.
Each worker downloads its original historical producer artifact plus the candidate,
guarded test APK and fictional key. A growing registry can assign multiple
producers to a worker; that worker downloads and verifies the full original
artifact set before staging its selected sources. APK artifacts use compression level 1; the complete bundle is
uploaded only for an explicitly requested candidate rehearsal. Baseline IDs that
share a source share exactly the same fictional APK; `fixtures.json` records their mapping in
`baselineIdsBySource`. Trusted release tests still use a fresh emulator for every
registered signed baseline/state, even when fixture sources coincide. UI tests and
upgrade checks run on separate hosted runners. The UI allowlist is balanced into
six shards by measured duration, scaling by the current method count and
estimating new classes until measurements exist. Independent methods of `LiveScreenTest`, `LanguageIntegrationTest` and
`AccountSourceScreenTest` may run on different guests; methods within each scenario still execute together. Other classes keep
their process boundaries. API-specific method timings take precedence when
available, with the shared measured class costs as a fallback. Complete batch
profiles also charge instrumentation startup once per class on each assigned
worker, rather than balancing method execution alone. Every available test runs in
exactly one shard. Each offline report records its shard index/count, exact selected
tests and batch durations; JUnit reports also retain individual test durations.
The gate requires every shard and upgrade job to succeed and verifies the complete
upgrade report inventory, current run, APK hashes and state-preservation assertions.
Offline UI classes use separate instrumentation processes while retaining app data
within each shard.
`scripts/ci/refresh_offline_timings.py` updates one API's costs from downloaded
`offline.json`/`junit.xml` artifacts and an immutable source run URL. It requires
the complete available allowlist, every passing shard and matching per-test/batch
inventories; incomplete, duplicate, failed or skipped evidence cannot update costs.
API 26 PDF cases additionally use a separate process per case to isolate native
renderer errors. On API 26, the platform PDF library can retain an error from an
earlier malformed document and prevent later documents from opening in the same
process. The isolated cases verify each path; they do not establish
same-process recovery from that platform defect. See the
[Android 8 PDF initialization/error handling](https://android.googlesource.com/platform/frameworks/base/+/android-8.0.0_r1/core/jni/android/graphics/pdf/PdfUtils.cpp). The local fixtures deliberately
identify `fixtureSource` separately from an uncommitted owner's APK source.

Main sources needing a candidate, nightly, manual and pre-release CI add API 26/36
coverage and an actual API 36 16 KB emulator. Framework UI readiness is required
before installing the native smoke test, since instrumentation still needs a
responsive app process. The guest must report `PAGE_SIZE=16384`; instrumentation loads
both native libraries. The emulator wrapper blocks guest IPv4 and IPv6 outside
loopback, disables Wi-Fi/data and refuses an occupied serial. Local tests also
require explicit emulator serials. No personal phone is selected implicitly.
Specialized guests may have no `phone` service. They still require both verified
firewall rules and the disabled mobile-data setting; the telephony command runs
only when its service exists. This does not skip the native-library smoke test.

Skipped checks are never passes. The offline report lists excluded network,
hardware and interactive checks, API-specific exclusions, and actual outcome
counts. A selected unexpected skip fails the gate. Separate device checks cover
strong-biometric key authentication/prompts, real folder selection, real Play Services SMS consent, the Play
Services camera scanner, translation-model download, public TLS probing and
owner-account banking validation. They do not run as an implicit offline suite.

Successful localization PNG evidence is retained by extended CI. Ordinary PR runs
execute the same language, geometry and text-size assertions without encoding PNGs.
For local evidence, pass `--capture-evidence` to `scripts/ci/offline.py`; direct
instrumentation retains screenshots by default. Failure diagnostics are always
captured. Credential-dialog pixel and secure-window checks always execute, including
when successful PNG evidence is disabled. Logout deadline and token polling tests
advance controlled coroutine/Compose clocks while retaining their outcome assertions.

Fictional credential-dialog screenshots use Compose capture on API 28 and newer.
On API 26/27, Compose does not support dialog capture, so the fixture draws its
own dialog view in-process. That path requires an emulator, retains
`FLAG_SECURE`, and rejects blank images. All field, language, text-scale, login
and no-request assertions still run; no selected test is skipped. This helper is
excluded from the restricted distribution-signed upgrade instrumentation.

Local commands (source `scripts/android-env.sh` first when using the local SDK):

```sh
scripts/ci/checks.sh
python3 scripts/ci/gradle.py --no-daemon --console=plain :app:assembleDebug :app:assembleDebugAndroidTest
python3 scripts/ci/emulator.py --api 35 --ui -- \
  python3 scripts/ci/offline.py --prebuilt --serial '{serial}' --output artifacts/ci/api35
python3 scripts/ci/fixture-build.py --output /absolute/new/private/fixtures
python3 scripts/ci/fixture-test.py --fixtures /absolute/new/private/fixtures \
  --api 35 --output artifacts/ci/upgrades
python3 scripts/ci/emulator.py --api 36 --page-size-16k -- \
  python3 scripts/ci/offline.py --serial '{serial}' --page-size-16k \
  --output artifacts/ci/16k
```

SDK packages are `platforms;android-36`, `build-tools;36.0.0`, `emulator`,
`system-images;android-{26,35,36};default;x86_64` and
`system-images;android-36;google_apis_ps16k;x86_64`. The ordinary offline and signed-upgrade suites use AOSP images. This avoids
extra Google services during offline fixtures. Hosted jobs compile UI fixtures
before booting the guest: cold compilation alongside a running guest can starve
its launcher and produce an ANR dialog that takes focus from the tests. The
workflow uses `--prebuilt` to install those APKs without starting Gradle alongside
the guest. Only use that option immediately after assembling unconfigured debug
and test APKs from the same checkout; local invocations otherwise build by default. Failures retain bounded logcat,
window and process diagnostics from the fictional guest. Disposable guests disable
the system home/recents launcher before testing: its persistent ANR dialog also
occurred without concurrent compilation and covered app clipboard, accessibility
and print checks. The offline report records the disabled launcher. App and system
error dialogs remain enabled; no selected test is skipped. The suite launches
Activities explicitly and does not test home/recents. Use `--keep-launcher` for
separate launcher-dependent checks.
UI jobs use three-button navigation and verify Settings/notification-shade focus
before installing any target APK. A nonresponsive System UI may be restarted once
at that bootstrap stage. The readiness result is recorded in the offline report.
Unexpected ANRs, a failed readiness retry, and all failures after tests start still
fail the job. Headless upgrade and 16 KB native tasks do not use this UI probe.
Use `--image-tag google_apis` explicitly for separate Play Services
device checks. The specialized 16 KB image remains Google APIs-based.
Disposable guests retain the SDK image's default storage sizing.
Hosted emulator jobs remove unused preinstalled NDK, CMake and .NET toolchains;
local SDK installations remain intact. Early boot failures report emulator diagnostics and
remaining disk space before any APK or fictional state is installed.

## One-time private setup

Enable Actions and allow read/write workflow permissions for the candidate and
promotion jobs. Repository writers remain trusted. Signing runs only for the
exact successful main source; manual approval verifies the complete archive before
public publication. Actions logs are public, so signing inputs remain masked and
configured build trees and private test logs are not uploaded. See
[GitHub environment availability](https://docs.github.com/en/actions/how-tos/deploy/configure-and-manage-deployments/manage-environments)
and [workflow-run security boundaries](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#workflow_run).
Never change the trigger to run private signing on PR code.

Keep the retained key/configuration outside Git with restrictive permissions.
The key alias is `bsc-distribution`; its certificate SHA-256 is recorded in
`release/baselines.json`. This signing identity is independent from Play upload
signing. The explicitly retained owner sideload integration is a personal exception,
not a bank-issued replacement or evidence of current bank authorization.

Set these repository secrets: `BSC_DISTRIBUTION_KEYSTORE_BASE64`,
`BSC_DISTRIBUTION_STORE_PASSWORD`, `BSC_DISTRIBUTION_KEY_PASSWORD`, and
`BSC_SIDELOAD_INTEGRATION_JSON`. To copy existing inputs without printing them:

```sh
python3 scripts/ci/set-release-secrets.py \
  --environment /private/path/build-environment.json
```

The environment JSON contains the existing `BSC_DISTRIBUTION_KEYSTORE`,
`BSC_DISTRIBUTION_STORE_PASSWORD`, `BSC_DISTRIBUTION_KEY_PASSWORD` and
`BSC_SIDELOAD_INTEGRATION_CONFIG` paths/values. Do not regenerate the key. Back it
up privately before changing setup. Configuration is necessarily embedded in the
live APK; it must never be a server secret or personal banking login.

Import both retained originals into a private `upgrade-baselines` draft:

```sh
python3 scripts/ci/import-baseline.py --baseline-id owner-build-32 \
  --apk /private/original-owner-build-32.apk
python3 scripts/ci/import-baseline.py --baseline-id owner-build-32 \
  --apk /private/original-owner-build-32.apk --upload
python3 scripts/ci/import-baseline.py --baseline-id shipped-1.12.2 \
  --apk /private/original-1.12.2-live.apk --upload
```

Without `--upload`, these commands only verify. Imports check original checksum,
configuration, certificate, package and version; retries compare bytes and never
overwrite assets. Build 32 is explicitly **uncommitted source**, not reproducible
provenance. The baseline container tag identifies registry source, not APK source.
Never rebuild or relabel an APK as an older baseline.

## Candidate preparation and manual promotion

After successful push CI for the exact current `main` SHA, `candidate.yml` checks
whether that version needs preparation and verifies the triggering run's complete
extended matrix without repeating its builds or tests. An independent coverage
job uses the same candidate-eligibility decision before starting the guests.
Main sources needing a candidate run all API 26/35/36 UI and fictional upgrade
shards plus actual 16 KB compatibility; ordinary main commits and PRs keep the
API 35 matrix. Version tags also identify reservations when a read-only Actions
token cannot see the private draft. Only a confirmed missing tag permits a new
reservation; eligibility API errors fail the job rather than reducing coverage.
The compatibility check requires the same trusted source/run,
all expected successful workers and the final gate. Promotion revalidates that
same CI run for new candidates; existing archives retain their original nested
gate evidence. Its trusted signing job builds the non-debuggable `live` variant with
explicit private inputs and the existing key. No caching actions run there;
Gradle build/configuration caches and configured task cache writes are disabled.
Keys/configuration exist only in temporary private files; no build tree,
temporary directory or configured test log is uploaded as an Actions artifact.
Verification workers export only the harness JSON evidence fields; those reports
contain hashes, versions, outcomes and the workflow run ID, with one-day retention.

The retained signing certificate and private-key password are checked before
reservation. The version tag is created once at the tested commit and a private
draft reserves the code. APK, separately certificate-matched instrumentation APK,
notes, packaging report and `candidate-lock.json` are archived once. Any complete archive is reused
on retry. An incomplete reservation blocks rebuilding: preserve/recover the
original bytes or use a new version/code. Never move the tag or overwrite assets.
A failed/incomplete draft cannot be promoted. Configured Gradle failures expose
only a bounded failure summary with injected secrets, private input paths and
URLs redacted; arbitrary task output remains withheld.

Distribution-signed instrumentation contains only `UpgradeStateTest` and generated
resource classes. Its emulator guard runs before any fixture reads or writes.
The trusted job verifies the APK's defined classes and rejects full UI/checker
fixtures or test assets before archiving it. Fixture-upgrade CI exercises the same
restricted build profile; ordinary UI CI retains its full suite.

The exact archived candidate then replaces every registered original signed APK.
Twenty-four verification jobs partition the original baseline IDs across eight workers
per API (26, 35 and 36), with pending and active token state on a fresh guest for
every scenario. Baselines that share fictional fixture sources still retain all
their original signed-APK scenarios. Workers download from private drafts, keep
keys/configured APKs in temporary private directories, and prepare rejection APKs
once per worker. They receive the existing signing key for these rejection APKs,
without the integration-configuration secret or a configured build. A final job
requires exactly all 120 current-run reports, matching the immutable positive APK,
instrumentation APK and baseline hashes, before sealing the draft. Missing,
duplicate, failed or stale evidence blocks sealing. The lock/archive schema and
serial local command remain compatible; sealed retries reuse the original bytes.
Worker report artifacts have stable names within the workflow run. The download
action selects the latest artifact for each worker, so rerunning failed jobs
retains successful workers without repeating the complete matrix. Collection still
requires all 120 reports for the same run and exact archived APK hashes; evidence
from a different run or changed APK cannot complete a retry.

Guest boot probes may time out individually within one five-minute startup
deadline. The first boot attempt is bounded to two minutes; a boot failure may
restart the disposable guest once with wiped data, only before installing any APK.
Both attempts share the original deadline, and failed-attempt diagnostics are
retained in the CI log. A failed transport must disappear before replacement.
This never repeats a started test or accepts a failed
assertion. Unconfigured historical builds retain Gradle diagnostics; configured
build output remains withheld. Unexpected updater rejection output is available
only for verified fictional fixtures, while signed-release output stays private.
Failed candidate replacements also retain up to 8,000 characters of fictional
updater output, without retrying installation or weakening verification.

The optional `candidate_rehearsal=true` CI dispatch runs the same twenty-four-worker
selection, guest runner, report export and collector against fictional APKs. It
requires the full baseline/API/state matrix and no release credentials; it never
reserves a version or writes a release archive.

In each scenario, the harness
seeds only fictional state, flushes pending preference writes before instrumentation
exits, never starts an Activity/bank client, verifies target
and instrumentation certificates, and uses the guarded updater. It checks UID,
configuration/package, saved-login ciphertext/username binding/Keystore keys,
token seed/account/device binding and phase, locales (including pre-33 storage),
settings, terms records and all independent uncertainty markers. It also checks
missing/changed configuration, a wrong certificate, legacy assets, incompatible
package identity, duplicate and older versions. Declared future migrations must
update these assertions explicitly while preserving the intended state.

Successful reports seal the draft with `release-manifest.json` and `SHA256SUMS`.
The manifest records source SHA, committed version, package, certificate, every
payload/report hash, tested baseline records and CI/build/verification run IDs.
It contains no private configuration or credentials. The manifest hash printed by
the trusted job is the explicit promotion input.

Before promoting a presentation change, run **Signed candidate visuals** on `main`
with the sealed candidate tag and manifest SHA-256. The workflow runs from `main`
but checks out the immutable candidate tag, so a workflow-only repair can inspect
the sealed bytes without rebuilding the application or changing its source.
Repository-writer access is required to read private draft archives; the capture
job does not modify the archive. It verifies the existing schema-1 archive, compiles a
separate unconfigured visual instrumentation APK and signs only that harness with
the retained distribution certificate. The restricted upgrade instrumentation is
unchanged. Neither fixture hosts nor transports enter the application APK.

The visual harness declares only `VisualCandidateRunner`. Before test discovery
or Activity launch it requires an emulator, IPv4/IPv6 network isolation, the
installed candidate hash and one of the six registered fixture methods. It uses
the shipping MainActivity as its host, replaces the fresh consent composition
with fictional production-composable fixtures and enables screenshot protection.
It does not accept terms or initiate a bank request. Captures are guarded and
made in-process, including the complete tablet viewport.
Translucent modal captures draw the actual retained secure Activity followed by
the secure modal in the same bounds. Incomplete transparent backing is rejected;
an isolated dialog image cannot stand in for the composited app view.

`scripts/ci/visual-cases.json` defines the 43 required Spanish states, including unified Home, expanded account details, the account QR sheet and the signed-out landing, across
390×844 dp light/dark, 320×640 dp at 150% text, and 800×1280 dp tablet views.
The secure login window excludes the 24 dp system navigation area in this
three-button Android 35 guest. Its declared window insets produce exact smaller
image dimensions, recorded alongside the full device viewport; images are never
padded or resized to pass validation.
Evidence binds the candidate, harness, case manifest, source, version, certificate,
API, geometry, theme, language and media hashes. Missing states, wrong viewports,
stale source or a failed fixture reject the run. Download the capture artifact and
the one-day guarded-harness artifact into private retained evidence. Keep signing
inputs and the configured candidate out of Actions artifacts and public payloads.
An independent side-by-side visual review must pass before actual promotion;
the capture job's success alone is not visual approval. Historical archives keep
their original evidence unchanged.

Dispatch **Promote signed website release** on `main` with the release tag and expected
manifest SHA-256. Keep `stable=true` for a stable release marked Latest; select
`stable=false` only for an explicitly requested preview. Leave `dry_run=true`
for the first rehearsal. Validation checks
all asset hashes/inventory, packaging, exact successful source CI, extended
compatibility/signing/upgrade workflow, baseline evidence, tag target and checksum
file. Missing checks/reports, altered assets, wrong configuration and reused
versions block advancement. Review the dry-run result, then dispatch with the
same tag/hash/channel and `dry_run=false` for the single explicit publishing step.

Promotion records structured approval on the existing draft: original source,
manifest SHA-256 and stable/preview channel. The complete archive stays a draft
permanently. It never builds or signs. Public publication uses a separate tag and
the exact tested APK bytes. Promotion always executes the current main validator
against the released source’s original baseline policy, including historical tags.
Successful promotion continues with **Publish signed APK to website**, described
below. It copies the same verified APK bytes; it does not upload to Google Play.

## Signed website publication

The public destination is **https://bsc.apps.bluegrain.org/**, served from
`bluegrain-llc/bsc` on `main:/docs`. `release/website.json` pins this destination.
Spaceship DNS uses Type `CNAME`, Host `bsc.apps`, Value `bluegrain-llc.github.io`.
The generated `docs/CNAME`, canonical URLs and language alternates retain the
custom hostname. Enable HTTPS enforcement after its certificate is ready.

The website and Android source share one checkout and repository. The publishing
workflow uses its repository `GITHUB_TOKEN` with Contents/Pages write and Actions
read permissions; no cross-repository token or signing key is given to the public
publisher. `BSC_WEBSITE_TOKEN` from the former split setup is no longer needed.

The original `v<version>` app tag identifies the immutable Android source. Its
full archive, instrumentation and upgrade evidence remain a draft. Approval
records the verified original source, expected private manifest hash and selected
channel. Real website publication rejects an unapproved or published archive.
Dry runs can verify an unapproved draft without recording approval or publishing.
The bridge independently rechecks the original committed version/baseline policy,
all archive hashes, APK signature/package/packaging, signed upgrade reports and
exact successful original CI/candidate runs. Later baseline edits do not relabel
an older release’s evidence.

Public releases use `website-v<version>` tags, separate from app tags. Their exact
four-file payload is the signed application APK, `RELEASE-NOTES.md`, sanitized
`release-manifest.json` and `SHA256SUMS`. The sanitized manifest retains the
original app source tag and hash; download metadata derives the public namespace.
Locks, instrumentation, upgrade reports, keys and private configuration are
excluded. Historical demo downloads use their own namespaced tag and unchanged
signed bytes. Media and installer captures retain their original source/version.

The importer copies privacy notices from the released Android source, generates
all seven languages and checks the site. Every advertised APK must pass actual
`apksigner`, manifest identity and byte checks. The publisher compares immutable
assets and never overwrites them. It makes verified APK assets public before
pushing their download links, then checks deployed files and downloads anonymously.

Dispatch **Promote signed website release** on `main` with the original app tag,
approved archive manifest hash, desired channel and `dry_run=true`. After review,
use identical inputs with `dry_run=false` to record approval and publish. The
separate **Publish signed APK to website** workflow can rehearse or recover an
approved archive. Neither path builds or signs a second APK.

Local publication runs from a clean checkout matching current remote `main`,
using the existing GitHub CLI login and Android SDK build-tools 36.0.0. Public
APK verification pins this reviewed version even when newer tools are installed:

```sh
python3 scripts/ci/release.py promote --tag v1.12.18 \
  --manifest-sha256 APPROVED_ARCHIVE_MANIFEST_SHA256 --stable --dry-run
python3 scripts/ci/publish-website.py --tag v1.12.18 \
  --manifest-sha256 APPROVED_ARCHIVE_MANIFEST_SHA256 --channel stable --dry-run
```

Review the prepared diff. Rehearsal can prepare a local website commit; use a fresh
clean checkout at remote `main` before a second bridge run. Remove `--dry-run` from
promotion to record approval and from the bridge to publish that approved channel.
For a website-only change, run `python3 scripts/publish.py --website-only` with an
explicit `--apk-directory` containing verified signed APKs. Preserve edits and
reconcile existing tags/assets before resuming an interrupted write. After assets
and source are published, `scripts/publish.py --verify-only` resumes anonymous
checks without changing releases or deployment. Never delete reservations, move
tags or overwrite assets to bypass a failure.

Google package/certificate registration remains separate. A valid APK signature
does not remove Android’s installation-source permission.

## Owner installation

Promoted-release owner updates require successful emulator upgrade evidence and
the promoted APK/manifest, downloaded together from the private release. An
explicit owner request to build locally uses the separate procedure below. Use the manifest hash
approved during promotion, independently of the downloaded files:

```sh
python3 scripts/update-app.py --serial DEVICE_SERIAL \
  --apk /private/release/santa-cruz-modern-1.12.4-33-live.apk \
  --manifest /private/release/release-manifest.json \
  --expected-manifest-sha256 APPROVED_SHA256 --check-only
python3 scripts/update-app.py --serial DEVICE_SERIAL \
  --apk /private/release/santa-cruz-modern-1.12.4-33-live.apk \
  --manifest /private/release/release-manifest.json \
  --expected-manifest-sha256 APPROVED_SHA256 --archive-dir /private/updates
```

The updater checks installed and candidate configuration, package, certificate,
version and the pinned manifest; retains originals privately; runs only
`adb install --no-incremental -r`; verifies the installed identity and unchanged
UID; then launches. `install-debug.sh` and the historical `smoke-distribution.py` route to this same
path. Ad-hoc `build-distribution.py` releases are retired in favor of the candidate
workflow. There is no
owner build/install shortcut or phone-based version assignment. `--fixture-test`
is confined to an explicitly selected network-blocked emulator and cannot bypass
the owner-device manifest requirement.

Confirm startup, language, remembered username and token availability without
entering credentials, approving biometrics or making bank requests automatically.
Sessions, pending reads and unsent in-memory drafts keep their existing
process-lifetime behavior. A changed terms version may require new consent while
retaining the previous acceptance record. Biometric enrollment changes can
invalidate biometric keys independently of an app update.

## Explicitly requested local owner updates

An explicit owner instruction to build and install locally can replace the CI
and promotion path for that installation. It does not waive package, signing,
configuration, forward-version, emulator-upgrade or data-preservation checks.
Use the retained private distribution key and configured live variant from a
committed source revision; keep inputs, configured outputs and logs outside Git.
Disable Gradle build/configuration caches for the configured build.

Test the exact signed APK against the installed version's registered original
on fresh network-blocked emulators for pending and active token states. Retain
actual report hashes and their tested Android API levels; do not claim the full
CI matrix when only a local subset ran. Compile/sign only the guarded upgrade
instrumentation with the distribution key and verify its restricted contents.

A local update manifest uses the updater's identity/hash fields, records
`verificationMode: owner-authorized-local` and the actual local upgrade reports,
and sets GitHub `workflowRunIds` values to null. It must not claim successful CI,
a private candidate or promotion. Pin that local manifest hash in the retained
build receipt, then use `scripts/update-app.py` with the explicit phone serial,
manifest/hash and private archive directory. The same configuration, certificate,
version, exact installed bytes and unchanged-UID checks still apply.

After installation, register the exact original APK/hash/source and advance the
owner build floor in a PR. Import its original bytes into the private baseline
container without rebuilding. A later CI release must advance the committed
version beyond the published 1.13.0 (52) release and consumed code 49.
Keep all older compatibility/persistence boundaries. Local verification
establishes only its recorded upgrade scope, not authenticated banking
compatibility or settlement.

## Baseline maintenance and recovery

After shipping, add the exact new APK/hash/source to the registry and advance the
previous-shipped baseline in a PR. Preserve older persistence-boundary records
and all still-supported owner builds. Register any out-of-band owner version
before increasing the release version. A configuration change needs an explicit
migration/review; missing private inputs are a packaging failure.

A build that fails after reservation and before uploading any asset consumes its
version. Reconcile such an empty reservation in a reviewed PR through
`release/consumed-versions.json`: pin its original committed version/source,
private draft ID, failed candidate run/attempt and failed signing-job ID. The
pipeline independently checks the unchanged tag, original source version, empty
draft and failed trusted workflow/job. It counts that version in the floor and
rejects its reuse. Keep the draft and tag permanently. Any uploaded asset,
missing/mismatched evidence or unknown incomplete archive still blocks recovery;
this record never substitutes for a candidate lock or promotion evidence.
Prepare a higher version/code and fresh release notes after this reconciliation.

On any installation or verification failure, stop and inspect without destroying
state. Never uninstall, clear data, change keys, downgrade, use replacement QA
APKs or disguise older source by increasing its code. Android backup is disabled;
uninstall is not recovery. Legacy configuration requires an explicit migration.
The guard can recognize a missing configuration on an already broken installation,
but a repair still requires a correctly configured, verified forward release.
Keep opaque money/beneficiary/card markers independent; administrative migrations
must never clear a money marker. Unknown/corrupt records must remain visible and
must not be silently deleted.

If CI fails, fix the source and obtain new exact-source evidence. If candidate
bytes have already been archived, source changes/replacement builds need a new
version/code. If a tag, lock, asset or manifest conflicts, retain the evidence,
investigate, and create a new version rather than overwriting. Lost distribution
keys cannot be recovered through a data-clearing workaround. First rollout order:
green reconciled CI, verified baseline imports/secrets, successful private draft,
promotion dry run and negative-gate tests, then explicit release promotion.
