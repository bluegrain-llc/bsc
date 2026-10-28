# History — independent review and fix, cycle 3 of 5

Result: **0 verified findings.** Reviewed current chapter against implementation, linked contracts and mapped assertions. No owned JSON or Kotlin changes required. No findings invented.

## Evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, native history navigation, integration boundaries and separate `bsc-pages` website/media ownership.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/README.md`, `feature-specs/ui/README.md`, Accounts and History Behavior, Invariants, Entry Points and Test Places, linked `accounts` flow and `history` layout. Compared actual controls and conditional content with declarations, including account disclosure/copy, refresh/privacy/menu, filters, counts, export explanation/eligibility, rows, load-more and reconciliation boundary.
- Current `/extra/dkropachev/bsc-video-revision5-work/chapters/history.json`, full `scripts/capture/video-scripts.json` including global timing, quiet-login/SMS rules and overview excerpts, and full `scripts/capture/ShowcaseHistoryChapterTest.kt`.
- Current `LiveBankScreen.kt`: direct account-card History action, details/history rendering, history load/cache/selection state, Back and toolbar privacy, and transaction-row structure. `LiveAccountTools.kt`: number masking/disclosure, local search/direction filtering, visible/loaded/total counts, export availability and explanation, production chooser and read-only URI creation. `MobileBankClient.kt`: history request parameters, signed debit/credit mapping and total parsing. `StatementExport.kt`: exact source/account/currency/text/signed-amount encoding and account isolation.
- Mapped assertions in `LiveScreenTest.loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls`, `accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions`, `directAccountHistoryRetainsFiltersUntilRefresh`; `StatementExportTest` signed-value/quoting/formula/account-isolation tests; `ExportAndGuardTest` export-provider isolation and cache-cleanup tests. Inspected assertions; did not execute Android/JVM tests.
- Capture helper signatures/behavior in `SpanishTestTheme.kt`, `ShowcasePacing.kt`, `ShowcaseScript.kt`, and adjacent `ShowcaseAccountsChapterTest.kt` fixture patterns. Earlier reports were consulted after independently tracing current implementation.

## Exact scenes reviewed

1. `ShowcaseHistoryChapterTest#loadedHistorySearchDirectionAndRetainedFilters` / `history-01`: quiet fictional login, current direct home-card History entry, partial count of two loaded rows out of five, explicit account-number reveal/remask, `compra` search, incoming direction yielding zero matches with disabled export, outgoing restoring the purchase, and Back to details followed by reopening with retained query/direction/count. Final assertions require one history read, one account read and no unexpected routes or banking writes. Current UI and declared account flow agree.
2. `ShowcaseHistoryChapterTest#exportOnlyVisibleLoadedRowsToAndroidSharesheet` / `history-02`: quiet setup reaches loaded live-history UI through a fictional transport; outgoing filter leaves one purchase. Amount privacy masks that row while account number remains masked separately. Actual production export opens Android Sharesheet. Assertions inspect its chooser/send intent, read-only FileProvider URI, ClipData and CSV bytes: one data row, original fictional account, DOP, signed `-25.75`, no incoming row. System Back returns to retained history/direction/count, with no additional history read. No external delivery, complete-history, official-statement or real-bank success claim.

Both scene methods exist as concrete `@Test` declarations. Scene count/order, chapter ID, beat IDs/titles and schema remain unchanged. Existing overview `typing` anchor `live-history-search` remains in scenario 1. Captured semantic scrolling uses provenance wrappers; physical swipes use `showcaseSwipe`. Raw setup stays before scene-start. Standalone fictional signing/device/login/token fixtures need no private integration configuration. Unexpected routes fail transport and are additionally recorded for final failure if optional background readers catch exceptions. No SMS or money authorization is part of either scene.

## Verification and limits

- Ran read-only `python3 scripts/check-feature-specs.py`: passed all 12 feature specifications; zero explicit declared coverage gaps. Structural checks do not prove semantic completeness or runtime success.
- Ran focused read-only Python assertions: fragment/shared JSON parse, required schema fields, stable chapter/two-beat IDs and titles, two concrete scene bindings, SMS flags, history overview anchor and eight-second Sharesheet hold. Passed.
- Existing scene estimates remain approximately 120 seconds and 90 seconds, below the approximately 175-second budget. Pacing review found no evident budget overrun; actual native-speed event durations remain unmeasured.
- Kotlin compilation, emulator rehearsal, actual viewport visibility, Android Sharesheet behavior and video readability remain unverified. Parent owns compilation/rehearsals/recording. No Gradle, device/emulator interaction, APK installation, bank request, sub-agent/secondary review process, commit, push or publication performed.
- Reviewed Markdown source/tables; no rendered Markdown or video review. No new pilot accepted. Scope did not require production/UI-contract or translation edits.

## Shared-fix requests / parent handoff

No new shared fix requested. Shared storyboard still has its original history bindings/directions; merge the current owned fragment before preparation so the two dedicated methods and current live-history export directions replace those old entries. This is the existing planned merge, not a newly discovered chapter defect. Preserve automatic capture lifecycle preparation and the scenario-1 overview typing anchor. Compile/rehearse both exact methods on the parent's explicit fake-data emulator before recording.
