# Cards — independent review and fix, cycle 2 of 5

Result: **0 new verified findings.** Current cards fragment and capture fixture agree with the inspected Android implementation. No source changes needed. One scenario, one beat (`cards-01`), and their order remain unchanged.

## Evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, native completion limits, website ownership/publishing handoff and fake/live integration boundaries; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md`, cards Behavior/Invariants and declared test mappings, accounts/card glossary and layout rows, and the accounts flow's card boundary/preview transitions. Cards remains an explicit unmigrated boundary; no new pilot contract was accepted.
- Complete current owned `chapters/cards.json`, complete shared `scripts/capture/video-scripts.json`, and `ShowcaseCardsChapterTest.kt`. Checked global SMS, quiet-login, timing, card action rules and cards overview anchor against the owned scene.
- Actual `ui/LiveCardsUi.kt`: compact preview, bank-supplied artwork/status, holder and identifier separation, reveal/hide, separate sensitive copy actions, permanently masked PAN, clipboard timeout/hide/dispose behavior, unavailable-services page and official/loss buttons. `CardOfficialAction` keeps further channel/urgent prose inside its dialog; current scene claims to show the choices, and does not claim to open those dialogs or contact a channel.
- Actual `ui/LiveBankScreen.kt`: optional catalogue/metadata reads, exact card selection, management entry, toolbar Back and list reset. `LaunchedEffect` includes `cardManagement`, so returning from unavailable services resets the list to its top; the suspected stale-scroll return was not a finding.
- Actual `network/LiveCards.kt`: explicit bank identity linkage, catalogue parsing, four-digit masking, independently supplied holder/identifier/full PAN, and debit metadata behavior. Chosen debit fixture does not require credit detail/payment-context reads.
- Mapped `LiveCardsScreenTest.kt` assertions, including unavailable services, sensitive copy/hide lifecycle, PAN-shaped identifiers, independent preview targets, credit/privacy/history, quiet optional failures and verified statement relationships. Read `CardDisclosureTest.disclosureKeepsIdentifiersSeparateAndNeverReconstructsMaskedNumbers`. Also inspected shared `SpanishTestTheme`, login and keyboard helper signatures.
- Shared `ShowcaseScript.kt`, `ShowcasePacing.kt`, preparation transformations and recorder deadline handling. No shared files were edited.

## Review conclusions

- Quiet setup authenticates using standalone fictional configuration, no saved access and an empty fake token store. It waits for catalogue/context reads, positions the fully readable linked preview before the first visible wrapper and leaves login outside scene markers.
- Current fixture explicitly holds displayed status/mask for eight seconds before holder scrolling. Holder is fully readable before its separate eight-second hold. These cycle-1 fixes remain present.
- Reveal copies the exact supplied identifier separately from the exact supplied PAN. UI text/content-description assertions retain the four-digit mask, clipboard checks verify sensitive marking on supported Android, and explicit Hide verifies clipboard clearing and removal of copy actions.
- Management opens production `UnavailableCardServices`, holds its explanation through the global twelve-second rule, then reads the actual official/loss choices for eight seconds. It sends no administration request or external-channel action. Exact request-list comparisons and the transport's separately recorded unexpected-route failures cover silent optional-read catches too.
- Toolbar Back returns production card details with disclosure hidden and clipboard empty. No history, payment, activation, block, loss/theft report or travel request is claimed.
- Coverage intentionally stays within this existing read-only scenario. It does not claim credit-balance/history/payment, statements, actual external-channel delivery, real bank compatibility or rendered proof from tests that were merely inspected.

## Exact scene and validation

- Scene: `ShowcaseCardsChapterTest#maskedDetailsCopyAndUnavailableServices`.
- Chapter/beat: `cards` / `cards-01`; `quietSetup=true`; `requiresSmsAutofill=false`.
- **PASS:** `python3 scripts/check-feature-specs.py` — 12 features validated, cards explicitly unmigrated, no explicit declared coverage gaps. Structural success does not establish semantic/runtime coverage.
- **PASS:** read-only Python checks of JSON schema fields, stable chapter/beat/scenario counts, real named `@Test` binding, production tags, privacy/request assertion presence and the global `live-card-copy-number` overview tap.
- **PASS:** imported preparation code with `python3 -B` and transformed this fixture in memory. Verified lifecycle insertion, test entry, `finally { ShowcaseScript.finish() }`, preserved unqualified quiet-setup scroll, wrapped visible interactions and all four eight-second holds. No generated checkout or test source was written.
- Static pacing model: **112 seconds fixed**, plus approximately **5.6 seconds per visible swipe**. Ten-swipe ceiling yields 168 seconds before screenshot/synchronization costs and quiet-setup/instrumentation time. This remains an unmeasured timing limit, not a verified overrun or proof that the runner's default 165-second deadline passes. Parent must measure actual native-speed runtime and swipe count.
- No Gradle, Kotlin compilation, emulator/device action, APK installation, bank access, commit, push or recording performed. No translations/resources changed. No rendered Markdown or Android visibility verification claimed; this review did not introduce or accept a new pilot layout/flow.

## Parent handoff

No new shared fix requested. Shared policy still contains its pre-merge cards scene; parent should replace that entry with the owned fragment, retaining scene index 1, the `live-card-copy-number` overview tap and existing card pacing rules. Compile/rehearse the exact dedicated method, check native timing within recorder limits, and record afterward. All timing/UI rendering claims remain subject to that parent validation.

Only this report was written during cycle 2. Owned JSON and Kotlin fixture were preserved; other agents' work was left intact.
