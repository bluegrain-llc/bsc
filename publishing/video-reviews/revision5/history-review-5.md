# History — independent review and fix cycle 5 of 5

Result: **0 verified findings.** Current revised chapter agrees with inspected current Android behavior. No scenario or Kotlin changes warranted. Only this report was written.

## Evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, website ownership and integration boundaries; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`; read `feature-specs/ui/README.md`, affected `accounts-and-history.md` Behavior, Invariants, Entry Points and Test Places, linked accounts flow and history semantic layout/glossary references.
- Current `/extra/dkropachev/bsc-video-revision5-work/chapters/history.json` and complete `scripts/capture/ShowcaseHistoryChapterTest.kt`; shared `scripts/capture/video-scripts.json`, including global SMS policy, quiet setup, timing/rules and history overview anchor. Shared history entry still contains original bindings and awaits parent merge.
- Actual `LiveBankScreen.kt`: direct card History, explicit load and cached reopen, Back destination, query/direction retention, toolbar privacy, lazy-list structure, no-match state and transaction-row siblings.
- Actual `LiveAccountTools.kt`: masked account identity, eye control, local search/direction filtering, visible/loaded/total counts, disabled export for zero matches, production CSV sharing and private read-only URI.
- Actual `MobileBankClient.transactions` request parameters, debit/credit sign conversion, account association and total count; `StatementExport.kt` signed amounts, origin, currency, original identifiers, account isolation and CSV encoding; `export_paths.xml` private export-cache scope.
- Mapped assertions: `LiveScreenTest.loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls`, `accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions`, `directAccountHistoryRetainsFiltersUntilRefresh`; `StatementExportTest` exact signed/quoted text, formula neutralization and cross-account rejection; `ExportAndGuardTest` FileProvider isolation and export cleanup. Also inspected mapped network tests for available balances, failed-read isolation and expiry.
- `ShowcasePacing.kt`, `ShowcaseScript.kt`, `SpanishTestTheme.kt`: actual wrapper/helper signatures, semantic-scroll provenance, quiet setup, lifecycle ownership and pacing. Installed `codex` resolves to `/home/dmitry.kropachev/.codex/packages/standalone/releases/dkropachev-0.163.0-x86_64-unknown-linux-musl/bin/codex`.

## Exact scenes reviewed

1. `history-01` → `ShowcaseHistoryChapterTest#loadedHistorySearchDirectionAndRetainedFilters`: quiet fictional login precedes capture. Current home-card History opens two loaded rows out of five. Number reveal/remask uses current compact UI. Searching `compra` and choosing incoming shows zero matches with Export disabled; outgoing restores the purchase. Back returns to details; reopening preserves query, direction and counts. Assertions enforce one history read, one account read, no unexpected routes and no banking writes. Eight-second result holds and existing `live-history-search` typing anchor remain valid.
2. `history-02` → `ShowcaseHistoryChapterTest#exportOnlyVisibleLoadedRowsToAndroidSharesheet`: quiet setup starts footage in loaded native live history under fictional transport. Outgoing filter selects only the purchase; privacy masks its screen amount independently of account-number masking. Explicit production export opens Android Sharesheet. Assertions inspect actual chooser/send intent, CSV MIME type, read-only grant, content URI, ClipData and bytes. CSV retains original fictional account, DOP and signed `-25.75`, excludes incoming row, and causes no additional history read. Eight-second chooser hold precedes system Back and eight-second retained-state hold. No recipient, delivery, complete-history or official-statement claim.

Both methods exist as concrete `@Test` declarations. Nested fixture types have chapter-specific names. Standalone fake client/signing/device/login/token stores require no private integration configuration. Unexpected routes throw and are retained for final assertion even when an optional reader catches failure. No SMS, consent, money authorization or fabricated result screen occurs. Scene order/count, beat IDs/titles, caption mapping and user-focused goal stay unchanged.

## Checks and limits

- `python3 scripts/check-feature-specs.py`: passed all 12 feature structures/references; zero explicit declared coverage gaps. This does not establish semantic completeness or test execution.
- Focused read-only Python checks: passed owned JSON schema, stable IDs/titles/order, two exact test bindings, SMS flags, standalone fixture, read-only assertions, chooser/return holds and overview anchor.
- No apparent 175-second budget conflict from scripted actions/holds. Existing approximate 120/90-second estimates remain estimates; native-speed duration, screenshot overhead, viewport visibility and chooser behavior require parent rehearsal.
- No Gradle, Kotlin compilation, instrumentation execution, device/emulator access, APK installation, bank request, agent spawn, commit, push or website/publication change performed.
- Markdown source inspected; rendered Markdown and rendered video were not inspected. No new UI pilot accepted. No production UI, translation or contract change required.

## Shared handoff

No new shared defect or fix request. Parent must merge owned history fragment into shared `scripts/capture/video-scripts.json`, replacing original `LiveScreenTest` and offline-demo export bindings with the two methods above while retaining scene order and scenario-1 typing anchor. Apply planned automatic ShowcaseScript lifecycle, compile, rehearse on explicit fictional-data emulator, inspect actual events/readability, then record. Those runtime steps remain outside this review's authorization.
