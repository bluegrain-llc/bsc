# History initial revision

Completed initial revision of the entire history chapter. Five independent review/fix cycles and video recording remain parent-orchestrated work; this report does not claim those cycles ran.

## Owned changes

- `/extra/dkropachev/bsc-video-revision5-work/chapters/history.json`
- `/extra/dkropachev/bsc/scripts/capture/ShowcaseHistoryChapterTest.kt`

Preserved chapter ID, quiet setup, two scenes in their original order, beat IDs `history-01`/`history-02`, titles, and required JSON schema. Added notes documenting scenario replacements. All capture helpers/types are nested/private under the unique `ShowcaseHistoryChapterTest` class. No existing tests, shared capture helpers/manifests, app code, translations, contracts, website files, devices, integration/signing configuration, or other chapter files were changed.

## Inspected evidence

- `AGENTS.md`, `README.md` current scope, build and website/distribution boundaries; `feature-specs/README.md`; `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`; read `feature-specs/accounts-and-history.md` Behavior, Invariants, entry points and mapped tests, and `feature-specs/ui/layouts.md` history layout plus accounts flow tables.
- Current implementation: `ui/LiveBankScreen.kt` login/account/history entry and Back, cache/refresh/filter state, balance privacy, history rows and counts; `ui/LiveAccountTools.kt` number reveal/copy, search/direction, export gating and actual share intent; `data/StatementExport.kt`; `network/MobileBankClient.kt` account/history parsing and session timeout; `network/LiveCards.kt`, `LivePayments.kt`, `LiveTransferOptionsCache.kt`; `ui/TokenBscHelp.kt`; `res/xml/export_paths.xml`.
- Current mapped tests: `LiveScreenTest.loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls`, `accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions`, `directAccountHistoryRetainsFiltersUntilRefresh`; `StatementExportTest`; `MobileBankClientTest.actualAccountArrayUsesAvailableBalanceAndSeparateCurrency`, `failedAccountReadNeverSeedsDemo`, `expiredSessionBlocksFurtherAccountReads`; `ExportAndGuardTest.exportProviderReadsOnlyExplicitExportCacheAndRejectsOtherPrivateFiles`.
- Capture and helper signatures: full `scripts/capture/video-scripts.json`, `ShowcaseExtraTest.kt`, `ShowcaseMoneyUxTest.kt`, `ShowcaseScript.kt`, `ShowcasePacing.kt`, `scripts/prepare-showcase-capture.py`, `SpanishTestTheme.kt`, saved-login/token-store interfaces and existing fixtures. Inspected current share/print instrumentation patterns.

## Concrete findings and fixes

1. Original scene 1 reused a broad instrumentation fixture with one debit only and minimal reading time. Replaced with a dedicated paced current-UI journey: direct account-card History, partial loaded/total counts, explicit account-number disclosure/remasking, search, incoming no-match state with disabled export, outgoing result, and Back to details/reopen with retained filters.
2. Original scene 2 switched to offline demo account/history UI. Replaced with current live-history composables using an independent fake transport. New scene truthfully shows the current Export visible movements control and its actual Android Sharesheet.
3. Export scope now has concrete end-to-end assertions: two loaded rows out of a reported five; outgoing filter leaves one debit; actual emitted CSV contains exactly the header and that row, original fictional account number, DOP and signed `-25.75`. Incoming row is excluded. Screen privacy masks the purchase amount while export retains original data. No complete-history/official-statement/delivery claim.
4. Account reads, local filters, number disclosure, Back/reopen and export do not add banking writes or another history read. Fixtures allow only current expected routes, throw on unexpected routes, and retain an unexpected-route ledger asserted empty even if an optional catalogue reader catches an exception. Current card catalogue discovery uses a read-only POST; it is explicitly allowed without treating it as a money/card administration write.
5. Both methods construct their own fictional signing configuration, device, client transport, unavailable saved-login implementation and empty token store. No private integration assets, real credentials, actual bank transport, biometric prompts, token enrollment or SMS path is needed. No durable money marker is cleared by these captures.

