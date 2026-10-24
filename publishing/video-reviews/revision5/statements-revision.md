# Statements — initial revision

Initial revision complete. Only the owned chapter fragment, new capture-only test, and this report were written. Two scenarios, their order, and all three beat IDs/titles remain stable. No review cycles, compilation, emulator work, recordings, bank access, commits, or website changes were performed by this agent.

## Sources inspected

- `AGENTS.md`; `README.md` current scope, website/public distribution, integration boundaries.
- `.agents/skills/audit-ui-contracts/SKILL.md`; `feature-specs/README.md`; `feature-specs/ui/README.md`; the account-details layout and statements boundary in `feature-specs/ui/layouts.md`, `glossary.md`, and `feature-specs/accounts-and-history.md`.
- Full statements Behavior/Invariants/Test Places in `feature-specs/statements.md`.
- Current `LiveStatementsScreen.kt`, its account entry/host in `LiveBankScreen.kt`, `StatementSaving.kt`, `StatementPdf.kt`, `BankStatements.kt`, and account/catalogue/download/login functions in `MobileBankClient.kt`.
- Mapped `StatementsScreenTest.kt`, `StatementSavingScreenTest.kt`, `StatementPdfTest.kt`, and `BankStatementsTest.kt`; `StatementExportTest.kt` inspected to distinguish movement CSV from statement PDFs.
- Full `scripts/capture/video-scripts.json`, current owned fragment, `ShowcasePacing.kt`, `ShowcaseScript.kt`, `ShowcaseAccountsChapterTest.kt`, `SpanishTestTheme.kt`, and parent preparation transforms in `prepare-showcase-capture.py`.

## Findings and fixes

1. Existing scenario bindings still described the core production behavior, but reused regression tests supplied no chapter-specific reading beats. Their semantic list scrolling also did not provide a natural touch path. Replaced both with dedicated capture methods using `.showcaseClick`, `.showcaseSwipe`, and explicit `showcaseBeat` anchors. Reveal checks require a full vertical control, preventing taps on a clipped row.
2. Catalogue has privacy/retention guidance, Refresh, Select all/Clear selection, Save selected, explanatory saving text, and separate row checkbox/open controls. Updated directions and assertions to show disabled unavailable periods and separate selection from download. Fake bank requires exact current read routes, owned account, and offered date ranges; all unexpected routes fail.
3. Viewer has separate page navigation, zoom, Save PDF, and Share. Preview opens only from an available period. Capture checks page 1/2 boundaries and one PDF download across paging/zoom/share; explicit Share checks chooser/send intent, MIME type, read grant, filename, and byte identity. Back verifies removal of the actual private preview files.
4. Existing share test intercepted Android chooser launch. Existing save test injected a folder result and in-memory destination. Previous short directions could overstate what footage proves. New JSON directions, notes, and `fixture-boundary` events expressly disclose these boundaries. No chooser, external recipient, actual folder picker, or provider persistence is claimed as visually demonstrated.
5. Batch saving retains selection after picker cancellation and clears only successfully saved periods. Extended scenario 2 within the same journey: select two offered periods, cancel once with zero downloads/files, retry, inject folder callback, then hold the production saved-2-of-2 result. Assert exact two filenames/unchanged bytes, no deletions, two PDF reads, and Save selected (0) disabled.
6. Both scenarios authenticate fictional data through a standalone fake client before composition. No login screen enters exported footage; no SMS, stored credentials, token enrollment, private signing configuration, or default live transport is involved. Helper types are nested and chapter-specific. Teardown clears only the in-memory client session; parent-generated lifecycle finishes while Activity remains alive.

## Scene mapping

| Position | Previous scene | Current concrete scene | Beats |
| --- | --- | --- | --- |
| 1 | `StatementsScreenTest#listDoesNotDownloadUntilSelectedAndViewerPagesAndSharesOriginalPdf` | `ShowcaseStatementsChapterTest#cataloguePreviewPagesZoomAndExplicitShare` | `statements-01` Catalogue; `statements-02` PDF |
| 2 | `StatementSavingScreenTest#bulkSelectionDoesNotDownloadUntilFolderChosenAndKeepsExactBytesAndNames` | `ShowcaseStatementsChapterTest#selectedPeriodsCancelThenSaveExactPdfsAfterFolderCallback` | `statements-03` Save selection |

New source: `scripts/capture/ShowcaseStatementsChapterTest.kt`.

Caption mapping remains 1→1. Scenario 2 adds cancel/retry without a new scenario or beat. Captions should disclose callback simulation; captions must not claim an Android storage dialog or completed external share is visible. Single-document Save PDF is shown as an available separate control, not exercised or claimed as recorded end-to-end.

Global timing remains untouched: PDF opening and Save selected already receive 4s before/8s after; Next/Zoom receive 5s after; ordinary actions/swipes receive 3.5s navigation holds. Explicit catalogue/PDF/result holds add readable context. Estimated totals, including global opening/ending and list swipes: scenario 1 roughly 100–140s; scenario 2 roughly 100–150s. These are estimates, not measured runtimes; parent must rehearse at native speed against the ~175s limit.

## Verification

- `python3 scripts/check-feature-specs.py` passed read-only: references validated, statements remains an explicit unmigrated boundary, no tests or bank requests executed.
- Parsed fragment JSON; verified chapter ID, required fields, two scenes, three stable beat IDs/titles/order, and SMS flags.
- Ran parent `instrument_fixture` transformation in memory against both concrete methods. Passed Kotlin lexical parsing, two lifecycle-entry insertions, and two finish wrappers. No generated checkout or build was created.
- Checked dedicated source uses capture wrappers for UI interaction; no raw click/text/semantic-scroll action remains.
- `git diff --check -- scripts/capture/ShowcaseStatementsChapterTest.kt` returned no errors; source is new/untracked, so parent should include it in its normal staged whitespace/build checks.

No Android compilation or instrumentation execution was performed, per task boundary. Static checks establish preparation compatibility, not Kotlin type checking, device layout, visual readability, or measured timing. Parent owns compilation, rehearsal, and recording.

## Contract agreement and limitations

No production/spec discrepancy found in inspected statement path. Statements intentionally lies outside linked UI pilot; account-details entry resolves to its existing Behavior boundary. No new pilot accepted, no contract tables/diagrams changed, and no rendered Markdown or device UI review claimed.

Mapped regression tests remain the evidence for protected/damaged PDFs, session expiry/late callbacks, actual Android folder-provider integration, cancellation during writes, partial failure, and refresh invalidation. Dedicated captures deliberately keep the existing catalogue/view/share/batch-save scope rather than adding these branches. Synthetic fixtures do not prove owner-account availability or live-bank compatibility. Provider persistence is documented product behavior, not verified by the in-memory capture destination.

## Parent/shared follow-up

- Merge `chapters/statements.json` into shared storyboard; retain its two ordered class/method bindings and boundary notes.
- Include `ShowcaseStatementsChapterTest.kt` in capture preparation; existing generic fixture discovery/lifecycle instrumentation is sufficient. Keep test asset `statements/plain.pdf` available as in current instrumentation tests.
- Compile and rehearse both concrete scenes; verify list visibility, locale labels, PDF render completion, native-speed duration, and held result. Existing overview anchor remains valid: scenario 1 tap `statement-next`.
- Preserve simulation wording during caption/public media review. No shared code fix requested by this initial revision.
