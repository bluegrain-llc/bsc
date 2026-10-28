# Accounts — independent review and fix, cycle 1 of 5

Scope: current accounts fragment and capture-only fixture. No production changes, app test changes, shared helper edits, website edits, Gradle, device/emulator calls, bank contact, installs, commits, or agents spawned.

## Evidence inspected

- Root AGENTS.md; README Current scope, Native completion work, Website and public distribution, Integration boundaries; feature-specs/README.md; feature-specs/ui/README.md; repository audit-ui-contracts SKILL.md.
- accounts-and-history.md Behavior, Invariants, accounts flow, boundaries, Entry Points and Test Places; ui/layouts.md accounts and details; corresponding glossary semantics.
- Actual LiveBankScreen.kt: toolbar privacy (1089), catalogue (1125, 1266–1315), current detail actions (1330–1366), account parsing and background reads (470–495), formatting (1704–1713).
- LiveAccountTools.kt LiveAccountDetails: explicit number reveal/hide, copy and independent balance privacy; TokenBscHelp.kt compact TokenBscNotice; MobileBankClient.kt accountProducts; fixture signing/transport interfaces and SpanishTestTheme.kt helper signatures.
- Mapped LiveScreenTest methods accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions, loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls, directAccountHistoryRetainsFiltersUntilRefresh, normalLoginKeepsTokenRecoveryNoticeOnAccountsWithoutOpeningManagement. Read assertions; did not execute Android tests.
- Current accounts.json, entire global video-scripts.json, ShowcaseAccountsChapterTest.kt, prior ShowcaseExtraTest.accountsAndPrivacy, ShowcasePacing.kt, ShowcaseScript.kt, prepare-showcase-capture.py, capture-showcase.py. Read website process-media.py overview selection only to verify shared anchor compatibility.

## Findings and fixes

1. **Promised currency swipes could be skipped.** accounts-03 directed an up/down demonstration, but reveal returned immediately whenever its target was already displayed. Added explicit catalogue.showcaseSwipe(true) and showcaseSwipe(false) at fixture lines 161/168. Subsequent reveal still uses real wrapper gestures when needed. Updated direction to match; no fake scrolling or semantic jump introduced.
2. **Viewport-edge controls could satisfy reading targets.** reveal previously stopped on isDisplayed, which accepts partial visibility. This allowed a clipped History button to end navigation before its six/eight-second reading hold. Added private readable helper (106–116) comparing clipped and unclipped bounds, with one-dp rounding tolerance, and required complete target framing in reveal (118–124). Existing USD summary/action assertions remain. Rehearsal must still confirm complete visual framing on the parent’s chosen emulator.
3. **No-bank-request claim lacked complete evidence.** Existing final assertions checked summary/history/write routes but allowed repeated card or context reads; startup waited for only one card route and one of three context routes. Quiet setup now waits for all three card and all three context read routes, then snapshots every request. Exact list equality after privacy (158) and after all account browsing/disclosure (195–196) verifies no further requests. Unexpected routes still fail closed. This fixes capture assertion coverage, not a claimed production bug.

Current production behavior agrees with the chapter: currency-labelled cards, separate DOP/USD balances, toolbar privacy, separate number disclosure, and explicit History loading. No obsolete currency tabs, nav-more, money confirmation dialog, token-code surface, SMS typing, or authentication footage required.

## Shared fix required from parent

**Verified overview anchor mismatch:** global video-scripts.json overview.excerpts accounts entry still selects eventType=tap, match=balance-privacy. Current fixture taps live-balance-privacy; ShowcasePacing.input currently emits tap coordinates without action. Website scripts/process-media.py lines 207–214 require exact action/cue matches and therefore cannot select this entry.

Exact small fix: change only the accounts overview selector to eventType=hold and match=accounts-02-balances-hidden; retain scenario=1, beforeSeconds=2, seconds=7. This stable hold already exists in the owned fixture. Parent may instead add shared tap action provenance and update the selector to live-balance-privacy, but both parts would be needed. No shared files edited here.

## Scene and caption mapping

- One scene retained: ShowcaseAccountsChapterTest#accountsOverviewPrivacyCurrenciesAndDetails; requiresSmsAutofill=false; quietSetup=true.
- accounts-01 Orient → same catalogue orientation.
- accounts-02 Privacy → same hide/reveal demonstration, stronger request evidence.
- accounts-03 Separate currencies → same current live currency cards, guaranteed gesture events and stricter framing.
- accounts-04 Scroll and details → same detail summary, deliberate full fictional number disclosure/remasking, Transfer/Pay/History reading; History never opened.
- No scene/beat IDs, count, order, titles, or goal changed. No localized website captions require substantive remapping. Fragment notes record changes and shared request.

## Verification and limits

- PASS: python3 scripts/check-feature-specs.py (read-only); all references validated, 12 features, zero declared coverage gaps. This is structural evidence only.
- PASS: parsed fragment schema, exact accounts-01..04 order, single scene binding, quiet setup and global SMS policy.
- PASS: applied current prepare-showcase-capture.py instrument_fixture in memory; one lifecycle rule, one enterTest, one finish-finally; both explicit swipe calls retained. No disposable checkout written.
- Checked cached Compose 1.7.6 API jar with javap: getBoundsInRoot/getUnclippedBoundsInRoot exist. This is API inspection, not Kotlin compilation.
- Deliberate holds remain 48 seconds plus shared opening/ending, normal click pacing and bounded swipe pacing. No additional long journey or scene split introduced; native runtime below the recorder deadline still requires parent measurement.
- No Kotlin compilation, Android execution, emulator/device interaction, rendered Markdown acceptance, screenshot review or video regeneration performed. Parent owns compilation, rehearsal, recorder framing/duration, final merge and videos. No live-bank or owner-account compatibility claim.

Result: three owned capture/evidence issues fixed; one exact shared overview correction requested. Cycle 1 complete within ownership.
