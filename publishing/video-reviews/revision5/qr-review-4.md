# QR independent review — cycle 4 of 5

Result: **0 verified findings.** Current scenarios agree with inspected production UI and mapped test evidence. No changes required to the owned JSON or capture class. This report is the only intentional file write.

## Evidence inspected

- `AGENTS.md`; `README.md` current scope, current QR behavior, website ownership and integration boundaries; `feature-specs/README.md`; `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/recipient-qr.md` and `feature-specs/beneficiaries.md`, including Behavior, Invariants, Entry Points and Test Places.
- Traced linked account layout controls `details-scan` / `details-share-qr`, `accounts-qr` flow boundary and glossary `s-qr` against actual account actions and routing in `LiveBankScreen.kt`. QR remains an explicitly unmigrated behavior boundary. No new pilot or rendered-Markdown acceptance claimed.
- Read current owned `chapters/qr.json`, full `scripts/capture/video-scripts.json`, and `scripts/capture/ShowcaseQrChapterTest.kt`. Inspected shared `ShowcaseScript.kt`, `ShowcasePacing.kt`, `SpanishTestTheme.kt` signatures and preparation lifecycle wrapping.
- Actual production: `RecipientCodes.kt` scanner lifecycle/review/continuation, mode switching, validity gates, real bitmap generation, save snapshot/cancellation/retry/feedback and PrintHelper; `PaymentRecipientCode.kt` strict versions, leading zeros, mode restrictions and exact minor units; `LiveBeneficiariesScreen.kt` draft initialization, catalogue prefill and separate validation; `LiveBeneficiaries.kt` list/options routes; `MobileBankClient.kt` standalone login routes; `LiveBankScreen.kt` scan-to-beneficiary handoff.
- Mapped tests: `RecipientShareScreenTest`, `RecipientScanScreenTest`, `PaymentRecipientCodeTest`, `LanguageIntegrationTest.qrPaymentRequestRetainsServiceAndAmountAcrossLanguages`, and `LiveScreenTest.scannedOtherBankRecipientPrefillsBeneficiaryFormWithoutValidatingOrSavingAutomatically`.
- Supplied installed command resolves to `/home/dmitry.kropachev/.local/bin/codex`, reporting `codex-cli 0.163.0`. No alternative CLI process or sub-agent launched. Path/version alone do not independently establish fork ancestry.

## Scene review

All scenes use concrete `@Test` methods in `ShowcaseQrChapterTest`.

| Beat | Method | Verified source agreement |
| --- | --- | --- |
| qr-01 / Create and save | `createRequestAndSaveAfterCanceledDestination` | Account mode excludes payment fields. Request mode gates Share/Save/Print until valid purpose and amount. Fictional purpose and 123.45 yield 12345 minor units in the decoded actual QR. Input and completed-QR reviews hold eight seconds. Explicitly logged synthetic canceled/successful destination callbacks exercise production retry, PNG write and native saved feedback. Returning to Account details removes request inputs and payment payload. No bank result fabricated. |
| qr-02 / Scanner review | `scannedPaymentNeedsExplicitContinuationToBeneficiaryDraft` | Synthetic scanner callback is disclosed. Actual review shows account, holder, purpose, exact USD amount and retained currency. No catalogue reads before explicit Continue. Continuation passes the reviewed recipient into the actual native beneficiary draft. Only the three current list/options reads are allowed. Unexpected routes fail; Validate stays untapped, Save and transfer amount stay absent. Review/draft holds remain eight seconds. |
| qr-03 / Print | `accountQrOpensNativePrintPreviewThenReturns` | Actual print icon invokes production PrintHelper. Test waits for Android print-spooler window, holds eight seconds and uses logged system Back before asserting enabled QR actions. No selected-printer, delivery or physical-print claim. |

Capture interactions use current wrappers; reading swipes check full vertical visibility. Owned helper types remain nested/private. Fixture login precedes visible UI and capture start. No SMS, token display, obsolete confirmation dialog or automatic payment claim enters these scenes.

Three scenes, beat IDs, titles, order, schema, quiet setup and SMS flags remain stable. No caption remapping needed. Literal `showcaseBeat("review", 8000)` remains for the shared overview excerpt.

## Verification

- `python3 scripts/check-feature-specs.py`: **passed**, all 12 feature structures/reference mappings; checker executes no Android tests or bank requests.
- Read-only Python validation: **passed** fragment schema, concrete scene bindings, stable beat/title ordering, quiet setup, false SMS-autofill flags and overview review cue.
- In-memory `instrument_fixture` validation: **passed**, three `enterTest`/`finish` body wrappers and one lifecycle rule. This is preparation compatibility, not Kotlin compilation.
- Reviewed hashes:
  - `chapters/qr.json`: `d547d412c1075545d05ea56861c87e1578f34e07401ccfa6be59fb3d25bfc106`.
  - `scripts/capture/ShowcaseQrChapterTest.kt`: `692ab9c68d805341570932d15c411c03d8c92abedffaca0ffffce63e2c6b742f`.

## Limits and parent follow-up

Parent still owns Kotlin compilation, explicit-emulator rehearsal, complete rendered QR visibility/decoding, print-preview readiness/return checks, native-speed duration measurement against approximately 175 seconds per scenario, and final video inspection. Current timing estimates remain unmeasured. Saved-card height plus QR decoding do not independently OCR each readable line.

Scanner and destination callbacks remain synthetic and must retain honest labels. No real camera, document-provider selection, share delivery, physical print, recipient validation/registration, payment/settlement or owner-bank compatibility established.

Shared-fix requests: **none**. Parent's planned fragment merge and lifecycle preparation remain required. No shared files, production app/tests, translations, website files or other chapters edited. No agents spawned, Gradle runs, devices/emulators, APK installs, bank contacts, commits or pushes used.
