# History — independent review and fix, cycle 2 of 5

Result: **0 verified findings.** Current revised chapter agrees with inspected implementation and test evidence. No scenario or Kotlin changes needed; no findings invented. This cycle writes only this report.

## Evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, account/history navigation, integration and separate `bsc-pages` website/media ownership boundaries.
- `.agents/skills/audit-ui-contracts/SKILL.md`, `feature-specs/README.md`, `feature-specs/ui/README.md`, `feature-specs/accounts-and-history.md` Behavior, Invariants, Entry Points and Test Places; linked `accounts` flow and `history` layout tables.
- Current owned `chapters/history.json`, complete shared `scripts/capture/video-scripts.json` (global rules and chapter entries), and complete `ShowcaseHistoryChapterTest.kt`. Also inspected `ShowcaseScript.kt`, `ShowcasePacing.kt` and `SpanishTestTheme.kt` fixture/helper signatures.
- Actual current implementation: `LiveBankScreen.kt` account selection/cache/history loading, direct account-card History, toolbar privacy, detail/history content, transaction-row structure; `LiveAccountTools.kt` number disclosure, local filtering, visible/loaded/total counts, export eligibility/explanation, chooser and URI creation; `MobileBankClient.kt:545` transaction route/parsing; `StatementExport.kt` account isolation and exact signed CSV values.
- Mapped tests: `LiveScreenTest.loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls`, `accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions`, `directAccountHistoryRetainsFiltersUntilRefresh`; `StatementExportTest` signed money, quoting and account isolation; `ExportAndGuardTest` provider isolation and export-cache cleanup. These are inspected assertions, not executed results.

## Semantic agreement and exact scenes

1. `ShowcaseHistoryChapterTest#loadedHistorySearchDirectionAndRetainedFilters` (`history-01`, test line 151): current home-card History entry; explicit partial count of two loaded rows out of five; account reveal/remask; local `compra` search; incoming yields zero matches and disabled export; outgoing restores the fictional purchase. Back/detail/reopen retains query, direction and loaded count. Final assertions require one history read, one account read and no unexpected routes/writes. Matches current Behavior and linked accounts flow.
2. `ShowcaseHistoryChapterTest#exportOnlyVisibleLoadedRowsToAndroidSharesheet` (`history-02`, test line 192): quiet setup reaches loaded history before scene start. Outgoing selects one of two loaded rows; screen privacy masks its amount. Real production export launches Android Sharesheet. Assertions inspect the actual chooser/send intent, read-only content URI, ClipData and emitted CSV: original fictional account number, DOP, signed `-25.75`, exactly one exported data row, and no incoming row. System Back restores history/filter/count without another history request. No recipient delivery or complete/official statement claim.

Cycle-1 provenance fix remains intact: visible semantic positioning uses `showcaseScrollTo`/`showcaseScrollToNode`; actual gestures use `showcaseSwipe`. Raw actions are restricted to quiet setup. Capture helpers and sibling-based masked-row matcher agree with inspected helper signatures and actual `LiveTransactionRow` column structure.

Chapter ID, schema, two scene methods/order, beat IDs/titles, quiet login setup and overview `typing` anchor `live-history-search` remain unchanged. Both methods use standalone fictional transport/signing/device/login/token fixtures. Unexpected requests are recorded and cause final failure even if optional readers catch their exceptions. No SMS or monetary authorization occurs in these scenes.

## Validation and limits

- Ran read-only `python3 scripts/check-feature-specs.py`: passed all 12 feature specifications, with zero explicit declared coverage gaps. This structural result does not prove semantic completeness or test execution.
- Ran focused read-only Python assertions: JSON/schema parses; chapter and two stable scene/beat mappings preserved; both methods exist as concrete `@Test` declarations; search typing anchor, eight-second Sharesheet hold and one-history-read assertion present. Passed.
- Existing script estimates remain approximately 120s and 90s, under the approximately 175s per-scene budget. No measured runtime-duration claim: parent must verify from rehearsal events.
- Kotlin compilation, actual viewport placement, platform Sharesheet behavior, recordings and native-speed duration were not executed or verified. No Gradle, emulator/device, installation, bank requests, subprocess agent, commit, push or publication performed. No rendered Markdown/video review; no new pilot accepted.

## Shared fixes / parent handoff

No new shared fix requested. Parent retains responsibility for merging the unchanged fragment, adding capture lifecycle preparation, compilation, explicit-emulator rehearsals and recording. Preserve both method bindings and the existing history overview typing anchor.
