# Transfers and Payments

## Summary

Prepare, review and explicitly authorize supported own/saved-recipient transfers,
credit-card payments and registered-service payments using actual bank choices,
balances and quotes. Preserve uncertain outcomes without automatic resubmission.

## Behavior

Supported contexts are own accounts, same-bank recipients, other-bank recipients,
credit cards and services. Server-returned raw payer/payee records remain the
authoritative inputs. Reconstructed or stale selections cannot reach preflight.
Both card and service payments require a fresh balance lookup. Service payments
use its bank-resolved contract, account type and currency with the selected
service's company ID. When a registered biller omits identity fields from its
balance response, only explicit bank-supplied `payeeNumber`/`contractNumber`,
account type and currency from the same selected service may fill missing fields.
The registration ID never substitutes for a contract; returned balance identity
wins, and unresolved contracts still block quoting. Card payments retain the number/type/currency of the
bank-offered card context instead of replacing them with balance metadata.
Reward points are not monetary funding accounts.

Bank-calculated electronic tax may contain fractional minor units. Validate it
as a finite, nonnegative decimal within the existing monetary range and preserve
its exact JSON value through review and explicit submission, without rounding or
inventing a tax. Principal amounts still require exact integer minor units.
Missing required costs, malformed/negative/out-of-range tax and altered principal
amounts continue to block submission.

Each bank-provided payment balance is an amount-choice button showing its label,
exact amount and currency. Tapping one fills the amount field without requesting
a quote or submitting payment. Disabled bank options, nonpositive amounts and
amounts that cannot be represented exactly in minor units remain disabled. The
Pay button requests a quote for review; final confirmation remains separate.

Opening Pay or Transfer from an account fixes that account as the payer and hides
the source picker, including when changing transfer kind or switching between
cards and services. Resolve its complete account number and currency to exactly
one current bank-offered payer; equivalent zero-padded identifiers and currency
aliases do not require selection again. Missing, ambiguous or reward funding
blocks quoting instead of selecting another account. General entry without an
account and card-detail payments retain their funding selection. The review
still shows the exact bank payer before any submission. Demo account actions
also hide the source picker and never replace a missing selected account.

Origin/destination pickers support tapping or typing across names, aliases,
account digits, currency and bank with case/accent-insensitive all-term matching.
Own choices show short type, masked digits, currency and available money respecting
privacy. Recipients show holder, bank when supplied, masked digits and currency.
Identical slash-separated recipient names are displayed once, retaining distinct
names and the original bank record. A small add-beneficiary icon beside the live
transfer destination opens the new-beneficiary form. Returning refreshes bank
choices and retains the entered transfer amount and memo without submitting funds.
Editing clears identity until a result is chosen; pending preselection cannot
overwrite an active search.

Own/same-bank/other-bank contexts preload after accounts load, sharing pending
reads with an opened picker. Preloading/form entry shows no loading modal; opening
a pending picker shows it only while waiting. Failures remain quiet until explicit
retry. Account refresh or exit from beneficiary management invalidates contexts;
logout cancels them. Preload only reads, never validates, sends a code or writes.

Amounts use exact integer hundredths, dot/comma decimals, no thousands separators
and at most two fractional digits. The destination currency remains visible even
with empty input. The optional memo is trimmed; when supplied it has 3–100
characters and no control characters. Preflight must return valid amounts/costs.
A review may still await network selection or charges; submission requires the
commission and electronic tax to be known. Missing fees are not zero.
An omitted, null or empty `networks` field means no network selection is offered;
non-array network metadata remains invalid. A null network field never supplies
missing fees or changes the selected recipient, amount or currency. Malformed
quote diagnostics may identify a fixed schema field or preparation phase, while
keeping the `INVALID_RESPONSE` classification and never exposing bank values.
Cross-currency operations require an actual bank quote and source debit;
the demo rejects them. Choosing a network updates its actual fee and invalidates
earlier review identity.

Review shows the selected source/recipient, amount, currency, costs and consequences.
Only explicit real-money confirmation submits the reviewed envelope. Bank
challenges and contracts resume that exact pending request under
[bank-authorization](bank-authorization.md). Successful results use actual bank
evidence and preserves the bank's reported status/reference; receipt display does
not establish final settlement. Rejection preserves bank code/meaning.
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

## User Flows

### own-transfer-general

