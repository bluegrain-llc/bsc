# Transfers and Payments

## Summary

Prepare, review and explicitly authorize supported own/saved-recipient transfers,
credit-card, registered-service and tax payments using actual bank choices,
balances and quotes. Preserve uncertain outcomes without automatic resubmission.

## Behavior

Supported contexts are own accounts, same-bank recipients, other-bank recipients,
credit cards, services and taxes. Server-returned raw payer/payee records remain the
authoritative inputs. Reconstructed or stale selections cannot reach preflight.
Both card and service payments require a fresh balance lookup when the destination
changes. Reselecting the current destination retains its loaded balance, payer and
entered amount without another lookup or a payment request. Service payments
use its bank-resolved contract, account type and currency with the selected
service's company ID. When a registered biller omits identity fields from its
balance response, only explicit bank-supplied `payeeNumber`/`contractNumber`,
account type and currency from the same selected service may fill missing fields.
The registration ID never substitutes for a contract; returned balance identity
wins, and unresolved contracts still block quoting. Card payments retain the number/type/currency of the
bank-offered card context instead of replacing them with balance metadata.
Reward points are not monetary funding accounts. Same-account rejection for own
and same-bank transfers compares the actual destination account, never its
registration ID. Identical account digits at another bank or in a service
registration do not establish that the destination is the source account.

Tax payments are a separate Pay category. Payment category chips wrap at enlarged
text sizes so the active category remains visible. Live payment content respects
system display insets so review and Send remain reachable. `getPayTaxInfo` supplies monetary
`Accounts` and `Companies`, not registered `Payees`. The bank authority supplies
its reference label, currency, minimum/maximum length and letters/digits rule.
Supporting text explains the reference length and allowed input.
Only selecting an offered authority and entering a valid reference enables
Validate reference. That action POSTs `getTaxBalance` with `PayeesInfo` containing
`payeeType=BILLER`, the authority ID, exact entered reference and catalogue
currency. Validation alone never quotes or sends money.

A valid `PayeesInfo` response must supply a resolved contract, currency and
positive balance representable exactly in integer minor units. Show authority,
entered reference, resolved destination when different, taxpayer and due date
when supplied, and the fixed bank amount/currency. Bank text remains bank text.
There is no editable tax amount. Missing/invalid assessments block continuation;
validation failure stays visible with explicit retry. Changing authority or
reference invalidates the assessment. Category changes, context reload and
review Back also require validation again; a late canceled validation cannot
restore eligibility. The entered reference and selected authority survive review
Back when still offered. Language/large-text rerenders retain the draft and
assessment without repeating bank reads.

Tax preflight uses `PAYTAX` as transaction type and action, ad-hoc `payeeID=0`,
`payeeType=GL`, bank-resolved contract/currency, selected company ID and the
original entered `contractNumber`. Both requested principal amounts come from the
validated balance. The exact issued assessment, selected raw bank payer and
unchanged amount are required; reconstructed assessments cannot quote. Quotes
cannot change the authority, destination, currency, type or destination principal.
Same-currency source principal also stays fixed; foreign-currency funding requires
an explicit positive bank-quoted debit and exchange rate for review. The standard explicit
Send, bank authorization/contract replay, receipt, session and persistent money
uncertainty protections apply. Account-scoped Pay retains its fixed payer across
the tax category; unavailable funding cannot silently select another account.
Taxes remain an unmigrated payments boundary in the linked UI pilot; these
behavior requirements do not claim a new modeled flow or live-bank verification.

Bank-calculated electronic tax may contain fractional minor units. Validate it
as a finite, nonnegative decimal within the existing monetary range and preserve
its exact JSON value through review and explicit submission, without rounding or
inventing a tax. Principal amounts still require exact integer minor units.
Missing required costs, malformed/negative/out-of-range tax and altered principal
amounts continue to block submission.

Each bank-provided card/service payment balance is an amount-choice button showing its label,
exact amount and currency. Tapping one fills the amount field without requesting
a quote or submitting payment. Disabled bank options, nonpositive amounts and
amounts that cannot be represented exactly in minor units remain disabled. The
Pay button requests a quote for review. The review has one explicit Send action that grants real-money consent; filling an amount or requesting a quote never submits funds.

Opening Pay or Transfer from an account fixes that account as the payer and hides
the source picker. Its fixed summary uses the same compact account name/type and
masked digits as a picker selection, with currency and available funds on a
separate supporting line respecting privacy. This applies when changing transfer
kind or switching between cards, services and taxes. Resolve its complete account number and currency to exactly
one current bank-offered payer; equivalent zero-padded identifiers and currency
aliases do not require selection again. Missing, ambiguous or reward funding
blocks quoting instead of selecting another account. General entry without an
account and card-detail payments retain their funding selection. A general context
with exactly one eligible monetary payer visibly preselects it; multiple eligible
payers require selection. Retained general/card funding tolerates compatible
metadata enrichment only when the full account and normalized currency identify
one current bank payer. Do not prefer a row matching an older strict key when
another compatible row makes the match ambiguous. Known bank, account type and
record-identity constraints remain in memory through intermediate contexts that
omit them; later conflicting metadata blocks quoting. Distinct bank record,
account and registration ID fields retain their separate meanings. Account-scoped
funding additionally keeps its fixed full-number/currency gate; compatible
remapping cannot unlock or substitute that source. Missing/reward/conflicting
or ambiguous offers never select a substitute. Explicit payer selection can
change the retained identity. Preflight always receives the actual current
bank-returned row, without reconstructing it from accumulated constraints.
Changing a registered service or another destination within the same loaded
bank context leaves the selected payer intact; only a changed/fresh context
requires remapping. Bank type codes and descriptive type names are not aliases:
known semantic type names are compared together, while unfamiliar codes retain
field-specific constraints across omitted metadata. A code and a descriptive
name on the same bank row must not make that row conflict with itself.

The unavailable-source error requires a fixed account or an explicit source
choice that no longer resolves. An untouched general picker, including a sole
payer automatically selected in a prior payment category, does not show that
error. It still cannot quote through a missing payer or silently substitute one.

The review still shows the exact bank payer before any submission. Demo account actions
also hide the source picker and never replace a missing selected account.

Transfers use one searchable destination list combining own accounts, same-bank
and other-bank recipients. Optional category filters narrow that list. Switching
to a category different from the last selected recipient shows an empty To
selector, resets its search and removes any passive recipient summary. The last
choice is remembered for return to its original category or All destinations;
choosing another recipient replaces that remembered identity. Funding, amount
and memo stay intact. A recipient hidden by the current category cannot reach
preflight; changing tabs performs no bank request. Returning from review retains
the chosen destination and filter. Choosing a result selects its transfer kind
and exact raw bank payer/payee context,
without reconstructing records across categories. Opening Add beneficiary uses
the visible Other banks filter as the other-bank form default; when no category
filter is set it retains the selected transfer context's default. This changes
only the add-form category, never the selected transfer identity, and does not
validate, quote or write. Canceling retains the draft and filter.

Origin/destination pickers allow selected labels and search input to wrap to two
lines rather than horizontally clipping account digits at enlarged text sizes.
They support tapping or typing across names, aliases,
account digits, currency and bank with case/accent-insensitive all-term matching.
Own choices show short type, masked digits, currency and bank-reported available
money in both result rows and the selected field, respecting privacy. When the
payer context omits available balance, use only a unique complete account-number
and currency match from the loaded summary. Equivalent leading zeros and known
DOP/USD aliases match; suffix-only, masked, conflicting-currency and ambiguous
matches never supply another account's money. Current balance is not relabeled
as available funds and missing/malformed amounts never become zero. Recipients show holder, bank when supplied, masked digits and currency. A bank
`payeeNumber` is the destination used for matching/search even when `number` is
a registration ID. Retain both fields in the raw context and reviewed request;
never replace the registration ID with the destination number. Preserve the
safe bank-provided mask when it contains mask markers and four to six digits.
Plain or overlong bank mask fields are remasked; card suffixes remain capped at
four digits and deposit suffixes at six without modifying raw identities, and avoid duplicating an identical category
and bank label. Passive payment summaries use the same bounded raw-mask rules;
transfer recipients hidden by another category have no passive summary. Preserve
explicit bank name/alias words while presenting packed labels as separate parts; missing labels use the bounded mask rather than an
unvalidated bank mask. Passive summaries keep their existing four-digit fallback
when no mask is supplied; picker account defaults retain six. Card summaries
remain capped at four in both surfaces. This display masking never changes
raw account, destination or registration fields used by preflight. The reviewed
destination uses the same bounds even for a server-quoted mask containing a
plain PAN or excessive digits. Keep bank name/alias precedence, use a bounded
mask for an unnamed recipient and leave the raw quote and request unchanged.
Forward-slash and backslash separators are removed from account, recipient and
service display labels.
Repeated name parts appear once; distinct words remain readable with separators.
Complete known account/contract identifiers leave the name and stay in their
own masked detail. A registered service shows its real contract number (when
provided) separately from its holder/name and optional provider; registration
IDs are not substituted for contract numbers. Picker, passive and quoted service
summaries use a consistent six-digit contract suffix. Raw bank records, search
identifiers, payment requests and explicitly shared receipt data remain intact. A small add-beneficiary icon beside the live
transfer destination opens the new-beneficiary form. Returning refreshes bank
choices and retains payer, entered transfer amount and memo without submitting funds.
Only choosing explicit Continue after fully successful registration requests the
new target: clear the previous recipient, then preselect only one uniquely
matching freshly read bank recipient. If a category is active, reveal the
registered recipient’s category; All destinations stays All. No match or ambiguity leaves destination
selection explicit; the earlier recipient cannot survive as an invisible fallback
for that requested target. Ordinary Completed Back and unsaved cancellation
retain the prior visible draft recipient when it is still offered by refreshed
bank choices; they do not request a new target, quote or send funds.
Restore the retained payer only through its unique full identity in the fresh
context; a missing or ambiguous retained payer cannot switch to another available
payer, even when it is the sole alternative. Amount and memo survive registration
and reordered catalogues; return alone never quotes or sends funds.
Editing clears identity until a result is chosen; pending preselection cannot
overwrite an active search.

