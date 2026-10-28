# Beneficiaries: independent review and fix 1 of 5

Result: one verified capture-evidence gap fixed. Three scenes retain their IDs,
order and method bindings. No production or shared files changed.

## Evidence inspected

- Repository `AGENTS.md`, README current scope, website ownership and integration
  boundaries, `feature-specs/README.md`, `feature-specs/ui/README.md`, and the
  repository-local `audit-ui-contracts` skill.
- Behavior, Invariants, Entry Points and Test Places in
  `feature-specs/beneficiaries.md` and `feature-specs/recipient-qr.md`.
- Actual `LiveBeneficiariesScreen.kt` list, catalogue loading, scan prefill,
  optional details, validation/review, Save, delete confirmation, SMS challenge,
  acknowledgment and explicit transfer continuation branches.
- Actual `RecipientCodes.kt` scanner/manual fallback and decoded review;
  `BankingApp.kt:Page`, `Operations.kt:ChoiceField`, `BankSmsCodeReader.kt`,
  `LiveBeneficiaries.kt` and `BeneficiaryTransferTarget.kt`.
- Mapped evidence: `LiveScreenTest` scan/deletion cases,
  `AutomaticOperationCodeTest.beneficiaryDeletionRetainsReviewAndExplicitSmsVerification`,
  `BeneficiaryContinuationTest`, `BeneficiaryReadErrorTest`,
  `RecipientScanScreenTest`, `BeneficiaryTransferTargetTest`, and the relevant
  `LiveBeneficiariesTest` catalogue, validation, registration/deletion and challenge
  contracts. Existing tests were read, not executed.
- Current owned chapter JSON and capture test, full global video manifest,
  `ShowcaseScript.kt` lifecycle/timing policy, and `ShowcasePacing.kt` wrappers.

## Finding and fix

**BENE-R1-01 — Reading holds did not establish that their claimed content was
readable.** Before this cycle, the decoded account/holder review and native bank
acknowledgments used `assertExists()` or an existence wait immediately before
their eight-second holds. Existence is satisfied for offscreen children of the
scrollable `Page`. In particular, `RecipientScanScreen` renders manual entry and
decoded review through the same `Page` call, whose remembered scroll can survive
decoding. Registration review revealed only the returned name before its hold;
the account and optional alias were checked only for existence.

Fixed in `scripts/capture/ShowcaseBeneficiariesChapterTest.kt`:

- Scene 1 restores the decoded account/holder reading position and asserts both
  are fully readable before its existing eight-second review hold.
- Scene 2 explicitly reveals the native deletion acknowledgment before its
  existing eight-second result hold.
- Scene 3 reveals the reviewed account and alias together and holds them for
  eight seconds, then reveals the returned bank identity for its existing
  eight-second hold. It also reveals the native registration acknowledgment
  before its result hold.

Updated the owned JSON directions to match those visible anchors and the added
account/alias reading hold. This fixes a source-level visibility guarantee gap;
no claim is made that a prior exported video was observed hiding these details.

## Exact scene bindings and preserved behavior

All methods belong to `ShowcaseBeneficiariesChapterTest`:

1. `pastedRecipientNeedsReviewAndOnlyPrefillsOtherBankDraft`:
   `beneficiaries-01`, manual fallback after injected scanner cancellation,
   one payload paste, explicit decoded review and continuation, other-bank USD
   prefill, no recipient validation/write or money route.
2. `deletionReviewsIdentityThenSmsAutofillWaitsForVerify`:
   `beneficiaries-02`, listed raw destination, identity review, separate deletion
   confirmation, empty disabled Verify, actual registered Android autofill
   callback, filled-code hold, explicit Verify, native fictional bank response.
   Assertions preserve the reviewed body, refreshed opaque challenge ID and
   binding, and prove autofill itself sends no deletion replay. This does not
   depict Android one-message consent.
3. `validatedRecipientReviewSavesOnceWithoutSecondDialog`:
   `beneficiaries-03`, same-bank account and optional alias, explicit validation,
   visible account/alias and returned-name review, one explicit Save, native bank
   acknowledgment, separate untapped Continue transfer action. No guessed saved
   list row or automatic money operation.

The capture transport remains standalone and fictional, with no private signing
or integration assets. Unexpected routes fail. Authentication occurs before
production content is mounted, so no login screen enters these scenes. SMS
settings remain enabled with SMS preferred before lifecycle finish and cleanup.

## Verification and limits

- `python3 scripts/check-feature-specs.py`: passed; 12 features validated with
  zero explicit coverage gaps. Beneficiaries and recipient QR remain explicit
  unmigrated boundaries; this structural result is not semantic or runtime proof.
- Read-only Python validation: passed JSON required fields; stable chapter/beat
  IDs and three-scene order; all three methods exist as concrete `@Test` methods;
  SMS flags are `[false, true, false]`; inputs use capture wrappers.
- No Gradle, compilation, instrumentation, emulator, device, APK installation,
  real bank requests or Markdown rendering performed. No new pilot accepted.
  Parent must compile and rehearse, inspect readable holds, and confirm each
  scenario's native-speed duration against the roughly 175-second recorder
  budget. Scene 3 adds one eight-second hold, not another bank journey.

## Shared preparation requests

No new shared helper or production fix required. Parent must merge the owned JSON
fragment and apply the already planned capture lifecycle before compilation.
The existing substantive caption mapping remains: original scene 3 “Local save”
is now “Validate, review and save,” a native same-bank registration using a
fictional transport. Update all seven website captions accordingly. This cycle
adds no scene or reordering and makes no website edits.
