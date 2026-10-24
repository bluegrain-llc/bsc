# Accounts — independent review and fix, cycle 3 of 5

## Result

Zero new verified findings in the owned chapter or capture test. No change required to `chapters/accounts.json` or `scripts/capture/ShowcaseAccountsChapterTest.kt`; both retain the previous revisions. One existing shared overview-selector mismatch remains outside ownership, described below. This cycle performed a fresh source review and static verification; it does not claim an executed capture.

The installed `codex` command resolves to `/home/dmitry.kropachev/.codex/packages/standalone/releases/dkropachev-0.163.0-x86_64-unknown-linux-musl/bin/codex`. No alternative agent process or subagent was started.

## Evidence inspected

- Repository `AGENTS.md`, README current scope, website handoff and integration boundaries, `feature-specs/README.md`, `feature-specs/ui/README.md`, and `.agents/skills/audit-ui-contracts/SKILL.md`. Applied the audit skill. No startup rule-refresh failure was reported.
- Accounts/history Behavior, Invariants, Entry Points, mapped Test Places and accounts flow; linked accounts/details layouts and generated diagrams. This is an audit of existing modeled behavior, not acceptance of a new pilot.
- Actual `LiveBankScreen.kt`: account loading and transfer-context preloads at lines 470–495; toolbar privacy/menu at 1089 onward; catalogue, direct History buttons and details/actions at 1240–1373; formatting, separate masking and balance card at 1697–1754. Actual `LiveAccountTools.kt:52–81` implements explicit number reveal/hide and sensitive copying. `TokenBscHelp.kt:48` establishes the local compact notice status.
- `MobileBankClient.accountProducts`, account/history request boundaries and `LiveTransferOptionsCache`; existing instrumentation assertions in `LiveScreenTest.accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions`, `loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls`, and `directAccountHistoryRetainsFiltersUntilRefresh`. Read mapped account parsing/failure/expiry JVM tests and existing bounds-helper usage in `LanguageIntegrationTest`.
- Owned fragment and capture source; full shared `scripts/capture/video-scripts.json`, including global timing/SMS rules and overview selectors; shared pacing/lifecycle helpers, fixture navigation signatures and capture preparation transformations. Read website `process-media.py:207–223` to verify exact overview matching without changing website files.

## Scene and beat agreement

Scene remains `ShowcaseAccountsChapterTest#accountsOverviewPrivacyCurrenciesAndDetails`, `requiresSmsAutofill=false`, `quietSetup=true`. One scene and all four beat IDs, titles and order remain stable. No caption remapping or replacement is needed in this cycle.

- `accounts-01`: standalone `MobileBankClient` with explicit fictional signing/device configuration and strict fake transport completes login before the opening beat. Current live catalogue shows Transfer/Pay above account cards and the compact token notice. Fixture identities and amounts remain fictional.
- `accounts-02`: current toolbar tag is `live-balance-privacy`. Assertions verify hidden/revealed amounts and separately masked account number. Request-snapshot equality verifies the interaction does not request bank data.
- `accounts-03`: current live UI has individual currency-labelled cards rather than currency tabs. Real wrapper swipes run in both directions; USD card History must be fully readable before its hold. Assertions cover both account names, masked numbers, available balances and currency labels. DOP return preserves its separate balance.
- `accounts-04`: account-card selection opens actual details, not history. Current balance/currency and separate masked number are asserted; explicit reveal then hide uses the real control. Transfer, Pay and History are shown without launching another bank journey. Final equality against all setup requests, one catalogue read and no history read protects the stated read-only scope.

The six optional catalogue/context requests are observed before the request baseline. Unexpected routes fail and are retained in a separate rejection list; final assertions reject even otherwise allowed additional reads. No real integration asset, manually typed SMS, token code display, bank result substitute or money write is needed.

## Checks performed

- PASS: `python3 scripts/check-feature-specs.py` in read-only mode. Twelve features validate; the output reports no explicit declared coverage gaps. This is structural validation, not proof that tests ran.
- PASS: parsed the owned fragment and full shared JSON. Checked required schema fields, one existing scene method, unchanged beat IDs/titles/order, all four capture anchors and both recorded swipe directions.
- PASS: applied current `instrument_fixture` in memory only. Exactly one generated lifecycle rule, `enterTest`, and `finish` finally wrapper; no capture checkout created.
- Timing calculation: eight explicit reading holds total 48 seconds. Opening/ending, five on-camera clicks and the maximum fourteen permitted swipes total 162.4 seconds of scripted pacing. Screenshot, synchronization and rendering costs are additional. This calculation is not a measured recording duration; parent must verify the approximately 175-second budget and actual full-card/action framing in rehearsal.

## Shared request retained

Shared `video-scripts.json` still specifies the accounts overview excerpt as `eventType=tap`, `match=balance-privacy`, `scenario=1`. The current scene emits `tap/action=live-balance-privacy`, and the website matcher compares action/cue by exact equality. The legacy selector cannot match.

When merging chapter fragments, parent should set the accounts excerpt to `eventType=hold`, `match=accounts-02-balances-hidden` (scenario 1, existing 7-second excerpt), or keep `eventType=tap` and change `match` to `live-balance-privacy`. The explicit reading-hold selector is already requested in the fragment and previous cycle reports. No shared file was edited.

## Limits and ownership

Only this report was written. No app/shared helper/test, translation, website, shared JSON or other chapter was edited. No Gradle, Kotlin compilation, Android instrumentation, device/emulator access, APK installation, bank request, commit or push was performed. No rendered Markdown, screenshot or completed-video inspection occurred. Parent owns fragment merge, compilation, explicit-emulator rehearsal, runtime/framing checks and regenerated videos. Fake transports and source agreement do not establish live-bank compatibility.
