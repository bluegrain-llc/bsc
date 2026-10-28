# QR independent review — cycle 2 of 5

Result: **0 verified findings.** Current chapter agrees with inspected production behavior and mapped test evidence. No scenario or capture-code edits needed; this cycle writes this report only.

## Evidence inspected

- Repository `AGENTS.md`, `README.md` current scope, website/public distribution and integration boundaries, `feature-specs/README.md`, and `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read QR and beneficiaries Behavior/Invariants and test mappings. Checked the account-details QR layout entries and accounts flow boundary against `LiveBankScreen.kt`. QR remains an explicitly unmigrated journey; no new pilot or rendered-model acceptance is claimed.
- Current owned `chapters/qr.json`, full `scripts/capture/video-scripts.json`, `scripts/capture/ShowcaseQrChapterTest.kt`, shared `ShowcaseScript.kt` and `ShowcasePacing.kt` signatures/pacing, and preparation lifecycle wrapping.
- Actual implementation: `RecipientCodes.kt` scan lifecycle, reviewed recipient continuation, modes/validity, QR generation, pending-save snapshot/cancellation, successful-save feedback, and PrintHelper path; `PaymentRecipientCode.kt` strict versioned input and exact minor units; `LiveBeneficiariesScreen.kt` initial-recipient draft and separate Validate action; `LiveBeneficiaries.kt` catalogue routes; `LiveBankScreen.kt` real scan-to-beneficiary handoff; `MobileBankClient.kt` standalone fictional login routes.
- Mapped tests read: `RecipientShareScreenTest`, `RecipientScanScreenTest`, `PaymentRecipientCodeTest`, `LiveScreenTest.scannedOtherBankRecipientPrefillsBeneficiaryFormWithoutValidatingOrSavingAutomatically`, and `LanguageIntegrationTest.qrPaymentRequestRetainsServiceAndAmountAcrossLanguages`; also inspected `SpanishTestTheme.kt`.
- Installed executable observed at `/home/dmitry.kropachev/.local/bin/codex`, reporting `codex-cli 0.163.0`. No alternate CLI or child process/agent used for review. This observation does not independently attest repository ancestry of the installed executable.

## Concrete scene review

| Beat | Existing @Test binding in ShowcaseQrChapterTest | Verified source agreement |
| --- | --- | --- |
| qr-01 / Create and save | `createRequestAndSaveAfterCanceledDestination` | Starts on native account QR, excludes login, switches to Request payment, checks all three invalid export gates, enters fictional purpose and 123.45, decodes actual rendered QR, and holds review for eight seconds. Save cancellation and real PNG generation/write use explicitly logged synthetic document callbacks. Retry and native saved feedback are asserted. Returning to account mode removes request controls and excludes payment fields from the decoded payload. |
| qr-02 / Scanner review | `scannedPaymentNeedsExplicitContinuationToBeneficiaryDraft` | Synthetic scanner result is labeled honestly. Account, holder, purpose, exact USD amount and fixed currency are checked before explicit Continue. No catalogue read precedes Continue. Actual native beneficiary form receives the reviewed account; only the three currently required list/options reads are allowed. Validate remains untapped, Save and transfer amount are absent, and unexpected validation/write/money routes fail and are asserted absent. |
| qr-03 / Print | `accountQrOpensNativePrintPreviewThenReturns` | Uses the production print button and PrintHelper, waits for the Android print-spooler window, holds it eight seconds, returns with logged system Back, and checks native QR actions remain enabled. No physical-print or delivered-document claim. |

All helpers/types unique to this class are private. User interactions use existing capture wrappers. Scene 1 retains the literal `review` hold consumed by the shared overview excerpt. Three scenes, IDs, titles, ordering, quiet setup, required schema, and SMS flags remain unchanged. No caption remapping required.

## Verification performed

- `python3 scripts/check-feature-specs.py`: **passed**, all 12 feature reference structures checked; no bank requests or Android/JVM tests executed.
- Read-only Python checks: **passed** required JSON fields, chapter identity/quiet setup, stable beat/title order, exactly three matching concrete `@Test` declarations, false SMS-autofill flags, wrapper usage for user actions, and overview review anchor.
- Reviewed source hashes:
  - `chapters/qr.json`: `d547d412c1075545d05ea56861c87e1578f34e07401ccfa6be59fb3d25bfc106`.
  - `scripts/capture/ShowcaseQrChapterTest.kt`: `692ab9c68d805341570932d15c411c03d8c92abedffaca0ffffce63e2c6b742f`.

## Limits and shared requests

Source review cannot establish compilation, runtime visibility, complete QR screenshot decoding, actual print-spooler return behavior, or native-speed scenario duration. Parent must compile and rehearse with an explicit emulator target, measure the approximately 175-second budget, and inspect resulting footage before recording acceptance. Scene 1's approximate duration remains unmeasured. Saved-image payload decoding and extra card height do not independently OCR every readable line.

File-destination and scanner callbacks remain synthetic; they cannot be captioned as real Android picker interaction or camera capture. No physical print, share delivery, recipient registration, bank payment, settlement, or real-account compatibility established. No new linked UI pilot accepted, so rendered Markdown acceptance was not performed.

Shared-fix requests: **none**. Parent's planned fragment merge and lifecycle preparation remain required. No shared files, production files, translations, other chapters, devices, APKs, Gradle runs, emulator runs, commits, pushes, bank contacts, or other agents touched.
