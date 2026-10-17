# Independent APK distribution and showcase

This checkout is the authoritative clean source snapshot for
`https://github.com/dk-bluegrain/bsc` (private). It starts a new history from the
current source, including the owner's existing uncommitted work. The original
workspace and its Git history are preserved. Original APKs, extracted original
assets, downloaded bank material, old builds, archives, machine settings and
credentials were excluded. Project-authored protocol documentation remains;
archival evidence links may refer to material retained only in the original
workspace. The public historical TLS certificate evidence used by the feature
specs and synthetic test PDFs/public certificate fixtures are intentional inputs.

The public showcase source and approved fictional media live separately at
`https://github.com/dk-bluegrain/bsc-pages`. GitHub Pages serves `main:/docs` at
`https://dk-bluegrain.github.io/bsc-pages/`. APKs belong in public versioned GitHub
Release assets there, never in either source history.

## Build variants and private inputs

| Variant | Package | Signing and integration | Entry |
| --- | --- | --- | --- |
| debug | `com.santacruz.modern` | Existing Android debug key; optional independently issued config | Live setup/login; internal non-exported QA demo |
| release | `com.santacruz.modern` | Existing optional Play upload key; independently issued config only | Live setup/login |
| demo | `com.santacruz.modern.demo` | Dedicated distribution key; no integration assets, no Internet permission | Labeled offline fictional demo after terms |
| live | `com.santacruz.modern` | Dedicated distribution key; explicitly staged shared config only | Existing live flow after terms |

The historical shared configuration is confined to `prepareSideloadIntegration`
and the live source set. The Play/debug asset preparation never reads
`BSC_SIDELOAD_INTEGRATION_CONFIG`. Distribution signing never replaces the Play
upload configuration. Both distribution variants are non-debuggable. Recording
helpers remain in `scripts/capture`, copied only into a disposable QA checkout.

The private directory `~/.local/share/bsc-distribution/` (0700) retains
`distribution.p12`, `build-environment.json` and `sideload-integration.json` (0600).
Keep an owner-controlled backup of the directory for future signed updates.
Never commit it or print its contents. `build-environment.json` supplies
`BSC_DISTRIBUTION_KEYSTORE`, `BSC_DISTRIBUTION_STORE_PASSWORD`,
`BSC_DISTRIBUTION_KEY_PASSWORD` and `BSC_SIDELOAD_INTEGRATION_CONFIG`.
The keystore alias is `bsc-distribution`. Do not regenerate the signing key.

To restage the original explicitly authorized configuration, without executing
original JavaScript or importing original assets:

```sh
python3 scripts/stage-sideload-config.py \
  --apk /absolute/path/to/retained-original.apk \
  --output "$HOME/.local/share/bsc-distribution/sideload-integration.json"
python3 scripts/build-distribution.py
```

Build outputs are ignored under `distribution/`: two versioned APKs and
`SHA256SUMS`. The build script runs variant lint, manifest/credential-boundary,
16-KiB ZIP alignment and signature checks without echoing configuration.
Signing certificate SHA-256:
`ee060319af55793ea750a3f9b0dc4f372a2ba072812d664416a704548f8f5ecd`.
Changing signing identity prevents an Android update over an existing debug or
other-key installation. Never uninstall an owner's app merely to resolve a
signature mismatch: it may hold token state and uncertain-operation markers.
The separate demo package can coexist with the ordinary package.

TLS certificate/hostname checks, device approval, login, token consent and
transaction confirmation are preserved. **Restoring shared configuration does
not establish bank authorization or current live compatibility. Owner-account
validation and bank authorization remain unresolved.** No Google Play submission
is part of this distribution. The original APK and configuration stay private;
the explicitly requested live APK necessarily carries its client configuration.

## Verification

```sh
python3 scripts/check-translations.py
python3 scripts/check-feature-specs.py
python3 -m unittest discover -s scripts/tests
./gradlew --console=plain :app:assembleDebug :app:testDebugUnitTest \
  :app:testDemoUnitTest :app:testLiveUnitTest :app:assembleDebugAndroidTest
# With the sideload environment supplied by build-distribution.py:
python3 scripts/build-distribution.py
# Play path must build without inheriting sideload inputs:
./gradlew --console=plain :app:assembleRelease :app:bundleRelease
python3 scripts/check-play-release.py
python3 scripts/check-source-snapshot.py \
  --private-config "$HOME/.local/share/bsc-distribution/sideload-integration.json"
```

