# Statements — independent review/fix cycle 1 of 5

Result: **1 verified finding fixed.** Two scenarios, scene method names, chapter identity, beat IDs/titles and order preserved. No additional findings established from source evidence.

## Evidence inspected

- Repository AGENTS.md; README current scope, integration, statement retention and website publishing boundaries; feature-specs/README.md.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`; read `feature-specs/ui/README.md`, statement Behavior/Invariants, implementation Entry Points and all mapped statement tests. Statements remain an explicit unmigrated boundary in the linked UI pilot; reviewed account-detail statements boundary in layouts/accounts-and-history as well.
- Actual `LiveStatementsScreen.kt`, `StatementPdf.kt`, `StatementSaving.kt`, `BankStatements.kt` and statement methods in `MobileBankClient.kt`.
- `StatementsScreenTest.kt`, `StatementSavingScreenTest.kt`, `StatementPdfTest.kt`, `network/BankStatementsTest.kt`, plus Spanish fixture theme/navigation and current capture helper/preparation signatures.
- Owned JSON fragment and capture test; global timing, action rules, SMS/setup rules and overview statement anchor in `scripts/capture/video-scripts.json`.

## Finding and fix

**F1 — PDF page assertion raced asynchronous rendering during fast rehearsal.**

`ShowcaseStatementsChapterTest.cataloguePreviewPagesZoomAndExplicitShare` asserted page 2 immediately after `statement-next.showcaseClick()`. Production `LiveStatementsScreen.showPage` renders with `withContext(Dispatchers.IO)` before updating the page indicator (lines 135–143). `ShowcaseScript.hold` skips sleep in fast mode; Compose idle synchronization alone does not establish completion of that background render. Thus rehearsal could observe page 1 and fail or advance before page rendering completed. The mapped existing `StatementsScreenTest.listDoesNotDownloadUntilSelectedAndViewerPagesAndSharesOriginalPdf` explicitly waits for page 2 after Next.

Fix: added bounded `compose.waitUntil(10_000)` for the real page-2 text before its assertion and Zoom. Existing five-second recording action hold stays intact. Updated `statements-02` direction to mention waiting for rendered page indicator. No synthetic screen/state, production edit or new interaction.

## Exact scenes and semantic checks

1. `ShowcaseStatementsChapterTest#cataloguePreviewPagesZoomAndExplicitShare` — beats `statements-01`, `statements-02`: off-screen authenticated fake account; masked header; disabled unavailable-period open/checkbox; no PDF download until explicit open; actual two-page PDF viewer, page bounds and Zoom; explicit Share intent with original bytes, descriptive filename and temporary read grant; Back removes private preview. Android chooser is intercepted, so preview remains visible; no recipient-delivery claim. `statement-next` overview anchor remains available.
2. `ShowcaseStatementsChapterTest#selectedPeriodsCancelThenSaveExactPdfsAfterFolderCallback` — beat `statements-03`: disabled unavailable period; Select all selects two offered periods; explicit folder request; synthetic cancellation retains selection with zero downloads/writes; retry still defers downloads until injected folder result; production save flow reports 2 of 2, clears selection and preserves exact bytes/names through in-memory destination. No actual system picker/provider-persistence footage is claimed.

All fixtures use fictional identities/documents and a standalone client with fake signing configuration, fake transport and no token callbacks. Unexpected routes throw; no live bank transport. Both scenes begin directly in the production statements composable; login remains outside footage. No SMS interaction or money operation occurs in this chapter.

## Validation performed

- `python3 scripts/check-feature-specs.py`: passed; 12 features validated, statement mappings resolved. This is structural verification, not test execution or live compatibility evidence.
- Read-only/in-memory capture preparation check: passed for chapter schema/identity, preserved beat order, both concrete `@Test` bindings, lifecycle wrapping, balanced generated Kotlin delimiters and direct capture-wrapper usage. Explicit page-render wait verified in transformed source. No capture checkout or generated source written.
- Inspected cached Compose assertion bytecode to check absent/off-screen-node behavior; no additional finding supported.

## Limits and parent follow-up

No Gradle, Kotlin compilation, Android instrumentation, emulator, device, APK installation, bank calls, video capture or visual timing review performed, per ownership/task restrictions. Kotlin delimiter/transformation validation is not compilation. Parent must compile and rehearse both exact scene methods, confirm readable holds and native-speed duration under approximately 175 seconds per scenario, then record. Existing fragment timing estimates remain estimates. Android chooser and picker are intentionally intercepted; external sharing, actual document-provider persistence, owner-account document availability and live bank compatibility remain unproven.

Shared-fix requests: **none**. Only owned capture test, owned JSON fragment and this report changed. No scenario replacement/addition or localized-caption remap required.
