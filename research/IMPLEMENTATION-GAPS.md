# Exposed-feature implementation audit

Scope agreed with the owner on 2026-10-15: complete features exposed in this app
first. Original-app parity (loans, international/SIP/Express transfers, schedules,
points, wallet enrollment and enterprise functions) is a separate backlog.

This is a source audit, not a claim that all software defects have been found or
that authenticated bank operations have been tested. Follow the implementation
and verification status below; static APK evidence and fake transports cannot
establish current account eligibility.

## Implementation queue

| Order | Exposed gap and evidence | Required completion | Status |
| --- | --- | --- | --- |
| 1 | Activate card / temporary lock-unlock always invoke `CardOfficialAction` in `LiveCardsUi.kt`. | Fresh `creditcardsforactivateblock` eligibility, per-use review, `processactivateblock`, bank challenges and verified read-back. Never equate usage activation with issuance activation. | Implemented; verification below |
| 2 | Report loss / theft always open WhatsApp. | Fresh `creditcardsforloststolen` catalogue, separate LOST/STOLEN confirmation and `processloststolen`; retain uncertain outcomes. | Implemented; verification below |
| 3 | Travel notice always opens the portal. | Bank country/card catalogues, destinations, dates/contact, review, `processtravelreport` and accurate acknowledgment. | Implemented; verification below |
| 4 | Visa controls with `HasSubFunctions` always open the portal. | Allowlisted `getTransactionControlByCard`, explicit child selection/review and verified read-back through the existing card guard. | Implemented; verification below |
| 5 | Card `SEC-0003` contract challenges have no native reading/signing. | Source-established contract fetch, explicit reading/consent/signature and replay of only the pending request. | Implemented; verification below |
| 6 | Login `SEC-0003` contract challenges have no native reading/signing. | Establish pre-auth contract/session behavior before implementing; preserve device and authentication checks. | Implemented; verification below |
| 7 | Recovery button opens the generic login portal. | Link directly to the established official password-recovery entry. The button explicitly promises official recovery; native recovery is a separate integration. | Implemented; verification below |
| 8 | Token BSC `SEC-0003` challenges displayed an unsupported message. | Read/sign the extra bank contract and replay the original pending token operation under its durable phase guard. | Implemented; verification below |
| 9 | Login requiring a password change stopped at an external-channel error. | Native current/new/confirmation fields, original change-password request and mandatory fresh login; remove remembered old password before attempting change. | Implemented; verification below |
| 10 | Login requiring initial security questions stopped at an external-channel error. | Load original question catalogue, select five distinct questions, review, save original answers and require fresh login. | Implemented; verification below |
| 11 | A verified Visa change refreshed service state but left the old toggle label/record in the UI. | Publish verified controls to the screen immediately; keep successful parent controls when an optional nested read fails. | Implemented; verification below |

## Remaining evidence-dependent gaps

| Gap | Evidence and precise blocker | Current behavior |
| --- | --- | --- |
| Contact-specific SMS/email delivery | Original JS 109355–109360 sets `selectedMediaOption`; no other JS reference consumes it. The generic sender at 109333–109346 always sends empty `contactInfo`/`contactInfoValue`. Onboarding email validation at 129941 uses a different flow and cannot establish the generic challenge contract. Need the actual generic contact-selection request before adding a sender. | Unsupported contact-specific methods stay explicit; manual bank codes remain available. |
| Additional unknown challenge mechanisms or card functions | No complete matching request/response contract in the retained evidence. A server-provided function name cannot authorize an arbitrary request path. | Preserve the bank message and official continuation; never guess an answer, write, or success. |
| Setup-specific code delivery | No verified `askToken` motive for the initial security-question setup route. | Manual bank-offered challenges and direct SMS verification work; no invented delivery request. |
| New-card issuance activation distinct from usage activation | The retained classic controller toggles bank-provided `uses`; it does not establish a separate issuance-enrollment contract. | Native controls describe the exact bank usage and explicitly avoid claiming initial issuance activation. |

