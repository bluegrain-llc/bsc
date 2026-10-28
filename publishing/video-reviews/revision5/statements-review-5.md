# Statements — independent review and fix cycle 5 of 5

## Result

**0 verified findings.** The current revised chapter agrees with the inspected production UI and statement contracts. No change to the chapter fragment or capture test was warranted. This report is the only intentional file change in this cycle.

## Evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, website/public-distribution ownership, build guidance and integration boundaries; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md` and `feature-specs/statements.md` Behavior, Invariants, Entry Points and Test Places. Checked the account-details `details-statements` layout control and the accounts flow's Statements boundary. Statements remain explicitly outside the linked UI pilot; a boundary does not claim modeled coverage of statement internals.
- Current `/extra/dkropachev/bsc-video-revision5-work/chapters/statements.json`; complete `scripts/capture/video-scripts.json`, including global setup/SMS policy, timing/action rules, scene order and the overview's `statement-next` event.
- Complete `scripts/capture/ShowcaseStatementsChapterTest.kt`; shared `ShowcaseScript.kt`, relevant pacing wrappers in `ShowcasePacing.kt`, and the actual `instrument_fixture` preparation transform.
- Current production `ui/LiveStatementsScreen.kt`, `ui/StatementSaving.kt`, `ui/StatementPdf.kt`, `network/BankStatements.kt`, and `MobileBankClient.kt` catalogue/download validation, sharing, session and cleanup paths.
- Mapped `StatementsScreenTest.kt`, `StatementSavingScreenTest.kt`, `StatementPdfTest.kt`, and `network/BankStatementsTest.kt`; fixed-language fixture helper `SpanishTestTheme.kt` and Spanish statement resources at their production call sites. No translations were changed.

## Scene agreement

1. `ShowcaseStatementsChapterTest#cataloguePreviewPagesZoomAndExplicitShare` covers `statements-01` and `statements-02`. Authentication happens through the standalone fictional transport before composing the statements screen. The actual catalogue shows masked account identity, retention guidance and unavailable-period controls. No PDF is downloaded before explicit opening. The actual two-page viewer checks page bounds, waits for page 2 after asynchronous rendering, and uses production zoom. Explicit Share runs production export/intent creation; assertions inspect PDF MIME, chooser/send actions, temporary read grant, descriptive filename and original bytes. The intercepted chooser leaves the real preview visible, exactly as the chapter describes. Back closes the private preview without a second download. The overview's `statement-next` tap remains present.
2. `ShowcaseStatementsChapterTest#selectedPeriodsCancelThenSaveExactPdfsAfterFolderCallback` covers `statements-03`. Production selection excludes the unavailable period. Select all enables Save selected (2). The initial folder request downloads nothing; its canceled callback preserves selection and performs no destination writes. Explicit retry and a synthetic successful folder callback exercise the production sequential save path. Assertions check the production 2-of-2 result, cleared selection, two downloads, exact filenames/bytes and no deletion of completed files. The script explicitly identifies the in-memory destination and intercepted system picker; it does not claim visual picker UI or demonstrated provider persistence.

Both methods use concrete capture wrappers and readable explicit holds. The three original beat IDs/titles and two-scene order stay intact. No scenario replacement or caption remapping is needed. Fixtures use fictional account/device/login data and synthetic PDFs; unexpected transport routes throw. No production behavior, real bank result screen, integration asset or SMS submission is substituted.

## Checks performed

- `python3 scripts/check-feature-specs.py` — passed: 12 features, 0 explicit coverage gaps; statements declares 10 bank-API and 12 Android test targets. This validates references and declarations, not execution or complete semantic coverage.
- Read-only Python validation — passed: required chapter/scene/beat fields, chapter identity and quiet setup, unchanged scene count and ordered beat IDs/titles, both concrete `@Test` bindings, false SMS flags and retained overview event.
- Actual `instrument_fixture` transform executed in memory — passed: lifecycle rule injection, two enter/finish wrappers, balanced Kotlin delimiters and direct capture interaction wrappers. No generated checkout or Kotlin compilation was performed.

## Limits and parent handoff

No Gradle, Android instrumentation, emulator/device access, installation, bank requests, commits, pushes or agent spawning. No rendered UI/Markdown review was performed; no new linked UI pilot was accepted. Static inspection cannot prove pixel visibility, actual recorder duration, provider behavior or current owner-account availability. Parent must compile, rehearse both scenes against the explicit recording emulator and confirm the approximately 175-second native-speed budget before recording.

No additional shared fix requested. Parent still owns the planned fragment merge into the shared video script, shared preparation and video generation. Shared statement bindings still name the old app tests until that merge; this cycle did not edit shared files or other chapters.
