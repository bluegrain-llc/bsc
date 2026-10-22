# Translating the Android interface

Review each translation in its UI context, including the action it performs, the
state it describes, its neighbouring labels and its formatted arguments. A
resource key is an identifier, not a reliable English specification: several
legacy keys contain misleading words such as `motion`, `bank_statement`,
`shares`, `exchange` or `expires`.

## Catalogue and source of meaning

Spanish for the Dominican Republic is the source and fallback language in
`app/src/main/res/values/`. English, German, French, Russian, Ukrainian and
Portuguese live in `values-en`, `values-de`, `values-fr`, `values-ru`, `values-uk`
and `values-pt`. Each directory contains:

- `strings.xml`: interface copy, validation, status messages and app terms.
- `language.xml`: language controls and the app's document-type labels.
- `demo.xml`: presentation of fictional account/service/transaction text.
- `flows.xml`: concise navigation, operation-review and token-status copy.
- `plurals.xml`: quantity-dependent labels and related status text.

All languages ship offline. Follow the existing locale selection and formatting
in `i18n/AppLanguage.kt` and `i18n/UiText.kt`. Resolve `ResourceText` and nested
arguments at display time through `localized`/`resolve`; do not replace them with
strings captured before a language change.

Every string and plural resource has an adjacent English XML comment. Spanish
is authoritative for the shared context comment; mirror that comment in all
translations. `Source: File.kt:line` identifies a call site under
`app/src/main/java/com/santacruz/modern/`. Search the resource key to find every
use, including callbacks and shared components. These references are navigation
aids, not substitutes for reading the current implementation. Some retained
resources have no current use; their comments say so.

## Required context comments

Place the comment immediately before its `<string>` or `<plurals>` element.
One comment covers the quantity forms of a plural resource. Include:

1. **Context:** screen, flow, demo/live mode and relevant state or trigger.
2. **Display:** button, field label, heading, banner, dialog body, status,
   accessibility description, exported text or non-visible search metadata.
   Explain the action or interpretation and any meaningful length constraint.
3. **Source:** current file/line references, including shared uses. State
   explicitly when a resource is unused or only referenced by the manifest.
4. **Args:** each numbered placeholder's type, meaning and origin. Explain
   whether it is already formatted, optional, user/bank text, or another
   translated resource. Note whitespace, grammatical dependencies and examples
   where needed.

For example, the existing `msg_expires` resource receives the last four card
digits and `dueDate` from the demo home card. Its comment must explain that this
is a **payment due date**, despite the legacy key suggesting card expiration.
The translated subtitle must preserve that meaning.

Do not copy a generic “button text” comment onto an unrelated string. Trace the
handler: “Validate recipient” only looks up details; saving, authorizing and
sending money are separate steps. If a shared resource develops incompatible
contexts, split it into separately documented resources in every language.
Update comments when UI usage changes, even when the displayed words do not.

## Voice and terminology

Use natural, concise banking language. Spanish uses familiar singular address;
English uses direct “you”; German uses **Sie/Ihr** consistently; French uses
**vous**; Russian and Ukrainian use polite plural address with concise
infinitive action labels. Portuguese follows the existing Brazilian vocabulary
(`usuário`, `salvar`, `celular` where needed); do not mix Portuguese regional
styles within a screen.

Buttons describe an action, headings name a step, progress text describes work
in progress, and results state only what has been established. Avoid translating
“Refresh” as a noun, login sessions as meetings, or a card-setting change as
replacement of the physical card. Keep button labels short, but never remove
essential consequences merely to make them fit.

| Meaning | es | en | de | fr | ru | uk | pt |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Recorded account activity | movimientos | transactions | Buchungen | opérations | операции | операції | transações |
| Money transfer | transferencia | transfer | Überweisung | virement | перевод | переказ | transferência |
| Saved recipient | beneficiario | beneficiary | Begünstigter | bénéficiaire | получатель | одержувач | beneficiário |
| Payment memo | concepto | memo | Verwendungszweck | motif | назначение платежа | призначення платежу | descrição |
| Fee | comisión | fee | Gebühr | frais / commission | комиссия | комісія | tarifa |
| Account statement | estado de cuenta | statement | Kontoauszug | relevé de compte | выписка | виписка | extrato |

Use these as meanings, not word-for-word substitution rules. Inflect them as
needed in complete sentences. Bank response **status** is not a statement;
incoming funds include deposits, not only income; a **quote** is a calculation
of amounts, fees and exchange rates before submission. Card-control scopes
come from the bank: do not infer “physical stores only” or “online only” from an
internal control identifier.

“Remember login” covers both username and password, protected by biometrics.
Current SMS guidance describes optional Android User Consent for one message. Approval may submit once for a current SMS-only login or Token BSC enrollment/confirmation step. Combined security questions, unlinking, transfers, payments and other changes retain explicit verification. Keyboard autofill only fills. Preserve Android’s per-message approval, manual fallback and device/Play services limitations; never imply inbox access or permanent message approval. Remembered login does not establish bank approval.

## Complete messages, placeholders and plurals

