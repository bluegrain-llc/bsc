# Live same-bank and other-bank beneficiaries

This contract was recovered from the downloaded `dom.com.santacruz` 2.0.11 APK. Source references below identify `research/apk/analysis/SIIMobileApp.deobfuscated.js` as **JS**, and `research/apk/extracted/assets/www/app/` as **views**. The code and fixtures use the signed, trusted private-session `MobileBankClient.businessRequest` adapter. No personal beneficiary listing, identity query, registration, deletion, code delivery, or contract signing was performed through investigation tools.

Authenticated response shapes remain unverified with an actual account. Static resource declarations and their consumers establish the implemented fields and workflow; passing mocked tests does not establish backend compatibility or a successful registration.

## Management reads and catalogs

All relative paths below use `/wsapp/api/v1/`.

| Workflow | Method and path | Shape consumed by the packaged app | Primary evidence |
|---|---|---|---|
| Same-bank list | `GET payee/getBankPayeesList?category=BANK` | Array of raw recipient objects | JS 123806–123823, 199253–199259; base list assignment 101208–101221 |
| Other-bank list | `GET payee/getInterbankingPayees/list` | Array of raw recipient objects | JS 121891–121903, 199178–199183 |
| Same-bank account metadata | `GET payee/getCompanyServices?groupName=BANK` | Object with `CompaniesServices` array | JS 100477–100486, 199338–199344 |
| Other-bank banks | `GET payments/getBankList?bankType=ALL` | Array; dedicated form selects `bankID`, displays `label`, copies `bic` | JS 121345–121355, 121375–121389, 199484–199489; `module/addInterbankingBeneficiary/add.html:16` |
| Other-bank account types | `GET payments/getAccountTypeListTransfers` | Array; `shortName`, `name`, numeric `ID` | JS 121357–121373, 121393–121396, 199477–199482 |
| Currency catalog | `GET payments/getCurrencyList` | Array; `shortName`, `label` | JS 121448–121454, 199456–199461 |

List rows remain opaque. Their consumers reference `number`, `payeeType`, `customerName`, `alias`, `maskedNumber`, `currency`, `type`, `typeShortName`, `status`, `bankName`, and `swiftCode`. The edit/delete workflow receives the entire original row, rather than reconstructing a recipient from its display name. Evidence: JS 101208–101221; `module/beneficiaryFromBank/fromBank.html:33–54`; `module/addInterbankingBeneficiary/fromInterbanking.html:118–138`.

Identification choices come from the **bundled constants**, not from a sampled server catalog: `RNC` (9 digits), `CEDULA`/`CEDULA_EXT` (11 digits), `PASAPORTE`/`PASAPORTE_EXT` (6–15 alphanumeric). Exact object fields include `value`, `label`, `minLength`, `maxLength`, and `pattern` (JS 103967–104017). The dedicated controller contains an unused `getIdentificationTypeListByPurpose` helper; its presence does not prove that this add screen performs that lookup.

## Same-bank validation and review

The active same-bank form asks for an intended account number and exposes an explicit validation action. It initially hides the bank-returned customer name and account metadata. Name is read-only after validation; alias/comment and optional notification email remain owner inputs. Evidence: `module/beneficiaryFromBank/add/addBankBeneficiary.html:7`, `:18–21`, `:75–95`, `:148`; JS 100768–100832.

The actual action is `validatePayeeWithVeil`, which posts **`payee/validatePayee`**. It differs from the similarly named `validatePayee`/`validatePayeeMobile` resource aliases, which post `payee/validatePayeeMobile` (JS 199267–199286).

The initial request is:

```json
{
  "PayeesInfo": {
    "payeeType": "BANK",
    "companyID": 0,
    "contractNumber": "<owner-entered intended account>",
    "currency": "null"
  }
}
```

The last value is the literal string `"null"`: the shipped generic builder calls `String(fields.PayeesInfo.currency)` while its initial value is `null`. This quirk is source-derived, not an inferred currency or JSON-null value. Evidence: initialization JS 100192–100199; builder 100567–100580; validation wrapper 100776–100791.

Validation consumes nested `PayeesInfo.customerName`, `identificationNumber`, `identificationType`, `type`, `typeName`, `currency`, and optional `Currencies`. Card `companyID` is copied from this bank response. Each card currency is mapped from `{currency,currencyLabel}` to `{shortName,label}`. Evidence: JS 100794–100832. The original account number remains the owner-entered number; validation does not silently choose another account.

