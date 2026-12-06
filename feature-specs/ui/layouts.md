# Pilot semantic layouts

## notice

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="notice-root"></a>notice-root | — | [Independent-app notice](glossary.md#p-notice) | [Page](glossary.md#w-page) | — | [Independent-app notice](glossary.md#p-notice) | always |
| <a id="notice-language"></a>notice-language | notice-root | [Language](glossary.md#c-language) | [Button](glossary.md#w-button) | [Choose language](glossary.md#a-language) | [Language](glossary.md#c-language) | always |
| <a id="notice-explanation"></a>notice-explanation | notice-root | [Independent-app consent](glossary.md#c-consent) | [Text](glossary.md#w-text) | — | [Independent-app consent](glossary.md#c-consent); independent-project disclosure without bank sponsorship or endorsement. | always |
| <a id="notice-terms"></a>notice-terms | notice-root | [Independent-app consent](glossary.md#c-consent) | [Button](glossary.md#w-button) | [Open terms](glossary.md#a-open-terms) | [Independent-app consent](glossary.md#c-consent) | always |
| <a id="notice-privacy"></a>notice-privacy | notice-root | [Privacy policy](glossary.md#c-privacy) | [Button](glossary.md#w-button) | [Open privacy](glossary.md#a-privacy) | [Privacy policy](glossary.md#c-privacy) | always |
| <a id="notice-agree"></a>notice-agree | notice-root | [Independent-app consent](glossary.md#c-consent) | [Checkbox](glossary.md#w-check) | [Toggle choice](glossary.md#a-toggle) | [Independent-app consent](glossary.md#c-consent); enabled after [Open terms](glossary.md#a-open-terms). | always |
| <a id="notice-feedback"></a>notice-feedback | notice-root | [Request feedback](glossary.md#c-feedback) | [Text](glossary.md#w-text) | — | [Independent-app consent](glossary.md#c-consent) · [Request feedback](glossary.md#c-feedback); passive inline acceptance-save error, only after a failed save; retry through Continue with the existing reading/checkbox gates. | always |
| <a id="notice-continue"></a>notice-continue | notice-root | [Independent-app consent](glossary.md#c-consent) | [Button](glossary.md#w-button) | [Accept and continue](glossary.md#a-accept) | [Independent-app consent](glossary.md#c-consent); requires opened terms and checked acceptance; failed save stays here. | always |

<!-- ui-diagram:notice:start -->
```mermaid
flowchart TD
    n0["Independent-app notice"]
    n1["Language"]
    n2["Independent-app consent"]
    n3["Independent-app consent"]
    n4["Privacy policy"]
    n5["Independent-app consent"]
    n6["Request feedback"]
    n7["Independent-app consent"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n0 --> n6
    n0 --> n7
```

| Node | Reference |
| --- | --- |
| n0 | [notice-root](#notice-root) · [Independent-app notice](glossary.md#p-notice) · [Page](glossary.md#w-page) |
| n1 | [notice-language](#notice-language) · [Language](glossary.md#c-language) · [Button](glossary.md#w-button) |
| n2 | [notice-explanation](#notice-explanation) · [Independent-app consent](glossary.md#c-consent) · [Text](glossary.md#w-text) |
| n3 | [notice-terms](#notice-terms) · [Independent-app consent](glossary.md#c-consent) · [Button](glossary.md#w-button) |
| n4 | [notice-privacy](#notice-privacy) · [Privacy policy](glossary.md#c-privacy) · [Button](glossary.md#w-button) |
| n5 | [notice-agree](#notice-agree) · [Independent-app consent](glossary.md#c-consent) · [Checkbox](glossary.md#w-check) |
| n6 | [notice-feedback](#notice-feedback) · [Request feedback](glossary.md#c-feedback) · [Text](glossary.md#w-text) |
| n7 | [notice-continue](#notice-continue) · [Independent-app consent](glossary.md#c-consent) · [Button](glossary.md#w-button) |
<!-- ui-diagram:notice:end -->

## app-terms

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="app-terms-root"></a>app-terms-root | — | [App terms](glossary.md#p-terms) | [Page](glossary.md#w-page) | — | [App terms](glossary.md#p-terms) | always |
| <a id="app-terms-back"></a>app-terms-back | app-terms-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back); top-bar and system Back. | always |
| <a id="app-terms-body"></a>app-terms-body | app-terms-root | [Independent-app consent](glossary.md#c-consent) | [Text](glossary.md#w-text) | — | [Independent-app consent](glossary.md#c-consent) | always |
| <a id="app-terms-return"></a>app-terms-return | app-terms-root | [Independent-app consent](glossary.md#c-consent) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | Explicit return button for the [Independent-app consent](glossary.md#c-consent) screen. | always |

<!-- ui-diagram:app-terms:start -->
```mermaid
flowchart TD
    n0["App terms"]
    n1["Bank session"]
    n2["Independent-app consent"]
    n3["Independent-app consent"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
```

| Node | Reference |
| --- | --- |
| n0 | [app-terms-root](#app-terms-root) · [App terms](glossary.md#p-terms) · [Page](glossary.md#w-page) |
| n1 | [app-terms-back](#app-terms-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n2 | [app-terms-body](#app-terms-body) · [Independent-app consent](glossary.md#c-consent) · [Text](glossary.md#w-text) |
| n3 | [app-terms-return](#app-terms-return) · [Independent-app consent](glossary.md#c-consent) · [Button](glossary.md#w-button) |
<!-- ui-diagram:app-terms:end -->

## sms-choice

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="sms-choice-root"></a>sms-choice-root | — | [First-use SMS choice](glossary.md#p-sms-choice) | [Page](glossary.md#w-page) | — | [First-use SMS choice](glossary.md#p-sms-choice) | always |
| <a id="sms-choice-explanation"></a>sms-choice-explanation | sms-choice-root | [SMS assistance](glossary.md#c-sms) | [Text](glossary.md#w-text) | — | [SMS assistance](glossary.md#c-sms) | always |
| <a id="sms-choice-enable"></a>sms-choice-enable | sms-choice-root | [SMS assistance](glossary.md#c-sms) | [Button](glossary.md#w-button) | [Enable SMS assistance](glossary.md#a-enable-sms) | [SMS assistance](glossary.md#c-sms) | always |
| <a id="sms-choice-manual"></a>sms-choice-manual | sms-choice-root | [SMS assistance](glossary.md#c-sms) | [Button](glossary.md#w-button) | [Use manual codes](glossary.md#a-skip-sms) | [SMS assistance](glossary.md#c-sms) | always |

<!-- ui-diagram:sms-choice:start -->
```mermaid
flowchart TD
    n0["First-use SMS choice"]
    n1["SMS assistance"]
    n2["SMS assistance"]
    n3["SMS assistance"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
```

| Node | Reference |
| --- | --- |
| n0 | [sms-choice-root](#sms-choice-root) · [First-use SMS choice](glossary.md#p-sms-choice) · [Page](glossary.md#w-page) |
| n1 | [sms-choice-explanation](#sms-choice-explanation) · [SMS assistance](glossary.md#c-sms) · [Text](glossary.md#w-text) |
| n2 | [sms-choice-enable](#sms-choice-enable) · [SMS assistance](glossary.md#c-sms) · [Button](glossary.md#w-button) |
| n3 | [sms-choice-manual](#sms-choice-manual) · [SMS assistance](glossary.md#c-sms) · [Button](glossary.md#w-button) |
<!-- ui-diagram:sms-choice:end -->

## signed-out

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="signed-out-root"></a>signed-out-root | — | [Signed-out home](glossary.md#p-home) | [Page](glossary.md#w-page) | — | [Signed-out home](glossary.md#p-home) | always |
| <a id="signed-out-back"></a>signed-out-back | signed-out-root | [Invoking context](glossary.md#c-return-context) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back); top-bar arrow and system Back invoke the same control. | always |
| <a id="signed-out-app-brand"></a>signed-out-app-brand | signed-out-root | [App identity](glossary.md#c-app-brand) | [Text](glossary.md#w-text) | — | [App identity](glossary.md#c-app-brand); passive bank-building mark and app wordmark, wrapping within available width while toolbar actions retain their touch targets. | always |
| <a id="signed-out-overflow"></a>signed-out-overflow | signed-out-root | [Toolbar menu](glossary.md#c-overflow) | [Button](glossary.md#w-button) | [Toggle choice](glossary.md#a-toggle) | [Toolbar menu](glossary.md#c-overflow); enabled while idle and no biometric prompt is active. | always |
| <a id="signed-out-settings"></a>signed-out-settings | signed-out-overflow | [SMS assistance](glossary.md#c-sms) | [Button](glossary.md#w-button) | [Open settings](glossary.md#a-settings) | [SMS assistance](glossary.md#c-sms); only while the toolbar menu is expanded. | always |
| <a id="signed-out-faq"></a>signed-out-faq | signed-out-overflow | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open FAQ](glossary.md#a-faq) | [Journey boundary](glossary.md#c-boundary) · [Connection configuration](glossary.md#c-config); enabled while idle and FAQ not already open; unavailable integration cannot load FAQ content.; only while the toolbar menu is expanded. | always |
| <a id="signed-out-welcome"></a>signed-out-welcome | signed-out-root | [Signed-out welcome](glossary.md#c-welcome) | [Named section](glossary.md#w-section) | — | [Signed-out welcome](glossary.md#c-welcome); brand-colored region above the [home action group](glossary.md#c-home-actions), with a naturally wrapping Material headline; no additional interaction. Only normal configured home, outside FAQ, challenge, setup and authenticated views. | [Signed out](glossary.md#s-signed-out) |
| <a id="signed-out-welcome-identity"></a>signed-out-welcome-identity | signed-out-welcome | [App identity](glossary.md#c-app-brand) | [Text](glossary.md#w-text) | — | [App identity](glossary.md#c-app-brand); passive bank-building mark and wordmark above the institutional welcome heading. | [Signed out](glossary.md#s-signed-out) |
| <a id="signed-out-welcome-brand"></a>signed-out-welcome-brand | signed-out-welcome | [Signed-out welcome](glossary.md#c-welcome) | [Text](glossary.md#w-text) | — | [Signed-out welcome](glossary.md#c-welcome); Banco Santa Cruz institutional heading, exposed as an accessibility heading and wrapping without truncation. | [Signed out](glossary.md#s-signed-out) |
| <a id="signed-out-actions"></a>signed-out-actions | signed-out-root | [Home action group](glossary.md#c-home-actions) | [Named section](glossary.md#w-section) | — | [Home action group](glossary.md#c-home-actions); Primary login and optional other-account action; no [token notice](glossary.md#c-token-notice) or [setup shortcut](glossary.md#c-token-help) before login. Measured with [welcome](glossary.md#c-welcome) and supporting copy; center within the content viewport while preserving at least 24dp gaps; use normal scrolling when natural heights exceed it. All action targets at least 48dp. | [Signed out](glossary.md#s-signed-out) |
| <a id="signed-out-login"></a>signed-out-login | signed-out-actions | [Credentials](glossary.md#c-credentials) | [Button](glossary.md#w-button) | [Open login](glossary.md#a-open-login) · [Unlock saved access](glossary.md#a-biometric) | [Open login](glossary.md#a-open-login) · [Saved access](glossary.md#c-saved); without saved access opens manual credentials; with saved access shows the bound username only when its preview is available, otherwise a generic login label; either explicitly requests biometric unlock before login. Requires configured connection and idle banking/biometric UI. | [Signed out](glossary.md#s-signed-out) |
| <a id="signed-out-another-account"></a>signed-out-another-account | signed-out-actions | [Credentials](glossary.md#c-credentials) | [Button](glossary.md#w-button) | [Open login](glossary.md#a-open-login) | [Credentials](glossary.md#c-credentials); only with saved access; opens a fresh manual dialog with remembering off. | [Signed out](glossary.md#s-signed-out) |
| <a id="signed-out-supporting"></a>signed-out-supporting | signed-out-root | [Signed-out welcome](glossary.md#c-welcome) | [Named section](glossary.md#w-section) | — | [Independent-app explanation](glossary.md#c-consent) below the [home action group](glossary.md#c-home-actions), with any passive [status feedback](glossary.md#c-feedback) first. | [Signed out](glossary.md#s-signed-out) |
| <a id="signed-out-status"></a>signed-out-status | signed-out-supporting | [Request feedback](glossary.md#c-feedback) | [Text](glossary.md#w-text) | — | [Request feedback](glossary.md#c-feedback); passive result card only on configured home when info is present after enrollment/required setup returns to fresh login or [saved access](glossary.md#c-saved) is forgotten. Preserve actual bank/local wording; closing the [credential dialog](glossary.md#p-credentials) retains it. The host clears it when starting its next bank request or closing the [bank session](glossary.md#c-session). | [Signed out](glossary.md#s-signed-out) |
| <a id="signed-out-explanation"></a>signed-out-explanation | signed-out-supporting | [Independent-app consent](glossary.md#c-consent) | [Text](glossary.md#w-text) | — | [Independent-app consent](glossary.md#c-consent) | [Signed out](glossary.md#s-signed-out) |
| <a id="signed-out-configuration"></a>signed-out-configuration | signed-out-root | [Connection configuration](glossary.md#c-config) | [Text](glossary.md#w-text) | — | [Connection configuration](glossary.md#c-config); exclusive connection-setup explanation and configured-installation remedy; normal login and independent-app home explanation are absent. | [Configuration missing](glossary.md#s-blocked) · [Blocked FAQ requested](glossary.md#s-blocked-faq) |
| <a id="signed-out-portal"></a>signed-out-portal | signed-out-root | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open official channel](glossary.md#a-portal) | [Connection configuration](glossary.md#c-config) · [Open official channel](glossary.md#a-portal); follows setup explanation, opens BSC En Línea in browser; no native login/unlock. | [Configuration missing](glossary.md#s-blocked) · [Blocked FAQ requested](glossary.md#s-blocked-faq) |
| <a id="signed-out-browser-feedback"></a>signed-out-browser-feedback | signed-out-root | [Request feedback](glossary.md#c-feedback) | [System surface](glossary.md#w-system) | — | [Request feedback](glossary.md#c-feedback); transient Android Toast only after an official browser launch fails because no browser is available or access is denied; no app acknowledgment. Preserve the [invoking context](glossary.md#c-return-context). | always |
| <a id="signed-out-feedback"></a>signed-out-feedback | signed-out-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Bank request pending](glossary.md#s-busy) · [Error feedback visible](glossary.md#s-error) · [Request feedback](glossary.md#c-feedback) | always |

<!-- ui-diagram:signed-out:start -->
```mermaid
flowchart TD
    n0["Signed-out home"]
    n1["Invoking context"]
    n2["App identity"]
    n3["Toolbar menu"]
    n4["SMS assistance"]
    n5["Journey boundary"]
    n6["Signed-out welcome"]
    n7["App identity"]
    n8["Signed-out welcome"]
    n9["Home action group"]
    n10["Credentials"]
    n11["Credentials"]
    n12["Signed-out welcome"]
    n13["Request feedback"]
    n14["Independent-app consent"]
    n15["Connection configuration"]
    n16["Journey boundary"]
    n17["Request feedback"]
    n18["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n3 --> n4
    n3 --> n5
    n0 --> n6
    n6 --> n7
    n6 --> n8
    n0 --> n9
    n9 --> n10
    n9 --> n11
    n0 --> n12
    n12 --> n13
    n12 --> n14
    n0 --> n15
    n0 --> n16
    n0 --> n17
    n0 --> n18
```

| Node | Reference |
| --- | --- |
| n0 | [signed-out-root](#signed-out-root) · [Signed-out home](glossary.md#p-home) · [Page](glossary.md#w-page) |
| n1 | [signed-out-back](#signed-out-back) · [Invoking context](glossary.md#c-return-context) · [Button](glossary.md#w-button) |
| n2 | [signed-out-app-brand](#signed-out-app-brand) · [App identity](glossary.md#c-app-brand) · [Text](glossary.md#w-text) |
| n3 | [signed-out-overflow](#signed-out-overflow) · [Toolbar menu](glossary.md#c-overflow) · [Button](glossary.md#w-button) |
| n4 | [signed-out-settings](#signed-out-settings) · [SMS assistance](glossary.md#c-sms) · [Button](glossary.md#w-button) |
| n5 | [signed-out-faq](#signed-out-faq) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n6 | [signed-out-welcome](#signed-out-welcome) · [Signed-out welcome](glossary.md#c-welcome) · [Named section](glossary.md#w-section) |
| n7 | [signed-out-welcome-identity](#signed-out-welcome-identity) · [App identity](glossary.md#c-app-brand) · [Text](glossary.md#w-text) |
| n8 | [signed-out-welcome-brand](#signed-out-welcome-brand) · [Signed-out welcome](glossary.md#c-welcome) · [Text](glossary.md#w-text) |
| n9 | [signed-out-actions](#signed-out-actions) · [Home action group](glossary.md#c-home-actions) · [Named section](glossary.md#w-section) |
| n10 | [signed-out-login](#signed-out-login) · [Credentials](glossary.md#c-credentials) · [Button](glossary.md#w-button) |
| n11 | [signed-out-another-account](#signed-out-another-account) · [Credentials](glossary.md#c-credentials) · [Button](glossary.md#w-button) |
| n12 | [signed-out-supporting](#signed-out-supporting) · [Signed-out welcome](glossary.md#c-welcome) · [Named section](glossary.md#w-section) |
| n13 | [signed-out-status](#signed-out-status) · [Request feedback](glossary.md#c-feedback) · [Text](glossary.md#w-text) |
| n14 | [signed-out-explanation](#signed-out-explanation) · [Independent-app consent](glossary.md#c-consent) · [Text](glossary.md#w-text) |
| n15 | [signed-out-configuration](#signed-out-configuration) · [Connection configuration](glossary.md#c-config) · [Text](glossary.md#w-text) |
| n16 | [signed-out-portal](#signed-out-portal) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n17 | [signed-out-browser-feedback](#signed-out-browser-feedback) · [Request feedback](glossary.md#c-feedback) · [System surface](glossary.md#w-system) |
| n18 | [signed-out-feedback](#signed-out-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:signed-out:end -->

## credentials

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="credentials-root"></a>credentials-root | — | [Credential dialog](glossary.md#p-credentials) | [Page](glossary.md#w-page) | — | [Credential dialog](glossary.md#p-credentials); secure scrollable compact forest identity header above a rounded theme-aware form sheet. | always |
| <a id="credentials-cancel"></a>credentials-cancel | credentials-root | [Credentials](glossary.md#c-credentials) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Credentials](glossary.md#c-credentials) | always |
| <a id="credentials-brand"></a>credentials-brand | credentials-root | [App identity](glossary.md#c-app-brand) | [Text](glossary.md#w-text) | — | [App identity](glossary.md#c-app-brand); passive horizontal bank-building mark and wordmark in the compact forest header above the rounded form sheet. | always |
| <a id="credentials-title"></a>credentials-title | credentials-root | [Credentials](glossary.md#c-credentials) | [Text](glossary.md#w-text) | — | [Credentials](glossary.md#c-credentials); localized login heading on the protected theme-aware form sheet. | always |
| <a id="credentials-username"></a>credentials-username | credentials-root | [Credentials](glossary.md#c-credentials) | [Field](glossary.md#w-field) | [Edit value](glossary.md#a-edit) | [Credentials](glossary.md#c-credentials) | always |
| <a id="credentials-password"></a>credentials-password | credentials-root | [Credentials](glossary.md#c-credentials) | [Field](glossary.md#w-field) | [Edit value](glossary.md#a-edit) | [Credentials](glossary.md#c-credentials) | always |
| <a id="credentials-password-display"></a>credentials-password-display | credentials-root | [Credentials](glossary.md#c-credentials) | [Button](glossary.md#w-button) | [Change password display](glossary.md#a-password) | [Credentials](glossary.md#c-credentials) | always |
| <a id="credentials-remember"></a>credentials-remember | credentials-root | [Remember login](glossary.md#c-remember) | [Checkbox](glossary.md#w-check) | [Toggle choice](glossary.md#a-toggle) | [Remember login](glossary.md#c-remember) | always |
| <a id="credentials-login"></a>credentials-login | credentials-root | [Credentials](glossary.md#c-credentials) | [Button](glossary.md#w-button) | [Submit login](glossary.md#a-login) | [Credentials](glossary.md#c-credentials) | always |
| <a id="credentials-forget"></a>credentials-forget | credentials-root | [Saved access](glossary.md#c-saved) | [Button](glossary.md#w-button) | [Forget saved access](glossary.md#a-forget) | [Saved access](glossary.md#c-saved); present only when credentials saved. | always |
| <a id="credentials-recover"></a>credentials-recover | credentials-root | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Recover access](glossary.md#a-recover) | [Journey boundary](glossary.md#c-boundary) | always |
| <a id="credentials-security-toggle"></a>credentials-security-toggle | credentials-root | [Login security information](glossary.md#c-login-security) | [Button](glossary.md#w-button) | [Toggle choice](glossary.md#a-toggle) | [Login security information](glossary.md#c-login-security); expands or collapses local explanation without a bank request. | always |
| <a id="credentials-security-details"></a>credentials-security-details | credentials-root | [Login security information](glossary.md#c-login-security) | [Text](glossary.md#w-text) | — | [Login security information](glossary.md#c-login-security); shown only while the owner has expanded security information. | always |
| <a id="credentials-storage-help"></a>credentials-storage-help | credentials-root | [Remember login](glossary.md#c-remember) | [Text](glossary.md#w-text) | — | [Remember login](glossary.md#c-remember); unavailable biometrics explained only when security information is expanded and strong biometrics are unavailable. | always |
| <a id="credentials-browser-feedback"></a>credentials-browser-feedback | credentials-root | [Request feedback](glossary.md#c-feedback) | [System surface](glossary.md#w-system) | — | [Request feedback](glossary.md#c-feedback); transient Android Toast only after an official browser launch fails because no browser is available or access is denied; no app acknowledgment. Preserve the [invoking context](glossary.md#c-return-context). | always |
| <a id="credentials-feedback"></a>credentials-feedback | credentials-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Bank request pending](glossary.md#s-busy) · [Error feedback visible](glossary.md#s-error) · [Request feedback](glossary.md#c-feedback) | always |

<!-- ui-diagram:credentials:start -->
```mermaid
flowchart TD
    n0["Credential dialog"]
    n1["Credentials"]
    n2["App identity"]
    n3["Credentials"]
    n4["Credentials"]
    n5["Credentials"]
    n6["Credentials"]
    n7["Remember login"]
    n8["Credentials"]
    n9["Saved access"]
    n10["Journey boundary"]
    n11["Login security information"]
    n12["Login security information"]
    n13["Remember login"]
    n14["Request feedback"]
    n15["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n0 --> n6
    n0 --> n7
    n0 --> n8
    n0 --> n9
    n0 --> n10
    n0 --> n11
    n0 --> n12
    n0 --> n13
    n0 --> n14
    n0 --> n15
```

| Node | Reference |
| --- | --- |
| n0 | [credentials-root](#credentials-root) · [Credential dialog](glossary.md#p-credentials) · [Page](glossary.md#w-page) |
| n1 | [credentials-cancel](#credentials-cancel) · [Credentials](glossary.md#c-credentials) · [Button](glossary.md#w-button) |
| n2 | [credentials-brand](#credentials-brand) · [App identity](glossary.md#c-app-brand) · [Text](glossary.md#w-text) |
| n3 | [credentials-title](#credentials-title) · [Credentials](glossary.md#c-credentials) · [Text](glossary.md#w-text) |
| n4 | [credentials-username](#credentials-username) · [Credentials](glossary.md#c-credentials) · [Field](glossary.md#w-field) |
| n5 | [credentials-password](#credentials-password) · [Credentials](glossary.md#c-credentials) · [Field](glossary.md#w-field) |
| n6 | [credentials-password-display](#credentials-password-display) · [Credentials](glossary.md#c-credentials) · [Button](glossary.md#w-button) |
| n7 | [credentials-remember](#credentials-remember) · [Remember login](glossary.md#c-remember) · [Checkbox](glossary.md#w-check) |
| n8 | [credentials-login](#credentials-login) · [Credentials](glossary.md#c-credentials) · [Button](glossary.md#w-button) |
| n9 | [credentials-forget](#credentials-forget) · [Saved access](glossary.md#c-saved) · [Button](glossary.md#w-button) |
| n10 | [credentials-recover](#credentials-recover) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n11 | [credentials-security-toggle](#credentials-security-toggle) · [Login security information](glossary.md#c-login-security) · [Button](glossary.md#w-button) |
| n12 | [credentials-security-details](#credentials-security-details) · [Login security information](glossary.md#c-login-security) · [Text](glossary.md#w-text) |
| n13 | [credentials-storage-help](#credentials-storage-help) · [Remember login](glossary.md#c-remember) · [Text](glossary.md#w-text) |
| n14 | [credentials-browser-feedback](#credentials-browser-feedback) · [Request feedback](glossary.md#c-feedback) · [System surface](glossary.md#w-system) |
| n15 | [credentials-feedback](#credentials-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:credentials:end -->

## biometric

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="biometric-root"></a>biometric-root | — | [Biometric prompt](glossary.md#p-biometric) | [Page](glossary.md#w-page) | — | [Biometric prompt](glossary.md#p-biometric) | always |
| <a id="biometric-prompt"></a>biometric-prompt | biometric-root | [Credentials](glossary.md#c-credentials) | [System surface](glossary.md#w-system) | — | [Remember login](glossary.md#c-remember) · [Saved access](glossary.md#c-saved) | always |

<!-- ui-diagram:biometric:start -->
```mermaid
flowchart TD
    n0["Biometric prompt"]
    n1["Credentials"]
    n0 --> n1
```

| Node | Reference |
| --- | --- |
| n0 | [biometric-root](#biometric-root) · [Biometric prompt](glossary.md#p-biometric) · [Page](glossary.md#w-page) |
| n1 | [biometric-prompt](#biometric-prompt) · [Credentials](glossary.md#c-credentials) · [System surface](glossary.md#w-system) |
<!-- ui-diagram:biometric:end -->

## accounts

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="accounts-root"></a>accounts-root | — | [Accounts](glossary.md#p-accounts) | [Page](glossary.md#w-page) | — | [Accounts](glossary.md#p-accounts) | always |
| <a id="accounts-back"></a>accounts-back | accounts-root | [Banking destinations](glossary.md#c-navigation) | [System surface](glossary.md#w-system) | [Back](glossary.md#a-back) | [Banking destinations](glossary.md#c-navigation); Android system Back control. | always |
| <a id="accounts-app-brand"></a>accounts-app-brand | accounts-root | [App identity](glossary.md#c-app-brand) | [Text](glossary.md#w-text) | — | [App identity](glossary.md#c-app-brand); passive bank-building mark and app wordmark, wrapping within available width while toolbar actions retain their touch targets. | always |
| <a id="accounts-refresh"></a>accounts-refresh | accounts-root | [Bank account](glossary.md#c-account) | [Button](glossary.md#w-button) | [Refresh](glossary.md#a-refresh) | [Bank account](glossary.md#c-account) | always |
| <a id="accounts-privacy"></a>accounts-privacy | accounts-root | [Balance privacy](glossary.md#c-balance) | [Button](glossary.md#w-button) | [Toggle choice](glossary.md#a-toggle) | [Balance privacy](glossary.md#c-balance) | always |
| <a id="accounts-overflow"></a>accounts-overflow | accounts-root | [Toolbar menu](glossary.md#c-overflow) | [Button](glossary.md#w-button) | [Toggle choice](glossary.md#a-toggle) | [Toolbar menu](glossary.md#c-overflow); enabled while idle and no biometric prompt is active. | always |
| <a id="accounts-settings"></a>accounts-settings | accounts-overflow | [SMS assistance](glossary.md#c-sms) | [Button](glossary.md#w-button) | [Open settings](glossary.md#a-settings) | [SMS assistance](glossary.md#c-sms); only while the toolbar menu is expanded. | always |
| <a id="accounts-faq"></a>accounts-faq | accounts-overflow | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open FAQ](glossary.md#a-faq) | [Journey boundary](glossary.md#c-boundary); only while the toolbar menu is expanded. | always |
| <a id="accounts-logout"></a>accounts-logout | accounts-overflow | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Request logout](glossary.md#a-logout) | [Bank session](glossary.md#c-session); only while the toolbar menu is expanded. | always |
| <a id="accounts-read-error"></a>accounts-read-error | accounts-root | [Request feedback](glossary.md#c-feedback) | [Text](glossary.md#w-text) | — | [Request feedback](glossary.md#c-feedback); original bank read error and code inline; retains existing catalogue or successfully loaded earlier pages where applicable; no acknowledgment or automatic retry. | always |
| <a id="accounts-retry-read"></a>accounts-retry-read | accounts-root | [Request feedback](glossary.md#c-feedback) | [Button](glossary.md#w-button) | [Retry read](glossary.md#a-retry-read) | [Request feedback](glossary.md#c-feedback); visible only after the affected account/history read fails; explicit retry repeats only that read. | always |
| <a id="accounts-heading"></a>accounts-heading | accounts-root | [Accounts](glossary.md#p-accounts) | [Text](glossary.md#w-text) | — | Localized [Accounts](glossary.md#p-accounts) heading before passive [status feedback](glossary.md#c-feedback), [money uncertainty](glossary.md#c-marker) and the [account catalogue](glossary.md#c-account), including its explicit empty result. Visible on authenticated account-list home with no selected [account](glossary.md#c-account)/[card](glossary.md#s-cards) and no superseding [session closure](glossary.md#s-logout), connection setup failure or [FAQ](glossary.md#s-settings) surface. | always |
| <a id="accounts-status"></a>accounts-status | accounts-root | [Request feedback](glossary.md#c-feedback) | [Text](glossary.md#w-text) | — | [Request feedback](glossary.md#c-feedback); passive card only when a result/status is present, preserving bank/local wording. A completed [owner reconciliation](glossary.md#c-reconcile) reports the recorded review without repeating the old operation or proving settlement. Retained through account selection and [Back](glossary.md#a-back); the host clears it when starting its next bank request or closing the [bank session](glossary.md#c-session). | always |
| <a id="accounts-guard"></a>accounts-guard | accounts-root | [Money uncertainty marker](glossary.md#c-marker) | [Text](glossary.md#w-text) | — | [Money uncertainty marker](glossary.md#c-marker); only while unresolved marker exists. | always |
| <a id="accounts-list"></a>accounts-list | accounts-root | [Bank account](glossary.md#c-account) | [List](glossary.md#w-list) | — | [Bank account](glossary.md#c-account); empty result explicit; optional cards independent. | always |
| <a id="accounts-row"></a>accounts-row | accounts-list | [Bank account](glossary.md#c-account) | [Button](glossary.md#w-button) | [Choose account](glossary.md#a-select) | [Bank account](glossary.md#c-account); one repeated account row with an [account label](glossary.md#c-party-label), separate masked number, currency and privacy-aware available balance; enabled while idle. | always |
| <a id="accounts-history-entry"></a>accounts-history-entry | accounts-row | [Account activity](glossary.md#c-history) | [Button](glossary.md#w-button) | [Read activity](glossary.md#a-history) | [Account activity](glossary.md#c-history); direct action on each account card, opens retained loaded history or requests its first load. | always |
| <a id="accounts-linked-cards"></a>accounts-linked-cards | accounts-row | [Account-linked cards](glossary.md#c-linked-cards) | [List](glossary.md#w-list) | [Open another journey](glossary.md#a-other) | [Account-linked cards](glossary.md#c-linked-cards); independent compact preview buttons for at most the first two linked cards; absent if none exist. | always |
| <a id="accounts-cards-more"></a>accounts-cards-more | accounts-row | [Account-linked cards](glossary.md#c-linked-cards) | [Button](glossary.md#w-button) | [Show account cards](glossary.md#a-account-cards) | [Account-linked cards](glossary.md#c-linked-cards); separate +N control only when this account has more than two linked cards. | always |
| <a id="accounts-other-cards"></a>accounts-other-cards | accounts-root | [Journey boundary](glossary.md#c-boundary) | [List](glossary.md#w-list) | [Open another journey](glossary.md#a-other) | [Cards](glossary.md#s-cards); unlinked cards, when supplied. | always |
| <a id="accounts-feedback"></a>accounts-feedback | accounts-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Bank request pending](glossary.md#s-busy) · [Error feedback visible](glossary.md#s-error) · [Request feedback](glossary.md#c-feedback) | always |
| <a id="accounts-nav-home"></a>accounts-nav-home | accounts-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-home](glossary.md#a-home) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="accounts-nav-products"></a>accounts-nav-products | accounts-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-products](glossary.md#a-products) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="accounts-nav-services"></a>accounts-nav-services | accounts-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-services](glossary.md#a-services) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="accounts-nav-more"></a>accounts-nav-more | accounts-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-more](glossary.md#a-more) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="accounts-general-transfer"></a>accounts-general-transfer | accounts-root | [Funding account](glossary.md#c-source) | [Button](glossary.md#w-button) | [Open another journey](glossary.md#a-other) | [Funding account](glossary.md#c-source); general transfer entry, explicit owner source selection, idle only. | always |
<!-- ui-diagram:accounts:start -->
```mermaid
flowchart TD
    n0["Accounts"]
    n1["Banking destinations"]
    n2["App identity"]
    n3["Bank account"]
    n4["Balance privacy"]
    n5["Toolbar menu"]
    n6["SMS assistance"]
    n7["Journey boundary"]
    n8["Bank session"]
    n9["Request feedback"]
    n10["Request feedback"]
    n11["Accounts"]
    n12["Request feedback"]
    n13["Money uncertainty marker"]
    n14["Bank account"]
    n15["Bank account"]
    n16["Account activity"]
    n17["Account-linked cards"]
    n18["Account-linked cards"]
    n19["Journey boundary"]
    n20["Request feedback"]
    n21["Banking destinations"]
    n22["Banking destinations"]
    n23["Banking destinations"]
    n24["Banking destinations"]
    n25["Funding account"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n5 --> n6
    n5 --> n7
    n5 --> n8
    n0 --> n9
    n0 --> n10
    n0 --> n11
    n0 --> n12
    n0 --> n13
    n0 --> n14
    n14 --> n15
    n15 --> n16
    n15 --> n17
    n15 --> n18
    n0 --> n19
    n0 --> n20
    n0 --> n21
    n0 --> n22
    n0 --> n23
    n0 --> n24
    n0 --> n25
```

| Node | Reference |
| --- | --- |
| n0 | [accounts-root](#accounts-root) · [Accounts](glossary.md#p-accounts) · [Page](glossary.md#w-page) |
| n1 | [accounts-back](#accounts-back) · [Banking destinations](glossary.md#c-navigation) · [System surface](glossary.md#w-system) |
| n2 | [accounts-app-brand](#accounts-app-brand) · [App identity](glossary.md#c-app-brand) · [Text](glossary.md#w-text) |
| n3 | [accounts-refresh](#accounts-refresh) · [Bank account](glossary.md#c-account) · [Button](glossary.md#w-button) |
| n4 | [accounts-privacy](#accounts-privacy) · [Balance privacy](glossary.md#c-balance) · [Button](glossary.md#w-button) |
| n5 | [accounts-overflow](#accounts-overflow) · [Toolbar menu](glossary.md#c-overflow) · [Button](glossary.md#w-button) |
| n6 | [accounts-settings](#accounts-settings) · [SMS assistance](glossary.md#c-sms) · [Button](glossary.md#w-button) |
| n7 | [accounts-faq](#accounts-faq) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n8 | [accounts-logout](#accounts-logout) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n9 | [accounts-read-error](#accounts-read-error) · [Request feedback](glossary.md#c-feedback) · [Text](glossary.md#w-text) |
| n10 | [accounts-retry-read](#accounts-retry-read) · [Request feedback](glossary.md#c-feedback) · [Button](glossary.md#w-button) |
| n11 | [accounts-heading](#accounts-heading) · [Accounts](glossary.md#p-accounts) · [Text](glossary.md#w-text) |
| n12 | [accounts-status](#accounts-status) · [Request feedback](glossary.md#c-feedback) · [Text](glossary.md#w-text) |
| n13 | [accounts-guard](#accounts-guard) · [Money uncertainty marker](glossary.md#c-marker) · [Text](glossary.md#w-text) |
| n14 | [accounts-list](#accounts-list) · [Bank account](glossary.md#c-account) · [List](glossary.md#w-list) |
| n15 | [accounts-row](#accounts-row) · [Bank account](glossary.md#c-account) · [Button](glossary.md#w-button) |
| n16 | [accounts-history-entry](#accounts-history-entry) · [Account activity](glossary.md#c-history) · [Button](glossary.md#w-button) |
| n17 | [accounts-linked-cards](#accounts-linked-cards) · [Account-linked cards](glossary.md#c-linked-cards) · [List](glossary.md#w-list) |
| n18 | [accounts-cards-more](#accounts-cards-more) · [Account-linked cards](glossary.md#c-linked-cards) · [Button](glossary.md#w-button) |
| n19 | [accounts-other-cards](#accounts-other-cards) · [Journey boundary](glossary.md#c-boundary) · [List](glossary.md#w-list) |
| n20 | [accounts-feedback](#accounts-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
| n21 | [accounts-nav-home](#accounts-nav-home) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n22 | [accounts-nav-products](#accounts-nav-products) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n23 | [accounts-nav-services](#accounts-nav-services) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n24 | [accounts-nav-more](#accounts-nav-more) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n25 | [accounts-general-transfer](#accounts-general-transfer) · [Funding account](glossary.md#c-source) · [Button](glossary.md#w-button) |
<!-- ui-diagram:accounts:end -->

## details

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="details-root"></a>details-root | — | [Account details](glossary.md#p-details) | [Page](glossary.md#w-page) | — | [Account details](glossary.md#p-details) | always |
| <a id="details-back"></a>details-back | details-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back) | always |
| <a id="details-app-brand"></a>details-app-brand | details-root | [App identity](glossary.md#c-app-brand) | [Text](glossary.md#w-text) | — | [App identity](glossary.md#c-app-brand); passive bank-building mark and app wordmark, wrapping within available width while toolbar actions retain their touch targets. | always |
| <a id="details-refresh"></a>details-refresh | details-root | [Bank account](glossary.md#c-account) | [Button](glossary.md#w-button) | [Refresh](glossary.md#a-refresh) | [Bank account](glossary.md#c-account) | always |
| <a id="details-privacy"></a>details-privacy | details-root | [Balance privacy](glossary.md#c-balance) | [Button](glossary.md#w-button) | [Toggle choice](glossary.md#a-toggle) | [Balance privacy](glossary.md#c-balance) | always |
| <a id="details-overflow"></a>details-overflow | details-root | [Toolbar menu](glossary.md#c-overflow) | [Button](glossary.md#w-button) | [Toggle choice](glossary.md#a-toggle) | [Toolbar menu](glossary.md#c-overflow); enabled while idle and no biometric prompt is active. | always |
| <a id="details-settings"></a>details-settings | details-overflow | [SMS assistance](glossary.md#c-sms) | [Button](glossary.md#w-button) | [Open settings](glossary.md#a-settings) | [SMS assistance](glossary.md#c-sms); only while the toolbar menu is expanded. | always |
| <a id="details-faq"></a>details-faq | details-overflow | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open FAQ](glossary.md#a-faq) | [Journey boundary](glossary.md#c-boundary); only while the toolbar menu is expanded. | always |
| <a id="details-logout"></a>details-logout | details-overflow | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Request logout](glossary.md#a-logout) | [Bank session](glossary.md#c-session); only while the toolbar menu is expanded. | always |
| <a id="details-read-error"></a>details-read-error | details-root | [Request feedback](glossary.md#c-feedback) | [Text](glossary.md#w-text) | — | [Request feedback](glossary.md#c-feedback); original bank read error and code inline; retains existing catalogue or successfully loaded earlier pages where applicable; no acknowledgment or automatic retry. | always |
| <a id="details-retry-read"></a>details-retry-read | details-root | [Request feedback](glossary.md#c-feedback) | [Button](glossary.md#w-button) | [Retry read](glossary.md#a-retry-read) | [Request feedback](glossary.md#c-feedback); visible only after the affected account/history read fails; explicit retry repeats only that read; successful catalogue reload rematches the same selected ID/currency to current values, or clears unavailable selection. | always |
| <a id="details-summary"></a>details-summary | details-root | [Bank account](glossary.md#c-account) | [Text](glossary.md#w-text) | — | [Bank account](glossary.md#c-account); [account label](glossary.md#c-party-label) heading without a repeated masked-number/currency subtitle, followed by available balance and currency with no deposit-balance caption (credit products retain their available-credit label); the separate [account-number row](glossary.md#c-number) retains disclosure and copy. Successful catalogue refresh or Retry replaces the selected ID/currency row with current bank values and matching product/card associations. | always |
| <a id="details-cards"></a>details-cards | details-root | [Account-linked cards](glossary.md#c-linked-cards) | [List](glossary.md#w-list) | [Open another journey](glossary.md#a-other) | [Cards](glossary.md#s-cards); full linked-card panel only when cards exist. | always |
| <a id="details-status"></a>details-status | details-root | [Request feedback](glossary.md#c-feedback) | [Text](glossary.md#w-text) | — | [Request feedback](glossary.md#c-feedback); passive card only when a result/status is present, preserving bank/local wording. A completed [owner reconciliation](glossary.md#c-reconcile) reports the recorded review without repeating the old operation or proving settlement. Retained through account selection and [Back](glossary.md#a-back); the host clears it when starting its next bank request or closing the [bank session](glossary.md#c-session). | always |
| <a id="details-guard"></a>details-guard | details-root | [Money uncertainty marker](glossary.md#c-marker) | [Text](glossary.md#w-text) | — | [Money uncertainty marker](glossary.md#c-marker); only while unresolved marker exists. | always |
| <a id="details-number"></a>details-number | details-root | [Account number](glossary.md#c-number) | [Text](glossary.md#w-text) | — | [Account number](glossary.md#c-number); non-credit products only. | always |
| <a id="details-reveal"></a>details-reveal | details-root | [Account number](glossary.md#c-number) | [Button](glossary.md#w-button) | [Toggle choice](glossary.md#a-toggle) | [Account number](glossary.md#c-number); non-credit products only. | always |
| <a id="details-copy"></a>details-copy | details-root | [Account number](glossary.md#c-number) | [Button](glossary.md#w-button) | [Copy sensitive value](glossary.md#a-copy) | [Account number](glossary.md#c-number); non-credit products only. | always |
| <a id="details-actions"></a>details-actions | details-root | [Account actions](glossary.md#c-account-actions) | [Named section](glossary.md#w-section) | — | [Account actions](glossary.md#c-account-actions); visible heading and group for credit and non-credit products, following any [account number](glossary.md#c-number) controls. | always |
| <a id="details-transfer"></a>details-transfer | details-actions | [Funding account](glossary.md#c-source) | [Button](glossary.md#w-button) | [Start transfer](glossary.md#a-transfer) | [Funding account](glossary.md#c-source); non-credit products only. | always |
| <a id="details-scan"></a>details-scan | details-actions | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open another journey](glossary.md#a-other) | [Recipient QR](glossary.md#s-qr); scan icon beside transfer, non-credit products only. | always |
| <a id="details-payment"></a>details-payment | details-actions | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open another journey](glossary.md#a-other) | [Other transfers and payments](glossary.md#s-other-transfer); non-credit products only. | always |
| <a id="details-history"></a>details-history | details-actions | [Account activity](glossary.md#c-history) | [Button](glossary.md#w-button) | [Read activity](glossary.md#a-history) | [Account activity](glossary.md#c-history) | always |
| <a id="details-statements"></a>details-statements | details-actions | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open another journey](glossary.md#a-other) | [Statements](glossary.md#s-statements); supported products only. | always |
| <a id="details-share-qr"></a>details-share-qr | details-actions | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open another journey](glossary.md#a-other) | [Recipient QR](glossary.md#s-qr); non-credit products only. | always |
| <a id="details-feedback"></a>details-feedback | details-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Bank request pending](glossary.md#s-busy) · [Error feedback visible](glossary.md#s-error) · [Request feedback](glossary.md#c-feedback) | always |

<!-- ui-diagram:details:start -->
```mermaid
flowchart TD
    n0["Account details"]
    n1["Bank session"]
    n2["App identity"]
    n3["Bank account"]
    n4["Balance privacy"]
    n5["Toolbar menu"]
    n6["SMS assistance"]
    n7["Journey boundary"]
    n8["Bank session"]
    n9["Request feedback"]
    n10["Request feedback"]
    n11["Bank account"]
    n12["Account-linked cards"]
    n13["Request feedback"]
    n14["Money uncertainty marker"]
    n15["Account number"]
    n16["Account number"]
    n17["Account number"]
    n18["Account actions"]
    n19["Funding account"]
    n20["Journey boundary"]
    n21["Journey boundary"]
    n22["Account activity"]
    n23["Journey boundary"]
    n24["Journey boundary"]
    n25["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n5 --> n6
    n5 --> n7
    n5 --> n8
    n0 --> n9
    n0 --> n10
    n0 --> n11
    n0 --> n12
    n0 --> n13
    n0 --> n14
    n0 --> n15
    n0 --> n16
    n0 --> n17
    n0 --> n18
    n18 --> n19
    n18 --> n20
    n18 --> n21
    n18 --> n22
    n18 --> n23
    n18 --> n24
    n0 --> n25
```

| Node | Reference |
| --- | --- |
| n0 | [details-root](#details-root) · [Account details](glossary.md#p-details) · [Page](glossary.md#w-page) |
| n1 | [details-back](#details-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n2 | [details-app-brand](#details-app-brand) · [App identity](glossary.md#c-app-brand) · [Text](glossary.md#w-text) |
| n3 | [details-refresh](#details-refresh) · [Bank account](glossary.md#c-account) · [Button](glossary.md#w-button) |
| n4 | [details-privacy](#details-privacy) · [Balance privacy](glossary.md#c-balance) · [Button](glossary.md#w-button) |
| n5 | [details-overflow](#details-overflow) · [Toolbar menu](glossary.md#c-overflow) · [Button](glossary.md#w-button) |
| n6 | [details-settings](#details-settings) · [SMS assistance](glossary.md#c-sms) · [Button](glossary.md#w-button) |
| n7 | [details-faq](#details-faq) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n8 | [details-logout](#details-logout) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n9 | [details-read-error](#details-read-error) · [Request feedback](glossary.md#c-feedback) · [Text](glossary.md#w-text) |
| n10 | [details-retry-read](#details-retry-read) · [Request feedback](glossary.md#c-feedback) · [Button](glossary.md#w-button) |
| n11 | [details-summary](#details-summary) · [Bank account](glossary.md#c-account) · [Text](glossary.md#w-text) |
| n12 | [details-cards](#details-cards) · [Account-linked cards](glossary.md#c-linked-cards) · [List](glossary.md#w-list) |
| n13 | [details-status](#details-status) · [Request feedback](glossary.md#c-feedback) · [Text](glossary.md#w-text) |
| n14 | [details-guard](#details-guard) · [Money uncertainty marker](glossary.md#c-marker) · [Text](glossary.md#w-text) |
| n15 | [details-number](#details-number) · [Account number](glossary.md#c-number) · [Text](glossary.md#w-text) |
| n16 | [details-reveal](#details-reveal) · [Account number](glossary.md#c-number) · [Button](glossary.md#w-button) |
| n17 | [details-copy](#details-copy) · [Account number](glossary.md#c-number) · [Button](glossary.md#w-button) |
| n18 | [details-actions](#details-actions) · [Account actions](glossary.md#c-account-actions) · [Named section](glossary.md#w-section) |
| n19 | [details-transfer](#details-transfer) · [Funding account](glossary.md#c-source) · [Button](glossary.md#w-button) |
| n20 | [details-scan](#details-scan) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n21 | [details-payment](#details-payment) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n22 | [details-history](#details-history) · [Account activity](glossary.md#c-history) · [Button](glossary.md#w-button) |
| n23 | [details-statements](#details-statements) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n24 | [details-share-qr](#details-share-qr) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n25 | [details-feedback](#details-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:details:end -->

## history

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="history-root"></a>history-root | — | [Account history](glossary.md#p-history) | [Page](glossary.md#w-page) | — | [Account history](glossary.md#p-history) | always |
| <a id="history-back"></a>history-back | history-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back) | always |
| <a id="history-app-brand"></a>history-app-brand | history-root | [App identity](glossary.md#c-app-brand) | [Text](glossary.md#w-text) | — | [App identity](glossary.md#c-app-brand); passive bank-building mark and app wordmark, wrapping within available width while toolbar actions retain their touch targets. | always |
| <a id="history-refresh"></a>history-refresh | history-root | [Bank account](glossary.md#c-account) | [Button](glossary.md#w-button) | [Refresh](glossary.md#a-refresh) | [Bank account](glossary.md#c-account) | always |
| <a id="history-privacy"></a>history-privacy | history-root | [Balance privacy](glossary.md#c-balance) | [Button](glossary.md#w-button) | [Toggle choice](glossary.md#a-toggle) | [Balance privacy](glossary.md#c-balance) | always |
| <a id="history-overflow"></a>history-overflow | history-root | [Toolbar menu](glossary.md#c-overflow) | [Button](glossary.md#w-button) | [Toggle choice](glossary.md#a-toggle) | [Toolbar menu](glossary.md#c-overflow); enabled while idle and no biometric prompt is active. | always |
| <a id="history-settings"></a>history-settings | history-overflow | [SMS assistance](glossary.md#c-sms) | [Button](glossary.md#w-button) | [Open settings](glossary.md#a-settings) | [SMS assistance](glossary.md#c-sms); only while the toolbar menu is expanded. | always |
| <a id="history-faq"></a>history-faq | history-overflow | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open FAQ](glossary.md#a-faq) | [Journey boundary](glossary.md#c-boundary); only while the toolbar menu is expanded. | always |
| <a id="history-logout"></a>history-logout | history-overflow | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Request logout](glossary.md#a-logout) | [Bank session](glossary.md#c-session); only while the toolbar menu is expanded. | always |
| <a id="history-read-error"></a>history-read-error | history-root | [Request feedback](glossary.md#c-feedback) | [Text](glossary.md#w-text) | — | [Request feedback](glossary.md#c-feedback); original bank read error and code inline; retains existing catalogue or successfully loaded earlier pages where applicable; no acknowledgment or automatic retry. | always |
| <a id="history-retry-read"></a>history-retry-read | history-root | [Request feedback](glossary.md#c-feedback) | [Button](glossary.md#w-button) | [Retry read](glossary.md#a-retry-read) | [Request feedback](glossary.md#c-feedback); visible only after the affected account/history read fails; explicit retry repeats only that read. | always |
| <a id="history-summary"></a>history-summary | history-root | [Bank account](glossary.md#c-account) | [Text](glossary.md#w-text) | — | [Bank account](glossary.md#c-account); [account label](glossary.md#c-party-label) heading without a repeated masked-number/currency subtitle, followed by available balance and currency without a deposit-balance caption (credit products retain their available-credit label). | always |
| <a id="history-status"></a>history-status | history-root | [Request feedback](glossary.md#c-feedback) | [Text](glossary.md#w-text) | — | [Request feedback](glossary.md#c-feedback); passive card only when a result/status is present, preserving bank/local wording. A completed [owner reconciliation](glossary.md#c-reconcile) reports the recorded review without repeating the old operation or proving settlement. Retained through account selection and [Back](glossary.md#a-back); the host clears it when starting its next bank request or closing the [bank session](glossary.md#c-session). | always |
| <a id="history-guard"></a>history-guard | history-root | [Money uncertainty marker](glossary.md#c-marker) | [Text](glossary.md#w-text) | — | [Money uncertainty marker](glossary.md#c-marker); only while unresolved marker exists. | always |
| <a id="history-reconcile"></a>history-reconcile | history-root | [Money uncertainty marker](glossary.md#c-marker) | [Button](glossary.md#w-button) | [Open reconciliation](glossary.md#a-ask-reconcile) | [Money uncertainty marker](glossary.md#c-marker) · [Owner reconciliation](glossary.md#c-reconcile); only when history loaded and marker present. | [History loaded](glossary.md#s-history) |
| <a id="history-number"></a>history-number | history-root | [Account number](glossary.md#c-number) | [Text](glossary.md#w-text) | — | [Account number](glossary.md#c-number) | always |
| <a id="history-reveal"></a>history-reveal | history-root | [Account number](glossary.md#c-number) | [Button](glossary.md#w-button) | [Toggle choice](glossary.md#a-toggle) | [Account number](glossary.md#c-number) | always |
| <a id="history-copy"></a>history-copy | history-root | [Account number](glossary.md#c-number) | [Button](glossary.md#w-button) | [Copy sensitive value](glossary.md#a-copy) | [Account number](glossary.md#c-number) | always |
| <a id="history-search"></a>history-search | history-root | [Account activity](glossary.md#c-history) | [Field](glossary.md#w-field) | [Edit value](glossary.md#a-edit) | [Account activity](glossary.md#c-history) | always |
| <a id="history-direction"></a>history-direction | history-root | [Account activity](glossary.md#c-history) | [Choice group](glossary.md#w-choice) | [Edit value](glossary.md#a-edit) | [Account activity](glossary.md#c-history) | always |
| <a id="history-counts"></a>history-counts | history-root | [Account activity](glossary.md#c-history) | [Text](glossary.md#w-text) | — | [Account activity](glossary.md#c-history) | [History loaded](glossary.md#s-history) |
| <a id="history-export"></a>history-export | history-root | [Activity CSV export](glossary.md#c-export) | [Button](glossary.md#w-button) | [Share bank evidence](glossary.md#a-share) | [Activity CSV export](glossary.md#c-export); visible whenever history is loaded; enabled only with nonempty filtered rows. | [History loaded](glossary.md#s-history) |
| <a id="history-export-explanation"></a>history-export-explanation | history-root | [Activity CSV export](glossary.md#c-export) | [Text](glossary.md#w-text) | — | [Activity CSV export](glossary.md#c-export); passive explanation that only loaded, filtered rows are included. | [History loaded](glossary.md#s-history) |
| <a id="history-export-error"></a>history-export-error | history-root | [Request feedback](glossary.md#c-feedback) | [Text](glossary.md#w-text) | — | [Activity CSV export](glossary.md#c-export) · [Request feedback](glossary.md#c-feedback); passive local file/share failure only when present, without dismissal. Retained across filter edits and history refresh in the same component/account; cleared by a successful export or component/account recreation, independently of bank modal feedback. Retry through the enabled export button. | always |
| <a id="history-rows"></a>history-rows | history-root | [Account activity](glossary.md#c-history) | [List](glossary.md#w-list) | — | [Account activity](glossary.md#c-history) | always |
| <a id="history-view-receipt"></a>history-view-receipt | history-rows | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [View transaction receipt](glossary.md#a-open-receipt) | [Account activity](glossary.md#c-history) · [Receipt PDF](glossary.md#c-receipt-pdf); one action for every loaded row, including credits and rows without a reference. | [History loaded](glossary.md#s-history) |
| <a id="history-more"></a>history-more | history-root | [Account activity](glossary.md#c-history) | [Button](glossary.md#w-button) | [Read activity](glossary.md#a-history) | [Account activity](glossary.md#c-history); only when bank total exceeds loaded count. | [History loaded](glossary.md#s-history) |
| <a id="history-feedback"></a>history-feedback | history-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Bank request pending](glossary.md#s-busy) · [Error feedback visible](glossary.md#s-error) · [Request feedback](glossary.md#c-feedback) | always |

<!-- ui-diagram:history:start -->
```mermaid
flowchart TD
    n0["Account history"]
    n1["Bank session"]
    n2["App identity"]
    n3["Bank account"]
    n4["Balance privacy"]
    n5["Toolbar menu"]
    n6["SMS assistance"]
    n7["Journey boundary"]
    n8["Bank session"]
    n9["Request feedback"]
    n10["Request feedback"]
    n11["Bank account"]
    n12["Request feedback"]
    n13["Money uncertainty marker"]
    n14["Money uncertainty marker"]
    n15["Account number"]
    n16["Account number"]
    n17["Account number"]
    n18["Account activity"]
    n19["Account activity"]
    n20["Account activity"]
    n21["Activity CSV export"]
    n22["Activity CSV export"]
    n23["Request feedback"]
    n24["Account activity"]
    n25["Receipt PDF"]
    n26["Account activity"]
    n27["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n5 --> n6
    n5 --> n7
    n5 --> n8
    n0 --> n9
    n0 --> n10
    n0 --> n11
    n0 --> n12
    n0 --> n13
    n0 --> n14
    n0 --> n15
    n0 --> n16
    n0 --> n17
    n0 --> n18
    n0 --> n19
    n0 --> n20
    n0 --> n21
    n0 --> n22
    n0 --> n23
    n0 --> n24
    n24 --> n25
    n0 --> n26
    n0 --> n27
```

| Node | Reference |
| --- | --- |
| n0 | [history-root](#history-root) · [Account history](glossary.md#p-history) · [Page](glossary.md#w-page) |
| n1 | [history-back](#history-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n2 | [history-app-brand](#history-app-brand) · [App identity](glossary.md#c-app-brand) · [Text](glossary.md#w-text) |
| n3 | [history-refresh](#history-refresh) · [Bank account](glossary.md#c-account) · [Button](glossary.md#w-button) |
| n4 | [history-privacy](#history-privacy) · [Balance privacy](glossary.md#c-balance) · [Button](glossary.md#w-button) |
| n5 | [history-overflow](#history-overflow) · [Toolbar menu](glossary.md#c-overflow) · [Button](glossary.md#w-button) |
| n6 | [history-settings](#history-settings) · [SMS assistance](glossary.md#c-sms) · [Button](glossary.md#w-button) |
| n7 | [history-faq](#history-faq) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n8 | [history-logout](#history-logout) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n9 | [history-read-error](#history-read-error) · [Request feedback](glossary.md#c-feedback) · [Text](glossary.md#w-text) |
| n10 | [history-retry-read](#history-retry-read) · [Request feedback](glossary.md#c-feedback) · [Button](glossary.md#w-button) |
| n11 | [history-summary](#history-summary) · [Bank account](glossary.md#c-account) · [Text](glossary.md#w-text) |
| n12 | [history-status](#history-status) · [Request feedback](glossary.md#c-feedback) · [Text](glossary.md#w-text) |
| n13 | [history-guard](#history-guard) · [Money uncertainty marker](glossary.md#c-marker) · [Text](glossary.md#w-text) |
| n14 | [history-reconcile](#history-reconcile) · [Money uncertainty marker](glossary.md#c-marker) · [Button](glossary.md#w-button) |
| n15 | [history-number](#history-number) · [Account number](glossary.md#c-number) · [Text](glossary.md#w-text) |
| n16 | [history-reveal](#history-reveal) · [Account number](glossary.md#c-number) · [Button](glossary.md#w-button) |
| n17 | [history-copy](#history-copy) · [Account number](glossary.md#c-number) · [Button](glossary.md#w-button) |
| n18 | [history-search](#history-search) · [Account activity](glossary.md#c-history) · [Field](glossary.md#w-field) |
| n19 | [history-direction](#history-direction) · [Account activity](glossary.md#c-history) · [Choice group](glossary.md#w-choice) |
| n20 | [history-counts](#history-counts) · [Account activity](glossary.md#c-history) · [Text](glossary.md#w-text) |
| n21 | [history-export](#history-export) · [Activity CSV export](glossary.md#c-export) · [Button](glossary.md#w-button) |
| n22 | [history-export-explanation](#history-export-explanation) · [Activity CSV export](glossary.md#c-export) · [Text](glossary.md#w-text) |
| n23 | [history-export-error](#history-export-error) · [Request feedback](glossary.md#c-feedback) · [Text](glossary.md#w-text) |
| n24 | [history-rows](#history-rows) · [Account activity](glossary.md#c-history) · [List](glossary.md#w-list) |
| n25 | [history-view-receipt](#history-view-receipt) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n26 | [history-more](#history-more) · [Account activity](glossary.md#c-history) · [Button](glossary.md#w-button) |
| n27 | [history-feedback](#history-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:history:end -->

## transfer

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="transfer-root"></a>transfer-root | — | [Own-account transfer](glossary.md#p-transfer) | [Page](glossary.md#w-page) | — | [Own-account transfer](glossary.md#p-transfer) | always |
| <a id="transfer-back"></a>transfer-back | transfer-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back) | always |
| <a id="transfer-options-loading"></a>transfer-options-loading | transfer-root | [Transfer choices loading](glossary.md#c-options-loading) | [Inline progress](glossary.md#w-progress) | — | [Transfer choices loading](glossary.md#c-options-loading); inline spinner and localized polite status while initial, renewed or retried preparation is pending. No modal; completed category choices and editing remain usable. | always |
| <a id="transfer-kind"></a>transfer-kind | transfer-root | [Transfer kind](glossary.md#c-kind) | [Choice group](glossary.md#w-choice) | [Choose transfer kind](glossary.md#a-kind) | [Transfer kind](glossary.md#c-kind); optional All/Own/Santa Cruz/Other category filters above the selectors; a different category shows an empty active [destination](glossary.md#c-destination) and resets picker search; returning to the last chosen recipient’s category or All restores that choice. Choosing another recipient replaces the remembered choice. [Funding](glossary.md#c-source), [amount](glossary.md#c-amount) and [memo](glossary.md#c-memo) remain; no hidden recipient may be quoted. An active filter matches an explicitly requested newly registered [destination](glossary.md#c-destination); All remains All. | always |
| <a id="transfer-source"></a>transfer-source | transfer-root | [Funding account](glossary.md#c-source) | [Account picker](glossary.md#w-picker) | [Open picker](glossary.md#a-picker) · [Search choices](glossary.md#a-search) · [Choose account](glossary.md#a-select) | [Funding account](glossary.md#c-source); [account label](glossary.md#c-party-label) uses readable name/type and masked digits, with available funds on the secondary row and selected-field supporting text; full-number/currency normalization accepts leading zeros and bank currency aliases without suffix or ambiguous matches. Privacy masks funds and missing values stay absent. Sole eligible initial payer preselected and visible; multiple choices require explicit selection. Choosing a different [destination](glossary.md#c-destination) within the same loaded context leaves funding unchanged. Retained funding uses one compatible full-account/currency match, preserving previously known bank/type/record constraints across missing metadata; conflict or ambiguity clears the displayed selection and blocks quoting until explicitly corrected. | [General transfer draft](glossary.md#s-transfer-general) |
| <a id="transfer-fixed-source"></a>transfer-fixed-source | transfer-root | [Funding account](glossary.md#c-source) | [Text](glossary.md#w-text) | — | [Funding account](glossary.md#c-source); [account label](glossary.md#c-party-label) uses the same compact name/type and masked digits as the funding picker, with currency and available funds on a separate supporting line respecting privacy; shown when exactly resolved in the current bank context. Bank-mask text is bounded to six digits for accounts and four for cards; raw bank names/aliases and request identity remain intact. | [Account-scoped transfer draft](glossary.md#s-transfer-fixed) |
| <a id="transfer-destination"></a>transfer-destination | transfer-root | [Destination account](glossary.md#c-destination) | [Account picker](glossary.md#w-picker) | [Open picker](glossary.md#a-picker) · [Search choices](glossary.md#a-search) · [Choose account](glossary.md#a-select) | [Destination account](glossary.md#c-destination); [account labels](glossary.md#c-party-label) separate packed holder/name text from known masked destination identifiers; unified own/same-bank/other-bank results retain kind and raw registration/destination identities; search uses the actual bank destination number and display preserves safe bounded bank masks and remasks plain or overlong values, with card suffixes capped at four digits and deposit suffixes at six. Category and bank names are not repeated when identical. Typing clears identity until selection; a pending opening waits for ready options in the selected [category filter](glossary.md#c-kind), enabled input and restored Activity window focus. | always |
| <a id="transfer-add"></a>transfer-add | transfer-root | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Add beneficiary](glossary.md#a-beneficiary) | [Journey boundary](glossary.md#c-boundary); visible Other banks [filter](glossary.md#c-kind) seeds the add-form default only, without selecting a transfer recipient or quoting/submitting money. | always |
| <a id="transfer-destination-unavailable"></a>transfer-destination-unavailable | transfer-root | [Destination account](glossary.md#c-destination) · [Request feedback](glossary.md#c-feedback) | [Text](glossary.md#w-text) | — | [Request feedback](glossary.md#c-feedback); only when the requested target could not be uniquely offered or a retained destination key does not currently resolve. Existing bank-list selection remains explicit; no fallback. Applies to own, saved-recipient, card or service destinations where this shared form is used. | always |
| <a id="transfer-catalogue"></a>transfer-catalogue | transfer-root | [Funding account](glossary.md#c-source) · [Destination account](glossary.md#c-destination) | [Text](glossary.md#w-text) | — | [Funding account](glossary.md#c-source) · [Destination account](glossary.md#c-destination); unavailable fixed or explicitly chosen source explained inline only after active options load; an untouched general picker shows no selected-source error. Per-category read failure explained inline with its actual readable bank message/code when supplied and localized category label; other read failures use localized query feedback. Bank text stays unchanged on language changes, which do not repeat reads; explicit retry is available without changing valid selections. After active options load, empty funding is reported independently. Destination emptiness uses the filtered unique merged choices only when no relevant category read failed; failed reads retain Retry without claiming an empty destination list. | always |
| <a id="transfer-retry"></a>transfer-retry | transfer-root | [Request feedback](glossary.md#c-feedback) | [Button](glossary.md#w-button) | [Retry read](glossary.md#a-retry-read) | [Funding account](glossary.md#c-source) · [Destination account](glossary.md#c-destination); only after a context read fails, retries fresh bank destinations without submitting funds. | always |
| <a id="transfer-inline-feedback"></a>transfer-inline-feedback | transfer-root | [Request feedback](glossary.md#c-feedback) | [Text](glossary.md#w-text) | — | [Request feedback](glossary.md#c-feedback); field-level amount, memo and selection failures or rejected preflight preserve the editable draft; invalid optional memo opens its disclosure. | always |
| <a id="transfer-amount"></a>transfer-amount | transfer-root | [Principal amount](glossary.md#c-amount) | [Field](glossary.md#w-field) | [Edit value](glossary.md#a-edit) | [Principal amount](glossary.md#c-amount); after options load. | always |
| <a id="transfer-memo-toggle"></a>transfer-memo-toggle | transfer-root | [Optional details](glossary.md#c-disclosure) | [Button](glossary.md#w-button) | [Toggle choice](glossary.md#a-toggle) | [Transfer memo](glossary.md#c-memo); initially collapsed, preserves text when closed. | always |
| <a id="transfer-memo"></a>transfer-memo | transfer-root | [Transfer memo](glossary.md#c-memo) | [Field](glossary.md#w-field) | [Edit value](glossary.md#a-edit) | [Transfer memo](glossary.md#c-memo); after options load and only while optional memo is expanded. | always |
| <a id="transfer-quote-help"></a>transfer-quote-help | transfer-root | [Bank quote](glossary.md#c-quote) | [Text](glossary.md#w-text) | — | [Bank quote](glossary.md#c-quote) | always |
| <a id="transfer-next"></a>transfer-next | transfer-root | [Bank quote](glossary.md#c-quote) | [Button](glossary.md#w-button) | [Request quote](glossary.md#a-quote) | [Funding account](glossary.md#c-source) · [Bank quote](glossary.md#c-quote); requires finished [choice preparation](glossary.md#c-options-loading), options and eligible fixed payer. | always |
| <a id="transfer-feedback"></a>transfer-feedback | transfer-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | — | [Bank request pending](glossary.md#s-busy); correctable errors use inline [request feedback](glossary.md#c-feedback). | always |

<!-- ui-diagram:transfer:start -->
```mermaid
flowchart TD
    n0["Own-account transfer"]
    n1["Bank session"]
    n2["Transfer choices loading"]
    n3["Transfer kind"]
    n4["Funding account"]
    n5["Funding account"]
    n6["Destination account"]
    n7["Journey boundary"]
    n8["Destination account / Request feedback"]
    n9["Funding account / Destination account"]
    n10["Request feedback"]
    n11["Request feedback"]
    n12["Principal amount"]
    n13["Optional details"]
    n14["Transfer memo"]
    n15["Bank quote"]
    n16["Bank quote"]
    n17["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n0 --> n6
    n0 --> n7
    n0 --> n8
    n0 --> n9
    n0 --> n10
    n0 --> n11
    n0 --> n12
    n0 --> n13
    n0 --> n14
    n0 --> n15
    n0 --> n16
    n0 --> n17
```

| Node | Reference |
| --- | --- |
| n0 | [transfer-root](#transfer-root) · [Own-account transfer](glossary.md#p-transfer) · [Page](glossary.md#w-page) |
| n1 | [transfer-back](#transfer-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n2 | [transfer-options-loading](#transfer-options-loading) · [Transfer choices loading](glossary.md#c-options-loading) · [Inline progress](glossary.md#w-progress) |
| n3 | [transfer-kind](#transfer-kind) · [Transfer kind](glossary.md#c-kind) · [Choice group](glossary.md#w-choice) |
| n4 | [transfer-source](#transfer-source) · [Funding account](glossary.md#c-source) · [Account picker](glossary.md#w-picker) |
| n5 | [transfer-fixed-source](#transfer-fixed-source) · [Funding account](glossary.md#c-source) · [Text](glossary.md#w-text) |
| n6 | [transfer-destination](#transfer-destination) · [Destination account](glossary.md#c-destination) · [Account picker](glossary.md#w-picker) |
| n7 | [transfer-add](#transfer-add) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n8 | [transfer-destination-unavailable](#transfer-destination-unavailable) · [Destination account](glossary.md#c-destination) · [Request feedback](glossary.md#c-feedback) · [Text](glossary.md#w-text) |
| n9 | [transfer-catalogue](#transfer-catalogue) · [Funding account](glossary.md#c-source) · [Destination account](glossary.md#c-destination) · [Text](glossary.md#w-text) |
| n10 | [transfer-retry](#transfer-retry) · [Request feedback](glossary.md#c-feedback) · [Button](glossary.md#w-button) |
| n11 | [transfer-inline-feedback](#transfer-inline-feedback) · [Request feedback](glossary.md#c-feedback) · [Text](glossary.md#w-text) |
| n12 | [transfer-amount](#transfer-amount) · [Principal amount](glossary.md#c-amount) · [Field](glossary.md#w-field) |
| n13 | [transfer-memo-toggle](#transfer-memo-toggle) · [Optional details](glossary.md#c-disclosure) · [Button](glossary.md#w-button) |
| n14 | [transfer-memo](#transfer-memo) · [Transfer memo](glossary.md#c-memo) · [Field](glossary.md#w-field) |
| n15 | [transfer-quote-help](#transfer-quote-help) · [Bank quote](glossary.md#c-quote) · [Text](glossary.md#w-text) |
| n16 | [transfer-next](#transfer-next) · [Bank quote](glossary.md#c-quote) · [Button](glossary.md#w-button) |
| n17 | [transfer-feedback](#transfer-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:transfer:end -->

## review

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="review-root"></a>review-root | — | [Transfer review](glossary.md#p-review) | [Page](glossary.md#w-page) | — | [Transfer review](glossary.md#p-review) | always |
| <a id="review-back"></a>review-back | review-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back); toolbar and system Back restore the populated draft and invalidate the old quote without sending money. | always |
| <a id="review-parties"></a>review-parties | review-root | [Funding account](glossary.md#c-source) · [Destination account](glossary.md#c-destination) · [Transfer memo](glossary.md#c-memo) | [Text](glossary.md#w-text) | — | [Funding account](glossary.md#c-source) · [Destination account](glossary.md#c-destination) · [Transfer memo](glossary.md#c-memo); review destination display bounds server-provided masks to four card digits or at most six account digits and uses the safe mask when no bank name/alias is supplied; raw quote/request identity stays intact. | always |
| <a id="review-network"></a>review-network | review-root | [Bank network](glossary.md#c-network) | [Choice group](glossary.md#w-choice) | [Choose bank network](glossary.md#a-network) | [Bank network](glossary.md#c-network); only when choices offered, with bank policy. | always |
| <a id="review-amounts"></a>review-amounts | review-root | [Bank quote](glossary.md#c-quote) | [Text](glossary.md#w-text) | — | [Bank quote](glossary.md#c-quote); destination principal and its currency remain primary; source principal stays visible when its amount or currency differs. Only when the bank quote can be formatted for display. | always |
| <a id="review-details-toggle"></a>review-details-toggle | review-root | [Optional details](glossary.md#c-disclosure) | [Button](glossary.md#w-button) | [Toggle choice](glossary.md#a-toggle) | [Optional details](glossary.md#c-disclosure); additional bank quote metadata only. Only when the bank quote can be formatted for display. | always |
| <a id="review-details"></a>review-details | review-root | [Bank quote](glossary.md#c-quote) | [Text](glossary.md#w-text) | — | Additional [bank quote](glossary.md#c-quote) fields only when expanded; source/destination taxes, exchange rate and any duplicate same-currency principal are available here; required costs remain visible below. Only when the bank quote can be formatted for display. | always |
| <a id="review-costs"></a>review-costs | review-root | [Bank quote](glossary.md#c-quote) | [Text](glossary.md#w-text) | — | [Bank quote](glossary.md#c-quote); electronic tax, then electronic-tax percentage only when details are expanded, followed by commission, explicit net credit when supplied and total debit. Required monetary costs remain visible when details are collapsed; missing amounts retain their bank meaning and block Send. Only when the bank quote can be formatted for display. | always |
| <a id="review-inline-feedback"></a>review-inline-feedback | review-root | [Request feedback](glossary.md#c-feedback) | [Text](glossary.md#w-text) | — | [Request feedback](glossary.md#c-feedback); when a formatted quote exists, network-selection/local errors appear inline. If quote display fails, only its incomplete/cannot-display feedback is shown instead of the formatted amount/cost/consent/Send group; no Send control is available. | always |
| <a id="review-warning"></a>review-warning | review-root | [Real-money confirmation](glossary.md#c-confirm) | [Text](glossary.md#w-text) | — | [Real-money confirmation](glossary.md#c-confirm); when total debit is known, the consequence states it, the [funding account](glossary.md#c-source), [destination](glossary.md#c-destination) and that funds will be debited; positive costs stay included. Missing required costs remain visible and keep Send disabled. Only when the bank quote can be formatted for display. | always |
| <a id="review-send"></a>review-send | review-root | [Real-money confirmation](glossary.md#c-confirm) | [Button](glossary.md#w-button) | [Send reviewed transfer](glossary.md#a-send) | [Real-money confirmation](glossary.md#c-confirm); explicit Send, enabled only with known debit/charges and required network selection; persists the money guard before the exact reviewed submission. Only when the bank quote can be formatted for display. | always |
| <a id="review-feedback"></a>review-feedback | review-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | — | [Bank request pending](glossary.md#s-busy); correctable errors use inline [request feedback](glossary.md#c-feedback). | always |

<!-- ui-diagram:review:start -->
```mermaid
flowchart TD
    n0["Transfer review"]
    n1["Bank session"]
    n2["Funding account / Destination account / Transfer memo"]
    n3["Bank network"]
    n4["Bank quote"]
    n5["Optional details"]
    n6["Bank quote"]
    n7["Bank quote"]
    n8["Request feedback"]
    n9["Real-money confirmation"]
    n10["Real-money confirmation"]
    n11["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n0 --> n6
    n0 --> n7
    n0 --> n8
    n0 --> n9
    n0 --> n10
    n0 --> n11
```

| Node | Reference |
| --- | --- |
| n0 | [review-root](#review-root) · [Transfer review](glossary.md#p-review) · [Page](glossary.md#w-page) |
| n1 | [review-back](#review-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n2 | [review-parties](#review-parties) · [Funding account](glossary.md#c-source) · [Destination account](glossary.md#c-destination) · [Transfer memo](glossary.md#c-memo) · [Text](glossary.md#w-text) |
| n3 | [review-network](#review-network) · [Bank network](glossary.md#c-network) · [Choice group](glossary.md#w-choice) |
| n4 | [review-amounts](#review-amounts) · [Bank quote](glossary.md#c-quote) · [Text](glossary.md#w-text) |
| n5 | [review-details-toggle](#review-details-toggle) · [Optional details](glossary.md#c-disclosure) · [Button](glossary.md#w-button) |
| n6 | [review-details](#review-details) · [Bank quote](glossary.md#c-quote) · [Text](glossary.md#w-text) |
| n7 | [review-costs](#review-costs) · [Bank quote](glossary.md#c-quote) · [Text](glossary.md#w-text) |
| n8 | [review-inline-feedback](#review-inline-feedback) · [Request feedback](glossary.md#c-feedback) · [Text](glossary.md#w-text) |
| n9 | [review-warning](#review-warning) · [Real-money confirmation](glossary.md#c-confirm) · [Text](glossary.md#w-text) |
| n10 | [review-send](#review-send) · [Real-money confirmation](glossary.md#c-confirm) · [Button](glossary.md#w-button) |
| n11 | [review-feedback](#review-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:review:end -->

## login-challenge

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="login-challenge-root"></a>login-challenge-root | — | [Bank authorization](glossary.md#p-authorization) | [Page](glossary.md#w-page) | — | [Bank authorization](glossary.md#p-authorization) | always |
| <a id="login-challenge-system-back"></a>login-challenge-system-back | login-challenge-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Bank session](glossary.md#c-session); Top-bar/system Back asks to close pending session; body Back returns directly. | always |
| <a id="login-challenge-language"></a>login-challenge-language | login-challenge-root | [Language](glossary.md#c-language) | [Button](glossary.md#w-button) | [Choose language](glossary.md#a-language) | [Language](glossary.md#c-language); Interface choice only. | always |
| <a id="login-challenge-settings"></a>login-challenge-settings | login-challenge-root | [SMS assistance](glossary.md#c-sms) | [Button](glossary.md#w-button) | [Open settings](glossary.md#a-settings) | [SMS assistance](glossary.md#c-sms); Existing settings boundary. | always |
| <a id="login-challenge-faq"></a>login-challenge-faq | login-challenge-root | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open FAQ](glossary.md#a-faq) | [Journey boundary](glossary.md#c-boundary); Public FAQ boundary. | always |
| <a id="login-challenge-instructions"></a>login-challenge-instructions | login-challenge-root | [Bank challenge](glossary.md#c-challenge) | [Text](glossary.md#w-text) | — | [Bank challenge](glossary.md#c-challenge) | always |
| <a id="login-challenge-help"></a>login-challenge-help | login-challenge-root | [Native token help](glossary.md#c-token-help) | [Button](glossary.md#w-button) | [Open another journey](glossary.md#a-other) | Only while [local token status](glossary.md#c-token-status) is not confirmed active and its initial read is complete. [Native token help](glossary.md#c-token-help); only for supported non-question or combined login [bank challenge](glossary.md#c-challenge). Remains available when no delivery scope exists.| always |
| <a id="login-challenge-delivery"></a>login-challenge-delivery | login-challenge-root | [Code delivery](glossary.md#c-delivery) | [Choice group](glossary.md#w-choice) | [Choose delivery](glossary.md#a-delivery) | [Code delivery](glossary.md#c-delivery); supported non-question or combined login challenge with a current delivery scope and bank-offered media only; disabled during requests/delivery; unsupported choices stay visible but disabled; choosing SMS/email saves the default for later eligible [code delivery](glossary.md#c-delivery); never question-only or unscoped SII-TOTP. | always |
| <a id="login-challenge-official"></a>login-challenge-official | login-challenge-root | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open official channel](glossary.md#a-portal) | [Code delivery](glossary.md#c-delivery); only when this supported [bank challenge](glossary.md#c-challenge) has a current delivery scope and unsupported bank-offered media; disabled while busy. | always |
| <a id="login-challenge-enable-sms"></a>login-challenge-enable-sms | login-challenge-root | [SMS assistance](glossary.md#c-sms) | [Button](glossary.md#w-button) | [Enable SMS assistance](glossary.md#a-enable-sms) | Inline [SMS assistance](glossary.md#c-sms) enable action when SMS is selected and assistance disabled; saves preference and starts listening, without delivering another code. Disabled while busy. | always |
| <a id="login-challenge-resend"></a>login-challenge-resend | login-challenge-root | [Code delivery](glossary.md#c-delivery) | [Button](glossary.md#w-button) | [Resend code](glossary.md#a-resend) | Current selected SMS/email [channel](glossary.md#c-delivery) only when currently bank-offered and supported; disabled during requests/delivery. | always |
| <a id="login-challenge-status"></a>login-challenge-status | login-challenge-root | [Code delivery](glossary.md#c-delivery) · [SMS assistance](glossary.md#c-sms) | [Text](glossary.md#w-text) | — | [Code delivery](glossary.md#c-delivery) · [SMS assistance](glossary.md#c-sms); only for supported non-question or combined login [bank challenge](glossary.md#c-challenge) with a current non-null delivery scope. Conditional text: SMS-selected autofill guidance, TOKEN-selected native-code guidance, pending-send status while sending, and manual-code guidance after a delivery failure. No delivery-status text for question-only or unscoped SII-TOTP; EMAIL alone supplies no SMS/TOKEN guidance. Text does not itself display a platform consent prompt or submit an answer. | always |
| <a id="login-challenge-answer"></a>login-challenge-answer | login-challenge-root | [Challenge answer](glossary.md#c-answer) | [Field](glossary.md#w-field) | [Edit value](glossary.md#a-edit) | [Challenge answer](glossary.md#c-answer) | always |
| <a id="login-challenge-token"></a>login-challenge-token | login-challenge-root | [Challenge answer](glossary.md#c-answer) | [Field](glossary.md#w-field) | [Edit value](glossary.md#a-edit) | [Challenge answer](glossary.md#c-answer); separate token field for combined question/token only. | [Combined login challenge](glossary.md#s-combined) |
| <a id="login-challenge-verify"></a>login-challenge-verify | login-challenge-root | [Bank challenge](glossary.md#c-challenge) | [Button](glossary.md#w-button) | [Verify with bank](glossary.md#a-verify) | [Bank challenge](glossary.md#c-challenge) | always |
| <a id="login-challenge-consent"></a>login-challenge-consent | login-challenge-root | [SMS assistance](glossary.md#c-sms) | [System surface](glossary.md#w-system) | — | [SMS assistance](glossary.md#c-sms); optional platform prompt only for a current supported SMS-selected [bank challenge](glossary.md#c-challenge) with a non-null scope, excluding question-only and SII-TOTP mechanisms, while idle, assistance opted in and the eligible code field empty. Combined login binds only its separate token field. Requires a live unexpired consent intent matching that field (or an early intent waiting for its first field), foreground app and available platform support; no prompt for EMAIL/TOKEN, opt-out, an entered code or a stale/replaced field. Decline/unavailability leaves manual entry and explicit [Verify](glossary.md#a-verify). | always |
| <a id="login-challenge-browser-feedback"></a>login-challenge-browser-feedback | login-challenge-root | [Request feedback](glossary.md#c-feedback) | [System surface](glossary.md#w-system) | — | [Request feedback](glossary.md#c-feedback); transient Android Toast only after an official browser launch fails because no browser is available or access is denied; no app acknowledgment. Preserve the [invoking context](glossary.md#c-return-context). | always |
| <a id="login-challenge-back"></a>login-challenge-back | login-challenge-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back) | always |
| <a id="login-challenge-feedback"></a>login-challenge-feedback | login-challenge-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Bank request pending](glossary.md#s-busy) · [Error feedback visible](glossary.md#s-error) · [Request feedback](glossary.md#c-feedback); [code delivery](glossary.md#c-delivery) lookup errors belong to the current [bank challenge](glossary.md#c-challenge) and are cleared after [bank authentication](glossary.md#c-session). | always |

<!-- ui-diagram:login-challenge:start -->
```mermaid
flowchart TD
    n0["Bank authorization"]
    n1["Bank session"]
    n2["Language"]
    n3["SMS assistance"]
    n4["Journey boundary"]
    n5["Bank challenge"]
    n6["Native token help"]
    n7["Code delivery"]
    n8["Journey boundary"]
    n9["SMS assistance"]
    n10["Code delivery"]
    n11["Code delivery / SMS assistance"]
    n12["Challenge answer"]
    n13["Challenge answer"]
    n14["Bank challenge"]
    n15["SMS assistance"]
    n16["Request feedback"]
    n17["Bank session"]
    n18["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n0 --> n6
    n0 --> n7
    n0 --> n8
    n0 --> n9
    n0 --> n10
    n0 --> n11
    n0 --> n12
    n0 --> n13
    n0 --> n14
    n0 --> n15
    n0 --> n16
    n0 --> n17
    n0 --> n18
```

| Node | Reference |
| --- | --- |
| n0 | [login-challenge-root](#login-challenge-root) · [Bank authorization](glossary.md#p-authorization) · [Page](glossary.md#w-page) |
| n1 | [login-challenge-system-back](#login-challenge-system-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n2 | [login-challenge-language](#login-challenge-language) · [Language](glossary.md#c-language) · [Button](glossary.md#w-button) |
| n3 | [login-challenge-settings](#login-challenge-settings) · [SMS assistance](glossary.md#c-sms) · [Button](glossary.md#w-button) |
| n4 | [login-challenge-faq](#login-challenge-faq) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n5 | [login-challenge-instructions](#login-challenge-instructions) · [Bank challenge](glossary.md#c-challenge) · [Text](glossary.md#w-text) |
| n6 | [login-challenge-help](#login-challenge-help) · [Native token help](glossary.md#c-token-help) · [Button](glossary.md#w-button) |
| n7 | [login-challenge-delivery](#login-challenge-delivery) · [Code delivery](glossary.md#c-delivery) · [Choice group](glossary.md#w-choice) |
| n8 | [login-challenge-official](#login-challenge-official) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n9 | [login-challenge-enable-sms](#login-challenge-enable-sms) · [SMS assistance](glossary.md#c-sms) · [Button](glossary.md#w-button) |
| n10 | [login-challenge-resend](#login-challenge-resend) · [Code delivery](glossary.md#c-delivery) · [Button](glossary.md#w-button) |
| n11 | [login-challenge-status](#login-challenge-status) · [Code delivery](glossary.md#c-delivery) · [SMS assistance](glossary.md#c-sms) · [Text](glossary.md#w-text) |
| n12 | [login-challenge-answer](#login-challenge-answer) · [Challenge answer](glossary.md#c-answer) · [Field](glossary.md#w-field) |
| n13 | [login-challenge-token](#login-challenge-token) · [Challenge answer](glossary.md#c-answer) · [Field](glossary.md#w-field) |
| n14 | [login-challenge-verify](#login-challenge-verify) · [Bank challenge](glossary.md#c-challenge) · [Button](glossary.md#w-button) |
| n15 | [login-challenge-consent](#login-challenge-consent) · [SMS assistance](glossary.md#c-sms) · [System surface](glossary.md#w-system) |
| n16 | [login-challenge-browser-feedback](#login-challenge-browser-feedback) · [Request feedback](glossary.md#c-feedback) · [System surface](glossary.md#w-system) |
| n17 | [login-challenge-back](#login-challenge-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n18 | [login-challenge-feedback](#login-challenge-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:login-challenge:end -->

## operation-challenge

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="operation-challenge-root"></a>operation-challenge-root | — | [Bank authorization](glossary.md#p-authorization) | [Page](glossary.md#w-page) | — | [Bank authorization](glossary.md#p-authorization) | always |
| <a id="operation-challenge-back"></a>operation-challenge-back | operation-challenge-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back) | always |
| <a id="operation-challenge-instructions"></a>operation-challenge-instructions | operation-challenge-root | [Bank challenge](glossary.md#c-challenge) | [Text](glossary.md#w-text) | — | [Bank challenge](glossary.md#c-challenge) | always |
| <a id="operation-challenge-help"></a>operation-challenge-help | operation-challenge-root | [Native token help](glossary.md#c-token-help) | [Button](glossary.md#w-button) | [Open another journey](glossary.md#a-other) | Only while [local token status](glossary.md#c-token-status) is not confirmed active and its initial read is complete. [Native token help](glossary.md#c-token-help); only for supported non-question [bank challenge](glossary.md#c-challenge). Remains available when no delivery scope exists.| always |
| <a id="operation-challenge-delivery"></a>operation-challenge-delivery | operation-challenge-root | [Code delivery](glossary.md#c-delivery) | [Choice group](glossary.md#w-choice) | [Choose delivery](glossary.md#a-delivery) | [Code delivery](glossary.md#c-delivery); supported non-question challenge with a current delivery scope and bank-offered media only; disabled during requests/delivery; unsupported choices stay visible but disabled; choosing SMS/email saves the default for later eligible [code delivery](glossary.md#c-delivery); never question-only or unscoped SII-TOTP. | always |
| <a id="operation-challenge-official"></a>operation-challenge-official | operation-challenge-root | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open official channel](glossary.md#a-portal) | [Code delivery](glossary.md#c-delivery); only when this supported [bank challenge](glossary.md#c-challenge) has a current delivery scope and unsupported bank-offered media; disabled while busy. | always |
| <a id="operation-challenge-enable-sms"></a>operation-challenge-enable-sms | operation-challenge-root | [SMS assistance](glossary.md#c-sms) | [Button](glossary.md#w-button) | [Enable SMS assistance](glossary.md#a-enable-sms) | Inline [SMS assistance](glossary.md#c-sms) enable action only when SMS selected and assistance disabled; never submits or delivers by itself. Disabled while busy. | always |
| <a id="operation-challenge-resend"></a>operation-challenge-resend | operation-challenge-root | [Code delivery](glossary.md#c-delivery) | [Button](glossary.md#w-button) | [Resend code](glossary.md#a-resend) | Selected supported bank-offered SMS/email [channel](glossary.md#c-delivery) only; disabled during requests/delivery. [Verification](glossary.md#a-verify) stays explicit. | always |
| <a id="operation-challenge-status"></a>operation-challenge-status | operation-challenge-root | [Code delivery](glossary.md#c-delivery) · [SMS assistance](glossary.md#c-sms) | [Text](glossary.md#w-text) | — | [Code delivery](glossary.md#c-delivery) · [SMS assistance](glossary.md#c-sms); only for supported non-question [bank challenge](glossary.md#c-challenge) with a current non-null delivery scope. Conditional text: SMS-selected autofill guidance, TOKEN-selected native-code guidance, pending-send status while sending, and manual-code guidance after a delivery failure. No delivery-status text for question-only or unscoped SII-TOTP; EMAIL alone supplies no SMS/TOKEN guidance. Text does not itself display a platform consent prompt or submit an answer. | always |
| <a id="operation-challenge-answer"></a>operation-challenge-answer | operation-challenge-root | [Challenge answer](glossary.md#c-answer) | [Field](glossary.md#w-field) | [Edit value](glossary.md#a-edit) | [Challenge answer](glossary.md#c-answer) | always |
| <a id="operation-challenge-verify"></a>operation-challenge-verify | operation-challenge-root | [Bank challenge](glossary.md#c-challenge) | [Button](glossary.md#w-button) | [Verify with bank](glossary.md#a-verify) | [Bank challenge](glossary.md#c-challenge) | always |
| <a id="operation-challenge-consent"></a>operation-challenge-consent | operation-challenge-root | [SMS assistance](glossary.md#c-sms) | [System surface](glossary.md#w-system) | — | [SMS assistance](glossary.md#c-sms); optional platform prompt only for a current supported SMS-selected [bank challenge](glossary.md#c-challenge) with a non-null scope, excluding question-only and SII-TOTP mechanisms, while idle, assistance opted in and the eligible code field empty. Requires a live unexpired consent intent matching that field (or an early intent waiting for its first field), foreground app and available platform support; no prompt for EMAIL/TOKEN, opt-out, an entered code or a stale/replaced field. Decline/unavailability leaves manual entry and explicit [Verify](glossary.md#a-verify). | always |
| <a id="operation-challenge-browser-feedback"></a>operation-challenge-browser-feedback | operation-challenge-root | [Request feedback](glossary.md#c-feedback) | [System surface](glossary.md#w-system) | — | [Request feedback](glossary.md#c-feedback); transient Android Toast only after an official browser launch fails because no browser is available or access is denied; no app acknowledgment. Preserve the [invoking context](glossary.md#c-return-context). | always |
| <a id="operation-challenge-feedback"></a>operation-challenge-feedback | operation-challenge-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Bank request pending](glossary.md#s-busy) · [Error feedback visible](glossary.md#s-error) · [Request feedback](glossary.md#c-feedback) | always |

<!-- ui-diagram:operation-challenge:start -->
```mermaid
flowchart TD
    n0["Bank authorization"]
    n1["Bank session"]
    n2["Bank challenge"]
    n3["Native token help"]
    n4["Code delivery"]
    n5["Journey boundary"]
    n6["SMS assistance"]
    n7["Code delivery"]
    n8["Code delivery / SMS assistance"]
    n9["Challenge answer"]
    n10["Bank challenge"]
    n11["SMS assistance"]
    n12["Request feedback"]
    n13["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n0 --> n6
    n0 --> n7
    n0 --> n8
    n0 --> n9
    n0 --> n10
    n0 --> n11
    n0 --> n12
    n0 --> n13
```

| Node | Reference |
| --- | --- |
| n0 | [operation-challenge-root](#operation-challenge-root) · [Bank authorization](glossary.md#p-authorization) · [Page](glossary.md#w-page) |
| n1 | [operation-challenge-back](#operation-challenge-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n2 | [operation-challenge-instructions](#operation-challenge-instructions) · [Bank challenge](glossary.md#c-challenge) · [Text](glossary.md#w-text) |
| n3 | [operation-challenge-help](#operation-challenge-help) · [Native token help](glossary.md#c-token-help) · [Button](glossary.md#w-button) |
| n4 | [operation-challenge-delivery](#operation-challenge-delivery) · [Code delivery](glossary.md#c-delivery) · [Choice group](glossary.md#w-choice) |
| n5 | [operation-challenge-official](#operation-challenge-official) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n6 | [operation-challenge-enable-sms](#operation-challenge-enable-sms) · [SMS assistance](glossary.md#c-sms) · [Button](glossary.md#w-button) |
| n7 | [operation-challenge-resend](#operation-challenge-resend) · [Code delivery](glossary.md#c-delivery) · [Button](glossary.md#w-button) |
| n8 | [operation-challenge-status](#operation-challenge-status) · [Code delivery](glossary.md#c-delivery) · [SMS assistance](glossary.md#c-sms) · [Text](glossary.md#w-text) |
| n9 | [operation-challenge-answer](#operation-challenge-answer) · [Challenge answer](glossary.md#c-answer) · [Field](glossary.md#w-field) |
| n10 | [operation-challenge-verify](#operation-challenge-verify) · [Bank challenge](glossary.md#c-challenge) · [Button](glossary.md#w-button) |
| n11 | [operation-challenge-consent](#operation-challenge-consent) · [SMS assistance](glossary.md#c-sms) · [System surface](glossary.md#w-system) |
| n12 | [operation-challenge-browser-feedback](#operation-challenge-browser-feedback) · [Request feedback](glossary.md#c-feedback) · [System surface](glossary.md#w-system) |
| n13 | [operation-challenge-feedback](#operation-challenge-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:operation-challenge:end -->

## unsupported

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="unsupported-root"></a>unsupported-root | — | [Bank authorization](glossary.md#p-authorization) | [Page](glossary.md#w-page) | — | [Bank authorization](glossary.md#p-authorization) | always |
| <a id="unsupported-system-back"></a>unsupported-system-back | unsupported-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Bank session](glossary.md#c-session); Top-bar/system Back asks to close pending session; body Back returns directly. | always |
| <a id="unsupported-language"></a>unsupported-language | unsupported-root | [Language](glossary.md#c-language) | [Button](glossary.md#w-button) | [Choose language](glossary.md#a-language) | [Language](glossary.md#c-language); Interface choice only. | always |
| <a id="unsupported-settings"></a>unsupported-settings | unsupported-root | [SMS assistance](glossary.md#c-sms) | [Button](glossary.md#w-button) | [Open settings](glossary.md#a-settings) | [SMS assistance](glossary.md#c-sms); Existing settings boundary. | always |
| <a id="unsupported-faq"></a>unsupported-faq | unsupported-root | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open FAQ](glossary.md#a-faq) | [Journey boundary](glossary.md#c-boundary); Public FAQ boundary. | always |
| <a id="unsupported-instructions"></a>unsupported-instructions | unsupported-root | [Bank challenge](glossary.md#c-challenge) | [Text](glossary.md#w-text) | — | [Bank challenge](glossary.md#c-challenge) | always |
| <a id="unsupported-portal"></a>unsupported-portal | unsupported-root | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open official channel](glossary.md#a-portal) | [Journey boundary](glossary.md#c-boundary) | always |
| <a id="unsupported-browser-feedback"></a>unsupported-browser-feedback | unsupported-root | [Request feedback](glossary.md#c-feedback) | [System surface](glossary.md#w-system) | — | [Request feedback](glossary.md#c-feedback); transient Android Toast only after an official browser launch fails because no browser is available or access is denied; no app acknowledgment. Preserve the [invoking context](glossary.md#c-return-context). | always |
| <a id="unsupported-back"></a>unsupported-back | unsupported-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back) | always |
| <a id="unsupported-feedback"></a>unsupported-feedback | unsupported-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Bank request pending](glossary.md#s-busy) · [Error feedback visible](glossary.md#s-error) · [Request feedback](glossary.md#c-feedback) | always |

<!-- ui-diagram:unsupported:start -->
```mermaid
flowchart TD
    n0["Bank authorization"]
    n1["Bank session"]
    n2["Language"]
    n3["SMS assistance"]
    n4["Journey boundary"]
    n5["Bank challenge"]
    n6["Journey boundary"]
    n7["Request feedback"]
    n8["Bank session"]
    n9["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n0 --> n6
    n0 --> n7
    n0 --> n8
    n0 --> n9
```

| Node | Reference |
| --- | --- |
| n0 | [unsupported-root](#unsupported-root) · [Bank authorization](glossary.md#p-authorization) · [Page](glossary.md#w-page) |
| n1 | [unsupported-system-back](#unsupported-system-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n2 | [unsupported-language](#unsupported-language) · [Language](glossary.md#c-language) · [Button](glossary.md#w-button) |
| n3 | [unsupported-settings](#unsupported-settings) · [SMS assistance](glossary.md#c-sms) · [Button](glossary.md#w-button) |
| n4 | [unsupported-faq](#unsupported-faq) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n5 | [unsupported-instructions](#unsupported-instructions) · [Bank challenge](glossary.md#c-challenge) · [Text](glossary.md#w-text) |
| n6 | [unsupported-portal](#unsupported-portal) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n7 | [unsupported-browser-feedback](#unsupported-browser-feedback) · [Request feedback](glossary.md#c-feedback) · [System surface](glossary.md#w-system) |
| n8 | [unsupported-back](#unsupported-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n9 | [unsupported-feedback](#unsupported-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:unsupported:end -->

## bank-contract

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="bank-contract-root"></a>bank-contract-root | — | [Bank contract](glossary.md#p-bank-contract) | [Page](glossary.md#w-page) | — | [Bank contract](glossary.md#p-bank-contract) | always |
| <a id="bank-contract-back"></a>bank-contract-back | bank-contract-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back) | always |
| <a id="bank-contract-terms"></a>bank-contract-terms | bank-contract-root | [Bank contract](glossary.md#c-bank-terms) | [Text](glossary.md#w-text) | — | [Bank contract](glossary.md#c-bank-terms) | always |
| <a id="bank-contract-load"></a>bank-contract-load | bank-contract-root | [Bank contract](glossary.md#c-bank-terms) | [Button](glossary.md#w-button) | [Load bank terms](glossary.md#a-load-terms) | [Bank contract](glossary.md#c-bank-terms); only when readable terms unavailable; operation entry also automatically loads terms once. | always |
| <a id="bank-contract-agree"></a>bank-contract-agree | bank-contract-root | [Bank contract](glossary.md#c-bank-terms) | [Checkbox](glossary.md#w-check) | [Toggle choice](glossary.md#a-toggle) | [Bank contract](glossary.md#c-bank-terms); requires readable terms and reading gate. | always |
| <a id="bank-contract-accept"></a>bank-contract-accept | bank-contract-root | [Bank contract](glossary.md#c-bank-terms) | [Button](glossary.md#w-button) | [Accept and continue](glossary.md#a-accept) | [Bank contract](glossary.md#c-bank-terms) | always |
| <a id="bank-contract-feedback"></a>bank-contract-feedback | bank-contract-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Bank request pending](glossary.md#s-busy) · [Error feedback visible](glossary.md#s-error) · [Request feedback](glossary.md#c-feedback) | always |

<!-- ui-diagram:bank-contract:start -->
```mermaid
flowchart TD
    n0["Bank contract"]
    n1["Bank session"]
    n2["Bank contract"]
    n3["Bank contract"]
    n4["Bank contract"]
    n5["Bank contract"]
    n6["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n0 --> n6
```

| Node | Reference |
| --- | --- |
| n0 | [bank-contract-root](#bank-contract-root) · [Bank contract](glossary.md#p-bank-contract) · [Page](glossary.md#w-page) |
| n1 | [bank-contract-back](#bank-contract-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n2 | [bank-contract-terms](#bank-contract-terms) · [Bank contract](glossary.md#c-bank-terms) · [Text](glossary.md#w-text) |
| n3 | [bank-contract-load](#bank-contract-load) · [Bank contract](glossary.md#c-bank-terms) · [Button](glossary.md#w-button) |
| n4 | [bank-contract-agree](#bank-contract-agree) · [Bank contract](glossary.md#c-bank-terms) · [Checkbox](glossary.md#w-check) |
| n5 | [bank-contract-accept](#bank-contract-accept) · [Bank contract](glossary.md#c-bank-terms) · [Button](glossary.md#w-button) |
| n6 | [bank-contract-feedback](#bank-contract-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:bank-contract:end -->

## result

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="result-root"></a>result-root | — | [Transfer result](glossary.md#p-result) | [Page](glossary.md#w-page) | — | [Transfer result](glossary.md#p-result) | always |
| <a id="result-back"></a>result-back | result-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back) | always |
| <a id="result-reference"></a>result-reference | result-root | [Bank evidence](glossary.md#c-receipt) | [Text](glossary.md#w-text) | — | [Bank evidence](glossary.md#c-receipt); selectable actual bank reference in the native summary, only when valid; followed immediately by the settlement qualification. No additional financial outcome claim. | always |
| <a id="result-warning"></a>result-warning | result-root | [Bank evidence](glossary.md#c-receipt) | [Text](glossary.md#w-text) | — | [Bank evidence](glossary.md#c-receipt); only supplied valid reference; retain settlement qualification both here and inside the PDF. | always |
| <a id="result-pdf-save"></a>result-pdf-save | result-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [Save receipt PDF](glossary.md#a-save-receipt) | [Receipt PDF](glossary.md#c-receipt-pdf); only with valid reference; enabled after PDF preparation while no picker or export is pending. | always |
| <a id="result-share"></a>result-share | result-root | [Bank evidence](glossary.md#c-receipt) | [Button](glossary.md#w-button) | [Share bank evidence](glossary.md#a-share) | [Bank evidence](glossary.md#c-receipt); only supplied valid reference; enabled after PDF preparation while no picker or export is pending. | always |
| <a id="result-pdf-print"></a>result-pdf-print | result-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [Print receipt](glossary.md#a-print-receipt) | [Receipt PDF](glossary.md#c-receipt-pdf); only supplied valid reference; enabled after preparation with no pending picker or export; local launch failures are passive feedback, later failures appear in Android print preview. | always |
| <a id="result-pdf-status"></a>result-pdf-status | result-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Text](glossary.md#w-text) | — | [Receipt PDF](glossary.md#c-receipt-pdf) · [Request feedback](glossary.md#c-feedback); only supplied valid reference; preparation/export progress, local save success or local failure when applicable; no monetary outcome claim. | always |
| <a id="result-pdf-previous"></a>result-pdf-previous | result-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [Previous receipt page](glossary.md#a-receipt-previous) | [Receipt PDF](glossary.md#c-receipt-pdf); only supplied valid reference; only for multiple pages; enabled after first page. | always |
| <a id="result-pdf-page"></a>result-pdf-page | result-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Text](glossary.md#w-text) | — | [Receipt PDF](glossary.md#c-receipt-pdf); current page and total only for a prepared PDF with multiple pages and a supplied valid reference. | always |
| <a id="result-pdf-next"></a>result-pdf-next | result-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [Next receipt page](glossary.md#a-receipt-next) | [Receipt PDF](glossary.md#c-receipt-pdf); only supplied valid reference; only for multiple pages; enabled before last page. | always |
| <a id="result-pdf-zoom"></a>result-pdf-zoom | result-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [Zoom receipt](glossary.md#a-receipt-zoom) | [Receipt PDF](glossary.md#c-receipt-pdf); only supplied valid reference; only after PDF preparation. | always |
| <a id="result-evidence"></a>result-evidence | result-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [PDF preview](glossary.md#w-pdf) | — | [Bank evidence](glossary.md#c-receipt) · [Receipt PDF](glossary.md#c-receipt-pdf); only supplied valid reference; current page when rendered, complete accessible text alternative | always |
| <a id="result-accounts"></a>result-accounts | result-root | [Bank account](glossary.md#c-account) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Bank account](glossary.md#c-account) | always |
| <a id="result-feedback"></a>result-feedback | result-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Bank request pending](glossary.md#s-busy) · [Error feedback visible](glossary.md#s-error) · [Request feedback](glossary.md#c-feedback) | always |

<!-- ui-diagram:result:start -->
```mermaid
flowchart TD
    n0["Transfer result"]
    n1["Bank session"]
    n2["Bank evidence"]
    n3["Bank evidence"]
    n4["Receipt PDF"]
    n5["Bank evidence"]
    n6["Receipt PDF"]
    n7["Receipt PDF"]
    n8["Receipt PDF"]
    n9["Receipt PDF"]
    n10["Receipt PDF"]
    n11["Receipt PDF"]
    n12["Receipt PDF"]
    n13["Bank account"]
    n14["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n0 --> n6
    n0 --> n7
    n0 --> n8
    n0 --> n9
    n0 --> n10
    n0 --> n11
    n0 --> n12
    n0 --> n13
    n0 --> n14
```

| Node | Reference |
| --- | --- |
| n0 | [result-root](#result-root) · [Transfer result](glossary.md#p-result) · [Page](glossary.md#w-page) |
| n1 | [result-back](#result-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n2 | [result-reference](#result-reference) · [Bank evidence](glossary.md#c-receipt) · [Text](glossary.md#w-text) |
| n3 | [result-warning](#result-warning) · [Bank evidence](glossary.md#c-receipt) · [Text](glossary.md#w-text) |
| n4 | [result-pdf-save](#result-pdf-save) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n5 | [result-share](#result-share) · [Bank evidence](glossary.md#c-receipt) · [Button](glossary.md#w-button) |
| n6 | [result-pdf-print](#result-pdf-print) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n7 | [result-pdf-status](#result-pdf-status) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Text](glossary.md#w-text) |
| n8 | [result-pdf-previous](#result-pdf-previous) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n9 | [result-pdf-page](#result-pdf-page) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Text](glossary.md#w-text) |
| n10 | [result-pdf-next](#result-pdf-next) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n11 | [result-pdf-zoom](#result-pdf-zoom) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n12 | [result-evidence](#result-evidence) · [Receipt PDF](glossary.md#c-receipt-pdf) · [PDF preview](glossary.md#w-pdf) |
| n13 | [result-accounts](#result-accounts) · [Bank account](glossary.md#c-account) · [Button](glossary.md#w-button) |
| n14 | [result-feedback](#result-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:result:end -->

## unknown

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="unknown-root"></a>unknown-root | — | [Transfer result](glossary.md#p-result) | [Page](glossary.md#w-page) | — | [Transfer result](glossary.md#p-result) | always |
| <a id="unknown-back"></a>unknown-back | unknown-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back); unresolved money retains the durable guard and invalidates both cached and actively loaded history before leaving. | always |
| <a id="unknown-explanation"></a>unknown-explanation | unknown-root | [Money uncertainty marker](glossary.md#c-marker) | [Text](glossary.md#w-text) | — | [Money uncertainty marker](glossary.md#c-marker); entering this unresolved result invalidates cached and actively loaded [account activity](glossary.md#c-history) while the guard is outstanding, before any later checked acknowledgment can clear it. | always |
| <a id="unknown-pdf-save"></a>unknown-pdf-save | unknown-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [Save receipt PDF](glossary.md#a-save-receipt) | [Receipt PDF](glossary.md#c-receipt-pdf); only with valid reference; enabled after PDF preparation while no picker or export is pending. | always |
| <a id="unknown-share"></a>unknown-share | unknown-root | [Bank evidence](glossary.md#c-receipt) | [Button](glossary.md#w-button) | [Share bank evidence](glossary.md#a-share) | [Bank evidence](glossary.md#c-receipt); only supplied valid reference, explicitly unresolved; enabled after PDF preparation while no picker or export is pending. | always |
| <a id="unknown-pdf-print"></a>unknown-pdf-print | unknown-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [Print receipt](glossary.md#a-print-receipt) | [Receipt PDF](glossary.md#c-receipt-pdf); only supplied valid reference; enabled after preparation with no pending picker or export; local launch failures are passive feedback, later failures appear in Android print preview. | always |
| <a id="unknown-pdf-status"></a>unknown-pdf-status | unknown-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Text](glossary.md#w-text) | — | [Receipt PDF](glossary.md#c-receipt-pdf) · [Request feedback](glossary.md#c-feedback); only supplied valid reference; preparation/export progress, local save success or local failure when applicable; no monetary outcome claim. | always |
| <a id="unknown-pdf-previous"></a>unknown-pdf-previous | unknown-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [Previous receipt page](glossary.md#a-receipt-previous) | [Receipt PDF](glossary.md#c-receipt-pdf); only supplied valid reference; only for multiple pages; enabled after first page. | always |
| <a id="unknown-pdf-page"></a>unknown-pdf-page | unknown-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Text](glossary.md#w-text) | — | [Receipt PDF](glossary.md#c-receipt-pdf); current page and total only for a prepared PDF with multiple pages and a supplied valid reference. | always |
| <a id="unknown-pdf-next"></a>unknown-pdf-next | unknown-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [Next receipt page](glossary.md#a-receipt-next) | [Receipt PDF](glossary.md#c-receipt-pdf); only supplied valid reference; only for multiple pages; enabled before last page. | always |
| <a id="unknown-pdf-zoom"></a>unknown-pdf-zoom | unknown-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [Zoom receipt](glossary.md#a-receipt-zoom) | [Receipt PDF](glossary.md#c-receipt-pdf); only supplied valid reference; only after PDF preparation. | always |
| <a id="unknown-evidence"></a>unknown-evidence | unknown-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [PDF preview](glossary.md#w-pdf) | — | [Bank evidence](glossary.md#c-receipt) · [Receipt PDF](glossary.md#c-receipt-pdf); only supplied valid reference; current page when rendered, complete accessible text alternative; only actual received evidence if available. | always |
| <a id="unknown-warning"></a>unknown-warning | unknown-root | [Money uncertainty marker](glossary.md#c-marker) | [Text](glossary.md#w-text) | — | [Money uncertainty marker](glossary.md#c-marker) · [Owner reconciliation](glossary.md#c-reconcile); persistent passive warning after any received [bank evidence](glossary.md#c-receipt): the request may have completed; do not send it again from this screen. Check source-account [activity](glossary.md#c-history) and reference or contact the bank. Remains after modal [feedback](glossary.md#c-feedback) is dismissed; no acknowledgment, settlement or retry is implied. | always |
| <a id="unknown-accounts"></a>unknown-accounts | unknown-root | [Account activity](glossary.md#c-history) | [Button](glossary.md#w-button) | [Read activity](glossary.md#a-history) | [Account activity](glossary.md#c-history); only a payer known from the current reviewed submission and one exact current account-product match allow direct fresh history. Missing review provenance, absent or ambiguous matches return to accounts; a configured initial account never substitutes for missing evidence. | always |
| <a id="unknown-inline-error"></a>unknown-inline-error | unknown-root | [Request feedback](glossary.md#c-feedback) | [Text](glossary.md#w-text) | — | [Request feedback](glossary.md#c-feedback); only when a local error exists, including failed reconciliation storage acknowledgment. Passive feedback leaves the money guard/result unresolved and never retries a write. | always |
| <a id="unknown-reconcile"></a>unknown-reconcile | unknown-root | [Owner reconciliation](glossary.md#c-reconcile) | [Button](glossary.md#w-button) | [Open reconciliation](glossary.md#a-ask-reconcile) | [Owner reconciliation](glossary.md#c-reconcile) | always |
| <a id="unknown-feedback"></a>unknown-feedback | unknown-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Bank request pending](glossary.md#s-busy) · [Error feedback visible](glossary.md#s-error) · [Request feedback](glossary.md#c-feedback) | always |

<!-- ui-diagram:unknown:start -->
```mermaid
flowchart TD
    n0["Transfer result"]
    n1["Bank session"]
    n2["Money uncertainty marker"]
    n3["Receipt PDF"]
    n4["Bank evidence"]
    n5["Receipt PDF"]
    n6["Receipt PDF"]
    n7["Receipt PDF"]
    n8["Receipt PDF"]
    n9["Receipt PDF"]
    n10["Receipt PDF"]
    n11["Receipt PDF"]
    n12["Money uncertainty marker"]
    n13["Account activity"]
    n14["Request feedback"]
    n15["Owner reconciliation"]
    n16["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n0 --> n6
    n0 --> n7
    n0 --> n8
    n0 --> n9
    n0 --> n10
    n0 --> n11
    n0 --> n12
    n0 --> n13
    n0 --> n14
    n0 --> n15
    n0 --> n16
```

| Node | Reference |
| --- | --- |
| n0 | [unknown-root](#unknown-root) · [Transfer result](glossary.md#p-result) · [Page](glossary.md#w-page) |
| n1 | [unknown-back](#unknown-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n2 | [unknown-explanation](#unknown-explanation) · [Money uncertainty marker](glossary.md#c-marker) · [Text](glossary.md#w-text) |
| n3 | [unknown-pdf-save](#unknown-pdf-save) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n4 | [unknown-share](#unknown-share) · [Bank evidence](glossary.md#c-receipt) · [Button](glossary.md#w-button) |
| n5 | [unknown-pdf-print](#unknown-pdf-print) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n6 | [unknown-pdf-status](#unknown-pdf-status) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Text](glossary.md#w-text) |
| n7 | [unknown-pdf-previous](#unknown-pdf-previous) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n8 | [unknown-pdf-page](#unknown-pdf-page) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Text](glossary.md#w-text) |
| n9 | [unknown-pdf-next](#unknown-pdf-next) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n10 | [unknown-pdf-zoom](#unknown-pdf-zoom) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n11 | [unknown-evidence](#unknown-evidence) · [Receipt PDF](glossary.md#c-receipt-pdf) · [PDF preview](glossary.md#w-pdf) |
| n12 | [unknown-warning](#unknown-warning) · [Money uncertainty marker](glossary.md#c-marker) · [Text](glossary.md#w-text) |
| n13 | [unknown-accounts](#unknown-accounts) · [Account activity](glossary.md#c-history) · [Button](glossary.md#w-button) |
| n14 | [unknown-inline-error](#unknown-inline-error) · [Request feedback](glossary.md#c-feedback) · [Text](glossary.md#w-text) |
| n15 | [unknown-reconcile](#unknown-reconcile) · [Owner reconciliation](glossary.md#c-reconcile) · [Button](glossary.md#w-button) |
| n16 | [unknown-feedback](#unknown-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:unknown:end -->

## reconcile

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="reconcile-root"></a>reconcile-root | — | [Reconciliation confirmation](glossary.md#p-reconcile) | [Page](glossary.md#w-page) | — | [Reconciliation confirmation](glossary.md#p-reconcile) | always |
| <a id="reconcile-explanation"></a>reconcile-explanation | reconcile-root | [Owner reconciliation](glossary.md#c-reconcile) | [Text](glossary.md#w-text) | — | [Owner reconciliation](glossary.md#c-reconcile) | always |
| <a id="reconcile-checked"></a>reconcile-checked | reconcile-root | [Owner reconciliation](glossary.md#c-reconcile) | [Checkbox](glossary.md#w-check) | [Toggle choice](glossary.md#a-toggle) | [Owner reconciliation](glossary.md#c-reconcile) | always |
| <a id="reconcile-confirm"></a>reconcile-confirm | reconcile-root | [Owner reconciliation](glossary.md#c-reconcile) | [Button](glossary.md#w-button) | [Acknowledge checked status](glossary.md#a-reconcile) | [Owner reconciliation](glossary.md#c-reconcile); checked and idle only. | always |
| <a id="reconcile-cancel"></a>reconcile-cancel | reconcile-root | [Owner reconciliation](glossary.md#c-reconcile) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Owner reconciliation](glossary.md#c-reconcile) | always |
| <a id="reconcile-feedback"></a>reconcile-feedback | reconcile-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Bank request pending](glossary.md#s-busy) · [Error feedback visible](glossary.md#s-error) · [Request feedback](glossary.md#c-feedback) | always |

<!-- ui-diagram:reconcile:start -->
```mermaid
flowchart TD
    n0["Reconciliation confirmation"]
    n1["Owner reconciliation"]
    n2["Owner reconciliation"]
    n3["Owner reconciliation"]
    n4["Owner reconciliation"]
    n5["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
```

| Node | Reference |
| --- | --- |
| n0 | [reconcile-root](#reconcile-root) · [Reconciliation confirmation](glossary.md#p-reconcile) · [Page](glossary.md#w-page) |
| n1 | [reconcile-explanation](#reconcile-explanation) · [Owner reconciliation](glossary.md#c-reconcile) · [Text](glossary.md#w-text) |
| n2 | [reconcile-checked](#reconcile-checked) · [Owner reconciliation](glossary.md#c-reconcile) · [Checkbox](glossary.md#w-check) |
| n3 | [reconcile-confirm](#reconcile-confirm) · [Owner reconciliation](glossary.md#c-reconcile) · [Button](glossary.md#w-button) |
| n4 | [reconcile-cancel](#reconcile-cancel) · [Owner reconciliation](glossary.md#c-reconcile) · [Button](glossary.md#w-button) |
| n5 | [reconcile-feedback](#reconcile-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:reconcile:end -->

## logout

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="logout-root"></a>logout-root | — | [Logout confirmation](glossary.md#p-logout) | [Page](glossary.md#w-page) | — | [Logout confirmation](glossary.md#p-logout) | always |
| <a id="logout-explanation"></a>logout-explanation | logout-root | [Bank session](glossary.md#c-session) | [Text](glossary.md#w-text) | — | [Bank session](glossary.md#c-session) | always |
| <a id="logout-confirm"></a>logout-confirm | logout-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Confirm logout](glossary.md#a-close-session) | [Bank session](glossary.md#c-session) | always |
| <a id="logout-cancel"></a>logout-cancel | logout-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Invoking context](glossary.md#c-return-context); dismiss/cancel keeps the underlying surface and any provisional challenge unchanged only while the originating [bank session](glossary.md#c-session) remains current. | always |

<!-- ui-diagram:logout:start -->
```mermaid
flowchart TD
    n0["Logout confirmation"]
    n1["Bank session"]
    n2["Bank session"]
    n3["Bank session"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
```

| Node | Reference |
| --- | --- |
| n0 | [logout-root](#logout-root) · [Logout confirmation](glossary.md#p-logout) · [Page](glossary.md#w-page) |
| n1 | [logout-explanation](#logout-explanation) · [Bank session](glossary.md#c-session) · [Text](glossary.md#w-text) |
| n2 | [logout-confirm](#logout-confirm) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n3 | [logout-cancel](#logout-cancel) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
<!-- ui-diagram:logout:end -->

## operation-unsupported

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="operation-unsupported-root"></a>operation-unsupported-root | — | [Bank authorization](glossary.md#p-authorization) | [Page](glossary.md#w-page) | — | [Bank authorization](glossary.md#p-authorization) | always |
| <a id="operation-unsupported-back"></a>operation-unsupported-back | operation-unsupported-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back) | always |
| <a id="operation-unsupported-instructions"></a>operation-unsupported-instructions | operation-unsupported-root | [Bank challenge](glossary.md#c-challenge) | [Text](glossary.md#w-text) | — | [Bank challenge](glossary.md#c-challenge) | always |
| <a id="operation-unsupported-return"></a>operation-unsupported-return | operation-unsupported-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back); body return to accounts; enabled only when no [bank request is pending](glossary.md#s-busy). | always |
| <a id="operation-unsupported-feedback"></a>operation-unsupported-feedback | operation-unsupported-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Bank request pending](glossary.md#s-busy) · [Error feedback visible](glossary.md#s-error) · [Request feedback](glossary.md#c-feedback) | always |

<!-- ui-diagram:operation-unsupported:start -->
```mermaid
flowchart TD
    n0["Bank authorization"]
    n1["Bank session"]
    n2["Bank challenge"]
    n3["Bank session"]
    n4["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
```

| Node | Reference |
| --- | --- |
| n0 | [operation-unsupported-root](#operation-unsupported-root) · [Bank authorization](glossary.md#p-authorization) · [Page](glossary.md#w-page) |
| n1 | [operation-unsupported-back](#operation-unsupported-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n2 | [operation-unsupported-instructions](#operation-unsupported-instructions) · [Bank challenge](glossary.md#c-challenge) · [Text](glossary.md#w-text) |
| n3 | [operation-unsupported-return](#operation-unsupported-return) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n4 | [operation-unsupported-feedback](#operation-unsupported-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:operation-unsupported:end -->


## login-contract

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="login-contract-root"></a>login-contract-root | — | [Bank contract](glossary.md#p-bank-contract) | [Page](glossary.md#w-page) | — | [Bank contract](glossary.md#p-bank-contract) | always |
| <a id="login-contract-system-back"></a>login-contract-system-back | login-contract-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Bank session](glossary.md#c-session); Top-bar/system Back asks to close pending session; body Back returns directly. | always |
| <a id="login-contract-language"></a>login-contract-language | login-contract-root | [Language](glossary.md#c-language) | [Button](glossary.md#w-button) | [Choose language](glossary.md#a-language) | [Language](glossary.md#c-language); Interface choice only. | always |
| <a id="login-contract-settings"></a>login-contract-settings | login-contract-root | [SMS assistance](glossary.md#c-sms) | [Button](glossary.md#w-button) | [Open settings](glossary.md#a-settings) | [SMS assistance](glossary.md#c-sms); Existing settings boundary. | always |
| <a id="login-contract-faq"></a>login-contract-faq | login-contract-root | [Journey boundary](glossary.md#c-boundary) | [Button](glossary.md#w-button) | [Open FAQ](glossary.md#a-faq) | [Journey boundary](glossary.md#c-boundary); Public FAQ boundary. | always |
| <a id="login-contract-terms"></a>login-contract-terms | login-contract-root | [Bank contract](glossary.md#c-bank-terms) | [Text](glossary.md#w-text) | — | [Bank contract](glossary.md#c-bank-terms); actual text present only after readable terms load. | always |
| <a id="login-contract-load"></a>login-contract-load | login-contract-root | [Bank contract](glossary.md#c-bank-terms) | [Button](glossary.md#w-button) | [Load bank terms](glossary.md#a-load-terms) | [Bank contract](glossary.md#c-bank-terms); present only when readable terms are unavailable; enabled only while no request is [pending](glossary.md#s-busy). | always |
| <a id="login-contract-agree"></a>login-contract-agree | login-contract-root | [Bank contract](glossary.md#c-bank-terms) | [Checkbox](glossary.md#w-check) | [Toggle choice](glossary.md#a-toggle) | [Bank contract](glossary.md#c-bank-terms); present only after readable terms load. Enabled only after text layout and reaching its end, while no request is [pending](glossary.md#s-busy). | always |
| <a id="login-contract-accept"></a>login-contract-accept | login-contract-root | [Bank contract](glossary.md#c-bank-terms) | [Button](glossary.md#w-button) | [Accept and continue](glossary.md#a-accept) | [Bank contract](glossary.md#c-bank-terms); present only after readable terms load. Enabled only after text layout, reaching its end and checking [acceptance](glossary.md#w-check), while no request is [pending](glossary.md#s-busy). | always |
| <a id="login-contract-back"></a>login-contract-back | login-contract-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back) | always |
| <a id="login-contract-feedback"></a>login-contract-feedback | login-contract-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Bank request pending](glossary.md#s-busy) · [Error feedback visible](glossary.md#s-error) · [Request feedback](glossary.md#c-feedback) | always |

<!-- ui-diagram:login-contract:start -->
```mermaid
flowchart TD
    n0["Bank contract"]
    n1["Bank session"]
    n2["Language"]
    n3["SMS assistance"]
    n4["Journey boundary"]
    n5["Bank contract"]
    n6["Bank contract"]
    n7["Bank contract"]
    n8["Bank contract"]
    n9["Bank session"]
    n10["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n0 --> n6
    n0 --> n7
    n0 --> n8
    n0 --> n9
    n0 --> n10
```

| Node | Reference |
| --- | --- |
| n0 | [login-contract-root](#login-contract-root) · [Bank contract](glossary.md#p-bank-contract) · [Page](glossary.md#w-page) |
| n1 | [login-contract-system-back](#login-contract-system-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n2 | [login-contract-language](#login-contract-language) · [Language](glossary.md#c-language) · [Button](glossary.md#w-button) |
| n3 | [login-contract-settings](#login-contract-settings) · [SMS assistance](glossary.md#c-sms) · [Button](glossary.md#w-button) |
| n4 | [login-contract-faq](#login-contract-faq) · [Journey boundary](glossary.md#c-boundary) · [Button](glossary.md#w-button) |
| n5 | [login-contract-terms](#login-contract-terms) · [Bank contract](glossary.md#c-bank-terms) · [Text](glossary.md#w-text) |
| n6 | [login-contract-load](#login-contract-load) · [Bank contract](glossary.md#c-bank-terms) · [Button](glossary.md#w-button) |
| n7 | [login-contract-agree](#login-contract-agree) · [Bank contract](glossary.md#c-bank-terms) · [Checkbox](glossary.md#w-check) |
| n8 | [login-contract-accept](#login-contract-accept) · [Bank contract](glossary.md#c-bank-terms) · [Button](glossary.md#w-button) |
| n9 | [login-contract-back](#login-contract-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n10 | [login-contract-feedback](#login-contract-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:login-contract:end -->

## history-receipt

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="hr-root"></a>hr-root | — | [History receipt](glossary.md#p-history-receipt) | [Page](glossary.md#w-page) | — | [History receipt](glossary.md#p-history-receipt); localized heading and unchanged bank description; signed amount/currency, masked account, localized date/time with explicit UTC for ISO instants (unchanged bank timestamp in PDF) and optional supplied reference. | always |
| <a id="hr-back"></a>hr-back | hr-root | [Bank session](glossary.md#c-session) | [Button](glossary.md#w-button) | [Back](glossary.md#a-back) | [Back](glossary.md#a-back); toolbar and system variants. | always |
| <a id="hr-record-status"></a>hr-record-status | hr-root | [Account activity](glossary.md#c-history) | [Text](glossary.md#w-text) | — | [Account activity](glossary.md#c-history); live selected-row status confirms only that this record was returned in bank history. It never certifies settlement or a new successful transfer. | always |
| <a id="hr-facts"></a>hr-facts | hr-root | [Bank evidence](glossary.md#c-receipt) | [Section](glossary.md#w-section) | — | Native [bank-evidence](glossary.md#c-receipt) facts, in the following reading order; only values supplied by the selected history row/account. | always |
| <a id="hr-amount"></a>hr-amount | hr-facts | [Bank evidence](glossary.md#c-receipt) | [Text](glossary.md#w-text) | — | Signed amount and explicit currency from the selected [account activity](glossary.md#c-history), emphasized without changing its value. | always |
| <a id="hr-account"></a>hr-account | hr-facts | [Bank account](glossary.md#c-account) | [Text](glossary.md#w-text) | — | [Account name](glossary.md#c-party-label) and masked [account digits](glossary.md#c-number). | always |
| <a id="hr-description"></a>hr-description | hr-facts | [Account activity](glossary.md#c-history) | [Text](glossary.md#w-text) | — | Unchanged bank description from the selected [history row](glossary.md#c-history). | always |
| <a id="hr-date"></a>hr-date | hr-facts | [Bank evidence](glossary.md#c-receipt) | [Text](glossary.md#w-text) | — | Selected-row date/time: localized explicit UTC for an ISO instant, otherwise unchanged bank text; original precision/time-zone spelling remains in the [PDF](glossary.md#c-receipt-pdf). | always |
| <a id="hr-reference"></a>hr-reference | hr-facts | [Bank evidence](glossary.md#c-receipt) | [Text](glossary.md#w-text) | — | Supplied reference only when nonblank; a reference never guarantees settlement of the [recorded activity](glossary.md#c-history). | always |
| <a id="hr-qualification"></a>hr-qualification | hr-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Text](glossary.md#w-text) | — | [History-copy qualification](glossary.md#c-receipt-pdf); this local copy of bank-returned activity is not a bank certification or settlement guarantee. | always |
| <a id="hr-share"></a>hr-share | hr-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [Share bank evidence](glossary.md#a-share) | [Receipt PDF](glossary.md#c-receipt-pdf); first icon-only control in the shared document row, with localized accessible name and tooltip; enabled after preparation while no picker or export is pending. | always |
| <a id="hr-print"></a>hr-print | hr-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [Print receipt](glossary.md#a-print-receipt) | [Receipt PDF](glossary.md#c-receipt-pdf); second icon-only control, same icon and localized accessible name/tooltip as statements; enabled after preparation while no picker or export is pending. | always |
| <a id="hr-save"></a>hr-save | hr-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [Save receipt PDF](glossary.md#a-save-receipt) | [Receipt PDF](glossary.md#c-receipt-pdf); third icon-only control, download icon and shared localized accessible name/tooltip; enabled after preparation while no picker or export is pending. | always |
| <a id="hr-open"></a>hr-open | hr-root | [Receipt PDF](glossary.md#c-receipt-pdf) | [Button](glossary.md#w-button) | [Open document](glossary.md#a-open-document) | [Receipt PDF](glossary.md#c-receipt-pdf); fourth icon-only control, external-viewer icon and shared localized accessible name/tooltip; enabled after preparation while no picker or export is pending. | always |
| <a id="hr-status"></a>hr-status | hr-root | [Request feedback](glossary.md#c-feedback) | [Text](glossary.md#w-text) | — | [Request feedback](glossary.md#c-feedback); preparation/export progress, local save success or local failure; no monetary outcome claim. Later print failures appear in Android print preview. | always |
| <a id="hr-feedback"></a>hr-feedback | hr-root | [Request feedback](glossary.md#c-feedback) | [Feedback host](glossary.md#w-feedback) | [Dismiss feedback](glossary.md#a-ack-error) | [Request feedback](glossary.md#c-feedback); retained parent feedback and prominent session closure. | always |

<!-- ui-diagram:history-receipt:start -->
```mermaid
flowchart TD
    n0["History receipt"]
    n1["Bank session"]
    n2["Account activity"]
    n3["Bank evidence"]
    n4["Bank evidence"]
    n5["Bank account"]
    n6["Account activity"]
    n7["Bank evidence"]
    n8["Bank evidence"]
    n9["Receipt PDF"]
    n10["Receipt PDF"]
    n11["Receipt PDF"]
    n12["Receipt PDF"]
    n13["Receipt PDF"]
    n14["Request feedback"]
    n15["Request feedback"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n3 --> n4
    n3 --> n5
    n3 --> n6
    n3 --> n7
    n3 --> n8
    n0 --> n9
    n0 --> n10
    n0 --> n11
    n0 --> n12
    n0 --> n13
    n0 --> n14
    n0 --> n15
```

| Node | Reference |
| --- | --- |
| n0 | [hr-root](#hr-root) · [History receipt](glossary.md#p-history-receipt) · [Page](glossary.md#w-page) |
| n1 | [hr-back](#hr-back) · [Bank session](glossary.md#c-session) · [Button](glossary.md#w-button) |
| n2 | [hr-record-status](#hr-record-status) · [Account activity](glossary.md#c-history) · [Text](glossary.md#w-text) |
| n3 | [hr-facts](#hr-facts) · [Bank evidence](glossary.md#c-receipt) · [Section](glossary.md#w-section) |
| n4 | [hr-amount](#hr-amount) · [Bank evidence](glossary.md#c-receipt) · [Text](glossary.md#w-text) |
| n5 | [hr-account](#hr-account) · [Bank account](glossary.md#c-account) · [Text](glossary.md#w-text) |
| n6 | [hr-description](#hr-description) · [Account activity](glossary.md#c-history) · [Text](glossary.md#w-text) |
| n7 | [hr-date](#hr-date) · [Bank evidence](glossary.md#c-receipt) · [Text](glossary.md#w-text) |
| n8 | [hr-reference](#hr-reference) · [Bank evidence](glossary.md#c-receipt) · [Text](glossary.md#w-text) |
| n9 | [hr-qualification](#hr-qualification) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Text](glossary.md#w-text) |
| n10 | [hr-share](#hr-share) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n11 | [hr-print](#hr-print) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n12 | [hr-save](#hr-save) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n13 | [hr-open](#hr-open) · [Receipt PDF](glossary.md#c-receipt-pdf) · [Button](glossary.md#w-button) |
| n14 | [hr-status](#hr-status) · [Request feedback](glossary.md#c-feedback) · [Text](glossary.md#w-text) |
| n15 | [hr-feedback](#hr-feedback) · [Request feedback](glossary.md#c-feedback) · [Feedback host](glossary.md#w-feedback) |
<!-- ui-diagram:history-receipt:end -->

## home

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="home-root"></a>home-root | — | [p-home](glossary.md#p-banking-home) | [w-page](glossary.md#w-page) | — | [Home](glossary.md#p-banking-home). | always |
| <a id="home-brand"></a>home-brand | home-root | [c-app-brand](glossary.md#c-app-brand) | [w-text](glossary.md#w-text) | — | Retained [app identity](glossary.md#c-app-brand). | always |
| <a id="home-refresh"></a>home-refresh | home-root | [c-account](glossary.md#c-account) | [w-button](glossary.md#w-button) | [a-refresh](glossary.md#a-refresh) | Reload catalogue, invalidate all activity; refresh the rematched [Home account](glossary.md#c-home-selection). | always |
| <a id="home-catalogue-error"></a>home-catalogue-error | home-root | [c-feedback](glossary.md#c-feedback) | [w-text](glossary.md#w-text) | — | [Catalogue read feedback](glossary.md#c-feedback); only after a failed catalogue read, distinct from recent-activity failure. | always |
| <a id="home-catalogue-retry"></a>home-catalogue-retry | home-root | [c-feedback](glossary.md#c-feedback) | [w-button](glossary.md#w-button) | [a-retry-read](glossary.md#a-retry-read) | Retry the failed [catalogue read](glossary.md#c-account); visible with catalogue error and enabled while idle. | always |
| <a id="home-context"></a>home-context | home-root | [p-banking-home](glossary.md#p-banking-home) | [w-text](glossary.md#w-text) | — | [Home](glossary.md#p-banking-home) heading and account-section label before the selected summary. | always |
| <a id="home-account"></a>home-account | home-root | [c-home-selection](glossary.md#c-home-selection) | [w-choice](glossary.md#w-choice) | [a-select](glossary.md#a-select) | [c-home-selection](glossary.md#c-home-selection); Bank-ordered deposit choices with masked digits/currency; one selected account. No selection disables scoped controls. | always |
| <a id="home-privacy"></a>home-privacy | home-root | [c-balance](glossary.md#c-balance) | [w-button](glossary.md#w-button) | [a-toggle](glossary.md#a-toggle) | [Balance privacy](glossary.md#c-balance) masks summary and all activity amounts. | always |
| <a id="home-transfer"></a>home-transfer | home-root | [c-source](glossary.md#c-source) | [w-button](glossary.md#w-button) | [a-transfer](glossary.md#a-transfer) | Fix [funding account](glossary.md#c-source) to selected eligible deposit; enabled while idle with selection. | always |
| <a id="home-payment"></a>home-payment | home-root | [c-boundary](glossary.md#c-boundary) | [w-button](glossary.md#w-button) | [a-other](glossary.md#a-other) | [c-boundary](glossary.md#c-boundary); Account-scoped payment; enabled while idle with selection. | always |
| <a id="home-receipts"></a>home-receipts | home-root | [c-history](glossary.md#c-history) | [w-button](glossary.md#w-button) | [a-history](glossary.md#a-history) | [c-history](glossary.md#c-history); Open full selected-account history for explicit transaction choice; never choose a receipt automatically. | always |
| <a id="home-statements"></a>home-statements | home-root | [c-boundary](glossary.md#c-boundary) | [w-button](glossary.md#w-button) | [a-other](glossary.md#a-other) | [c-boundary](glossary.md#c-boundary); Explicit statement catalogue; enabled only for a supported selected product. | always |
| <a id="home-recent-title"></a>home-recent-title | home-root | [c-recent-activity](glossary.md#c-recent-activity) | [w-text](glossary.md#w-text) | — | [Recent activity](glossary.md#c-recent-activity) heading; View all follows inline at normal width/text, below it on narrow or enlarged text. | always |
| <a id="home-view-all"></a>home-view-all | home-root | [c-history](glossary.md#c-history) | [w-button](glossary.md#w-button) | [a-history](glossary.md#a-history) | [c-history](glossary.md#c-history); Reuse loaded/pending first page; show the complete selected-account history. | always |
| <a id="home-recent"></a>home-recent | home-root | [c-recent-activity](glossary.md#c-recent-activity) | [w-list](glossary.md#w-list) | — | [c-recent-activity](glossary.md#c-recent-activity); [Recent activity](glossary.md#c-recent-activity): loading, three actual records, empty or failed state; no invented placeholders. | always |
| <a id="home-recent-receipt"></a>home-recent-receipt | home-recent | [c-receipt-pdf](glossary.md#c-receipt-pdf) | [w-button](glossary.md#w-button) | [a-open-receipt](glossary.md#a-open-receipt) | [c-receipt-pdf](glossary.md#c-receipt-pdf); Tap one loaded row; snapshot its account/session for the factual receipt. | always |
| <a id="home-retry"></a>home-retry | home-recent | [c-feedback](glossary.md#c-feedback) | [w-button](glossary.md#w-button) | [a-retry-read](glossary.md#a-retry-read) | [c-feedback](glossary.md#c-feedback); Only after activity failure; retry the read without blocking other destinations. | always |
| <a id="home-guard"></a>home-guard | home-root | [c-marker](glossary.md#c-marker) | [w-text](glossary.md#w-text) | — | Outstanding [money uncertainty](glossary.md#c-marker) remains visible without certifying settlement. | always |
| <a id="home-back"></a>home-back | home-root | [c-session](glossary.md#c-session) | [w-system](glossary.md#w-system) | [a-back](glossary.md#a-back) | [c-session](glossary.md#c-session); Android Back requests session closure confirmation. | always |
| <a id="home-nav-home"></a>home-nav-home | home-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-home](glossary.md#a-home) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="home-nav-products"></a>home-nav-products | home-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-products](glossary.md#a-products) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="home-nav-services"></a>home-nav-services | home-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-services](glossary.md#a-services) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="home-nav-more"></a>home-nav-more | home-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-more](glossary.md#a-more) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |

<!-- ui-diagram:home:start -->
```mermaid
flowchart TD
    n0["Home"]
    n1["App identity"]
    n2["Bank account"]
    n3["Request feedback"]
    n4["Request feedback"]
    n5["Home"]
    n6["Home account selection"]
    n7["Balance privacy"]
    n8["Funding account"]
    n9["Journey boundary"]
    n10["Account activity"]
    n11["Journey boundary"]
    n12["Recent activity"]
    n13["Account activity"]
    n14["Recent activity"]
    n15["Receipt PDF"]
    n16["Request feedback"]
    n17["Money uncertainty marker"]
    n18["Bank session"]
    n19["Banking destinations"]
    n20["Banking destinations"]
    n21["Banking destinations"]
    n22["Banking destinations"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n0 --> n6
    n0 --> n7
    n0 --> n8
    n0 --> n9
    n0 --> n10
    n0 --> n11
    n0 --> n12
    n0 --> n13
    n0 --> n14
    n14 --> n15
    n14 --> n16
    n0 --> n17
    n0 --> n18
    n0 --> n19
    n0 --> n20
    n0 --> n21
    n0 --> n22
```

| Node | Reference |
| --- | --- |
| n0 | [home-root](#home-root) · [p-home](glossary.md#p-banking-home) · [w-page](glossary.md#w-page) |
| n1 | [home-brand](#home-brand) · [c-app-brand](glossary.md#c-app-brand) · [w-text](glossary.md#w-text) |
| n2 | [home-refresh](#home-refresh) · [c-account](glossary.md#c-account) · [w-button](glossary.md#w-button) |
| n3 | [home-catalogue-error](#home-catalogue-error) · [c-feedback](glossary.md#c-feedback) · [w-text](glossary.md#w-text) |
| n4 | [home-catalogue-retry](#home-catalogue-retry) · [c-feedback](glossary.md#c-feedback) · [w-button](glossary.md#w-button) |
| n5 | [home-context](#home-context) · [p-banking-home](glossary.md#p-banking-home) · [w-text](glossary.md#w-text) |
| n6 | [home-account](#home-account) · [c-home-selection](glossary.md#c-home-selection) · [w-choice](glossary.md#w-choice) |
| n7 | [home-privacy](#home-privacy) · [c-balance](glossary.md#c-balance) · [w-button](glossary.md#w-button) |
| n8 | [home-transfer](#home-transfer) · [c-source](glossary.md#c-source) · [w-button](glossary.md#w-button) |
| n9 | [home-payment](#home-payment) · [c-boundary](glossary.md#c-boundary) · [w-button](glossary.md#w-button) |
| n10 | [home-receipts](#home-receipts) · [c-history](glossary.md#c-history) · [w-button](glossary.md#w-button) |
| n11 | [home-statements](#home-statements) · [c-boundary](glossary.md#c-boundary) · [w-button](glossary.md#w-button) |
| n12 | [home-recent-title](#home-recent-title) · [c-recent-activity](glossary.md#c-recent-activity) · [w-text](glossary.md#w-text) |
| n13 | [home-view-all](#home-view-all) · [c-history](glossary.md#c-history) · [w-button](glossary.md#w-button) |
| n14 | [home-recent](#home-recent) · [c-recent-activity](glossary.md#c-recent-activity) · [w-list](glossary.md#w-list) |
| n15 | [home-recent-receipt](#home-recent-receipt) · [c-receipt-pdf](glossary.md#c-receipt-pdf) · [w-button](glossary.md#w-button) |
| n16 | [home-retry](#home-retry) · [c-feedback](glossary.md#c-feedback) · [w-button](glossary.md#w-button) |
| n17 | [home-guard](#home-guard) · [c-marker](glossary.md#c-marker) · [w-text](glossary.md#w-text) |
| n18 | [home-back](#home-back) · [c-session](glossary.md#c-session) · [w-system](glossary.md#w-system) |
| n19 | [home-nav-home](#home-nav-home) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n20 | [home-nav-products](#home-nav-products) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n21 | [home-nav-services](#home-nav-services) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n22 | [home-nav-more](#home-nav-more) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
<!-- ui-diagram:home:end -->

## services

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="services-root"></a>services-root | — | [p-services](glossary.md#p-services) | [w-page](glossary.md#w-page) | — | [Services](glossary.md#p-services). | always |
| <a id="services-brand"></a>services-brand | services-root | [App identity](glossary.md#c-app-brand) | [Text](glossary.md#w-text) | — | Retained bank-building mark and wordmark for [app identity](glossary.md#c-app-brand) in the shared forest toolbar. | always |
| <a id="services-refresh"></a>services-refresh | services-root | [c-account](glossary.md#c-account) | [w-button](glossary.md#w-button) | [a-refresh](glossary.md#a-refresh) | Reload the [account catalogue](glossary.md#c-account), invalidate cached/pending activity; disabled while busy. | always |
| <a id="services-catalogue-error"></a>services-catalogue-error | services-root | [c-feedback](glossary.md#c-feedback) | [w-text](glossary.md#w-text) | — | [Catalogue read feedback](glossary.md#c-feedback); only after a failed catalogue read, distinct from recent-activity failure. | always |
| <a id="services-catalogue-retry"></a>services-catalogue-retry | services-root | [c-feedback](glossary.md#c-feedback) | [w-button](glossary.md#w-button) | [a-retry-read](glossary.md#a-retry-read) | Retry the failed [catalogue read](glossary.md#c-account); visible with catalogue error and enabled while idle. | always |
| <a id="services-heading"></a>services-heading | services-root | [Services](glossary.md#p-services) | [Text](glossary.md#w-text) | — | Visible [Services](glossary.md#p-services) section heading. | always |
| <a id="services-service"></a>services-service | services-root | [c-boundary](glossary.md#c-boundary) | [w-button](glossary.md#w-button) | [a-other](glossary.md#a-other) | [c-boundary](glossary.md#c-boundary); Explicit registered-service payment entry; bank selection, preflight, consent and authorization remain required. | always |
| <a id="services-tax"></a>services-tax | services-root | [c-boundary](glossary.md#c-boundary) | [w-button](glossary.md#w-button) | [a-other](glossary.md#a-other) | [c-boundary](glossary.md#c-boundary); Explicit tax payment entry; bank selection, preflight, consent and authorization remain required. | always |
| <a id="services-card"></a>services-card | services-root | [c-boundary](glossary.md#c-boundary) | [w-button](glossary.md#w-button) | [a-other](glossary.md#a-other) | [c-boundary](glossary.md#c-boundary); Explicit card payment entry; bank selection, preflight, consent and authorization remain required. | always |
| <a id="services-nav-home"></a>services-nav-home | services-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-home](glossary.md#a-home) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="services-nav-products"></a>services-nav-products | services-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-products](glossary.md#a-products) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="services-nav-services"></a>services-nav-services | services-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-services](glossary.md#a-services) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="services-nav-more"></a>services-nav-more | services-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-more](glossary.md#a-more) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="services-back"></a>services-back | services-root | [Banking destinations](glossary.md#c-navigation) | [System surface](glossary.md#w-system) | [Back](glossary.md#a-back) | [Banking destinations](glossary.md#c-navigation); Android system Back control. | always |
<!-- ui-diagram:services:start -->
```mermaid
flowchart TD
    n0["Services"]
    n1["App identity"]
    n2["Bank account"]
    n3["Request feedback"]
    n4["Request feedback"]
    n5["Services"]
    n6["Journey boundary"]
    n7["Journey boundary"]
    n8["Journey boundary"]
    n9["Banking destinations"]
    n10["Banking destinations"]
    n11["Banking destinations"]
    n12["Banking destinations"]
    n13["Banking destinations"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n0 --> n6
    n0 --> n7
    n0 --> n8
    n0 --> n9
    n0 --> n10
    n0 --> n11
    n0 --> n12
    n0 --> n13
```

| Node | Reference |
| --- | --- |
| n0 | [services-root](#services-root) · [p-services](glossary.md#p-services) · [w-page](glossary.md#w-page) |
| n1 | [services-brand](#services-brand) · [App identity](glossary.md#c-app-brand) · [Text](glossary.md#w-text) |
| n2 | [services-refresh](#services-refresh) · [c-account](glossary.md#c-account) · [w-button](glossary.md#w-button) |
| n3 | [services-catalogue-error](#services-catalogue-error) · [c-feedback](glossary.md#c-feedback) · [w-text](glossary.md#w-text) |
| n4 | [services-catalogue-retry](#services-catalogue-retry) · [c-feedback](glossary.md#c-feedback) · [w-button](glossary.md#w-button) |
| n5 | [services-heading](#services-heading) · [Services](glossary.md#p-services) · [Text](glossary.md#w-text) |
| n6 | [services-service](#services-service) · [c-boundary](glossary.md#c-boundary) · [w-button](glossary.md#w-button) |
| n7 | [services-tax](#services-tax) · [c-boundary](glossary.md#c-boundary) · [w-button](glossary.md#w-button) |
| n8 | [services-card](#services-card) · [c-boundary](glossary.md#c-boundary) · [w-button](glossary.md#w-button) |
| n9 | [services-nav-home](#services-nav-home) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n10 | [services-nav-products](#services-nav-products) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n11 | [services-nav-services](#services-nav-services) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n12 | [services-nav-more](#services-nav-more) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n13 | [services-back](#services-back) · [Banking destinations](glossary.md#c-navigation) · [System surface](glossary.md#w-system) |
<!-- ui-diagram:services:end -->

## more

| Element | Parent | Concept | Widget | Actions | Content | Visible in |
| --- | --- | --- | --- | --- | --- | --- |
| <a id="more-root"></a>more-root | — | [p-more](glossary.md#p-more) | [w-page](glossary.md#w-page) | — | [More](glossary.md#p-more). | always |
| <a id="more-brand"></a>more-brand | more-root | [App identity](glossary.md#c-app-brand) | [Text](glossary.md#w-text) | — | Retained bank-building mark and wordmark for [app identity](glossary.md#c-app-brand) in the shared forest toolbar. | always |
| <a id="more-refresh"></a>more-refresh | more-root | [c-account](glossary.md#c-account) | [w-button](glossary.md#w-button) | [a-refresh](glossary.md#a-refresh) | Reload the [account catalogue](glossary.md#c-account), invalidate cached/pending activity; disabled while busy. | always |
| <a id="more-catalogue-error"></a>more-catalogue-error | more-root | [c-feedback](glossary.md#c-feedback) | [w-text](glossary.md#w-text) | — | [Catalogue read feedback](glossary.md#c-feedback); only after a failed catalogue read, distinct from recent-activity failure. | always |
| <a id="more-catalogue-retry"></a>more-catalogue-retry | more-root | [c-feedback](glossary.md#c-feedback) | [w-button](glossary.md#w-button) | [a-retry-read](glossary.md#a-retry-read) | Retry the failed [catalogue read](glossary.md#c-account); visible with catalogue error and enabled while idle. | always |
| <a id="more-heading"></a>more-heading | more-root | [More](glossary.md#p-more) | [Text](glossary.md#w-text) | — | Visible [More](glossary.md#p-more) section heading. | always |
| <a id="more-beneficiaries"></a>more-beneficiaries | more-root | [c-recipients](glossary.md#c-recipients) | [w-button](glossary.md#w-button) | [a-other](glossary.md#a-other) | [c-recipients](glossary.md#c-recipients); Explicit recipient management. | always |
| <a id="more-settings"></a>more-settings | more-root | [c-sms](glossary.md#c-sms) | [w-button](glossary.md#w-button) | [a-settings](glossary.md#a-settings) | [c-sms](glossary.md#c-sms); Language, privacy, SMS and token settings. | always |
| <a id="more-faq"></a>more-faq | more-root | [c-boundary](glossary.md#c-boundary) | [w-button](glossary.md#w-button) | [a-faq](glossary.md#a-faq) | [c-boundary](glossary.md#c-boundary); Explicit public FAQ read. | always |
| <a id="more-logout"></a>more-logout | more-root | [c-session](glossary.md#c-session) | [w-button](glossary.md#w-button) | [a-logout](glossary.md#a-logout) | [c-session](glossary.md#c-session); Request logout confirmation; never clear token or uncertainty markers. | always |
| <a id="more-token"></a>more-token | more-root | [c-token-help](glossary.md#c-token-help) | [w-section](glossary.md#w-section) | [a-other](glossary.md#a-other) | Pending/unavailable [token guidance](glossary.md#c-token-help) with explicit setup/recovery action. Hidden while checking or active; active status/revocation remain in Settings. No automatic enrollment or revocation. | always |
| <a id="more-token-expand"></a>more-token-expand | more-token | [c-token-help](glossary.md#c-token-help) | [w-button](glossary.md#w-button) | [a-toggle](glossary.md#a-toggle) | Expand/collapse the local [token guidance](glossary.md#c-token-help); available only with the nonactive notice. | always |
| <a id="more-nav-home"></a>more-nav-home | more-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-home](glossary.md#a-home) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="more-nav-products"></a>more-nav-products | more-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-products](glossary.md#a-products) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="more-nav-services"></a>more-nav-services | more-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-services](glossary.md#a-services) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="more-nav-more"></a>more-nav-more | more-root | [c-navigation](glossary.md#c-navigation) | [w-button](glossary.md#w-button) | [a-more](glossary.md#a-more) | [Banking destinations](glossary.md#c-navigation); enabled while idle. | always |
| <a id="more-back"></a>more-back | more-root | [Banking destinations](glossary.md#c-navigation) | [System surface](glossary.md#w-system) | [Back](glossary.md#a-back) | [Banking destinations](glossary.md#c-navigation); Android system Back control. | always |
<!-- ui-diagram:more:start -->
```mermaid
flowchart TD
    n0["More"]
    n1["App identity"]
    n2["Bank account"]
    n3["Request feedback"]
    n4["Request feedback"]
    n5["More"]
    n6["Recipients"]
    n7["SMS assistance"]
    n8["Journey boundary"]
    n9["Bank session"]
    n10["Native token help"]
    n11["Native token help"]
    n12["Banking destinations"]
    n13["Banking destinations"]
    n14["Banking destinations"]
    n15["Banking destinations"]
    n16["Banking destinations"]
    n0 --> n1
    n0 --> n2
    n0 --> n3
    n0 --> n4
    n0 --> n5
    n0 --> n6
    n0 --> n7
    n0 --> n8
    n0 --> n9
    n0 --> n10
    n10 --> n11
    n0 --> n12
    n0 --> n13
    n0 --> n14
    n0 --> n15
    n0 --> n16
```

| Node | Reference |
| --- | --- |
| n0 | [more-root](#more-root) · [p-more](glossary.md#p-more) · [w-page](glossary.md#w-page) |
| n1 | [more-brand](#more-brand) · [App identity](glossary.md#c-app-brand) · [Text](glossary.md#w-text) |
| n2 | [more-refresh](#more-refresh) · [c-account](glossary.md#c-account) · [w-button](glossary.md#w-button) |
| n3 | [more-catalogue-error](#more-catalogue-error) · [c-feedback](glossary.md#c-feedback) · [w-text](glossary.md#w-text) |
| n4 | [more-catalogue-retry](#more-catalogue-retry) · [c-feedback](glossary.md#c-feedback) · [w-button](glossary.md#w-button) |
| n5 | [more-heading](#more-heading) · [More](glossary.md#p-more) · [Text](glossary.md#w-text) |
| n6 | [more-beneficiaries](#more-beneficiaries) · [c-recipients](glossary.md#c-recipients) · [w-button](glossary.md#w-button) |
| n7 | [more-settings](#more-settings) · [c-sms](glossary.md#c-sms) · [w-button](glossary.md#w-button) |
| n8 | [more-faq](#more-faq) · [c-boundary](glossary.md#c-boundary) · [w-button](glossary.md#w-button) |
| n9 | [more-logout](#more-logout) · [c-session](glossary.md#c-session) · [w-button](glossary.md#w-button) |
| n10 | [more-token](#more-token) · [c-token-help](glossary.md#c-token-help) · [w-section](glossary.md#w-section) |
| n11 | [more-token-expand](#more-token-expand) · [c-token-help](glossary.md#c-token-help) · [w-button](glossary.md#w-button) |
| n12 | [more-nav-home](#more-nav-home) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n13 | [more-nav-products](#more-nav-products) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n14 | [more-nav-services](#more-nav-services) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n15 | [more-nav-more](#more-nav-more) · [c-navigation](glossary.md#c-navigation) · [w-button](glossary.md#w-button) |
| n16 | [more-back](#more-back) · [Banking destinations](glossary.md#c-navigation) · [System surface](glossary.md#w-system) |
<!-- ui-diagram:more:end -->
