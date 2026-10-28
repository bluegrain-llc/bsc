# Accounts — independent review and fix cycle 5 of 5

Result: **0 new verified chapter findings.** No changes required to the owned JSON fragment or capture test. No findings invented to meet a quota. This report is the only file written during this cycle.

## Scope and evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, native completion, website/public distribution, build/integration and security boundaries; `feature-specs/README.md`; `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read affected `accounts-and-history.md` Behavior, User Flows, Invariants, Entry Points and mapped Test Places. Compared the accounts/details layout tables and linked account/privacy/number/actions semantics with the actual implementation.
- Current `/extra/dkropachev/bsc-video-revision5-work/chapters/accounts.json` and shared `scripts/capture/video-scripts.json` policy, pacing, scene and overview definitions.
- Actual production `LiveBankScreen.kt`: catalogue loading and selection, card/context background reads, toolbar privacy, home Transfer/Pay ordering, repeated currency-labelled cards, per-card History, details balance and action group. Also `LiveAccountTools.kt` number masking/disclosure/copy; `TokenBscHelp.kt` compact notice; `LiveCards.kt` deposit classification; `MobileBankClient.kt` account parsing and history request boundaries; `LiveTransferOptionsCache.kt` three read-only preload routes.
- Mapped tests inspected: `LiveScreenTest.accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions`, `loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls`, `directAccountHistoryRetainsFiltersUntilRefresh`; `MobileBankClientTest.actualAccountArrayUsesAvailableBalanceAndSeparateCurrency`, `failedAccountReadNeverSeedsDemo`, `expiredSessionBlocksFurtherAccountReads`.
- Capture implementation: complete `ShowcaseAccountsChapterTest.kt`, `ShowcasePacing.kt`, `ShowcaseScript.kt`, relevant `prepare-showcase-capture.py` transformations, and existing `SpanishTestTheme`/login/keyboard helper signatures. Read website `process-media.py` overview matcher to verify the existing shared handoff request; no website edits.

## Scene and beat review

Exact scene remains `ShowcaseAccountsChapterTest#accountsOverviewPrivacyCurrenciesAndDetails`, with `requiresSmsAutofill=false` and `quietSetup=true`.

1. `accounts-01` Orient: authenticated live catalogue using fictional transport; home Transfer/Pay precede account cards. DOP balance formatting follows current display locale. First visible authored hold starts after quiet fixture authentication and initial optional read dispatches.
2. `accounts-02` Privacy: actual `live-balance-privacy` toolbar action, five-second hidden/revealed holds, separate account mask retained. Assertions reject visible formatted DOP/USD values while hidden and compare the complete request snapshot after toggles.
3. `accounts-03` Separate currencies: real wrapper swipes to USD and back to DOP, not obsolete currency tabs; names, masked identifiers, own balances and currency labels asserted. Fully readable USD History target guards against edge-only visibility; explicit swipe recorded in both directions. Six-second currency holds remain.
4. `accounts-04` Scroll and details: actual DOP card opens account details, not history. Current masked number explicitly revealed then hidden through `live-account-reveal`; five-second full-number hold and eight-second summary/actions holds remain. Wrapper swipes reveal the existing Transfer, Pay and History controls. No history action or operation submission occurs; final assertions require one account catalogue request, no history request, no additional requests, and no unexpected routes.

One scenario and four beat IDs, titles and order preserved. No replacement/addition mapping needed this cycle. All identities, balances, credentials and device/client values are fictional; the real composables/client parse fixture responses. The transport rejects every unlisted method/path. Saved access and token persistence fail if unexpectedly invoked. No SMS, consent dialog, bank result screen, biometric screen or financial result is claimed by this chapter.

## Validation performed

- `python3 scripts/check-feature-specs.py` — passed; 12 feature specs and linked references validated, zero explicit declared gaps. This is structural evidence, not execution of mapped tests.
- Python read-only check of the owned fragment — passed required chapter keys, preserved beat IDs/order and exact existing `@Test` scene binding.
- Ran `instrument_fixture` on the owned Kotlin source in memory only — passed one lifecycle rule, one test entry, finish-before-teardown wrapper and interaction rewriting. Generated no checkout and wrote no shared files. Existing shared login support is instrumented by parent preparation, so setup interactions remain quiet before the first authored hold.
- Static worst-case authored pacing is approximately **162.4 seconds**, including all 14 permitted swipes, five clicks, 48 seconds of explicit beat holds, opening and ending holds, but excluding synchronization/render delays. Parent must measure actual native-speed footage against the approximately 175-second budget; this estimate is not a runtime result.

## Shared-fix request retained

The unchanged shared policy still selects the accounts overview excerpt with `eventType=tap`, `match=balance-privacy`. The owned scene emits `action=live-balance-privacy`; the website assembler matches action/cue by exact equality (`bsc-pages/scripts/process-media.py`, overview selection). Parent should update that shared entry to `eventType=tap`, `match=live-balance-privacy`, preserving scenario 1 and timing, or use the already-authored `eventType=hold`, `match=accounts-02-balances-hidden`. The fragment already records this request. This is an existing shared handoff issue, not a new owned defect; shared policy/website files remain untouched.

Parent must merge the accounts fragment before preparation: current shared chapter still references the legacy `ShowcaseExtraTest#accountsAndPrivacy` scene. Parent owns shared merging, compilation, rehearsal and recording.

## Limits

No Gradle, APK build/install, emulator, device, live bank, commit, push, additional agent or external message used. Kotlin compiler correctness, actual screenshots/framing, visual hold readability, runtime duration and final videos remain unverified here and require parent checks. Reviewed maintained Markdown source tables and flow rows; no rendered Markdown/UI inspection performed, and no new pilot accepted. No production, translation, contract, website or other chapter files changed.