For a non-card account, final confirmation posts `payee/addPayee`:

```json
{
  "PayeesInfo": {
    "payeeType": "BANK",
    "bankID": 0,
    "companyID": 0,
    "type": "<bank-validated type>",
    "typeName": "<bank-validated type name>",
    "SearchInfo": "undefined",
    "contractNumber": "<reviewed account>",
    "currency": "<bank-validated currency>",
    "identificationType": "<bank-validated value>",
    "identificationNumber": "<bank-validated value>",
    "customerName": "<bank-validated name>",
    "alias": "<owner alias or validated name>",
    "sendNotification": 0,
    "notificationInfo": "",
    "comment": ""
  },
  "payeeAddress": {
    "country": "", "city": "", "state": "", "zipCode": "",
    "phoneNumber": "", "swiftCode": "", "nationality": "", "address": ""
  }
}
```

`sendNotification` is numeric `0`/`1`, not a JSON boolean. `SearchInfo="undefined"` is another shipped generic-builder `String(undefined)` artifact; the card batch builder excludes that field. Non-card `bankID=0` and `companyID=0` follow initialized form fields and numeric conversion. Evidence: JS 100547–100607, 100642–100662.

Validated `type="CREDITCARD"` uses a selected-currency batch with `PayeesInfoList` and capitalized `PayeeAddress`. Selection changes only the local review payload and invalidates the preceding review ID. No new account lookup or registration occurs on a currency checkbox change. The bank's card-specific `Currencies` restrict choices when provided; otherwise the actual fetched catalog remains the original client source. Evidence: JS 101071–101195; active checkbox view `module/beneficiaryFromBank/add/addBankBeneficiary.html:53–72`.

## Dedicated other-bank flow

The active dedicated interbank form uses the bank/account/currency catalogs above. For type `CC`, multiple currencies can be checked and EUR is excluded by the shipped form; other account types select one currency. Evidence: JS 121456–121466, 121579–121588; `module/addInterbankingBeneficiary/add.html:37–86`.

This form does **not** invoke the same-bank account-validation action. A similarly named helper at JS 121600–121607 calls unresolved functions and is not used by the active form. Its existence is not evidence for cross-bank account discovery or for validating an interbank account through `payeeType="BANK"`.

For CEDULA/CEDULA_EXT, the intended recipient's document is explicitly checked through:

```text
POST payee/validateDocumentNumber
{ "documentType": "<selected type>", "documentNumber": "<intended document>" }
```

`Data.FullName`, when returned, supplies the reviewed name, including the endpoint's message-only wrapper `{Message,Data}` without generic `Code`/`Success` fields. Missing/blank name permits the owner's manual name input; the client does not invent one. Passport/RNC choices use the packaged format rules and manual name without a bank identity query. Evidence: JS 121609–121654, 100927–100949. The older generic controller's substring check could match `"invalido"` as `"valido"` (100927–100934); this implementation preserves explicit flags and clear invalid-document messages instead of treating that substring as positive evidence.

Continue creates a local review. Only final confirmation posts **`payee/addPayees`**:

```json
{
  "PayeesInfoList": [{
    "payeeType": "INTERBANKING",
    "bankID": "<numeric selected bank.bankID>",
    "companyID": "<numeric selected accountType.ID>",
    "type": "<selected accountType.shortName>",
    "typeName": "",
    "contractNumber": "<reviewed intended account>",
    "currency": "<selected currency.shortName>",
    "identificationType": "<selected document type>",
    "identificationNumber": "<intended document>",
    "customerName": "<reviewed bank-returned or owner-provided name>",
    "alias": "<owner alias or reviewed name>",
    "sendNotification": 0,
    "notificationInfo": "",
    "comment": ""
  }],
  "PayeeAddress": {
    "country": "", "city": "", "state": "", "zipCode": "",
    "phoneNumber": "", "swiftCode": "<selected bank.bic>",
    "nationality": "", "address": ""
  }
}
```

