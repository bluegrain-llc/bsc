# Cards: initial revision

Completed the entire assigned cards chapter before review cycles. Only the owned cards fragment, new capture-only Kotlin test, and this report were written. No agents spawned; no commits, pushes, bank access, device commands, Gradle, APK installation or emulators.

## Inspected

- `AGENTS.md`; `README.md` current scope, Native completion work, website/public distribution and integration boundaries; `feature-specs/README.md`; `feature-specs/ui/README.md`.
- `.agents/skills/audit-ui-contracts/SKILL.md`, applied to semantic agreement. Cards remain an explicit unmigrated read-only boundary (`s-cards`) rather than a modeled administration journey. Inspected the account-linked-card layout rows and corresponding accounts-list/details boundary transitions.
- Full owned cards fragment and full `scripts/capture/video-scripts.json`, including quiet setup, global timing/rules and the overview's `live-card-copy-number` excerpt.
- `feature-specs/cards.md` Behavior/Invariants, implementation mappings and test mappings.
- Actual `LiveCardsUi.kt`: preview, artwork, `LiveCardDetails`, `CardBankDetails`, sensitive clipboard lifecycle and `UnavailableCardServices`; actual `LiveBankScreen.kt`: account catalogue, background card metadata/preloads, open-card, manage-card and toolbar Back branches.
- `LiveCards.kt`: explicit identifier/holder/PAN fields, catalogue provenance and account-ID linking; `LiveTransferOptionsCache.kt` background routes; `MobileBankClient.kt` fake-login/account-read signatures.
- `LiveCardsScreenTest.kt`, especially `cardServicesExplainUnavailabilityWithoutAdministrationRequests`, PAN masking, clipboard, linked-product and optional-read cases; `CardDisclosureTest.kt`; relevant `LiveCardsTest.kt` identity/catalogue cases.
- Capture preparation lifecycle/interactions, `ShowcaseScript.kt`, `ShowcasePacing.kt`, existing capture examples, `SpanishTestTheme.kt` navigation/theme helpers, token/saved-login interfaces, and Spanish resource call sites. Resources were read, not edited.

## Findings and fixes

1. Existing cards direction mostly reflected current read-only UI, but “authenticated cards” did not name the actual entry. Revised entry explicitly starts at authenticated account catalogue, tapping a linked debit-card preview. Quiet login completes before the first scene event.
2. Holder is already visible before Show details; that action reveals the separate identifier and explicit copy controls. Revised direction preserves this distinction. Card number remains four-digit masked before reveal, after reveal, after both copy actions and after returning.
3. Existing instrumentation test was suitable functional evidence but omitted capture-specific reading beats and explicit hide/clipboard cleanup in the recorded journey. Dedicated production-UI capture adds an 8s holder/mask hold, separate exact identifier and full-number copy assertions, API 33+ sensitive-copy flag assertion, 8s masked-copy hold, explicit Hide details and clipboard-clear assertion.
4. Manage card actually opens `UnavailableCardServices`, not activation/block/loss/travel controls. Capture holds its real explanation for the existing global 12s and reads official-channel/loss-report choices for 8s. It launches no external channel. Toolbar Back returns to masked details.
5. Optional bank reads catch exceptions, so merely throwing for unexpected routes would not guarantee test failure. New fake transport also records unexpected method/path pairs and asserts they remain empty. All expected catalogue and three transfer-context preloads finish before snapshotting requests. Reading details, copying, hiding, visiting unavailable services and Back must preserve the exact request list. No money/history/administration route is accepted. The catalogue's historical POST `creditcardsforactivateblock` remains read-only discovery, explicitly documented in code.
6. Capture uses real touch swipe/click wrappers and provenance. Fully visible bounds are required before actions. Total swipe cap is ten; exceeding it fails rather than silently extending the video beyond the intended pacing budget.

## Exact scene / mapping

- Fragment: `/extra/dkropachev/bsc-video-revision5-work/chapters/cards.json`.
- Capture source: `scripts/capture/ShowcaseCardsChapterTest.kt`.
- Scene: `ShowcaseCardsChapterTest#maskedDetailsCopyAndUnavailableServices`.
- Original `LiveCardsScreenTest#cardServicesExplainUnavailabilityWithoutAdministrationRequests` replaced one-for-one. Scenario count remains one; `cards-01` and order unchanged. No localized-caption index shift required. Title/direction now cover explicit hiding and truthful official help.
- `requiresSmsAutofill=false`; no SMS challenge or manual SMS entry. Saved access and token storage use nested chapter-specific fake implementations. Client factory has standalone fictional signing/device values and fake transport only; no inherited real integration configuration.
- Global overview's scenario-1 `live-card-copy-number` tap remains available with surrounding readable footage.

## Checks actually run

- `python3 scripts/check-feature-specs.py` passed: 12 features; cards correctly listed unmigrated; zero declared reference gaps. This establishes structure/reference integrity only, not runtime semantic coverage.
- Parsed cards JSON and checked ID, quiet setup, single beat, SMS requirement and exact scene method. Ran current preparation module's `instrument_fixture` entirely in memory against the new source. Verified lifecycle rule insertion, one enter/finish wrapper, click/swipe wrappers and no remaining raw click/text-input calls after transform. No capture checkout created.
- Checked owned Kotlin source for trailing whitespace; `git diff --check -- scripts/capture/ShowcaseCardsChapterTest.kt` reported no errors (new file is untracked, so the explicit whitespace check supplies coverage).
- Calculated timing from current global policy: 104s fixed pacing including opening/ending and three explicit 8s holds. Ten maximum 600ms swipes with 1.5s before / 3.5s after add 56s, totaling 160s before screenshots, synchronization and rendering. Expected normal run uses fewer swipes; measured duration still required.

## Parent follow-up / limits

- Merge cards fragment into shared manifest, preserving the global timing rules and overview tap anchor. Copy the new capture helper through existing preparation. No shared-code fix requested.
- Parent must compile and rehearse this exact scene, verify unclipped Spanish UI/clipboard overlay behavior and actual <= approximately 175s runtime, then record. Tighten pacing or split only if measured evidence requires it. No compilation or Android execution claimed here, per ownership instructions.
- No production strings/UI/contracts changed. Linked pilot rendered Markdown acceptance was not performed; no new pilot was accepted. Static audit found no cards-spec discrepancy requiring an out-of-scope contract edit.
- This is the initial revision, not any of the five independent review/fix cycles; parent owns those cycles and all video generation.
- Fake transport and copy assertions establish fictional-client behavior only, never owner-account/bank compatibility or successful card administration.
