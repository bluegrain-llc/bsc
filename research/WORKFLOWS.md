# App BSC workflow research

Observed 2026-10-13. Package requested: `dom.com.santacruz`, Banco Múltiple Santa Cruz, Dominican Republic. Do not confuse this bank with Banco Santa Cruz in Argentina or Banco Mercantil Santa Cruz in Bolivia.

## Evidence and confidence

- **Observed UI:** the bank's 18 public Google Play screenshots, downloaded locally. These are promotional images, not authenticated execution. Six distinct screens recur across phone/tablet proportions. Their sample balances, account numbers and dates are illustrative.
- **Documented behavior:** the bank's public September 2026 operational manual, revision 08, downloaded from the document attachment on its official BSC en Línea page. It covers both personal and business channels; availability depends on product, user role and bank configuration. It is stronger evidence of current rules than the older Play description or undated FAQ.
- **Bundled template:** HTML views extracted from the downloaded APK. Templates prove that fields, routes or controls ship in the package. They do not prove that a feature is enabled for every customer or that a request succeeds.
- **Inferred UX:** recommendations below are design choices for the rebuilt app, not claims about the original bank.

User scope was clarified during research: **native Android, real personal-account support required**. Enterprise evidence is retained only to distinguish shared assets and role-dependent behavior. No personal bank account was accessed. No transfer, payment, beneficiary change, token enrollment or bank registration was submitted. A local demonstration cannot verify or substitute for private bank functionality.

## Sources and saved artifacts

