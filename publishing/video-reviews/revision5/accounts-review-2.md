# Accounts — independent review and fix, cycle 2 of 5

Result: **zero new scene/test defects** verified. One stale fragment evidence note corrected. No capture-only Kotlin change warranted. Existing parent-owned overview selector mismatch remains verified.

## Scope and evidence

Reviewed current files afresh, tracing beats into production UI and declared assertions. Applied `.agents/skills/audit-ui-contracts/SKILL.md`; no production UI change requested.

- Read AGENTS.md, README.md current scope, native completion, website ownership, build and integration boundaries; feature-specs/README.md and feature-specs/ui/README.md.
- Read accounts-and-history.md Behavior, Invariants, Entry Points, Test Places and accounts flow; inspected accounts/details semantic layout tables and corresponding account, privacy, account-number, action, token-notice and boundary glossary entries.
- Inspected actual LiveBankScreen.kt loadAccounts (470–495), toolbar (1069–1115), lazy catalogue/list state (1118–1144), account cards/direct History (1240–1318), detail action group (1330–1366), bankAccountTitle/masking/liveMoney (1697–1713) and LiveBalanceCard (1744–1755).
- Inspected LiveAccountTools.kt LiveAccountDetails (49–82): separate number masking, reveal/hide, sensitive copy. Inspected TokenBscHelp.kt compact notice/status and settings-only active-token surface. No token setup or generated code appears in this chapter.
- Inspected MobileBankClient.kt accountProducts (525–544), tokenAccount, LiveCards.kt catalogue (104–131), fake signing/client interfaces, SpanishTestTheme.kt and its login/keyboard helpers, DisplayLocale and fixture formatting.
- Inspected mapped assertions in LiveScreenTest.accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions, loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls, accountRefreshRetryReplacesTheSelectedAccountWithItsFreshBankBalance and expiredBankSessionDuringHomeTokenStatusClosesPrivateUiAndKeepsMoneyGuard. Also inspected MobileBankClientTest.actualAccountArrayUsesAvailableBalanceAndSeparateCurrency and failedAccountReadNeverSeedsDemo. These tests were read, not executed.
- Read owned accounts.json and ShowcaseAccountsChapterTest.kt, full shared video-scripts.json, ShowcaseScript.kt, ShowcasePacing.kt and prepare-showcase-capture.py; compared obsolete ShowcaseExtraTest.accountsAndPrivacy. Read website process-media.py overview matching logic without editing it.

## Findings and fixes

### Zero new scene/test findings

Current four-beat chapter agrees with current production UI:

1. **accounts-01 / Orient:** authenticated live account catalogue, Transfer/Pay above currency-labelled cards, masked number and available DOP balance. Standalone fake client completes quiet login before the first showcaseBeat. No real connection/signing material needed.
2. **accounts-02 / Privacy:** live-balance-privacy toggles amounts while account-number masking remains independent. Five-second hidden/shown holds remain. Fixture snapshots every startup request and checks exact request equality after privacy.
3. **accounts-03 / Separate currencies:** real up/down showcaseSwipe calls browse separate USD and DOP cards; no obsolete demo currency tabs or cross-currency total. USD History must pass the full-bounds readability guard, then fixture checks name, amount, masked digits and currency before holding.
4. **accounts-04 / Scroll and details:** account click opens current details without fetching history. Explicit reveal shows only fictional full account number, then remasks it. Transfer, Pay and explicit History are checked before the final eight-second action hold. No operation, statement download or history read is fabricated or invoked.

Transport explicitly permits login and current catalogue/context reads, records rejected routes and fails on every unexpected route. Final request equality catches even otherwise permitted duplicate reads. No SMS typing, biometric shortcut, hidden token-code claim or unsupported bank result is involved. Previous cycle's fixes remain present.

### Metadata correction performed

`accounts.json` notes still claimed shared tap events omitted `action`. Current ShowcasePacing.input creates `.put("action",action)`, and showcaseClick passes its current control action. Corrected this statement, retained exact shared-selector request and added this cycle's review note. No beat direction, ID, title, order, goal, entry, schema field or scene binding changed. No localized caption remapping needed.

## Parent-owned shared correction

Still reproducible from current sources: global video-scripts.json `overview.excerpts` accounts entry selects `eventType=tap`, `match=balance-privacy`, but current live control emits `action=live-balance-privacy`. Website process-media.py selects exact action/cue equality and rejects missing authored anchors.

Preferred exact fix: set accounts excerpt `eventType=hold`, `match=accounts-02-balances-hidden`; retain `scenario=1`, `beforeSeconds=2`, `seconds=7`. Alternative now supported by current shared provenance: retain `eventType=tap` and set `match=live-balance-privacy`. No shared helper fix required for action provenance anymore. Shared files untouched here.

## Scene and verification

Scene unchanged: `ShowcaseAccountsChapterTest#accountsOverviewPrivacyCurrenciesAndDetails`, `requiresSmsAutofill=false`, `quietSetup=true`. One scene; accounts-01 through accounts-04 retain count/order and meaning.

- PASS: `python3 scripts/check-feature-specs.py` read-only. Twelve features validated; zero explicit declared coverage gaps. Structural output does not establish semantic completeness or executed test coverage.
- PASS: parsed owned fragment and full global policy; checked schema values, ordered beat IDs, exact scene binding, false SMS-autofill requirement and no manual-SMS policy.
- PASS: ran current prepare-showcase-capture.py `instrument_fixture` **in memory** for the scene; exactly one lifecycle rule, enterTest and finish-finally; explicit up/down swipes retained. No disposable checkout created.
- PASS: static explicit-hold total is 48 seconds, including eight-second detail/action reading. Shared opening/ending and native input/navigation pacing remain. No extra bank journey introduced. Static pacing estimate fits the requested budget, but recorder overhead, scroll count and viewport framing require parent rehearsal.

Only owned accounts.json and this report written. ShowcaseAccountsChapterTest.kt unchanged. No subagents spawned, Gradle, Android tests, devices/emulators, installs, bank access, commits, pushes or website/shared-file edits. No rendered Markdown acceptance, screenshot review, recording or Kotlin compilation performed. Parent owns merge, compilation, explicit-emulator rehearsals, measured runtime/framing and video regeneration. Review makes no live-bank compatibility claim.
