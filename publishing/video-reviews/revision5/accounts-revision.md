# Accounts chapter — initial revision

Initial full-chapter revision completed. This assignment does not run the parent's five independent review/fix cycles or remake videos. No agents spawned, Gradle/build/device/emulator commands run, APKs installed, commits created, bank contacted, or files outside assigned ownership edited.

## Owned outputs

- `/extra/dkropachev/bsc-video-revision5-work/chapters/accounts.json`
- `/extra/dkropachev/bsc/scripts/capture/ShowcaseAccountsChapterTest.kt`
- This report.

Scene: `ShowcaseAccountsChapterTest#accountsOverviewPrivacyCurrenciesAndDetails`, a concrete `@Test` in the capture-only source. `requiresSmsAutofill=false`, `quietSetup=true`. Single-scene count, chapter ID, four beat IDs, beat titles, and beat order preserved.

## Inspected evidence

- `AGENTS.md`; `README.md` current scope, authenticated account presentation, website/Android publishing boundary, login/token updates; `TRANSLATIONS.md` (no production copy/resources changed).
- `.agents/skills/audit-ui-contracts/SKILL.md`; `feature-specs/ui/README.md`; accounts/detail semantic tables and generated graph in `feature-specs/ui/layouts.md`; accounts flow, Behavior, Invariants, Entry Points and Test Places in `feature-specs/accounts-and-history.md`.
- Actual `LiveBankScreen.kt` toolbar, lazy catalogue, token notice, account-card/history actions, balance card, selected-account detail/actions, and read/preload state; `LiveAccountTools.kt` independent number disclosure/copy; `AccountPicker.kt` display labels; `TokenBscHelp.kt` actual compact notice.
- `MobileBankClient.kt` account parsing, session/owner identity and public/private login; `LiveTransferOptionsCache.kt` background read routes; `LiveCards.kt` read-only catalogue requests; saved-login/token-store interfaces and locale formatting.
- Mapped tests and assertions: `LiveScreenTest.accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions`, `loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls`, `directAccountHistoryRetainsFiltersUntilRefresh`; `MobileBankClientTest.actualAccountArrayUsesAvailableBalanceAndSeparateCurrency`, `failedAccountReadNeverSeedsDemo`.
- Entire shared `scripts/capture/video-scripts.json` policy/chapters/overview; owned fragment; `ShowcaseExtraTest.kt`, `ShowcaseMoneyUxTest.kt`, `ShowcaseSmsSettingsTest.kt`, `ShowcasePacing.kt`, `ShowcaseScript.kt`; current `SpanishTestTheme.kt` fixture-helper signatures; preparation lifecycle injection and recorder budget in `scripts/prepare-showcase-capture.py` / `scripts/capture-showcase.py`.

## Concrete discrepancies and fixes

1. Old scene `ShowcaseExtraTest#accountsAndPrivacy` enters `DemoActivity`, taps `USD`/`DOP` tabs and uses `balance-privacy`. Those interactions describe the offline demo, whereas the current live home uses `live-balance-privacy` and a mixed catalogue of individually currency-labelled account cards (`LiveBankScreen.kt`, authenticated toolbar and `itemsIndexed(accounts)` block). Replaced the entire scene with actual live composables and standalone fake `MobileBankClient` configuration.
2. Beat `accounts-01` now shows current account heading, Transfer/Pay above catalogue, and fictional first-account identity/available funds. Quiet fixture login completes before `showcaseBeat` starts exportable footage. Saved access and token stores are injected private inert implementations, so this scene cannot use saved owner credentials/token data.
3. Beat `accounts-02` now toggles current toolbar control, asserts actual displayed balance disappears/reappears, and checks separately masked account digits remain unchanged. Hides all composed DOP/USD amount nodes rather than claiming number privacy and balance privacy are one switch.
4. Beat `accounts-03` mapping: old `tap USD tab → tap DOP tab` becomes `swipe to USD account card → swipe back to DOP card`. Exact fictional balances remain separate (`DOP 1500.25`, `USD 75.01`), with readable currency labels, identity and direct History entries. Six-second holds retained. This is the substantive localized-caption change; caption must describe reading separate account cards rather than selecting a tab.
5. Beat `accounts-04` now opens actual DOP details, reads name/balance/currency and independently masked number, deliberately reveals/remasks fictional number, then frames Transfer/Pay/History actions. Eight-second summary/action holds and five-second disclosure hold. No History tap: assertions prove detail entry itself requests no history.
6. Original scene has almost no behavioral assertions and a bare sleep. Replacement checks amount/currency/identity, balance visibility, separate number masking, explicit disclosure, current account actions, one account catalogue read, no transaction-history read and no banking writes. Read-only card catalogue POST is explicitly distinguished from banking writes.
7. New transport allowlists exact HTTP method/path combinations and fails every unexpected route. A separate unexpected-route log is asserted empty even if a background read exception is handled by production UI. Public/private sessions, owner/device IDs, credentials and both account records are fictional. Empty card lists and transfer-context preload data are actual protocol responses, not replacement UI/result screens.