- Preserve numbered placeholders (`%1$s`, `%2$s`, `%1$d`), including their
  types and occurrences. Reorder them for the target language. Use `%%` for a
  literal percent sign in a formatted string. The checker currently accepts
  numbered `s`, `d` and `f`; extend it deliberately if another format is needed.
- Review the **rendered combination** when arguments are translated words.
  Card-control explanations combine an action and a usage phrase: German puts
  the usage before the infinitive. A transfer/payment selector cannot assume
  both operation names have the same gender or grammatical case.
- Never inflect an arbitrary bank label or user name by concatenating a suffix.
  Use a standalone label after a colon or in quotation marks when necessary.
  Prefer complete alternative messages for new grammatical variants.
- The optional currency phrase in live amount help must work both with a
  currency and with an empty argument. The caller supplies its leading space;
  the currency fragment itself must not contain extra boundary spaces.
- Keep `\n` paragraph/line breaks intentional. Android strips unquoted leading
  and trailing spaces: wrap the entire value in Android double-quote delimiters
  when a receipt prefix or count suffix must retain a space. For example,
  `<string name="of_total">" of %1$d"</string>`. The quote delimiters are not UI
  punctuation. Escape XML `&` and `<`, and Android straight apostrophes as
  `\'` when not inside a quoted value.
- Use Android plural resources. Retain `one/other` for English and German;
  `one/many/other` for Spanish, French and Portuguese; and
  `one/few/many/other` for Russian and Ukrainian. Check counts 0, 1, 2, 5, 21,
  22, 25 and 101. Read count-plus-total combinations together.
- Display money and dates with the existing formatters and explicit currencies.
  Do not translate ISO currency codes, recalculate amounts, combine currencies
  or alter wire/CSV formats. Amount entry accepts a dot or comma decimal
  separator, no thousands separators, and at most two fractional digits.

## Preserve data and operation meaning

Translate app-owned copy, including accessibility descriptions and sharing
titles. Keep bank-supplied names, FAQ answers, contracts, descriptions, unknown
control labels and user-entered text as received. The fixed document catalogue
has translated display labels, but identifiers such as `CEDULA` stay unchanged.
Do not substitute a different country's document or eligibility rules.

Keep Banco Santa Cruz, Banco Múltiple Santa Cruz, BSC en Línea, BSC Token,
protocol/error identifiers, references, support contacts and numeric limits
intact. Demo fixture descriptions are translated only by `demoText`; stored
records and CSV exports remain stable. Do not apply that mapping to live text.

Preserve the distinction between requested, pending, rejected, confirmed and
unknown outcomes. A received reference does not necessarily prove success.
Checking an uncertain result permits a new operation; it neither repeats nor
cancels the old one. Keep the demo/no-real-money notices in shared receipts.

App terms may receive language corrections, but translators must preserve the
substance, qualifications, consent behaviour, retention periods, version date
and non-waivable rights. A policy change requires a separate review of the
terms version and acceptance flow. This language review is not independent
legal or native-speaker certification.

## Review and validation workflow

1. Read the context comment and every call site. Inspect adjacent labels,
   callbacks, field constraints, dialogs, shared text and accessibility uses.
2. Correct the source meaning if needed, then update all seven catalogues and
   their comments together. Read the full rendered sentence with realistic
   fictional arguments, both empty and populated optional values, and plural
   counts. Check terminology across screens, not just within one XML file.
3. Run `python3 scripts/check-translations.py`. It checks catalogue parity,
   context coverage and consistency, `Source:` file/line guidance (or explicitly
   unused status), documented numbered arguments, placeholder
   parity, plural categories, locale declarations, boundary spaces and known
   extraction artifacts. It cannot judge grammar or UI fit.
4. Compile Android resources and run local tests:

   ```sh
   ./gradlew --console=plain :app:assembleDebug :app:testDebugUnitTest
   ```

5. Run the language integration suite against an **explicit emulator serial**.
   Never allow a connected personal banking device to be selected implicitly:

   ```sh
   ./scripts/start-emulator.sh
   # In another terminal, after the emulator has booted:
   ANDROID_SERIAL=emulator-5554 ./gradlew --console=plain \
     :app:connectedDebugAndroidTest \
     -Pandroid.testInstrumentationRunnerArguments.class=com.santacruz.modern.LanguageIntegrationTest
   ```

6. Inspect screens in all seven languages at normal and 150% text size. Cover
   login, notice/terms, SMS permission and verification, pickers, account and
   card history, beneficiary lookup/review, payment/transfer review, uncertain
   results, and shared receipts. Check wrapping, scrolling, ellipsis, button
   reachability, account/currency visibility and TalkBack labels. Use fictional
   fixtures and fake transports, never real transfers. Existing integration
   coverage is a starting point, not proof that every screen fits.
7. Report checks actually performed, languages/screens inspected, any failures
   and any remaining review limits. A passing XML check or screenshot capture
   does not certify linguistic correctness. Seek native-speaker review for
   ambiguous wording and independent review for changes to legal meaning.

`LanguageIntegrationTest` exercises language switching and state retention with
fake banking requests, large-font screens and terms, localized formatting,
compiled receipt whitespace, nested arguments and plural/count combinations.
Its screenshots are written to the test app's external-files `language-qa`
directory on the emulator for visual inspection.
