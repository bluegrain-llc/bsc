# QR independent review — cycle 5 of 5

Result: **0 verified findings.** Reviewed all three current scenarios against production composables, routing, service reads and mapped tests. No correction to the owned fragment or capture class was warranted. Only this report was written.

## Evidence inspected

- `AGENTS.md`; `README.md` current Android scope, current QR behavior, fictional/live separation and separate `bsc-pages` ownership; `feature-specs/README.md` verification boundaries.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`; read `feature-specs/ui/README.md`, `recipient-qr.md` and `beneficiaries.md`, including Behavior, Invariants, Entry Points and mapped Test Places.
- Traced account layout controls `details-scan` / `details-share-qr` and the `accounts-qr` flow boundary against `LiveBankScreen.kt`. QR remains an explicitly unmigrated journey, not a newly accepted pilot. No rendered-Markdown or device-screen inspection claimed.
- Read current `chapters/qr.json`, full shared `scripts/capture/video-scripts.json`, owned `ShowcaseQrChapterTest.kt`, `ShowcaseScript.kt`, `ShowcasePacing.kt` and preparation transforms in `scripts/prepare-showcase-capture.py`.
- Production implementation: `RecipientCodes.kt` (validity gates, layout order, scanner callback, explicit continuation, save snapshot/cancellation/retry, PNG generation and PrintHelper); `PaymentRecipientCode.kt` and `Money.kt` (leading zeros, versions, mode restrictions, exact hundredths); `LiveBeneficiariesScreen.kt` (prefilled draft, catalogue loading and separate validation); `LiveBeneficiaries.kt` (the three permitted catalogue routes); `MobileBankClient.kt` (standalone fictional login); `BankingApp.kt` Page layout.
- Mapped evidence: full `RecipientShareScreenTest`, `RecipientScanScreenTest`, `PaymentRecipientCodeTest`; relevant `LanguageIntegrationTest.qrPaymentRequestRetainsServiceAndAmountAcrossLanguages` and `LiveScreenTest.scannedOtherBankRecipientPrefillsBeneficiaryFormWithoutValidatingOrSavingAutomatically`; `SpanishTestTheme.kt` fixture signatures/localization.
- Installed command resolves to `/home/dmitry.kropachev/.local/bin/codex`, reporting `codex-cli 0.163.0`. No alternative binary or agent process launched. Path/version alone do not independently prove fork ancestry.

## Scene agreement

| Beat | Concrete `ShowcaseQrChapterTest` method | Source and assertion agreement |
| --- | --- | --- |
| `qr-01` / Create and save | `createRequestAndSaveAfterCanceledDestination` | Account QR decodes without payment fields. Request mode initially disables Share/Save/Print. Fictional purpose and 123.45 produce 12345 minor units in the actual displayed QR and saved PNG. Input and QR reviews hold eight seconds. Logged synthetic canceled/successful destination callbacks exercise the real production cancellation, retry, file write and saved feedback. Returning to account mode excludes request fields. |
| `qr-02` / Scanner review | `scannedPaymentNeedsExplicitContinuationToBeneficiaryDraft` | Disclosed synthetic scanner callback populates the actual recipient review. Account/holder, purpose, formatted USD amount and USD currency are read before Continue. No catalogue reads occur before that explicit action. Actual beneficiary composable receives the reviewed request and shows a prefilled, unvalidated account. Only list/company-services/currency reads are allowed; unexpected routes fail. Validation remains untapped; no Save or transfer-amount screen appears. Review and draft holds last eight seconds. |
| `qr-03` / Print | `accountQrOpensNativePrintPreviewThenReturns` | Production print icon opens Android PrintHelper. Test waits for the print-spooler package, holds eight seconds, uses recorded system Back and checks enabled native QR actions. No selected printer or physical printing is claimed. |

All scenes retain quiet setup, three-scene order, existing IDs/titles and false SMS-autofill flags. Fixture login occurs before visible UI/capture. Current wrappers cover clicks, text, reading swipes and system Back. Helper types remain nested/private. No obsolete navigation, token-code screen, separate money-confirmation dialog or automatic bank operation enters these scenes. No caption remapping required. Literal `showcaseBeat("review", 8000)` still supports the shared overview excerpt.

## Verification performed

- `python3 scripts/check-feature-specs.py`: passed all 12 feature structures/reference mappings. This checker executes no Android tests or bank requests.
- Read-only Python assertions: passed required fragment schema, stable beat IDs/titles/order, three concrete scene bindings, quiet setup, false SMS flags and overview review cue.
- In-memory `instrument_fixture` transformation: passed three `enterTest` wrappers, three `finish` finally blocks, one lifecycle rule and absence of unwrapped interaction calls. No disposable checkout created. This does not establish Kotlin compilation.
- Reviewed SHA-256:
  - `chapters/qr.json`: `d547d412c1075545d05ea56861c87e1578f34e07401ccfa6be59fb3d25bfc106`.
  - `scripts/capture/ShowcaseQrChapterTest.kt`: `692ab9c68d805341570932d15c411c03d8c92abedffaca0ffffce63e2c6b742f`.

## Limits and parent work

Shared-fix requests: **none**. Parent still must merge the fragment, prepare shared lifecycle instrumentation, compile, rehearse on an explicit emulator and record/review every video. Native-speed duration estimates have not been measured against the approximately 175-second limit. Parent must verify swipe visibility and QR decoding on the chosen viewport, keyboard dismissal, print-preview content readiness and return behavior. The current package check establishes print UI entry; it does not independently inspect rendered preview contents. Saved-card height and QR decoding do not OCR each readable line.

Retain the synthetic scanner/file-destination labels. These scenes do not establish real camera capture, document-provider selection, external sharing/delivery, physical printing, bank validation/registration, payment/settlement or owner-account compatibility.

No other chapter, shared helper/policy, production code/test, translation or website file edited. No sub-agents, Gradle, emulator/device actions, APK installs, bank contacts, commits or pushes used.
