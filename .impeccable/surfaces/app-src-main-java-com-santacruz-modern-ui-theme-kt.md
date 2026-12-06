---
version: 1
slug: "app-src-main-java-com-santacruz-modern-ui-theme-kt"
primary_target: "app/src/main/java/com/santacruz/modern/ui/Theme.kt"
related_targets: ["app/src/main/java/com/santacruz/modern/ui/Components.kt","app/src/main/java/com/santacruz/modern/ui/LiveBankScreen.kt","app/src/main/java/com/santacruz/modern/ui/LiveTransferScreen.kt","app/src/main/java/com/santacruz/modern/ui/LiveStatementsScreen.kt"]
---

# Android app redesign

Mode: Operate. Scope: the native presentation of login, accounts, transfers, service/tax payments, receipts and statements, then shared supporting screens. Preserve existing action handlers, navigation, security, copy and financial state machines.

## Approved classic pages

The owner requested a fresh start and then approved the six individual classic designs: “i love this design fix issues that impecable found”. This decision supersedes the earlier code-first interpretation below. The approved compositions, fictional content qualifications and exact prompts are recorded in `design/classic-pages/README.md` and `design/classic-pages/prompts.json`.

Approved comp: `design/classic-pages/02-home.png`.

Approved page comps:

- Login: `design/classic-pages/01-login.png`.
- Home: `design/classic-pages/02-home.png`.
- Payment review: `design/classic-pages/03-payment-review.png`.
- Transfer review: `design/classic-pages/04-transfer-review.png`.
- Receipt: `design/classic-pages/05-receipt-v2.png`.
- Statements: `design/classic-pages/06-statements-v2.png`.

The next native implementation follows these compositions, using semantic text and controls, the retained bank-building identity, real account/history data, system themes and existing banking state machines. The receipt's fictional reference is not a settlement guarantee. The statement mockup describes the viewer; actual documents retain their original PDF contents. Supporting destinations, alternate states, enlarged text and other languages still require implementation and verification.

The previous implementation is retained at commit `2252aae` on `redesign/showcase-correction`. Current source tokens are recorded separately from the approved page compositions. Approval of these designs does not establish candidate or release evidence.

The owner's subsequent document-action refinement requires one consistent icon-only row everywhere a document is shown: Share, Print, Download, Open, in that order. The revised receipt and statement designs are `design/classic-pages/05-receipt-v2.png` and `design/classic-pages/06-statements-v2.png`; the shared contract is `design/classic-pages/document-actions.md`. Preserve the remaining approved composition and retain localized accessible names and tooltips even though visible button labels are omitted.

## Direction contract

THESIS: Bring the app previews the owner liked in selected concept 3 into the real native app: an integrated forest login screen, compact full-width forest task bars, compact white account summaries, icon shortcut groups, tightly grouped review rows and visible receipt/document content. Avoid decorative banking-card ornament.

OWN-WORLD: White and cool pale surfaces, deep green context bars, fresh green primary actions, subtle mint account summaries, one Material icon family, a complete Material type/shape/color system and explicit dark roles.

STORY: Enter securely, read the selected account, prepare and review an operation, explicitly send, follow bank verification, retain its actual response and documents. Account and document information stays factual.

FIRST VIEWPORT: A compact forest context header, an immediately readable task title, clear account context and spacious white form controls; amounts lead reviews while commission, tax, total debit and consent remain together in reading order. Tablet widths retain bounded content.

FORM: The owner selected “3” and then “meaning redesign app first”, referring to the native previews in .impeccable/mocks/decision/classic.png. Reuse that selected world across native screens. seed:f5b2dac20b052979. The user then rejected the palette-only interpretation and requested native layouts as close as possible to classic.png. The later fresh-start request and page approval above establish the six individual compositions as the next implementation's visual references. Preserve actual bank data, explicit reads, consent and outcomes. Generated greetings, ledger rows and settlement assertions are not product facts.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Website implementation and final capture exports follow the native redesign. Existing pre-redesign recordings remain private working evidence and must not be relabeled as the redesign.

The owner approved the revised document row with “perfect now implement it”. Native implementation is an Operate/code-led build following these six visual references; verification uses production composables on isolated emulators. The old web-oriented build-phase state was opened before this native implementation and is archived with its gates unpassed, not treated as native acceptance.

The owner subsequently preferred the alternative login and requested implementation, PR, merge and release. Login now follows `design/classic-pages/login-alternative/screen.html` and its approved `proposal.json`: compact horizontal forest identity above a rounded theme-aware sheet, earlier credentials and primary action, recovery and expandable security below. The original six-page login reference remains historical; other five page approvals remain binding.

The owner subsequently requested lower light-mode contrast after using 1.13.1. Preserve the approved composition while using pale green-gray `#F2F5F1` page backgrounds, soft off-white `#FAFCF9` surfaces, reading green `#263D32`, calmer forest `#174C3B` headers and mint `#A4D8AE` credential actions. The dark palette and original PDF colors remain unchanged. This palette refinement supersedes the earlier pure-white/deep-forest color values only.

The owner approved the unified Home study in `design/home-unified/` and requested
implementation. It supersedes the separate Products destination: retain Home's
forest balance card and activity, expand account number/reveal/copy/QR and linked
cards in place, and expose the full product/card catalogue in the Home selector.
Navigation is Home / Services / More. The account QR-code icon opens account-only
sharing with the shared Share, Print, Download, Open row. Scanning belongs only
inside the chosen Transfer or Add beneficiary flow and retains that draft.
Configured signed-out root has one bank identity and no toolbar Back arrow;
manual-entry Cancel and system Back behavior remain explicit.
