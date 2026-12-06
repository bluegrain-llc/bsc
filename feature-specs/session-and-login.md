# Session and Login

## Summary

Enter the independent banking client through versioned consent and bank-controlled
personal authentication. Optional biometric saved login unlocks credentials;
only the bank can establish an authenticated, trusted-device session.

## Behavior

Normal launch opens the independent-app notice until the current terms have been
opened, explicitly accepted and successfully saved. Opening or dismissing terms
alone grants nothing. Acceptance is versioned, independent of language. After acceptance, first banking use asks whether to enable SMS assistance. This
choice is persisted independently from terms. Declining continues to bank login.
Enabled assistance uses Android’s one-message User Consent, without broad SMS
permissions or inbox access. After message approval an SMS-only login or Token BSC activation step can continue automatically once. Security questions, unlinking, transfers, payments and other changes retain explicit verification. Keyboard autofill alone never submits. Manual entry remains available. Normal launch opens the live home even if a demo session was previously stored.
The normal configured home has one bank identity in its integrated forest-green welcome; its root toolbar has no duplicate logo or Back arrow. It presents the welcome above the primary Log in
action and optional other-account action. Token status and setup/recovery appear below the account catalogue and shortcuts after login, without a login-time warning modal. The three regions
are measured to center the complete action group within the content viewport,
reserving space for the bank-name heading and independent-app explanation. Content that exceeds the viewport scrolls at its natural text size. The account-home token notice retains its existing disclosure and help action; expanding it makes no bank request. Signed-out home and missing-configuration entry have no token notice or login shortcut.
The explicit Set up Token BSC action in Settings or bank-verification help opens the same manual/saved-access entry when sign-in is needed or reveals a pending bank challenge. Trusted authentication returns to token management, loading the actual contract automatically for new or bank-reconciled seedless setup; cancelling manual entry cancels that return. Startup alone never prompts or submits login. Normal login returns to accounts even when token recovery is pending. A confirmed local token hides setup/help on authenticated home. Settings alone shows status/revocation; local phase presentation neither discloses the owner nor grants bank authentication.
Fresh trusted login also retains the optional bank enrollment status, bound to
the token attempt ID/phase read before login began. Native token recovery can
use an explicit negative bank status for a seedless interrupted attempt after
renewed contract consent; it never infers absence from an omitted flag or reuses
older status for a newer attempt. Saved confirmation recovery needs the same
fresh-login binding and an explicit confirmation action. Neither login nor
opening recovery creates, confirms or unlinks a token by itself.

Without saved access, tapping opens a secure, scrollable username/password/Remember login dialog without biometrics or a
bank request. A compact forest header retains the building identity and cancellation; a rounded theme-aware form sheet places the credentials and primary action before recovery and expandable security information. The complete dialog scrolls at natural text size, including with the keyboard visible. With saved access, the primary action names the bound username
when its preview is available, otherwise uses a generic login label, and
explicitly requests biometric unlock, then submits login once on approval. A
separate other-account action opens blank manual entry with remembering off.
Closing the dialog discards manual secrets; launch alone never prompts or logs in.
The normal configured signed-out home presents a passive Banco Santa Cruz
welcome above the action group, with any status feedback and the independent-app
explanation in the supporting region below. The bank-name heading and explanation
wrap at large text sizes and never start requests or biometrics. The welcome is
absent from missing-configuration, FAQ, pending challenge/setup and authenticated
views; it adds no step to login.

Manual login uses the actual bank transport. With no saved access and strong
biometrics available, remembering username/password defaults on; it can be
unchecked. Saving requires approval of the system biometric prompt before bank
login. Saved credentials are the approved input, not proof of bank acceptance.
Biometric approval submits normal bank login once. Cancellation, lockout and
unavailable biometrics open manual entry retaining the username, with an empty
editable password and remembering off; no bank request occurs on those failures.

An APK without bank connection configuration blocks login and biometric unlock
before any bank request. It explains that a configured version must be installed;
reopening the same unconfigured APK is not offered as a fix.

A login response may require a question/token, device enrollment, waiting for
approval, a bank contract, a required password change or initial security questions. Provisional sessions cannot read private
accounts. Successful authentication clears delivery-method lookup errors from the
completed challenge, including after later account refreshes. Device enrollment is
explicit, cooldowns stay pending, and approval
checks only continue after actual bank confirmation. Follow
[bank-authorization](bank-authorization.md) for challenge handling.

SEC-0003 terms load with the pending session; actual reading and explicit acceptance
precede bank signature and replay. Required password changes collect current/new/
confirmation values and remove remembered old access before sending. Initial
security-question setup loads the bank catalogue, requires five distinct choices
and reviewed nonblank answers. Neither setup flow grants private access: bank
acknowledgment returns to fresh login and device validation. Unknown setup writes
cannot replay automatically. Secrets remain memory-only; answers are masked even
on review. The recovery action opens the official password-reset page directly.