These gaps cannot be called implemented or live-verified. They require additional
bank protocol evidence, not removal of a fallback button. Unsupported currencies,
reward-point funding, CVV/PAN reveal and wallet provisioning are not silently
mapped to a supported operation.

## Reviewed fallbacks and boundaries

- Card history/statements without a confirmed product relationship: identity is
  missing, not a missing download implementation. Never guess from masked digits.
- Empty Visa controls, unknown function routes, debit/unknown card contracts:
  bank eligibility and contract boundaries. Native actions must be based on the
  corresponding bank catalogue; no credit endpoint on an inferred debit identity.
- Unsupported login/payment/beneficiary/token challenges: known scalar and
  combined challenges already work; inventing responses for unknown mechanisms
  would not complete them. Preserve the bank's description and explicit fallback.
- Payment and beneficiary contract reading/signing already exist in
  `LivePayments.kt` and `LiveBeneficiaries.kt`; their fallback is conditional.
- Token document/facial verification is a bank-hosted HTTPS service by design.
  Returning from it never establishes enrollment.
- Device approval/waiting periods and missing signing configuration are real
  server/setup conditions. Opening the portal is a secondary recovery action.
- PDF sharing/storage, QR sharing/scanning and official help links intentionally
  use Android/provider apps. Protected/oversized PDFs retain original-byte export.
- Demo profile/devices/security screens are explicitly local demo behavior and
  are not exposed as live bank administration.

## Source evidence

The retained `research/apk/analysis/SIIMobileApp.deobfuscated.js` establishes:

- 101373–101436 and 199921–200020: activate/block catalogue, `uses` entries,
  pipe-separated `action`/`applyFor` gates, and `{CreditCards:[{action,currency,
  number,applyFor,id}]}`. Toggle selection changes `active` before action selection.
- 152653–152697: loss/theft uses `action: BLOCK` and distinct `applyFor: LOST`
  or `STOLEN` with the dedicated catalogue and endpoint.
- 190100–190290, 198916 and 84869: travel catalogue, `home/getCountries`, per-card
  `countries` with CountryId/CountryCode/DateFrom/DateTo/ContactNumber, `Reason: ""`,
  and `yyyy/MM/dd` dates.
- 120700–121075: Visa parent/child reads, original `Actions` payload and global
  suspension gate. Dynamic server function names must never become arbitrary URLs.
- 198298–198339: exact card catalogue/write endpoint names.
- 109445–109480 and 192927–192949: generic SEC-0003 contract fetch/sign/replay.
- 103124–103178 and 103919: required password fields and auth change endpoint.
- 183190–183333, 103921–103924 and 104110–104111: initial security questions,
  original selected question values and answers, exactly five questions and auth routes.
  Generic setup challenge replay preserves the original body; only a fresh login can
  establish device approval/private access after setup.

## Verification log — completed 2026-10-16

- `:app:testDebugUnitTest`: **284 passed**, no failures or skips. Includes exact
  CAB payload/identity/eligibility, reviews, challenge and contract replay,
  uncertain outcomes/logout, nested Visa controls, forced login setup and token
  contract signatures.
- `:app:assembleDebug` and Android test compilation passed.
- Explicit emulator **emulator-5580**, fictitious data only: the final combined
  language/card/login-setup/card-operation run passed **37 tests**. The preceding
  combined run also passed the **5 NativeTokenScreenTest cases** (42 distinct
  instrumentation cases overall). The isolated multilingual form test was rerun
  for screenshot retention and to give its standalone fixture the same system-bar
  insets as the actual application shell.
- `scripts/check-translations.py`: **1,020 entries** passed in all seven languages.
  New card review, password/security-question setup and travel fields were rendered
  and visually inspected at normal and 150% text size in Spanish, English, German,
  French, Russian, Ukrainian and Portuguese. Scrollable forms retain reachable
  controls; actual password/question and card-report submission are covered by
  separate fake-transport interaction tests. Local inspection images are under
  `/tmp/bsc-completion-qa`; they contain only synthetic data. Form captures precede
  the fixture-only inset correction; the corrected fixture passed, but the emulator
  became unavailable before recapture. Visual inspection is not native-speaker
  certification.
