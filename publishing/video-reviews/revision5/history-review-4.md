# History: independent review and fix, cycle 4 of 5

Result: **0 verified findings.** Current revised scenarios agree with current implementation and relevant contracts. No JSON or Kotlin edits needed. Review performed independently against source before consulting the cycle-3 report.

## Evidence inspected

- Repository `AGENTS.md`, `README.md` current scope, website/media ownership and integration boundaries; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md`, `accounts-and-history.md` Behavior/Invariants/Entry Points/Test Places, linked `accounts` flow and `history` layout.
- Full current owned `chapters/history.json`, `scripts/capture/ShowcaseHistoryChapterTest.kt` and shared `scripts/capture/video-scripts.json`, including quiet setup, global timing/rules, SMS policy and history overview anchor.
- Actual production `LiveBankScreen.kt`: account-card History shortcut, history/detail Back handling, cache/query/direction retention, explicit history reads, toolbar privacy, lazy-list structure, empty results, load-more and transaction-row semantics.
- Actual `LiveAccountTools.kt`: compact account-number disclosure, local query/direction filtering, partial-history counts, nonempty-filter export eligibility, scope explanation, production share intent and URI grants.
- `MobileBankClient.kt` history request/sign mapping and `StatementExport.kt` account isolation, origin, exact signed amounts and CSV encoding.
- Mapped tests inspected: `LiveScreenTest.loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls`, `accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions`, `directAccountHistoryRetainsFiltersUntilRefresh`; `StatementExportTest` signed-value, quoting, formula and cross-account assertions; `ExportAndGuardTest` FileProvider isolation and stale-export/provider-document cleanup assertions.
- Current `ShowcasePacing.kt`, `ShowcaseScript.kt` and `SpanishTestTheme.kt` helper signatures, lifecycle expectations, semantic-scroll provenance, typing behavior, real swipe pacing and quiet login helpers.

## Scene-by-scene result

1. **`history-01` / `ShowcaseHistoryChapterTest#loadedHistorySearchDirectionAndRetainedFilters`: no discrepancy.** Quiet fictional login precedes the first capture wrapper. Current direct home-card History action opens the account's native history. Fixture supplies two loaded rows with a total of five; visible/loaded/total text is asserted and held. Number reveal/remask uses the current compact control. `compra` plus incoming yields zero matches and disabled Export; outgoing restores the purchase. Back returns to account details, and reopening retains query/direction/count. Final assertions require exactly one history and account read, no unexpected routes, and no banking writes. Existing overview typing anchor remains valid.
2. **`history-02` / `ShowcaseHistoryChapterTest#exportOnlyVisibleLoadedRowsToAndroidSharesheet`: no discrepancy.** Raw setup reaches loaded history before scene-start. Outgoing filter selects only the purchase; toolbar privacy masks its amount independently of the account-number mask. The masked amount matcher agrees with the actual row's sibling structure. Production export opens the actual Android chooser; assertions inspect ACTION_SEND, `text/csv`, read-only grant flags, content URI, ClipData and emitted CSV. CSV includes one outgoing row, original fictional account, DOP and signed `-25.75`, excluding the incoming row. Eight-second chooser hold precedes system Back; retained history/filter/count and no extra history fetch are asserted. No recipient delivery or complete/official statement is claimed.

Both concrete `@Test` methods exist. Standalone client/signing/device/login/token fixtures use fictional values and require no private integration asset. Unexpected routes throw and are retained for final failure even if an optional reader catches the exception. No SMS challenge or money authorization occurs. Capture actions use current wrappers; raw actions belong to quiet preparation. No obsolete dialog, token-code or old menu behavior is involved.

## Verification and limitations

- Read-only `python3 scripts/check-feature-specs.py`: **passed**, all 12 specs; zero explicit declared coverage gaps. This is structural evidence, not proof of semantic completeness or test execution.
- Focused read-only Python checks: **passed** fragment schema, stable chapter/two-beat IDs and titles/order, two concrete scene bindings, SMS flags, overview typing anchor, final read-only assertions, eight-second chooser hold and fictional standalone configuration.
- Pacing inspection found no evident 175-second budget conflict. Existing approximately 120/90-second estimates remain estimates; actual native-speed event duration and screenshot overhead require rehearsal.
- No Kotlin compilation, Gradle, instrumentation run, emulator/device access, installation, bank access, sub-agent, commit, push or publication. Compilation, platform chooser behavior, viewport visibility and video readability remain for parent verification.
- Markdown tables/source inspected; rendered Markdown/video not inspected. No new UI pilot accepted, and no production behavior, UI contract or translation changed.

## Shared-fix requests / parent handoff

No new shared defect found. Existing planned merge remains necessary: shared `video-scripts.json` still references the older history test and offline-demo CSV scene. Merge the current owned history fragment before preparation; preserve two-scene order, beat IDs/titles and scenario-1 overview typing anchor. Parent should apply automatic capture lifecycle preparation, compile and rehearse both exact methods on its explicit fake-data emulator before recording.
