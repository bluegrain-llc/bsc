# Feature Specs

These specs define the intended user-visible behavior, invariants and expected
test coverage of Santa Cruz Modern. Use them for implementation review and test
generation. They describe the native Android client, including its deliberately
isolated fictional demo, rather than every workflow found in the original APK.

The organization follows the [Codex feature specs](https://github.com/dkropachev/codex/tree/a3ced15a6bbf75d7065a2c9e4640bc81a0a007c2/codex-rs/feature-specs),
adapted to Kotlin, Compose, Android services and a private banking protocol.
The filename supplies the feature identifier; do not add a separate Feature ID.
Keep subfeatures within their parent spec.

## Reading and maintaining the contracts

- Behavior describes defaults, explicit user actions, transitions, failures and
  recovery. Invariants must survive refactors. Entry Points link to implementation
  and supporting research. Test Generation Notes describe useful additional cases.
- Every spec includes every test place below. An applicable place has Description
  and Test cases. Each case ends with `: missing` or a concrete, plain repository
  relative target such as `app/src/test/java/com/santacruz/modern/data/MoneyTest.kt:parsesDecimalSeparatorsWithoutLosingMinorUnits`.
  Several functions from one file may be comma-separated. Do not make test targets
  Markdown links. Existing Kotlin test filenames stay unchanged; explicit targets
  establish coverage without introducing the upstream Rust filename convention.
- Use Description and Status containing exactly `Not covered` only when a place
  does not apply. Missing coverage in an applicable place is a `missing` case,
  never `Not covered`. A listed target establishes a declared mapping, not a test
  result or proof that every requirement in the spec is covered.
- Update behavior and test mappings together when a feature changes. Use
  [TEMPLATE.md](TEMPLATE.md) for a new feature and add it to the index below.
  Follow [AGENTS.md](../AGENTS.md) and [TRANSLATIONS.md](../TRANSLATIONS.md) for UI
  copy, consent and seven-language resource changes.
- [README.md](../README.md) remains the build/release guide;
  [DESIGN.md](../DESIGN.md) retains architecture and historical design decisions;
  [research](../research/WORKFLOWS.md) retains source evidence and unsupported
  original workflows. Older descriptions include superseded behavior (for
  example, six languages, visible optional-card loading and manual-only SMS
  verification). These specs record the current seven-language behavior and its
  later overrides. Investigate conflicts against code, tests and explicit owner
  decisions; do not silently turn an old note into a new product requirement.

## Linked UI pilot

An optional `User Flows` section follows `Behavior`, before `Entry Points`.
The pilot adds linked flows to session/login, accounts/history, transfers/payments
and bank authorization. Its [schema, glossary and semantic layouts](ui/README.md)
live under `ui/`, outside the feature index. Existing behavior, invariants and test
mappings remain authoritative; other journeys are explicit behavior boundaries.
The checker validates the three-layer references and committed generated Mermaid
sections. Run `--write-diagrams` after maintained table changes, then validate
read-only. Use `--base SHA --report PATH` for advisory implementation impact and
retained JSON validation evidence. Pilot and unmigrated features are reported
separately. A semantic audit still needs to find omitted entities and compare
contracts to implementation and assertions; CI cannot prove that agreement.

## Verification boundary

The app is an independent compatibility client. Bank eligibility, fees, device
approval, available challenges and settlement remain bank-controlled. Static APK
evidence establishes the shipped original client's protocol; fake transports
establish this implementation's behavior. Neither proves that an owner's account
can complete a live workflow. Personal authentication, enrollment, reads,
statements and financial operations still require owner-device validation.

Use fictional data and fake banking transports for generated tests. Never send
personal credentials, delivery requests, enrollment changes or money instructions
to the bank as part of automated coverage. Environment checks have separate
prerequisites; their existence does not establish ordinary offline coverage.
Choose their class and an explicit emulator deliberately:

| Instrumentation class | Additional setup or argument |
| --- | --- |
| `BankTlsProbeTest` | `publicBankTlsProbe=true`; contacts the public bank origin without credentials. |
| `BiometricPromptTest` | `biometricTouchTest=true`; enrolled strong biometric and interactive prompt approval. |
| `BiometricCredentialStoreTest` | Its key-authentication case requires an enrolled strong biometric; serialization uses a test cipher. |
| `StatementSavingScreenTest` | Only the real picker case needs `statementStorageSmoke=true` and a harness to choose a disposable folder. |
| `ContractTranslationModelTest` | `translationModelSmoke=true`; model download over Wi-Fi when absent, synthetic contract text only. |
| `NativeScannerSmokeTest` | Play Services scanner module and camera UI; no opt-in argument gates this test. |
| `SmsUserConsentDeviceTest` | `realSmsUserConsent=true`; explicit Google APIs emulator and synthetic-SMS host harness; actual Android approval and denial, fake banking only. |
| `UpgradeStateTest` | Explicit emulator only; `scripts/test-upgrade.py` runs seed/verify phases around real APK replacement using fictional configuration. Not a standalone ordinary test. |

Pass an opt-in as `-Pandroid.testInstrumentationRunnerArguments.<argument>=true`.
Without its flag an opt-in test is skipped, not passed. Selecting a mixed class
such as `StatementSavingScreenTest` still runs its ordinary fake-destination cases.
Select fake-scanner tests for ordinary QR coverage; do not run the entire
instrumentation suite when the intention is an offline check.

Validate the spec structure, local Markdown links and JUnit targets from the root:

```sh
python3 scripts/check-feature-specs.py
python3 -m unittest discover -s scripts/tests -p 'test_feature_specs.py'
```

The checker validates the template against the same catalog and prints declared
test-function/missing-expectation counts plus each coverage-backlog expectation by
feature/place. It checks existing `@Test fun` Kotlin targets and their location,
not assertions, execution results, linguistic quality or live bank compatibility.
It does not automatically discover ownership of tests absent from the specs.
The declaration locator handles nested comments and simple JUnit annotation
arguments/intervening annotations; it is not a Kotlin compiler. Targets use
ordinary named methods rather than backtick names. It identifies declarations,
not individual generated or parameterized test invocations.
There is no generated coverage percentage: the listed expectations are not a
complete inventory of possible behaviors.

For implementation changes, run the relevant JVM suites and assemble as needed:

```sh
./gradlew --console=plain :app:testDebugUnitTest :app:assembleDebug
```

Choose instrumentation classes for the changed feature, using an explicit
emulator serial and fictitious data. For example:

```sh
ANDROID_SERIAL=emulator-5554 ./gradlew --console=plain \
  :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.santacruz.modern.FirstUseNoticeTest
```

## Test Places

Ownership is determined by repository paths. The four places are disjoint and
cover the current Kotlin JUnit source roots. Android instrumentation includes
both Compose interaction and Android platform integration; plain JVM tests cannot
stand in for Keystore, FileProvider, PdfRenderer or system-picker verification.

### domain-unit (exact money, local data and token algorithms)

#### Description

Pure JVM tests of minor-unit arithmetic, fictional state mutations/persistence,
recipient serialization, CSV encoding, SMS extraction and token generation.

#### Path Ownership Rules

- `app/src/test/java/com/santacruz/modern/data`
- `app/src/test/java/com/santacruz/modern/security`

### bank-api (bank protocol and service state machines with fake transports)

#### Description

JVM tests of signing, TLS policy, login/session state and source-established
banking requests, validation, challenge replay, cancellation and write uncertainty.

#### Path Ownership Rules

- `app/src/test/java/com/santacruz/modern/network`

### presentation-unit (locale, formatting and presentation helpers)

#### Description

JVM tests of locale selection, picker summaries/search, safe connection errors
and translation text partitioning without Android platform interactions.

#### Path Ownership Rules

- `app/src/test/java/com/santacruz/modern/i18n`
- `app/src/test/java/com/santacruz/modern/ui`
- `app/src/test/java/com/santacruz/modern/translation`

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Emulator tests of user actions, lifecycle and large-text rendering, compiled
resources, permissions, biometric storage, token vaults, files, PDF rendering and
sharing, using synthetic data and fake banking transports unless explicitly
documented as an opt-in environment check.

#### Path Ownership Rules

- `app/src/androidTest/java/com/santacruz/modern`

## Feature Index

- [session-and-login](session-and-login.md)
- [bank-authorization](bank-authorization.md)
- [native-token](native-token.md)
- [accounts-and-history](accounts-and-history.md)
- [transfers-and-payments](transfers-and-payments.md)
- [beneficiaries](beneficiaries.md)
- [cards](cards.md)
- [statements](statements.md)
- [recipient-qr](recipient-qr.md)
- [language-and-accessibility](language-and-accessibility.md)
- [demo-and-persistence](demo-and-persistence.md)
- [bank-transport](bank-transport.md)
