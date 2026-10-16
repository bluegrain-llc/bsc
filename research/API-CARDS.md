# Account-linked cards

The retained original APK and its local deobfuscated JavaScript establish the shipped request contracts below. Static evidence does not establish current eligibility or authenticated response shapes for the owner's cards. All implementation tests use fictitious records and fake transports.

## Reads and identity

All paths below are relative to `BankProtocol.API`; calls use the existing authenticated signing/TLS transport.

| Read | Contract | Original source |
| --- | --- | --- |
| Account products | GET `summary/summary/accounts`; retain `accountNumber`, `accountType`, identifiers, currencies and functions without changing persisted `Account` | JS 199600–199609 |
| Card operation catalogue | POST `cab/creditcardsforactivateblock`, no body; object containing `CreditCards` with `id`, `number`, `currency`, status and operation metadata | JS 101373–101436, 198298–198304 |
| Visa control catalogue | GET `cab/getVisaCreditCards`; `AccountId`, `MaskedNumber`, `BrandName` | JS 120700–120706; `activationAndBloquing/views/request.html` |
| Discovered wallet card metadata | GET `digitalWallet/getCardListNonUI`; `Code`/`Data` array with `cardId`, `accountId`, `maskedNumber`, `plasticType`, `brandName`, status | JS 192913–192920, 193010–193036, 193216–193240 |
| Card product balances | GET `summary/summary/account/detail/{profileId}`; `Summary` fields | JS 181918–181931, 199616–199622 |
| Card payment eligibility | Existing GET `payee/getCreditCardPayees`; exact bank destination number or explicit card identity, credit-card type, and currency | JS 199138–199145; `LivePayments.kt` recipient contract |
| Card history | Existing GET `account/getRecentTransactions`, only after an explicit history/currency tap for a confirmed credit-card product | `API.md`, `MobileBankClient.transactions()` |
| Usage settings | GET `cab/getGlobalControlByCard?accountId={AccountId}` | JS 120707–120713, 120963–120978 |

Catalogue reads run once per session, independent of the number of previews. An explicit card retry refreshes them. In 1.5.1, optional card reads run in the background. Failed sources produce no visible loading/error/retry UI; only successful records with masked details are displayed. Account information stays usable, and an explicit account refresh also refreshes card reads. Product-only summaries do not create card previews. No wallet registration, card reveal, CVV or wallet enrollment endpoint is invoked.

`LiveAccountProduct` and `LiveCard` are memory-only. Card IDs have separate namespaces for each catalogue. Exact `cardId` values identify wallet/summary cards; catalogue-local `id` and Visa `AccountId` remain distinct until a bank bridge proves equivalence. Different masked numbers, currencies or labels never establish relationships. Product summaries supply a representation when no discovered credit plastic is bank-linked to that product; this is not a claim that all plastics in different catalogues are distinct physical cards. The owner must validate any unresolved catalogue overlap read-only.

Wallet `accountId` matches a bank-returned account ID (`accountId`/`Id`), and a credit-product representation retains its own profile identity. A confirmed match projects that product's profile ID into card payment matching. Unmatched cards stay in “Otras tarjetas.” No credit card is attached to a deposit account through currency, name or masked digits. Account persistence and `accounts(): List<Account>` stay compatible.

Credit-product summaries and card balances keep DOP/USD separately. Credit available is labeled as credit, and credit-product details do not offer deposit transfer or account QR actions. The card payment shortcut filters destinations to the selected card and funding options to bank-identified deposit types; ambiguous matches require explicit selection. Reloading payment options clears selection indices and fetches fresh balances.

## Verified native usage-control contract

POST `cab/changeCreditCardControl` sends `{Creditcards: [originalVisaCardWithActions]}` (lowercase `c` in the middle), retaining the actual selected card and action records. `Actions` contains the original scalar control with the explicitly reviewed `ShouldDeclineAll` value. Evidence: JS 120817–120856. Known scalar controls cover overall usage suspension, ATM withdrawals, recurring payments, foreign transactions, commerce and contactless payments. Bank `HasSubFunctions`/current settings and the global suspension gate restrict eligibility. Nested control forms and unknown control names use the official channel.

The UI shows the bank's control description, old/new settings and the consequence corresponding to the shipped `CONFIRM_VALUES` (JS 121193–121237), then requires an explicit confirmation. Overall usage suspension is kept separate from issuance activation and loss/theft reporting.

The shared original challenge interceptor replays the original body with opaque `Data` as `challenge`, preserving `__answerChallengeId` and `__answerChallengeIdExt` (JS 108858–108868, 109270–109297, 109578–109607). Supported scalar/combined answers require explicit owner submission. Unknown challenge mechanisms and card contracts hand off; no unknown contract is accepted and no OTP-delivery motive is invented.

Only a bank acknowledgment followed by a fresh read of the same control with the requested setting produces confirmation. A timeout, cancellation after submission, malformed response, session closure, failed read-back or mismatched setting retains a durable opaque marker in `cards`. There are no automatic write retries. Fresh status plus explicit owner reconciliation clears only this scope; money and beneficiary markers are independent. Clearing the session invalidates pending memory responses and retains uncertainty protection.

## Official-channel services

The original contains POST catalogues `cab/creditcardsforloststolen` and `cab/creditcardsfortravel`, writes `processactivateblock`, `processloststolen`, `processtravelreport`, and separate nested Visa control reads. Evidence: JS 101389–101416, 152653–152697, 190169–190231, 198298–198339. Existence does not prove a complete native eligibility/consequence/authorization protocol for each card.

The current native implementation adds dedicated CAB operation screens. See the
[implementation audit](IMPLEMENTATION-GAPS.md) for exact source ranges. Each screen
loads its own bank catalogue and requires explicit selection. Status changes send
only the original id/number/currency, bank use value and permitted ACTIVATE/BLOCK
operation, then verify the same use via a fresh catalogue. Loss/theft use their
separate reason values; travel preserves country identifiers and yyyy/MM/dd dates.
Reports state bank acknowledgment only. Unknown outcomes retain the cards guard.

Nested Visa controls allow only getTransactionControlByCard and preserve original
child fields plus PreviousShouldDeclineAll. All changed controls require verified
read-back. Known SEC-0003 contracts use GetContract and RecordSignedContract before
replaying the original operation. Unknown routes/challenges, unsupported debit
contracts and missing product identities retain official-channel fallbacks.
Separate issuance activation, full number/CVV reveal and wallet enrollment are not
inferred from the classic usage toggles.

## Owner validation

Install using `adb install -r`; retain the previous signed APK. On the owner's phone, use their normal biometric/login approval and inspect card counts, masked details, bank relationships, status and separate currencies. Do not pay, suspend usage, activate, submit a report or send a travel notice during validation. No owner credentials, tokens or raw authenticated bank data belong in test artifacts.