Authenticated data and bank tokens remain in memory. Idle expiry uses monotonic
elapsed time including deep sleep and the bank's timeout. Resuming or interacting
checks the existing deadline before renewing it; an expired session requires fresh
login even when its coroutine delay has not run. Logout attempts bank revocation
once, clears local session/challenge/private state even on failure, and reports incomplete
remote closure. Late responses cannot resurrect a logged-out session. Saved
biometric login remains until explicitly removed; uncertainty markers and token
vaults follow their own recovery contracts. The deferred home token-status
check cannot hide recognized global session expiry/closure as enrollment
unavailability: existing parent closure removes private UI and presents the
actual session message while retaining the money marker. Token-specific
eligibility failures remain local Unavailable status.

The credential dialog respects system-bar and keyboard safe insets. At narrow widths and enlarged text, recovery and the security disclosure remain reachable by scrolling rather than ending behind Android navigation.

## User Flows

### login

| State | Meaning | Layout |
| --- | --- | --- |
| <a id="login-notice"></a>login-notice | [Consent required](ui/glossary.md#s-notice) | [notice](ui/layouts.md#notice) |
| <a id="login-terms"></a>login-terms | [Reading app terms](ui/glossary.md#s-terms) | [app-terms](ui/layouts.md#app-terms) |
| <a id="login-sms"></a>login-sms | [SMS choice required](ui/glossary.md#s-sms-choice) | [sms-choice](ui/layouts.md#sms-choice) |
| <a id="login-home"></a>login-home | [Signed out](ui/glossary.md#s-signed-out) | [signed-out](ui/layouts.md#signed-out) |
| <a id="login-blocked"></a>login-blocked | [Configuration missing](ui/glossary.md#s-blocked) | [signed-out](ui/layouts.md#signed-out) |
| <a id="login-blocked-faq"></a>login-blocked-faq | [Blocked FAQ requested](ui/glossary.md#s-blocked-faq) | [signed-out](ui/layouts.md#signed-out) |
| <a id="login-exit"></a>login-exit | [Activity finished](ui/glossary.md#s-exited); [Session and entry lifecycle](session-and-login.md#behavior) | — |
| <a id="login-entry"></a>login-entry | [Entering credentials](ui/glossary.md#s-credentials) | [credentials](ui/layouts.md#credentials) |
| <a id="login-biometric"></a>login-biometric | [Biometric approval pending](ui/glossary.md#s-biometric) | [biometric](ui/layouts.md#biometric) |
| <a id="login-recovery"></a>login-recovery | [Official password recovery](ui/glossary.md#s-recovery); [Official recovery](session-and-login.md#behavior) | — |
| <a id="login-setup"></a>login-setup | [Enrollment and required setup](ui/glossary.md#s-enrollment); [Enrollment, approval and required setup](session-and-login.md#behavior) | — |
| <a id="login-privacy"></a>login-privacy | [Privacy information](ui/glossary.md#s-privacy); [Privacy information](language-and-accessibility.md#behavior) | — |
| <a id="login-settings"></a>login-settings | [Settings and public FAQ](ui/glossary.md#s-settings); [Language/settings and public FAQ](language-and-accessibility.md#behavior) | — |

| From | Trigger | Element | Outcome | To |
| --- | --- | --- | --- | --- |
| login-notice | [Open terms](ui/glossary.md#a-open-terms) | [notice-terms](ui/layouts.md#notice-terms) | [Independent-app consent](ui/glossary.md#c-consent) | [login-terms](#login-terms) |
| login-terms | [Back](ui/glossary.md#a-back) | [app-terms-return](ui/layouts.md#app-terms-return) | [Independent-app consent](ui/glossary.md#c-consent); body Return closes terms, retaining the opened gate and current checkbox value; it never checks acceptance or grants banking access. | [login-notice](#login-notice) |
| login-terms | [Back](ui/glossary.md#a-back) | [app-terms-back](ui/layouts.md#app-terms-back) | [Independent-app consent](ui/glossary.md#c-consent); top-bar or system Back closes terms, retaining the opened gate and current checkbox value; initially unchecked acceptance stays unchecked and banking remains blocked. | [login-notice](#login-notice) |
| login-notice | [Toggle choice](ui/glossary.md#a-toggle) | [notice-agree](ui/layouts.md#notice-agree) | [Independent-app consent](ui/glossary.md#c-consent) | [login-notice](#login-notice) |
| login-notice | [Choose language](ui/glossary.md#a-language) | [notice-language](ui/layouts.md#notice-language) | [Language](ui/glossary.md#c-language) | [login-notice](#login-notice) |
| login-notice | [Open privacy](ui/glossary.md#a-privacy) | [notice-privacy](ui/layouts.md#notice-privacy) | [Privacy policy](ui/glossary.md#c-privacy) | [login-privacy](#login-privacy) |
| login-notice | [Accept and continue](ui/glossary.md#a-accept) | [notice-continue](ui/layouts.md#notice-continue) | [Independent-app consent](ui/glossary.md#c-consent) · [SMS assistance](ui/glossary.md#c-sms); Terms opened, acceptance checked and saved; assistance choice not yet persisted. | [login-sms](#login-sms) |
| login-notice | [Accept and continue](ui/glossary.md#a-accept) | [notice-continue](ui/layouts.md#notice-continue) | [Independent-app consent](ui/glossary.md#c-consent) · [SMS assistance](ui/glossary.md#c-sms); Terms opened, acceptance checked and saved; assistance choice already persisted. | [login-home](#login-home) |
| login-notice | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) · [Independent-app consent](ui/glossary.md#c-consent); failed acceptance save shows a passive inline error; Continue retries with terms opened and acceptance checked. No consent is granted on failure. | [login-notice](#login-notice) |
| login-notice | [Launch](ui/glossary.md#e-launch) | — | [Independent-app consent](ui/glossary.md#c-consent) · [SMS assistance](ui/glossary.md#c-sms); Current terms already accepted and assistance choice unset. | [login-sms](#login-sms) |
| login-notice | [Launch](ui/glossary.md#e-launch) | — | [Independent-app consent](ui/glossary.md#c-consent) · [SMS assistance](ui/glossary.md#c-sms); Current terms accepted and assistance already chosen. | [login-home](#login-home) |
| login-sms | [Enable SMS assistance](ui/glossary.md#a-enable-sms) | [sms-choice-enable](ui/layouts.md#sms-choice-enable) | [SMS assistance](ui/glossary.md#c-sms); only after the synchronous preference save succeeds; this surface supplies no caught storage-error feedback or recovery control. | [login-home](#login-home) |
| login-sms | [Use manual codes](ui/glossary.md#a-skip-sms) | [sms-choice-manual](ui/layouts.md#sms-choice-manual) | [SMS assistance](ui/glossary.md#c-sms); only after the synchronous preference save succeeds; this surface supplies no caught storage-error feedback or recovery control. | [login-home](#login-home) |
| login-sms | [Launch](ui/glossary.md#e-launch) | — | [SMS assistance](ui/glossary.md#c-sms); Current terms accepted and assistance already chosen. | [login-home](#login-home) |
| login-home | [Open login](ui/glossary.md#a-open-login) | [signed-out-login](ui/layouts.md#signed-out-login) | [Credentials](ui/glossary.md#c-credentials); no saved access; opens manual entry without a bank request. | [login-entry](#login-entry) |
| login-home | [Unlock saved access](ui/glossary.md#a-biometric) | [signed-out-login](ui/layouts.md#signed-out-login) | [Saved access](ui/glossary.md#c-saved); explicit primary login tap with saved access starts biometrics. | [login-biometric](#login-biometric) |
| login-home | [Open login](ui/glossary.md#a-open-login) | [signed-out-another-account](ui/layouts.md#signed-out-another-account) | [Credentials](ui/glossary.md#c-credentials); other-account choice opens blank manual entry with remembering off. | [login-entry](#login-entry) |
| login-home | [Launch](ui/glossary.md#e-launch) | — | [Connection configuration](ui/glossary.md#c-config) | [login-blocked](#login-blocked) |
| login-blocked | [Launch](ui/glossary.md#e-launch) | — | [Connection configuration](ui/glossary.md#c-config); This installed APK still has no configured integration. | [login-blocked](#login-blocked) |
| login-home | [Open settings](ui/glossary.md#a-settings) | [signed-out-settings](ui/layouts.md#signed-out-settings) | [SMS assistance](ui/glossary.md#c-sms) | [login-settings](#login-settings) |
| login-home | [Open FAQ](ui/glossary.md#a-faq) | [signed-out-faq](ui/layouts.md#signed-out-faq) | [Journey boundary](ui/glossary.md#c-boundary) | [login-settings](#login-settings) |
| login-entry | [Edit value](ui/glossary.md#a-edit) | [credentials-username](ui/layouts.md#credentials-username) | [Credentials](ui/glossary.md#c-credentials) | [login-entry](#login-entry) |
| login-entry | [Edit value](ui/glossary.md#a-edit) | [credentials-password](ui/layouts.md#credentials-password) | [Credentials](ui/glossary.md#c-credentials) | [login-entry](#login-entry) |
| login-entry | [Change password display](ui/glossary.md#a-password) | [credentials-password-display](ui/layouts.md#credentials-password-display) | [Credentials](ui/glossary.md#c-credentials) | [login-entry](#login-entry) |
| login-entry | [Toggle choice](ui/glossary.md#a-toggle) | [credentials-remember](ui/layouts.md#credentials-remember) | [Remember login](ui/glossary.md#c-remember) | [login-entry](#login-entry) |
| login-entry | [Forget saved access](ui/glossary.md#a-forget) | [credentials-forget](ui/layouts.md#credentials-forget) | [Saved access](ui/glossary.md#c-saved); successful removal records passive [request feedback](ui/glossary.md#c-feedback), retained on home after closing the credential dialog; no bank login. | [login-entry](#login-entry) |
| login-entry | [Recover access](ui/glossary.md#a-recover) | [credentials-recover](ui/layouts.md#credentials-recover) | [Journey boundary](ui/glossary.md#c-boundary); browser opens the official reset page; retain the invoking credential dialog. | [login-recovery](#login-recovery) |
| login-entry | [Recover access](ui/glossary.md#a-recover) | [credentials-recover](ui/layouts.md#credentials-recover) | [Request feedback](ui/glossary.md#c-feedback) · [Invoking context](ui/glossary.md#c-return-context); browser launch failure shows a transient Android Toast with no app acknowledgment; credentials remain open and no bank request occurs. | [login-entry](#login-entry) |
| login-entry | [Toggle choice](ui/glossary.md#a-toggle) | [credentials-security-toggle](ui/layouts.md#credentials-security-toggle) | [Login security information](ui/glossary.md#c-login-security); local disclosure only, no biometric prompt or bank request. | [login-entry](#login-entry) |
| login-entry | [Back](ui/glossary.md#a-back) | [credentials-cancel](ui/layouts.md#credentials-cancel) | [Credentials](ui/glossary.md#c-credentials) | [login-home](#login-home) |
| login-entry | [Submit login](ui/glossary.md#a-login) | [credentials-login](ui/layouts.md#credentials-login) | [Remember login](ui/glossary.md#c-remember); Remembering/saved selection requires biometric approval first. | [login-biometric](#login-biometric) |
| login-entry | [Submit login](ui/glossary.md#a-login) | [credentials-login](ui/layouts.md#credentials-login) | [Bank session](ui/glossary.md#c-session); Only manual login with remembering disabled; advance after actual trusted bank authentication. A read failure may leave the authenticated accounts surface with feedback. | [accounts](accounts-and-history.md#accounts) |
| login-entry | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) | [login-entry](#login-entry) |
| login-entry | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [authorize-login](bank-authorization.md#authorize-login) |
| login-entry | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-login-contract](bank-authorization.md#auth-login-contract) |
| login-entry | [Enrollment or setup required](ui/glossary.md#e-enrollment) | — | [Journey boundary](ui/glossary.md#c-boundary) | [login-setup](#login-setup) |
| login-biometric | [System prompt canceled](ui/glossary.md#e-cancel-system) | — | [Credentials](ui/glossary.md#c-credentials); open manual entry with retained username, empty editable password and remembering off; no bank request. | [login-entry](#login-entry) |
| login-biometric | [System prompt approved](ui/glossary.md#e-approve-system) | — | [Bank session](ui/glossary.md#c-session); Save/unlock approved; submit login once, advance only after trusted bank authentication. | [accounts](accounts-and-history.md#accounts) |
| login-biometric | [Request failure](ui/glossary.md#e-error) | — | [Request feedback](ui/glossary.md#c-feedback) | [login-entry](#login-entry) |
| login-biometric | [Challenge required](ui/glossary.md#e-challenge) | — | [Bank challenge](ui/glossary.md#c-challenge) | [authorize-login](bank-authorization.md#authorize-login) |
| login-biometric | [Contract required](ui/glossary.md#e-contract) | — | [Bank contract](ui/glossary.md#c-bank-terms) | [auth-login-contract](bank-authorization.md#auth-login-contract) |
| login-biometric | [Enrollment or setup required](ui/glossary.md#e-enrollment) | — | [Journey boundary](ui/glossary.md#c-boundary) | [login-setup](#login-setup) |
| login-home | [Dismiss feedback](ui/glossary.md#a-ack-error) | [signed-out-feedback](ui/layouts.md#signed-out-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [login-home](#login-home) |
| login-blocked | [Dismiss feedback](ui/glossary.md#a-ack-error) | [signed-out-feedback](ui/layouts.md#signed-out-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [login-blocked](#login-blocked) |
| login-entry | [Dismiss feedback](ui/glossary.md#a-ack-error) | [credentials-feedback](ui/layouts.md#credentials-feedback) | [Request feedback](ui/glossary.md#c-feedback); only an error modal can be dismissed; never retries or bypasses a busy modal. | [login-entry](#login-entry) |
| login-settings | [Token sign-in handoff](ui/glossary.md#e-token-login) | — | [Credentials](ui/glossary.md#c-credentials); Configured client without saved access: open existing manual login and remember the explicit return to [native token management](ui/glossary.md#c-token-help). | [login-entry](#login-entry) |
| login-settings | [Token sign-in handoff](ui/glossary.md#e-token-login) | — | [Saved access](ui/glossary.md#c-saved); Configured client with saved access: request explicit biometric approval for login and remember the return to [native token management](ui/glossary.md#c-token-help). | [login-biometric](#login-biometric) |
| login-settings | [Token sign-in handoff](ui/glossary.md#e-token-login) | — | [Connection configuration](ui/glossary.md#c-config); Missing integration: retain blocked home, without login, biometrics or enrollment. | [login-blocked](#login-blocked) |
| login-blocked | [Open official channel](ui/glossary.md#a-portal) | [signed-out-portal](ui/layouts.md#signed-out-portal) | [Journey boundary](ui/glossary.md#c-boundary) · [Connection configuration](ui/glossary.md#c-config); Open official BSC En Línea in the browser; returning leaves this APK blocked. Missing browser or security failure shows a transient Android Toast [feedback](ui/glossary.md#c-feedback) without app acknowledgment; this does not configure the app or establish a native session. | [login-blocked](#login-blocked) |
| login-home | [Back](ui/glossary.md#a-back) | [signed-out-back](ui/layouts.md#signed-out-back) | [Activity exit](ui/glossary.md#c-app-exit); system Back with no subview/pending session closes local state and invokes Activity finish; no authenticated logout confirmation. | [login-exit](#login-exit) |
| login-blocked | [Back](ui/glossary.md#a-back) | [signed-out-back](ui/layouts.md#signed-out-back) | [Activity exit](ui/glossary.md#c-app-exit); top-bar or system Back with no retained subview finishes the Activity despite unavailable integration. | [login-exit](#login-exit) |
| login-blocked | [Open settings](ui/glossary.md#a-settings) | [signed-out-settings](ui/layouts.md#signed-out-settings) | [SMS assistance](ui/glossary.md#c-sms) · [Invoking context](ui/glossary.md#c-return-context); local settings open over the retained blocked home; closing settings restores that context without configuring integration. | [login-settings](#login-settings) |
| login-blocked | [Open FAQ](ui/glossary.md#a-faq) | [signed-out-faq](ui/layouts.md#signed-out-faq) | [Connection configuration](ui/glossary.md#c-config); set FAQ-open flag, but failed setup leaves a null client, so no bank read occurs and setup guidance remains visible; disable FAQ; the signed-out entry has no token notice. | [login-blocked-faq](#login-blocked-faq) |
| login-blocked-faq | [Back](ui/glossary.md#a-back) | [signed-out-back](ui/layouts.md#signed-out-back) | [Invoking context](ui/glossary.md#c-return-context) · [Connection configuration](ui/glossary.md#c-config); top-bar or system Back clears FAQ-open flag first; this interaction does not finish the Activity. | [login-blocked](#login-blocked) |
| login-blocked-faq | [Open settings](ui/glossary.md#a-settings) | [signed-out-settings](ui/layouts.md#signed-out-settings) | [SMS assistance](ui/glossary.md#c-sms) · [Invoking context](ui/glossary.md#c-return-context); closing local settings restores the blocked FAQ-request context, still without a successful FAQ read. | [login-settings](#login-settings) |
| login-blocked-faq | [Open official channel](ui/glossary.md#a-portal) | [signed-out-portal](ui/layouts.md#signed-out-portal) | [Journey boundary](ui/glossary.md#c-boundary) · [Connection configuration](ui/glossary.md#c-config); browser continuation retains the FAQ-open flag and blocked native integration; failed launch shows transient Android Toast [feedback](ui/glossary.md#c-feedback) without app acknowledgment, retaining this same context. | [login-blocked-faq](#login-blocked-faq) |
| login-home | [Toggle choice](ui/glossary.md#a-toggle) | [signed-out-overflow](ui/layouts.md#signed-out-overflow) | [Toolbar menu](ui/glossary.md#c-overflow); expand or close secondary actions without a bank request. | [login-home](#login-home) |
| login-blocked | [Toggle choice](ui/glossary.md#a-toggle) | [signed-out-overflow](ui/layouts.md#signed-out-overflow) | [Toolbar menu](ui/glossary.md#c-overflow); expand or close secondary actions without a bank request. | [login-blocked](#login-blocked) |
| login-blocked-faq | [Toggle choice](ui/glossary.md#a-toggle) | [signed-out-overflow](ui/layouts.md#signed-out-overflow) | [Toolbar menu](ui/glossary.md#c-overflow); expand or close secondary actions without a bank request. | [login-blocked-faq](#login-blocked-faq) |

<!-- ui-diagram:login:start -->
```mermaid
flowchart TD
    n0["Consent required"]
    n1["Reading app terms"]
    n2["SMS choice required"]
    n3["Signed out"]
    n4["Configuration missing"]
    n5["Blocked FAQ requested"]
    n6["Activity finished"]
    n7["Entering credentials"]
    n8["Biometric approval pending"]
    n9["Official password recovery"]
    n10["Enrollment and required setup"]
    n11["Privacy information"]
    n12["Settings and public FAQ"]
    x0["Home ready"]
    x1["Manual challenge"]
    x2["Bank terms pending"]
    n0 -->|"Open terms"| n1
    n1 -->|"Back"| n0
    n1 -->|"Back"| n0
    n0 -->|"Toggle choice"| n0
    n0 -->|"Choose language"| n0
    n0 -->|"Open privacy"| n11
    n0 -->|"Accept and continue"| n2
    n0 -->|"Accept and continue"| n3
    n0 -->|"Request failure"| n0
    n0 -->|"Launch"| n2
    n0 -->|"Launch"| n3
    n2 -->|"Enable SMS assistance"| n3
    n2 -->|"Use manual codes"| n3
    n2 -->|"Launch"| n3
    n3 -->|"Open login"| n7
    n3 -->|"Unlock saved access"| n8
    n3 -->|"Open login"| n7
    n3 -->|"Launch"| n4
    n4 -->|"Launch"| n4
    n3 -->|"Open settings"| n12
    n3 -->|"Open FAQ"| n12
    n7 -->|"Edit value"| n7
    n7 -->|"Edit value"| n7
    n7 -->|"Change password display"| n7
    n7 -->|"Toggle choice"| n7
    n7 -->|"Forget saved access"| n7
    n7 -->|"Recover access"| n9
    n7 -->|"Recover access"| n7
    n7 -->|"Toggle choice"| n7
    n7 -->|"Back"| n3
    n7 -->|"Submit login"| n8
    n7 -->|"Submit login"| x0
    n7 -->|"Request failure"| n7
    n7 -->|"Challenge required"| x1
    n7 -->|"Contract required"| x2
    n7 -->|"Enrollment or setup required"| n10
    n8 -->|"System prompt canceled"| n7
    n8 -->|"System prompt approved"| x0
    n8 -->|"Request failure"| n7
    n8 -->|"Challenge required"| x1
    n8 -->|"Contract required"| x2
    n8 -->|"Enrollment or setup required"| n10
    n3 -->|"Dismiss feedback"| n3
    n4 -->|"Dismiss feedback"| n4
    n7 -->|"Dismiss feedback"| n7
    n12 -->|"Token sign-in handoff"| n7
    n12 -->|"Token sign-in handoff"| n8
    n12 -->|"Token sign-in handoff"| n4
    n4 -->|"Open official channel"| n4
    n3 -->|"Back"| n6
    n4 -->|"Back"| n6
    n4 -->|"Open settings"| n12
    n4 -->|"Open FAQ"| n5
    n5 -->|"Back"| n4
    n5 -->|"Open settings"| n12
    n5 -->|"Open official channel"| n5
    n3 -->|"Toggle choice"| n3
    n4 -->|"Toggle choice"| n4
    n5 -->|"Toggle choice"| n5
```

| Node | Reference |
| --- | --- |
| n0 | [login-notice](#login-notice) · [Consent required](ui/glossary.md#s-notice) |
| n1 | [login-terms](#login-terms) · [Reading app terms](ui/glossary.md#s-terms) |
| n2 | [login-sms](#login-sms) · [SMS choice required](ui/glossary.md#s-sms-choice) |
| n3 | [login-home](#login-home) · [Signed out](ui/glossary.md#s-signed-out) |
| n4 | [login-blocked](#login-blocked) · [Configuration missing](ui/glossary.md#s-blocked) |
| n5 | [login-blocked-faq](#login-blocked-faq) · [Blocked FAQ requested](ui/glossary.md#s-blocked-faq) |
| n6 | [login-exit](#login-exit) · [Activity finished](ui/glossary.md#s-exited); [Session and entry lifecycle](session-and-login.md#behavior) |
| n7 | [login-entry](#login-entry) · [Entering credentials](ui/glossary.md#s-credentials) |
| n8 | [login-biometric](#login-biometric) · [Biometric approval pending](ui/glossary.md#s-biometric) |
| n9 | [login-recovery](#login-recovery) · [Official password recovery](ui/glossary.md#s-recovery); [Official recovery](session-and-login.md#behavior) |
| n10 | [login-setup](#login-setup) · [Enrollment and required setup](ui/glossary.md#s-enrollment); [Enrollment, approval and required setup](session-and-login.md#behavior) |
| n11 | [login-privacy](#login-privacy) · [Privacy information](ui/glossary.md#s-privacy); [Privacy information](language-and-accessibility.md#behavior) |
| n12 | [login-settings](#login-settings) · [Settings and public FAQ](ui/glossary.md#s-settings); [Language/settings and public FAQ](language-and-accessibility.md#behavior) |
| x0 | [accounts](accounts-and-history.md#accounts) |
| x1 | [authorize-login](bank-authorization.md#authorize-login) |
| x2 | [auth-login-contract](bank-authorization.md#auth-login-contract) |
<!-- ui-diagram:login:end -->



## Entry Points

- [MainActivity.kt](../app/src/main/java/com/santacruz/modern/MainActivity.kt)
- [FirstUseNotice.kt](../app/src/main/java/com/santacruz/modern/ui/FirstUseNotice.kt)
- [LiveBankScreen.kt](../app/src/main/java/com/santacruz/modern/ui/LiveBankScreen.kt)
- [MobileBankClient.kt](../app/src/main/java/com/santacruz/modern/network/MobileBankClient.kt)
- [BiometricCredentialStore.kt](../app/src/main/java/com/santacruz/modern/security/BiometricCredentialStore.kt)
- [BiometricLogin.kt](../app/src/main/java/com/santacruz/modern/security/BiometricLogin.kt)
- [Authentication evidence](../research/API.md)

## Subfeatures

### Consent and entry

Current terms acceptance gates banking and access to the login dialog. Acceptance
storage failure leaves the notice open. Recovery/registration and unsupported
personal-account steps use the official browser channel with visible open errors.

### Biometric credential storage

The username/password credential blob uses a separate AES-GCM Android Keystore
key requiring strong biometric authentication for every cryptographic use.
A display-only username preview uses its own app-bound AES-GCM key without a
biometric prompt and is bound to the exact credential blob through authenticated
data. It can prefill the username but cannot unlock the password or authenticate
with the bank. Older saved logins gain a preview only after an authorized unlock.
Biometric enrollment changes invalidate the credential key. Forgetting access
deletes both blobs and keys without making a bank request. Live fields disable
autofill saving and real-bank
screens disable screenshots. Backup is disabled.

Successful device enrollment requires a new bank login; its response cannot grant
account access. Remain in the app and return to the explicit login entry.
Using saved access again requires biometric approval; manual passwords never replay.
Decline or unavailable biometrics leaves the login form. Explicit logout closes the
bank session and returns to login without finishing the Activity.

## Invariants

- Local biometrics, a successful HTTP response or a provisional token never
  substitute for bank authentication and trusted-device approval.
- Passwords, OTPs and bank sessions never enter logs; OTPs and sessions never persist.
- Bank login/read failures never introduce fictional balances or demo receipts.
- Logout and session expiry invalidate pending reads, writes and challenge callbacks.
  Every Token BSC session-failure event closes the parent banking session,
  including equal error messages after a later fresh login.
- Saving credentials and accepting app terms do not accept a bank contract.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Authentication orchestration and Android biometric storage have no separate
pure domain contract here; token generation belongs to native-token.

#### Status

Not covered

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Exercise trusted/provisional session boundaries, expiry, logout and late responses.

#### Test cases

- Untrusted devices cannot access accounts or silently become trusted: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:untrustedDeviceCannotReadAccountsOrAccessBusinessEndpoints,pendingDeviceNeverBecomesPrivateSessionBeforeBankApproval,absentDeviceSecurityFlagDoesNotEstablishPrivateSession
- Enrollment approval and cooldown retain bank-controlled transitions: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:explicitEnrollmentOtpReplaysEnrollmentThenRequiresFreshLogin,enrollmentCooldownRemainsPendingWithoutAutomaticReplay,pendingApprovalResumesStoredLoginOnlyAfterBankReportsTrue
- Login contracts require actual reading/signature and do not replay after failure: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:loginContractReadsSignsThenReplaysOnlyOriginalChallenge,failedLoginContractSignatureCannotReplayLogin
- Required setup cannot grant access or retry uncertain writes: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:mandatoryPasswordChangeUsesPendingSessionAndRequiresFreshLogin,requiredQuestionsUseFiveDistinctBankChoicesBeforeFreshLogin,setupFailureClosesPendingSessionAndDoesNotRetryMutation,challengedSetupCannotRetryAfterUncertainReplay
- Idle expiry blocks later private work: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:monotonicIdleExpiryUsesMinutesAndResetsForRequests,pendingTokenExpiresBeforeEnrollmentCanMutateBank
- Logout clears locally even when revocation fails and rejects late resurrection: app/src/test/java/com/santacruz/modern/network/MobileBankClientTest.kt:explicitSignOutRevokesOnceAndAlwaysClosesLocalSession,offlineBankSignOutStillClearsLocalPrivateAndChallengeState,closedSessionCannotBeResurrectedByLateNetworkResponse

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Connection failures produce distinct safe messages without exception details.

#### Test cases

- TLS, DNS and timeout messages preserve the actual failure category: app/src/test/java/com/santacruz/modern/ui/BankConnectionErrorTest.kt:otherTlsFailuresDoNotClaimCertificateExpiredOrExposeDetails,dnsTimeoutAndOtherFailuresHaveDistinctSafeMessages

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Verify consent, real-login defaults and biometric behavior with fake bank requests.
Keystore authentication tests require an enrolled strong emulator biometric; the
interactive system-prompt round trip is separately opt-in as documented in README.

#### Test cases

- Resume after deep sleep and first touch cannot renew an expired idle deadline: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:resumeAfterDeepSleepClosesIdlePrivateUiBeforeAnyTouch,firstTouchCannotRenewAnAlreadyExpiredIdleDeadline
- Repeated identical token session failures close private UI after each fresh login: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:identicalTokenSessionFailuresClosePrivateUiAfterEachLogin
- SMS opt-in and decline persist across recreation: app/src/androidTest/java/com/santacruz/modern/FirstUseNoticeTest.kt:optionalSmsDeclinePersistsWithoutBlockingLogin
- Registration resumes via biometric re-entry without early accounts or Activity exit: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:registrationReturnsToExplicitBiometricLoginWithoutReusingPassword
- Approved SMS-only login completes once; stale, declined or edited fields never submit: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:approvedSmsMessageCompletesOnlyTheCurrentSmsLoginWithoutAnExtraVerifyTap,staleOrDeclinedSmsConsentCannotSubmitALogin

- Required password confirmation and five-question review return to login without account reads: app/src/androidTest/java/com/santacruz/modern/LoginPrerequisitesScreenTest.kt:requiredPasswordIsConfirmedAndReturnsToLoginWithoutReadingAccounts,fiveQuestionsRequireReviewAndExplicitConfirmation

- Terms require opening and explicit acceptance, and stored demo entry is ignored: app/src/androidTest/java/com/santacruz/modern/FirstUseNoticeTest.kt:bankingStaysBlockedUntilTermsOpenedAndExplicitlyAcceptedThenAcceptancePersists,openingTermsAndGoingBackDoesNotAcceptThem,acceptedLaunchIgnoresPersistedDemoSessionAndShowsRealLogin
- Saved login waits for biometrics and cancellation preserves manual entry: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:savedLoginWaitsForBiometricsThenSubmitsAutomatically,cancelledBiometricsLeaveManualLoginAvailable,rememberingCredentialsDefaultsOnAndRequiresBiometricSaveBeforeLogin,disablingRememberingLeavesManualLoginWithoutSavingCredentials
- Missing bank connection configuration blocks login and biometric unlock and explains the installation remedy: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:absentIntegrationConfigurationPreventsLoginAndBiometricUnlock
- Real APK upgrades retain saved credential ciphertext/preview keys, token keys/phases, settings, language, terms and independent uncertainty markers: app/src/androidTest/java/com/santacruz/modern/UpgradeStateTest.kt:persistedStateSurvivesApkReplacement
- Credential key use requires biometric authentication: app/src/androidTest/java/com/santacruz/modern/BiometricCredentialStoreTest.kt:keystoreRejectsUseWithoutBiometricAuthentication
- Encrypted payload/username preview survive recreation, reject preview binding changes and migrate after unlock: app/src/androidTest/java/com/santacruz/modern/BiometricCredentialStoreTest.kt:persistedBlobContainsNoPlaintextAndSurvivesStoreRecreation
- Remote logout failure still closes locally and reports the outcome: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:offlineLogoutShowsClosureNoticeAndKeepsLoginAfterAcknowledgement,timedOutLogoutClosesLocallyAndShowsSessionNoticeWithoutRetrying
- Real-bank window security and autofill-saving restrictions survive activity lifecycle changes: app/src/androidTest/java/com/santacruz/modern/FirstUseNoticeTest.kt:liveWindowSecurityAndAutofillExclusionSurviveBackgroundAndRecreation

- Privacy is readable before consent without accepting terms: app/src/androidTest/java/com/santacruz/modern/FirstUseNoticeTest.kt:privacyIsAvailableBeforeTermsAndNeverAcceptsThem

- Other-account login opens editable manual credentials without biometric unlock: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:useAnotherAccountOpensEditableManualLoginWithoutBiometrics

- Measured signed-out login actions without token shortcuts, welcome and independent-app explanation remain readable and nonoverlapping across all seven languages at normal and 150% text size without requests: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:signedOutWelcomeFitsAllLanguagesAndTextSizesWithoutRequests
- Saved-login primary and other-account actions fit all seven languages at normal and large text; biometrics still require an explicit primary-action tap: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:savedLoginActionsFitAllLanguagesAndRequireAnExplicitBiometricTap

- Transfer preparation LOGIN_REQUIRED responses close the parent session through the session-expiry callback without quote or money requests: app/src/androidTest/java/com/santacruz/modern/AccountSourceScreenTest.kt:loginRequiredDuringInitialOptionsTerminatesSessionWithoutBankRequests,loginRequiredBeforeQuoteTerminatesSessionWithoutQuotingOrSending

- Deferred home token-status observation of an expired client session closes private UI with expiry feedback and retains the money marker without further bank requests: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:expiredBankSessionDuringHomeTokenStatusClosesPrivateUiAndKeepsMoneyGuard

- Successful code login discards an earlier optional delivery-method error and account refresh cannot restore it: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:successfulCodeLoginDiscardsTheEarlierDeliveryMethodError

## Test Generation Notes

Cover failed terms persistence and terms-version upgrades, biometric invalidation,
backgrounding during prompts, unavailable browsers, bank security-question setup
and account switches during slow login. Verify request counts and erased private
state. Do not treat emulator biometric storage tests as owner-login validation.

- Home login entry, saved username preview, explicit biometric submission and cancellation of manual secrets: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:homeLoginOpensCredentialModalAndCancelDiscardsManualSecrets,homeSavedUsernameWaitsForDialogAndExplicitBiometricLogin

- The credential dialog remains reachable in all seven languages at normal and 150% text size, retaining input without requests: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:loginDialogFitsEveryLanguageAtNormalAndLargeTextWithoutRequests
