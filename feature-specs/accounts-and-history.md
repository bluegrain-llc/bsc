# Accounts and History

## Summary

Read bank-owned products, recent Home activity and explicitly requested full history, keeping DOP
and USD separate and providing deliberate disclosure, search and CSV export.

## Behavior

History receipts present the recorded movement, account, description, bank date and supplied reference as readable native facts. One shared icon-only row provides Share, Print, Download and Open in that order, with matching icons, localized accessible names and tooltips across document screens. Open delegates the generated, unchanged receipt PDF to an external reader; demo and operation PDF previews retain their existing page/zoom controls. The history qualification remains visible and is retained in the PDF.

After trusted authentication, Home selects the first eligible deposit account in
bank order and loads recent activity automatically. Home, Products, Services and
More use bottom navigation on phones and a rail from 600 dp; child forms, account
and card details, verification, statements and receipts hide it. Android Back from
another root returns Home, then requests logout confirmation. Home account changes
retarget Transfer, Pay, receipt-history selection and Statements; no funding
substitution is allowed. Activity uses one shared memory-only account/currency/page
read cache, joins pending history reads, cancels obsolete selections and ignores
late responses. Inline loading, empty, retry and errors leave destination tabs
usable. Refresh, completed/uncertain operations and logout invalidate cached data.
Home shows the latest three actual records with View all, respecting balance
privacy. Products retains account/card details. Services opens existing registered
service, tax and card-payment forms; More owns recipients, settings, pending token guidance, help
and logout. These entries preserve their linked behavior boundaries.


Account names in the home, details and history use display-only separated label parts rather than slash-packed strings. Repeated holder names collapse regardless of case; headings omit exact known account identifiers even with spacing, hyphens or equivalent leading zeros, and omit the separately displayed currency. Unknown label parts remain intact. Complete known account identifiers remain in the separate masked number field. Own-account pickers show bank-reported available funds, including unique full-number matches with equivalent leading zeros and known currency aliases; privacy still masks those amounts and unknown/ambiguous values are never invented.

After trusted login, accounts load from the actual account response using available
balances. Read failures show the original bank error/code inline with explicit
Retry; they never seed demo data or repeat requests automatically. Session
closure remains prominent rather than a correctable read error. Accounts become usable
independently of optional background card reads. Every successful catalogue
refresh, including explicit Retry after a failed detail refresh, rematches the
selected account by the same ID/currency to its newly returned row. Current
balance and related product/card associations update together; if that account
is absent, clear its selection rather than substitute another account. Refresh invalidates dependent
transfer contexts and statement selections; logout clears private memory.

Home presents one selected eligible deposit account, account-scoped shortcuts and the latest three actual transactions. Products presents the complete account/card catalogue with explicit details/history actions. Refresh remains in the root toolbar; Home balance privacy is on the selected account card and Products retains its toolbar control. More exposes beneficiaries, Settings, pending token guidance, Help and Logout. Active-token status and revocation remain in Settings. Nonurgent token guidance belongs in More. Read errors, session closure and money uncertainty retain prominent positions. No greeting or ledger values are invented.

Tapping an account opens details/actions. Details and history show the account
name without a repeated masked-number/currency subtitle. The balance card shows
the amount and currency without a deposit-balance caption; credit products retain
the available-credit label. The separate account-number row keeps its existing
reveal/hide and copy controls. Full history opens explicitly from Home Receipts/View all or from Products account actions. Its first page reuses Home’s actual activity read for the same account/currency; other pages require explicit loading. Back from a Home entry returns Home; Back from a Products entry returns details. Per-account loaded rows, pagination, query and
direction survive Back and reopening without another bank read. Explicit history
refresh replaces that history; account refresh, committed money operations and
logout/expiry invalidate cached histories. Entering a transfer's Unknown result
with an outstanding durable money marker immediately refreshes the pending-operation banner and
invalidates both cached histories and active rows, pagination, counts, filters
and reconciliation controls. Selecting another account cannot cache those stale
rows again. Its later history entry must complete a fresh read before history
reconciliation becomes available. A later successful checked acknowledgment can clear the marker but cannot
restore those invalidated rows, even after Back and a different-account round
trip. Normal unsubmitted transfer Back continues to preserve loaded histories. A failed fresh read from the unresolved
result shortcut cannot restore a pre-operation cached snapshot: leaving and
reentering the account requires another fresh read, and reconciliation remains
unavailable until that read succeeds. Failed first reads stay unloaded with
explicit retry. A failed load-more read preserves already loaded rows and filters; it cannot
silently replace them with a successful empty result. Explicit refresh invalidates
the old rows before reloading; a failed refresh leaves history unloaded. Search over loaded title/reference/detail
and incoming/outgoing filters operate locally without additional bank calls. Show
visible and loaded counts and the bank-reported total where more records exist;
do not present a partial loaded list as complete history.

Balance privacy masks account/card summaries, history amounts and picker balances.
Entered/reviewed transaction amounts remain readable for authorization. Account
numbers are masked separately; reveal/hide and copy
are explicit actions. Live account details and history use a compact row with
eye and copy icon buttons, localized accessibility labels and 48 dp touch targets.
Copy marks account text sensitive on supported Android
versions. Neither setting redacts the original contents of explicitly shared
CSV/PDF documents.

CSV export includes only the current account's loaded, filtered rows. Preserve signed
minor units, explicit currency, stable machine-readable dates/columns and original
bank text. Quote embedded separators/newlines and neutralize spreadsheet formulas
in untrusted text while keeping signed amounts numeric. Exporting never fetches
additional transactions. Android Sharesheet receives a temporary read-only URI to
the private export cache; exports older than one day are removed on launch/export.

Public FAQ uses its public response without submitting personal login. Failed
FAQ reads show inline bank feedback and explicit Retry; opening the failed
surface, language changes and dismissal never retry automatically. Unknown bank
prose stays bank-authored; display conversion follows
[language-and-accessibility](language-and-accessibility.md).