Account/detail contracts agree with the inspected current UI for the recorded happy path. No linked contracts or production UI need editing for this replacement. This is bounded scenario agreement, not a comprehensive audit of unrelated failure/session/reconciliation branches.

## Capture behavior and budget

All visible taps/swipes use `.showcaseClick` / `.showcaseSwipe`; beat holds use `showcaseBeat`. Login text uses `.showcaseTextInput` under the existing quiet-setup whitelist. `openFixtureLogin` remains the uninstrumented shared setup helper. No SMS challenge, typing of SMS codes, biometric dialog, consent dialog, token activation/code display, money authorization, fabricated result or recipient-delivery claim occurs.

Private nested helper names belong only to this class. Existing preparation recognizes exact `class ShowcaseAccountsChapterTest {` marker and supplies start/finish lifecycle. No cleanup changes SMS preference; parent's lifecycle retains/restores SMS configuration.

Static pacing ceiling is 144 seconds plus dispatch/setup overhead: at most 12 bounded swipes × 5 seconds, 5 taps × 5 seconds, 48 seconds explicit holds, 5 seconds opening and 6 seconds ending under current shared timing. Typical scroll count should be lower. Parent must verify native-speed runtime remains below the recorder's 175-second instrumentation timeout, and verify visible framing, before recording. Existing caption-level reading holds are retained or expanded; no speedup requested.

## Verification performed

- `python3 scripts/check-feature-specs.py`: passed, 12 indexed features, zero explicit structural coverage gaps. Tool explicitly executes no Android tests/bank requests; this does not prove semantic completeness.
- `git diff --check`: passed for tracked changes. New owned Kotlin source separately inspected for whitespace and source/method agreement.
- Read-only Python checks: fragment parses as JSON; chapter/beat IDs, order, single-scene count and SMS flags valid; exact class/`@Test` method exists; new test contains no direct visible `performClick`, `performTouchInput`, `performTextInput` or `performTextReplacement` calls.
- Source-level signature checks against existing helpers/interfaces and current composable tags completed.

No compilation/instrumentation/rehearsal/video rendering performed, per assignment. Rendered Markdown and Android screen framing were not inspected. No claim of bank compatibility or completed five-review sequence.

## Exact parent/shared follow-up

1. Merge owned chapter fragment into shared `scripts/capture/video-scripts.json`, regenerate `VIDEO-SCRIPTS.md`, and include this capture-only Kotlin class in preparation as usual.
2. Shared overview excerpt for `chapter=accounts`, `scenario=1`, `eventType=tap`: replace `match="balance-privacy"` with `match="live-balance-privacy"`. Current new scene emits the latter. Scenario number stays 1; keep current excerpt duration unless reviewed footage suggests another anchor.
3. Update localized website caption for `accounts-03` if it currently promises tapping currency tabs; new footage truthfully reads/swipes separate DOP/USD account cards. Other four beat IDs/titles/order remain usable.
4. Parent runs compilation, rehearsal, five separate-agent review/fix cycles and final capture/verification. If framing assertions fail, adjust only this capture scenario/data/pacing within current production UI; do not alter production behavior or substitute a fake surface.

No shared helper or production fix required by this revision.
