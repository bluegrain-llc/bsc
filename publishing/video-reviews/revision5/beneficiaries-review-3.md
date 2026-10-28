# Beneficiaries — independent review and fix cycle 3 of 5

Result: **0 verified findings**. No change to the current chapter fragment or
capture test is warranted by the inspected evidence. This cycle writes only
this report; no concurrent agent's work was edited.

## Evidence inspected

- Repository `AGENTS.md`; README current scope, website ownership and integration
  boundaries; `feature-specs/README.md` and `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read beneficiaries and
  recipient-QR Behavior, Invariants, Entry Points and mapped Test Places.
  These journeys remain explicit boundaries outside the linked UI pilot.
- Current owned `chapters/beneficiaries.json`, global
  `scripts/capture/video-scripts.json`, owned
  `scripts/capture/ShowcaseBeneficiariesChapterTest.kt`, `ShowcasePacing.kt` and
  `ShowcaseScript.kt`.
- Actual `LiveBeneficiariesScreen.kt`: catalogue/list loading, scan prefill,
  optional fields, validated review, direct Save, delete review and final
  dialog, challenge field/autofill binding, explicit Verify, native bank
  acknowledgment, and conditional transfer-continuation action.
- Actual `RecipientCodes.kt:RecipientScanScreen`: injected scanner cancellation,
  manual fallback, decoded account/holder review and explicit continuation.
- Actual `LiveBeneficiaries.kt`: raw listed identity, separate catalogue reads
  and validation, reviewed write body, challenge replay and administrative guard.
- Mapped tests read: scan-prefill/deletion cases in `LiveScreenTest`;
  `AutomaticOperationCodeTest.beneficiaryDeletionRetainsReviewAndExplicitSmsVerification`;
  `RecipientScanScreenTest`; `BeneficiaryContinuationTest` registration,
  challenge and partial-result cases; `LiveBeneficiariesTest` catalogue,
  same-bank validation, reviewed registration, other-bank document handling,
  deletion and uncertainty cases.
- Earlier cycle reports were consulted after examining the current sources.
  Their conclusions were not treated as runtime evidence.

## Current scene agreement

All scenes bind to concrete `@Test` methods in
`ShowcaseBeneficiariesChapterTest`:

1. **`pastedRecipientNeedsReviewAndOnlyPrefillsOtherBankDraft`** /
   **`beneficiaries-01`**. The production manual-entry control follows an injected
   scanner cancellation. The long fictional payload takes the wrapper's
   single-paste path. Account and holder must both be fully readable before the
   eight-second decoded review. Only explicit Continue mounts beneficiary
   management. Production prefill matches the offered bank by name and currency
   by code; assertions check the other-bank selection, USD checkbox and preserved
   leading-zero account/holder. There is no validation, save or money request.
   The remaining account-type/document inputs belong to the real unvalidated
   form; no invented account-validation result is displayed.
2. **`deletionReviewsIdentityThenSmsAutofillWaitsForVerify`** /
   **`beneficiaries-02`**. The native list supplies the raw fictional destination.
   Its identity review precedes the separate deletion-confirmation dialog.
   No write occurs before final confirmation. The first write returns a bank
   challenge; the offered SMS channel is requested. Empty editable text and
   disabled Verify are asserted before injecting the registered Android
   `AutofillTree` callback. The filled-code hold lasts 5.5 seconds, and the test
   checks that autofill has not replayed the deletion. Explicit Verify sends the
   preserved reviewed body with the delivered challenge ID and opaque binding.
   The native acknowledgment is revealed for eight seconds. This is correctly
   described as keyboard/service autofill, without claiming an Android
   one-message consent dialog, money movement or refreshed-list proof.
3. **`validatedRecipientReviewSavesOnceWithoutSecondDialog`** /
   **`beneficiaries-03`**. The account form starts with optional alias collapsed.
   Additional details reveals it. Validate performs one same-bank lookup and no
   registration. Account/alias and the returned fictional bank identity receive
   separate eight-second reading holds. The production Save action submits the
   staged registration directly; no redundant confirmation dialog is expected.
   Assertions check one write with the preserved account, alias, returned name
   and DOP currency. The native acknowledgment is revealed for eight seconds;
   Continue transfer remains an untapped, separately available action. No
   guessed recipient-list row or automatic transfer is shown.

Each scene authenticates a standalone fake client before mounting production
content, so login stays outside footage. The transport fails on unexpected
routes, including any money endpoint. Fictional credentials, identities and
accounts require no inherited signing or integration configuration. SMS remains
enabled with SMS preferred during the scene and cleanup.

## Checks and limitations

- `python3 scripts/check-feature-specs.py`: completed successfully. This is a
  structural reference/declaration check, not proof of rendered agreement,
  executed Android coverage or live-bank compatibility.
- Read-only Python checks passed: required owned JSON fields; stable chapter ID,
  three scenes and three beat IDs/order; all concrete method bindings; SMS flags
  `[false, true, false]`; capture-wrapper use for UI interactions.
- Global timing inspected: ordinary navigation 3.5 seconds; SMS empty/filled
  holds 3/5.5 seconds; explicit eight-second review/result anchors. Physical
  reveal swipes use the current capture helper. Each scene contains one bounded
  journey rather than concatenated long bank operations.
- Installed `codex` resolves to
  `/home/dmitry.kropachev/.local/bin/codex`; no alternate agent process or
  subagent was launched.
- No Gradle, Kotlin compilation, instrumentation, emulator/device interaction,
  APK install, bank contact, commit or push. No rendered Markdown or recorded UI
  inspection was performed, and no new linked pilot was accepted. Parent must
  compile and rehearse all three methods, inspect actual scroll/framing and
  confirm native-speed duration against the approximately 175-second budget.
  Static source review does not establish measured video duration.

## Shared preparation and caption handoff

No new shared fix is requested. Parent still needs to merge the owned fragment
into the global manifest, add the planned capture lifecycle and perform
rehearsals/recording. The global manifest inspected here retains the original
beneficiaries bindings until that merge.

Preserve the existing substantive caption mapping: original scene 3, “Local save,”
becomes “Validate, review and save,” showing current native same-bank
registration with a fictional transport. Parent owns all seven website-caption
updates. This cycle adds no scene, changes no order and requests no website or
production UI change.