Every loaded account-history row, including incoming credits and entries without a
reference, opens a transaction receipt. It uses only the recorded description, signed
amount/currency, masked account, exact bank date and supplied reference. Missing payee,
fees and settlement status are not invented. A visible qualification identifies the PDF
as a history copy, not a bank certification or final-settlement confirmation. Viewing,
printing, saving and sharing perform no bank requests. Labels follow the selected app
language across all seven offline languages; bank text remains unchanged. Back restores
loaded rows, search and direction without fetching again. Saved/printed copies contain
the amount even when summary balance privacy is enabled, following explicit selection.
PDF save/share retention, cancellation and original-session checks follow
[receipt exports](transfers-and-payments.md#behavior); printing validates that same
session before layout and during writes, with cancellation/local errors in Android.

## User Flows

### accounts

| State | Meaning | Layout |
| --- | --- | --- |
| <a id="accounts-home"></a>accounts-home | [Home ready](ui/glossary.md#s-home) | [home](ui/layouts.md#home) |
| <a id="accounts-services"></a>accounts-services | [Services ready](ui/glossary.md#s-services) | [services](ui/layouts.md#services) |
| <a id="accounts-more"></a>accounts-more | [More ready](ui/glossary.md#s-more) | [more](ui/layouts.md#more) |
| <a id="accounts-home-transfer"></a>accounts-home-transfer | [Other transfers and payments](ui/glossary.md#s-other-transfer); Home-scoped transfer entry retains invoking context at the [transfer behavior boundary](transfers-and-payments.md#behavior). | — |
| <a id="accounts-list"></a>accounts-list | [Accounts ready](ui/glossary.md#s-accounts) | [accounts](ui/layouts.md#accounts) |
| <a id="accounts-detail"></a>accounts-detail | [Account selected](ui/glossary.md#s-details) | [details](ui/layouts.md#details) |
| <a id="accounts-history"></a>accounts-history | [History loaded](ui/glossary.md#s-history) | [history](ui/layouts.md#history) |
| <a id="accounts-receipt"></a>accounts-receipt | [History receipt open](ui/glossary.md#s-history-receipt) | [history-receipt](ui/layouts.md#history-receipt) |
| <a id="accounts-reconcile"></a>accounts-reconcile | [Owner check pending](ui/glossary.md#s-reconcile) | [reconcile](ui/layouts.md#reconcile) |
| <a id="accounts-logout"></a>accounts-logout | [Session closure pending](ui/glossary.md#s-logout) | [logout](ui/layouts.md#logout) |
| <a id="accounts-other"></a>accounts-other | [Statements](ui/glossary.md#s-statements); [Statements](statements.md#behavior) | — |
| <a id="accounts-qr"></a>accounts-qr | [Recipient QR](ui/glossary.md#s-qr); [Recipient QR](recipient-qr.md#behavior) | — |
| <a id="accounts-cards"></a>accounts-cards | [Cards](ui/glossary.md#s-cards); [Cards](cards.md#behavior) | — |
| <a id="accounts-payments"></a>accounts-payments | [Other transfers and payments](ui/glossary.md#s-other-transfer); [Payments and other transfers](transfers-and-payments.md#behavior) | — |
| <a id="accounts-beneficiaries"></a>accounts-beneficiaries | [Beneficiary management](ui/glossary.md#s-beneficiaries); [Beneficiaries](beneficiaries.md#behavior) | — |
| <a id="accounts-token"></a>accounts-token | [Native token help](ui/glossary.md#s-token-help); [Native token](native-token.md#behavior) | — |
| <a id="accounts-settings"></a>accounts-settings | [Settings and public FAQ](ui/glossary.md#s-settings); [Language/settings and FAQ](language-and-accessibility.md#behavior) | — |
| <a id="accounts-history-pending"></a>accounts-history-pending | [History not loaded](ui/glossary.md#s-history-pending) | [history](ui/layouts.md#history) |

| From | Trigger | Element | Outcome | To |
| --- | --- | --- | --- | --- |
| accounts-list | [Choose account](ui/glossary.md#a-select) | [accounts-row](ui/layouts.md#accounts-row) | [Bank account](ui/glossary.md#c-account) | [accounts-detail](#accounts-detail) |
| accounts-list | [Read activity](ui/glossary.md#a-history) | [accounts-history-entry](ui/layouts.md#accounts-history-entry) | [Account activity](ui/glossary.md#c-history); no retained loaded history: select account and request activity explicitly. | [accounts-history-pending](#accounts-history-pending) |
| accounts-list | [Read activity](ui/glossary.md#a-history) | [accounts-history-entry](ui/layouts.md#accounts-history-entry) | [Account activity](ui/glossary.md#c-history); retained loaded history: restore rows and filters without a bank request. | [accounts-history](#accounts-history) |
| accounts-detail | [Start transfer](ui/glossary.md#a-transfer) | [details-transfer](ui/layouts.md#details-transfer) | [Funding account](ui/glossary.md#c-source) | [own-transfer](transfers-and-payments.md#own-transfer) |
| accounts-detail | [Read activity](ui/glossary.md#a-history) | [details-history](ui/layouts.md#details-history) | [Account activity](ui/glossary.md#c-history); Only without retained loaded history: history view opens immediately; loading feedback precedes data; read failure leaves history unloaded and cannot enable reconciliation. | [accounts-history-pending](#accounts-history-pending) |
| accounts-detail | [Read activity](ui/glossary.md#a-history) | [details-history](ui/layouts.md#details-history) | [Account activity](ui/glossary.md#c-history); retained loaded history: restore rows and filters without a bank request. | [accounts-history](#accounts-history) |
| accounts-detail | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) | [accounts-detail](#accounts-detail) |
| accounts-history | [View transaction receipt](ui/glossary.md#a-open-receipt) | [history-view-receipt](ui/layouts.md#history-view-receipt) | [Receipt PDF](ui/glossary.md#c-receipt-pdf); selected loaded row; snapshot actual data and original bank session without a bank request. | [accounts-receipt](#accounts-receipt) |
| accounts-receipt | [Back](ui/glossary.md#a-back) | [hr-back](ui/layouts.md#hr-back) | [Account activity](ui/glossary.md#c-history); when opened from history, restore retained rows and filters without another read. | [accounts-history](#accounts-history) |
| accounts-receipt | [Save receipt PDF](ui/glossary.md#a-save-receipt) | [hr-save](ui/layouts.md#hr-save) | [Receipt PDF](ui/glossary.md#c-receipt-pdf); local action only; exports validate original [bank session](ui/glossary.md#c-session), cancellation preserves history and local failure cannot change bank status. | [accounts-receipt](#accounts-receipt) |
| accounts-receipt | [Share bank evidence](ui/glossary.md#a-share) | [hr-share](ui/layouts.md#hr-share) | [Receipt PDF](ui/glossary.md#c-receipt-pdf); local action only; exports validate original [bank session](ui/glossary.md#c-session), cancellation preserves history and local failure cannot change bank status. | [accounts-receipt](#accounts-receipt) |
| accounts-receipt | [Print receipt](ui/glossary.md#a-print-receipt) | [hr-print](ui/layouts.md#hr-print) | [Receipt PDF](ui/glossary.md#c-receipt-pdf); local action only; exports validate original [bank session](ui/glossary.md#c-session), cancellation preserves history and local failure cannot change bank status. | [accounts-receipt](#accounts-receipt) |
| accounts-receipt | [Open document](ui/glossary.md#a-open-document) | [hr-open](ui/layouts.md#hr-open) | [Receipt PDF](ui/glossary.md#c-receipt-pdf); explicit export with read-only URI grant; original [bank session](ui/glossary.md#c-session) is validated before dispatch. External cancellation preserves the history and monetary outcome. | [accounts-receipt](#accounts-receipt) |
| accounts-receipt | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session); discard receipt and private history, reject pending exports; retain any money uncertainty marker. | [login-home](session-and-login.md#login-home) |
| accounts-history | [Back](ui/glossary.md#a-back) | [history-back](ui/layouts.md#history-back) | [Invoking context](ui/glossary.md#c-return-context); opened from account details. | [accounts-detail](#accounts-detail) |
| accounts-history | [Back](ui/glossary.md#a-back) | [history-back](ui/layouts.md#history-back) | [Invoking context](ui/glossary.md#c-return-context); opened from Home; retain selected account and return without another read. | [accounts-home](#accounts-home) |
| accounts-detail | [Back](ui/glossary.md#a-back) | [details-back](ui/layouts.md#details-back) | [Bank account](ui/glossary.md#c-account) | [accounts-list](#accounts-list) |
| accounts-list | [Back](ui/glossary.md#a-back) | [accounts-back](ui/layouts.md#accounts-back) | [Banking destinations](ui/glossary.md#c-navigation); retain selected Home account, no bank write. | [accounts-home](#accounts-home) |
| accounts-history | [Edit value](ui/glossary.md#a-edit) | [history-search](ui/layouts.md#history-search) | [Account activity](ui/glossary.md#c-history) | [accounts-history](#accounts-history) |
| accounts-history | [Edit value](ui/glossary.md#a-edit) | [history-direction](ui/layouts.md#history-direction) | [Account activity](ui/glossary.md#c-history) | [accounts-history](#accounts-history) |
| accounts-history | [Read activity](ui/glossary.md#a-history) | [history-more](ui/layouts.md#history-more) | [Account activity](ui/glossary.md#c-history) | [accounts-history](#accounts-history) |
| accounts-history | [Share bank evidence](ui/glossary.md#a-share) | [history-export](ui/layouts.md#history-export) | [Activity CSV export](ui/glossary.md#c-export); loaded history with nonempty filtered rows only; successful file creation and Sharesheet launch clear any local export error, without fetching bank activity or confirming recipient delivery. | [accounts-history](#accounts-history) |
| accounts-history | [Share bank evidence](ui/glossary.md#a-share) | [history-export](ui/layouts.md#history-export) | [Activity CSV export](ui/glossary.md#c-export) · [Request feedback](ui/glossary.md#c-feedback); loaded history with nonempty filtered rows only; a local file/share exception shows passive inline feedback and retains the history/filters for retry through Export. No bank request or modal acknowledgment. | [accounts-history](#accounts-history) |
| accounts-history | [Open reconciliation](ui/glossary.md#a-ask-reconcile) | [history-reconcile](ui/layouts.md#history-reconcile) | [Owner reconciliation](ui/glossary.md#c-reconcile) | [accounts-reconcile](#accounts-reconcile) |
| accounts-reconcile | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); parent idle/session closure discards the pending surface and private context, returns to signed-out home with any session notice, and retains any durable money uncertainty without acknowledgment or replay. | [login-home](session-and-login.md#login-home) |
| accounts-reconcile | [Toggle choice](ui/glossary.md#a-toggle) | [reconcile-checked](ui/layouts.md#reconcile-checked) | [Owner reconciliation](ui/glossary.md#c-reconcile) | [accounts-reconcile](#accounts-reconcile) |
| accounts-reconcile | [Acknowledge checked status](ui/glossary.md#a-reconcile) | [reconcile-confirm](ui/layouts.md#reconcile-confirm) | [Money uncertainty marker](ui/glossary.md#c-marker) · [Owner reconciliation](ui/glossary.md#c-reconcile); Requires checked owner confirmation and idle UI; history entry additionally requires loaded history. Clears only money marker, never proves settlement or repeats funds. Record passive [request feedback](ui/glossary.md#c-feedback) confirming the review; retain it through account Back navigation until the host starts its next bank request or closes the [bank session](ui/glossary.md#c-session). | [accounts-history](#accounts-history) |
| accounts-reconcile | [Back](ui/glossary.md#a-back) | [reconcile-cancel](ui/layouts.md#reconcile-cancel) | [Money uncertainty marker](ui/glossary.md#c-marker); only while the originating [bank session](ui/glossary.md#c-session) remains current; cancellation retains the marker and underlying context. | [accounts-history](#accounts-history) |
| accounts-reconcile | [Request failure](ui/glossary.md#e-error) | — | [Money uncertainty marker](ui/glossary.md#c-marker) · [Request feedback](ui/glossary.md#c-feedback) | [accounts-history](#accounts-history) |
| accounts-logout | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); parent idle/session closure discards the pending surface and private context, returns to signed-out home with any session notice, and retains any durable money uncertainty without acknowledgment or replay. | [login-home](session-and-login.md#login-home) |
| accounts-logout | [Back](ui/glossary.md#a-back) | [logout-cancel](ui/layouts.md#logout-cancel) | [Invoking context](ui/glossary.md#c-return-context); Only while the originating [bank session](ui/glossary.md#c-session) remains current and logout was opened from [accounts-list](#accounts-list); dismiss dialog without changing session or selected account. | [accounts-list](#accounts-list) |
| accounts-logout | [Back](ui/glossary.md#a-back) | [logout-cancel](ui/layouts.md#logout-cancel) | [Invoking context](ui/glossary.md#c-return-context); Only while the originating [bank session](ui/glossary.md#c-session) remains current and logout was opened from [accounts-detail](#accounts-detail); dismiss dialog without changing session or selected account. | [accounts-detail](#accounts-detail) |
| accounts-logout | [Back](ui/glossary.md#a-back) | [logout-cancel](ui/layouts.md#logout-cancel) | [Invoking context](ui/glossary.md#c-return-context); Only while the originating [bank session](ui/glossary.md#c-session) remains current and logout was opened from [accounts-history](#accounts-history); dismiss dialog without changing session or selected account. | [accounts-history](#accounts-history) |
| accounts-logout | [Back](ui/glossary.md#a-back) | [logout-cancel](ui/layouts.md#logout-cancel) | [Invoking context](ui/glossary.md#c-return-context); Only while the originating [bank session](ui/glossary.md#c-session) remains current and logout was opened from [accounts-history-pending](#accounts-history-pending); dismiss dialog without changing session or selected account. | [accounts-history-pending](#accounts-history-pending) |
| accounts-logout | [Back](ui/glossary.md#a-back) | [logout-cancel](ui/layouts.md#logout-cancel) | [Invoking context](ui/glossary.md#c-return-context); Only while the originating [bank session](ui/glossary.md#c-session) remains current and logout was opened from [auth-login-challenge](bank-authorization.md#auth-login-challenge); preserve provisional login and its pending authorization, without private account access. | [auth-login-challenge](bank-authorization.md#auth-login-challenge) |
| accounts-logout | [Back](ui/glossary.md#a-back) | [logout-cancel](ui/layouts.md#logout-cancel) | [Invoking context](ui/glossary.md#c-return-context); Only while the originating [bank session](ui/glossary.md#c-session) remains current and logout was opened from [auth-login-question](bank-authorization.md#auth-login-question); preserve provisional login and its pending authorization, without private account access. | [auth-login-question](bank-authorization.md#auth-login-question) |
| accounts-logout | [Back](ui/glossary.md#a-back) | [logout-cancel](ui/layouts.md#logout-cancel) | [Invoking context](ui/glossary.md#c-return-context); Only while the originating [bank session](ui/glossary.md#c-session) remains current and logout was opened from [auth-login-combined](bank-authorization.md#auth-login-combined); preserve provisional login and its pending authorization, without private account access. | [auth-login-combined](bank-authorization.md#auth-login-combined) |
| accounts-logout | [Back](ui/glossary.md#a-back) | [logout-cancel](ui/layouts.md#logout-cancel) | [Invoking context](ui/glossary.md#c-return-context); Only while the originating [bank session](ui/glossary.md#c-session) remains current and logout was opened from [auth-login-contract](bank-authorization.md#auth-login-contract); preserve provisional login and its pending authorization, without private account access. | [auth-login-contract](bank-authorization.md#auth-login-contract) |
| accounts-logout | [Back](ui/glossary.md#a-back) | [logout-cancel](ui/layouts.md#logout-cancel) | [Invoking context](ui/glossary.md#c-return-context); Only while the originating [bank session](ui/glossary.md#c-session) remains current and logout was opened from [auth-login-unsupported](bank-authorization.md#auth-login-unsupported); preserve provisional login and its pending authorization, without private account access. | [auth-login-unsupported](bank-authorization.md#auth-login-unsupported) |
| accounts-logout | [Confirm logout](ui/glossary.md#a-close-session) | [logout-confirm](ui/layouts.md#logout-confirm) | [Bank session](ui/glossary.md#c-session) | [login-home](session-and-login.md#login-home) |
| accounts-logout | [Request failure](ui/glossary.md#e-error) | — | [Bank session](ui/glossary.md#c-session) · [Request feedback](ui/glossary.md#c-feedback) | [login-home](session-and-login.md#login-home) |
| accounts-list | [Open another journey](ui/glossary.md#a-other) | [accounts-linked-cards](ui/layouts.md#accounts-linked-cards) | [Account-linked cards](ui/glossary.md#c-linked-cards) · [Invoking context](ui/glossary.md#c-return-context); preview opens card details over the retained account list; card internals and their return handling remain the linked boundary. | [accounts-cards](#accounts-cards) |
| accounts-detail | [Open another journey](ui/glossary.md#a-other) | [details-statements](ui/layouts.md#details-statements) | [Journey boundary](ui/glossary.md#c-boundary) | [accounts-other](#accounts-other) |
| accounts-other | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Request feedback](ui/glossary.md#c-feedback); Recognized session failure at the [statements boundary](statements.md#behavior) closes the parent, removes private previews and cached account/history data, and preserves durable uncertainty without retry. | [login-home](session-and-login.md#login-home) |
| accounts-detail | [Open another journey](ui/glossary.md#a-other) | [details-share-qr](ui/layouts.md#details-share-qr) | [Journey boundary](ui/glossary.md#c-boundary) | [accounts-qr](#accounts-qr) |
| accounts-detail | [Open another journey](ui/glossary.md#a-other) | [details-cards](ui/layouts.md#details-cards) | [Journey boundary](ui/glossary.md#c-boundary) | [accounts-cards](#accounts-cards) |
| accounts-detail | [Open another journey](ui/glossary.md#a-other) | [details-payment](ui/layouts.md#details-payment) | [Journey boundary](ui/glossary.md#c-boundary) | [accounts-payments](#accounts-payments) |
| accounts-list | [Refresh](ui/glossary.md#a-refresh) | [accounts-refresh](ui/layouts.md#accounts-refresh) | [Bank account](ui/glossary.md#c-account); reload catalogue and invalidate dependent transfer contexts; keep the account-list surface for both empty and nonempty results. | [accounts-list](#accounts-list) |
| accounts-list | [Retry read](ui/glossary.md#a-retry-read) | [accounts-retry-read](ui/layouts.md#accounts-retry-read) | [Request feedback](ui/glossary.md#c-feedback) · [Account activity](ui/glossary.md#c-history); explicit retry of the affected read only; retain loaded content and filters on failure, no money instruction or reconciliation acknowledgment. | [accounts-list](#accounts-list) |
| accounts-detail | [Retry read](ui/glossary.md#a-retry-read) | [details-retry-read](ui/layouts.md#details-retry-read) | [Request feedback](ui/glossary.md#c-feedback) · [Bank account](ui/glossary.md#c-account); successful catalogue retry still offers the same account ID/currency: replace its selected row with current bank balance/product/card associations and retain details. No money instruction or reconciliation acknowledgment. | [accounts-detail](#accounts-detail) |
| accounts-detail | [Retry read](ui/glossary.md#a-retry-read) | [details-retry-read](ui/layouts.md#details-retry-read) | [Request feedback](ui/glossary.md#c-feedback) · [Bank account](ui/glossary.md#c-account); successful catalogue retry has no matching account ID/currency: clear selection without substitution, retain existing list empty/nonempty presentation. | [accounts-list](#accounts-list) |
| accounts-history | [Retry read](ui/glossary.md#a-retry-read) | [history-retry-read](ui/layouts.md#history-retry-read) | [Request feedback](ui/glossary.md#c-feedback) · [Account activity](ui/glossary.md#c-history); explicit retry of the affected read only; retain loaded content and filters on failure, no money instruction or reconciliation acknowledgment. | [accounts-history](#accounts-history) |
| accounts-history-pending | [Retry read](ui/glossary.md#a-retry-read) | [history-retry-read](ui/layouts.md#history-retry-read) | [Request feedback](ui/glossary.md#c-feedback) · [Account activity](ui/glossary.md#c-history); explicit retry of the affected read only; retain loaded content and filters on failure, no money instruction or reconciliation acknowledgment. | [accounts-history-pending](#accounts-history-pending) |
| accounts-list | [Toggle choice](ui/glossary.md#a-toggle) | [accounts-privacy](ui/layouts.md#accounts-privacy) | [Balance privacy](ui/glossary.md#c-balance) | [accounts-list](#accounts-list) |
| accounts-list | [Open settings](ui/glossary.md#a-settings) | [accounts-settings](ui/layouts.md#accounts-settings) | [Journey boundary](ui/glossary.md#c-boundary) | [accounts-settings](#accounts-settings) |
| accounts-list | [Open FAQ](ui/glossary.md#a-faq) | [accounts-faq](ui/layouts.md#accounts-faq) | [Journey boundary](ui/glossary.md#c-boundary) | [accounts-settings](#accounts-settings) |
| accounts-list | [Request logout](ui/glossary.md#a-logout) | [accounts-logout](ui/layouts.md#accounts-logout) | [Bank session](ui/glossary.md#c-session) · [Invoking context](ui/glossary.md#c-return-context); Retain this exact invoking state while confirmation is open. | [accounts-logout](#accounts-logout) |
| accounts-list | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) | [accounts-list](#accounts-list) |
| accounts-list | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session); Parent idle/session closure, including recognized expiry observed by the deferred home token-status check, clears private memory and shows the actual session feedback. Durable money uncertainty remains protected. | [login-home](session-and-login.md#login-home) |
| accounts-detail | [Refresh](ui/glossary.md#a-refresh) | [details-refresh](ui/layouts.md#details-refresh) | [Bank account](ui/glossary.md#c-account); reload catalogue and invalidate dependent transfer contexts; matching account ID/currency remains, so replace its selected row with current bank balance/product/card associations and retain details. | [accounts-detail](#accounts-detail) |
| accounts-detail | [Toggle choice](ui/glossary.md#a-toggle) | [details-privacy](ui/layouts.md#details-privacy) | [Balance privacy](ui/glossary.md#c-balance) | [accounts-detail](#accounts-detail) |
| accounts-detail | [Open settings](ui/glossary.md#a-settings) | [details-settings](ui/layouts.md#details-settings) | [Journey boundary](ui/glossary.md#c-boundary) | [accounts-settings](#accounts-settings) |
| accounts-detail | [Open FAQ](ui/glossary.md#a-faq) | [details-faq](ui/layouts.md#details-faq) | [Journey boundary](ui/glossary.md#c-boundary) | [accounts-settings](#accounts-settings) |
| accounts-detail | [Request logout](ui/glossary.md#a-logout) | [details-logout](ui/layouts.md#details-logout) | [Bank session](ui/glossary.md#c-session) · [Invoking context](ui/glossary.md#c-return-context); Retain this exact invoking state while confirmation is open. | [accounts-logout](#accounts-logout) |
| accounts-detail | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) | [accounts-detail](#accounts-detail) |
| accounts-detail | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| accounts-history | [Refresh](ui/glossary.md#a-refresh) | [history-refresh](ui/layouts.md#history-refresh) | [Account activity](ui/glossary.md#c-history); clear loaded rows/counts and reset paging, then reload the selected account activity; retain local search/direction. This does not reload the account catalogue or invalidate transfer contexts. | [accounts-history-pending](#accounts-history-pending) |
| accounts-history | [Toggle choice](ui/glossary.md#a-toggle) | [history-privacy](ui/layouts.md#history-privacy) | [Balance privacy](ui/glossary.md#c-balance) | [accounts-history](#accounts-history) |
| accounts-history | [Open settings](ui/glossary.md#a-settings) | [history-settings](ui/layouts.md#history-settings) | [Journey boundary](ui/glossary.md#c-boundary) | [accounts-settings](#accounts-settings) |
| accounts-history | [Open FAQ](ui/glossary.md#a-faq) | [history-faq](ui/layouts.md#history-faq) | [Journey boundary](ui/glossary.md#c-boundary) | [accounts-settings](#accounts-settings) |
| accounts-history | [Request logout](ui/glossary.md#a-logout) | [history-logout](ui/layouts.md#history-logout) | [Bank session](ui/glossary.md#c-session) · [Invoking context](ui/glossary.md#c-return-context); Retain this exact invoking state while confirmation is open. | [accounts-logout](#accounts-logout) |
| accounts-history | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) | [accounts-history](#accounts-history) |
| accounts-history | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| accounts-detail | [Toggle choice](ui/glossary.md#a-toggle) | [details-reveal](ui/layouts.md#details-reveal) | [Account number](ui/glossary.md#c-number) | [accounts-detail](#accounts-detail) |
| accounts-detail | [Copy sensitive value](ui/glossary.md#a-copy) | [details-copy](ui/layouts.md#details-copy) | [Account number](ui/glossary.md#c-number) | [accounts-detail](#accounts-detail) |
| accounts-history | [Toggle choice](ui/glossary.md#a-toggle) | [history-reveal](ui/layouts.md#history-reveal) | [Account number](ui/glossary.md#c-number) | [accounts-history](#accounts-history) |
| accounts-history | [Copy sensitive value](ui/glossary.md#a-copy) | [history-copy](ui/layouts.md#history-copy) | [Account number](ui/glossary.md#c-number) | [accounts-history](#accounts-history) |
| accounts-history-pending | [Back](ui/glossary.md#a-back) | [history-back](ui/layouts.md#history-back) | [Invoking context](ui/glossary.md#c-return-context); opened from account details. | [accounts-detail](#accounts-detail) |
| accounts-history-pending | [Back](ui/glossary.md#a-back) | [history-back](ui/layouts.md#history-back) | [Invoking context](ui/glossary.md#c-return-context); opened from Home; retain selected account and return without another read. | [accounts-home](#accounts-home) |
| accounts-history-pending | [Edit value](ui/glossary.md#a-edit) | [history-search](ui/layouts.md#history-search) | [Account activity](ui/glossary.md#c-history) | [accounts-history-pending](#accounts-history-pending) |
| accounts-history-pending | [Edit value](ui/glossary.md#a-edit) | [history-direction](ui/layouts.md#history-direction) | [Account activity](ui/glossary.md#c-history) | [accounts-history-pending](#accounts-history-pending) |
| accounts-history-pending | [Refresh](ui/glossary.md#a-refresh) | [history-refresh](ui/layouts.md#history-refresh) | [Account activity](ui/glossary.md#c-history); clear loaded rows/counts and reset paging, then reload the selected account activity; retain local search/direction. This does not reload the account catalogue or invalidate transfer contexts. | [accounts-history-pending](#accounts-history-pending) |
| accounts-history-pending | [Toggle choice](ui/glossary.md#a-toggle) | [history-privacy](ui/layouts.md#history-privacy) | [Balance privacy](ui/glossary.md#c-balance) | [accounts-history-pending](#accounts-history-pending) |
| accounts-history-pending | [Open settings](ui/glossary.md#a-settings) | [history-settings](ui/layouts.md#history-settings) | [Journey boundary](ui/glossary.md#c-boundary) | [accounts-settings](#accounts-settings) |
| accounts-history-pending | [Open FAQ](ui/glossary.md#a-faq) | [history-faq](ui/layouts.md#history-faq) | [Journey boundary](ui/glossary.md#c-boundary) | [accounts-settings](#accounts-settings) |
| accounts-history-pending | [Request logout](ui/glossary.md#a-logout) | [history-logout](ui/layouts.md#history-logout) | [Bank session](ui/glossary.md#c-session) · [Invoking context](ui/glossary.md#c-return-context); Retain this exact invoking state while confirmation is open. | [accounts-logout](#accounts-logout) |
| accounts-history-pending | [Toggle choice](ui/glossary.md#a-toggle) | [history-reveal](ui/layouts.md#history-reveal) | [Account number](ui/glossary.md#c-number) | [accounts-history-pending](#accounts-history-pending) |
| accounts-history-pending | [Copy sensitive value](ui/glossary.md#a-copy) | [history-copy](ui/layouts.md#history-copy) | [Account number](ui/glossary.md#c-number) | [accounts-history-pending](#accounts-history-pending) |
| accounts-history-pending | [Bank response](ui/glossary.md#e-ok) | — | [Account activity](ui/glossary.md#c-history) | [accounts-history](#accounts-history) |
| accounts-history-pending | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) | [accounts-history-pending](#accounts-history-pending) |
| accounts-history-pending | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) | [login-home](session-and-login.md#login-home) |
| accounts-list | [Open another journey](ui/glossary.md#a-other) | [accounts-other-cards](ui/layouts.md#accounts-other-cards) | [Journey boundary](ui/glossary.md#c-boundary) | [accounts-cards](#accounts-cards) |
| accounts-detail | [Open another journey](ui/glossary.md#a-other) | [details-scan](ui/layouts.md#details-scan) | [Journey boundary](ui/glossary.md#c-boundary) | [accounts-qr](#accounts-qr) |
| accounts-list | [Dismiss feedback](ui/glossary.md#a-ack-error) | [accounts-feedback](ui/layouts.md#accounts-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [accounts-list](#accounts-list) |
| accounts-detail | [Dismiss feedback](ui/glossary.md#a-ack-error) | [details-feedback](ui/layouts.md#details-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [accounts-detail](#accounts-detail) |
| accounts-history | [Dismiss feedback](ui/glossary.md#a-ack-error) | [history-feedback](ui/layouts.md#history-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [accounts-history](#accounts-history) |
| accounts-reconcile | [Dismiss feedback](ui/glossary.md#a-ack-error) | [reconcile-feedback](ui/layouts.md#reconcile-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [accounts-reconcile](#accounts-reconcile) |
| accounts-history-pending | [Dismiss feedback](ui/glossary.md#a-ack-error) | [history-feedback](ui/layouts.md#history-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [accounts-history-pending](#accounts-history-pending) |
| accounts-list | [Resume token management](ui/glossary.md#e-token-resume) | — | [Native token help](ui/glossary.md#c-token-help) · [Bank session](ui/glossary.md#c-session); Only after trusted authentication for an explicit native-token sign-in handoff; retain accounts beneath management. No new enrollment occurs without its separate contract and consent gates; saved confirmation recovery remains explicit at the [native-token boundary](native-token.md#behavior). | [accounts-token](#accounts-token) |
| accounts-token | [Native token closed](ui/glossary.md#e-token-closed) | — | [Invoking context](ui/glossary.md#c-return-context); Only while the original trusted [bank session](ui/glossary.md#c-session) remains current: home entry restores its account list; native-token internals remain outside this pilot. | [accounts-list](#accounts-list) |
| accounts-token | [Native token closed](ui/glossary.md#e-token-closed) | — | [Bank session](ui/glossary.md#c-session) · [Invoking context](ui/glossary.md#c-return-context); If the parent session expired/closed while native management was open, preserve local closure and show signed-out home; never restore private accounts. | [login-home](session-and-login.md#login-home) |
| accounts-list | [Show account cards](ui/glossary.md#a-account-cards) | [accounts-cards-more](ui/layouts.md#accounts-cards-more) | [Account-linked cards](ui/glossary.md#c-linked-cards) · [Bank account](ui/glossary.md#c-account); only with more than two linked cards; select the enclosing account, keep history closed and focus its cards panel. | [accounts-detail](#accounts-detail) |
| accounts-detail | [Refresh](ui/glossary.md#a-refresh) | [details-refresh](ui/layouts.md#details-refresh) | [Bank account](ui/glossary.md#c-account); successful catalogue reload has no matching account ID/currency; clear selected account and invalidate dependent transfer contexts. Remaining accounts may be empty or nonempty, using the list's existing empty-result presentation. | [accounts-list](#accounts-list) |
| accounts-list | [Toggle choice](ui/glossary.md#a-toggle) | [accounts-overflow](ui/layouts.md#accounts-overflow) | [Toolbar menu](ui/glossary.md#c-overflow); expand or close secondary actions without a bank request. | [accounts-list](#accounts-list) |
| accounts-detail | [Toggle choice](ui/glossary.md#a-toggle) | [details-overflow](ui/layouts.md#details-overflow) | [Toolbar menu](ui/glossary.md#c-overflow); expand or close secondary actions without a bank request. | [accounts-detail](#accounts-detail) |
| accounts-history | [Toggle choice](ui/glossary.md#a-toggle) | [history-overflow](ui/layouts.md#history-overflow) | [Toolbar menu](ui/glossary.md#c-overflow); expand or close secondary actions without a bank request. | [accounts-history](#accounts-history) |
| accounts-history-pending | [Toggle choice](ui/glossary.md#a-toggle) | [history-overflow](ui/layouts.md#history-overflow) | [Toolbar menu](ui/glossary.md#c-overflow); expand or close secondary actions without a bank request. | [accounts-history-pending](#accounts-history-pending) |
| accounts-home | [Open home](ui/glossary.md#a-home) | [home-nav-home](ui/layouts.md#home-nav-home) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-home](#accounts-home) |
| accounts-home | [Open products](ui/glossary.md#a-products) | [home-nav-products](ui/layouts.md#home-nav-products) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-list](#accounts-list) |
| accounts-home | [Open services](ui/glossary.md#a-services) | [home-nav-services](ui/layouts.md#home-nav-services) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-services](#accounts-services) |
| accounts-home | [Open more](ui/glossary.md#a-more) | [home-nav-more](ui/layouts.md#home-nav-more) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-more](#accounts-more) |
| accounts-list | [Open home](ui/glossary.md#a-home) | [accounts-nav-home](ui/layouts.md#accounts-nav-home) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-home](#accounts-home) |
| accounts-list | [Open products](ui/glossary.md#a-products) | [accounts-nav-products](ui/layouts.md#accounts-nav-products) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-list](#accounts-list) |
| accounts-list | [Open services](ui/glossary.md#a-services) | [accounts-nav-services](ui/layouts.md#accounts-nav-services) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-services](#accounts-services) |
| accounts-list | [Open more](ui/glossary.md#a-more) | [accounts-nav-more](ui/layouts.md#accounts-nav-more) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-more](#accounts-more) |
| accounts-services | [Open home](ui/glossary.md#a-home) | [services-nav-home](ui/layouts.md#services-nav-home) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-home](#accounts-home) |
| accounts-services | [Open products](ui/glossary.md#a-products) | [services-nav-products](ui/layouts.md#services-nav-products) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-list](#accounts-list) |
| accounts-services | [Open services](ui/glossary.md#a-services) | [services-nav-services](ui/layouts.md#services-nav-services) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-services](#accounts-services) |
| accounts-services | [Open more](ui/glossary.md#a-more) | [services-nav-more](ui/layouts.md#services-nav-more) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-more](#accounts-more) |
| accounts-more | [Open home](ui/glossary.md#a-home) | [more-nav-home](ui/layouts.md#more-nav-home) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-home](#accounts-home) |
| accounts-more | [Open products](ui/glossary.md#a-products) | [more-nav-products](ui/layouts.md#more-nav-products) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-list](#accounts-list) |
| accounts-more | [Open services](ui/glossary.md#a-services) | [more-nav-services](ui/layouts.md#more-nav-services) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-services](#accounts-services) |
| accounts-more | [Open more](ui/glossary.md#a-more) | [more-nav-more](ui/layouts.md#more-nav-more) | [Banking destinations](ui/glossary.md#c-navigation); no money submission. | [accounts-more](#accounts-more) |
| accounts-home | [Choose account](ui/glossary.md#a-select) | [home-account](ui/layouts.md#home-account) | [Home account selection](ui/glossary.md#c-home-selection); cancel stale reads and load/reuse actual activity. | [accounts-home](#accounts-home) |
| accounts-home | [Toggle choice](ui/glossary.md#a-toggle) | [home-privacy](ui/layouts.md#home-privacy) | [Balance privacy](ui/glossary.md#c-balance). | [accounts-home](#accounts-home) |
| accounts-home | [Refresh](ui/glossary.md#a-refresh) | [home-refresh](ui/layouts.md#home-refresh) | [Recent activity](ui/glossary.md#c-recent-activity); invalidate cached/pending data, rematch selected account and read once. | [accounts-home](#accounts-home) |
| accounts-home | [Retry read](ui/glossary.md#a-retry-read) | [home-retry](ui/layouts.md#home-retry) | [Recent activity](ui/glossary.md#c-recent-activity); explicit retry after inline failure. | [accounts-home](#accounts-home) |
| accounts-home | [View transaction receipt](ui/glossary.md#a-open-receipt) | [home-recent-receipt](ui/layouts.md#home-recent-receipt) | [Receipt PDF](ui/glossary.md#c-receipt-pdf); snapshot actual row/account/session without submission. | [accounts-receipt](#accounts-receipt) |
| accounts-home | [Start transfer](ui/glossary.md#a-transfer) | [home-transfer](ui/layouts.md#home-transfer) | [Funding account](ui/glossary.md#c-source); selected deposit fixed, no quote/submission yet. | [accounts-home-transfer](#accounts-home-transfer) |
| accounts-home | [Open another journey](ui/glossary.md#a-other) | [home-payment](ui/layouts.md#home-payment) | [Funding account](ui/glossary.md#c-source); account-scoped payment. | [accounts-payments](#accounts-payments) |
| accounts-home | [Open another journey](ui/glossary.md#a-other) | [home-statements](ui/layouts.md#home-statements) | [Journey boundary](ui/glossary.md#c-boundary); explicit statement catalogue. | [accounts-other](#accounts-other) |
| accounts-more | [Open settings](ui/glossary.md#a-settings) | [more-settings](ui/layouts.md#more-settings) | [Journey boundary](ui/glossary.md#c-boundary). | [accounts-settings](#accounts-settings) |
| accounts-more | [Open FAQ](ui/glossary.md#a-faq) | [more-faq](ui/layouts.md#more-faq) | [Journey boundary](ui/glossary.md#c-boundary). | [accounts-settings](#accounts-settings) |
| accounts-more | [Request logout](ui/glossary.md#a-logout) | [more-logout](ui/layouts.md#more-logout) | [Bank session](ui/glossary.md#c-session); confirmation required. | [accounts-logout](#accounts-logout) |
| accounts-more | [Open another journey](ui/glossary.md#a-other) | [more-beneficiaries](ui/layouts.md#more-beneficiaries) | [Journey boundary](ui/glossary.md#c-boundary). | [accounts-beneficiaries](#accounts-beneficiaries) |
| accounts-more | [Open another journey](ui/glossary.md#a-other) | [more-token](ui/layouts.md#more-token) | [Native token help](ui/glossary.md#c-token-help); explicit management only. | [accounts-token](#accounts-token) |
| accounts-home | [Back](ui/glossary.md#a-back) | [home-back](ui/layouts.md#home-back) | [Bank session](ui/glossary.md#c-session); request logout confirmation. | [accounts-logout](#accounts-logout) |
| accounts-home | [Read activity](ui/glossary.md#a-history) | [home-receipts](ui/layouts.md#home-receipts) | [Account activity](ui/glossary.md#c-history); No completed snapshot; join pending first-page read. | [accounts-history-pending](#accounts-history-pending) |
| accounts-home | [Read activity](ui/glossary.md#a-history) | [home-receipts](ui/layouts.md#home-receipts) | [Account activity](ui/glossary.md#c-history); Completed snapshot; reuse rows and filters. | [accounts-history](#accounts-history) |
| accounts-home | [Read activity](ui/glossary.md#a-history) | [home-view-all](ui/layouts.md#home-view-all) | [Account activity](ui/glossary.md#c-history); No completed snapshot; join pending first-page read. | [accounts-history-pending](#accounts-history-pending) |
| accounts-home | [Read activity](ui/glossary.md#a-history) | [home-view-all](ui/layouts.md#home-view-all) | [Account activity](ui/glossary.md#c-history); Completed snapshot; reuse rows and filters. | [accounts-history](#accounts-history) |
| accounts-services | [Open another journey](ui/glossary.md#a-other) | [services-service](ui/layouts.md#services-service) | [Journey boundary](ui/glossary.md#c-boundary); retain explicit review and authorization. | [accounts-payments](#accounts-payments) |
| accounts-services | [Open another journey](ui/glossary.md#a-other) | [services-tax](ui/layouts.md#services-tax) | [Journey boundary](ui/glossary.md#c-boundary); retain explicit review and authorization. | [accounts-payments](#accounts-payments) |
| accounts-services | [Open another journey](ui/glossary.md#a-other) | [services-card](ui/layouts.md#services-card) | [Journey boundary](ui/glossary.md#c-boundary); retain explicit review and authorization. | [accounts-payments](#accounts-payments) |
| accounts-list | [Open another journey](ui/glossary.md#a-other) | [accounts-general-transfer](ui/layouts.md#accounts-general-transfer) | [Funding account](ui/glossary.md#c-source); general source selection at the transfer behavior boundary. | [accounts-payments](#accounts-payments) |
| accounts-receipt | [Back](ui/glossary.md#a-back) | [hr-back](ui/layouts.md#hr-back) | [Invoking context](ui/glossary.md#c-return-context); opened directly from a Home recent row, without full history. | [accounts-home](#accounts-home) |
| accounts-services | [Back](ui/glossary.md#a-back) | [services-back](ui/layouts.md#services-back) | [Banking destinations](ui/glossary.md#c-navigation); return Home without submitting. | [accounts-home](#accounts-home) |
| accounts-more | [Back](ui/glossary.md#a-back) | [more-back](ui/layouts.md#more-back) | [Banking destinations](ui/glossary.md#c-navigation); return Home without submitting. | [accounts-home](#accounts-home) |
| accounts-logout | [Back](ui/glossary.md#a-back) | [logout-cancel](ui/layouts.md#logout-cancel) | [Invoking context](ui/glossary.md#c-return-context); originating accounts-home, current session only; dismiss without changing destination. | [accounts-home](#accounts-home) |
| accounts-logout | [Back](ui/glossary.md#a-back) | [logout-cancel](ui/layouts.md#logout-cancel) | [Invoking context](ui/glossary.md#c-return-context); originating accounts-more, current session only; dismiss without changing destination. | [accounts-more](#accounts-more) |
| accounts-home | [Retry read](ui/glossary.md#a-retry-read) | [home-catalogue-retry](ui/layouts.md#home-catalogue-retry) | [Catalogue failure](ui/glossary.md#c-feedback); retry only the failed read; no money submission. | [accounts-home](#accounts-home) |
| accounts-home | [Request failure](ui/glossary.md#e-error) | — | [Catalogue feedback](ui/glossary.md#c-feedback); preserve destination and show inline error/retry. | [accounts-home](#accounts-home) |
| accounts-home | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session); discard private data and preserve independent [money uncertainty](ui/glossary.md#c-marker). | [login-home](session-and-login.md#login-home) |
| accounts-services | [Refresh](ui/glossary.md#a-refresh) | [services-refresh](ui/layouts.md#services-refresh) | [Account catalogue](ui/glossary.md#c-account); clear cached/pending activity and reload while retaining destination. Success retains current session. | [accounts-services](#accounts-services) |
| accounts-services | [Retry read](ui/glossary.md#a-retry-read) | [services-catalogue-retry](ui/layouts.md#services-catalogue-retry) | [Catalogue failure](ui/glossary.md#c-feedback); retry only the failed read; no money submission. | [accounts-services](#accounts-services) |
| accounts-services | [Request failure](ui/glossary.md#e-error) | — | [Catalogue feedback](ui/glossary.md#c-feedback); preserve destination and show inline error/retry. | [accounts-services](#accounts-services) |
| accounts-services | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session); discard private data and preserve independent [money uncertainty](ui/glossary.md#c-marker). | [login-home](session-and-login.md#login-home) |
| accounts-more | [Refresh](ui/glossary.md#a-refresh) | [more-refresh](ui/layouts.md#more-refresh) | [Account catalogue](ui/glossary.md#c-account); clear cached/pending activity and reload while retaining destination. Success retains current session. | [accounts-more](#accounts-more) |
| accounts-more | [Retry read](ui/glossary.md#a-retry-read) | [more-catalogue-retry](ui/layouts.md#more-catalogue-retry) | [Catalogue failure](ui/glossary.md#c-feedback); retry only the failed read; no money submission. | [accounts-more](#accounts-more) |
| accounts-more | [Request failure](ui/glossary.md#e-error) | — | [Catalogue feedback](ui/glossary.md#c-feedback); preserve destination and show inline error/retry. | [accounts-more](#accounts-more) |
| accounts-more | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session); discard private data and preserve independent [money uncertainty](ui/glossary.md#c-marker). | [login-home](session-and-login.md#login-home) |
| accounts-more | [Toggle choice](ui/glossary.md#a-toggle) | [more-token-expand](ui/layouts.md#more-token-expand) | [Token guidance](ui/glossary.md#c-token-help); expand/collapse locally without bank request or enrollment. | [accounts-more](#accounts-more) |

<!-- ui-diagram:accounts:start -->
```mermaid
flowchart TD
    n0["Home ready"]
    n1["Services ready"]
    n2["More ready"]
    n3["Other transfers and payments"]
    n4["Accounts ready"]
    n5["Account selected"]
    n6["History loaded"]
    n7["History receipt open"]
    n8["Owner check pending"]
    n9["Session closure pending"]
    n10["Statements"]
    n11["Recipient QR"]
    n12["Cards"]
    n13["Other transfers and payments"]
    n14["Beneficiary management"]
    n15["Native token help"]
    n16["Settings and public FAQ"]
    n17["History not loaded"]
    x0["Account-scoped draft"]
    x1["Signed out"]
    x2["Manual challenge"]
    x3["Security question"]
    x4["Combined login challenge"]
    x5["Bank terms pending"]
    x6["Unsupported authorization"]
    n4 -->|"Choose account"| n5
    n4 -->|"Read activity"| n17
    n4 -->|"Read activity"| n6
    n5 -->|"Start transfer"| x0
    n5 -->|"Read activity"| n17
    n5 -->|"Read activity"| n6
    n5 -->|"Request failure"| n5
    n6 -->|"View transaction receipt"| n7
    n7 -->|"Back"| n6
    n7 -->|"Save receipt PDF"| n7
    n7 -->|"Share bank evidence"| n7
    n7 -->|"Print receipt"| n7
    n7 -->|"Open document"| n7
    n7 -->|"Session ended"| x1
    n6 -->|"Back"| n5
    n6 -->|"Back"| n0
    n5 -->|"Back"| n4
    n4 -->|"Back"| n0
    n6 -->|"Edit value"| n6
    n6 -->|"Edit value"| n6
    n6 -->|"Read activity"| n6
    n6 -->|"Share bank evidence"| n6
    n6 -->|"Share bank evidence"| n6
    n6 -->|"Open reconciliation"| n8
    n8 -->|"Session ended"| x1
    n8 -->|"Toggle choice"| n8
    n8 -->|"Acknowledge checked status"| n6
    n8 -->|"Back"| n6
    n8 -->|"Request failure"| n6
    n9 -->|"Session ended"| x1
    n9 -->|"Back"| n4
    n9 -->|"Back"| n5
    n9 -->|"Back"| n6
    n9 -->|"Back"| n17
    n9 -->|"Back"| x2
    n9 -->|"Back"| x3
    n9 -->|"Back"| x4
    n9 -->|"Back"| x5
    n9 -->|"Back"| x6
    n9 -->|"Confirm logout"| x1
    n9 -->|"Request failure"| x1
    n4 -->|"Open another journey"| n12
    n5 -->|"Open another journey"| n10
    n10 -->|"Session ended"| x1
    n5 -->|"Open another journey"| n11
    n5 -->|"Open another journey"| n12
    n5 -->|"Open another journey"| n13
    n4 -->|"Refresh"| n4
    n4 -->|"Retry read"| n4
    n5 -->|"Retry read"| n5
    n5 -->|"Retry read"| n4
    n6 -->|"Retry read"| n6
    n17 -->|"Retry read"| n17
    n4 -->|"Toggle choice"| n4
    n4 -->|"Open settings"| n16
    n4 -->|"Open FAQ"| n16
    n4 -->|"Request logout"| n9
    n4 -->|"Request failure"| n4
    n4 -->|"Session ended"| x1
    n5 -->|"Refresh"| n5
    n5 -->|"Toggle choice"| n5
    n5 -->|"Open settings"| n16
    n5 -->|"Open FAQ"| n16
    n5 -->|"Request logout"| n9
    n5 -->|"Request failure"| n5
    n5 -->|"Session ended"| x1
    n6 -->|"Refresh"| n17
    n6 -->|"Toggle choice"| n6
    n6 -->|"Open settings"| n16
    n6 -->|"Open FAQ"| n16
    n6 -->|"Request logout"| n9
    n6 -->|"Request failure"| n6
    n6 -->|"Session ended"| x1
    n5 -->|"Toggle choice"| n5
    n5 -->|"Copy sensitive value"| n5
    n6 -->|"Toggle choice"| n6
    n6 -->|"Copy sensitive value"| n6
    n17 -->|"Back"| n5
    n17 -->|"Back"| n0
    n17 -->|"Edit value"| n17
    n17 -->|"Edit value"| n17
    n17 -->|"Refresh"| n17
    n17 -->|"Toggle choice"| n17
    n17 -->|"Open settings"| n16
    n17 -->|"Open FAQ"| n16
    n17 -->|"Request logout"| n9
    n17 -->|"Toggle choice"| n17
    n17 -->|"Copy sensitive value"| n17
    n17 -->|"Bank response"| n6
    n17 -->|"Request failure"| n17
    n17 -->|"Session ended"| x1
    n4 -->|"Open another journey"| n12
    n5 -->|"Open another journey"| n11
    n4 -->|"Dismiss feedback"| n4
    n5 -->|"Dismiss feedback"| n5
    n6 -->|"Dismiss feedback"| n6
    n8 -->|"Dismiss feedback"| n8
    n17 -->|"Dismiss feedback"| n17
    n4 -->|"Resume token management"| n15
    n15 -->|"Native token closed"| n4
    n15 -->|"Native token closed"| x1
    n4 -->|"Show account cards"| n5
    n5 -->|"Refresh"| n4
    n4 -->|"Toggle choice"| n4
    n5 -->|"Toggle choice"| n5
    n6 -->|"Toggle choice"| n6
    n17 -->|"Toggle choice"| n17
    n0 -->|"Open Home"| n0
    n0 -->|"Open Products"| n4
    n0 -->|"Open Services"| n1
    n0 -->|"Open More"| n2
    n4 -->|"Open Home"| n0
    n4 -->|"Open Products"| n4
    n4 -->|"Open Services"| n1
    n4 -->|"Open More"| n2
    n1 -->|"Open Home"| n0
    n1 -->|"Open Products"| n4
    n1 -->|"Open Services"| n1
    n1 -->|"Open More"| n2
    n2 -->|"Open Home"| n0
    n2 -->|"Open Products"| n4
    n2 -->|"Open Services"| n1
    n2 -->|"Open More"| n2
    n0 -->|"Choose account"| n0
    n0 -->|"Toggle choice"| n0
    n0 -->|"Refresh"| n0
    n0 -->|"Retry read"| n0
    n0 -->|"View transaction receipt"| n7
    n0 -->|"Start transfer"| n3
    n0 -->|"Open another journey"| n13
    n0 -->|"Open another journey"| n10
    n2 -->|"Open settings"| n16
    n2 -->|"Open FAQ"| n16
    n2 -->|"Request logout"| n9
    n2 -->|"Open another journey"| n14
    n2 -->|"Open another journey"| n15
    n0 -->|"Back"| n9
    n0 -->|"Read activity"| n17
    n0 -->|"Read activity"| n6
    n0 -->|"Read activity"| n17
    n0 -->|"Read activity"| n6
    n1 -->|"Open another journey"| n13
    n1 -->|"Open another journey"| n13
    n1 -->|"Open another journey"| n13
    n4 -->|"Open another journey"| n13
    n7 -->|"Back"| n0
    n1 -->|"Back"| n0
    n2 -->|"Back"| n0
    n9 -->|"Back"| n0
    n9 -->|"Back"| n2
    n0 -->|"Retry read"| n0
    n0 -->|"Request failure"| n0
    n0 -->|"Session ended"| x1
    n1 -->|"Refresh"| n1
    n1 -->|"Retry read"| n1
    n1 -->|"Request failure"| n1
    n1 -->|"Session ended"| x1
    n2 -->|"Refresh"| n2
    n2 -->|"Retry read"| n2
    n2 -->|"Request failure"| n2
    n2 -->|"Session ended"| x1
    n2 -->|"Toggle choice"| n2
```

| Node | Reference |
| --- | --- |
| n0 | [accounts-home](#accounts-home) · [Home ready](ui/glossary.md#s-home) |
| n1 | [accounts-services](#accounts-services) · [Services ready](ui/glossary.md#s-services) |
| n2 | [accounts-more](#accounts-more) · [More ready](ui/glossary.md#s-more) |
| n3 | [accounts-home-transfer](#accounts-home-transfer) · [Other transfers and payments](ui/glossary.md#s-other-transfer); Home-scoped transfer entry retains invoking context at the [transfer behavior boundary](transfers-and-payments.md#behavior). |
| n4 | [accounts-list](#accounts-list) · [Accounts ready](ui/glossary.md#s-accounts) |
| n5 | [accounts-detail](#accounts-detail) · [Account selected](ui/glossary.md#s-details) |
| n6 | [accounts-history](#accounts-history) · [History loaded](ui/glossary.md#s-history) |
| n7 | [accounts-receipt](#accounts-receipt) · [History receipt open](ui/glossary.md#s-history-receipt) |
| n8 | [accounts-reconcile](#accounts-reconcile) · [Owner check pending](ui/glossary.md#s-reconcile) |
| n9 | [accounts-logout](#accounts-logout) · [Session closure pending](ui/glossary.md#s-logout) |
| n10 | [accounts-other](#accounts-other) · [Statements](ui/glossary.md#s-statements); [Statements](statements.md#behavior) |
| n11 | [accounts-qr](#accounts-qr) · [Recipient QR](ui/glossary.md#s-qr); [Recipient QR](recipient-qr.md#behavior) |
| n12 | [accounts-cards](#accounts-cards) · [Cards](ui/glossary.md#s-cards); [Cards](cards.md#behavior) |
| n13 | [accounts-payments](#accounts-payments) · [Other transfers and payments](ui/glossary.md#s-other-transfer); [Payments and other transfers](transfers-and-payments.md#behavior) |
| n14 | [accounts-beneficiaries](#accounts-beneficiaries) · [Beneficiary management](ui/glossary.md#s-beneficiaries); [Beneficiaries](beneficiaries.md#behavior) |
| n15 | [accounts-token](#accounts-token) · [Native token help](ui/glossary.md#s-token-help); [Native token](native-token.md#behavior) |
| n16 | [accounts-settings](#accounts-settings) · [Settings and public FAQ](ui/glossary.md#s-settings); [Language/settings and FAQ](language-and-accessibility.md#behavior) |
| n17 | [accounts-history-pending](#accounts-history-pending) · [History not loaded](ui/glossary.md#s-history-pending) |
| x0 | [own-transfer](transfers-and-payments.md#own-transfer) |
| x1 | [login-home](session-and-login.md#login-home) |
| x2 | [auth-login-challenge](bank-authorization.md#auth-login-challenge) |
| x3 | [auth-login-question](bank-authorization.md#auth-login-question) |
| x4 | [auth-login-combined](bank-authorization.md#auth-login-combined) |
| x5 | [auth-login-contract](bank-authorization.md#auth-login-contract) |
| x6 | [auth-login-unsupported](bank-authorization.md#auth-login-unsupported) |
<!-- ui-diagram:accounts:end -->





## Entry Points

- [MobileBankClient.kt](../app/src/main/java/com/santacruz/modern/network/MobileBankClient.kt)
- [BankHome.kt](../app/src/main/java/com/santacruz/modern/ui/BankHome.kt)
- [BankHomeState.kt](../app/src/main/java/com/santacruz/modern/ui/BankHomeState.kt)
- [BankDestinations.kt](../app/src/main/java/com/santacruz/modern/ui/BankDestinations.kt)
- [LiveActivityCache.kt](../app/src/main/java/com/santacruz/modern/network/LiveActivityCache.kt)
- [DocumentActions.kt](../app/src/main/java/com/santacruz/modern/ui/DocumentActions.kt)
- [ReceiptPdf.kt](../app/src/main/java/com/santacruz/modern/ui/ReceiptPdf.kt)
- [TransactionReceipt.kt](../app/src/main/java/com/santacruz/modern/ui/TransactionReceipt.kt)
- [ReceiptPrinting.kt](../app/src/main/java/com/santacruz/modern/ui/ReceiptPrinting.kt)
- [LiveBankScreen.kt](../app/src/main/java/com/santacruz/modern/ui/LiveBankScreen.kt)
- [LiveAccountTools.kt](../app/src/main/java/com/santacruz/modern/ui/LiveAccountTools.kt)
- [StatementExport.kt](../app/src/main/java/com/santacruz/modern/data/StatementExport.kt)
- [Export provider paths](../app/src/main/res/xml/export_paths.xml)
- [Account/history protocol evidence](../research/API.md)

## Subfeatures

### Account actions and preselection

Transfer/payment actions may preselect only a unique matching bank-offered payer;
summary account DTOs are not authoritative payment selections. Statements require
a supported owned product; see [statements](statements.md). QR actions follow
[recipient-qr](recipient-qr.md).

### Privacy and exports

Privacy is a presentation choice, not bank-data deletion or document redaction.
The FileProvider exposes only explicit exports, never preview files, preferences,
credentials or token vaults. Explicit export is the retention exception to
memory-only live account/history data.

## Invariants

- Never sum unlike currencies or turn missing/malformed values into invented money.
- Bank history, names, references and currency identities are preserved.
- Filtering, language changes, disclosure and sharing do not submit banking writes.
- Late account/history responses cannot restore a closed session.
- CSV export cannot mix another account's rows or imply a complete statement.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Verify exact monetary and CSV representations independently of Android sharing.

#### Test cases

- Formatting preserves large exact minor-unit values: app/src/test/java/com/santacruz/modern/data/MoneyTest.kt:formatsCurrencyAndLongWithoutFloatingPointRounding
- CSV preserves signed values/text and rejects unrelated-account rows: app/src/test/java/com/santacruz/modern/data/StatementExportTest.kt:exportPreservesSignedCentsCurrencyAccountAndQuotedDescriptions,exportRejectsAnotherAccountsMovementsInsteadOfMixingCurrencies
- Untrusted descriptions cannot become formulas: app/src/test/java/com/santacruz/modern/data/StatementExportTest.kt:untrustedTextCannotBecomeSpreadsheetFormulaButDebitRemainsNumeric

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Verify actual account envelopes, read failures and public FAQ separation.

#### Test cases

- Accounts use available money and retain separate currencies without fallback fixtures: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:actualAccountArrayUsesAvailableBalanceAndSeparateCurrency,failedAccountReadNeverSeedsDemo,expiredSessionBlocksFurtherAccountReads
- Home/history join one memory-only account/currency/page read; account changes cancel pending reads, failures allow retry, and refresh/logout discard cached data: app/src/test/java/com/santacruz/modern/network/LiveActivityCacheTest.kt:homeAndHistoryJoinOneReadAndReuseCompletedPages,differentCurrencyNeverSharesAResultAndFailureCanRetry,switchingAccountsCancelsPendingReadAndCanReturnToIt,refreshAndLogoutDiscardCompletedAndPendingData
- Public FAQ consumes its own response without private authentication fallback: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:faqConsumesRawObjectWithoutAuthenticationFallback

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Account summaries used by pickers must avoid ambiguous or fabricated balances.

#### Test cases

- Summary balance supplements a choice only on unique full-number/currency match: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:summaryBalanceRequiresUniqueFullNumberCurrencyAndAvailableAmount,missingOrMalformedBalanceNeverInventsMoney,availableBalanceUsesNormalizedFullAccountAndCurrencyWithoutSuffixOrAmbiguousFallback

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Exercise Home automatic recent reads, account actions, explicit full-history opening, local filters and export isolation.

#### Test cases

- Home More reaches the existing Settings surface without reading activity, quoting or submitting a transfer: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:homeMoreOpensExistingSettingsWithoutReadingActivity

- Account details defer history until requested and filters make no extra bank calls: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions,loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls
- Public FAQ and failed reads do not initiate personal login or show demo balances: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:publicFaqDoesNotSubmitPersonalLogin,failedLiveReadShowsBankErrorWithoutDemoBalances
- FileProvider exposes only explicit export files: app/src/androidTest/java/com/santacruz/modern/ExportAndGuardTest.kt:exportProviderReadsOnlyExplicitExportCacheAndRejectsOtherPrivateFiles
- Stale CSV/PNG/PDF export cleanup preserves fresh files and never touches provider-saved documents: app/src/androidTest/java/com/santacruz/modern/ExportAndGuardTest.kt:staleExportsAreRemovedWhileFreshFilesAndSavedDocumentsSurvive,cleanupPreservesDocumentsSavedThroughAndroidsDownloadProvider

- Direct account history retains loaded rows and filters until refresh, and FAQ read failures require explicit retry: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:directAccountHistoryRetainsFiltersUntilRefresh,faqReadFailureRetriesOnlyAfterExplicitTap

- Unknown-transfer navigation uses a fresh history read only for the exact reviewed payer; missing or ambiguous identity returns to accounts without substitution, money replay or guard acknowledgment: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:unknownTransferOpensFreshHistoryForExactReviewedPayer,unknownTransferWithUnavailablePayerReturnsAccountsWithoutSubstituteHistory,unknownTransferWithAmbiguousPayerReturnsAccountsWithoutSubstituteHistory

- Returning from unknown money invalidates both active and cached history across a different-account round trip, updates the pending notice and gates reconciliation on a fresh read: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:unknownBackInvalidatesDirectHistoryAfterAnotherAccountRoundTrip,unknownBackInvalidatesDetailsHistoryAfterAnotherAccountRoundTrip
- Restored uncertainty and ambiguous account-scoped payer matching cannot substitute the configured initial account for reviewed-source evidence: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:unknownTransferWithAmbiguousScopedPayerReturnsAccountsWithoutSubstituteHistory,restoredUnknownTransferFromAnotherAccountNeverSubstitutesHistory

- A failed unresolved-result history shortcut cannot restore the pre-operation cache after leaving and reentering; another fresh read is required while the money guard remains: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:unknownHistoryShortcutFailureCannotRestorePreOperationCache

- Unknown-result entry invalidates active/cached rows before checked acknowledgment clears the guard, so Back and an account round trip cannot restore pre-operation history: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:acknowledgedUnknownTransferCannotReusePreOperationHistory

- Successful explicit Retry after a failed detail catalogue refresh replaces the same selected account with its fresh balance, retaining actions/account identity with no money request: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:accountRefreshRetryReplacesTheSelectedAccountWithItsFreshBankBalance
- Client expiry observed by the home token-status check closes private UI with prominent expiry feedback, no extra banking requests and the existing money guard retained: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:expiredBankSessionDuringHomeTokenStatusClosesPrivateUiAndKeepsMoneyGuard


- History receipt preserves bank evidence, no-reference entries and signed amounts; every seeded demo entry opens a PDF: app/src/androidTest/java/com/santacruz/modern/ReceiptPdfTest.kt:historyReceiptWithoutReferenceKeepsBankDateAndDoesNotInventReference,everyDemoHistoryEntryHasAReceiptIncludingIncomingAndSeededTransactions
- History receipt Back preserves filters without additional bank reads or writes: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:historyReceiptOpensWithoutBankRequestsAndBackRetainsFilters

- History receipt controls and localized text fit every language at normal/150% font size: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:historyReceiptFitsEveryLanguageAtNormalAndLargeText

- Expiry detected while opening or printing history receipts closes private UI without another bank request and preserves the money guard: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:expiredSessionWhenOpeningReceiptClosesPrivateHistoryAndKeepsMoneyGuard,expiredSessionWhenPrintingReceiptClosesPrivateHistoryAndKeepsMoneyGuard

- BankHomeScreenTest verifies actual Home state and shared document controls: app/src/androidTest/java/com/santacruz/modern/BankHomeScreenTest.kt:largeNavigationKeepsFullAccessibleNamesOnOneLine,classicHomeAndReceiptKeepAllFourDocumentActions,homeLoadsThreeRealRowsAndFullHistoryReusesItsRead,destinationsAndSystemBackReturnToHomeWithTheSelectedAccount,changingAccountLoadsItsCurrencyAndPrivacyMasksActivity,failedAutomaticReadStaysInlineAndExplicitRetryLoadsActualRows
- DocumentActionsTest verifies shared document-control geometry, accessible labels and disabled dispatch: app/src/androidTest/java/com/santacruz/modern/DocumentActionsTest.kt:bothDocumentSurfacesUseTheSameAccessibleSingleRowAtLargeText,disabledDocumentsCannotDispatchAnyAction

## Test Generation Notes

Use synthetic accounts with equal suffixes, differing currencies and large balances.
Cover partial history, no matches, zero values, diacritics and quoted/formula-like
descriptions. Verify copied numbers and share grants through emulator APIs without
real recipient apps or bank data. Keep PDF statement behavior in its own spec.
