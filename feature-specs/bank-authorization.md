# Bank Authorization

## Summary

Resolve the bank's current login, enrollment or operation challenge without
starting a new operation or removing its review and consent requirements.

## Behavior

Approved SMS codes must be complete numeric tokens; letters or underscores
adjoining digits cannot be truncated into a supported OTP. Automatic SII-TOTP
replay adopts a provisional session token supplied by the challenge and preserves
it for a renewed manual challenge, while retaining the original token when no
replacement was supplied. Optional SMS settings use asynchronous preference
writes; a disk-write failure must not terminate the verification UI.

Keep the original endpoint, body and opaque challenge data. A question, token,
combined question/token, bank contract and unsupported mechanism remain distinct
states. Combined answers use separate fields and cannot be sent incomplete.
Unknown mechanisms do not receive guessed scalar answers. Preflight challenges
resume preflight; they cannot submit money.

Bank-offered delivery choices control eligibility. An explicit SMS/email choice
is saved without contact/account identifiers and automatically requests one code
at later eligible steps. An offered supported saved SMS/email choice takes
precedence for login, token activation and other operations, including when TOKEN
is also offered. Without an eligible saved choice, login and token activation
fall back to supported SMS then TOKEN; other operations fall back to TOKEN or
manual channel selection. TOKEN shows manual entry and never calls delivery or
reads SMS. Enabling SMS assistance preserves an existing delivery preference.
A generic token challenge with no delivery choices does not imply SMS. Contact-specific delivery remains unsupported. Delivery response identifiers
replace only the corresponding opaque IDs and never authorize replay by themselves.

The shared coordinator requests delivery once for its current supported bank-offered
selection. Explicitly choosing a delivery method can request another code;
recomposition and delivery-ID updates cannot resend by themselves. A direct SMS
challenge never invents a delivery request.

An early one-message consent intent may wait in memory for at most 30 seconds
until its empty current code field is ready and the app is foregrounded. It cannot
move from a replaced field to another challenge. A new delivery/login request,
opt-out or closure discards pending consent; no message text is parsed before
Android approval. Already entered codes are never replaced or interrupted by a
new consent prompt.

The code field and Verify action remain visible. Optional assistance starts Android
SMS User Consent before asking the bank to send a code. Android asks to share one
message; no inbox permission is requested. Only the current eligible SMS-only login
or token enrollment/confirmation may auto-verify once after consent. Generic token challenges qualify only after the current attempt selects eligible SMS. Combined security questions, unlinking and other operations retain
explicit Verify. Disabled/declined/unavailable assistance leaves manual entry and
system keyboard/service autofill available. Keyboard/service autofill alone never submits.
[Native Token BSC](native-token.md) can still supply one matching exact SII-TOTP
answer for the already owner-initiated operation.

Token activation loads any additional required bank contract automatically. Bank contracts require the actual readable terms, explicit acceptance and a
successful bank signature record before the interrupted request resumes. Optional
contract translation never accepts or repeats a bank action. Unsupported steps
offer an official-channel continuation with visible browser failures.


Verification purpose follows the originating request: ordinary login and Token BSC activation permit eligible SMS continuation; device registration, password/security setup and other administrative changes retain explicit verification even when presented inside the login host.

Logical challenge identity is stable across delivery-ID updates. Each explicit resend or switch advances a separate delivery generation; replacement challenges, cancellation, hidden/closed flows and expired sessions invalidate older callbacks. Consent approval cannot overwrite typed input or produce duplicate submission. Rejection stops automatic continuation and delivery until an explicit new attempt; uncertain enrollment remains recovery-only. Disabled assistance has an inline enable action. Denial, timeout, unavailable Play services and ambiguous messages retain editable manual entry. No inbox, broad SMS, notification or production accessibility access is used.

## User Flows

### authorize-login

