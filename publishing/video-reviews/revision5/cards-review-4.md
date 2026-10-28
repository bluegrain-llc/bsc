# Cards — independent review and fix, cycle 4 of 5

Result: **0 new verified findings.** Reviewed current chapter against current Android source, contracts and mapped test assertions. No source fix required; owned JSON and Kotlin fixture remain byte-for-byte unchanged. No edits to other chapters or shared files.

## Evidence inspected

- `AGENTS.md`, repository rule index, `README.md` current scope, native completion work, build and website handoff boundaries, and `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md`, cards Behavior/Invariants/Entry Points/Test Places, account layout rows for linked and other cards, corresponding glossary terms and accounts flow boundary/entry transitions. Cards remains explicitly unmigrated; no new pilot is being accepted.
- Owned `chapters/cards.json`, shared `scripts/capture/video-scripts.json` global rules/chapter schema/overview, `ShowcaseCardsChapterTest.kt`, shared pacing/lifecycle helpers, preparation transformations and recording budget.
- Production `ui/LiveCardsUi.kt`: compact previews and artwork, status, holder, identifier disclosure, permanent four-digit PAN masking, separate sensitive clipboard actions, Hide/cleanup, unavailable-services content and official/loss action dialogs.
- Production `ui/LiveBankScreen.kt`: card entry and metadata loading, selected-card and management branches, list reset on management/Back, and toolbar return handling.
- Production `network/LiveCards.kt`: exact account linkage, catalogue route methods, debit metadata behavior, explicit holder/identifier/full-number fields and four-digit masks. Checked fake transport/client/device and shared Spanish theme/login/keyboard helper signatures against current definitions.
- Mapped `LiveCardsScreenTest` assertions, particularly `cardServicesExplainUnavailabilityWithoutAdministrationRequests`, `cardClipboardSurvivesAnAppSwitchWhileDetailsHideAgain`, and `panIdentifiersStayMaskedWhenCardDetailsAreOpened`. Also read `CardDisclosureTest.disclosureKeepsIdentifiersSeparateAndNeverReconstructsMaskedNumbers`. These are source evidence; Android/JVM tests were not executed.

## Semantic conclusions

1. Quiet setup signs into a standalone fictional client, waits for catalogue/context reads, positions the linked preview and verifies full readable bounds before visible capture starts. The preparer preserves the unqualified setup-only scroll.
2. The real UI shows holder before disclosure; the recording correctly holds status/mask and holder separately for eight seconds each. Show details exposes the separate identifier/copy controls, while the number remains masked. Clipboard assertions verify exact supplied identifier/PAN and sensitive marking on supported Android. Hide verifies clipboard removal and hides copy controls.
3. Manage card opens production `UnavailableCardServices`, with a twelve-second global hold. The recording checks the no-request explanation and shows official-channel/loss choices without opening either dialog or external app. It does not claim the detailed urgent guidance is already shown. No unsupported operation, history, payment or bank outcome is invented.
4. Transport permits only explicit setup/catalogue/context reads and records/rejects unexpected routes, including failures that optional-read code could catch. Exact request-list equality covers the visible journey. Toolbar Back returns to masked details and an empty clipboard.
5. Existing scenario and beat count/order, user-focused goal, and overview copy-number tap anchor remain valid. No replacement/addition mapping needed in this cycle.

## Exact scene and validation

- Chapter/beat: `cards` / `cards-01`.
- Scene: `ShowcaseCardsChapterTest#maskedDetailsCopyAndUnavailableServices`; `quietSetup=true`, `requiresSmsAutofill=false`.
- **PASS:** `python3 scripts/check-feature-specs.py` — 12 contracts, cards explicitly unmigrated, zero explicit declared coverage gaps. This validates structure and named targets, not runtime assertions.
- **PASS:** read-only Python checks for owned JSON schema/count/order, existing `@Test` binding, global twelve-second help pacing and overview anchor.
- **PASS:** current preparer imported with `python3 -B`; fixture transformed entirely in memory. Verified one lifecycle rule, test entry and finish wrapper; quiet preview scroll remains unwrapped; visible swipe wrapper and four explicit eight-second holds remain intact. No capture checkout generated.
- Unchanged JSON SHA-256: `2041957a2ef64dd0a6d3e3bb60ae29fb66c379507158fb988aadf1ce59a0f2d7`.
- Unchanged Kotlin SHA-256: `519cedace4b5c3d122864447dce096b5b12ff7b62c67b90c52897c9ec32e83b7`.

## Parent handoff and limits

No new shared fix request. Parent must merge the owned fragment into the shared policy, retain scenario 1 and `live-card-copy-number` overview anchor, compile the exact scene, rehearse it, inspect rendered visibility and measure native-speed duration before recording.

Static pacing is 112 seconds fixed plus 5.6 seconds per visible swipe, excluding screenshot/synchronization overhead. Ten-swipe guard permits 168 seconds before overhead. Current runner defaults to 165 seconds and caps its configurable budget at 170 seconds. This is an unmeasured runtime limit, not a verified overrun; the approximate 175-second brief is not evidence that it fits. Parent rehearsal must settle actual fit without speeding playback.

No Gradle, emulator/device action, APK install, bank access, commit, push, website edit or recording performed. No rendered Markdown/Android inspection claimed; no new linked pilot accepted. No claim of real account compatibility or successful external-channel delivery. No translations changed. Only this report was written.
