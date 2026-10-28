# QR independent review — cycle 3 of 5

Result: **0 verified findings.** Independent source review found no discrepancy requiring a change to the current QR fragment or capture class. Only this report was written.

## Evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, integration, security and separate website ownership; `feature-specs/README.md`; `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read recipient-QR and beneficiaries Behavior, Invariants and mapped tests. Traced account-details `details-scan` / `details-share-qr`, `accounts-qr`, and glossary `s-qr` boundary against actual `LiveBankScreen.kt` navigation. QR remains outside the linked pilot; no new pilot acceptance or rendered-Markdown verification is claimed.
- Current owned `chapters/qr.json` and full `scripts/capture/video-scripts.json`, including SMS/quiet-setup policy, timing rules and overview anchor. Inspected current capture class, shared wrapper/pacing signatures and parent preparation lifecycle transform.
- Actual composables in `RecipientCodes.kt`: automatic scanner launch, callback disposal, decoded review, explicit continuation, fixed request currency, account/request modes, invalid export gates, PNG card construction, save snapshot/cancel/retry/feedback and Android PrintHelper path.
- `PaymentRecipientCode.kt` strict versions, mode boundary, leading-zero account identity and positive exact minor units; `LiveBeneficiariesScreen.kt` initial-recipient form, catalogue prefill and separate Validate; `LiveBeneficiaries.kt` list/options routes; `MobileBankClient.kt` standalone fake login routes.
- Mapped evidence: `RecipientShareScreenTest`, `RecipientScanScreenTest`, `PaymentRecipientCodeTest`, `LiveScreenTest.scannedOtherBankRecipientPrefillsBeneficiaryFormWithoutValidatingOrSavingAutomatically`, `LanguageIntegrationTest.qrPaymentRequestRetainsServiceAndAmountAcrossLanguages`, and `SpanishTestTheme.kt`.
- Installed command resolves to `/home/dmitry.kropachev/.local/bin/codex`, version `codex-cli 0.163.0`. Review ran in this supplied process; no alternate agent/CLI process was launched. Executable version/path alone does not independently attest fork ancestry.

## Scene agreement

All three scenes bind to concrete `@Test` methods in `ShowcaseQrChapterTest`.

| Beat | Method | Review result |
| --- | --- | --- |
| qr-01 / Create and save | `createRequestAndSaveAfterCanceledDestination` | Account mode has no payment payload. Request mode gates Share/Save/Print until valid purpose and amount. Fictional purpose and 123.45 produce 12345 minor units in the actual rendered QR. Eight-second input and QR review holds remain. Synthetic canceled document result enables retry; successful callback invokes real production PNG writing and native feedback. Returning to Account details removes request controls and payment payload. No bank operation or real document-provider interaction claimed. |
| qr-02 / Scanner review | `scannedPaymentNeedsExplicitContinuationToBeneficiaryDraft` | Synthetic scanner callback enters actual recipient review once. Assertions cover fictional account/holder, purpose, exact USD amount and currency before Continue. No catalogue read precedes explicit Continue. Actual beneficiary draft receives account identity; only three catalogue reads are allowed, unexpected routes fail and are checked absent. Validate remains untapped, Save and money amount fields absent. Eight-second review/draft holds remain. |
| qr-03 / Print | `accountQrOpensNativePrintPreviewThenReturns` | Production print icon opens actual Android spooler, with package wait and eight-second hold. Logged system Back returns to enabled native QR actions. No physical printing, selected printer or delivery claim. |

Current scroll helper uses physical capture swipes, checks full vertical visibility and pauses after swipes. Owned helper types remain nested/private. All user interactions use capture wrappers. Login is outside footage. Fictional live-mode payloads are deliberate fake-transport test inputs, not demo/live mixing in production. No manually typed SMS or financial authorization is involved.

Three scenes, beat IDs/titles/order, required schema, quiet setup and false SMS flags remain intact. Existing localized caption mapping needs no change. Scene 1 retains `showcaseBeat("review", 8000)` for the shared overview excerpt.

## Verification performed

- `python3 scripts/check-feature-specs.py`: **passed**, 12 feature structures/reference mappings; no tests or bank requests executed by checker.
- Read-only Python validation: **passed** required fragment fields, stable scene/beat count/order/titles, exactly three matching concrete test declarations, SMS flags, wrapper usage and overview review anchor.
- Parent `instrument_fixture` called in memory for this class: **passed**, all three bodies receive `enterTest`/`finish`, with one lifecycle rule. No generated checkout or Android build was created. This validates preparation compatibility, not Kotlin compilation.
- Reviewed hashes:
  - `chapters/qr.json`: `d547d412c1075545d05ea56861c87e1578f34e07401ccfa6be59fb3d25bfc106`.
  - `scripts/capture/ShowcaseQrChapterTest.kt`: `692ab9c68d805341570932d15c411c03d8c92abedffaca0ffffce63e2c6b742f`.

## Limits and shared requests

Parent must compile, rehearse with an explicit emulator target, verify full QR visibility/decoding and Android print return behavior, measure each scene against approximately 175 seconds, then inspect recordings. Source review does not establish those runtime results. Saved-image payload decoding plus card height does not independently OCR every readable line.

Document destination and scanner results are synthetic callbacks and must retain honest captioning. No real camera capture, document-provider selection, recipient registration, bank payment, settlement, share delivery, physical print or owner-bank compatibility was established.

Shared-fix requests: **none**. Parent's planned fragment merge/lifecycle preparation remains necessary. No shared files, app code/tests, translations, website files or other chapters edited. No agents spawned, Gradle/emulator/device operations, APK installs, bank contacts, commits or pushes performed.
