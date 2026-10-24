# QR independent review — cycle 1 of 5

Result: **0 verified findings.** No changes needed to the current QR fragment or capture class. No findings invented to meet a quota.

## Scope and evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, QR behavior, integration and separate website/media ownership boundaries; `feature-specs/README.md`; `feature-specs/ui/README.md`; `.agents/skills/audit-ui-contracts/SKILL.md`.
- Current `/extra/dkropachev/bsc-video-revision5-work/chapters/qr.json`, complete `scripts/capture/video-scripts.json`, and `scripts/capture/ShowcaseQrChapterTest.kt`.
- Actual production `RecipientCodes.kt`: request/account modes, validity gates, export bitmap generation, pending-save snapshot, cancellation callback, saved feedback, explicit share/save/print actions, scanner callback and reviewed continuation.
- Actual production `PaymentRecipientCode.kt`, `Money.kt`, `LiveBankScreen.kt` QR entry/recipient handoff, `LiveBeneficiariesScreen.kt` initial draft and explicit validation, and `LiveBeneficiaries.kt` catalogue routes. Checked standalone `MobileBankClient` login route and current helper signatures in `SpanishTestTheme.kt`, `ShowcaseScript.kt`, `ShowcasePacing.kt` and `Page`.
- Affected Behavior/Invariants: `feature-specs/recipient-qr.md`, `feature-specs/beneficiaries.md`. QR is an explicit unmigrated boundary in the linked UI pilot; this review does not claim new pilot coverage.
- Mapped test evidence: `PaymentRecipientCodeTest`, `RecipientScanScreenTest`, `RecipientShareScreenTest`, `LanguageIntegrationTest.qrPaymentRequestRetainsServiceAndAmountAcrossLanguages`, and `LiveScreenTest.scannedOtherBankRecipientPrefillsBeneficiaryFormWithoutValidatingOrSavingAutomatically`.

## Scene agreement

| Beat | Concrete capture method | Evidence checked |
| --- | --- | --- |
| qr-01 / Create and save | `ShowcaseQrChapterTest.createRequestAndSaveAfterCanceledDestination` | Starts on native account QR; switches to request; asserts invalid export actions disabled; enters fictional purpose and exact amount; decodes visible and saved QR payloads; injects explicitly logged canceled/successful document callbacks; checks retry and native saved feedback; returns to account mode and verifies request fields excluded. Review/result holds are 8 seconds. |
| qr-02 / Scanner review | `ShowcaseQrChapterTest.scannedPaymentNeedsExplicitContinuationToBeneficiaryDraft` | Uses synthetic scanner callback with explicit provenance; holds purpose/amount for 8 seconds; shows retained USD; proves no recipient catalogue reads before Continue; hands the reviewed recipient to the actual native beneficiary form; allows exactly the three current list/options reads; asserts no Save or transfer amount and no unexpected validation/write/money routes. |
| qr-03 / Print | `ShowcaseQrChapterTest.accountQrOpensNativePrintPreviewThenReturns` | Calls actual production PrintHelper path; waits for Android print-spooler window; holds 8 seconds; uses logged system Back and checks enabled native QR actions. Makes no delivered-document or physical-print claim. |

Production and capture agree on separate recipient validation, registration and money authorization. No token/SMS typing, consent or obsolete money-confirmation behavior enters these scenes. Fictional standalone transport fails unexpected routes; no inherited private signing/integration configuration is needed. Fixture login occurs before Compose content and scene start.

Three scenes, order, IDs, titles and JSON schema remain intact. No caption remapping or additional scenario required. The `review` hold needed by the QR overview excerpt remains present in scene 1.

## Verification

- `python3 scripts/check-feature-specs.py` — passed; all 12 feature structures/references verified; no tests or bank requests executed.
- Read-only Python check — passed: required fragment schema, quiet setup, preserved beat/title order, three existing concrete `@Test` bindings, SMS-autofill flags and QR overview review cue.
- No Gradle, instrumentation, emulator/device, APK installation, bank access, commits, pushes or sub-agents used.

## Limits and parent follow-up

This is a source/contract review, not an executed capture result. Parent still owns compilation, explicit-emulator rehearsal, native-speed duration measurement against approximately 175 seconds, rendered visibility/QR decoding, and actual print-preview return behavior. Scene 1's current timing estimate remains an estimate until rehearsal. Document destinations and scanner results remain simulated callbacks; actual Android file-picker/camera footage must not be claimed. Saved-image height plus payload decoding verifies a card with extra rendered content, not independent OCR verification of every printed line.

Shared-fix requests: **none**. Parent's already planned fragment merge and capture lifecycle preparation remain necessary before recording; shared files were not edited.

Files changed by this cycle: this report only.
