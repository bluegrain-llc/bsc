# Santa Cruz Modern interface patterns

Personal banking should make the next action clear while keeping the account,
recipient, currency and outcome understandable. The linked UI contracts under
`feature-specs/ui/` and feature behavior specs define the flow requirements.

## Visual foundation

Use the existing Compose Material controls and `SantaCruzTheme`: forest primary
`#123B34`, ivory canvas `#F7F7F0`, white content surfaces, teal `#21594B`, lime
`#D8EDB4`, muted text `#5D6962` and subtle borders `#E4E8DE`. Lime communicates
help or setup attention; destructive and failed outcomes use the theme error.
Keep the existing sans-serif typography: 25sp semibold account headings, 20sp
section headings, 16sp semibold subheadings and 14–16sp body text. Use 4dp spacing units,
12–24dp content groups and accessible touch targets of at least 48dp.

## Reusable patterns

- Signed-out home uses three measured regions: compact sage welcome (16dp padding/corners, 20sp headline), centered login/other-account actions and an optional unconfirmed-token setup row, and smaller digital-services/independent-app support. Natural heights and 24dp gaps constrain centering; overflow scrolls. Only primary login uses dark green fill; its setup row is lime with a subtle green border and separate disclosure, and disappears once the local token is confirmed active.
- Authenticated home leads with accounts and their common actions once Token BSC is active. Show setup/recovery only for unconfirmed local state; active signed-out home also hides token prompts. Settings alone shows confirmed status and explicit revocation. Activation and revocation have separate completion headings and Done; generated codes are internal.
  Keep Transfer/Pay before a long account catalogue and a direct history action
  on each card. Secondary actions live in the accessible overflow/settings.
- Display balances with explicit currency. Masked account digits identify a
  display choice; full current bank records establish the actual selection.
- Searchable destinations retain their bank/category identity. A sole eligible
  payer can be selected visibly. Missing or ambiguous retained choices require
  explicit correction, without replacing the source or destination.
- Review gives the recipient, principal, required charges and total debit visual
  priority. Additional quote values use `DetailsToggle`; the source principal
  remains visible when currencies or amounts differ. Final Send and the money
  consequence are explicit on the review.
- Optional fields use `DetailsToggle` with localized expansion state, retain
  input when collapsed and reopen when correction is needed.
- Correctable form/read failures stay near the relevant content with explicit
  retry. Security/session and unknown-write outcomes remain prominent.
- Loading and conditional summaries preserve the requested picker opening and
  any active search. Keep control identity stable while surrounding content changes.
- Both review Back actions return to the populated draft and invalidate its
  old quote. Recipient creation returns through a fresh bank-list match.
- Saved-login entry starts biometrics only after the user's explicit tap.
  Manual access remains a separate editable fallback.

Verify changed flows using fake transports, all seven languages and normal/150%
text sizes. Locale changes, disclosures, selection and navigation never authorize
bank writes; money/contract authorization and uncertain-result guards retain the
feature specs' requirements.
