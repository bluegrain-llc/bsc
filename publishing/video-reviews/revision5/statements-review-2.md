# Statements — independent review/fix cycle 2 of 5

Result: **0 verified findings.** Reviewed current chapter independently against production implementation and mapped tests. No scenario or capture-code edits justified. Two scene bindings, three beat IDs/titles and their order remain unchanged. Only this report was written during this cycle.

## Evidence inspected

- `AGENTS.md`, `README.md` current scope, private preview/export/provider retention, fake/live integration and separate website ownership boundaries; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`; read `feature-specs/ui/README.md`, `feature-specs/statements.md` Behavior/Invariants/Entry Points/Test Places, account-details layout and accounts flow statements boundary. Statements remain explicitly outside the linked UI pilot. No new pilot or contract changes were accepted; no rendered UI/Markdown review was performed.
- Actual `LiveStatementsScreen.kt`: catalogue load, selection controls and unavailable periods, explicit download, asynchronous page rendering, page/zoom state, separate Save/Share actions, Back cleanup, folder cancellation, sequential batch downloads, completed selection removal and result text.
- `StatementPdf.kt`, `StatementSaving.kt`, `BankStatements.kt`; `MobileBankClient.kt` statement ownership, offered-period validation, download transport, session invalidation and expiry handling.
- Full `StatementsScreenTest.kt`, `StatementSavingScreenTest.kt`, `StatementPdfTest.kt` and `network/BankStatementsTest.kt`; `SpanishTestTheme.kt` for context/intent wrapper preservation. Existing production tests were inspected, not changed or executed.
- Current owned `chapters/statements.json` fragment and `ShowcaseStatementsChapterTest.kt`; full shared `scripts/capture/video-scripts.json`, especially global timing, statement action overrides, quiet setup/SMS rules and overview anchor. Inspected `ShowcaseScript.kt`, `ShowcasePacing.kt` and `prepare-showcase-capture.py` lifecycle/helper signatures and transforms.
- Synthetic `plain.pdf` structure confirms two pages; no real statement/account document used. Read previous cycle report after inspecting current source to distinguish retained fixes from new findings.

## Exact scene agreement

1. `ShowcaseStatementsChapterTest#cataloguePreviewPagesZoomAndExplicitShare` implements `statements-01` and `statements-02`. Direct authenticated fixture setup excludes login. The current production catalogue displays masked account identity and retention guidance, disabled unavailable-period open/checkbox controls, and separate explicit viewing/selection controls. PDF requests remain zero until Open. Viewer assertions cover page 1, Previous disabled, rendered page 2, Next disabled and one download across navigation/zoom/share. The bounded page-2 wait correctly handles background rendering during fast rehearsal. Share invokes the real export/intent code; assertions check original bytes, PDF MIME type, read grant and descriptive filename. Intercepted chooser leaves the actual preview visible, matching chapter direction. Back deletes private preview files and returns to catalogue without another download. `statement-next` remains the existing overview anchor.
2. `ShowcaseStatementsChapterTest#selectedPeriodsCancelThenSaveExactPdfsAfterFolderCallback` implements `statements-03`. The unavailable period stays disabled; Select all chooses the two exportable offered periods. Explicit Save selected requests `ACTION_OPEN_DOCUMENT_TREE`, with zero downloads before callback. Synthetic cancellation retains two selected periods and performs no writes. Retry plus the synthetic folder callback invokes the production batch save path, verifies exact original bytes and period-specific filenames, and asserts the real 2-of-2 result and cleared selection. Destination remains in memory; chapter direction explicitly discloses that no system picker/provider persistence is shown.

Both methods use their own nested capture helpers, fictional client signing/identity/account data, a standalone fake transport and a synthetic document. Unsupported transport routes fail. No SMS challenge, monetary operation, external delivery or bank success screen is fabricated. Explicit fixture-boundary events identify chooser and folder interception. Current beat goals and wording agree with the shown implementation; no obsolete navigation/confirmation/token assumptions found in this chapter.

## Validation

- `python3 scripts/check-feature-specs.py`: passed. Twelve features validated; statement test mappings resolve. Structural check only; no Android or bank execution implied.
- Read-only, in-memory preparation check: passed chapter schema and identity, quiet setup, two concrete `@Test` bindings, three beat IDs/order, lifecycle-rule injection, two enter/finish wrappers, lexical Kotlin delimiter balance, direct interaction wrapper use and retained overview anchor. Invoked actual `instrument_fixture` transform without generating a checkout. This is not Kotlin compilation.
- Compared explicit holds and wrapper action rules with chapter directions: 8-second preview/share/result reading holds, 5-second Next/Zoom pacing, 6-second selection reading hold and 5-second pre-folder-callback hold are present. Native-speed duration and actual readability still require parent rehearsal; fragment estimates are not measured results.

## Limits and parent follow-up

No Gradle, APK installation, Android instrumentation, emulator/device interaction, real transport, capture, commit or push performed. No screenshot/video evidence was generated or accepted during this cycle. Parent must merge the existing fragment into shared policy, compile and rehearse both exact methods, confirm scrolling/reading visibility and approximately 175-second scenario budgets, then record. Parent preparation owns lifecycle injection. Actual Android chooser/picker presentation, external recipient delivery, provider persistence, current owner-account availability and live bank compatibility remain outside this evidence.

Shared-fix requests: **none**. Scenario replacement/addition and localized-caption remapping: **none**. Other agents' files were left unchanged.