Own/same-bank/other-bank contexts preload after accounts load, sharing pending
reads with an opened picker. Background preloading stays quiet. Form entry,
renewal and explicit retry show inline progress while choices load, without a
blocking modal. Back remains available and cancels the form read without waiting
for the bank or accepting a late response; session-owned preloads retain their
own lifetime. Completed categories, including retained session-cache entries, become selectable while the remaining reads
continue, and loaded amount/memo fields stay editable. Quote continuation waits
until preparation finishes. A requested picker opening remains pending until its
options for the selected category filter are ready, controls are enabled and the Activity window has focus, so
loading cannot consume the tap or expose a disabled list. Background preload failures stay quiet;
form preparation shows failed categories inline with explicit retry. Account
refresh or exit from beneficiary management invalidates contexts;
logout cancels them. Once active options load, empty funding remains a separate
condition. The destination-empty banner considers the filtered unique merged
destination choices; a relevant category read failure shows Retry rather than
claiming that no destinations exist. Each failed category retains its actual
HTML-stripped bank message and response code when supplied, alongside the
localized category label; other read failures use localized query feedback. Language rerendering changes app wording without rewriting bank text or
repeating reads; only explicit Retry repeats the affected preparation reads. Preload only reads, never validates, sends a
code or writes.

Amounts use exact integer hundredths, dot/comma decimals, no thousands separators
and at most two fractional digits. The destination currency remains visible even
with empty input. The optional memo is trimmed; when supplied it has 3–100
characters and no control characters. Memo input starts collapsed; expanding or
collapsing it preserves its value. Preflight must return valid amounts/costs.
A review may still await network selection or charges; submission requires the
commission and electronic tax to be known. Missing fees are not zero.
An omitted, null or empty `networks` field means no network selection is offered;
non-array network metadata and arrays containing non-object entries remain invalid and cannot enter review. A null network field never supplies
missing fees or changes the selected recipient, amount or currency. Malformed
quote diagnostics may identify a fixed schema field or preparation phase, while
keeping the `INVALID_RESPONSE` classification and never exposing bank values.
Cross-currency operations require an actual bank quote and source debit;
the demo rejects them. Choosing a network updates its actual fee and invalidates
earlier review identity.

Review keeps the selected source/recipient, amount, currency, costs, total debit
and real-money consequences visible. Additional bank quote metadata is behind a
disclosure. A single explicit Send action on review authorizes the exact reviewed
envelope; no additional send dialog repeats that decision. Toolbar and system
Back both restore the populated draft (payer, destination, amount and memo),
invalidate the old quote and send nothing. A fresh preflight is required before
any later submission.

Correctable validation and read errors stay beside their controls with explicit
retry through the affected action. Uncertain writes and session closure retain
prominent feedback and their independent guards.

Only explicit real-money consent submits the reviewed envelope. Bank
challenges and contracts resume that exact pending request under
[bank-authorization](bank-authorization.md). Successful results use actual bank
evidence and preserves the bank's reported status/reference; receipt display does
not establish final settlement. Rejection preserves bank code/meaning.
Completed and unresolved responses with a supplied valid reference show a formatted,
selectable-text PDF preview with the bank date, operation, masked accounts, recipient,
amounts/currencies, costs, status, memo and response code when supplied. The PDF keeps
the settlement qualification or unresolved-result warning. Previous/next page controls
appear for multiple pages; zoom permits horizontal scrolling. Save PDF opens Android’s
file picker; canceling writes nothing. Print opens Android print preview for the same
PDF snapshot, validates the original session before layout/during writes and keeps
cancellation or print failures local. Sharing sends the displayed PDF attachment through
the restricted export FileProvider with temporary read access. Saving retains the exact
chosen snapshot across language changes and validates the original session before and
during writes. Session closure rejects late picker results; incomplete destination files
are removed where supported. Local preparation/export failures remain visible without
changing the bank result or uncertainty guard. Saved copies persist at the chosen provider;
shared copies follow the existing one-day export-cache cleanup policy. No bank request
is needed to prepare, preview, save or share a received receipt.

Malformed final receipts, post-send
timeouts/server failures, cancellation or logout may leave the result unknown.

Before monetary submission, persist an opaque money marker. Storage failure prevents
the write. Unknown outcomes block further money submissions across service/process
recreation until the owner checks actual bank history/status and explicitly
acknowledges reconciliation. This neither repeats nor cancels the old transaction.
For money operations, acknowledgment records the owner's check; the app does not
automatically prove that the prior operation settled or was canceled.
The history acknowledgment action is available only after an account's history
has loaded. The unknown-result screen also offers acknowledgment after the owner
has checked the result with the bank. Both require a fresh checked confirmation;
loading history alone never clears the marker.
Cleanup failure preserves received bank evidence while retaining the block.
If a marker-removal commit reports failure after changing preference memory,
restore the original opaque marker before returning the storage error. The
bounded fault fixtures apply removal to memory/storage, report failure and leave
restoration writes healthy; current/recreated guards must retain the original
identity and block a new begin without affecting another scope. This verifies
that finite partial-success model, not durable recovery when every subsequent
restoration write is also unavailable.
Only successful checked acknowledgment discards retained payer identity/evidence,
reviewed-source provenance, prior recipient and entered amount/memo before fresh
preparation in the original general/fixed entry mode. Cancellation or storage
failure preserves those identities and the durable guard; it cannot reset them
as though acknowledgment succeeded.

The unresolved-result history shortcut uses only the payer known from the current
reviewed submission and one exact current account-product match. Restored
uncertainty has no such reviewed-source provenance, and neither an absent nor an
ambiguous match may fall back to the configured initial account. These cases
return to accounts without fetching another account's history. Entering an unresolved money result immediately notifies the parent while the
money guard is outstanding, updates its pending notice and invalidates both
cached and actively loaded histories. This happens before any later successful
checked acknowledgment can clear the guard; invalidated histories stay absent
when Back or another account selection follows acknowledgment. Ordinary
unsubmitted draft Back keeps its existing history cache. `LOGIN_REQUIRED` failures in
preparation reads or guarded requests close the parent session; unresolved money
protection survives closure and no response is treated as a retryable form error.

## User Flows

### own-transfer-general