| State | Meaning | Layout |
| --- | --- | --- |
| <a id="auth-login-challenge"></a>auth-login-challenge | [Manual challenge](ui/glossary.md#s-challenge) | [login-challenge](ui/layouts.md#login-challenge) |
| <a id="auth-login-question"></a>auth-login-question | [Security question](ui/glossary.md#s-question) | [login-challenge](ui/layouts.md#login-challenge) |
| <a id="auth-login-contract"></a>auth-login-contract | [Bank terms pending](ui/glossary.md#s-contract) | [login-contract](ui/layouts.md#login-contract) |
| <a id="auth-login-unsupported"></a>auth-login-unsupported | [Unsupported authorization](ui/glossary.md#s-unsupported) | [unsupported](ui/layouts.md#unsupported) |
| <a id="auth-login-combined"></a>auth-login-combined | [Combined login challenge](ui/glossary.md#s-combined) | [login-challenge](ui/layouts.md#login-challenge) |
| <a id="auth-login-setup"></a>auth-login-setup | [Enrollment and required setup](ui/glossary.md#s-enrollment); [Enrollment and required setup](session-and-login.md#behavior) | — |
| <a id="auth-login-token-help"></a>auth-login-token-help | [Native token help](ui/glossary.md#s-token-help); [Native token](native-token.md#behavior) | — |

| From | Trigger | Element | Outcome | To |
| --- | --- | --- | --- | --- |
| auth-login-token-help | [Token sign-in handoff](ui/glossary.md#e-token-login) | — | [Bank challenge](ui/glossary.md#c-challenge); Existing single-answer challenge: reveal it without restarting login; retain the explicit return to [token management](ui/glossary.md#c-token-help) after trusted authentication. | [auth-login-challenge](#auth-login-challenge) |
| auth-login-token-help | [Token sign-in handoff](ui/glossary.md#e-token-login) | — | [Bank challenge](ui/glossary.md#c-challenge); Existing combined challenge: reveal it without restarting login; retain the explicit return to [token management](ui/glossary.md#c-token-help) after trusted authentication. | [auth-login-combined](#auth-login-combined) |
| auth-login-token-help | [Native token closed](ui/glossary.md#e-token-closed) | — | [Invoking context](ui/glossary.md#c-return-context); Existing single-answer challenge and current bank session: restore it without replay. | [auth-login-challenge](#auth-login-challenge) |
| auth-login-token-help | [Native token closed](ui/glossary.md#e-token-closed) | — | [Invoking context](ui/glossary.md#c-return-context); Existing combined challenge and current bank session: restore it without replay. | [auth-login-combined](#auth-login-combined) |
| auth-login-challenge | [Edit value](ui/glossary.md#a-edit) | [login-challenge-answer](ui/layouts.md#login-challenge-answer) | [Challenge answer](ui/glossary.md#c-answer) | [auth-login-challenge](#auth-login-challenge) |
| auth-login-challenge | [Verify with bank](ui/glossary.md#a-verify) | [login-challenge-verify](ui/layouts.md#login-challenge-verify) | [Bank challenge](ui/glossary.md#c-challenge) · [Bank session](ui/glossary.md#c-session); Exact current challenge accepted; obsolete [code delivery](ui/glossary.md#c-delivery) lookup [feedback](ui/glossary.md#c-feedback) is cleared after trusted authentication; renewed challenges, rejection, unsupported steps or unknown send outcomes use separate rows. Combined login requires both answers. | [accounts](accounts-and-history.md#accounts) |
| auth-login-challenge | [Back](ui/glossary.md#a-back) | [login-challenge-back](ui/layouts.md#login-challenge-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) | [login-home](session-and-login.md#login-home) |
| auth-login-challenge | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank challenge](ui/glossary.md#c-challenge); Only errors that leave this pending challenge current, such as read/delivery or local answer-validation failure. No cleared session, discarded pending request or possibly sent money outcome. | [auth-login-challenge](#auth-login-challenge) |
| auth-login-challenge | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-login-challenge](#auth-login-challenge) |
| auth-login-challenge | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-login-contract](#auth-login-contract) |
| auth-login-challenge | [Unsupported step](ui/glossary.md#e-unsupported) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-login-unsupported](#auth-login-unsupported) |
| auth-login-challenge | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| auth-login-challenge | [Choose delivery](ui/glossary.md#a-delivery) | [login-challenge-delivery](ui/layouts.md#login-challenge-delivery) | [Code delivery](ui/glossary.md#c-delivery); choosing SMS/email saves it as the default for later eligible steps and requests one code for this selection. | [auth-login-challenge](#auth-login-challenge) |
| auth-login-challenge | [Code filled](ui/glossary.md#e-autofill) | — | [Challenge answer](ui/glossary.md#c-answer) | [auth-login-challenge](#auth-login-challenge) |
| auth-login-challenge | [System prompt canceled](ui/glossary.md#e-cancel-system) | — | [SMS assistance](ui/glossary.md#c-sms) · [Challenge answer](ui/glossary.md#c-answer) | [auth-login-challenge](#auth-login-challenge) |
| auth-login-challenge | [Enrollment or setup required](ui/glossary.md#e-enrollment) | — | [Journey boundary](ui/glossary.md#c-boundary) | [auth-login-setup](#auth-login-setup) |
| auth-login-question | [Edit value](ui/glossary.md#a-edit) | [login-challenge-answer](ui/layouts.md#login-challenge-answer) | [Challenge answer](ui/glossary.md#c-answer) | [auth-login-question](#auth-login-question) |
| auth-login-question | [Verify with bank](ui/glossary.md#a-verify) | [login-challenge-verify](ui/layouts.md#login-challenge-verify) | [Bank challenge](ui/glossary.md#c-challenge) · [Bank session](ui/glossary.md#c-session); Exact current challenge accepted; obsolete [code delivery](ui/glossary.md#c-delivery) lookup [feedback](ui/glossary.md#c-feedback) is cleared after trusted authentication; renewed challenges, rejection, unsupported steps or unknown send outcomes use separate rows. Combined login requires both answers. | [accounts](accounts-and-history.md#accounts) |
| auth-login-question | [Back](ui/glossary.md#a-back) | [login-challenge-back](ui/layouts.md#login-challenge-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) | [login-home](session-and-login.md#login-home) |
| auth-login-question | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank challenge](ui/glossary.md#c-challenge); Only errors that leave this pending challenge current, such as read/delivery or local answer-validation failure. No cleared session, discarded pending request or possibly sent money outcome. | [auth-login-question](#auth-login-question) |
| auth-login-question | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-login-question](#auth-login-question) |
| auth-login-question | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-login-contract](#auth-login-contract) |
| auth-login-question | [Unsupported step](ui/glossary.md#e-unsupported) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-login-unsupported](#auth-login-unsupported) |
| auth-login-question | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| auth-login-question | [Enrollment or setup required](ui/glossary.md#e-enrollment) | — | [Journey boundary](ui/glossary.md#c-boundary) | [auth-login-setup](#auth-login-setup) |
| auth-login-combined | [Edit value](ui/glossary.md#a-edit) | [login-challenge-answer](ui/layouts.md#login-challenge-answer) | [Challenge answer](ui/glossary.md#c-answer) | [auth-login-combined](#auth-login-combined) |
| auth-login-combined | [Verify with bank](ui/glossary.md#a-verify) | [login-challenge-verify](ui/layouts.md#login-challenge-verify) | [Bank challenge](ui/glossary.md#c-challenge) · [Bank session](ui/glossary.md#c-session); Exact current challenge accepted; obsolete [code delivery](ui/glossary.md#c-delivery) lookup [feedback](ui/glossary.md#c-feedback) is cleared after trusted authentication; renewed challenges, rejection, unsupported steps or unknown send outcomes use separate rows. Combined login requires both answers. | [accounts](accounts-and-history.md#accounts) |
| auth-login-combined | [Back](ui/glossary.md#a-back) | [login-challenge-back](ui/layouts.md#login-challenge-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) | [login-home](session-and-login.md#login-home) |
| auth-login-combined | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank challenge](ui/glossary.md#c-challenge); Only errors that leave this pending challenge current, such as read/delivery or local answer-validation failure. No cleared session, discarded pending request or possibly sent money outcome. | [auth-login-combined](#auth-login-combined) |
| auth-login-combined | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-login-combined](#auth-login-combined) |
| auth-login-combined | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-login-contract](#auth-login-contract) |
| auth-login-combined | [Unsupported step](ui/glossary.md#e-unsupported) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-login-unsupported](#auth-login-unsupported) |
| auth-login-combined | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| auth-login-combined | [Choose delivery](ui/glossary.md#a-delivery) | [login-challenge-delivery](ui/layouts.md#login-challenge-delivery) | [Code delivery](ui/glossary.md#c-delivery); choosing SMS/email saves it as the default for later eligible steps and requests one code for this selection. | [auth-login-combined](#auth-login-combined) |
| auth-login-combined | [Code filled](ui/glossary.md#e-autofill) | — | [Challenge answer](ui/glossary.md#c-answer) | [auth-login-combined](#auth-login-combined) |
| auth-login-combined | [System prompt canceled](ui/glossary.md#e-cancel-system) | — | [SMS assistance](ui/glossary.md#c-sms) · [Challenge answer](ui/glossary.md#c-answer) | [auth-login-combined](#auth-login-combined) |
| auth-login-combined | [Enrollment or setup required](ui/glossary.md#e-enrollment) | — | [Journey boundary](ui/glossary.md#c-boundary) | [auth-login-setup](#auth-login-setup) |
| auth-login-challenge | [Approved SMS-only login code](ui/glossary.md#e-consent-code) | — | [SMS assistance](ui/glossary.md#c-sms) · [Bank challenge](ui/glossary.md#c-challenge) | [accounts](accounts-and-history.md#accounts) |
| auth-login-combined | [Edit value](ui/glossary.md#a-edit) | [login-challenge-token](ui/layouts.md#login-challenge-token) | [Challenge answer](ui/glossary.md#c-answer) | [auth-login-combined](#auth-login-combined) |
| auth-login-combined | [Code filled](ui/glossary.md#e-autofill) | — | [Challenge answer](ui/glossary.md#c-answer) | [auth-login-combined](#auth-login-combined) |
| auth-login-challenge | [Matching native token](ui/glossary.md#e-native-code) | — | [Bank challenge](ui/glossary.md#c-challenge) · [Real-money confirmation](ui/glossary.md#c-confirm); Only exact matching SII-TOTP, once for the already owner-initiated request; no SMS autofill submission. | [accounts](accounts-and-history.md#accounts) |
| auth-login-contract | [Load bank terms](ui/glossary.md#a-load-terms) | [login-contract-load](ui/layouts.md#login-contract-load) | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-login-contract](#auth-login-contract) |
| auth-login-contract | [Toggle choice](ui/glossary.md#a-toggle) | [login-contract-agree](ui/layouts.md#login-contract-agree) | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-login-contract](#auth-login-contract) |
| auth-login-contract | [Accept and continue](ui/glossary.md#a-accept) | [login-contract-accept](ui/layouts.md#login-contract-accept) | [Bank contract](ui/glossary.md#c-bank-terms) · [Bank challenge](ui/glossary.md#c-challenge); Readable terms, completed reading gate and checked acceptance required; successful signature and exact interrupted replay establish trusted login. Other replay responses use their separate rows. | [accounts](accounts-and-history.md#accounts) |
| auth-login-contract | [Back](ui/glossary.md#a-back) | [login-contract-back](ui/layouts.md#login-contract-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) | [login-home](session-and-login.md#login-home) |
| auth-login-contract | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank contract](ui/glossary.md#c-bank-terms); Terms-load failure only, while the same pending login contract remains current; no signature or replay is attempted. | [auth-login-contract](#auth-login-contract) |
| auth-login-contract | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-login-challenge](#auth-login-challenge) |
| auth-login-contract | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| auth-login-unsupported | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); parent idle/session closure discards the pending surface and private context, returns to signed-out home with any session notice, and retains any durable money uncertainty without acknowledgment or replay. | [login-home](session-and-login.md#login-home) |
| auth-login-unsupported | [Open official channel](ui/glossary.md#a-portal) | [unsupported-portal](ui/layouts.md#unsupported-portal) | [Journey boundary](ui/glossary.md#c-boundary); browser continuation retains the current unsupported challenge; failed launch shows transient Android Toast [feedback](ui/glossary.md#c-feedback) without app acknowledgment. | [auth-login-unsupported](#auth-login-unsupported) |
| auth-login-unsupported | [Back](ui/glossary.md#a-back) | [unsupported-back](ui/layouts.md#unsupported-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); only while the originating [bank session](ui/glossary.md#c-session) remains current. | [login-home](session-and-login.md#login-home) |
| auth-login-unsupported | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank challenge](ui/glossary.md#c-challenge); Only an error that retains this same unsupported authorization and current [bank session](ui/glossary.md#c-session). | [auth-login-unsupported](#auth-login-unsupported) |
| auth-login-challenge | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge); Question-only metadata with readable prompt. | [auth-login-question](#auth-login-question) |
| auth-login-challenge | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge); Combined login question/token metadata. | [auth-login-combined](#auth-login-combined) |
| auth-login-challenge | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge); Unsupported mechanism or absent required question content. | [auth-login-unsupported](#auth-login-unsupported) |
| auth-login-challenge | [Open another journey](ui/glossary.md#a-other) | [login-challenge-help](ui/layouts.md#login-challenge-help) | Only without confirmed active [local token status](ui/glossary.md#c-token-status). [Native token help](ui/glossary.md#c-token-help); opens native token management when supplied by host, otherwise explanatory dialog; closing returns to the pending challenge without replay.| [auth-login-token-help](#auth-login-token-help) |
| auth-login-challenge | [Open official channel](ui/glossary.md#a-portal) | [login-challenge-official](ui/layouts.md#login-challenge-official) | [Journey boundary](ui/glossary.md#c-boundary); Only if unsupported delivery choices exist; failed browser launch shows transient Android Toast [feedback](ui/glossary.md#c-feedback) without app acknowledgment, preserving the current challenge. | [auth-login-challenge](#auth-login-challenge) |
| auth-login-combined | [Open another journey](ui/glossary.md#a-other) | [login-challenge-help](ui/layouts.md#login-challenge-help) | Only without confirmed active [local token status](ui/glossary.md#c-token-status). [Native token help](ui/glossary.md#c-token-help); opens native token management when supplied by host, otherwise explanatory dialog; closing returns to the pending challenge without replay.| [auth-login-token-help](#auth-login-token-help) |
| auth-login-combined | [Open official channel](ui/glossary.md#a-portal) | [login-challenge-official](ui/layouts.md#login-challenge-official) | [Journey boundary](ui/glossary.md#c-boundary); Only if unsupported delivery choices exist; failed browser launch shows transient Android Toast [feedback](ui/glossary.md#c-feedback) without app acknowledgment, preserving the current challenge. | [auth-login-combined](#auth-login-combined) |
| auth-login-challenge | [Dismiss feedback](ui/glossary.md#a-ack-error) | [login-challenge-feedback](ui/layouts.md#login-challenge-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [auth-login-challenge](#auth-login-challenge) |
| auth-login-challenge | [Back](ui/glossary.md#a-back) | [login-challenge-system-back](ui/layouts.md#login-challenge-system-back) | [Bank session](ui/glossary.md#c-session) · [Invoking context](ui/glossary.md#c-return-context); Retain this exact provisional authorization state; canceling logout cannot grant private access. | [accounts-logout](accounts-and-history.md#accounts-logout) |
| auth-login-challenge | [Choose language](ui/glossary.md#a-language) | [login-challenge-language](ui/layouts.md#login-challenge-language) | [Language](ui/glossary.md#c-language) | [auth-login-challenge](#auth-login-challenge) |
| auth-login-challenge | [Open settings](ui/glossary.md#a-settings) | [login-challenge-settings](ui/layouts.md#login-challenge-settings) | [Journey boundary](ui/glossary.md#c-boundary) | [login-settings](session-and-login.md#login-settings) |
| auth-login-challenge | [Open FAQ](ui/glossary.md#a-faq) | [login-challenge-faq](ui/layouts.md#login-challenge-faq) | [Journey boundary](ui/glossary.md#c-boundary) | [login-settings](session-and-login.md#login-settings) |
| auth-login-question | [Dismiss feedback](ui/glossary.md#a-ack-error) | [login-challenge-feedback](ui/layouts.md#login-challenge-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [auth-login-question](#auth-login-question) |
| auth-login-question | [Back](ui/glossary.md#a-back) | [login-challenge-system-back](ui/layouts.md#login-challenge-system-back) | [Bank session](ui/glossary.md#c-session) · [Invoking context](ui/glossary.md#c-return-context); Retain this exact provisional authorization state; canceling logout cannot grant private access. | [accounts-logout](accounts-and-history.md#accounts-logout) |
| auth-login-question | [Choose language](ui/glossary.md#a-language) | [login-challenge-language](ui/layouts.md#login-challenge-language) | [Language](ui/glossary.md#c-language) | [auth-login-question](#auth-login-question) |
| auth-login-question | [Open settings](ui/glossary.md#a-settings) | [login-challenge-settings](ui/layouts.md#login-challenge-settings) | [Journey boundary](ui/glossary.md#c-boundary) | [login-settings](session-and-login.md#login-settings) |
| auth-login-question | [Open FAQ](ui/glossary.md#a-faq) | [login-challenge-faq](ui/layouts.md#login-challenge-faq) | [Journey boundary](ui/glossary.md#c-boundary) | [login-settings](session-and-login.md#login-settings) |
| auth-login-contract | [Dismiss feedback](ui/glossary.md#a-ack-error) | [login-contract-feedback](ui/layouts.md#login-contract-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [auth-login-contract](#auth-login-contract) |
| auth-login-contract | [Back](ui/glossary.md#a-back) | [login-contract-system-back](ui/layouts.md#login-contract-system-back) | [Bank session](ui/glossary.md#c-session) · [Invoking context](ui/glossary.md#c-return-context); Retain this exact provisional authorization state; canceling logout cannot grant private access. | [accounts-logout](accounts-and-history.md#accounts-logout) |
| auth-login-contract | [Choose language](ui/glossary.md#a-language) | [login-contract-language](ui/layouts.md#login-contract-language) | [Language](ui/glossary.md#c-language) | [auth-login-contract](#auth-login-contract) |
| auth-login-contract | [Open settings](ui/glossary.md#a-settings) | [login-contract-settings](ui/layouts.md#login-contract-settings) | [Journey boundary](ui/glossary.md#c-boundary) | [login-settings](session-and-login.md#login-settings) |
| auth-login-contract | [Open FAQ](ui/glossary.md#a-faq) | [login-contract-faq](ui/layouts.md#login-contract-faq) | [Journey boundary](ui/glossary.md#c-boundary) | [login-settings](session-and-login.md#login-settings) |
| auth-login-unsupported | [Dismiss feedback](ui/glossary.md#a-ack-error) | [unsupported-feedback](ui/layouts.md#unsupported-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [auth-login-unsupported](#auth-login-unsupported) |
| auth-login-unsupported | [Back](ui/glossary.md#a-back) | [unsupported-system-back](ui/layouts.md#unsupported-system-back) | [Bank session](ui/glossary.md#c-session) · [Invoking context](ui/glossary.md#c-return-context); Retain this exact provisional authorization state; canceling logout cannot grant private access.; only while the originating [bank session](ui/glossary.md#c-session) remains current. | [accounts-logout](accounts-and-history.md#accounts-logout) |
| auth-login-unsupported | [Choose language](ui/glossary.md#a-language) | [unsupported-language](ui/layouts.md#unsupported-language) | [Language](ui/glossary.md#c-language) | [auth-login-unsupported](#auth-login-unsupported) |
| auth-login-unsupported | [Open settings](ui/glossary.md#a-settings) | [unsupported-settings](ui/layouts.md#unsupported-settings) | [Journey boundary](ui/glossary.md#c-boundary) | [login-settings](session-and-login.md#login-settings) |
| auth-login-unsupported | [Open FAQ](ui/glossary.md#a-faq) | [unsupported-faq](ui/layouts.md#unsupported-faq) | [Journey boundary](ui/glossary.md#c-boundary) | [login-settings](session-and-login.md#login-settings) |
| auth-login-combined | [Dismiss feedback](ui/glossary.md#a-ack-error) | [login-challenge-feedback](ui/layouts.md#login-challenge-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [auth-login-combined](#auth-login-combined) |
| auth-login-combined | [Back](ui/glossary.md#a-back) | [login-challenge-system-back](ui/layouts.md#login-challenge-system-back) | [Bank session](ui/glossary.md#c-session) · [Invoking context](ui/glossary.md#c-return-context); Retain this exact provisional authorization state; canceling logout cannot grant private access. | [accounts-logout](accounts-and-history.md#accounts-logout) |
| auth-login-combined | [Choose language](ui/glossary.md#a-language) | [login-challenge-language](ui/layouts.md#login-challenge-language) | [Language](ui/glossary.md#c-language) | [auth-login-combined](#auth-login-combined) |
| auth-login-combined | [Open settings](ui/glossary.md#a-settings) | [login-challenge-settings](ui/layouts.md#login-challenge-settings) | [Journey boundary](ui/glossary.md#c-boundary) | [login-settings](session-and-login.md#login-settings) |
| auth-login-combined | [Open FAQ](ui/glossary.md#a-faq) | [login-challenge-faq](ui/layouts.md#login-challenge-faq) | [Journey boundary](ui/glossary.md#c-boundary) | [login-settings](session-and-login.md#login-settings) |
| auth-login-contract | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-login-contract](#auth-login-contract) |
| auth-login-contract | [Unsupported step](ui/glossary.md#e-unsupported) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-login-unsupported](#auth-login-unsupported) |
| auth-login-question | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge); renewed bank metadata is routed afresh. | [auth-login-challenge](#auth-login-challenge) |
| auth-login-combined | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge); renewed bank metadata is routed afresh. | [auth-login-challenge](#auth-login-challenge) |
| auth-login-contract | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback); any failure during explicit signature/acceptance or its replay clears pending login and returns to signed-out home with credential fields reset; the owner must explicitly reopen the login dialog. | [login-home](session-and-login.md#login-home) |
| auth-login-challenge | [Enable SMS assistance](ui/glossary.md#a-enable-sms) | [login-challenge-enable-sms](ui/layouts.md#login-challenge-enable-sms) | [SMS assistance](ui/glossary.md#c-sms); enable listening without another delivery or submission. | [auth-login-challenge](#auth-login-challenge) |
| auth-login-challenge | [Resend code](ui/glossary.md#a-resend) | [login-challenge-resend](ui/layouts.md#login-challenge-resend) | [Code delivery](ui/glossary.md#c-delivery); invalidate older callbacks and request one new code. | [auth-login-challenge](#auth-login-challenge) |
| auth-login-combined | [Enable SMS assistance](ui/glossary.md#a-enable-sms) | [login-challenge-enable-sms](ui/layouts.md#login-challenge-enable-sms) | [SMS assistance](ui/glossary.md#c-sms); enable listening without another delivery or submission. | [auth-login-combined](#auth-login-combined) |
| auth-login-combined | [Resend code](ui/glossary.md#a-resend) | [login-challenge-resend](ui/layouts.md#login-challenge-resend) | [Code delivery](ui/glossary.md#c-delivery); invalidate older callbacks and request one new code. | [auth-login-combined](#auth-login-combined) |

<!-- ui-diagram:authorize-login:start -->
```mermaid
flowchart TD
    n0["Manual challenge"]
    n1["Security question"]
    n2["Bank terms pending"]
    n3["Unsupported authorization"]
    n4["Combined login challenge"]
    n5["Enrollment and required setup"]
    n6["Native token help"]
    x0["Accounts ready"]
    x1["Signed out"]
    x2["Session closure pending"]
    x3["Settings and public FAQ"]
    n6 -->|"Token sign-in handoff"| n0
    n6 -->|"Token sign-in handoff"| n4
    n6 -->|"Native token closed"| n0
    n6 -->|"Native token closed"| n4
    n0 -->|"Edit value"| n0
    n0 -->|"Verify with bank"| x0
    n0 -->|"Back"| x1
    n0 -->|"Request failure"| n0
    n0 -->|"Challenge required"| n0
    n0 -->|"Contract required"| n2
    n0 -->|"Unsupported step"| n3
    n0 -->|"Session ended"| x1
    n0 -->|"Choose delivery"| n0
    n0 -->|"Code filled"| n0
    n0 -->|"System prompt canceled"| n0
    n0 -->|"Enrollment or setup required"| n5
    n1 -->|"Edit value"| n1
    n1 -->|"Verify with bank"| x0
    n1 -->|"Back"| x1
    n1 -->|"Request failure"| n1
    n1 -->|"Challenge required"| n1
    n1 -->|"Contract required"| n2
    n1 -->|"Unsupported step"| n3
    n1 -->|"Session ended"| x1
    n1 -->|"Enrollment or setup required"| n5
    n4 -->|"Edit value"| n4
    n4 -->|"Verify with bank"| x0
    n4 -->|"Back"| x1
    n4 -->|"Request failure"| n4
    n4 -->|"Challenge required"| n4
    n4 -->|"Contract required"| n2
    n4 -->|"Unsupported step"| n3
    n4 -->|"Session ended"| x1
    n4 -->|"Choose delivery"| n4
    n4 -->|"Code filled"| n4
    n4 -->|"System prompt canceled"| n4
    n4 -->|"Enrollment or setup required"| n5
    n0 -->|"Approved SMS-only login code"| x0
    n4 -->|"Edit value"| n4
    n4 -->|"Code filled"| n4
    n0 -->|"Matching native token"| x0
    n2 -->|"Load bank terms"| n2
    n2 -->|"Toggle choice"| n2
    n2 -->|"Accept and continue"| x0
    n2 -->|"Back"| x1
    n2 -->|"Request failure"| n2
    n2 -->|"Challenge required"| n0
    n2 -->|"Session ended"| x1
    n3 -->|"Session ended"| x1
    n3 -->|"Open official channel"| n3
    n3 -->|"Back"| x1
    n3 -->|"Request failure"| n3
    n0 -->|"Challenge required"| n1
    n0 -->|"Challenge required"| n4
    n0 -->|"Challenge required"| n3
    n0 -->|"Open another journey"| n6
    n0 -->|"Open official channel"| n0
    n4 -->|"Open another journey"| n6
    n4 -->|"Open official channel"| n4
    n0 -->|"Dismiss feedback"| n0
    n0 -->|"Back"| x2
    n0 -->|"Choose language"| n0
    n0 -->|"Open settings"| x3
    n0 -->|"Open FAQ"| x3
    n1 -->|"Dismiss feedback"| n1
    n1 -->|"Back"| x2
    n1 -->|"Choose language"| n1
    n1 -->|"Open settings"| x3
    n1 -->|"Open FAQ"| x3
    n2 -->|"Dismiss feedback"| n2
    n2 -->|"Back"| x2
    n2 -->|"Choose language"| n2
    n2 -->|"Open settings"| x3
    n2 -->|"Open FAQ"| x3
    n3 -->|"Dismiss feedback"| n3
    n3 -->|"Back"| x2
    n3 -->|"Choose language"| n3
    n3 -->|"Open settings"| x3
    n3 -->|"Open FAQ"| x3
    n4 -->|"Dismiss feedback"| n4
    n4 -->|"Back"| x2
    n4 -->|"Choose language"| n4
    n4 -->|"Open settings"| x3
    n4 -->|"Open FAQ"| x3
    n2 -->|"Contract required"| n2
    n2 -->|"Unsupported step"| n3
    n1 -->|"Challenge required"| n0
    n4 -->|"Challenge required"| n0
    n2 -->|"Request failure"| x1
    n0 -->|"Enable SMS assistance"| n0
    n0 -->|"Resend code"| n0
    n4 -->|"Enable SMS assistance"| n4
    n4 -->|"Resend code"| n4
```

| Node | Reference |
| --- | --- |
| n0 | [auth-login-challenge](#auth-login-challenge) · [Manual challenge](ui/glossary.md#s-challenge) |
| n1 | [auth-login-question](#auth-login-question) · [Security question](ui/glossary.md#s-question) |
| n2 | [auth-login-contract](#auth-login-contract) · [Bank terms pending](ui/glossary.md#s-contract) |
| n3 | [auth-login-unsupported](#auth-login-unsupported) · [Unsupported authorization](ui/glossary.md#s-unsupported) |
| n4 | [auth-login-combined](#auth-login-combined) · [Combined login challenge](ui/glossary.md#s-combined) |
| n5 | [auth-login-setup](#auth-login-setup) · [Enrollment and required setup](ui/glossary.md#s-enrollment); [Enrollment and required setup](session-and-login.md#behavior) |
| n6 | [auth-login-token-help](#auth-login-token-help) · [Native token help](ui/glossary.md#s-token-help); [Native token](native-token.md#behavior) |
| x0 | [accounts](accounts-and-history.md#accounts) |
| x1 | [login-home](session-and-login.md#login-home) |
| x2 | [accounts-logout](accounts-and-history.md#accounts-logout) |
| x3 | [login-settings](session-and-login.md#login-settings) |
<!-- ui-diagram:authorize-login:end -->


### authorize-quote

| State | Meaning | Layout |
| --- | --- | --- |
| <a id="auth-quote-challenge"></a>auth-quote-challenge | [Manual challenge](ui/glossary.md#s-challenge) | [operation-challenge](ui/layouts.md#operation-challenge) |
| <a id="auth-quote-question"></a>auth-quote-question | [Security question](ui/glossary.md#s-question) | [operation-challenge](ui/layouts.md#operation-challenge) |
| <a id="auth-quote-contract"></a>auth-quote-contract | [Bank terms pending](ui/glossary.md#s-contract) | [bank-contract](ui/layouts.md#bank-contract) |
| <a id="auth-quote-unsupported"></a>auth-quote-unsupported | [Unsupported authorization](ui/glossary.md#s-unsupported) | [operation-unsupported](ui/layouts.md#operation-unsupported) |
| <a id="auth-quote-token-help"></a>auth-quote-token-help | [Native token help](ui/glossary.md#s-token-help); [Native token](native-token.md#behavior) | — |

| From | Trigger | Element | Outcome | To |
| --- | --- | --- | --- | --- |
| auth-quote-challenge | [Edit value](ui/glossary.md#a-edit) | [operation-challenge-answer](ui/layouts.md#operation-challenge-answer) | [Challenge answer](ui/glossary.md#c-answer) | [auth-quote-challenge](#auth-quote-challenge) |
| auth-quote-challenge | [Verify with bank](ui/glossary.md#a-verify) | [operation-challenge-verify](ui/layouts.md#operation-challenge-verify) | [Bank challenge](ui/glossary.md#c-challenge) · [Bank quote](ui/glossary.md#c-quote); Exact current challenge accepted; renewed challenges, rejection, unsupported steps or unknown send outcomes use separate rows. Combined login requires both answers. | [own-transfer-review](transfers-and-payments.md#own-transfer-review) |
| auth-quote-challenge | [Back](ui/glossary.md#a-back) | [operation-challenge-back](ui/layouts.md#operation-challenge-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit. | [accounts-detail](accounts-and-history.md#accounts-detail) |
| auth-quote-challenge | [Back](ui/glossary.md#a-back) | [operation-challenge-back](ui/layouts.md#operation-challenge-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); General entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit. | [accounts-list](accounts-and-history.md#accounts-list) |
| auth-quote-challenge | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank challenge](ui/glossary.md#c-challenge); Only errors that leave this pending challenge current, such as read/delivery or local answer-validation failure. No cleared session, discarded pending request or possibly sent money outcome. | [auth-quote-challenge](#auth-quote-challenge) |
| auth-quote-challenge | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-quote-challenge](#auth-quote-challenge) |
| auth-quote-challenge | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-quote-contract](#auth-quote-contract) |
| auth-quote-challenge | [Unsupported step](ui/glossary.md#e-unsupported) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-quote-unsupported](#auth-quote-unsupported) |
| auth-quote-challenge | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| auth-quote-challenge | [Choose delivery](ui/glossary.md#a-delivery) | [operation-challenge-delivery](ui/layouts.md#operation-challenge-delivery) | [Code delivery](ui/glossary.md#c-delivery); choosing SMS/email saves it as the default for later eligible steps and requests one code for this selection. | [auth-quote-challenge](#auth-quote-challenge) |
| auth-quote-challenge | [Enable SMS assistance](ui/glossary.md#a-enable-sms) | [operation-challenge-enable-sms](ui/layouts.md#operation-challenge-enable-sms) | [SMS assistance](ui/glossary.md#c-sms); enable listening; verification remains explicit. | [auth-quote-challenge](#auth-quote-challenge) |
| auth-quote-challenge | [Resend code](ui/glossary.md#a-resend) | [operation-challenge-resend](ui/layouts.md#operation-challenge-resend) | [Code delivery](ui/glossary.md#c-delivery); invalidate older callbacks and request one code, without authorizing the operation. | [auth-quote-challenge](#auth-quote-challenge) |
| auth-quote-challenge | [Code filled](ui/glossary.md#e-autofill) | — | [Challenge answer](ui/glossary.md#c-answer) | [auth-quote-challenge](#auth-quote-challenge) |
| auth-quote-challenge | [System prompt canceled](ui/glossary.md#e-cancel-system) | — | [SMS assistance](ui/glossary.md#c-sms) · [Challenge answer](ui/glossary.md#c-answer) | [auth-quote-challenge](#auth-quote-challenge) |
| auth-quote-question | [Edit value](ui/glossary.md#a-edit) | [operation-challenge-answer](ui/layouts.md#operation-challenge-answer) | [Challenge answer](ui/glossary.md#c-answer) | [auth-quote-question](#auth-quote-question) |
| auth-quote-question | [Verify with bank](ui/glossary.md#a-verify) | [operation-challenge-verify](ui/layouts.md#operation-challenge-verify) | [Bank challenge](ui/glossary.md#c-challenge) · [Bank quote](ui/glossary.md#c-quote); Exact current challenge accepted; renewed challenges, rejection, unsupported steps or unknown send outcomes use separate rows. Combined login requires both answers. | [own-transfer-review](transfers-and-payments.md#own-transfer-review) |
| auth-quote-question | [Back](ui/glossary.md#a-back) | [operation-challenge-back](ui/layouts.md#operation-challenge-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit. | [accounts-detail](accounts-and-history.md#accounts-detail) |
| auth-quote-question | [Back](ui/glossary.md#a-back) | [operation-challenge-back](ui/layouts.md#operation-challenge-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); General entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit. | [accounts-list](accounts-and-history.md#accounts-list) |
| auth-quote-question | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank challenge](ui/glossary.md#c-challenge); Only errors that leave this pending challenge current, such as read/delivery or local answer-validation failure. No cleared session, discarded pending request or possibly sent money outcome. | [auth-quote-question](#auth-quote-question) |
| auth-quote-question | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-quote-question](#auth-quote-question) |
| auth-quote-question | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-quote-contract](#auth-quote-contract) |
| auth-quote-question | [Unsupported step](ui/glossary.md#e-unsupported) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-quote-unsupported](#auth-quote-unsupported) |
| auth-quote-question | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| auth-quote-challenge | [Matching native token](ui/glossary.md#e-native-code) | — | [Bank challenge](ui/glossary.md#c-challenge) · [Real-money confirmation](ui/glossary.md#c-confirm); Only exact matching SII-TOTP, once for the already owner-initiated request; no SMS autofill submission. | [own-transfer-review](transfers-and-payments.md#own-transfer-review) |
| auth-quote-contract | [Load bank terms](ui/glossary.md#a-load-terms) | [bank-contract-load](ui/layouts.md#bank-contract-load) | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-quote-contract](#auth-quote-contract) |
| auth-quote-contract | [Toggle choice](ui/glossary.md#a-toggle) | [bank-contract-agree](ui/layouts.md#bank-contract-agree) | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-quote-contract](#auth-quote-contract) |
| auth-quote-contract | [Accept and continue](ui/glossary.md#a-accept) | [bank-contract-accept](ui/layouts.md#bank-contract-accept) | [Bank contract](ui/glossary.md#c-bank-terms) · [Bank challenge](ui/glossary.md#c-challenge); Reading gate and checkbox required; successful signature resumes the exact interrupted endpoint. Only a successful replay reaches this destination; renewed authorization, definitive rejection and uncertain money use separate rows. | [own-transfer-review](transfers-and-payments.md#own-transfer-review) |
| auth-quote-contract | [Back](ui/glossary.md#a-back) | [bank-contract-back](ui/layouts.md#bank-contract-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit. | [accounts-detail](accounts-and-history.md#accounts-detail) |
| auth-quote-contract | [Back](ui/glossary.md#a-back) | [bank-contract-back](ui/layouts.md#bank-contract-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); General entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit. | [accounts-list](accounts-and-history.md#accounts-list) |
| auth-quote-contract | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank contract](ui/glossary.md#c-bank-terms); Terms-load or signature-record failure before replay keeps the pending contract; no preflight/submission replay occurs. | [auth-quote-contract](#auth-quote-contract) |
| auth-quote-contract | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-quote-challenge](#auth-quote-challenge) |
| auth-quote-contract | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| auth-quote-unsupported | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); parent idle/session closure discards the pending surface and private context, returns to signed-out home with any session notice, and retains any durable money uncertainty without acknowledgment or replay. | [login-home](session-and-login.md#login-home) |
| auth-quote-unsupported | [Back](ui/glossary.md#a-back) | [operation-unsupported-back](ui/layouts.md#operation-unsupported-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit; only while the originating [bank session](ui/glossary.md#c-session) remains current. | [accounts-detail](accounts-and-history.md#accounts-detail) |
| auth-quote-unsupported | [Back](ui/glossary.md#a-back) | [operation-unsupported-return](ui/layouts.md#operation-unsupported-return) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit; body return enabled only when no [bank request is pending](ui/glossary.md#s-busy), and only while the originating [bank session](ui/glossary.md#c-session) remains current. | [accounts-detail](accounts-and-history.md#accounts-detail) |
| auth-quote-unsupported | [Back](ui/glossary.md#a-back) | [operation-unsupported-back](ui/layouts.md#operation-unsupported-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); General entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit; only while the originating [bank session](ui/glossary.md#c-session) remains current. | [accounts-list](accounts-and-history.md#accounts-list) |
| auth-quote-unsupported | [Back](ui/glossary.md#a-back) | [operation-unsupported-return](ui/layouts.md#operation-unsupported-return) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); General entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit; body return enabled only when no [bank request is pending](ui/glossary.md#s-busy), and only while the originating [bank session](ui/glossary.md#c-session) remains current. | [accounts-list](accounts-and-history.md#accounts-list) |
| auth-quote-unsupported | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank challenge](ui/glossary.md#c-challenge); Only an error that retains this same unsupported authorization and current [bank session](ui/glossary.md#c-session). | [auth-quote-unsupported](#auth-quote-unsupported) |
| auth-quote-challenge | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge); Question-only metadata with readable prompt. | [auth-quote-question](#auth-quote-question) |
| auth-quote-challenge | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge); Unsupported mechanism or absent required question content. | [auth-quote-unsupported](#auth-quote-unsupported) |
| auth-quote-challenge | [Open another journey](ui/glossary.md#a-other) | [operation-challenge-help](ui/layouts.md#operation-challenge-help) | Only without confirmed active [local token status](ui/glossary.md#c-token-status). [Native token help](ui/glossary.md#c-token-help); opens native token management when supplied by host, otherwise explanatory dialog; closing returns to the pending challenge without replay.| [auth-quote-token-help](#auth-quote-token-help) |
| auth-quote-challenge | [Open official channel](ui/glossary.md#a-portal) | [operation-challenge-official](ui/layouts.md#operation-challenge-official) | [Journey boundary](ui/glossary.md#c-boundary); Only if unsupported delivery choices exist; failed browser launch shows transient Android Toast [feedback](ui/glossary.md#c-feedback) without app acknowledgment, preserving the current challenge. | [auth-quote-challenge](#auth-quote-challenge) |
| auth-quote-challenge | [Dismiss feedback](ui/glossary.md#a-ack-error) | [operation-challenge-feedback](ui/layouts.md#operation-challenge-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [auth-quote-challenge](#auth-quote-challenge) |
| auth-quote-question | [Dismiss feedback](ui/glossary.md#a-ack-error) | [operation-challenge-feedback](ui/layouts.md#operation-challenge-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [auth-quote-question](#auth-quote-question) |
| auth-quote-contract | [Dismiss feedback](ui/glossary.md#a-ack-error) | [bank-contract-feedback](ui/layouts.md#bank-contract-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [auth-quote-contract](#auth-quote-contract) |
| auth-quote-unsupported | [Dismiss feedback](ui/glossary.md#a-ack-error) | [operation-unsupported-feedback](ui/layouts.md#operation-unsupported-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [auth-quote-unsupported](#auth-quote-unsupported) |
| auth-quote-contract | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-quote-contract](#auth-quote-contract) |
| auth-quote-contract | [Unsupported step](ui/glossary.md#e-unsupported) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-quote-unsupported](#auth-quote-unsupported) |
| auth-quote-question | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge); renewed bank metadata is routed afresh. | [auth-quote-challenge](#auth-quote-challenge) |
| auth-quote-challenge | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback); Account-scoped entry: definitive answer/replay rejection or definitively unsent replay discards the pending request and restores the original draft/source mode. Possibly sent money follows unknown outcome instead. | [own-transfer](transfers-and-payments.md#own-transfer) |
| auth-quote-challenge | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback); General entry: definitive answer/replay rejection or definitively unsent replay discards the pending request and restores the original draft/source mode. Possibly sent money follows unknown outcome instead. | [own-transfer-general](transfers-and-payments.md#own-transfer-general) |
| auth-quote-question | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback); Account-scoped entry: definitive answer/replay rejection or definitively unsent replay discards the pending request and restores the original draft/source mode. Possibly sent money follows unknown outcome instead. | [own-transfer](transfers-and-payments.md#own-transfer) |
| auth-quote-question | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback); General entry: definitive answer/replay rejection or definitively unsent replay discards the pending request and restores the original draft/source mode. Possibly sent money follows unknown outcome instead. | [own-transfer-general](transfers-and-payments.md#own-transfer-general) |
| auth-quote-contract | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank contract](ui/glossary.md#c-bank-terms) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: signature recorded successfully, then exact preflight replay definitively rejected (or definitively unsent); pending request is discarded and the original draft/source mode returns. Preflight never submits funds. | [own-transfer](transfers-and-payments.md#own-transfer) |
| auth-quote-contract | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank contract](ui/glossary.md#c-bank-terms) · [Invoking context](ui/glossary.md#c-return-context); General entry: signature recorded successfully, then exact preflight replay definitively rejected (or definitively unsent); pending request is discarded and the original draft/source mode returns. Preflight never submits funds. | [own-transfer-general](transfers-and-payments.md#own-transfer-general) |

<!-- ui-diagram:authorize-quote:start -->
```mermaid
flowchart TD
    n0["Manual challenge"]
    n1["Security question"]
    n2["Bank terms pending"]
    n3["Unsupported authorization"]
    n4["Native token help"]
    x0["Quote under review"]
    x1["Account selected"]
    x2["Accounts ready"]
    x3["Signed out"]
    x4["Account-scoped draft"]
    x5["General transfer draft"]
    n0 -->|"Edit value"| n0
    n0 -->|"Verify with bank"| x0
    n0 -->|"Back"| x1
    n0 -->|"Back"| x2
    n0 -->|"Request failure"| n0
    n0 -->|"Challenge required"| n0
    n0 -->|"Contract required"| n2
    n0 -->|"Unsupported step"| n3
    n0 -->|"Session ended"| x3
    n0 -->|"Choose delivery"| n0
    n0 -->|"Enable SMS assistance"| n0
    n0 -->|"Resend code"| n0
    n0 -->|"Code filled"| n0
    n0 -->|"System prompt canceled"| n0
    n1 -->|"Edit value"| n1
    n1 -->|"Verify with bank"| x0
    n1 -->|"Back"| x1
    n1 -->|"Back"| x2
    n1 -->|"Request failure"| n1
    n1 -->|"Challenge required"| n1
    n1 -->|"Contract required"| n2
    n1 -->|"Unsupported step"| n3
    n1 -->|"Session ended"| x3
    n0 -->|"Matching native token"| x0
    n2 -->|"Load bank terms"| n2
    n2 -->|"Toggle choice"| n2
    n2 -->|"Accept and continue"| x0
    n2 -->|"Back"| x1
    n2 -->|"Back"| x2
    n2 -->|"Request failure"| n2
    n2 -->|"Challenge required"| n0
    n2 -->|"Session ended"| x3
    n3 -->|"Session ended"| x3
    n3 -->|"Back"| x1
    n3 -->|"Back"| x1
    n3 -->|"Back"| x2
    n3 -->|"Back"| x2
    n3 -->|"Request failure"| n3
    n0 -->|"Challenge required"| n1
    n0 -->|"Challenge required"| n3
    n0 -->|"Open another journey"| n4
    n0 -->|"Open official channel"| n0
    n0 -->|"Dismiss feedback"| n0
    n1 -->|"Dismiss feedback"| n1
    n2 -->|"Dismiss feedback"| n2
    n3 -->|"Dismiss feedback"| n3
    n2 -->|"Contract required"| n2
    n2 -->|"Unsupported step"| n3
    n1 -->|"Challenge required"| n0
    n0 -->|"Request failure"| x4
    n0 -->|"Request failure"| x5
    n1 -->|"Request failure"| x4
    n1 -->|"Request failure"| x5
    n2 -->|"Request failure"| x4
    n2 -->|"Request failure"| x5
```

| Node | Reference |
| --- | --- |
| n0 | [auth-quote-challenge](#auth-quote-challenge) · [Manual challenge](ui/glossary.md#s-challenge) |
| n1 | [auth-quote-question](#auth-quote-question) · [Security question](ui/glossary.md#s-question) |
| n2 | [auth-quote-contract](#auth-quote-contract) · [Bank terms pending](ui/glossary.md#s-contract) |
| n3 | [auth-quote-unsupported](#auth-quote-unsupported) · [Unsupported authorization](ui/glossary.md#s-unsupported) |
| n4 | [auth-quote-token-help](#auth-quote-token-help) · [Native token help](ui/glossary.md#s-token-help); [Native token](native-token.md#behavior) |
| x0 | [own-transfer-review](transfers-and-payments.md#own-transfer-review) |
| x1 | [accounts-detail](accounts-and-history.md#accounts-detail) |
| x2 | [accounts-list](accounts-and-history.md#accounts-list) |
| x3 | [login-home](session-and-login.md#login-home) |
| x4 | [own-transfer](transfers-and-payments.md#own-transfer) |
| x5 | [own-transfer-general](transfers-and-payments.md#own-transfer-general) |
<!-- ui-diagram:authorize-quote:end -->



### authorize-submit

| State | Meaning | Layout |
| --- | --- | --- |
| <a id="auth-submit-challenge"></a>auth-submit-challenge | [Manual challenge](ui/glossary.md#s-challenge) | [operation-challenge](ui/layouts.md#operation-challenge) |
| <a id="auth-submit-question"></a>auth-submit-question | [Security question](ui/glossary.md#s-question) | [operation-challenge](ui/layouts.md#operation-challenge) |
| <a id="auth-submit-contract"></a>auth-submit-contract | [Bank terms pending](ui/glossary.md#s-contract) | [bank-contract](ui/layouts.md#bank-contract) |
| <a id="auth-submit-unsupported"></a>auth-submit-unsupported | [Unsupported authorization](ui/glossary.md#s-unsupported) | [operation-unsupported](ui/layouts.md#operation-unsupported) |
| <a id="auth-submit-token-help"></a>auth-submit-token-help | [Native token help](ui/glossary.md#s-token-help); [Native token](native-token.md#behavior) | — |

| From | Trigger | Element | Outcome | To |
| --- | --- | --- | --- | --- |
| auth-submit-challenge | [Edit value](ui/glossary.md#a-edit) | [operation-challenge-answer](ui/layouts.md#operation-challenge-answer) | [Challenge answer](ui/glossary.md#c-answer) | [auth-submit-challenge](#auth-submit-challenge) |
| auth-submit-challenge | [Verify with bank](ui/glossary.md#a-verify) | [operation-challenge-verify](ui/layouts.md#operation-challenge-verify) | [Bank challenge](ui/glossary.md#c-challenge) · [Bank quote](ui/glossary.md#c-quote); Exact current challenge accepted; renewed challenges, rejection, unsupported steps or unknown send outcomes use separate rows. Combined login requires both answers. | [own-transfer-result](transfers-and-payments.md#own-transfer-result) |
| auth-submit-challenge | [Back](ui/glossary.md#a-back) | [operation-challenge-back](ui/layouts.md#operation-challenge-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit. | [accounts-detail](accounts-and-history.md#accounts-detail) |
| auth-submit-challenge | [Back](ui/glossary.md#a-back) | [operation-challenge-back](ui/layouts.md#operation-challenge-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); General entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit. | [accounts-list](accounts-and-history.md#accounts-list) |
| auth-submit-challenge | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank challenge](ui/glossary.md#c-challenge); Only errors that leave this pending challenge current, such as read/delivery or local answer-validation failure. No cleared session, discarded pending request or possibly sent money outcome. | [auth-submit-challenge](#auth-submit-challenge) |
| auth-submit-challenge | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-submit-challenge](#auth-submit-challenge) |
| auth-submit-challenge | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-submit-contract](#auth-submit-contract) |
| auth-submit-challenge | [Unsupported step](ui/glossary.md#e-unsupported) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-submit-unsupported](#auth-submit-unsupported) |
| auth-submit-challenge | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| auth-submit-challenge | [Choose delivery](ui/glossary.md#a-delivery) | [operation-challenge-delivery](ui/layouts.md#operation-challenge-delivery) | [Code delivery](ui/glossary.md#c-delivery); choosing SMS/email saves it as the default for later eligible steps and requests one code for this selection. | [auth-submit-challenge](#auth-submit-challenge) |
| auth-submit-challenge | [Enable SMS assistance](ui/glossary.md#a-enable-sms) | [operation-challenge-enable-sms](ui/layouts.md#operation-challenge-enable-sms) | [SMS assistance](ui/glossary.md#c-sms); enable listening; verification remains explicit. | [auth-submit-challenge](#auth-submit-challenge) |
| auth-submit-challenge | [Resend code](ui/glossary.md#a-resend) | [operation-challenge-resend](ui/layouts.md#operation-challenge-resend) | [Code delivery](ui/glossary.md#c-delivery); invalidate older callbacks and request one code, without authorizing the operation. | [auth-submit-challenge](#auth-submit-challenge) |
| auth-submit-challenge | [Code filled](ui/glossary.md#e-autofill) | — | [Challenge answer](ui/glossary.md#c-answer) | [auth-submit-challenge](#auth-submit-challenge) |
| auth-submit-challenge | [System prompt canceled](ui/glossary.md#e-cancel-system) | — | [SMS assistance](ui/glossary.md#c-sms) · [Challenge answer](ui/glossary.md#c-answer) | [auth-submit-challenge](#auth-submit-challenge) |
| auth-submit-challenge | [Outcome unknown](ui/glossary.md#e-unknown) | — | [Money uncertainty marker](ui/glossary.md#c-marker); No automatic retry; received evidence remains visible if available. | [transfer-unknown](transfers-and-payments.md#transfer-unknown) |
| auth-submit-question | [Edit value](ui/glossary.md#a-edit) | [operation-challenge-answer](ui/layouts.md#operation-challenge-answer) | [Challenge answer](ui/glossary.md#c-answer) | [auth-submit-question](#auth-submit-question) |
| auth-submit-question | [Verify with bank](ui/glossary.md#a-verify) | [operation-challenge-verify](ui/layouts.md#operation-challenge-verify) | [Bank challenge](ui/glossary.md#c-challenge) · [Bank quote](ui/glossary.md#c-quote); Exact current challenge accepted; renewed challenges, rejection, unsupported steps or unknown send outcomes use separate rows. Combined login requires both answers. | [own-transfer-result](transfers-and-payments.md#own-transfer-result) |
| auth-submit-question | [Back](ui/glossary.md#a-back) | [operation-challenge-back](ui/layouts.md#operation-challenge-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit. | [accounts-detail](accounts-and-history.md#accounts-detail) |
| auth-submit-question | [Back](ui/glossary.md#a-back) | [operation-challenge-back](ui/layouts.md#operation-challenge-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); General entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit. | [accounts-list](accounts-and-history.md#accounts-list) |
| auth-submit-question | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank challenge](ui/glossary.md#c-challenge); Only errors that leave this pending challenge current, such as read/delivery or local answer-validation failure. No cleared session, discarded pending request or possibly sent money outcome. | [auth-submit-question](#auth-submit-question) |
| auth-submit-question | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-submit-question](#auth-submit-question) |
| auth-submit-question | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-submit-contract](#auth-submit-contract) |
| auth-submit-question | [Unsupported step](ui/glossary.md#e-unsupported) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-submit-unsupported](#auth-submit-unsupported) |
| auth-submit-question | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| auth-submit-question | [Outcome unknown](ui/glossary.md#e-unknown) | — | [Money uncertainty marker](ui/glossary.md#c-marker); No automatic retry; received evidence remains visible if available. | [transfer-unknown](transfers-and-payments.md#transfer-unknown) |
| auth-submit-challenge | [Matching native token](ui/glossary.md#e-native-code) | — | [Bank challenge](ui/glossary.md#c-challenge) · [Real-money confirmation](ui/glossary.md#c-confirm); Only exact matching SII-TOTP, once for the already owner-initiated request; no SMS autofill submission. | [own-transfer-result](transfers-and-payments.md#own-transfer-result) |
| auth-submit-contract | [Load bank terms](ui/glossary.md#a-load-terms) | [bank-contract-load](ui/layouts.md#bank-contract-load) | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-submit-contract](#auth-submit-contract) |
| auth-submit-contract | [Toggle choice](ui/glossary.md#a-toggle) | [bank-contract-agree](ui/layouts.md#bank-contract-agree) | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-submit-contract](#auth-submit-contract) |
| auth-submit-contract | [Accept and continue](ui/glossary.md#a-accept) | [bank-contract-accept](ui/layouts.md#bank-contract-accept) | [Bank contract](ui/glossary.md#c-bank-terms) · [Bank challenge](ui/glossary.md#c-challenge); Reading gate and checkbox required; successful signature resumes the exact interrupted endpoint. Only a successful replay reaches this destination; renewed authorization, definitive rejection and uncertain money use separate rows. | [own-transfer-result](transfers-and-payments.md#own-transfer-result) |
| auth-submit-contract | [Back](ui/glossary.md#a-back) | [bank-contract-back](ui/layouts.md#bank-contract-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit. | [accounts-detail](accounts-and-history.md#accounts-detail) |
| auth-submit-contract | [Back](ui/glossary.md#a-back) | [bank-contract-back](ui/layouts.md#bank-contract-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); General entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit. | [accounts-list](accounts-and-history.md#accounts-list) |
| auth-submit-contract | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank contract](ui/glossary.md#c-bank-terms); Terms-load or signature-record failure before replay keeps the pending contract; no preflight/submission replay occurs. | [auth-submit-contract](#auth-submit-contract) |
| auth-submit-contract | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-submit-challenge](#auth-submit-challenge) |
| auth-submit-contract | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker); Parent idle/session closure clears private memory. In-flight or possibly sent money retains durable uncertainty; transfer request exceptions may remain visible until parent closure. | [login-home](session-and-login.md#login-home) |
| auth-submit-unsupported | [Session ended](ui/glossary.md#e-expired) | — | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); parent idle/session closure discards the pending surface and private context, returns to signed-out home with any session notice, and retains any durable money uncertainty without acknowledgment or replay. | [login-home](session-and-login.md#login-home) |
| auth-submit-unsupported | [Back](ui/glossary.md#a-back) | [operation-unsupported-back](ui/layouts.md#operation-unsupported-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit; only while the originating [bank session](ui/glossary.md#c-session) remains current. | [accounts-detail](accounts-and-history.md#accounts-detail) |
| auth-submit-unsupported | [Back](ui/glossary.md#a-back) | [operation-unsupported-return](ui/layouts.md#operation-unsupported-return) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit; body return enabled only when no [bank request is pending](ui/glossary.md#s-busy), and only while the originating [bank session](ui/glossary.md#c-session) remains current. | [accounts-detail](accounts-and-history.md#accounts-detail) |
| auth-submit-unsupported | [Back](ui/glossary.md#a-back) | [operation-unsupported-back](ui/layouts.md#operation-unsupported-back) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); General entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit; only while the originating [bank session](ui/glossary.md#c-session) remains current. | [accounts-list](accounts-and-history.md#accounts-list) |
| auth-submit-unsupported | [Back](ui/glossary.md#a-back) | [operation-unsupported-return](ui/layouts.md#operation-unsupported-return) | [Bank session](ui/glossary.md#c-session) · [Money uncertainty marker](ui/glossary.md#c-marker) · [Invoking context](ui/glossary.md#c-return-context); General entry: leave authorization without a completed result; restore retained account surface. Keep any unresolved money marker and never replay on exit; body return enabled only when no [bank request is pending](ui/glossary.md#s-busy), and only while the originating [bank session](ui/glossary.md#c-session) remains current. | [accounts-list](accounts-and-history.md#accounts-list) |
| auth-submit-unsupported | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank challenge](ui/glossary.md#c-challenge); Only an error that retains this same unsupported authorization and current [bank session](ui/glossary.md#c-session). | [auth-submit-unsupported](#auth-submit-unsupported) |
| auth-submit-challenge | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge); Question-only metadata with readable prompt. | [auth-submit-question](#auth-submit-question) |
| auth-submit-challenge | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge); Unsupported mechanism or absent required question content. | [auth-submit-unsupported](#auth-submit-unsupported) |
| auth-submit-challenge | [Open another journey](ui/glossary.md#a-other) | [operation-challenge-help](ui/layouts.md#operation-challenge-help) | Only without confirmed active [local token status](ui/glossary.md#c-token-status). [Native token help](ui/glossary.md#c-token-help); opens native token management when supplied by host, otherwise explanatory dialog; closing returns to the pending challenge without replay.| [auth-submit-token-help](#auth-submit-token-help) |
| auth-submit-challenge | [Open official channel](ui/glossary.md#a-portal) | [operation-challenge-official](ui/layouts.md#operation-challenge-official) | [Journey boundary](ui/glossary.md#c-boundary); Only if unsupported delivery choices exist; failed browser launch shows transient Android Toast [feedback](ui/glossary.md#c-feedback) without app acknowledgment, preserving the current challenge. | [auth-submit-challenge](#auth-submit-challenge) |
| auth-submit-challenge | [Dismiss feedback](ui/glossary.md#a-ack-error) | [operation-challenge-feedback](ui/layouts.md#operation-challenge-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [auth-submit-challenge](#auth-submit-challenge) |
| auth-submit-question | [Dismiss feedback](ui/glossary.md#a-ack-error) | [operation-challenge-feedback](ui/layouts.md#operation-challenge-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [auth-submit-question](#auth-submit-question) |
| auth-submit-contract | [Dismiss feedback](ui/glossary.md#a-ack-error) | [bank-contract-feedback](ui/layouts.md#bank-contract-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [auth-submit-contract](#auth-submit-contract) |
| auth-submit-unsupported | [Dismiss feedback](ui/glossary.md#a-ack-error) | [operation-unsupported-feedback](ui/layouts.md#operation-unsupported-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [auth-submit-unsupported](#auth-submit-unsupported) |
| auth-submit-contract | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-submit-contract](#auth-submit-contract) |
| auth-submit-contract | [Unsupported step](ui/glossary.md#e-unsupported) | — | [Bank challenge](ui/glossary.md#c-challenge) | [auth-submit-unsupported](#auth-submit-unsupported) |
| auth-submit-contract | [Outcome unknown](ui/glossary.md#e-unknown) | — | [Money uncertainty marker](ui/glossary.md#c-marker) | [transfer-unknown](transfers-and-payments.md#transfer-unknown) |
| auth-submit-question | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge); renewed bank metadata is routed afresh. | [auth-submit-challenge](#auth-submit-challenge) |
| auth-submit-challenge | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback); Account-scoped entry: definitive answer/replay rejection or definitively unsent replay discards the pending request and restores the original draft/source mode. Possibly sent money follows unknown outcome instead. | [own-transfer](transfers-and-payments.md#own-transfer) |
| auth-submit-challenge | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback); General entry: definitive answer/replay rejection or definitively unsent replay discards the pending request and restores the original draft/source mode. Possibly sent money follows unknown outcome instead. | [own-transfer-general](transfers-and-payments.md#own-transfer-general) |
| auth-submit-question | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback); Account-scoped entry: definitive answer/replay rejection or definitively unsent replay discards the pending request and restores the original draft/source mode. Possibly sent money follows unknown outcome instead. | [own-transfer](transfers-and-payments.md#own-transfer) |
| auth-submit-question | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback); General entry: definitive answer/replay rejection or definitively unsent replay discards the pending request and restores the original draft/source mode. Possibly sent money follows unknown outcome instead. | [own-transfer-general](transfers-and-payments.md#own-transfer-general) |
| auth-submit-contract | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank contract](ui/glossary.md#c-bank-terms) · [Invoking context](ui/glossary.md#c-return-context); Account-scoped entry: signature recorded successfully, then exact submission replay definitively rejected (or definitively unsent); pending request is discarded and the original draft/source mode returns. Possibly sent money follows unknown outcome instead. | [own-transfer](transfers-and-payments.md#own-transfer) |
| auth-submit-contract | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Bank contract](ui/glossary.md#c-bank-terms) · [Invoking context](ui/glossary.md#c-return-context); General entry: signature recorded successfully, then exact submission replay definitively rejected (or definitively unsent); pending request is discarded and the original draft/source mode returns. Possibly sent money follows unknown outcome instead. | [own-transfer-general](transfers-and-payments.md#own-transfer-general) |

<!-- ui-diagram:authorize-submit:start -->
```mermaid
flowchart TD
    n0["Manual challenge"]
    n1["Security question"]
    n2["Bank terms pending"]
    n3["Unsupported authorization"]
    n4["Native token help"]
    x0["Bank result received"]
    x1["Account selected"]
    x2["Accounts ready"]
    x3["Signed out"]
    x4["Result unresolved"]
    x5["Account-scoped draft"]
    x6["General transfer draft"]
    n0 -->|"Edit value"| n0
    n0 -->|"Verify with bank"| x0
    n0 -->|"Back"| x1
    n0 -->|"Back"| x2
    n0 -->|"Request failure"| n0
    n0 -->|"Challenge required"| n0
    n0 -->|"Contract required"| n2
    n0 -->|"Unsupported step"| n3
    n0 -->|"Session ended"| x3
    n0 -->|"Choose delivery"| n0
    n0 -->|"Enable SMS assistance"| n0
    n0 -->|"Resend code"| n0
    n0 -->|"Code filled"| n0
    n0 -->|"System prompt canceled"| n0
    n0 -->|"Outcome unknown"| x4
    n1 -->|"Edit value"| n1
    n1 -->|"Verify with bank"| x0
    n1 -->|"Back"| x1
    n1 -->|"Back"| x2
    n1 -->|"Request failure"| n1
    n1 -->|"Challenge required"| n1
    n1 -->|"Contract required"| n2
    n1 -->|"Unsupported step"| n3
    n1 -->|"Session ended"| x3
    n1 -->|"Outcome unknown"| x4
    n0 -->|"Matching native token"| x0
    n2 -->|"Load bank terms"| n2
    n2 -->|"Toggle choice"| n2
    n2 -->|"Accept and continue"| x0
    n2 -->|"Back"| x1
    n2 -->|"Back"| x2
    n2 -->|"Request failure"| n2
    n2 -->|"Challenge required"| n0
    n2 -->|"Session ended"| x3
    n3 -->|"Session ended"| x3
    n3 -->|"Back"| x1
    n3 -->|"Back"| x1
    n3 -->|"Back"| x2
    n3 -->|"Back"| x2
    n3 -->|"Request failure"| n3
    n0 -->|"Challenge required"| n1
    n0 -->|"Challenge required"| n3
    n0 -->|"Open another journey"| n4
    n0 -->|"Open official channel"| n0
    n0 -->|"Dismiss feedback"| n0
    n1 -->|"Dismiss feedback"| n1
    n2 -->|"Dismiss feedback"| n2
    n3 -->|"Dismiss feedback"| n3
    n2 -->|"Contract required"| n2
    n2 -->|"Unsupported step"| n3
    n2 -->|"Outcome unknown"| x4
    n1 -->|"Challenge required"| n0
    n0 -->|"Request failure"| x5
    n0 -->|"Request failure"| x6
    n1 -->|"Request failure"| x5
    n1 -->|"Request failure"| x6
    n2 -->|"Request failure"| x5
    n2 -->|"Request failure"| x6
```

| Node | Reference |
| --- | --- |
| n0 | [auth-submit-challenge](#auth-submit-challenge) · [Manual challenge](ui/glossary.md#s-challenge) |
| n1 | [auth-submit-question](#auth-submit-question) · [Security question](ui/glossary.md#s-question) |
| n2 | [auth-submit-contract](#auth-submit-contract) · [Bank terms pending](ui/glossary.md#s-contract) |
| n3 | [auth-submit-unsupported](#auth-submit-unsupported) · [Unsupported authorization](ui/glossary.md#s-unsupported) |
| n4 | [auth-submit-token-help](#auth-submit-token-help) · [Native token help](ui/glossary.md#s-token-help); [Native token](native-token.md#behavior) |
| x0 | [own-transfer-result](transfers-and-payments.md#own-transfer-result) |
| x1 | [accounts-detail](accounts-and-history.md#accounts-detail) |
| x2 | [accounts-list](accounts-and-history.md#accounts-list) |
| x3 | [login-home](session-and-login.md#login-home) |
| x4 | [transfer-unknown](transfers-and-payments.md#transfer-unknown) |
| x5 | [own-transfer](transfers-and-payments.md#own-transfer) |
| x6 | [own-transfer-general](transfers-and-payments.md#own-transfer-general) |
<!-- ui-diagram:authorize-submit:end -->




## Entry Points

- [AutomaticBankCode.kt](../app/src/main/java/com/santacruz/modern/ui/AutomaticBankCode.kt)
- [BankSmsCodeReader.kt](../app/src/main/java/com/santacruz/modern/ui/BankSmsCodeReader.kt)
- [BankSmsCode.kt](../app/src/main/java/com/santacruz/modern/data/BankSmsCode.kt)
- [SmsSettings.kt](../app/src/main/java/com/santacruz/modern/ui/SmsSettings.kt)
- [MobileBankClient.kt](../app/src/main/java/com/santacruz/modern/network/MobileBankClient.kt)
- [LivePayments.kt](../app/src/main/java/com/santacruz/modern/network/LivePayments.kt)
- [Extended authentication evidence](../research/API-AUTH-EXTENDED.md)

## Subfeatures

### Current challenge identity

An opaque local episode key survives delivery-ID changes but changes when the
actual challenge renews. Session/generation checks discard callbacks for old
challenges, canceled operations, replaced selections and logout.

### System autofill boundary

Android's configured autofill service owns SMS-code recognition and any suggestion
UI. Support is not guaranteed on every phone. This app exposes only the current
OTP node; password/username fields remain excluded. Closing/replacing a challenge
removes its node. No SMS body enters through keyboard/service autofill. User Consent supplies one approved message transiently; it is parsed conservatively for a bank code and never retained or logged.

## Invariants

- System SMS autofill never submits a verification request; Verify is explicit.
- Transfer/payment review, real-money confirmation, beneficiary/card confirmation
  and independent uncertainty guards remain enforced.
- Code delivery is bounded by current bank eligibility; no automatic resend occurs.
- Language changes and opening token help never restart authentication or writes.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Recognize bank-marked codes without confusing account numbers or unrelated messages.

#### Test cases

- Numeric fragments of alphanumeric bank codes cannot be submitted: app/src/test/java/com/santacruz/modern/data/BankSmsCodeTest.kt:rejectsNumericFragmentsOfAlphanumericCodes
- Bank names/accents are recognized and unrelated or ambiguous codes rejected: app/src/test/java/com/santacruz/modern/data/BankSmsCodeTest.kt:recognizesBankNameAndSpanishAccents,ignoresOtherBanksAndOrdinaryNotifications,rejectsAmbiguousAndUnsupportedCodes,labeledCodeIsDistinctFromAccountOrPhoneNumbers

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Verify exact challenge replay, separate answers, delivery eligibility and contract consent.

#### Test cases

- Login retains opaque challenge data and separate combined answers: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:otpReplaysExactOriginalEndpointPreservesOpaqueBankChallenge,combinedChallengeMetadataAndAnswersRemainSeparate,combinedValidationDoesNotSendIncompleteAnswersOrDiscardChallenge
- Invented delivery and unknown mechanisms never make send requests: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:inventedOrContactSpecificDeliveryCannotCallBankSendEndpoint,unknownChallengeMechanismCannotGuessAnswerOrSendToken
- Preflight replay cannot submit funds and contracts require actual signature evidence: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:preflightChallengeReplaysPreflightRatherThanSubmittingFunds,contractRequiresActualTermsExplicitAcceptanceAndSuccessfulSignatureRecord,missingTermsOrRejectedContractSignatureNeverReplaysTransfer
- Delivery updates opaque IDs without silently replaying money: app/src/test/java/com/santacruz/modern/network/LivePaymentsTest.kt:deliveredCodeUpdatesIdsPreservesOpaqueChallengeAndReplaysOnlyOnAnswer,codeMediaCannotSurviveCancelOrAnotherChallengeEvenWithIdenticalIds

### presentation-unit (locale, formatting and presentation helpers)

#### Description

The coordinator needs Compose lifecycle and Android autofill; no independent
JVM presentation helper contract belongs to this feature.

#### Status

Not covered

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Exercise automatic/manual transitions, current-episode isolation and reviewed operations.

#### Test cases

- Early SMS consent waits for the current field without pre-approval authorization; expired/replaced requests cannot migrate: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:earlySmsConsentWaitsForItsFieldAndCannotAuthorizeBeforeApproval,expiredOrReplacedSmsConsentCannotMoveToAnotherChallenge
- Assistance toggles rebind only an empty field and preserve manual Verify: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:smsAssistanceToggleRebindsOnlyAnEmptyCurrentField

- Suspended Android listener startup cannot cancel or duplicate a pending bank SMS delivery: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:delayedSmsListenerDoesNotCancelTheSingleBankDelivery

- Bank-offered channels retain explicit entry, one delivery and stale-callback rejection: app/src/androidTest/java/com/santacruz/modern/AutomaticBankCodeTest.kt:savedChannelRequestsDeliveryOnceAndAlwaysKeepsManualEntry,absentOrUnsupportedChannelsNeverInventDelivery,switchingChallengeDiscardsOldDeliveryCompletion,directSmsHasEditableEntryWithoutSendingOrReadingSms,directSmsAssistanceDoesNotDependOnTheOptionalAlternativesRead,chosenEmailBecomesDefaultForTheNextActivationAndLogin,directSmsDoesNotDuplicateDeliveryEvenWhenBankOffersMethods,resendAdvancesAttemptAndIgnoresOldCompletionWithoutReplacingChallenge
- Getting-code choices persist across coordinator recreation and later steps, preserve bank eligibility and rejection gates, and survive enabling assistance: app/src/androidTest/java/com/santacruz/modern/AutomaticBankCodeTest.kt:firstChoiceRequestsCodeAndNextOperationUsesItAutomatically,savedEmailRequestsDeliveryForAnOperationEvenWhenTokenIsOffered,operationWithoutSavedChannelKeepsTokenEntryWithoutRequestingDelivery,unavailableSavedEmailFallsBackWithoutChangingThePreference,enablingSmsAssistancePreservesChosenEmail,rejectedAttemptDoesNotAutomaticallySendSavedEmail
- System OTP autofill never overwrites manual input or fills stale/disabled fields: app/src/androidTest/java/com/santacruz/modern/BankSmsCodeReaderTest.kt:systemOtpFillsVisibleFieldWithoutSubmittingOrOverwritingManualInput,staleScopeDisabledFieldAndMalformedCodesCannotFill
- Login and combined questions require explicit verification after autofill: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:systemSmsAutofillRequiresExplicitLoginVerification,systemSmsAutofillKeepsCombinedQuestionAndWaitsForVerify,rememberedSmsChannelRequestsDeliveryThenWaitsForExplicitVerification,manualFallbackNeverOverwritesOrAutomaticallySubmitsEnteredCode
- Reviewed transfers/payments require Verify after autofill and retain uncertain outcomes: app/src/androidTest/java/com/santacruz/modern/AutomaticOperationCodeTest.kt:transferRetainsExplicitReviewThenFillsSmsAndWaitsForVerify,paymentRetainsExplicitReviewThenFillsSmsAndWaitsForVerify,uncertainExplicitAnswerKeepsMoneyGuardWithoutRetry
- Startup and Settings never request SMS permissions: app/src/androidTest/java/com/santacruz/modern/SmsPermissionFlowTest.kt:launchAndSettingsNeverRequestBroadSmsPermission

- Operation contract instructions and consent labels remain readable before explicit acceptance: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:bankContractInstructionsRemainReadableBeforeExplicitAcceptance

## Test Generation Notes

Use fictitious bank transports and injected system autofill callbacks. Do not read
or insert SMS messages. These tests establish safe field filling and explicit
submission, not whether a particular phone's autofill service recognizes bank SMS.
