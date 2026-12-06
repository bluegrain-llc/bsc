# Unified Home design and implementation

Design proposal requested before implementation. The owner selected expanding
account details on Home rather than opening another account-details page. The
owner also specified choosing Transfer or Add beneficiary before scanning, and
a QR-code entry icon that opens an account-sharing view with four document actions. Those
decisions supersede the original generic My QR / Scan QR buttons on Home. The
owner approved the design and requested native implementation. The app now
implements these decisions. The browser study remains the approved reference;
[implementation captures](implementation/) show production Android composables
with fictional banking responses. These checks do not establish live-bank or
owner-device compatibility.

Open [the interactive study](index.html), [the Home preview](home-proposal.png),
[the QR-sharing preview](share-proposal.png) or
[the login cleanup preview](login-proposal.png). These are browser-rendered
design studies using the app's bundled Murecho fonts and current softer light
palette. All accounts, cards, balances and activity are fictional. Study buttons
simulate navigation; no banking integration or clipboard writes occur.

The job is to read the selected account and act from one Home. Preserve the
current forest header, off-white selected-account card, currency-specific balance,
balance privacy, four shortcuts and three recent transactions. Replace the
Products tab and duplicate deposit-account overview with Home. Compact navigation
becomes Home / Services / More; expanded windows retain the matching native rail.

| Existing feature | Proposed location and behavior |
| --- | --- |
| Selected deposit account | Existing Home card; account-name tap opens Accounts & cards. Selecting a deposit updates this Home, its tools and exact funding context. |
| Complete Products catalogue | Scrollable selector groups deposit accounts, credit products and actual cards. Retain all bank-returned products; deduplicate actual linked identities without inventing relationships. Credit-product summaries without a card record remain reachable as their existing product detail/history boundary. |
| Account number reveal and copy | Expanded Account details under the balance. Number privacy stays separate from balance privacy. Copy remains explicit and sensitive. |
| Transfer, Pay, Statements | Existing four-icon row. Exact selected account/currency and bank capability guards remain authoritative. |
| Receipts / full history | Rename the shortcut History to match its existing destination. View all opens the same full history; rows open individual receipts. |
| Search, incoming/outgoing filters, load more, CSV | Existing full-history child screen; preserve loaded counts, pagination, query, cache, explicit export and return to selected Home. |
| Share account details | QR-code icon (Show account QR code) alongside number reveal/copy in expanded Account details. Opens a QR bottom sheet for that exact account, including bank, bank-authored account label, full account number and currency. Holder appears only when explicitly supplied; the live account model supplies no verified holder/type and neither is inferred from aliases or cards. No balances, history or payment amount. |
| QR document actions | One icon-only row in the shared order Share, Print, Download, Open. Android sharing, printing, explicit PNG saving and external image viewing all use the same QR card with readable details. Accessible names and tooltips identify every action. |
| Scan for Transfer | Inside Transfer after choosing that action. Scanning returns reviewed recipient data to the same transfer draft; preserve the fixed source account and entered data. Resolve only bank-offered recipients, route through explicit registration if required, then return to the original transfer intent. Scanning never submits or authorizes money. |
| Scan for Add beneficiary | Inside the Add beneficiary form after choosing that action. Prefills that draft after reviewing the scan, without automatic validation, registration or navigation to a transfer. Validation and explicit Save remain separate. |
| Linked cards | Compact entries in expanded Account details, with access to every linked card when many exist; full catalogue also available through Accounts & cards. |
| Other cards and credit products | Accounts & cards opens existing read-only card/credit-product detail screens, including supported history, statements and eligible payments. Card administration retains its existing unavailable/official-channel boundary. Credit never becomes deposit funding. |
| Refresh and privacy | Refresh stays in the toolbar; balance privacy stays on the Home card and also masks catalogue balances and activity. No cross-currency total. |
| Services / More | Existing service, tax and card payments; beneficiaries, Settings, Help, token guidance and Logout stay reachable. |
| Back and return | Home is the account root. Child history, receipt, QR and card flows restore the same selected Home, scroll/details context and valid loaded state. Home system Back retains authenticated logout confirmation. |

Account tools are collapsed initially. Opening them makes no request; the screen
grows and scrolls naturally, with navigation fixed. The preview shows the default,
expanded and QR-sharing states side by side. The complete catalogue remains
available by tapping the account name. The optional fixture card only
demonstrates placement; production shows actual bank-returned entries and keeps
missing/failed optional card data quiet. Picker selection preserves balance
privacy; the sample USD account has no supplied activity and never inherits DOP rows.

Scanning has an established purpose before the camera opens. Cancel/failure
returns to the invoking Transfer or Add beneficiary draft, preserving its state;
manual entry and explicit retry remain available. QR-supplied amount/purpose
remain informational until the owner reviews them. Sharing account details is a
different action and contains no scanner. Closing the share view returns to the
expanded Home. Share/Print/Download/Open retain a snapshot of the account shown,
including its currency and leading zeros. Download cancellation writes nothing;
printing uses Android's print dialog; Open uses a compatible external viewer.
No sharing action submits a bank operation. The QR preview assets encode
fictional demo-only version-1 account details using the existing payload schema;
their illustrative full numbers are 0000001111 (DOP) and 0000002222 (USD).

Retain loading, empty, bank-read error and explicit Retry states. A failed recent
read must leave account selection and other destinations usable. Missing accounts
show the existing empty message; accounts and cards remain independently usable.
Refresh/removal must rematch the exact account ID/currency or clear the selection,
never silently fund from another account. Session expiry closes private UI.
An outstanding operation keeps its prominent warning above activity and access to
fresh full-history review/reconciliation; acknowledge only after the existing
checks. No old operation is resubmitted. Financial authorization is unchanged.

Login cleanup removes the root arrow from the signed-out landing page and uses
one bank identity instead of branding both toolbar and welcome region. System
Back may still exit that root. Manual entry retains the existing sheet, explicit
Cancel, password visibility, recovery, remembering and expandable security.
Closing discards manual secrets. Saved-access biometrics still require an
explicit tap; startup does not prompt or submit. The optional login image focuses
on the manual-entry composition; it is not a proposal to bypass the existing
landing page, saved access, terms, setup or bank challenges.

The native implementation updates the linked glossary, semantic layouts and flows,
and all seven offline resource catalogues with adjacent context comments. Tests
use explicit emulator `emulator-5554` and fake transports. No owner device or live
bank is involved. Native capture provenance and verification are recorded beside
the captures.

Evidence reviewed: `BankHome.kt`, `BankHomeState.kt`, `BankDestinations.kt`,
`LiveBankScreen.kt`, `LiveAccountTools.kt`, `LiveCardsUi.kt`,
`SignedOutWelcome.kt`, existing Home instrumentation tests and login/account,
card and QR behavior specs. The linked feature specs now describe the native implementation and preserve unmodeled journey boundaries.

The PNGs are Chromium renders of this study at 1286×1090 (Home) and 460×1090
(login). Native layout captures are separate from these browser study PNGs.