- `scripts/check-feature-specs.py` and its **17 Python tests** passed. The checker
  reported seven pre-existing declared coverage gaps at that checkpoint;
  these are addressed in the coverage follow-up below.
- `git diff --check` passed.

The first combined instrumentation run exposed Spanish-only assertions inheriting
another test's locale; the card suite now explicitly sets its fixture locale.
Retained assertions expecting external card dialogs were updated to verify native
eligibility selection. A failed optional nested read no longer removes successful
scalar controls, and confirmed read-back updates the UI's actual toggle records.

No personal-device installation or authenticated live bank mutation was performed.
Passing fake transports establishes local behavior, not current account eligibility
or bank-server compatibility. The evidence-dependent gaps above remain open.

## Coverage follow-up — completed 2026-10-16

All seven previously declared missing expectations now map to concrete tests:

- Stale CSV/PNG/PDF cleanup, fresh-file retention and persistent documents saved
  through Android's Downloads provider.
- The production HTTPS transport's exact 4 MiB JSON byte limit on success/error
  streams, stream/connection closure, redirect suppression and origin rejection.
  An internal connection factory supplies controlled connections; the public
  constructor still uses the platform HTTPS connection and existing TLS policy.
- Transfer memo minimum/maximum lengths, all ISO control characters, no network
  requests for rejected input and preservation of valid text in the bank review.
- Token clipboard sensitivity/renewal, preservation of unrelated clipboard text,
  clearing at offline expiry and a new unlock requirement after the deadline.
  An internal clock fixture tests time boundaries without changing device time.
- Real-login window screenshot protection and Compose autofill exclusion across
  background/foreground transitions and Activity recreation.
- Reconciliation unavailable before a successful history read, retained guards
  on failed reads/cancel, fresh checkbox consent and no repeated money write.
- Labeled Android accessibility actions and focus through login, account details,
  history and transfer navigation with touch exploration enabled. This covers the
  platform screen-reader interface; actual TalkBack speech/gesture usability and
  every flow/language combination still require manual review.

Verification:

- **288 JVM tests passed**, no failures or skips; debug APK and instrumentation
  APK assembly passed.
- Explicit fresh emulator **emulator-5582**, Android 15/API 35, fake banking data:
  **46 distinct instrumentation tests passed**, no skips. The combined four-class
  run passed 44; the SMS assertion and accessibility traversal cases passed after
  targeted fixture corrections. Tests explicitly use Spanish resources, and the
  accessibility helper refreshes the platform tree and selects the deepest
  labeled actionable node after navigation. An earlier locked emulator could not
  run the tests; it supplied no passing evidence.
- Translation checker: **1,025 entries in seven languages** passed. No product
  wording or resource catalogs changed in this follow-up.
- Feature-spec checker: **zero explicit coverage gaps**; all **17 checker tests**
  passed. This means the declared backlog is covered, not exhaustive coverage.
- `git diff --check` passed. Retained local instrumentation XMLs are in
  `/tmp/bsc-coverage-results`; JVM reports remain in `app/build/test-results`.

The [owner-device checklist](LIVE-VALIDATION.md) identifies the prepared APK hash,
installation steps, read-only checks and separately approved state-changing
checks. No personal-device installation or live bank validation was performed.
All live checklist results remain **Not run**. The protocol evidence gaps above
remain open.


## Publishing preparation — 2026-10-16

Version 1.11.0 removes the expired-certificate exception and broad SMS access,
adds system OTP autofill with explicit Verify, targets API 36 and provides
seven-language privacy text plus release preparation artifacts. See
[verification evidence](../publishing/VERIFICATION.md) and the
[publishing checklist](../PUBLISING.md) for completed local checks and external
requirements. Earlier SMS/expiry descriptions above are historical.
