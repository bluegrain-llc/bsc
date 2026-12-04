# 1.12.22

- Refresh the card transactions currently displayed, keeping their selected currency.
- Keep the loaded balance and entered amount when choosing the same card or service
  payment destination again.
- Remove obsolete code-delivery lookup feedback after successful login.
- Count completed statement PDFs and remove them from the selection even when a
  batch is canceled while returning from the file write.
- Preserve existing website media and metadata when an export is interrupted
  during backup creation.
- Allow an empty failed release reservation to be reconciled when its trusted
  preparation job failed, retaining source, repository and attempt checks.

This update preserves saved access, token enrollment, language, settings and
operation-outcome protections. It does not claim new live-bank verification.