Use explicit emulator serials, fake transports and synthetic documents. See
`research/LIVE-VALIDATION.md` for the separate owner-only validation boundary.
`scripts/smoke-distribution.py --serial emulator-5562 --output distribution/smoke`
checks signed installation, offline demo and live startup on a fresh English
emulator with its network disabled. It never submits a username/password or a
bank operation. Never target a personal phone implicitly.

## Reproduce fictional native media

```sh
python3 scripts/prepare-showcase-capture.py --output /absolute/separate/capture
# In that disposable checkout:
./gradlew --console=plain :app:assembleDebug :app:assembleDebugAndroidTest
# Back in this source checkout, with an explicitly selected clean emulator:
python3 scripts/capture-showcase.py --serial emulator-5560 \
  --checkout /absolute/separate/capture --output /absolute/private/raw-media
```

The harness uses the existing instrumentation fixtures. Only its copy of
MainActivity permits screenshots; signed builds retain real-bank screenshot
protection. No original configuration is staged in the capture build. The helper
records real touch coordinates and epoch timestamps, draws contrasting expanding
rings for one second, pauses before taps and after transitions, and types
fictional text at readable speed. Explicit swipe demonstrations record direction
and show an arrow. Biometrics, device approval, enrollment and bank outcomes in
advanced clips are simulated fixtures, not proof of live compatibility.

Each scenario retains its test output, pass/fail metadata, screenshots, raw MP4
and `events.jsonl`. Resume by repeating the command; completed scenarios are
retained. A failed or empty scenario is not approved media. Process approved
captures with the website repository's `scripts/process-media.py`; see its README
for H.264, posters, captions, transcripts, overview and publication commands.

## Scripted retakes and current UI

Write/revise `publishing/VIDEO-SCRIPTS.md` and `scripts/capture/video-scripts.json`
before recording. Prepare a new disposable checkout, build it there, then select
only emulator serials explicitly (never a connected personal phone):

```sh
python3 scripts/prepare-showcase-capture.py --output /extra/dkropachev/bsc-media-v3
cd /extra/dkropachev/bsc-media-v3
./gradlew --console=plain :app:assembleDebug :app:assembleDebugAndroidTest
cd /extra/dkropachev/bsc-distribution
python3 scripts/capture-showcase.py --serial emulator-5560 --checkout /extra/dkropachev/bsc-media-v3 --output /extra/dkropachev/bsc-media-v3-raw
```

Revision 3 keeps SMS assistance enabled outside first-use pre-consent and the
configuration demonstration. Bank SMS is never typed. Keyboard autofill and
approved one-message SMS-only login are distinct fixtures. Card administration
is an informational placeholder; historical control/loss/travel fixtures are not
published as supported behavior. Read holds and actual tap events drive captions.
Raw fixture recordings, generated APKs and signing inputs stay outside Git.

## Feature-first recordings (revision 4)

Review the human and machine scripts before recording. SMS assistance stays on,
all bank code steps visibly autofill, and only login/setup videos may show login.
Financial videos use the native fake-bank state machine with automatic SMS fill
and explicit Verify, replacing offline demo-code typing. A 1.8-second synthetic
bank response delay makes SMS-only auto-login legible; no production timing or
security boundary is changed.

Prepare and build a fresh disposable checkout, then record on selected emulators:

```sh
python3 scripts/prepare-showcase-capture.py --output /absolute/ux-capture
# Build app/debug and androidTest APKs in the generated checkout.
python3 scripts/capture-showcase.py --serial emulator-5560 \
  --checkout /absolute/ux-capture --output /absolute/private/revision4-raw
```

The standalone fictional Sharesheet target may be installed on that same explicit
emulator using `scripts/prepare-showcase-share.py --serial emulator-5560 --output
/absolute/private/showcase-share.apk`. It is QA-only, has no Internet permission,
and never ships with distribution builds or in the website source. Recorded share
examples open Android's actual chooser and return without claiming delivery.

Pass instrumentation argument `showcaseFast=true` only for a non-recording fixture
rehearsal. Publication metadata rejects that mode. The revision-4 recordings used 1.12.1 (28), built from source b906472; those
recording changes affected capture tooling only. Current distribution is 1.12.2
(29), with translation changes recorded in
`publishing/TRANSLATION-RELEASE-VERIFICATION.json`. Historical media provenance
continues to identify the original 1.12.1 captures.
