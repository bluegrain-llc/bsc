# Statements — independent review/fix cycle 4 of 5

Result: **0 verified findings.** No changes needed in the chapter JSON or capture test. This cycle independently reviewed current files; earlier review reports were not used as evidence.

## Scope and evidence inspected

- `AGENTS.md`, README current scope, privacy/storage notes and website publishing boundaries; `feature-specs/README.md` and `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Reviewed `feature-specs/statements.md` Behavior, Invariants, Entry Points and mapped tests. Statements remain an explicit unmigrated boundary, not a full linked-UI pilot flow. Traced `details-statements` in `feature-specs/ui/layouts.md` and the `accounts-detail` → `accounts-other` boundary in `feature-specs/accounts-and-history.md`.
- Full owned `chapters/statements.json`, global `scripts/capture/video-scripts.json` (SMS policy, timing/rules, chapter entries and overview excerpts), and full `scripts/capture/ShowcaseStatementsChapterTest.kt`.
- Actual current `LiveStatementsScreen.kt`: initial catalogue load; privacy and save help; selection controls; unavailable period guards; viewer page/zoom controls; distinct explicit Save/Share; CreateDocument/OpenDocumentTree callbacks; save outcome and preview closure. `LiveBankScreen.kt` confirms supported-product entry and authenticated hosting.
- `StatementPdf.kt`, `StatementSaving.kt`, `BankStatements.kt`, and `MobileBankClient.kt` statement period/download validation. Verified original-byte exports, private preview removal, actual signed read routes and session-bound periods.
- Existing `StatementsScreenTest.kt`, `StatementSavingScreenTest.kt`, `StatementPdfTest.kt` and `BankStatementsTest.kt` assertions. Checked current Spanish resource wording at the statement call sites without editing resources.
- Shared `ShowcaseScript.kt`, `ShowcasePacing.kt`, and preparation lifecycle insertion signatures for wrapper/pacing compatibility. No shared files changed.

## Scene agreement

1. `ShowcaseStatementsChapterTest#cataloguePreviewPagesZoomAndExplicitShare` implements `statements-01` and `statements-02`: authenticated setup stays off-screen; masked account header and disabled unavailable period are real UI; catalogue does not download; explicit open downloads one synthetic two-page PDF; page 2 waits for rendering; zoom uses the production control; explicit share is intercepted at the Android chooser request. Assertions check MIME, read grant, title and exact original bytes. Back removes preview files without downloading again. Chooser/recipient UI is not claimed.
2. `ShowcaseStatementsChapterTest#selectedPeriodsCancelThenSaveExactPdfsAfterFolderCallback` implements `statements-03`: disabled unavailable period, Select all, selection count 2, canceled folder callback with zero downloads/writes and retained selection, explicit retry, synthetic folder result, production saved 2-of-2 outcome, cleared selection, exact filenames/bytes and no deletion of completed files. Android folder UI and real provider persistence are explicitly outside the visual claim.

Both transports use fictional identities/accounts/documents, a standalone client factory and fail on unexpected routes. No SMS interaction or private integration/signing configuration is needed. Concrete methods exist; nested helper type names avoid chapter collisions. Existing counts/order remain **2 scenes / 3 beats**; overview still resolves the scenario-1 `statement-next` event. No old-to-new remapping needed this cycle.

## Verification

- `python3 scripts/check-feature-specs.py` — passed: 12 features, 0 explicit coverage gaps; statements has 10 bank-API and 12 Android declared targets. This is structural evidence only.
- Read-only Python validation — passed: required JSON fields, stable chapter ID/quiet setup, ordered beat IDs, scene count, both concrete `@Test` bindings, false SMS requirements and preserved overview event.
- Static timing check: ordinary navigation/page/zoom rules and explicit reading holds are retained; no additional journey or long wait introduced. JSON's timing estimates remain estimates pending parent rehearsal.

## Limitations and parent follow-through

No Gradle, compilation, instrumentation, emulator, device, bank request or recording executed, per ownership instructions. No rendered Markdown/screenshots reviewed; existing boundary tables and source were inspected as text. No new pilot accepted. Runtime list visibility, actual native-speed duration and generated-test compilation remain parent checks. Synthetic callback/in-memory storage evidence does not establish system-picker UX, external delivery, provider persistence or owner-account statement availability.

Shared-fix requests: **none**. Parent still owns merging this unchanged chapter fragment into the shared storyboard, lifecycle preparation, compilation/rehearsals and all video recording. Other agents' work was left untouched. No commits or publication.
