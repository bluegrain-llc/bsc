# Cards — independent review and fix, cycle 3 of 5

Result: **0 new verified findings.** Current recording scenario agrees with inspected production UI and its read-only boundary. No change to the owned JSON or Kotlin fixture was necessary. One scenario and beat `cards-01` retain their order.

## Evidence inspected

- `AGENTS.md`, `README.md` current scope, native completion work, website ownership/handoff and fake/live integration boundaries; `feature-specs/README.md`. Required manual `dk-config refresh` succeeded after the startup-hook failure; read its private index. No stale-index fallback was needed.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md`, `feature-specs/cards.md` Behavior, Invariants, Entry Points and Test Places, accounts layout preview/boundary rows, corresponding glossary definitions and accounts flow transitions. Cards is explicitly unmigrated; its internals are not a newly accepted pilot contract.
- Current owned `chapters/cards.json`, complete shared `scripts/capture/video-scripts.json`, dedicated fixture, `ShowcaseScript.kt`, `ShowcasePacing.kt`, preparation transformations and recorder deadline configuration.
- Actual `ui/LiveCardsUi.kt`: compact preview, artwork/status, bank holder, separate identifier disclosure, permanently masked card number, sensitive copy actions, explicit Hide/clipboard cleanup, unavailable-services page and official/loss choices.
- Actual `ui/LiveBankScreen.kt`: account/context/card loading, quiet optional metadata, card entry, list reset on management/Back, management's production unavailable-services branch, toolbar return.
- Actual `network/LiveCards.kt`: exact bank relationship, independent holder/identifier/full-number fields, four-digit display, debit metadata behavior and optional catalogue routes. Also checked `BankRequest`, `DeviceIdentity`, and shared Spanish theme/login/keyboard helper signatures.
- Mapped assertions in `LiveCardsScreenTest.kt`, particularly `cardServicesExplainUnavailabilityWithoutAdministrationRequests`, `cardClipboardSurvivesAnAppSwitchWhileDetailsHideAgain`, `panIdentifiersStayMaskedWhenCardDetailsAreOpened`, preview/return and statement entry coverage. Read `CardDisclosureTest.disclosureKeepsIdentifiersSeparateAndNeverReconstructsMaskedNumbers`. Inspected tests establish source evidence only; they were not executed.

## Semantic review conclusions

- Quiet setup waits for the fictional account, linked preview and six preload/catalogue routes, positions the preview before scene start, and verifies its full readable bounds. Login remains outside exported footage. Fake client configuration, saved-access and token dependencies do not need private integration material.
- Status/mask receive their own eight-second hold before scrolling; supplied holder receives a separate eight-second hold after full readability is checked. Current identifier and number copies use separate real controls. Assertions verify exact clipboard values, sensitive marking on supported Android, masked text/content descriptions, and removal of disclosure/copy controls after Hide.
- Chosen debit metadata path issues no extra credit detail or payment-context request. Transport rejects and separately records unexpected routes, so an optional-read catch cannot silently hide an unexpected request. Exact request-list comparisons cover the visible journey.
- Manage opens real `UnavailableCardServices`; global pacing holds that page twelve seconds. Actual official-channel and loss-report choices are then shown without tapping them. Detailed official/urgent guidance belongs to their dialogs, which this scene does not claim to open. No administrative request, history read, payment or external app launch is represented.
- Toolbar Back returns to masked details. Production resets list position when `cardManagement` changes; clipboard remains empty and disclosure controls remain absent. Current scenario preserves useful existing coverage without introducing another bank journey.

## Exact scene and validation

- Scene: `ShowcaseCardsChapterTest#maskedDetailsCopyAndUnavailableServices`.
- Chapter/beat: `cards` / `cards-01`; `quietSetup=true`; `requiresSmsAutofill=false`.
- **PASS:** `python3 scripts/check-feature-specs.py` — 12 feature contracts validated; cards explicitly unmigrated; no explicit declared coverage gaps. Checker executes neither Android tests nor bank requests.
- **PASS:** read-only Python assertions for required fragment fields, stable scene/beat count/order, named `@Test` binding, actual production tags, twelve-second management rule and overview tap anchor `live-card-copy-number`.
- **PASS:** imported current preparer using `python3 -B`; transformed fixture in memory. Verified single lifecycle rule/test entry, `finish()` before teardown, preserved unqualified quiet setup scroll, wrapped visible interactions and four explicit reading holds. No capture checkout was generated.
- Unchanged JSON SHA-256: `2041957a2ef64dd0a6d3e3bb60ae29fb66c379507158fb988aadf1ce59a0f2d7`.
- Unchanged Kotlin SHA-256: `519cedace4b5c3d122864447dce096b5b12ff7b62c67b90c52897c9ec32e83b7`.

## Limits and parent handoff

No new shared fix requested. Shared policy still has its pre-merge `LiveCardsScreenTest` binding; parent must merge the owned fragment and retain scenario 1, card pacing rules and overview copy-number anchor.

Parent must compile and rehearse the exact dedicated method, inspect rendered visibility, measure native-speed duration, then record. Static pacing remains approximately 112 seconds fixed plus 5.6 seconds per visible swipe. The ten-swipe guard gives 168 seconds before screenshot/synchronization and instrumentation/setup overhead; this is not measured runtime or a verified overrun. Current runner defaults to 165 seconds and accepts at most 170 seconds, so parent must measure against the actual deadline rather than assume the approximate 175-second brief guarantees fit. Do not speed up playback to hide overruns.

No Gradle, Kotlin compilation, emulator/device action, APK installation, bank access, website edit, commit, push or video recording performed. No rendered Markdown/Android inspection claimed. No translations changed. Fake fixtures do not establish real bank compatibility or external-channel delivery.

Only this cycle-3 report was written. Both owned source files and other agents' work were preserved.
