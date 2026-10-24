# Cards — independent review and fix, cycle 1 of 5

Result: **2 capture-contract findings, both fixed**. One scenario, its existing method, and beat `cards-01` remain unchanged in count and order. No production UI defect is claimed.

## Evidence inspected

- Repository `AGENTS.md`, `README.md` current scope, website handoff and integration boundaries; `feature-specs/README.md`; refreshed private repository rule index and applicable detailed guidance. The startup refresh failed, but the required manual `dk-config refresh` succeeded. Its lifecycle entry/completion ran successfully; completion reported deferred updates with no update payload.
- `.agents/skills/audit-ui-contracts/SKILL.md`, `feature-specs/ui/README.md`, accounts layout/card boundary rows in `feature-specs/ui/layouts.md`, corresponding glossary definitions, and the accounts flow in `feature-specs/accounts-and-history.md`. Cards remains an explicit unmigrated journey boundary, not a fully modeled pilot journey.
- Complete owned `chapters/cards.json`, complete global `scripts/capture/video-scripts.json`, pacing/lifecycle wrappers, capture preparation transformation and recording deadline handling.
- Actual `LiveCardsUi.kt`: compact previews; bank-supplied status and holder; separate identifier disclosure/copy; permanently masked visible PAN; sensitive clipboard behavior; hide/dispose cleanup; unavailable-services explanation and official-channel/loss-report buttons. Followed `LiveBankScreen.kt` card selection, optional metadata reads, list reset and management/Back branches.
- `network/LiveCards.kt` catalogue parsing, exact relationship matching, independent number/identifier/holder fields and debit detail behavior. The chosen linked debit fixture needs no extra detail request, credit-payment context or financial authorization.
- Mapped tests in `LiveCardsScreenTest.kt`, especially `cardServicesExplainUnavailabilityWithoutAdministrationRequests`, `cardClipboardSurvivesAnAppSwitchWhileDetailsHideAgain`, `panIdentifiersStayMaskedWhenCardDetailsAreOpened`, and linked statement navigation; `CardDisclosureTest.disclosureKeepsIdentifiersSeparateAndNeverReconstructsMaskedNumbers`; shared fixture locale/login helper signatures. Compared assertions with the dedicated capture fixture rather than assuming declarations prove execution.

## Findings and fixes

### 1. Exported opening did not guarantee its promised visible preview

The JSON requires the linked debit preview to be visible at the opening. Previously `launchCards` checked only `fetchSemanticsNodes().isNotEmpty()`, while the first visible `reveal` could scroll after `ShowcaseScript.begin()` had already emitted the opening hold. The account catalogue can compose a preview outside the visible viewport; existence therefore did not establish the requested entry frame.

**Fix:** `scripts/capture/ShowcaseCardsChapterTest.kt:105` positions the preview during quiet setup and asserts its complete readable bounds before the first visible wrapper. The setup-only `performScrollTo()` is an unqualified receiver call inside `with`; this matters because preparation rewrites qualified scroll calls into wrappers that start the scene. In-memory preparation verified that this setup call remains quiet while visible interactions keep their capture wrappers. Login remains outside the exported scene.

### 2. Eight-second status/artwork read lacked its own hold

Previously card entry checked `ACTIVA` only with `assertExists()`, followed by the ordinary 3.5-second navigation pause. The only subsequent eight-second hold came after scrolling to the holder. On a viewport requiring that scroll, the status/artwork could leave the screen before its promised eight-second read. The source did not enforce the stated reading sequence.

**Fix:** `scripts/capture/ShowcaseCardsChapterTest.kt:163` now asserts displayed status and four-digit mask, then holds `cards-01-status-and-masked-card` for eight seconds before any holder scroll. The separate holder hold remains eight seconds. `chapters/cards.json:16` now describes those distinct reading positions accurately; its notes record this review adjustment. This adds eight seconds of deliberate reading without adding a bank journey or changing scenario/caption indexing.

## Exact scene and retained assertions

- Chapter: `cards`; beat: `cards-01`.
- Scene: `ShowcaseCardsChapterTest#maskedDetailsCopyAndUnavailableServices`; `quietSetup=true`; `requiresSmsAutofill=false`.
- Retains actual production `LiveBankScreen` with standalone fictional signing/device configuration, private nested fake transport/login/token types and no real integration material.
- Retains identifier and full-number copy assertions, sensitive flag assertion on supported Android, full PAN absence from text/content descriptions, clipboard clearing on explicit Hide, unavailable-services page, official/loss choices without launching external apps, toolbar Back, and exact unchanged request-list checks. Unexpected routes are recorded and rejected even if an optional-read layer catches the exception.
- Retains overview tap anchor `live-card-copy-number`. Neither local copy action claims that the PAN becomes visible in the card UI.

## Validation and limits

- **PASS:** `python3 scripts/check-feature-specs.py` — 12 features validated; cards explicitly unmigrated; no tests or bank requests executed by this checker.
- **PASS:** read-only Python validation of JSON required fields, chapter/beat identity, single scene/method binding, production tag existence and global overview anchor.
- **PASS:** imported the current preparation module without bytecode writes and called `instrument_fixture` in memory. Verified lifecycle insertion, `enterTest`, `finally { finish() }`, preserved quiet setup scroll, wrapper rewriting of qualified interactions, and both distinct eight-second holds. No disposable checkout was generated.
- No Gradle, Kotlin compilation, emulator/device operation, APK installation, bank access, commit, push, website edit or video recording was performed. No UI resources changed; translation validation was not applicable to these capture-only changes.
- Rendered Android visibility and native-speed duration remain unverified here. The extra eight-second hold needs parent timing validation. With the current global rules, opening/ending and explicit holds plus seven taps contribute roughly 112 seconds; each visible swipe adds about 5.6 seconds before screenshot/synchronization overhead. The existing ten-swipe guard is a ceiling, not proof that the runner's default 165-second deadline will pass. Measure actual swipe count and complete native-speed runtime; do not speed up playback to hide overruns.
- No new pilot layouts/flows were added or accepted. Markdown contract tables were read as source; no rendered Markdown/UI audit is claimed. Fake-transport assertions do not prove owner-account bank compatibility, actual external-channel delivery or card administration support.

## Parent handoff / shared fixes

No shared implementation fix was verified as necessary. Merge the owned fragment into the shared policy, replacing the old `LiveCardsScreenTest` scene binding with the dedicated scene above. Preserve global `live-card-reveal` / `live-card-copy-id` pacing, the 12-second `live-card-manage` rule and `live-card-copy-number` overview anchor. Compile and rehearse this exact method, then measure the complete native-speed recording against the configured deadline before exporting. Parent owns shared policy, lifecycle preparation and final recording.

Only the two owned cards files and this report were edited. Other agents' files were left intact.