The quoted angle-bracket examples denote source types; actual `bankID`/`companyID` are JSON numbers. The list has one entry per selected currency. `typeName` stays empty in this dedicated controller. BIC is supplied from the selected bank immediately before submission; an absent BIC is omitted rather than fabricated. Evidence: JS 121398–121445, 121468–121534. An older generic interbank flow instead uses single `addPayee` and bank lookup `ID`; it is not conflated with this active dedicated flow.

## Add acknowledgments and delete

Batch add responses are positional arrays. Each row's `errorCode="0000"` means that row was acknowledged; the client copies `errorDescription`, `requestNumber`, and `payeeId`. Other error codes remain individual errors, so mixed results must remain partial. No absent request number or ID is generated locally. Evidence: JS 121501–121523, 101137–101153. The implementation retains the raw response and refreshes lists to establish actual visible recipient state.

The single-add callback consumes no response fields, and the delete callback likewise ignores its response body. A successful signed/validated response is preserved as an acknowledgment; it is not turned into an invented beneficiary receipt or synthesized list entry. Evidence: JS 100652–100666, 121786–121788, 123774–123778.

Delete first shows an explicit confirmation and posts:

```json
{ "payeeID": "<original listed row.number>", "payeeType": "<original row.payeeType>" }
```

Both values retain their actual bank JSON types. The delete target comes from a freshly fetched original row, **not** from display text, masked account number, or batch-add `payeeId`. Evidence: JS 121780–121801, 123767–123795.

## Challenges, writes, and uncertain outcomes

All calls retain HMAC, trusted private-session and bank challenge gates. `SEC-0001`/`SEC-0002` preserve the opaque `Data` object and replay the **same method, route and reviewed body** only after an owner answer. Single-code/scalar-question challenges fill both answer fields. The combined template has distinct question/OTP roles (`__answerChallengeId` and `__answerChallengeIdExt`); the implementation retains distinct inputs and the packaged numeric input's 1–6-digit bound, without imposing an unproven six-digit minimum. Primary evidence: JS 109267–109301, 109575–109601; `commons/modals/CHALLENGE-QUESTIONS-PLUS-TOKEN.html:14–18`.

Allowed code-delivery options are read from `customer/GetCustomerAllowedMedias`; `device/askToken` is called only by an explicit send action. It updates actual returned challenge IDs and preserves the other fields; an omitted external ID removes a stale one. Nonempty/missing `ContactInfos` requires the unimplemented contact-selector contract and stays disabled. Existing hardware/app `TOKEN` does not request delivery. Questions and SII-TOTP do not ask for delivery. Evidence: JS 109214–109215, 109312–109356.

The motive is the actual private-state suffix, without `priv.`:

| Action | Motive |
|---|---|
| Same-bank add/validation | `ADD_BANK_BENEFICIARY` |
| Other-bank add/document validation | `ADD_INTERBANKING_BENEFICIARY` |
| Same-bank delete from edit | `EDIT_BENEFICIARY` |
| Other-bank delete from edit | `EDIT_EXTERNAL_BENEFICIARY` |

Evidence: JS 123829–123848, 121822, 121855; suffix helper 201535–201536. Private beneficiary motives never substitute login's `NEW_DEVICE` motive.

`SEC-0003` requires actual `digitalWallet/GetContract` terms, explicit acceptance, successful `digitalWallet/RecordSignedContract`, then replay with the original opaque contract `Data`. The original continuation on a contract-record error is not reproduced. Evidence: JS 109436–109531, 192927–192949.

Each add/delete attempt and challenge replay persists only an opaque UUID marker before sending. Recipient data, passwords, signatures and tokens are never persisted by this service. The UI uses `PersistentSubmissionGuard(scope="beneficiaries")`, independently from the monetary guard. Timeouts, HTTP 5xx, malformed replies, canceled writes and post-send session closure remain **Unknown**; no automatic resend occurs. A list reload does not clear that state. The owner must inspect fresh affected lists and explicitly acknowledge reconciliation; after process recreation, both lists must be refreshed because the marker intentionally contains no recipient/category data.

Implementation: `app/src/main/java/com/santacruz/modern/network/LiveBeneficiaries.kt`. Meaningful fixtures cover route/payload distinctions, true reviewed identity, numeric notification flags, batch errors/partial acknowledgments, exact listed deletion IDs, unknown-write markers/recreation/reconciliation, explicit challenge/code/contract replay, and cancellation. Final Gradle and device verification is owned by the parent workflow.
