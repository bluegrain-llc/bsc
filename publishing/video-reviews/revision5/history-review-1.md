# History — independent review and fix, cycle 1 of 5

Result: **1 verified capture issue fixed; no verified production-UI/scenario semantic mismatch.** Two scenarios and both beat IDs/titles remain unchanged.

## Evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, current home/history navigation, integration and separate `bsc-pages` publishing boundaries.
- `.agents/skills/audit-ui-contracts/SKILL.md`, `feature-specs/README.md`, `feature-specs/ui/README.md`, Accounts and History Behavior/Invariants, linked `accounts` flow and `history` layout rows. No new pilot or contract change introduced.
- Current owned `chapters/history.json`; shared `scripts/capture/video-scripts.json` global quiet-login, timing, SMS and overview-anchor rules.
- Actual composables/state: `LiveBankScreen.kt` account selection/history cache/loading/Back, current direct home-card History button, history tools/rows, privacy; `LiveAccountTools.kt` filtering, disclosure, count rendering, CSV export and actual Sharesheet; `StatementExport.kt` exact CSV contents; `MobileBankClient.kt` accounts/transactions parsing; optional card routes in `LiveCards.kt`.
- Mapped evidence: `LiveScreenTest.loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls`, `accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions`, `directAccountHistoryRetainsFiltersUntilRefresh`; `StatementExportTest` signed money/quoting/account isolation; `ExportAndGuardTest` provider isolation and cache cleanup. Inspected `SpanishTestTheme`/fixture helper signatures and capture examples/helpers `ShowcaseAccountsChapterTest`, `ShowcasePacing`, `ShowcaseScript`.

## Finding H-R1-01 — visible semantic scrolling omitted from capture provenance

Both dedicated scenes used raw `performScrollTo()` chains and the private raw `scrollTo()` helper after scene start. These calls change the displayed viewport but do not emit capture events. `ShowcasePacing.kt` already provides `showcaseScrollTo()` / `showcaseScrollToNode()` specifically to record semantic scrolling honestly, separately from physical swipes. Raw positioning therefore left visible account disclosure, filters, counts, purchase and export repositioning undocumented in the event stream.

Fixed in `scripts/capture/ShowcaseHistoryChapterTest.kt:123` onward:

- Captured positioning uses existing semantic-scroll wrappers, including direct account-card History entry, reveal, search, direction filters, reopened History and private helper positioning.
- Added `captured` helper argument solely to retain raw, hidden initial count positioning in scene 2. Login/setup stays outside scene-start. Existing physical swipes retain `showcaseSwipe()`.
- Added review-cycle note to owned JSON fragment. No caption/scenario remapping, new fields, shared helper changes or production changes required.

## Exact scenes and retained assertions

1. `ShowcaseHistoryChapterTest#loadedHistorySearchDirectionAndRetainedFilters` (`history-01`): current home-card History action; partial `2 cargados de 5`; explicit reveal/remask; `compra` search; incoming produces zero matches and disabled export; outgoing restores purchase; Back goes to details; reopening retains query/direction/count without another history read.
2. `ShowcaseHistoryChapterTest#exportOnlyVisibleLoadedRowsToAndroidSharesheet` (`history-02`): begins on loaded history; outgoing-only purchase; amount privacy; actual Android Sharesheet; real chooser/send intent, read-only FileProvider URI and exact emitted CSV bytes contain one outgoing row, full original fictional account, DOP and `-25.75`; excludes incoming row; system Back preserves filters/count; no additional history request or banking write.

Each uses standalone fictional client/signing/device/login/token fixtures. Unexpected routes are recorded and fail final assertions even where optional catalogue readers catch exceptions. No SMS, token enrollment, monetary submission or private integration configuration required.

## Validation and limits

- Ran read-only `python3 scripts/check-feature-specs.py`: passed all 12 feature mappings; checker explicitly does not execute tests or bank requests.
- Ran focused static validation: JSON parses; chapter/schema, two-scene order and stable `history-01`/`history-02` beat IDs preserved; both scene methods exist as concrete `@Test` methods in the owned class; no visible raw-scroll/action chain remains; export setup retains explicit quiet count positioning.
- Existing wrappers' signatures match the calls added. Kotlin compilation, emulator rehearsals, viewport visibility, Sharesheet behavior and final native-speed durations remain **unverified at runtime**; parent owns those checks. Current conservative storyboard estimates remain approximately 120s and 90s, below the ~175s budget, pending event measurement. No Gradle, emulator/device, installation, bank/network, commit or publishing action performed.
- Reviewed linked Markdown source/tables; no rendered Markdown or video review performed. No new pilot accepted.

## Shared-fix requests / parent handoff

No new shared fix requested. Parent should merge the owned JSON fragment into shared storyboard, apply its existing automatic capture lifecycle preparation, then compile and rehearse both methods before recording. Preserve the overview `typing` anchor `live-history-search` in scene 1. No changes needed to existing website caption mapping.