| ID | Primary source | What it establishes | Local artifact |
| --- | --- | --- | --- |
| S1 | [Requested Google Play listing](https://play.google.com/store/apps/details?id=dom.com.santacruz&hl=es) | Package identity, developer, declared features, current promotional screens and public reviews | `public/google-play.html`, `public/play-screenshot-01.png` through `18.png` |
| S2 | [Official App BSC page](https://bsc.com.do/canales/app-bsc) | Existing-user migration, immediate registration entry, support, statement/history/points tutorials | `public/app-bsc.html` |
| S3 | [Official BSC en Línea page](https://bsc.com.do/canales/bsc-en-linea) | Official channel URL, registration entry, manual attachment | `public/bsc-en-linea.html` |
| S4 | September 2026 public operational manual, attached to S3 | Authentication, transfer/payment rules, token enrollment, cards, schedules, QR, documents, role restrictions and processing windows | `public/manual-september-2026.pdf`, extracted `.txt` |
| S5 | Older V7 operational manual, attached to S2 | Historical comparison; do not prefer its rules over September revision | `public/manual-v7.pdf`, extracted `.txt` |
| S6 | [Official FAQ](https://bsc.com.do/canales/centro-de-negocios) | Personal access, device/session guidance, recovery and support; contains outdated statements | `public/faq-centro.html`, `public/faq-extracted.json` |
| S7 | [Official locations](https://bsc.com.do/locations) | Searchable branches, ATM/ATH, auto bank and subagent categories, public addresses | `public/locations.html` |
| S8 | [Official service payments](https://bsc.com.do/canales/pagos-de-servicio) | Telecommunications, insurance, general services, education and healthcare categories | `public/payments-services.html` |
| S9 | [Official WhatsApp channel](https://bsc.com.do/canales/whatsapp) | Balance/product guidance, transaction support, lost-card reporting, locations, feedback | `public/whatsapp.html` |
| S10 | [Official channel terms](https://bsc.com.do/empresa/banca-empresa/terminos-y-condiciones-bsc-en-linea-y-app-bsc) | Public terms destination linked by Play | Linked reference |
| S11 | [Official web login](https://bscenlinea.com.do/onlinebanking/) and [APK desktop destination](https://mobile.bscenlinea.com.do/onlinebanking) | Distinct browser form transport, CSRF, fingerprint and reCAPTCHA fields | `public/desktop/onlinebanking.html`, `mobile-desktop.html`, `public-form-audit.json`, `top.js`, `footer.js` |
| S12 | [Official web recovery](https://bscenlinea.com.do/onlinebanking/PasswordReset) and [registration](https://bscenlinea.com.do/onlinebanking/Registration) | Initial publicly rendered forms and submit destinations | `public/desktop/password-reset.html`, `registration.html` |

`public/download-manifest.json` records each downloaded PDF/image's exact URL, byte size and SHA-256. Images are PNG even though Google serves them from extensionless URLs. Downloaded HTML is an observation snapshot, not a replacement for bank documentation. Signed public document URLs may expire; the stable discovery URL is S2 or S3.

Official tutorial links found in S3 hydration data: [cash-account statement](https://www.youtube.com/watch?v=Bp1eyLKZImc), [credit-card statement](https://www.youtube.com/watch?v=xvjtV5egU10), [Santa Cruz points](https://www.youtube.com/watch?v=ZeXb4YgS4_E). S2 also links [cash-account movements](https://www.youtube.com/watch?v=UwAu1GWvR_w). Video content was not watched; titles establish tutorial topics only.

## Public and authenticated areas

S1 declares a public area for bank news, benefits, foreign-exchange rates, FAQs, useful links, contact and location browsing/sharing. Customers can enter registration, recovery and sign-in from it. The private area exposes products, movements, statements, transfers, payments, beneficiaries, profile/security and device settings. The descriptive text retains the former Bancanet name; the official current channel is [BSC en Línea](https://bscenlinea.com.do/onlinebanking/).

The screenshot dashboard groups accounts and credit cards, offers product-category filters, per-product overflow actions, global search/message icons and a favorite-action tray. It masks identifiers and keeps DOP and USD account balances distinct. See screenshots `05` and `01`.

## Entry, enrollment and recovery

**Documented:** existing users update the app, use their current credentials, and may be required to change password during migration (S2). New users follow registration; transaction permissions may require assistance from the contact center or branch. S4 §4.1.1 requires multifactor identity validation and acceptance of channel terms before enrollment completes. Forgotten password recovery is available in the app or web channel; forgotten username requires bank contact. These are separate processes.

**Bundled observations:** current login template has personal username/password and an enterprise form adding company/RNC. It includes password visibility and links to recovery and registration. Current enrollment accepts identification type/number and chooses fields according to ID type. Username availability is checked, then new/confirmed password and password hint are collected. The registration templates and enrollment module coexist, so their presence does not establish which older flow is active.

**Device/token:** S4 §4.1.1.2.4 documents token enrollment using identity document, SMS/email OTP and liveness or another bank-approved method. App token can authorize mobile operations and generate a code for the web channel. Changing phones requires unlinking the former token; if that is unavailable, bank support must disable it. S6 says one active session and one registered device, but its claim that registration removes token requirements conflicts with the newer Express OTP rule. Do not turn that FAQ wording into an authorization shortcut.

**Rebuild:** initial entry must clearly separate fictitious-data demonstration from required real integration. Do not ask for bank passwords in demo. Keep error messages local to fields; preserve entered values; make the keyboard's next/done actions usable. Do not claim native biometrics or live token enrollment until those are implemented and verified.

### Official personal web entry

Public GET of S11 returns a server-rendered personal form with HTTP POST action `/onlinebanking/Welcome/LogOnPersonal?Length=7`. Field names are `UserName`, `Password`, `fp`, `captchaTokenV3`, `Latitude`, `Longitude`, and `__RequestVerificationToken`. A separate enterprise form exists but is outside requested account scope. Inline code calls Google reCAPTCHA v3 with action `homepage_login_personal`, populates browser fingerprint, and submits the ordinary form. Public `top.js`/`footer.js` contain fingerprint logic; searches found no `HMAC`, `hmac`, `encrypt`, `RSA` or mobile `/auth/` strings in those two fetched bundles. That limited absence does not prove there are no other server/session protections.

S12 recovery's first form posts to `/onlinebanking/PasswordReset/Verify`, with `UserId`, `IdentificationType`, `IdentificationNumber`, `fp` and CSRF token. Registration first posts to `/onlinebanking/Registration/Terms?Length=12`, with customer-option field `opt` and CSRF token. No form was submitted, so subsequent OTP/device/session states are unverified.

The browser flow is a distinct contract from the mobile API, not a discovered unauthenticated shortcut. It requires the legitimate browser/captcha/session process; a Custom Tab can expose the bank's official entry but does not by itself provide native API account access. Desktop downloads required disabling certificate verification for **read-only research retrieval** after Python's normal chain validation failed. This is recorded in `desktop/*-entry.json` and `fetch-manifest.json`; never carry that setting into credentialed app transport. APK/mobile API contracts are documented by the API researcher separately.

## Products, movement history and documents

**Observed:** account/card summary shows masked numbers, product name/alias and currency-specific balances. Card detail (`04`) has detail, movement and statement tabs; DOP/USD selection; available and pending balances; credit limit/utilization and cycle information. Receipt (`06`) shows outcome, amount/currency, time, masked origin/destination, concept, reference and receipt action.

**Documented:** S4 §4.1.1.2.1 supports balance/operation/status consultation. §4.1.1.2.17 permits NCF and statements, with PDF/Excel availability by document/product/period. S2 explicitly offers cash-account movement and cash/card-statement guides. S6 places loyalty balance in card statements/details. Cheque images are documented for enabled accounts in web BSC en Línea; universal app availability is unproven.

**Rebuild:** currency belongs to every amount. Never sum USD and DOP into a single number without an explicit conversion. Balance visibility control, account selection, movement search/type filters, receipt details and export belong in core navigation. A CSV generated by the demo is a demo export, not an official bank statement or NCF.

## Transfers

Screenshot `03` observes eight entry types: own accounts, BSC accounts, Express, other banks, international, regional SIP, donations and securities-market funding. A three-stage indicator separates selection, details and confirmation. This establishes menu scope, not all fields or enabled networks.

| Flow | Documented or bundled rule | Requirements for a faithful reconstruction |
| --- | --- | --- |
| Own accounts | S4 §4.1.2.1.2: transfer between current/savings accounts. Bundled form chooses origin and a different destination, amount, concept and optional schedule | Prevent identical origin/destination; validate available balance; review exact debit/credit. A cross-currency transfer needs an explicit quote contract |
| Saved BSC beneficiary | Third-party transfer templates use origin, beneficiary, amount, concept and optional schedule | Show beneficiary name plus masked account; review before authorization; maintain receipt/history |
| Other-bank saved recipient | National interbank transfers use participating networks and institution-dependent processing (S4 §4.1.2.1.9, §7.2) | Bank/account type/identifier/currency must match destination; show network, charges and expected processing when known |
| Express | S4 permits transfer without prior beneficiary registration. Other-bank form includes financial institution, account type/number, recipient ID type/number and amount; optional save, alias, comment and email notice | Preserve identity checks. The September manual specifically requires SMS OTP before other-bank Express execution; do not omit it based on device FAQ |
| International | S4 §4.1.2.1.10: own or third-party foreign account, same-currency debit or conversion plus applicable charges | Beneficiary/bank details, currency, fees, quote and execution timing must be sourced; screenshots alone are insufficient |
| Regional SIP / donations / market funding | Visible menu entries. Bundled SIP and related transfer views provide additional static evidence | Keep distinct workflows. Do not relabel a local standard transfer as these operations |

S4 says insufficient available funds prevent execution. Third-party payments may be one-off or recurring, and chronological scheduled execution depends on funds at execution time. The rebuilt client must distinguish draft/review, authorized, pending and completed states. A receipt view alone cannot establish final settlement. Currency-selector markup in bundled own/BSC/interbank/SIP/Express amount forms is commented out; do not claim an active transfer currency toggle from it. Card-payment currency selection is active.

S4 §7.2 documents access 24/7 but separate processing windows: internal orders generally 08:00–21:00; ACH intake 09:00–13:00 for same-day 13:00 effectiveness and later intake next business day; BCRD instant payments 07:00–23:00 with a weekday 16:00–18:30 interruption. International timing depends on correspondent/destination. Treat these as the manual's dated rules, not permanently hard-coded promises.

## Payments

Screenshot `02` observes own/BSC/other-bank card payments, own/BSC/other-bank loan payments, and registered/new service payments. The same three-stage progression separates selection, details and confirmation. S8 lists provider categories, not an exhaustive provider list.

**Documented:** S4 §4.1.2.1.5 ties service payment availability and due amounts to the billing institution. §4.1.2.1.7 permits one-off/recurrent card and loan payment from an account, subject to amount due and funds available. §4.1.1.2.15 documents schedules with source account, beneficiary, amount, available frequency, review and confirmation. Source availability and overdue/partial-payment rules must come from the bank, not from a screenshot sample.

**Rebuild:** registered bills show provider, masked contract, outstanding amount and state. Own-card payment shows matching-currency balance and due amount. Review includes recipient/product, source, debit, fee and concept; test authorization is explicit; successful local payment updates account, bill/card and ledger together. Loans and new-provider registration are separate observed scope even if not yet implemented in the local demo.

## Beneficiaries and QR

S1 declares add/delete of third-party accounts; the favorite tray exposes beneficiary creation. S4 §4.1.1.2.16 documents generating/sharing authorized account details in QR form and adding beneficiaries from scanned or manually registered information. QR is an account-identification helper, not payment authorization. Express can optionally save a recipient and alias after validations.

**Rebuild:** beneficiary form needs person/name or alias, bank, account/type and currency, with duplicate and malformed-entry handling. Deletion must clearly describe that it removes a saved recipient, not the recipient's bank account. QR encoding compatibility requires actual original payload evidence; do not invent a payload and claim it interoperates with BSC.

## Cards, profile and support

S4 documents card activation, temporary block and unblock for eligible cards, cash advance to own accounts, and digital-wallet provisioning. Blocking requires token validation; a digitally blocked card can be unblocked through the eligible channel, but cards blocked elsewhere or for regulatory/security reasons cannot universally be unblocked. Wallet provisioning depends on card eligibility, security checks and device/provider support. Card limit-increase requests, claims, cancellations, points redemption/transfer and cheque views are documented primarily through web BSC en Línea; do not assume all are app capabilities.

S1 declares personal information, password, secret-question/answer and fingerprint settings. Current security behavior should follow newer token/identity evidence rather than assuming every old setting remains required.

Contact center: **809-726-1000**, as published by S2/S3/S6. Play app-support email: **appmobilebsc@bsc.com.do**. Official WhatsApp destination from S9: [Banco Santa Cruz WhatsApp](https://wa.me/+18097261000); public channel describes transaction support and lost credit/debit card reporting. S7 offers search and branch/ATH/auto-bank/subagent filters. Public address examples include Lope de Vega, Av. Lope de Vega No. 21, Ens. Naco, Santo Domingo; and Ágora Mall, Av. John F. Kennedy, basement -1, Santo Domingo. Hours/contact/map details require their current data source.

## Evidence-backed UX priorities

Public reviews on S1 are individual reports, not independently reproduced failures. They report keyboard overlays hiding typed inputs, slow loading, stale balances after currency/account transfers, and poorly displayed movements. They justify these reconstruction priorities:

1. Phone-native spacing and keyboard-aware scrolling; every field and primary action remains reachable.
2. Refreshable balances/history with visible loading, last refresh and recoverable error state.
3. After an operation, update all affected local balances/history together; do not require logout/login.
4. Review amount/currency, recipient, available balance, fee and timing before authorization.
5. Preserve draft values when going back; prevent double-submission and duplicate debits.
6. Receipts remain searchable/shareable; pending status remains distinct from success.
7. Accessible labels, text contrast, touch targets, privacy masking and clear errors.

These improvements are inferred design requirements. They do not authorize bypassing bank OTP, device, identity or permission controls.

## Scope and unresolved evidence

The user's current requirement includes **live personal account support**. Completion requires legitimate bank authentication and real account reads in the rebuilt application; a local demo or a link to the bank portal does not alone prove this requirement. Actual money movement must respect all bank checks and user authorization. International/SIP/Express/donations/market transfers, loan/third-party/other-bank payments, new-service registration, QR compatibility, scheduled execution, card activation/block/wallet/cash-advance, real onboarding, live OTP and full document formats each need their own implementation/verification before claiming original feature parity.

Live endpoint authentication contracts, permission eligibility, server validations, fees, network timing and actual settlement cannot be established by promotional screens or templates alone. API research is maintained separately. Preserve these distinctions in the final delivery: downloaded original, investigated static/public evidence, working demo, and unverified live bank integration are separate deliverables.

## Exact APK template evidence

Paths below are relative to `research/apk/extracted/assets/www/app/`. Lines refer to extracted original templates, not rebuilt app source. Read-only field audit excluded HTML comments.

| Scope | Observed field sequence and constraints | Evidence |
| --- | --- | --- |
| Personal sign-in | Required username/password; password visibility; recovery; registration. Username pattern 3–30 allowed characters while other length attributes say 80; password minimum 6/input limit 80. These are original inconsistencies, not preferred new validation | `module/login/login.html:27`, `:30`, `:37`, `:48`, `:102` |
| Login second factor / device wait | Mechanism template has SMS/PUSH/EMAIL/VIP choices with placeholder descriptions; server availability unproven. Device response views distinguish new-device request from pending linking, show bank-provided waiting duration and direct use of previously validated device. Do not locally shortcut the bank's approval period | `module/login/mechanism.html:9`, `:22`, `:35`, `:48`; `module/login/loginPendingLink/loginPendingLink.html:1`, `:13`, `:29`, `:42`, `:46` |
| Digital token UI | Activation requires accepted legal contract. Public token view displays security code/countdown and copy action. Private submenu supports activation, QR activation from Internet Banking and unlinking. No token secret was copied or used | `module/publicToken/private/tokenActivationContract.html:2`, `:13`, `:21`; `public/publicToken.html:31`, `:44`, `:53`, `:74`; `private/otpSubmenu.html:4`, `:27`, `:55` |
| Enrollment identity/contact | Customer type; identification type/number; existing phone/email validation; information review; dynamically supplied additional-information forms. Passport and national-ID/RNC branches have differing patterns/lengths | `module/enrollment/views/register.html:3`, `authentication.html:5`, `:11`, `:23`, `:44`, `numberValidation.html:3`, `emailValidation.html:3`, `information.html:8`, `:48`, `generalInformation.html:3` |
| Enrollment access | Username availability on blur; new/confirmed password; hint. Displayed password rules: 8–20 characters, uppercase, lowercase, one of `!@#$%`; hint required/max 20. Username availability/pattern and visible minimum-length message disagree | `module/enrollment/views/access.html:11`, `:17`, `:30`, `:44`, `inputValidatePassword/template.html:5`, `:18`, `:26`, `:30`, `:34`, `:38`, `:46` |
| Enrollment completion | Accepted terms and accepted contract gate continuation; confirmation displays customer/contact/access information; customer-create handler; returned contract/voucher/login link. Controller route ordering remains to be verified | `module/enrollment/views/terms.html:9`, `:23`, `contract.html:9`, `:23`, `confirmation.html:119`, `voucher.html:37`, `:41` |
| Public recovery | Username and identification type/number; validate user; conditional verification code; password-change view; voucher/login. Some account/product/repeat/hint markup is commented out | `module/changePublicPassword/views/form.html:2`, `:13`, `:17`, `:70`, `:76`, `:83`, `change.html:4`, `:10`, `:40`, `:60`, `voucher.html:28` |
| Authenticated password change | Current/new/repeated password and hint; valid form and hint distinct from password; original strength guidance | `module/changePassword/templates/form.html:22`, `:30`, `:35`, `:46`, `:52`, `:71` |
| Own-account transfer | Origin, different destination, amount, concept, optional schedule, check/review/submit/voucher | `module/transferIndividual/myAccountsForm.html:2`, `:9`, `:22`, `:50`, `:64`, `:79`, `baseConfirmTransaction.html:4`, `baseTransactionBoucher.html:29` |
| BSC beneficiary transfer | Origin, saved beneficiary; empty list offers add; amount, optional concept/schedule, check/review/submit/voucher | `module/transfersThirdparty/thirdPartyTransferences.html:6`, `:11`, `:27`, `:34`, `:58`, `:97`, `:109`, `thirdPartyConfirmTransaction.html:1` |
| Interbank / SIP | Origin, saved beneficiary, amount, concept/schedule, check/review/submit/voucher; inactive FX-agreement markup does not prove functionality | `module/interbankingTransfer/interbanking.html:1`, `:14`, `:27`, `:58`, `:73`, `:88`; `module/regionalsSipTransfer/interbanking.html:1`, `:14`, `:27`, `:55`, `:88`, `:103` |
| Express | Origin/raw destination number; explicit destination validation; recipient identity/profile and amount/concept become available; review/submit/voucher. Editing destination invalidates validation; submit disabled while validating | `module/payExpress/form.html:6`, `:17`, `:19`, `:28`, `:48`, `:91`, `:112`, `:123`, `:128`, `confirmation.html:2`, `voucher.html:31` |
| Service payment | Origin, saved service, returned amount choices, concept/schedule, check/review/submit/voucher. Presets: minimum, cutoff balance, current balance, other; choices depend on returned availability/partial-payment flags | `module/paymentIndividualServices/services.html:1`, `:9`, `:23`, `:25`, `:51`, `:67`, `serviceDetail.html:11`, `:30`, `:49`, `:68`, `:79` |
| Card payment | Origin, card, active currency selection, minimum/cash-payment/current/other amount, concept/schedule, check/review/submit/voucher; returned flags gate options | `module/paymentIndividualCC/creditCard.html:1`, `:10`, `:25`, `:46`, `:48`, `:55`, `:94`, `:109`, `creditcardBalanceDetails.html:3`, `:22`, `:41`, `:61`, `:81`, `:93` |

Bundled confirmation templates include commission, tax label and total debit; the tax label mentions 0.20%, which is static evidence, **not verification of the current applicable tax** (`module/transferIndividual/baseConfirmTransaction.html:64`, `:68`, `:72`, `:90`, `:98`). Vouchers can distinguish success from pending required approvals (`module/transferIndividual/baseTransactionBoucher.html:26`, `module/regionalsSipTransfer/thirdPartyTransactionBoucherSIP.html:92`). Legacy `module/register` and current `module/enrollment` must not be conflated. A bundled modern contact template has repeated/unrelated bindings, so its presence alone is particularly weak evidence of a working contact-change flow.
