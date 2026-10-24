# Statements — independent review and fix cycle 3 of 5

## Result

**0 verified findings.** Reviewed the current revised chapter independently against current implementation and mapped tests. No changes to `chapters/statements.json` or `scripts/capture/ShowcaseStatementsChapterTest.kt` were warranted. This report is the only intentional file change for this cycle.

## Evidence inspected

- Repository `AGENTS.md`; README current scope, statement retention, build and website handoff boundaries; `feature-specs/README.md`; `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/statements.md` Behavior, Invariants, Entry Points and Test Places. Statements remain an explicit unmigrated boundary; checked the account-detail Statements boundary in `feature-specs/accounts-and-history.md` and `feature-specs/ui/layouts.md`, without asserting pilot coverage of statement internals.
- Current owned chapter fragment and capture fixture; complete shared `scripts/capture/video-scripts.json`, including global SMS rules, pacing and overview anchor.
- Actual `LiveStatementsScreen.kt`, `StatementPdf.kt`, `StatementSaving.kt`, `BankStatements.kt`, and statement ownership/catalogue/download/session logic in `MobileBankClient.kt`.
- Mapped `StatementsScreenTest.kt`, `StatementSavingScreenTest.kt`, `StatementPdfTest.kt`, and `BankStatementsTest.kt`; Spanish fixture theme, PDF fixture source/provenance, capture wrappers, lifecycle and preparation transformation.

## Semantic agreement

| Scene | Evidence and conclusion |
| --- | --- |
| `ShowcaseStatementsChapterTest.cataloguePreviewPagesZoomAndExplicitShare` | Fixture authenticates and obtains the fictional account before composing the statement screen. Catalogue load has no PDF download; disabled unavailable row/checkbox and masked account header match production. Opening the available period uses the original PDF route. First/last page controls match current bounds. Page-two assertion waits for asynchronous rendering before zoom. Share invokes production export/chooser code; the fixture checks chooser/send action, PDF type, temporary read grant, filename and exact original bytes. Back closes the preview and checks private preview deletion without another download. |
| `ShowcaseStatementsChapterTest.selectedPeriodsCancelThenSaveExactPdfsAfterFolderCallback` | Current production list supplies selection, disabled unavailable period, select-all and selected count. The first intercepted folder request is canceled: selection remains, no bytes download or destination write. Retry uses the actual folder-result callback, then production sequential batch saving into a fictional in-memory destination. Assertions cover exact output names/bytes, two downloads, zero deleted completed outputs, saved 2-of-2 result and cleared selection. |

Both transports reject unexpected routes and check exact fictional account/date parameters for document requests. No real configuration, credentials, bank documents, SMS or monetary instructions enter either scene. Private nested helper names avoid collisions. Dedicated tests directly use capture click/swipe wrappers and beat holds.

All three beat directions match those two scenes: catalogue/privacy and disabled availability; page navigation/zoom/explicit sharing; selection/cancel/retry/save result. Scene count/order and beat IDs/titles remain stable. The existing scenario-1 `statement-next` overview anchor remains present. No obsolete navigation or authorization interaction was found.

The chapter accurately distinguishes an intercepted chooser request from actual recipient delivery, and an injected folder callback/in-memory destination from a visible Android picker or durable provider storage. Its persistence explanation is supported by production storage behavior and the statement contract, rather than falsely claimed as visually demonstrated.

## Verification

- `python3 scripts/check-feature-specs.py` — passed; 12 feature specifications validated, 0 explicit declared coverage gaps. This is structural validation, not executed Android coverage.
- Read-only Python validation — passed: chapter identity/quiet setup, stable three beat IDs/titles, both concrete `@Test` method bindings and SMS flags.
- Applied the current preparation module's `instrument_fixture` in memory to the owned Kotlin source — passed; both selected methods receive capture enter/finish lifecycle calls. No disposable checkout was created and no shared file was rewritten.

## Limits and parent follow-up

No Gradle, Kotlin compilation, emulator/device action, APK install, bank call or recording was performed, as required for this cycle. Parent must compile and rehearse both methods on its explicit emulator, confirm actual screen readability/swipe counts, and verify native-speed duration before recording. Existing estimates remain estimates, not measured recordings.

No rendered Markdown/UI inspection occurred; this is an existing statement behavior boundary, not acceptance of a new linked UI pilot. Source/test inspection cannot prove owner-account bank compatibility, external delivery, actual provider persistence or visual success on the capture emulator.

No shared-fix request. Parent still owns the planned merge of the chapter fragment into shared video scripts, shared preparation and final video generation. Existing shared statements bindings still reference the old tests until that merge; no shared file was edited here.
