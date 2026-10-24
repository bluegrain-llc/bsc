# Settings — independent review and fix cycle 5 of 5

Result: **0 verified findings.** Reviewed the current fragment and all three capture methods against current implementation and mapped test assertions. No justified change to `chapters/settings.json` or `scripts/capture/ShowcaseSettingsChapterTest.kt`; only this report was written. Scene count, order, IDs, method bindings and caption mapping remain unchanged.

## Evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, banking/security and separate website ownership boundaries; `feature-specs/README.md`; `feature-specs/ui/README.md`; repository `.agents/skills/audit-ui-contracts/SKILL.md`. Applied the audit skill. No startup refresh error was reported.
- Full owned Settings JSON fragment, full shared `scripts/capture/video-scripts.json`, full `ShowcaseSettingsChapterTest.kt`, capture examples and shared pacing/lifecycle/preparation code. Checked quiet credential setup, SMS restoration before finish, the `settings-enabled` overview anchor, and global reconciliation reading holds.
- Actual `SmsSettings.kt`: Settings content order, language, Token BSC status, app SMS guidance, persisted assistance switch, Ask/SMS/Email chips, enabling assistance restoring SMS, delivery eligibility text and privacy entry.
- Actual `TokenBscHelp.kt`, `PrivacyPolicy.kt`, `BankingApp.kt:Page`, `LanguagePicker.kt` entry references, and `LiveBankScreen.kt`: inactive token presentation; scrollable privacy and nested Back; toolbar Settings/Help/Logout; expanded bank FAQ; canceled logout retaining accounts; explicit history entry and loaded-history gate; reconciliation warnings, unchecked checkbox, disabled/enabled Confirm and review-recorded feedback.
- `MobileBankClient.kt` FAQ and timeout handling; `SubmissionGuard.kt` opaque money marker, checked acknowledgment and marker-specific cleanup. Fixture timeout 30 means minutes, not seconds. No bank result screen is fabricated.
- Affected Behavior/Invariants, Entry Points and Test Places in `accounts-and-history.md`, `session-and-login.md`, `bank-authorization.md`, `language-and-accessibility.md`, and `native-token.md`. Examined accounts flow and linked history/reconciliation/logout layout rows. Settings/privacy/FAQ internals remain explicit pilot boundaries.
- Existing assertions in `LiveScreenTest.moneyReconciliationNeedsLoadedHistoryAndFreshCheckedConfirmation`, `failedHistoryReadCannotEnableMoneyReconciliation`, `publicFaqDoesNotSubmitPersonalLogin`, and `faqReadFailureRetriesOnlyAfterExplicitTap`; `SmsPermissionFlowTest.launchAndSettingsNeverRequestBroadSmsPermission`; `LanguageIntegrationTest.privacyAndSystemOtpGuidanceRenderAcrossLanguagesAndTextSizes` and relevant Settings/token references. Checked actual `SpanishTestTheme`, `openFixtureLogin`, and `hideFixtureKeyboard` signatures. Read cycle 4 report after direct source review for handoff consistency.

## Scene conclusions

| Beat | Exact scene | Review result |
| --- | --- | --- |
| `settings-01` | `ShowcaseSettingsChapterTest#deliveryPreferenceReturnsToSms` | Current authenticated toolbar Settings; app SMS guidance held 10 seconds; assistance off/on and Ask/Email/SMS demonstrated with persisted-state assertions. Bank request list must remain unchanged. Local finally restores assistance and SMS before parent-generated finish. No Android dialog, code delivery, typing or autofill claimed. |
| `settings-02` | `ShowcaseSettingsChapterTest#privacyFaqAndLogoutConfirmation` | Current privacy screen, scroll and return; one explicit fictional FAQ read and expanded answer; real logout confirmation followed by Continue here. Accounts retained, login absent, only FAQ read allowed after baseline. No profile editor or completed logout claimed. |
| `settings-03` | `ShowcaseSettingsChapterTest#loadedHistoryAndExplicitReconciliation` | Actual warning from a synthetic pre-existing opaque marker; acknowledgment unavailable on accounts; exact account history read with movement/reference readability assertions; real unchecked acknowledgment and disabled Confirm; explicit checkbox/Confirm clears marker and shows real review-recorded feedback. Exactly one history read; no financial write. No claim of retry, reversal, cancellation or settlement. |

Fictional transport rejects unexpected routes and records them so optional-read exception handling cannot silently hide a wrong route. Standalone fake signing configuration, credentials, owner/device/account/history/FAQ require no private integration assets. Saved-login and token-store doubles prohibit biometric unlock, credential saving and token mutation.

## Verification

- `python3 scripts/check-feature-specs.py`: **passed**; 12 features; no structural/reference failures or explicit declared coverage gaps. This checks declarations, not runtime coverage.
- Read-only Python validation: **passed** for required fragment fields, stable three-scene order, beat IDs, concrete `@Test` method bindings, false SMS-autofill flags and retained overview hold.
- Parent `instrument_fixture` executed **in memory** on the owned class: **passed**, all three methods accepted, exactly three lifecycle entries and finish blocks generated. No prepared checkout written. This is not Kotlin compilation.
- Installed binary observed: `/home/dmitry.kropachev/.local/bin/codex`, `codex-cli 0.163.0`. No alternate binary or child agent invoked; this review did not independently establish executable fork provenance.

## Shared handoff and limits

No new shared fix requested. Parent still must perform the planned merge: replace shared `video-scripts.json` Settings chapter with the owned fragment and retain the `settings-enabled` overview anchor. Shared Settings bindings still reference the earlier helper/demo/reused classes. Existing substantive caption replacement remains offline demo profile/security/help/logout → current banking privacy, FAQ and canceled logout. This cycle adds no replacement or split.

Parent must compile and rehearse all three exact methods, inspect actual clipping/taps and playback, and measure native-speed scene duration against the approximately 175-second recorder budget before recording acceptance. Reconciliation's three globally paced actions each add 8 seconds before and after, on top of explicit reading holds. No duration failure is established by static review.

No rendered UI/Markdown inspection, Kotlin compilation, Android tests, emulator rehearsal or recording occurred. No new pilot accepted or changed. No Gradle, device action, APK install, bank contact, sub-agent spawn, commit or push. Production app, translations, website, shared files and other chapters unchanged by this review.