| State | Meaning | Layout |
| --- | --- | --- |
| <a id="transfer-general"></a>transfer-general | [General transfer draft](ui/glossary.md#s-transfer-general) | [transfer](ui/layouts.md#transfer) |

| From | Trigger | Element | Outcome | To |
| --- | --- | --- | --- | --- |
| transfer-general | [Open picker](ui/glossary.md#a-picker) | [transfer-source](ui/layouts.md#transfer-source) | [Funding account](ui/glossary.md#c-source) | [transfer-general](#transfer-general) |
| transfer-general | [Search choices](ui/glossary.md#a-search) | [transfer-source](ui/layouts.md#transfer-source) | [Funding account](ui/glossary.md#c-source) | [transfer-general](#transfer-general) |
| transfer-general | [Choose account](ui/glossary.md#a-select) | [transfer-source](ui/layouts.md#transfer-source) | [Funding account](ui/glossary.md#c-source) | [transfer-general](#transfer-general) |
| transfer-general | [Open picker](ui/glossary.md#a-picker) | [transfer-destination](ui/layouts.md#transfer-destination) | [Destination account](ui/glossary.md#c-destination) | [transfer-general](#transfer-general) |
| transfer-general | [Search choices](ui/glossary.md#a-search) | [transfer-destination](ui/layouts.md#transfer-destination) | [Destination account](ui/glossary.md#c-destination) | [transfer-general](#transfer-general) |
| transfer-general | [Choose account](ui/glossary.md#a-select) | [transfer-destination](ui/layouts.md#transfer-destination) | [Destination account](ui/glossary.md#c-destination) | [transfer-general](#transfer-general) |
| transfer-general | [Edit value](ui/glossary.md#a-edit) | [transfer-amount](ui/layouts.md#transfer-amount) | [Principal amount](ui/glossary.md#c-amount) | [transfer-general](#transfer-general) |
| transfer-general | [Edit value](ui/glossary.md#a-edit) | [transfer-memo](ui/layouts.md#transfer-memo) | [Transfer memo](ui/glossary.md#c-memo) | [transfer-general](#transfer-general) |
| transfer-general | [Request quote](ui/glossary.md#a-quote) | [transfer-next](ui/layouts.md#transfer-next) | [Bank quote](ui/glossary.md#c-quote); Draft validation and preflight succeed; bank-returned quote only. Errors remain on draft; authorization resumes preflight, never submission. | [own-transfer-review](#own-transfer-review) |
| transfer-general | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) | [transfer-general](#transfer-general) |
| transfer-general | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [authorize-quote](bank-authorization.md#authorize-quote) |
| transfer-general | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-quote-contract](bank-authorization.md#auth-quote-contract) |
| transfer-general | [Restore unresolved operation](ui/glossary.md#e-restore) | — | [Money uncertainty marker](ui/glossary.md#c-marker); No automatic retry; received evidence remains visible if available. | [transfer-unknown](#transfer-unknown) |
| transfer-general | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| transfer-general | [Back](ui/glossary.md#a-back) | [transfer-back](ui/layouts.md#transfer-back) | [Bank session](ui/glossary.md#c-session); General entry: leave without completed result and restore the account list. | [accounts-list](accounts-and-history.md#accounts-list) |
| transfer-general | [Choose transfer kind](ui/glossary.md#a-kind) | [transfer-kind](ui/layouts.md#transfer-kind) | [Journey boundary](ui/glossary.md#c-boundary) | [transfer-other](#transfer-other) |
| transfer-general | [Add beneficiary](ui/glossary.md#a-beneficiary) | [transfer-add](ui/layouts.md#transfer-add) | [Journey boundary](ui/glossary.md#c-boundary) · [Principal amount](ui/glossary.md#c-amount) · [Transfer memo](ui/glossary.md#c-memo); returning refreshes bank choices and retains amount and memo without submitting funds. | [transfer-beneficiary](#transfer-beneficiary) |
| transfer-general | [Dismiss feedback](ui/glossary.md#a-ack-error) | [transfer-feedback](ui/layouts.md#transfer-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [transfer-general](#transfer-general) |

<!-- ui-diagram:own-transfer-general:start -->
```mermaid
flowchart TD
    n0["General transfer draft"]
    x0["Quote under review"]
    x1["Manual challenge"]
    x2["Bank terms pending"]
    x3["Result unresolved"]
    x4["Signed out"]
    x5["Accounts ready"]
    x6["Other transfers and payments"]
    x7["Beneficiary management"]
    n0 -->|"Open picker"| n0
    n0 -->|"Search choices"| n0
    n0 -->|"Choose account"| n0
    n0 -->|"Open picker"| n0
    n0 -->|"Search choices"| n0
    n0 -->|"Choose account"| n0
    n0 -->|"Edit value"| n0
    n0 -->|"Edit value"| n0
    n0 -->|"Request quote"| x0
    n0 -->|"Request failure"| n0
    n0 -->|"Challenge required"| x1
    n0 -->|"Contract required"| x2
    n0 -->|"Restore unresolved operation"| x3
    n0 -->|"Session ended"| x4
    n0 -->|"Back"| x5
    n0 -->|"Choose transfer kind"| x6
    n0 -->|"Add beneficiary"| x7
    n0 -->|"Dismiss feedback"| n0
```

| Node | Reference |
| --- | --- |
| n0 | [transfer-general](#transfer-general) · [General transfer draft](ui/glossary.md#s-transfer-general) |
| x0 | [own-transfer-review](#own-transfer-review) |
| x1 | [authorize-quote](bank-authorization.md#authorize-quote) |
| x2 | [auth-quote-contract](bank-authorization.md#auth-quote-contract) |
| x3 | [transfer-unknown](#transfer-unknown) |
| x4 | [login-home](session-and-login.md#login-home) |
| x5 | [accounts-list](accounts-and-history.md#accounts-list) |
| x6 | [transfer-other](#transfer-other) |
| x7 | [transfer-beneficiary](#transfer-beneficiary) |
<!-- ui-diagram:own-transfer-general:end -->


### own-transfer

| State | Meaning | Layout |
| --- | --- | --- |
| <a id="transfer-fixed"></a>transfer-fixed | [Account-scoped draft](ui/glossary.md#s-transfer-fixed) | [transfer](ui/layouts.md#transfer) |
| <a id="transfer-other"></a>transfer-other | [Other transfers and payments](ui/glossary.md#s-other-transfer); [Other transfer kinds and payments](transfers-and-payments.md#behavior) | — |
| <a id="transfer-beneficiary"></a>transfer-beneficiary | [Beneficiary management](ui/glossary.md#s-beneficiaries); [Add beneficiary and return](beneficiaries.md#behavior) | — |

| From | Trigger | Element | Outcome | To |
| --- | --- | --- | --- | --- |
| transfer-fixed | [Open picker](ui/glossary.md#a-picker) | [transfer-destination](ui/layouts.md#transfer-destination) | [Destination account](ui/glossary.md#c-destination) | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Search choices](ui/glossary.md#a-search) | [transfer-destination](ui/layouts.md#transfer-destination) | [Destination account](ui/glossary.md#c-destination) | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Choose account](ui/glossary.md#a-select) | [transfer-destination](ui/layouts.md#transfer-destination) | [Destination account](ui/glossary.md#c-destination) | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Edit value](ui/glossary.md#a-edit) | [transfer-amount](ui/layouts.md#transfer-amount) | [Principal amount](ui/glossary.md#c-amount) | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Edit value](ui/glossary.md#a-edit) | [transfer-memo](ui/layouts.md#transfer-memo) | [Transfer memo](ui/glossary.md#c-memo) | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Choose transfer kind](ui/glossary.md#a-kind) | [transfer-kind](ui/layouts.md#transfer-kind) | [Transfer kind](ui/glossary.md#c-kind) | [transfer-other](#transfer-other) |
| transfer-fixed | [Add beneficiary](ui/glossary.md#a-beneficiary) | [transfer-add](ui/layouts.md#transfer-add) | [Journey boundary](ui/glossary.md#c-boundary) · [Principal amount](ui/glossary.md#c-amount) · [Transfer memo](ui/glossary.md#c-memo); returning refreshes bank choices and retains amount and memo without submitting funds. | [transfer-beneficiary](#transfer-beneficiary) |
| transfer-fixed | [Back](ui/glossary.md#a-back) | [transfer-back](ui/layouts.md#transfer-back) | [Bank session](ui/glossary.md#c-session); Account-scoped entry: leave without completed result; retain the selected account and restore its details. | [accounts-detail](accounts-and-history.md#accounts-detail) |
| transfer-fixed | [Request quote](ui/glossary.md#a-quote) | [transfer-next](ui/layouts.md#transfer-next) | [Bank quote](ui/glossary.md#c-quote); Draft validation and preflight succeed; bank-returned quote only. Errors remain on draft; authorization resumes preflight, never submission. | [own-transfer-review](#own-transfer-review) |
| transfer-fixed | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) | [transfer-fixed](#transfer-fixed) |
| transfer-fixed | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [authorize-quote](bank-authorization.md#authorize-quote) |
| transfer-fixed | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-quote-contract](bank-authorization.md#auth-quote-contract) |
| transfer-fixed | [Restore unresolved operation](ui/glossary.md#e-restore) | — | [Money uncertainty marker](ui/glossary.md#c-marker); No automatic retry; received evidence remains visible if available. | [transfer-unknown](#transfer-unknown) |
| transfer-fixed | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| transfer-fixed | [Dismiss feedback](ui/glossary.md#a-ack-error) | [transfer-feedback](ui/layouts.md#transfer-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [transfer-fixed](#transfer-fixed) |

<!-- ui-diagram:own-transfer:start -->
```mermaid
flowchart TD
    n0["Account-scoped draft"]
    n1["Other transfers and payments"]
    n2["Beneficiary management"]
    x0["Account selected"]
    x1["Quote under review"]
    x2["Manual challenge"]
    x3["Bank terms pending"]
    x4["Result unresolved"]
    x5["Signed out"]
    n0 -->|"Open picker"| n0
    n0 -->|"Search choices"| n0
    n0 -->|"Choose account"| n0
    n0 -->|"Edit value"| n0
    n0 -->|"Edit value"| n0
    n0 -->|"Choose transfer kind"| n1
    n0 -->|"Add beneficiary"| n2
    n0 -->|"Back"| x0
    n0 -->|"Request quote"| x1
    n0 -->|"Request failure"| n0
    n0 -->|"Challenge required"| x2
    n0 -->|"Contract required"| x3
    n0 -->|"Restore unresolved operation"| x4
    n0 -->|"Session ended"| x5
    n0 -->|"Dismiss feedback"| n0
```

| Node | Reference |
| --- | --- |
| n0 | [transfer-fixed](#transfer-fixed) · [Account-scoped draft](ui/glossary.md#s-transfer-fixed) |
| n1 | [transfer-other](#transfer-other) · [Other transfers and payments](ui/glossary.md#s-other-transfer); [Other transfer kinds and payments](transfers-and-payments.md#behavior) |
| n2 | [transfer-beneficiary](#transfer-beneficiary) · [Beneficiary management](ui/glossary.md#s-beneficiaries); [Add beneficiary and return](beneficiaries.md#behavior) |
| x0 | [accounts-detail](accounts-and-history.md#accounts-detail) |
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
| <a id="transfer-confirm"></a>transfer-confirm | [Real-money consent pending](ui/glossary.md#s-confirm) | [send-confirm](ui/layouts.md#send-confirm) |

| From | Trigger | Element | Outcome | To |
| --- | --- | --- | --- | --- |
| transfer-review | [Choose bank network](ui/glossary.md#a-network) | [review-network](ui/layouts.md#review-network) | [Bank network](ui/glossary.md#c-network) · [Bank quote](ui/glossary.md#c-quote) | [transfer-review](#transfer-review) |
| transfer-review | [Back](ui/glossary.md#a-back) | [review-back](ui/layouts.md#review-back) | [Bank quote](ui/glossary.md#c-quote); Account-scoped entry: page Back cancels quote/reloads choices and retains the fixed payer. | [own-transfer](#own-transfer) |
| transfer-review | [Review send consent](ui/glossary.md#a-confirm) | [review-confirm](ui/layouts.md#review-confirm) | [Real-money confirmation](ui/glossary.md#c-confirm) | [transfer-confirm](#transfer-confirm) |
| transfer-review | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) | [transfer-review](#transfer-review) |
| transfer-confirm | [Back](ui/glossary.md#a-back) | [send-confirm-cancel](ui/layouts.md#send-confirm-cancel) | [Real-money confirmation](ui/glossary.md#c-confirm) | [transfer-review](#transfer-review) |
| transfer-confirm | [Send reviewed transfer](ui/glossary.md#a-send) | [send-confirm-send](ui/layouts.md#send-confirm-send) | [Money uncertainty marker](ui/glossary.md#c-marker) · [Real-money confirmation](ui/glossary.md#c-confirm); Only definitive actual bank receipt reaches this result; challenge/contract/error/unknown responses follow their separate rows. Guard storage failure sends nothing and returns to the form. | [transfer-result](#transfer-result) |
| transfer-confirm | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [authorize-submit](bank-authorization.md#authorize-submit) |
| transfer-confirm | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-submit-contract](bank-authorization.md#auth-submit-contract) |
| transfer-confirm | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback); account-scoped entry; definitive rejection/storage failure returns to form | [own-transfer](#own-transfer) |
| transfer-confirm | [Outcome unknown](ui/glossary.md#e-unknown) | — | [Money uncertainty marker](ui/glossary.md#c-marker); No automatic retry; received evidence remains visible if available. | [transfer-unknown](#transfer-unknown) |
| transfer-review | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| transfer-confirm | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| transfer-review | [Dismiss feedback](ui/glossary.md#a-ack-error) | [review-feedback](ui/layouts.md#review-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [transfer-review](#transfer-review) |
| transfer-review | [Back](ui/glossary.md#a-back) | [review-system-back](ui/layouts.md#review-system-back) | [Bank session](ui/glossary.md#c-session); Account-scoped entry: leave review without a completed result; retain selected account and restore details, without submitting money. | [accounts-detail](accounts-and-history.md#accounts-detail) |
| transfer-review | [Back](ui/glossary.md#a-back) | [review-system-back](ui/layouts.md#review-system-back) | [Bank session](ui/glossary.md#c-session); General entry: leave review without a completed result and restore account list, without submitting money. | [accounts-list](accounts-and-history.md#accounts-list) |
| transfer-review | [Back](ui/glossary.md#a-back) | [review-back](ui/layouts.md#review-back) | [Bank quote](ui/glossary.md#c-quote); General entry: page back cancels quote/reloads choices and retains fixed/general source mode. | [own-transfer-general](#own-transfer-general) |
| transfer-confirm | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback); general entry; definitive failure sends nothing further | [own-transfer-general](#own-transfer-general) |

<!-- ui-diagram:own-transfer-review:start -->
```mermaid
flowchart TD
    n0["Quote under review"]
    n1["Real-money consent pending"]
    x0["Account-scoped draft"]
    x1["Bank result received"]
    x2["Manual challenge"]
    x3["Bank terms pending"]
    x4["Result unresolved"]
    x5["Signed out"]
    x6["Account selected"]
    x7["Accounts ready"]
    x8["General transfer draft"]
    n0 -->|"Choose bank network"| n0
    n0 -->|"Back"| x0
    n0 -->|"Review send consent"| n1
    n0 -->|"Request failure"| n0
    n1 -->|"Back"| n0
    n1 -->|"Send reviewed transfer"| x1
    n1 -->|"Challenge required"| x2
    n1 -->|"Contract required"| x3
    n1 -->|"Request failure"| x0
    n1 -->|"Outcome unknown"| x4
    n0 -->|"Session ended"| x5
    n1 -->|"Session ended"| x5
    n0 -->|"Dismiss feedback"| n0
    n0 -->|"Back"| x6
    n0 -->|"Back"| x7
    n0 -->|"Back"| x8
    n1 -->|"Request failure"| x8
```

| Node | Reference |
| --- | --- |
| n0 | [transfer-review](#transfer-review) · [Quote under review](ui/glossary.md#s-review) |
| n1 | [transfer-confirm](#transfer-confirm) · [Real-money consent pending](ui/glossary.md#s-confirm) |
| x0 | [own-transfer](#own-transfer) |
| x1 | [transfer-result](#transfer-result) |
| x2 | [authorize-submit](bank-authorization.md#authorize-submit) |
| x3 | [auth-submit-contract](bank-authorization.md#auth-submit-contract) |
| x4 | [transfer-unknown](#transfer-unknown) |
| x5 | [login-home](session-and-login.md#login-home) |
| x6 | [accounts-detail](accounts-and-history.md#accounts-detail) |
| x7 | [accounts-list](accounts-and-history.md#accounts-list) |
| x8 | [own-transfer-general](#own-transfer-general) |
<!-- ui-diagram:own-transfer-review:end -->


### own-transfer-result

| State | Meaning | Layout |
| --- | --- | --- |
| <a id="transfer-result"></a>transfer-result | [Bank result received](ui/glossary.md#s-result) | [result](ui/layouts.md#result) |
| <a id="transfer-unknown"></a>transfer-unknown | [Result unresolved](ui/glossary.md#s-unknown) | [unknown](ui/layouts.md#unknown) |
| <a id="transfer-reconcile"></a>transfer-reconcile | [Owner check pending](ui/glossary.md#s-reconcile) | [reconcile](ui/layouts.md#reconcile) |

| From | Trigger | Element | Outcome | To |
| --- | --- | --- | --- | --- |
| transfer-result | [Outcome unknown](ui/glossary.md#e-unknown) | — | [Money uncertainty marker](ui/glossary.md#c-marker) · [Bank evidence](ui/glossary.md#c-receipt); No automatic retry; received evidence remains visible if available. | [transfer-unknown](#transfer-unknown) |
| transfer-result | [Restore unresolved operation](ui/glossary.md#e-restore) | — | [Money uncertainty marker](ui/glossary.md#c-marker); No automatic retry; received evidence remains visible if available. | [transfer-unknown](#transfer-unknown) |
| transfer-result | [Share bank evidence](ui/glossary.md#a-share) | [result-share](ui/layouts.md#result-share) | [Bank evidence](ui/glossary.md#c-receipt) | [transfer-result](#transfer-result) |
| transfer-result | [Back](ui/glossary.md#a-back) | [result-accounts](ui/layouts.md#result-accounts) | [Bank evidence](ui/glossary.md#c-receipt) · [Invoking context](ui/glossary.md#c-return-context); Completed operation invokes host refresh, clears selected account/history and returns to account list for either entry mode. | [accounts-list](accounts-and-history.md#accounts-list) |
| transfer-result | [Back](ui/glossary.md#a-back) | [result-back](ui/layouts.md#result-back) | [Bank evidence](ui/glossary.md#c-receipt) · [Invoking context](ui/glossary.md#c-return-context); Completed operation invokes host refresh, clears selected account/history and returns to account list for either entry mode. | [accounts-list](accounts-and-history.md#accounts-list) |
| transfer-unknown | [Share bank evidence](ui/glossary.md#a-share) | [unknown-share](ui/layouts.md#unknown-share) | [Money uncertainty marker](ui/glossary.md#c-marker) · [Bank evidence](ui/glossary.md#c-receipt) | [transfer-unknown](#transfer-unknown) |
| transfer-unknown | [Back](ui/glossary.md#a-back) | [unknown-accounts](ui/layouts.md#unknown-accounts) | [Money uncertainty marker](ui/glossary.md#c-marker) · [Account activity](ui/glossary.md#c-history) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: leave unresolved result without replay or clearing the money marker; restore the retained account surface. No history fetch occurs on exit. | [accounts-detail](accounts-and-history.md#accounts-detail) |
| transfer-unknown | [Back](ui/glossary.md#a-back) | [unknown-accounts](ui/layouts.md#unknown-accounts) | [Money uncertainty marker](ui/glossary.md#c-marker) · [Account activity](ui/glossary.md#c-history) · [Invoking context](ui/glossary.md#c-return-context); General entry: leave unresolved result without replay or clearing the money marker; restore the retained account surface. No history fetch occurs on exit. | [accounts-list](accounts-and-history.md#accounts-list) |
| transfer-unknown | [Back](ui/glossary.md#a-back) | [unknown-back](ui/layouts.md#unknown-back) | [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: leave unresolved result without replay or clearing the money marker; restore the retained account surface. No history fetch occurs on exit. | [accounts-detail](accounts-and-history.md#accounts-detail) |
| transfer-unknown | [Back](ui/glossary.md#a-back) | [unknown-back](ui/layouts.md#unknown-back) | [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); General entry: leave unresolved result without replay or clearing the money marker; restore the retained account surface. No history fetch occurs on exit. | [accounts-list](accounts-and-history.md#accounts-list) |
| transfer-unknown | [Open reconciliation](ui/glossary.md#a-ask-reconcile) | [unknown-reconcile](ui/layouts.md#unknown-reconcile) | [Owner reconciliation](ui/glossary.md#c-reconcile) | [transfer-reconcile](#transfer-reconcile) |
| transfer-reconcile | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); parent idle/session closure discards the pending surface and private context, returns to signed-out home with any session notice, and retains any durable money uncertainty without acknowledgment or replay. | [login-home](session-and-login.md#login-home) |
| transfer-reconcile | [Toggle choice](ui/glossary.md#a-toggle) | [reconcile-checked](ui/layouts.md#reconcile-checked) | [Owner reconciliation](ui/glossary.md#c-reconcile) | [transfer-reconcile](#transfer-reconcile) |
| transfer-reconcile | [Acknowledge checked status](ui/glossary.md#a-reconcile) | [reconcile-confirm](ui/layouts.md#reconcile-confirm) | [Owner reconciliation](ui/glossary.md#c-reconcile) · [Money uncertainty marker](ui/glossary.md#c-marker); Requires checked owner confirmation and idle UI; history entry additionally requires loaded history. Clears only money marker, never proves settlement or repeats funds. Account-scoped entry: retain the original fixed payer when rebuilding the cleared form. | [own-transfer](#own-transfer) |
| transfer-reconcile | [Back](ui/glossary.md#a-back) | [reconcile-cancel](ui/layouts.md#reconcile-cancel) | [Money uncertainty marker](ui/glossary.md#c-marker); only while the originating [bank session](ui/glossary.md#c-session) remains current; cancellation retains the marker and underlying context. | [transfer-unknown](#transfer-unknown) |
| transfer-reconcile | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Money uncertainty marker](ui/glossary.md#c-marker) | [transfer-unknown](#transfer-unknown) |
| transfer-unknown | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| transfer-result | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| transfer-result | [Dismiss feedback](ui/glossary.md#a-ack-error) | [result-feedback](ui/layouts.md#result-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [transfer-result](#transfer-result) |
| transfer-unknown | [Dismiss feedback](ui/glossary.md#a-ack-error) | [unknown-feedback](ui/layouts.md#unknown-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [transfer-unknown](#transfer-unknown) |
| transfer-reconcile | [Dismiss feedback](ui/glossary.md#a-ack-error) | [reconcile-feedback](ui/layouts.md#reconcile-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [transfer-reconcile](#transfer-reconcile) |
| transfer-reconcile | [Acknowledge checked status](ui/glossary.md#a-reconcile) | [reconcile-confirm](ui/layouts.md#reconcile-confirm) | [Owner reconciliation](ui/glossary.md#c-reconcile) · [Money uncertainty marker](ui/glossary.md#c-marker); Requires checked owner confirmation and idle UI; history entry additionally requires loaded history. Clears only money marker, never proves settlement or repeats funds. General entry: retain original source-selection mode when rebuilding the cleared form. | [own-transfer-general](#own-transfer-general) |

<!-- ui-diagram:own-transfer-result:start -->
```mermaid
flowchart TD
    n0["Bank result received"]
    n1["Result unresolved"]
    n2["Owner check pending"]
    x0["Accounts ready"]
    x1["Account selected"]
    x2["Signed out"]
    x3["Account-scoped draft"]
    x4["General transfer draft"]
    n0 -->|"Outcome unknown"| n1
    n0 -->|"Restore unresolved operation"| n1
    n0 -->|"Share bank evidence"| n0
    n0 -->|"Back"| x0
    n0 -->|"Back"| x0
    n1 -->|"Share bank evidence"| n1
    n1 -->|"Back"| x1
    n1 -->|"Back"| x0
    n1 -->|"Back"| x1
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
| x0 | [accounts-list](accounts-and-history.md#accounts-list) |
| x1 | [accounts-detail](accounts-and-history.md#accounts-detail) |
| x2 | [login-home](session-and-login.md#login-home) |
| x3 | [own-transfer](#own-transfer) |
| x4 | [own-transfer-general](#own-transfer-general) |
<!-- ui-diagram:own-transfer-result:end -->



## Entry Points

- [LivePayments.kt](../app/src/main/java/com/santacruz/modern/network/LivePayments.kt)
- [SubmissionGuard.kt](../app/src/main/java/com/santacruz/modern/network/SubmissionGuard.kt)
- [LiveTransferOptionsCache.kt](../app/src/main/java/com/santacruz/modern/network/LiveTransferOptionsCache.kt)
- [LiveTransferScreen.kt](../app/src/main/java/com/santacruz/modern/ui/LiveTransferScreen.kt)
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

- Context/balance inputs remain bank-owned and forged selections fail before network: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:loadsExactBankContextsWithoutInventingRecipients,paymentBalanceIsRequiredAndContextRefreshInvalidatesOldBalance,rejectsUnloadedOrReconstructedBankSelectionsBeforeNetworkCalls
- Card and service balance lookups retain their distinct destination contracts: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:cardBalanceQueriesContextIdentifierAndPaymentRetainsContextRecipient,serviceBalanceFlattensOriginalSectionsAndUsesBankResolvedTargetAndCompany,malformedServiceBalanceReportsOnlySchemaFieldAndNeverStartsPayment,registeredServiceUsesExplicitContextContractWhenBalanceOmitsIdentity,balanceContractAliasesTakePriorityOverRegisteredMetadata,resolvedBalanceIdentityWinsOverRegisteredContextMetadata
- Quotes retain exact amounts and require real fees/source FX debit: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:preflightDoesNotRoundLongMaximumThroughDouble,missingFeesRejectQuoteRatherThanDefaultingToZero,crossCurrencyRequiresAndPreservesActualBankExchangeQuote,crossCurrencyQuoteWithoutBankDebitNeverInheritsDestinationAmount
- Null network choices retain bank costs and malformed quote diagnostics contain only fixed fields: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:serviceQuoteAcceptsAbsentNullAndEmptyNetworkChoicesWithoutChangingBankAmounts,nullNetworksNeverSubstituteForUnreportedCosts,malformedQuoteDiagnosticsIdentifyOnlyTheFieldAndNeverStartPayment,quoteShapeDiagnosticsDistinguishResponseRootEnvelopeAndDataWithoutBankValues,invalidPreparationInputsAndTransportShapesHaveSeparateDiagnostics
- Explicit submission preserves review and malformed receipts stay unknown: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:explicitSubmitUsesReviewedEnvelopeAndReturnsActualReceiptAndCode,bankCannotChangeReviewedRecipientNumberOrSameCurrencyPrincipal,malformedFinalReceiptIsUnknownRatherThanFabricatedSuccessOrRetry
- Durable guards prevent retries across recreation/storage failure: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:submitTimeoutLatchesUnknownWithoutRetryUntilExplicitReconciliation,durableGuardRetainsUnknownAcrossServiceRecreation,guardStorageFailurePreventsAnyMonetaryNetworkCall,guardCleanupFailureRetainsAcknowledgedBankReceiptAndBlocksFurtherSubmission
- Canceled quote/submit responses cannot restore review or erase uncertainty: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:cancellationWhileQuoteRequestRunsCannotRestoreReview,cancellationWhileSubmitRunsConservativelyLatchesUnknown
- Picker reads share preloads and session clearing rejects late results: app/src/test/java/com/santacruz/modern/network/LiveTransferOptionsCacheTest.kt:preloadStartsAllTransferKindsAndPickerJoinsPendingRequest,preloadFailureIsQuietAndExplicitRetryCanLoadAgain,clearingCancelsPendingReadsAndCannotRestorePreviousSessionData
- Memo length and control-character boundaries fail before preflight network activity: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:memoBoundariesRejectBeforeAnyPreflightRequestAndPreserveValidText

- Bank electronic-tax precision is preserved without relaxing principal precision or invalid-tax rejection: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:serviceQuoteRetainsFractionalElectronicTaxThroughExplicitSubmission,electronicTaxStillRejectsNegativeMalformedAndOutOfRangeValues,fractionalElectronicTaxNeverRelaxesPrincipalMinorUnitPrecision

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Verify bank choice labels, search and missing-balance handling.

#### Test cases

- Own/recipient summaries preserve masked identity/currency and accent-insensitive search: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:ownAccountShowsShortTypeMaskedDigitsCurrencyAndAvailableMoney,beneficiaryUsesNameBankCurrencyAndMaskedNumberWithAccentInsensitiveSearch,missingOrMalformedBalanceNeverInventsMoney
- Repeated recipient display names collapse without changing bank records or distinct names: app/src/test/java/com/santacruz/modern/ui/AccountPickerTest.kt:repeatedRecipientNameIsCollapsedOnlyForDisplay

- Full account/currency matching never uses a suffix, ambiguous payer or reward funding: app/src/test/java/com/santacruz/modern/ui/AccountSourceTest.kt:matchesFullAccountAndCurrencyInsteadOfFirstPayerOrSuffix,bankFormattingDoesNotRequireReselectingTheAccount,missingAmbiguousOrRewardFundingNeverSelectsAnotherAccount


### android-instrumentation (Compose flows and Android platform integration)

#### Description

Exercise selection identity, review/confirmation, visible currency and independent markers.

#### Test cases

- Account-scoped form entry hides the payer picker, preserves it across transfer/payment kinds and blocks unavailable funding: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:accountEntryKeepsSamePayerAcrossOwnSameBankAndOtherBankTransfers,accountEntryKeepsSamePayerForCardAndServicePayments,unavailableAccountBlocksQuoteAndNeverFallsBackToOtherPayer,generalEntryStillOffersSourceSelection
- Adding a beneficiary opens its form, returns with the transfer amount intact and never submits money: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:addBeneficiaryOpensFormAndReturnsToTransferWithoutSubmittingMoney
- Typing invalidates selected identity and pending preselection cannot overwrite search: app/src/androidTest/java/com/santacruz/modern/AccountPickerScreenTest.kt:typingClearsSelectionAndOnlyChoosingAResultRestoresIt,pendingInitialSelectionCannotOverrideAnActiveSearch
- Destination currency follows transfers and resolved payment targets: app/src/androidTest/java/com/santacruz/modern/AmountCurrencyScreenTest.kt:ownTransferUsesRecipientCurrencyAndUpdatesOnSelection,cardPaymentShowsCardCurrencyInsteadOfFundingCurrency,servicePaymentUsesCurrencyResolvedByBillBalance,emptyAmountKeepsCurrencyVisibleAtLargeFontSize
- Reviewed operations require explicit verification after system SMS autofill: app/src/androidTest/java/com/santacruz/modern/AutomaticOperationCodeTest.kt:transferRetainsExplicitReviewThenFillsSmsAndWaitsForVerify,paymentRetainsExplicitReviewThenFillsSmsAndWaitsForVerify
- Administrative reconciliation and recreation cannot remove money protection: app/src/androidTest/java/com/santacruz/modern/ExportAndGuardTest.kt:moneyMarkerSurvivesIndependentAdministrativeReconciliationAndRecreation
- History reconciliation requires loaded history and explicit checked owner confirmation: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:moneyReconciliationNeedsLoadedHistoryAndFreshCheckedConfirmation,failedHistoryReadCannotEnableMoneyReconciliation

- Payment balance buttons fill exact amounts, preserve the selected payer and never submit on selection: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:cardBalanceButtonsFillExactAmountsWithoutSubmitting,serviceBalanceButtonsFillExactAmountsWithoutSubmitting,unavailableOrInvalidBalanceChoicesStayDisabled,paymentBalanceChoicesFitEveryLanguageAtNormalAndLargeText

- Unknown-result reconciliation requires a fresh checked confirmation, preserves the guard on cancellation/storage failure and returns to the original source-selection mode: missing

## Test Generation Notes

Use fake request logs to prove ordering and zero writes before confirmation. Cover
empty catalogues, identical suffixes, stale quotes, network changes, exact available
balance, negative fees, multi-currency quotes and logout at each suspension point.
Owner-account execution and settlement require separate validation.