## Exact scenes and assertions

1. `ShowcaseHistoryChapterTest.loadedHistorySearchDirectionAndRetainedFilters`
   - Replaces `LiveScreenTest.loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls` one-for-one.
   - Starts capture at signed-in accounts; login runs before scene-start.
   - Asserts zero history reads before explicit direct History action; `2 visibles · 2 cargados de 5`; masked/revealed/remasked identity; searched result count; selected incoming/outgoing chips; disabled export for zero matches; visible purchase; Back destination is details; preserved query/direction/count on reopen; exactly one history and one account read; no business writes.
   - Keeps `live-history-search` typing event in scene 1 for existing overview anchor.
2. `ShowcaseHistoryChapterTest.exportOnlyVisibleLoadedRowsToAndroidSharesheet`
   - Replaces `ShowcaseExtraTest.csvExport` one-for-one, changing offline demo coverage to the current live-history UI with fake data.
   - Starts capture on already loaded history; login and history setup run before scene-start.
   - Asserts filtered count, masked transaction amount and account number; launches the actual chooser normally through an observing ContextWrapper; asserts ACTION_CHOOSER/ACTION_SEND, CSV MIME, read grant without write grant, expected content authority, matching ClipData URI and exact CSV row scope/values. Holds native Sharesheet eight seconds, dismisses via system Back, asserts retained history/filter/count/export availability. No external recipient chosen.

Dedicated capture actions use `.showcaseClick`, `.showcaseTextInput`, `.showcaseSwipe`, and `showcaseBeat`; quiet setup deliberately uses raw test actions before scene-start. Ordinary actions retain shared 3.5-second navigation pacing. Counts/results/empty state/returned filters/CSV Sharesheet have eight-second holds; identity and search changes have four-second holds. Scripted durations estimated approximately 120 seconds and 90 seconds with margin, below the ~175-second native-speed budget; these estimates are not measured recordings.

## Verification performed

- `python3 scripts/check-feature-specs.py`: PASS, 12 features, no missing declared expectations or structural contract errors. This read-only checker did not run Android/JVM tests or contact the bank.
- Static fragment validation: PASS for required keys/schema, stable chapter/beat IDs, two scenes, concrete matching `@Test` methods, `requiresSmsAutofill=false`, exact class declaration used by parent's lifecycle injection, preserved typing anchor, actual Sharesheet delegation, unexpected-route assertion and whitespace checks.
- Source traces verified fake route methods against current services, including read-only card POST and background transfer-option GETs.

## Limits and parent follow-up

- No Gradle, compilation, instrumentation, rehearsal, recording, emulator, owner-device actions, commits, pushes or subagents ran, per ownership instructions. Compilation and native UI behavior remain unverified until parent checks. No live-bank/account compatibility is established. Existing Markdown contracts were inspected as source; no rendered/runtime UI audit is claimed.
- Parent must merge the owned history fragment into shared `scripts/capture/video-scripts.json` before preparation. Existing preparation copies all capture helpers and injects lifecycle into this exact class declaration; no shared helper change is required by this chapter.
- Parent must run both exact methods in the prepared capture checkout, inspect native Sharesheet package detection on its explicit emulator, confirm masked-amount sibling semantics and scroll positioning, measure native-speed durations, and review footage before remaking media. Both methods use the existing `SpanishTestTheme`, `openFixtureLogin` and `hideFixtureKeyboard` helpers.
- No history-specific shared code fix requested. Existing global policy/configuration and native Sharesheet availability remain parent preparation prerequisites. Tests preserve existing persisted markers; parent fixture preparation should supply the intended clean fictional session state.
- Pagination/load-more, read/export failures, clipboard copying and reconciliation are not filmed by these two focused scenes. Partial-history counts and export's lack of further reads are asserted; no coverage of those omitted journeys is implied.
- Website captions retaining the old scene-2 offline-demo wording need parent reconciliation to the new fake-transport live-history scene. Scene count/order and both beat titles remain stable.
