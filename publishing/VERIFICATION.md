# Current verification — 1.12.2 (29)

Current signed APK hashes, translation checks, variant JVM tests, emulator language
runs and update/startup evidence are recorded in `TRANSLATION-RELEASE-VERIFICATION.json`.
Earlier flow evidence remains in `REVISION-VERIFICATION.md` and
`CARD-MASKING-VERIFICATION.md`. The artifact hashes and results below are historical.

# Publishing preparation verification

App 1.11.0 (26), target/compile API 36; checked 2026-10-16.

The baseline below predates removal of original-app inputs. Its artifact hashes
are superseded by the independent-input verification at the end of this document;
its broader UI/16 KB results describe that earlier build.

| Check | Result |
| --- | --- |
| JVM tests | 279 passed, no failures/skips; obsolete expiry-grace tests replaced by strict TLS tests |
| Python release/spec checker tests | 19 passed |
| Translation checker | 1,029 entries in all seven languages passed |
| Feature-spec checker | 12 features, zero explicit missing expectations |
| Android 16, 4 KB, emulator-5584 | 87 distinct tests passed across the full run and targeted rerun; initial privacy Back-selector and card-field scroll test failures corrected |
| Android 16, 16 KB, emulator-5586 | 19 tests passed; actual page size 16,384; both native libraries loaded successfully |
| Non-debuggable release APK smoke, emulator-5586 | 7 tests passed; signed with the local Android debug key solely for QA, not a publisher upload key |
| Release lint | Passed: 0 errors; 90 warnings and 19 hints retained in app/build/reports/lint-results-release.html |
| Release artifact gate | API 36, non-debuggable, no SMS permissions, no demo activity, backup/cleartext restrictions and native/ZIP 16 KB alignment passed |
| Visual review | 42 privacy/Settings captures inspected in Spanish, English, German, French, Russian, Ukrainian and Portuguese at normal/150% text size; scrollable text and controls remain usable |
| Store assets | 512×512 icon, 1024×500 graphic and two 1080×2160 native screenshots with fictitious data prepared and inspected |

Generated artifacts:

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.
  SHA-256: `b0c9afc0524e8da3500b676325905357abe359dcd7ec2950bc83d32a8c2d5cf5`.
- Unsigned release bundle: `app/build/outputs/bundle/release/app-release.aab`.
  SHA-256: `830bdb49d765e1035456f3592fbccdef3c9ebc7739fc3b780e3aecd87ff9d1d2`.
- Unsigned release APK: `app/build/outputs/apk/release/app-release-unsigned.apk`.

The release artifacts are **not upload-ready** without the publisher's signing
setup. The local QA-signed APK lives only at `/tmp/bsc-release-smoke.apk`.
No personal phone installation, bank authentication, enrollment, financial write,
public hosting, Play submission or reviewer-account creation was performed.
System autofill tests inject Android's callback; recognition of actual bank SMS
by a particular phone/provider remains unverified. A separate per-message SMS
consent flow is not included. Legal/native-speaker certification is not claimed.

Raw local logs: `/tmp/bsc-publishing-instrumentation.log`,
`/tmp/bsc-publishing-targeted.log`, `/tmp/bsc-publishing-16k-tests.log`,
`/tmp/bsc-release-smoke-tests.log`. Visual evidence: `/tmp/bsc-publishing-qa`.
Read [REVIEW-ACCESS.md](REVIEW-ACCESS.md) and [../PUBLISING.md](../PUBLISING.md)
for external completion requirements.

## Independent-input verification — 2026-10-16

Removed the extracted signing asset/importer and the extracted-JavaScript token
fixture generator. The app retains native Kotlin wire-compatible implementations;
60 token fixtures now regenerate with Python's standard library and synthetic seeds.
No original-app images are application or store inputs. Historical research remains
archival and is not compiled, packaged or executed by these checks.

- 279 JVM tests passed, including RFC 6238 and all 60 independent token vectors.
- 21 Python tests passed, including APK/AAB rejection of legacy configuration,
  original JavaScript/image asset examples, and malformed config without data leaks.
- Feature-spec and all-seven-language resource checks passed.
- Debug APK, unsigned release APK and unsigned release AAB built; release lint passed.
- Release manifest, APK/AAB asset inventory and native/ZIP 16 KB alignment passed.
- Synthetic integration configuration staged correctly. Malformed input failed
  without echoing its values. Removing the environment setting removed stale staged
  and merged credentials. An injected synthetic legacy asset was excluded from the
  resulting debug APK. The temporary test inputs were removed.
- Two Android 16 tests passed on explicit `emulator-5584`: missing integration
  credentials prevent login/biometric unlock through the real asset loader, and
  biometric login still works with a fake bank transport. No real bank was contacted.

Current artifacts (no bank integration credentials are embedded):

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.
  SHA-256: `7454a5f5f39c965246cd50870089318708b6cc3132a1fc634e108c2758e040da`.
- Unsigned release AAB: `app/build/outputs/bundle/release/app-release.aab`.
  SHA-256: `994b3d67c3111eafa97a2cda12efdfe707473fda55b04aac141229250e9781fc`.
- Unsigned release APK: `app/build/outputs/apk/release/app-release-unsigned.apk`.
  SHA-256: `36b1fa9c291bf895df80308ee0e326e5ebd64f68b306432d0da0012231536838`.

Logs: `/tmp/bsc-independent-build.log`, `/tmp/bsc-independent-config-check.log`
and `/tmp/bsc-independent-ui.log`. The complete UI/16 KB runtime suites and signed
release smoke were not repeated for this change. New bank-issued integration
credentials and subsequent live validation remain required; these builds cannot
log into the bank. Play signing, reviewer access and external publishing work remain
open. Earlier APKs may contain the legacy configuration and are superseded.