| State | Meaning | Layout |
| --- | --- | --- |
| <a id="transfer-general"></a>transfer-general | [General transfer draft](ui/glossary.md#s-transfer-general) | [transfer](ui/layouts.md#transfer) |
| <a id="transfer-qr-general"></a>transfer-qr-general | [Recipient QR](ui/glossary.md#s-qr); contextual scanning retains the invoking draft under [QR behavior](recipient-qr.md#behavior). | — |

| From | Trigger | Element | Outcome | To |
| --- | --- | --- | --- | --- |
| transfer-general | [Open picker](ui/glossary.md#a-picker) | [transfer-source](ui/layouts.md#transfer-source) | [Funding account](ui/glossary.md#c-source); pending [choices](ui/glossary.md#c-options-loading) retain opening intent with visible inline progress and active [Back](ui/glossary.md#a-back). | [transfer-general](#transfer-general) |
| transfer-general | [Search choices](ui/glossary.md#a-search) | [transfer-source](ui/layouts.md#transfer-source) | [Funding account](ui/glossary.md#c-source) | [transfer-general](#transfer-general) |
| transfer-general | [Choose account](ui/glossary.md#a-select) | [transfer-source](ui/layouts.md#transfer-source) | [Funding account](ui/glossary.md#c-source) | [transfer-general](#transfer-general) |
| transfer-general | [Open picker](ui/glossary.md#a-picker) | [transfer-destination](ui/layouts.md#transfer-destination) | [Destination account](ui/glossary.md#c-destination); pending [choices](ui/glossary.md#c-options-loading) retain opening intent with visible inline progress and active [Back](ui/glossary.md#a-back). | [transfer-general](#transfer-general) |
| transfer-general | [Search choices](ui/glossary.md#a-search) | [transfer-destination](ui/layouts.md#transfer-destination) | [Destination account](ui/glossary.md#c-destination) | [transfer-general](#transfer-general) |
| transfer-general | [Choose account](ui/glossary.md#a-select) | [transfer-destination](ui/layouts.md#transfer-destination) | [Destination account](ui/glossary.md#c-destination) · [Journey boundary](ui/glossary.md#c-boundary); selected same-bank/other-bank result retains its raw context; saved-recipient journey remains outside this modeled flow. | [transfer-other](#transfer-other) |
| transfer-general | [Choose account](ui/glossary.md#a-select) | [transfer-destination](ui/layouts.md#transfer-destination) | [Destination account](ui/glossary.md#c-destination); selected result is an own-account bank context; preserve the selected [funding account](ui/glossary.md#c-source) when the loaded context is unchanged. | [transfer-general](#transfer-general) |
| transfer-general | [Edit value](ui/glossary.md#a-edit) | [transfer-amount](ui/layouts.md#transfer-amount) | [Principal amount](ui/glossary.md#c-amount) | [transfer-general](#transfer-general) |
| transfer-general | [Retry read](ui/glossary.md#a-retry-read) | [transfer-retry](ui/layouts.md#transfer-retry) | [Request feedback](ui/glossary.md#c-feedback); explicit fresh catalogue read after a failure; preserve draft and retain only matching current bank identities, never submit funds. | [transfer-general](#transfer-general) |
| transfer-general | [Toggle choice](ui/glossary.md#a-toggle) | [transfer-memo-toggle](ui/layouts.md#transfer-memo-toggle) | [Optional details](ui/glossary.md#c-disclosure) · [Transfer memo](ui/glossary.md#c-memo); expand or collapse without losing entered text. | [transfer-general](#transfer-general) |
| transfer-general | [Edit value](ui/glossary.md#a-edit) | [transfer-memo](ui/layouts.md#transfer-memo) | [Transfer memo](ui/glossary.md#c-memo) | [transfer-general](#transfer-general) |
| transfer-general | [Request quote](ui/glossary.md#a-quote) | [transfer-next](ui/layouts.md#transfer-next) | [Bank quote](ui/glossary.md#c-quote); Draft validation and preflight succeed; bank-returned quote only. Errors remain on draft; authorization resumes preflight, never submission. | [own-transfer-review](#own-transfer-review) |
| transfer-general | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) | [transfer-general](#transfer-general) |
| transfer-general | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [authorize-quote](bank-authorization.md#authorize-quote) |
| transfer-general | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-quote-contract](bank-authorization.md#auth-quote-contract) |
| transfer-general | [Restore unresolved operation](ui/glossary.md#e-restore) | — | [Money uncertainty marker](ui/glossary.md#c-marker); No automatic retry; received evidence remains visible if available. Immediately invalidate cached and active [account activity](ui/glossary.md#c-history) while the guard remains, before any later acknowledgment. | [transfer-unknown](#transfer-unknown) |
| transfer-general | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| transfer-general | [Back](ui/glossary.md#a-back) | [transfer-back](ui/layouts.md#transfer-back) | [Bank session](ui/glossary.md#c-session); General entry: leave without completed result and restore the account list. During [choice loading](ui/glossary.md#c-options-loading), leave immediately, cancel the form read and reject late results; no funds are submitted. | [accounts-list](accounts-and-history.md#accounts-home) |
| transfer-general | [Choose transfer kind](ui/glossary.md#a-kind) | [transfer-kind](ui/layouts.md#transfer-kind) | [Transfer kind](ui/glossary.md#c-kind) · [Destination account](ui/glossary.md#c-destination); another category clears the active destination/search and has no passive summary. Return to the last recipient’s category or All restores it; a new selection replaces it. Preserve [funding](ui/glossary.md#c-source), [amount](ui/glossary.md#c-amount) and [memo](ui/glossary.md#c-memo); no hidden-recipient quote or bank request. | [transfer-general](#transfer-general) |
| transfer-general | [Add beneficiary](ui/glossary.md#a-beneficiary) | [transfer-add](ui/layouts.md#transfer-add) | [Journey boundary](ui/glossary.md#c-boundary) · [Funding account](ui/glossary.md#c-source) · [Principal amount](ui/glossary.md#c-amount) · [Transfer memo](ui/glossary.md#c-memo); the visible Other banks filter seeds the add-form category only. Ordinary Back/cancellation refreshes bank choices and retains the visible prior recipient when still offered, uniquely matched payer, amount and memo without quoting or sending. Only explicit Continue after full registration requests a new target, reveals its category when a category is active (All stays All), and clears the prior recipient before unique fresh matching. Missing or ambiguous requested identity blocks quoting until explicitly corrected. | [transfer-beneficiary](#transfer-beneficiary) |
| transfer-general | [Open another journey](ui/glossary.md#a-other) | [transfer-scan](ui/layouts.md#transfer-scan) | [Contextual recipient scanning](ui/glossary.md#c-scan-intent); retain chosen source, amount and memo; no quote/submission. | [transfer-qr-general](#transfer-qr-general) |

<!-- ui-diagram:own-transfer-general:start -->
```mermaid
flowchart TD
    n0["General transfer draft"]
    n1["Recipient QR"]
    x0["Other transfers and payments"]
    x1["Quote under review"]
    x2["Manual challenge"]
    x3["Bank terms pending"]
    x4["Result unresolved"]
    x5["Signed out"]
    x6["Home ready"]
    x7["Beneficiary management"]
    n0 -->|"Open picker"| n0
    n0 -->|"Search choices"| n0
    n0 -->|"Choose account"| n0
    n0 -->|"Open picker"| n0
    n0 -->|"Search choices"| n0
    n0 -->|"Choose account"| x0
    n0 -->|"Choose account"| n0
    n0 -->|"Edit value"| n0
    n0 -->|"Retry read"| n0
    n0 -->|"Toggle choice"| n0
    n0 -->|"Edit value"| n0
    n0 -->|"Request quote"| x1
    n0 -->|"Request failure"| n0
    n0 -->|"Challenge required"| x2
    n0 -->|"Contract required"| x3
    n0 -->|"Restore unresolved operation"| x4
    n0 -->|"Session ended"| x5
    n0 -->|"Back"| x6
    n0 -->|"Choose transfer kind"| n0
    n0 -->|"Add beneficiary"| x7
    n0 -->|"Open another journey"| n1
```

| Node | Reference |
| --- | --- |
| n0 | [transfer-general](#transfer-general) · [General transfer draft](ui/glossary.md#s-transfer-general) |
| n1 | [transfer-qr-general](#transfer-qr-general) · [Recipient QR](ui/glossary.md#s-qr); contextual scanning retains the invoking draft under [QR behavior](recipient-qr.md#behavior). |
| x0 | [transfer-other](#transfer-other) |
| x1 | [own-transfer-review](#own-transfer-review) |
| x2 | [authorize-quote](bank-authorization.md#authorize-quote) |
| x3 | [auth-quote-contract](bank-authorization.md#auth-quote-contract) |
| x4 | [transfer-unknown](#transfer-unknown) |
| x5 | [login-home](session-and-login.md#login-home) |
| x6 | [accounts-list](accounts-and-history.md#accounts-home) |
| x7 | [transfer-beneficiary](#transfer-beneficiary) |
<!-- ui-diagram:own-transfer-general:end -->


### own-transfer

| State | Meaning | Layout |
| --- | --- | --- |
| <a id="transfer-fixed"></a>transfer-fixed | [Account-scoped draft](ui/glossary.md#s-transfer-fixed) | [transfer](ui/layouts.md#transfer) |
| <a id="transfer-other"></a>transfer-other | [Other transfers and payments](ui/glossary.md#s-other-transfer); [Other transfer kinds and payments](transfers-and-payments.md#behavior) | — |
| <a id="transfer-beneficiary"></a>transfer-beneficiary | [Beneficiary management](ui/glossary.md#s-beneficiaries); [Add beneficiary and return](beneficiaries.md#behavior) | — |
| <a id="transfer-qr"></a>transfer-qr | [Recipient QR](ui/glossary.md#s-qr); contextual scanner retains this fixed draft under [QR behavior](recipient-qr.md#behavior). | — |

| From | Trigger | Element | Outcome | To |
| --- | --- | --- | --- | --- |
| transfer-fixed | [Open picker](ui/glossary.md#a-picker) | [transfer-destination](ui/layouts.md#transfer-destination) | [Destination account](ui/glossary.md#c-destination); pending [choices](ui/glossary.md#c-options-loading) retain opening intent with visible inline progress and active [Back](ui/glossary.md#a-back). | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Search choices](ui/glossary.md#a-search) | [transfer-destination](ui/layouts.md#transfer-destination) | [Destination account](ui/glossary.md#c-destination) | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Choose account](ui/glossary.md#a-select) | [transfer-destination](ui/layouts.md#transfer-destination) | [Destination account](ui/glossary.md#c-destination) · [Journey boundary](ui/glossary.md#c-boundary); selected same-bank/other-bank result retains its raw context; saved-recipient journey remains outside this modeled flow. | [transfer-other](#transfer-other) |
| transfer-fixed | [Choose account](ui/glossary.md#a-select) | [transfer-destination](ui/layouts.md#transfer-destination) | [Destination account](ui/glossary.md#c-destination); selected result is an own-account bank context; preserve the selected [funding account](ui/glossary.md#c-source) when the loaded context is unchanged. | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Edit value](ui/glossary.md#a-edit) | [transfer-amount](ui/layouts.md#transfer-amount) | [Principal amount](ui/glossary.md#c-amount) | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Retry read](ui/glossary.md#a-retry-read) | [transfer-retry](ui/layouts.md#transfer-retry) | [Request feedback](ui/glossary.md#c-feedback); explicit fresh catalogue read after a failure; preserve draft and retain only matching current bank identities, never submit funds. | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Toggle choice](ui/glossary.md#a-toggle) | [transfer-memo-toggle](ui/layouts.md#transfer-memo-toggle) | [Optional details](ui/glossary.md#c-disclosure) · [Transfer memo](ui/glossary.md#c-memo); expand or collapse without losing entered text. | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Edit value](ui/glossary.md#a-edit) | [transfer-memo](ui/layouts.md#transfer-memo) | [Transfer memo](ui/glossary.md#c-memo) | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Choose transfer kind](ui/glossary.md#a-kind) | [transfer-kind](ui/layouts.md#transfer-kind) | [Transfer kind](ui/glossary.md#c-kind) · [Destination account](ui/glossary.md#c-destination); another category clears the active destination/search and has no passive summary. Return to the last recipient’s category or All restores it; a new selection replaces it. Preserve [funding](ui/glossary.md#c-source), [amount](ui/glossary.md#c-amount) and [memo](ui/glossary.md#c-memo); no hidden-recipient quote or bank request. | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Add beneficiary](ui/glossary.md#a-beneficiary) | [transfer-add](ui/layouts.md#transfer-add) | [Journey boundary](ui/glossary.md#c-boundary) · [Funding account](ui/glossary.md#c-source) · [Principal amount](ui/glossary.md#c-amount) · [Transfer memo](ui/glossary.md#c-memo); the visible Other banks filter seeds the add-form category only. Ordinary Back/cancellation refreshes bank choices and retains the visible prior recipient when still offered, uniquely matched payer, amount and memo without quoting or sending. Only explicit Continue after full registration requests a new target, reveals its category when a category is active (All stays All), and clears the prior recipient before unique fresh matching. Missing or ambiguous requested identity blocks quoting until explicitly corrected. | [transfer-beneficiary](#transfer-beneficiary) |
| transfer-fixed | [Back](ui/glossary.md#a-back) | [transfer-back](ui/layouts.md#transfer-back) | [Bank session](ui/glossary.md#c-session); Account-scoped entry: leave without completed result; retain the selected Home account and expanded details. During [choice loading](ui/glossary.md#c-options-loading), leave immediately, cancel the form read and reject late results; no funds are submitted. | [accounts-home](accounts-and-history.md#accounts-home) |
| transfer-fixed | [Request quote](ui/glossary.md#a-quote) | [transfer-next](ui/layouts.md#transfer-next) | [Bank quote](ui/glossary.md#c-quote); Draft validation and preflight succeed; bank-returned quote only. Errors remain on draft; authorization resumes preflight, never submission. | [own-transfer-review](#own-transfer-review) |
| transfer-fixed | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [authorize-quote](bank-authorization.md#authorize-quote) |
| transfer-fixed | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-quote-contract](bank-authorization.md#auth-quote-contract) |
| transfer-fixed | [Restore unresolved operation](ui/glossary.md#e-restore) | — | [Money uncertainty marker](ui/glossary.md#c-marker); No automatic retry; received evidence remains visible if available. Immediately invalidate cached and active [account activity](ui/glossary.md#c-history) while the guard remains, before any later acknowledgment. | [transfer-unknown](#transfer-unknown) |
| transfer-fixed | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| transfer-fixed | [Open another journey](ui/glossary.md#a-other) | [transfer-scan](ui/layouts.md#transfer-scan) | [Contextual recipient scanning](ui/glossary.md#c-scan-intent); retain fixed source, amount and memo; no quote/submission. | [transfer-qr](#transfer-qr) |

<!-- ui-diagram:own-transfer:start -->
```mermaid
flowchart TD
    n0["Account-scoped draft"]
    n1["Other transfers and payments"]
    n2["Beneficiary management"]
    n3["Recipient QR"]
    x0["Home ready"]
    x1["Quote under review"]
    x2["Manual challenge"]
    x3["Bank terms pending"]
    x4["Result unresolved"]
    x5["Signed out"]
    n0 -->|"Open picker"| n0
    n0 -->|"Search choices"| n0
    n0 -->|"Choose account"| n1
    n0 -->|"Choose account"| n0
    n0 -->|"Edit value"| n0
    n0 -->|"Retry read"| n0
    n0 -->|"Toggle choice"| n0
    n0 -->|"Edit value"| n0
    n0 -->|"Choose transfer kind"| n0
    n0 -->|"Add beneficiary"| n2
    n0 -->|"Back"| x0
    n0 -->|"Request quote"| x1
    n0 -->|"Request failure"| n0
    n0 -->|"Challenge required"| x2
    n0 -->|"Contract required"| x3
    n0 -->|"Restore unresolved operation"| x4
    n0 -->|"Session ended"| x5
    n0 -->|"Open another journey"| n3
```

| Node | Reference |
| --- | --- |
| n0 | [transfer-fixed](#transfer-fixed) · [Account-scoped draft](ui/glossary.md#s-transfer-fixed) |
| n1 | [transfer-other](#transfer-other) · [Other transfers and payments](ui/glossary.md#s-other-transfer); [Other transfer kinds and payments](transfers-and-payments.md#behavior) |
| n2 | [transfer-beneficiary](#transfer-beneficiary) · [Beneficiary management](ui/glossary.md#s-beneficiaries); [Add beneficiary and return](beneficiaries.md#behavior) |
| n3 | [transfer-qr](#transfer-qr) · [Recipient QR](ui/glossary.md#s-qr); contextual scanner retains this fixed draft under [QR behavior](recipient-qr.md#behavior). |
| x0 | [accounts-home](accounts-and-history.md#accounts-home) |
| x1 | [own-transfer-review](#own-transfer-review) |
| x2 | [authorize-quote](bank-authorization.md#authorize-quote) |
| x3 | [auth-quote-contract](bank-authorization.md#auth-quote-contract) |
| x4 | [transfer-unknown](#transfer-unknown) |
| x5 | [login-home](session-and-login.md#login-home) |
<!-- ui-diagram:own-transfer:end -->


### own-transfer-review

| State | Meaning | Layout |
| --- | --- | --- |
| <a id="transfer-review"></a>transfer-review | [Quote under review](ui/glossary.md#s-review) | [review](ui/layouts.md#review) |

| From | Trigger | Element | Outcome | To |
| --- | --- | --- | --- | --- |
| transfer-review | [Toggle choice](ui/glossary.md#a-toggle) | [review-details-toggle](ui/layouts.md#review-details-toggle) | [Optional details](ui/glossary.md#c-disclosure); show additional quote metadata without changing review identity or hiding costs/consent. | [transfer-review](#transfer-review) |
| transfer-review | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank quote](ui/glossary.md#c-quote); local network selection or quote-display error before submission stays inline on review; missing costs continue to block Send. | [transfer-review](#transfer-review) |
| transfer-review | [Choose bank network](ui/glossary.md#a-network) | [review-network](ui/layouts.md#review-network) | [Bank network](ui/glossary.md#c-network) · [Bank quote](ui/glossary.md#c-quote) | [transfer-review](#transfer-review) |
| transfer-review | [Back](ui/glossary.md#a-back) | [review-back](ui/layouts.md#review-back) | [Bank quote](ui/glossary.md#c-quote); Account-scoped entry: toolbar and system Back invalidate the quote and restore payer, destination, amount and memo in the populated draft; fixed payer stays locked. | [own-transfer](#own-transfer) |
| transfer-review | [Send reviewed transfer](ui/glossary.md#a-send) | [review-send](ui/layouts.md#review-send) | [Money uncertainty marker](ui/glossary.md#c-marker) · [Real-money confirmation](ui/glossary.md#c-confirm); Only definitive actual bank receipt reaches this result; challenge/contract/error/unknown responses follow their separate rows. Guard storage failure sends nothing and returns to the form. | [transfer-result](#transfer-result) |
| transfer-review | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [authorize-submit](bank-authorization.md#authorize-submit) |
| transfer-review | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-submit-contract](bank-authorization.md#auth-submit-contract) |
| transfer-review | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback); account-scoped entry; definitive rejection/storage failure returns to form | [own-transfer](#own-transfer) |
| transfer-review | [Outcome unknown](ui/glossary.md#e-unknown) | — | [Money uncertainty marker](ui/glossary.md#c-marker); No automatic retry; received evidence remains visible if available. Immediately invalidate cached and active [account activity](ui/glossary.md#c-history) while the guard remains, before any later acknowledgment. | [transfer-unknown](#transfer-unknown) |
| transfer-review | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| transfer-review | [Back](ui/glossary.md#a-back) | [review-back](ui/layouts.md#review-back) | [Bank quote](ui/glossary.md#c-quote); General entry: toolbar and system Back invalidate the quote and restore payer, destination, amount and memo, preserving general source selection. | [own-transfer-general](#own-transfer-general) |
| transfer-review | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback); general entry; definitive failure sends nothing further | [own-transfer-general](#own-transfer-general) |

<!-- ui-diagram:own-transfer-review:start -->
```mermaid
flowchart TD
    n0["Quote under review"]
    x0["Account-scoped draft"]
    x1["Bank result received"]
    x2["Manual challenge"]
    x3["Bank terms pending"]
    x4["Result unresolved"]
    x5["Signed out"]
    x6["General transfer draft"]
    n0 -->|"Toggle choice"| n0
    n0 -->|"Request failure"| n0
    n0 -->|"Choose bank network"| n0
    n0 -->|"Back"| x0
    n0 -->|"Send reviewed transfer"| x1
    n0 -->|"Challenge required"| x2
    n0 -->|"Contract required"| x3
    n0 -->|"Request failure"| x0
    n0 -->|"Outcome unknown"| x4
    n0 -->|"Session ended"| x5
    n0 -->|"Back"| x6
    n0 -->|"Request failure"| x6
```

| Node | Reference |
| --- | --- |
| n0 | [transfer-review](#transfer-review) · [Quote under review](ui/glossary.md#s-review) |
| x0 | [own-transfer](#own-transfer) |
| x1 | [transfer-result](#transfer-result) |
| x2 | [authorize-submit](bank-authorization.md#authorize-submit) |
| x3 | [auth-submit-contract](bank-authorization.md#auth-submit-contract) |
| x4 | [transfer-unknown](#transfer-unknown) |
| x5 | [login-home](session-and-login.md#login-home) |
| x6 | [own-transfer-general](#own-transfer-general) |
<!-- ui-diagram:own-transfer-review:end -->


### own-transfer-result

| State | Meaning | Layout |
| --- | --- | --- |
| <a id="transfer-result"></a>transfer-result | [Bank result received](ui/glossary.md#s-result) | [result](ui/layouts.md#result) |
| <a id="transfer-unknown"></a>transfer-unknown | [Result unresolved](ui/glossary.md#s-unknown) | [unknown](ui/layouts.md#unknown) |
| <a id="transfer-reconcile"></a>transfer-reconcile | [Owner check pending](ui/glossary.md#s-reconcile) | [reconcile](ui/layouts.md#reconcile) |

| From | Trigger | Element | Outcome | To |
| --- | --- | --- | --- | --- |
| transfer-result | [Outcome unknown](ui/glossary.md#e-unknown) | — | [Money uncertainty marker](ui/glossary.md#c-marker) · [Bank evidence](ui/glossary.md#c-receipt); No automatic retry; received evidence remains visible if available. Immediately invalidate cached and active [account activity](ui/glossary.md#c-history) while the guard remains, before any later acknowledgment. | [transfer-unknown](#transfer-unknown) |
| transfer-result | [Restore unresolved operation](ui/glossary.md#e-restore) | — | [Money uncertainty marker](ui/glossary.md#c-marker); No automatic retry; received evidence remains visible if available. Immediately invalidate cached and active [account activity](ui/glossary.md#c-history) while the guard remains, before any later acknowledgment. | [transfer-unknown](#transfer-unknown) |
| transfer-result | [Share bank evidence](ui/glossary.md#a-share) | [result-share](ui/layouts.md#result-share) | [Bank evidence](ui/glossary.md#c-receipt) · [Receipt PDF](ui/glossary.md#c-receipt-pdf); validate the original session, share the displayed PDF or show local failure; no bank request. | [transfer-result](#transfer-result) |
| transfer-result | [Print receipt](ui/glossary.md#a-print-receipt) | [result-pdf-print](ui/layouts.md#result-pdf-print) | [Receipt PDF](ui/glossary.md#c-receipt-pdf); valid supplied reference and prepared PDF only; validate original [bank session](ui/glossary.md#c-session) before layout and during writes, with local cancellation/failure and no bank request. | [transfer-result](#transfer-result) |
| transfer-result | [Save receipt PDF](ui/glossary.md#a-save-receipt) | [result-pdf-save](ui/layouts.md#result-pdf-save) | [Receipt PDF](ui/glossary.md#c-receipt-pdf) · [Bank evidence](ui/glossary.md#c-receipt); Android picker cancellation writes nothing; selection saves the chosen snapshot after original [bank session](ui/glossary.md#c-session) validation, or reports local failure and attempts incomplete-file cleanup. No monetary request or guard change. | [transfer-result](#transfer-result) |
| transfer-result | [Previous receipt page](ui/glossary.md#a-receipt-previous) | [result-pdf-previous](ui/layouts.md#result-pdf-previous) | [Receipt PDF](ui/glossary.md#c-receipt-pdf) · [Bank evidence](ui/glossary.md#c-receipt); available under the declared PDF control conditions; no banking request or outcome change. | [transfer-result](#transfer-result) |
| transfer-result | [Next receipt page](ui/glossary.md#a-receipt-next) | [result-pdf-next](ui/layouts.md#result-pdf-next) | [Receipt PDF](ui/glossary.md#c-receipt-pdf) · [Bank evidence](ui/glossary.md#c-receipt); available under the declared PDF control conditions; no banking request or outcome change. | [transfer-result](#transfer-result) |
| transfer-result | [Zoom receipt](ui/glossary.md#a-receipt-zoom) | [result-pdf-zoom](ui/layouts.md#result-pdf-zoom) | [Receipt PDF](ui/glossary.md#c-receipt-pdf) · [Bank evidence](ui/glossary.md#c-receipt); available under the declared PDF control conditions; no banking request or outcome change. | [transfer-result](#transfer-result) |
| transfer-result | [Back](ui/glossary.md#a-back) | [result-accounts](ui/layouts.md#result-accounts) | [Bank evidence](ui/glossary.md#c-receipt) · [Invoking context](ui/glossary.md#c-return-context); Completed operation invokes host refresh, clears selected account/history and returns to account list for either entry mode. | [accounts-list](accounts-and-history.md#accounts-home) |
| transfer-result | [Back](ui/glossary.md#a-back) | [result-back](ui/layouts.md#result-back) | [Bank evidence](ui/glossary.md#c-receipt) · [Invoking context](ui/glossary.md#c-return-context); Completed operation invokes host refresh, clears selected account/history and returns to account list for either entry mode. | [accounts-list](accounts-and-history.md#accounts-home) |
| transfer-unknown | [Share bank evidence](ui/glossary.md#a-share) | [unknown-share](ui/layouts.md#unknown-share) | [Money uncertainty marker](ui/glossary.md#c-marker) · [Bank evidence](ui/glossary.md#c-receipt) · [Receipt PDF](ui/glossary.md#c-receipt-pdf); validate the original session, share the unresolved PDF or show local failure; never replay or acknowledge money. | [transfer-unknown](#transfer-unknown) |
| transfer-unknown | [Print receipt](ui/glossary.md#a-print-receipt) | [unknown-pdf-print](ui/layouts.md#unknown-pdf-print) | [Receipt PDF](ui/glossary.md#c-receipt-pdf); valid supplied reference and prepared PDF only; validate original [bank session](ui/glossary.md#c-session) before layout and during writes, with local cancellation/failure and no bank request. | [transfer-unknown](#transfer-unknown) |
| transfer-unknown | [Save receipt PDF](ui/glossary.md#a-save-receipt) | [unknown-pdf-save](ui/layouts.md#unknown-pdf-save) | [Receipt PDF](ui/glossary.md#c-receipt-pdf) · [Bank evidence](ui/glossary.md#c-receipt); Android picker cancellation writes nothing; selection saves the chosen snapshot after original [bank session](ui/glossary.md#c-session) validation, or reports local failure and attempts incomplete-file cleanup. No monetary request or guard change. | [transfer-unknown](#transfer-unknown) |
| transfer-unknown | [Previous receipt page](ui/glossary.md#a-receipt-previous) | [unknown-pdf-previous](ui/layouts.md#unknown-pdf-previous) | [Receipt PDF](ui/glossary.md#c-receipt-pdf) · [Bank evidence](ui/glossary.md#c-receipt); available under the declared PDF control conditions; no banking request or outcome change. | [transfer-unknown](#transfer-unknown) |
| transfer-unknown | [Next receipt page](ui/glossary.md#a-receipt-next) | [unknown-pdf-next](ui/layouts.md#unknown-pdf-next) | [Receipt PDF](ui/glossary.md#c-receipt-pdf) · [Bank evidence](ui/glossary.md#c-receipt); available under the declared PDF control conditions; no banking request or outcome change. | [transfer-unknown](#transfer-unknown) |
| transfer-unknown | [Zoom receipt](ui/glossary.md#a-receipt-zoom) | [unknown-pdf-zoom](ui/layouts.md#unknown-pdf-zoom) | [Receipt PDF](ui/glossary.md#c-receipt-pdf) · [Bank evidence](ui/glossary.md#c-receipt); available under the declared PDF control conditions; no banking request or outcome change. | [transfer-unknown](#transfer-unknown) |
| transfer-unknown | [Read activity](ui/glossary.md#a-history) | [unknown-accounts](ui/layouts.md#unknown-accounts) | [Money uncertainty marker](ui/glossary.md#c-marker) · [Account activity](ui/glossary.md#c-history); the current reviewed submission supplies a known payer which uniquely resolves to one current account product: invalidate cached/active history, then request fresh activity without replaying or clearing the money marker. | [accounts-history-pending](accounts-and-history.md#accounts-history-pending) |
| transfer-unknown | [Read activity](ui/glossary.md#a-history) | [unknown-accounts](ui/layouts.md#unknown-accounts) | [Money uncertainty marker](ui/glossary.md#c-marker) · [Account activity](ui/glossary.md#c-history); review provenance is missing (including restored uncertainty), or the reviewed payer has no unique current account-product match: return to accounts without initial-account fallback, fetching another account or replaying funds. Invalidate cached/active history and refresh the pending-operation notice. | [accounts-list](accounts-and-history.md#accounts-home) |
| transfer-unknown | [Back](ui/glossary.md#a-back) | [unknown-back](ui/layouts.md#unknown-back) | [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: leave unresolved result without replay or clearing the money marker; restore the retained account surface after refreshing pending-marker status and invalidating both cached and active history. No history fetch or guard acknowledgment occurs on exit. | [accounts-home](accounts-and-history.md#accounts-home) |
| transfer-unknown | [Back](ui/glossary.md#a-back) | [unknown-back](ui/layouts.md#unknown-back) | [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); General entry: leave unresolved result without replay or clearing the money marker; restore the retained account surface after refreshing pending-marker status and invalidating both cached and active history. No history fetch or guard acknowledgment occurs on exit. | [accounts-list](accounts-and-history.md#accounts-home) |
| transfer-unknown | [Open reconciliation](ui/glossary.md#a-ask-reconcile) | [unknown-reconcile](ui/layouts.md#unknown-reconcile) | [Owner reconciliation](ui/glossary.md#c-reconcile) | [transfer-reconcile](#transfer-reconcile) |
| transfer-reconcile | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); parent idle/session closure discards the pending surface and private context, returns to signed-out home with any session notice, and retains any durable money uncertainty without acknowledgment or replay. | [login-home](session-and-login.md#login-home) |
| transfer-reconcile | [Toggle choice](ui/glossary.md#a-toggle) | [reconcile-checked](ui/layouts.md#reconcile-checked) | [Owner reconciliation](ui/glossary.md#c-reconcile) | [transfer-reconcile](#transfer-reconcile) |
| transfer-reconcile | [Acknowledge checked status](ui/glossary.md#a-reconcile) | [reconcile-confirm](ui/layouts.md#reconcile-confirm) | [Owner reconciliation](ui/glossary.md#c-reconcile) · [Money uncertainty marker](ui/glossary.md#c-marker); Requires checked owner confirmation and idle UI; history entry additionally requires loaded history. Clears only money marker, never proves settlement or repeats funds. Account-scoped entry: keep the original fixed-source entry mode, discard all retained bank-row identities and prior draft values, then freshly resolve the locked account from bank options. | [own-transfer](#own-transfer) |
| transfer-reconcile | [Back](ui/glossary.md#a-back) | [reconcile-cancel](ui/layouts.md#reconcile-cancel) | [Money uncertainty marker](ui/glossary.md#c-marker); only while the originating [bank session](ui/glossary.md#c-session) remains current; cancellation retains the marker, draft identities, reviewed-source evidence and underlying context. | [transfer-unknown](#transfer-unknown) |
| transfer-reconcile | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Money uncertainty marker](ui/glossary.md#c-marker); acknowledgment-storage failure preserves the guard and all draft/payer/reviewed-source evidence. | [transfer-unknown](#transfer-unknown) |
| transfer-unknown | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| transfer-result | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| transfer-result | [Dismiss feedback](ui/glossary.md#a-ack-error) | [result-feedback](ui/layouts.md#result-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [transfer-result](#transfer-result) |
| transfer-unknown | [Dismiss feedback](ui/glossary.md#a-ack-error) | [unknown-feedback](ui/layouts.md#unknown-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [transfer-unknown](#transfer-unknown) |
| transfer-reconcile | [Dismiss feedback](ui/glossary.md#a-ack-error) | [reconcile-feedback](ui/layouts.md#reconcile-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [transfer-reconcile](#transfer-reconcile) |
| transfer-reconcile | [Acknowledge checked status](ui/glossary.md#a-reconcile) | [reconcile-confirm](ui/layouts.md#reconcile-confirm) | [Owner reconciliation](ui/glossary.md#c-reconcile) · [Money uncertainty marker](ui/glossary.md#c-marker); Requires checked owner confirmation and idle UI; history entry additionally requires loaded history. Clears only money marker, never proves settlement or repeats funds. General entry: keep general source-selection mode but discard all retained/manual payer identity, reviewed-source evidence and draft values before fresh bank options. | [own-transfer-general](#own-transfer-general) |

<!-- ui-diagram:own-transfer-result:start -->
```mermaid
flowchart TD
    n0["Bank result received"]
    n1["Result unresolved"]
    n2["Owner check pending"]
    x0["Home ready"]
    x1["History not loaded"]
    x2["Signed out"]
    x3["Account-scoped draft"]
    x4["General transfer draft"]
    n0 -->|"Outcome unknown"| n1
    n0 -->|"Restore unresolved operation"| n1
    n0 -->|"Share bank evidence"| n0
    n0 -->|"Print receipt"| n0
    n0 -->|"Save receipt PDF"| n0
    n0 -->|"Previous receipt page"| n0
    n0 -->|"Next receipt page"| n0
    n0 -->|"Zoom receipt"| n0
    n0 -->|"Back"| x0
    n0 -->|"Back"| x0
    n1 -->|"Share bank evidence"| n1
    n1 -->|"Print receipt"| n1
    n1 -->|"Save receipt PDF"| n1
    n1 -->|"Previous receipt page"| n1
    n1 -->|"Next receipt page"| n1
    n1 -->|"Zoom receipt"| n1
    n1 -->|"Read activity"| x1
    n1 -->|"Read activity"| x0
    n1 -->|"Back"| x0
    n1 -->|"Back"| x0
    n1 -->|"Open reconciliation"| n2
    n2 -->|"Session ended"| x2
    n2 -->|"Toggle choice"| n2
    n2 -->|"Acknowledge checked status"| x3
    n2 -->|"Back"| n1
    n2 -->|"Request failure"| n1
    n1 -->|"Session ended"| x2
    n0 -->|"Session ended"| x2
    n0 -->|"Dismiss feedback"| n0
    n1 -->|"Dismiss feedback"| n1
    n2 -->|"Dismiss feedback"| n2
    n2 -->|"Acknowledge checked status"| x4
```

| Node | Reference |
| --- | --- |
| n0 | [transfer-result](#transfer-result) · [Bank result received](ui/glossary.md#s-result) |
| n1 | [transfer-unknown](#transfer-unknown) · [Result unresolved](ui/glossary.md#s-unknown) |
| n2 | [transfer-reconcile](#transfer-reconcile) · [Owner check pending](ui/glossary.md#s-reconcile) |
| x0 | [accounts-list](accounts-and-history.md#accounts-home) |
| x1 | [accounts-history-pending](accounts-and-history.md#accounts-history-pending) |
| x2 | [login-home](session-and-login.md#login-home) |
| x3 | [own-transfer](#own-transfer) |
| x4 | [own-transfer-general](#own-transfer-general) |
<!-- ui-diagram:own-transfer-result:end -->



## Entry Points

- [LiveTaxes.kt](../app/src/main/java/com/santacruz/modern/network/LiveTaxes.kt)
- [LivePayments.kt](../app/src/main/java/com/santacruz/modern/network/LivePayments.kt)
- [SubmissionGuard.kt](../app/src/main/java/com/santacruz/modern/network/SubmissionGuard.kt)
- [LiveTransferOptionsCache.kt](../app/src/main/java/com/santacruz/modern/network/LiveTransferOptionsCache.kt)
- [ReceiptPrinting.kt](../app/src/main/java/com/santacruz/modern/ui/ReceiptPrinting.kt)
- [ReceiptPdf.kt](../app/src/main/java/com/santacruz/modern/ui/ReceiptPdf.kt)
- [LiveTransferScreen.kt](../app/src/main/java/com/santacruz/modern/ui/LiveTransferScreen.kt)
- [TransferSelection.kt](../app/src/main/java/com/santacruz/modern/ui/TransferSelection.kt)
- [Shared disclosure controls](../app/src/main/java/com/santacruz/modern/ui/Components.kt)
- [AccountPicker.kt](../app/src/main/java/com/santacruz/modern/ui/AccountPicker.kt)
- [AmountField.kt](../app/src/main/java/com/santacruz/modern/ui/AmountField.kt)
- [Preflight and execute evidence](../research/API.md)

## Subfeatures

### Selection and quote identity

Options, balances, quotes and pending challenges belong to the current context and
session. Refresh, cancellation and new selection invalidate old identities. A late
preflight response cannot restore a canceled review.

### Independent write protection

The money marker contains no account, amount or bank token. Beneficiary/card
reconciliation cannot clear it. A definitively unsent request differs from a
possibly accepted submission; never downgrade uncertainty to retryable failure.

## Invariants

- UI entry, picker opening, preloading and language changes never submit funds.
- Bank responses cannot silently change the reviewed recipient or principal.
- No guessed exchange rate, fee, receipt or local demo fallback enters live flows.
- Automatic current-step authorization retains original confirmation and uncertainty.
- Scheduled, international/SIP, Express and other research-only flows are outside
  this native contract unless separately implemented and specified.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Validate exact amount parsing before any banking request.

#### Test cases

- Decimal separators retain cents and invalid/overflow amounts fail: app/src/test/java/com/santacruz/modern/data/MoneyTest.kt:parsesDecimalSeparatorsWithoutLosingMinorUnits,rejectsZeroNegativeAmbiguousAndOverpreciseAmounts,rejectsOverflowAndAcceptsLongMaximumExactly

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Verify raw selections, balances, quotes, exact submission and durable uncertainty.

#### Test cases

- Registration-ID collisions do not block different destinations; actual same-bank accounts are rejected and equal numbers at another bank remain distinct: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:registrationIdCollisionDoesNotReplaceTheDestinationAccount,actualSameBankDestinationIsRejectedEvenWithAnotherRegistrationId,anotherBanksAccountNumberMayEqualTheSourceNumber
- Tax catalogue/validation routes, exact ad-hoc payload, fixed identity/amount, stale and invalid assessments, quote tampering, challenge replay, late cancellation and uncertain outcomes: app/src/test/java/com/santacruz/modern/network/LiveTaxesTest.kt:catalogueUsesCompaniesAndValidationDoesNotQuoteOrSend,taxPreflightAndSubmissionKeepValidatedIdentityFixedAmountAndPreciseCosts,changedAmountForgedAssessmentOrClearedValidationCannotQuote,invalidReferencesAndUnlistedOrAlteredCompaniesNeverReachLookup,malformedOrNonpositiveAssessmentClearsPreviousValidation,bankCannotReplaceTaxCompanyRecipientCurrencyOrAmountInQuote,submissionChallengeReplaysOnlyTheReviewedTaxEnvelope,unknownTaxPaymentBlocksFurtherMoneyUntilReconciliation,cancellationRejectsLateTaxValidation

- Context/balance inputs remain bank-owned and forged selections fail before network: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:loadsExactBankContextsWithoutInventingRecipients,paymentBalanceIsRequiredAndContextRefreshInvalidatesOldBalance,rejectsUnloadedOrReconstructedBankSelectionsBeforeNetworkCalls
- Card and service balance lookups retain their distinct destination contracts: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:cardBalanceQueriesContextIdentifierAndPaymentRetainsContextRecipient,serviceBalanceFlattensOriginalSectionsAndUsesBankResolvedTargetAndCompany,malformedServiceBalanceReportsOnlySchemaFieldAndNeverStartsPayment,registeredServiceUsesExplicitContextContractWhenBalanceOmitsIdentity,balanceContractAliasesTakePriorityOverRegisteredMetadata,resolvedBalanceIdentityWinsOverRegisteredContextMetadata
- Quotes retain exact amounts and require real fees/source FX debit: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:preflightDoesNotRoundLongMaximumThroughDouble,missingFeesRejectQuoteRatherThanDefaultingToZero,crossCurrencyRequiresAndPreservesActualBankExchangeQuote,crossCurrencyQuoteWithoutBankDebitNeverInheritsDestinationAmount
- Null network choices retain bank costs and malformed quote diagnostics contain only fixed fields: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:serviceQuoteAcceptsAbsentNullAndEmptyNetworkChoicesWithoutChangingBankAmounts,nullNetworksNeverSubstituteForUnreportedCosts,malformedQuoteDiagnosticsIdentifyOnlyTheFieldAndNeverStartPayment,quoteShapeDiagnosticsDistinguishResponseRootEnvelopeAndDataWithoutBankValues,invalidPreparationInputsAndTransportShapesHaveSeparateDiagnostics
- Explicit submission preserves review and malformed receipts stay unknown: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:explicitSubmitUsesReviewedEnvelopeAndReturnsActualReceiptAndCode,bankCannotChangeReviewedRecipientNumberOrSameCurrencyPrincipal,malformedFinalReceiptIsUnknownRatherThanFabricatedSuccessOrRetry
- Durable guards prevent retries across recreation/storage failure: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:submitTimeoutLatchesUnknownWithoutRetryUntilExplicitReconciliation,durableGuardRetainsUnknownAcrossServiceRecreation,guardStorageFailurePreventsAnyMonetaryNetworkCall,guardCleanupFailureRetainsAcknowledgedBankReceiptAndBlocksFurtherSubmission
- Canceled quote/submit responses cannot restore review or erase uncertainty: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:cancellationWhileQuoteRequestRunsCannotRestoreReview,cancellationWhileSubmitRunsConservativelyLatchesUnknown
- Picker reads share preloads and session clearing rejects late results: app/src/test/java/com/santacruz/modern/network/LiveTransferOptionsCacheTest.kt:preloadStartsAllTransferKindsAndPickerJoinsPendingRequest,preloadFailureIsQuietAndExplicitRetryCanLoadAgain,clearingCancelsPendingReadsAndCannotRestorePreviousSessionData
- Completed cached categories do not wait behind another category, and service cancellation rejects late cached options: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:completedCachedCategoryDoesNotWaitForPendingOwnRead,canceledServiceRejectsLateCachedOptions
- Memo length and control-character boundaries fail before preflight network activity: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:memoBoundariesRejectBeforeAnyPreflightRequestAndPreserveValidText

- Bank electronic-tax precision is preserved without relaxing principal precision or invalid-tax rejection: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:serviceQuoteRetainsFractionalElectronicTaxThroughExplicitSubmission,electronicTaxStillRejectsNegativeMalformedAndOutOfRangeValues,fractionalElectronicTaxNeverRelaxesPrincipalMinorUnitPrecision

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Verify bank choice labels, search and missing-balance handling.

#### Test cases

- Nested label rendering visits each text leaf once per render: app/src/test/java/com/santacruz/modern/i18n/JoinedTextTest.kt:nestedTextRendersEachLeafOnceRatherThanOncePerCharacter
- Picker normalization renders nested text once and skips metadata for a blank query: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:nestedSearchTextIsRenderedOnceAndEmptyQueryDoesNotReadIt
- Backslash and mixed-separator account labels retain readable words and masked identifiers, search accepts backslashes and bank identity stays unchanged: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:backslashAndMixedPackedLabelsAreReadableWithoutChangingBankIdentity
- Own headings omit duplicate case variants and exact formatted account/currency fields while raw bank text remains unchanged: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:packedOwnAccountLabelRemovesRepeatedHolderAndExactFormattedIdentity
- Own/recipient summaries preserve masked identity/currency and accent-insensitive search: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:ownAccountShowsShortTypeMaskedDigitsCurrencyAndAvailableMoney,beneficiaryUsesNameBankCurrencyAndMaskedNumberWithAccentInsensitiveSearch,missingOrMalformedBalanceNeverInventsMoney
- Repeated display names collapse and distinct slash-delimited words receive readable separators without changing raw bank records: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:repeatedRecipientNameIsCollapsedOnlyForDisplay
- Recipient display/search distinguishes the destination from its registration ID while preserving the supplied bank mask: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:recipientDisplayAndSearchUseActualAccountInsteadOfRegistrationId,bankMaskIsRetainedForNonnumericPaymentIdentifiers

- Full account/currency matching never uses a suffix, ambiguous payer or reward funding: app/src/test/java/com/santacruz/modern/ui/AccountSourceTest.kt:matchesFullAccountAndCurrencyInsteadOfFirstPayerOrSuffix,bankFormattingDoesNotRequireReselectingTheAccount,missingAmbiguousOrRewardFundingNeverSelectsAnotherAccount


- Stable full-identity selections, unique fresh beneficiary preselection and sole eligible payer respect bank ownership: app/src/test/java/com/santacruz/modern/ui/TransferSelectionTest.kt:selectionMatchesCurrentFullIdentityAcrossReorderingAndBalanceRefresh,beneficiaryPreselectionRequiresUniqueFullNumberCurrencyAndBankIdentity,solePayerEligibilityExcludesRewardsAndAmbiguousBankRecords,registeredAccountMatchesFreshBankRecordIdButRetainsBothIdentities

- Bank type codes do not conflict with descriptive names, remain field-specific across omissions and still reject changed codes/types or duplicate offers: app/src/test/java/com/santacruz/modern/ui/TransferSelectionTest.kt:payerTypeCodeAndDescriptiveNameDoNotConflictWithTheSameBankRecord,unfamiliarPayerTypeCodesRemainFieldSpecificAndSurviveMissingMetadata
- Retained payer remapping accepts one compatible full-account/currency offer with metadata enrichment, but rejects conflicting bank/type/record identities, reward funding, ambiguity and missing accounts: app/src/test/java/com/santacruz/modern/ui/TransferSelectionTest.kt:payerRemappingAcceptsUniqueFullAccountAndCompatibleMetadataEnrichment,payerRemappingRejectsConflictingKnownBankTypeAndRecordIdentities,payerRemappingRejectsAmbiguityEvenWhenOneCandidateRetainsTheOldStrictKey,unavailableRetainedPayerNeverUsesSoleOtherAccountAndCanRecoverOnFreshRead
- Payer identity retains known bank/type/ID constraints through omitted metadata and accumulates compatible evidence while resolving to actual current bank records: app/src/test/java/com/santacruz/modern/ui/TransferSelectionTest.kt:payerIdentityRetainsKnownBankTypeAndIdsThroughOmittedMetadata,payerIdentityAccumulatesNewEvidenceWhileReturningActualCurrentBankRecords
- Raw bank mask fields cannot expose plain or overlong recipient account numbers: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:recipientBankMasksCannotExposePlainOrOverlongAccountNumbers

- Passive source/recipient summaries bound raw masks and unnamed fallback labels while preserving explicit bank labels; card context/type is capped at four digits: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:passiveSummariesBoundBankMasksAndFallbackLabelsWhilePreservingKnownNames,passiveCardRecipientSummaryCapsExplicitAndBankReportedCardsToFourDigits

- Packed labels separate known full identifiers, real service contracts and provider names without changing raw records; available funds use normalized complete numbers/currencies and reject ambiguous or suffix-only fallback: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:packedBankLabelsSeparateNamesAndKnownIdentifiersWithoutChangingRawRecords,servicePresentsHolderProviderAndActualContractInsteadOfRegistrationId,availableBalanceUsesNormalizedFullAccountAndCurrencyWithoutSuffixOrAmbiguousFallback

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Exercise selection identity, explicit Send from review, visible currency and independent markers.

#### Test cases

- Tax validation/review Back, reference edits, retryable lookup errors, fixed-source rejection and seven-language normal/150% text state retention: app/src/androidTest/java/com/santacruz/modern/TaxPaymentScreenTest.kt:validatesFixedAssessmentAndReviewBackRequiresFreshValidation,referenceEditsInvalidateBankAmountAndValidationFailureCanRetry,accountScopedTaxPaymentCannotUseDifferentOfferedPayer,taxDraftAndReviewRetainStateAcrossSevenLanguagesAndLargeText

- Pending choices show inline progress in all seven languages at normal/150% text without repeating reads; toolbar/system Back leave and cancel a blocked read, and finished choices/amount editing remain usable while another category loads: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:initialOptionsShowInlineProgressAndToolbarBackCancelsTheRead,androidBackLeavesWhileInitialOptionsAreStillPending,completedChoicesAndAmountStayUsableWhileAnotherCategoryLoads
- A fake transport actually returns options after toolbar Back cancellation without restoring the form; retained cached recipients remain selectable while an own-account read is pending, preserving draft edits and the quote gate: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:toolbarBackRejectsAnActualLateOptionsResponse,cachedRecipientChoicesStayUsableWhileOwnReadIsPending
- Opening a filtered destination waits for that category even when another category is complete, then opens automatically without an empty-list claim or repeated read: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:filteredPendingDestinationWaitsForItsOwnCategoryBeforeOpening
- Real service/payment forms show balances despite zero-padding and currency aliases, separate packed holder/contract text while quoting original bank IDs, and keep presentation stable across seven languages and 150% text without extra reads: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:paymentPayerShowsAvailableSummaryBalanceDespitePaddingAndCurrencyAlias,servicePickerSeparatesPackedHolderAndContractAndQuotesOriginalBankIdentity,serviceAndPayerIdentitiesFitAllLanguagesAndLargeTextWithoutRepeatingReads
- Service-payment entry has no unchosen-source warning, retains fixed DOP funding with bank type codes and retains explicit funding across service changes; genuinely unavailable selected funding still blocks without substitution or submission: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:serviceEntryDoesNotWarnAboutAnAccountTheOwnerHasNotChosen,fixedDopPayerWithTypeCodeAndNameSurvivesSwitchingToServices,changingRegisteredServiceKeepsTheExplicitlyChosenPayer,explicitlyChosenPayerMissingFromServicesStillWarnsWithoutSubstitution
- Account-scoped form entry hides the payer picker, preserves it across transfer/payment kinds and blocks unavailable funding: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:accountEntryKeepsSamePayerAcrossOwnSameBankAndOtherBankTransfers,accountEntryKeepsSamePayerForCardAndServicePayments,unavailableAccountBlocksQuoteAndNeverFallsBackToOtherPayer,generalEntryStillOffersSourceSelection
- Adding a beneficiary opens its form, returns with the transfer amount intact and never submits money: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:addBeneficiaryOpensFormAndReturnsToTransferWithoutSubmittingMoney
- Nested search-only metadata resolves into the current display language independently of visible titles/details, and search/selection stays responsive through all seven languages: app/src/androidTest/java/com/santacruz/modern/AccountPickerScreenTest.kt:nestedLocalizedSearchMetadataFollowsAllSevenLanguages
- Typing invalidates selected identity and pending preselection cannot overwrite search: app/src/androidTest/java/com/santacruz/modern/AccountPickerScreenTest.kt:typingClearsSelectionAndOnlyChoosingAResultRestoresIt,pendingInitialSelectionCannotOverrideAnActiveSearch
- Typing while a category filter hides the remembered recipient clears that identity before returning to All: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:typingWhileAFilterHidesTheRecipientClearsItsRememberedIdentity
- Pending picker opening waits for ready options and the end of blocking feedback: app/src/androidTest/java/com/santacruz/modern/AccountPickerScreenTest.kt:pendingPickerOpensOnlyAfterOptionsAndBusyModalAreReady
- Destination currency follows transfers and resolved payment targets: app/src/androidTest/java/com/santacruz/modern/AmountCurrencyScreenTest.kt:ownTransferUsesRecipientCurrencyAndUpdatesOnSelection,cardPaymentShowsCardCurrencyInsteadOfFundingCurrency,servicePaymentUsesCurrencyResolvedByBillBalance,emptyAmountKeepsCurrencyVisibleAtLargeFontSize
- Reviewed operations require explicit verification after system SMS autofill: app/src/androidTest/java/com/santacruz/modern/AutomaticOperationCodeTest.kt:transferRetainsExplicitReviewThenFillsSmsAndWaitsForVerify,paymentRetainsExplicitReviewThenFillsSmsAndWaitsForVerify
- Administrative reconciliation and recreation cannot remove money protection: app/src/androidTest/java/com/santacruz/modern/ExportAndGuardTest.kt:moneyMarkerSurvivesIndependentAdministrativeReconciliationAndRecreation
- History reconciliation requires loaded history and explicit checked owner confirmation: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:moneyReconciliationNeedsLoadedHistoryAndFreshCheckedConfirmation,failedHistoryReadCannotEnableMoneyReconciliation

- Payment balance buttons fill exact amounts, preserve the selected payer and never submit on selection: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:cardBalanceButtonsFillExactAmountsWithoutSubmitting,serviceBalanceButtonsFillExactAmountsWithoutSubmitting,unavailableOrInvalidBalanceChoicesStayDisabled,paymentBalanceChoicesFitEveryLanguageAtNormalAndLargeText

- General unknown-result reconciliation requires a fresh checked confirmation, preserves the guard/source evidence on cancellation and acknowledgment-storage failure, and clears draft/selection only after stored acknowledgment succeeds: app/src/androidTest/java/com/santacruz/modern/TransferReconciliationScreenTest.kt:generalReconciliationResetsDraftOnlyAfterSuccessfulStoredAcknowledgment
- Fixed-account and card-detail reconciliation require fresh checked gates, preserve the guard/source evidence on cancellation and acknowledgment-storage failure, and return to their configured source modes only after successful stored acknowledgment: app/src/androidTest/java/com/santacruz/modern/TransferReconciliationScreenTest.kt:fixedAccountReconciliationKeepsOnlyConfiguredSource,cardDetailReconciliationClearsManualFundingChoice

- Review keeps positive commission/tax and the full source/recipient/total-debit consequence visible; toolbar and Android Back restore the draft and require a fresh quote before Send: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:toolbarAndAndroidBackRestoreDraftAndEditsRequestNewQuoteWithoutSending
- Simplified home and review stay usable in seven languages at normal and large text without locale-triggered submission: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:simplifiedHomeAndReviewFitEveryLanguageAtNormalAndLargeText

- Partial destination read failures retain the actual bank message/code across locale rerendering without reads until explicit Retry; a sole general payer remains visible before quoting: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:partialDestinationFailureRemainsVisibleAndRetryLoadsMissingCategoryWithoutWriting,soleGeneralPayerIsVisibleAndAutoSelectedBeforeExplicitQuote

- Full beneficiary registration returns to the populated parent transfer and quotes the fresh raw recipient identity after payer reordering without sending money: app/src/androidTest/java/com/santacruz/modern/TransferBeneficiaryRoundTripTest.kt:successfulSaveReturnsToPopulatedGeneralTransferAndQuotesFreshRegisteredIdentityAfterReordering
- Missing or ambiguous freshly registered recipients clear the prior recipient, and missing/ambiguous retained payers block quoting without selecting a substitute: app/src/androidTest/java/com/santacruz/modern/TransferBeneficiaryRoundTripTest.kt:ambiguousRegisteredRecipientCannotSelectAnotherDestination,unavailableRegisteredRecipientCannotSelectSameSuffixDestination,ambiguousRetainedGeneralPayerCannotQuoteAfterBeneficiarySave,unavailableRetainedGeneralPayerCannotSwitchToSoleOtherPayerAfterBeneficiarySave
- Unknown-result navigation fetches history only for the exact uniquely resolved reviewed payer and preserves the money guard without replay: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:unknownTransferOpensFreshHistoryForExactReviewedPayer,unknownTransferWithAmbiguousPayerReturnsAccountsWithoutSubstituteHistory

- General payer selection survives compatible account-type enrichment and blocks ambiguous offers even when one row retains the earlier strict key: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:generalPayerSurvivesSameBankContextAddingKnownAccountType,ambiguousPayerEnrichmentBlocksEvenWhenOneOfferedRecordMatchesPreviousStrictKey
- Known payer type survives an intermediate context that omits it and blocks a later conflicting type before preflight: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:knownPayerTypeSurvivesMissingContextAndBlocksLaterConflictingType
- Card payment review bounds a plain-PAN server destination mask to four visible digits; review Back preserves manually selected funding and edited amount, requiring a new exact-bank quote without submitting: app/src/androidTest/java/com/santacruz/modern/LiveCardsScreenTest.kt:selectedCreditCardUsesExactPayeeAndRequiresFundingSelection

- Returning from unknown money invalidates both active and cached history across a different-account round trip, updates the pending notice and gates reconciliation on a fresh read: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:unknownBackInvalidatesDirectHistoryAfterAnotherAccountRoundTrip,unknownBackInvalidatesDetailsHistoryAfterAnotherAccountRoundTrip
- Restored uncertainty and ambiguous account-scoped payer matching cannot substitute the configured initial account for reviewed-source evidence: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:unknownTransferWithAmbiguousScopedPayerReturnsAccountsWithoutSubstituteHistory,restoredUnknownTransferFromAnotherAccountNeverSubstitutesHistory

- LOGIN_REQUIRED during preparation reads and before quote invokes session closure without quoting or sending money: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:loginRequiredDuringInitialOptionsTerminatesSessionWithoutBankRequests,loginRequiredBeforeQuoteTerminatesSessionWithoutQuotingOrSending

- A failed unresolved-result history shortcut cannot restore the pre-operation cache after leaving and reentering; another fresh read is required while the money guard remains: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:unknownHistoryShortcutFailureCannotRestorePreOperationCache

- Passive funding masks stay bounded, a card recipient hidden by another transfer tab is absent and cannot reach preflight, and All restores its safe mask and exact bank identity without submission: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:passiveSourceAndFilteredCardRecipientSummariesNeverExposeUnboundedBankMasks
- Switching transfer categories shows an empty destination without a passive summary or hidden-recipient quote, preserves funding/amount, and restores the last choice on its category or All; selecting a new recipient replaces the remembered choice and review Back retains it: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:destinationTabsShowEmptyChoiceAndRestoreTheLastRecipientInItsOwnTabOrAll
- Fixed account-entry funding uses compact type/masked digits and separate currency/available funds in all seven languages at normal and enlarged font size without quoting or sending money: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:accountEntryUsesCompactFundingLabelAcrossLanguagesAndTextSizesWithoutWriting

- Entering Unknown invalidates pre-operation history before checked acknowledgment; subsequent cleared-guard Back and another-account round trip still require a fresh history read without repeating money: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:acknowledgedUnknownTransferCannotReusePreOperationHistory

- Failed reconciliation/resolve removal after preference memory changes restores the original opaque marker, blocks a new begin in current/recreated guards and preserves an independent scope under the finite healthy-restoration-write fixture: app/src/androidTest/java/com/santacruz/modern/ExportAndGuardTest.kt:failedReconciliationRemovalKeepsOpaqueMarkerAfterPreferenceMemoryChanges,failedResolvedRemovalKeepsOpaqueMarkerAfterPreferenceMemoryChanges
- The explicit Other banks filter seeds only the add-form default; cancellation retains filter/draft with no validation, quote or write: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:addBeneficiaryDefaultsToExplicitOtherBankFilterWithoutWritingAndRetainsDraftOnCancel
- A quote missing required costs shows missing charges and keeps Send disabled without a bank challenge, guarded submission or money request: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:missingRequiredQuotedCostsShowMissingChargesAndDisableSendWithoutChallengeOrSubmission

- PDF receipts preserve long evidence and precise tax, share the saved bytes, cancel without writing, retain the chosen snapshot and reject expired/failed exports: app/src/androidTest/java/com/santacruz/modern/ReceiptPdfTest.kt:localizedPdfKeepsOriginalBankTextAndOutcomeWarningInAllSevenLanguages,longBankFieldsPaginateWithoutLosingFinalMemoOrPreciseTax,saveAndShareUseTheSamePdfAttachmentAndCancelWritesNothing,pendingSaveKeepsOriginalSnapshotWhenDisplayLanguageChanges,sessionClosureRejectsLatePickerResultAndDeletesNewDestination,providerFailureRemovesPartialCopyAndReportsOnlyLocalFailure
- Receipt preview and save/share controls fit all seven languages at normal and enlarged text size: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:receiptPdfFitsEveryLanguageAtNormalAndLargeText

- Print opens Android print preview, returns after cancellation, writes the displayed bytes and rejects canceled/expired writes: app/src/androidTest/java/com/santacruz/modern/ReceiptPdfTest.kt:printButtonOpensAndroidPrintPreviewAndCancellationKeepsReceipt,printingWritesTheDisplayedPdfAndRejectsCancellationAndExpiredSession

- A selected Home payer missing from current bank choices blocks quoting and cannot substitute funding: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:homeTransferWithUnavailablePayerCannotQuoteOrSubstituteFunding

## Test Generation Notes

Use fake request logs to prove ordering and zero writes before confirmation. Cover
empty catalogues, identical suffixes, stale quotes, network changes, exact available
balance, negative fees, multi-currency quotes and logout at each suspension point.
Owner-account execution and settlement require separate validation.