# Accounts: independent review and fix, cycle 4 of 5

## Result

Zero new verified findings in the owned scenario fragment or capture test. No changes were needed to either implementation file. This review preserves one scene, all four beat IDs, titles and order. No caption remapping is required. The existing shared overview-selector defect remains outside ownership and is restated below.

The installed `codex` resolves to `/home/dmitry.kropachev/.codex/packages/standalone/releases/dkropachev-0.163.0-x86_64-unknown-linux-musl/bin/codex`. No alternative CLI process or subagent was started.

## Evidence inspected

- Repository `AGENTS.md`; README current scope, live/demo boundaries and separate website publishing ownership; `feature-specs/README.md`; `feature-specs/ui/README.md`. No startup refresh failure was reported.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read accounts/history Behavior, Invariants, Entry Points and Test Places, the accounts flow, and accounts/details semantic layouts and generated diagram source. Existing pilot was reviewed; no new pilot or rendered-Markdown acceptance is claimed.
- Current production `LiveBankScreen.kt`: `loadAccounts` at 470–495, toolbar privacy/menu at 1089 onward, live catalogue and details/actions at 1240–1373, and `liveMoney`/`LiveBalanceCard` at 1706/1744. `LiveAccountTools.kt:52–81` supplies the actual separately masked number and explicit reveal/hide/copy controls.
- Existing `LiveScreenTest` assertions in `accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions`, `loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls`, and `directAccountHistoryRetainsFiltersUntilRefresh`; mapped `MobileBankClientTest` account parsing, read-failure and expired-session tests. Read `SpanishTestTheme`, `openFixtureLogin` and `hideFixtureKeyboard` signatures.
- Current owned accounts JSON and full capture source; full shared `scripts/capture/video-scripts.json`; current `ShowcaseScript`, `ShowcasePacing` and preparation instrumentation. Read website `scripts/process-media.py:207–222` only to verify the shared excerpt matcher; no website files were changed.

## Scene and beat agreement

Exact retained scene: `ShowcaseAccountsChapterTest#accountsOverviewPrivacyCurrenciesAndDetails`; `requiresSmsAutofill=false`; `quietSetup=true`.

| Beat | Current implementation and capture evidence |
| --- | --- |
| `accounts-01` Orient | Explicit standalone fictional client and strict transport complete login before the first scene hold. Transfer/Pay precede the catalogue. The fixture uses the real live composables and parser, not a replacement result screen. Initial DOP name, masked number and available balance have assertions. |
| `accounts-02` Privacy | Uses current `live-balance-privacy` toolbar control. Hidden/revealed amount assertions retain separate number masking; request-snapshot equality rejects additional bank reads. Two five-second holds match the direction. |
| `accounts-03` Separate currencies | Current live UI has currency-labelled cards, not currency tabs. Real wrapper swipes run both up and down. The USD History button must be fully within bounds before the six-second hold. Both currencies retain separate balances, names, masked numbers and currency assertions. |
| `accounts-04` Scroll and details | Clicking the account opens current details. Assertions cover DOP balance/currency, separately masked number, explicit reveal and remasking. Transfer, Pay and History remain navigation actions; no history or operation is opened. Eight-second detail/action holds and five-second disclosure hold match the directions. |

All unexpected routes fail and are separately recorded. Six optional card/context routes are observed before the request baseline; final equality rejects additional otherwise allowed calls. The final checks require one account catalogue read, no history request and no bank writes beyond explicit login/read-only catalogue protocol routes. Capture-only helper types remain private and uniquely named. No SMS, token setup, credential saving, external delivery or bank settlement claim is introduced.

## Verification

- PASS: `python3 scripts/check-feature-specs.py` read-only. All twelve feature contracts validate, with no explicit declared coverage gaps. This reports structural mappings, not executed Android tests.
- PASS: parsed the fragment and shared JSON; verified required IDs, one scene referencing the concrete `@Test` method, unchanged four-beat order, all four recorded beat anchors and SMS policy.
- PASS: applied current `instrument_fixture` in memory. Exactly one generated lifecycle rule, one `enterTest` and one `finish` finally wrapper; login interactions are transformed to capture wrappers. No checkout or test APK was created.
- Native-speed static budget remains below 175 seconds before runtime overhead: explicit reading holds total 48 seconds; opening/ending total 11 seconds; five ordinary on-camera clicks total 25 seconds; at most fourteen bounded swipes total 78.4 seconds, including each 600 ms gesture. Total scripted pacing is 162.4 seconds at that maximum. Parent must measure screenshot/render/synchronization overhead and actual framing; this is not a measured recording duration.

## Shared fix request

Shared `video-scripts.json` retains accounts excerpt `eventType=tap`, `match=balance-privacy`, scenario 1. The current wrapper records `action=live-balance-privacy`; website `process-media.py:218` matches action/cue by exact equality. That selector cannot match this scene.

Parent should change the accounts excerpt to `eventType=hold`, `match=accounts-02-balances-hidden`, keeping scenario 1 and its existing seven-second excerpt; alternatively retain `eventType=tap` and use `match=live-balance-privacy`. This existing request is already recorded in the fragment. Shared files remain untouched.

## Limits and ownership

Only this report was written. No production app, translation, existing app test, shared helper/JSON, website or other chapter was edited. No Gradle, Kotlin compilation, Android instrumentation, emulator/device access, APK installation, bank request, commit or push was performed. No rendered Markdown, screenshot or finished-video inspection was performed. Parent owns fragment merging, compilation, explicit-emulator rehearsal, native-speed duration/framing verification and final video generation. Source agreement and fictional fixtures do not prove live-bank compatibility.
