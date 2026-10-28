# Cards — independent review and fix, cycle 5 of 5

Result: **0 verified findings.** Current chapter agrees with inspected production UI and source assertions. No changes required in `chapters/cards.json` or `scripts/capture/ShowcaseCardsChapterTest.kt`. Only this report was written.

## Scope and evidence

- Read `AGENTS.md`, supplied repository rule index, `README.md` current scope/native completion/website boundaries, and `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md` and cards Behavior, Invariants, Entry Points and Test Places. Checked account layout entries for linked-card previews/other cards, corresponding glossary definitions, and accounts flow transitions into the cards boundary. Cards remains explicitly outside the linked-flow pilot.
- Read current owned fragment, full shared `scripts/capture/video-scripts.json`, dedicated fixture, pacing/lifecycle helpers, capture preparation transformation, and recorder budget checks.
- Inspected actual `ui/LiveCardsUi.kt` composables: compact preview/artwork; bank-supplied status and holder; identifier disclosure; separate identifier/number copying; permanent four-digit number masking; sensitive clipboard marking and cleanup; unavailable-services screen and official/loss action dialogs.
- Inspected `ui/LiveBankScreen.kt` card entry/metadata loading, management branch, toolbar Back and list-position reset; `network/LiveCards.kt` catalogue routes, verified account linkage, bank-field extraction and debit metadata behavior. Checked current fixture login/theme/keyboard helpers and client/security interface signatures.
- Read mapped `LiveCardsScreenTest` source, including `cardServicesExplainUnavailabilityWithoutAdministrationRequests`, `cardClipboardSurvivesAnAppSwitchWhileDetailsHideAgain`, `panIdentifiersStayMaskedWhenCardDetailsAreOpened`, and optional-read cases. Read `CardDisclosureTest.disclosureKeepsIdentifiersSeparateAndNeverReconstructsMaskedNumbers`. These were source inspections, not executed Android/JVM tests.

## Review conclusions

1. Quiet login uses standalone fictional transport, saved-login and token-store fakes. Setup waits for the catalogue and three read-only transfer-context preloads, positions the linked debit preview and checks fully readable bounds before visible capture. The setup-only unqualified scroll survives the preparer's interaction transformation.
2. Visible order matches production: open linked preview; hold status/masked artwork eight seconds; scroll to and hold supplied holder eight seconds; Show details; copy exact identifier and supplied full number separately. PAN stays absent from visible/accessibility semantics. Sensitive clipboard assertions verify the supplied values. Hide details clears the app-owned clipboard and removes both copy controls.
3. Manage card opens actual `UnavailableCardServices`, held twelve seconds by global pacing. The fixture checks the no-request explanation and shows official-channel/loss-report choices for eight seconds. It does not claim to show the dialogs' full urgent guidance or to open an external channel. Toolbar Back returns to masked details with clipboard still empty.
4. Transport rejects and retains unexpected routes, including errors optional reads might swallow. Exact request-list equality covers the visible journey, so administration, history, payment or other extra reads/writes cannot silently pass. No fake result screen or invented card operation is used.
5. Single scenario/beat and their ordering remain suitable for existing captions. User-focused goal and overview copy-number tap anchor remain valid. No old-to-new mapping change needed this cycle.

## Exact scene and checks

- Chapter `cards`; beat `cards-01`.
- Scene `ShowcaseCardsChapterTest#maskedDetailsCopyAndUnavailableServices`; `quietSetup=true`, `requiresSmsAutofill=false`.
- PASS: `python3 scripts/check-feature-specs.py` — 12 features; cards explicitly unmigrated; zero explicit declared coverage gaps. Structural/target validation only.
- PASS: read-only Python checks for required JSON fields, unchanged one-scene/one-beat identity/order, concrete `@Test` binding, twelve-second help pacing, and scenario-1 `live-card-copy-number` overview anchor.
- PASS: `python3 -B` imported current preparer and transformed fixture entirely in memory. Verified one lifecycle rule, one test-entry/finish wrapper, preserved quiet preview scroll, direct click/swipe wrappers and four explicit eight-second holds. No generated checkout or compiled artifacts created.
- Unchanged JSON SHA-256: `2041957a2ef64dd0a6d3e3bb60ae29fb66c379507158fb988aadf1ce59a0f2d7`.
- Unchanged Kotlin SHA-256: `519cedace4b5c3d122864447dce096b5b12ff7b62c67b90c52897c9ec32e83b7`.

## Parent handoff and limits

No shared code fix requested. Parent still owns fragment merge, compilation, rehearsal and recording. Preserve scene/beat order and overview anchor when merging.

Runtime fit remains unmeasured: fixed scripted pacing is about 112 seconds plus 5.6 seconds per visible swipe, excluding screenshots/synchronization. Ten-swipe guard allows about 168 seconds before overhead; current recorder defaults to 165 seconds and allows at most 170. Rehearsal must establish actual swipe count, full visibility and duration; static review does not establish a budget violation or successful fit.

No Gradle, emulator/device action, APK install, bank access, commit, push, agent spawning, website edit or video recording performed. No rendered Markdown/Android inspection claimed; no new linked pilot accepted. No claim of owner-account compatibility, successful external contact or completed bank operation. No production code, translations, shared helpers, other chapters or existing app tests changed.
