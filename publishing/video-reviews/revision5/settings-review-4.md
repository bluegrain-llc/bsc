# Settings — independent review and fix cycle 4 of 5

Result: **0 verified findings.** Current fragment and dedicated capture tests agree with inspected current Android behavior. No change justified in `chapters/settings.json` or `scripts/capture/ShowcaseSettingsChapterTest.kt`; only this report was written. Three scenarios, order, beat IDs and method bindings remain stable.

## Evidence inspected

Read repository `AGENTS.md`, `README.md` current scope/security and website ownership boundaries, `feature-specs/README.md`, `feature-specs/ui/README.md`, and `.agents/skills/audit-ui-contracts/SKILL.md`. Applied the audit skill. No startup refresh error was reported.

Read full current owned fragment, full shared `scripts/capture/video-scripts.json`, and full owned capture class. Checked global SMS policy, quiet setup, timing rules and `settings-enabled` overview anchor.

Traced actual implementation:

- `ui/SmsSettings.kt`: content order, assistance persistence, enabling assistance restoring SMS, Ask/SMS/Email selection, eligibility guidance and privacy entry.
- `ui/TokenBscHelp.kt`: actual inactive Settings content and active-token boundary. Settings chapter does not enroll, show generated codes or revoke.
- `ui/PrivacyPolicy.kt`, `ui/BankingApp.kt:Page`: scrollable privacy, nested Back handler, Settings recreation after privacy return.
- `ui/LiveBankScreen.kt`: manual fixture login, toolbar menu, Settings/FAQ return, expanded FAQ rendering, logout confirmation/cancellation, account history entry, loaded-history gate, reconciliation warnings/checkbox/Confirm and passive review-recorded feedback.
- `network/SubmissionGuard.kt`: synthetic opaque marker, explicit acknowledgment and cleanup resolving only the scene's own marker. Inspected `MobileBankClient.kt` timeout units; fixture `SessionTimeout:30` means minutes.
- `ShowcaseScript.kt`, `ShowcasePacing.kt`, and preparation transforms: quiet credential actions, paced physical interaction wrappers, before/after holds, lifecycle completion and SMS restoration.

Compared affected Behavior/Invariants and declared test mappings in `session-and-login.md`, `accounts-and-history.md`, `bank-authorization.md`, `language-and-accessibility.md` and `native-token.md`. Inspected accounts flow rows and linked history/reconciliation/logout layout rows. Settings/privacy/FAQ internals remain explicit pilot boundaries. Existing mappings do not establish executed coverage.

Inspected assertions in `LiveScreenTest.moneyReconciliationNeedsLoadedHistoryAndFreshCheckedConfirmation`, `failedHistoryReadCannotEnableMoneyReconciliation`, `publicFaqDoesNotSubmitPersonalLogin`, and `faqReadFailureRetriesOnlyAfterExplicitTap`; `SmsPermissionFlowTest.launchAndSettingsNeverRequestBroadSmsPermission`; `LanguageIntegrationTest.firstSmsChoiceAndReadOnlyCardsFitEveryLanguageAtNormalAndLargeText` and `privacyAndSystemOtpGuidanceRenderAcrossLanguagesAndTextSizes`. Checked actual `SpanishTestTheme`, login/keyboard helper signatures and `ShowcaseSmsSettingsTest` capture example. Earlier cycle reports were read after direct implementation inspection to check handoff consistency.

## Scene conclusions

| Beat | Exact scene | Agreement |
| --- | --- | --- |
| `settings-01` | `ShowcaseSettingsChapterTest#deliveryPreferenceReturnsToSms` | Authenticated toolbar Settings; reads app SMS guidance, toggles actual switch, selects Ask/Email/SMS, asserts persisted choices and unchanged request list. Enabling assistance resets SMS in production. Local `finally` restores assistance and SMS before generated completion. No Android consent dialog, SMS typing, delivery or autofill is claimed. |
| `settings-02` | `ShowcaseSettingsChapterTest#privacyFaqAndLogoutConfirmation` | Actual privacy screen and Back handling, one explicit fictional FAQ read and expanded answer, real logout confirmation followed by Continue here. Assertions retain authenticated accounts, exclude login and constrain subsequent requests to FAQ. No profile editor or completed logout is claimed. |
| `settings-03` | `ShowcaseSettingsChapterTest#loadedHistoryAndExplicitReconciliation` | Synthetic pre-existing marker only; actual uncertainty warning and source-account history; movement/reference readability checks; actual unchecked acknowledgment and disabled Confirm; explicit checkbox/Confirm clears marker and shows review-recorded feedback. One history read, no financial write. Does not claim settlement, cancellation, reversal or replay. |

Standalone fake client configuration supplies fictional credentials, device, owner, account, history and FAQ. Transport rejects unexpected routes and retains failures for assertions, including optional reads whose exceptions the app may catch. Saved-login/token-store doubles reject biometric unlocking, credential saving and token mutation. No real integration configuration is required.

## Checks performed

- `python3 scripts/check-feature-specs.py` passed: 12 features; no structural/reference errors or explicit declared coverage gaps. No Android tests or bank requests executed.
- Read-only Python validation passed: required fragment fields, three scenes/beats, stable IDs/order, concrete `@Test` bindings, false SMS-autofill flags and preserved overview hold.
- Executed parent preparation's `instrument_fixture` in memory, including its interaction transformation. All three methods accepted; exactly three generated lifecycle entries and finish blocks verified. No generated checkout/source written.
- Installed process tooling observed: `/home/dmitry.kropachev/.local/bin/codex`, `codex-cli 0.163.0`. No replacement binary or additional agent process used; executable origin was not independently re-established by this review.

## Shared requests and limits

No new shared-code fix requested. Parent still needs the planned fragment merge: shared `video-scripts.json` contains stale Settings class bindings and offline demo wording. Replace its Settings chapter with the owned fragment and retain the `settings-enabled` overview anchor. Existing caption mapping remains offline demo profile/security/help/logout tour → current banking privacy, FAQ and canceled logout. This cycle introduces no additional mapping or scene split.

Kotlin compilation, emulator rehearsal, actual clipping/touch behavior, rendered UI/Markdown, playback and native-speed duration remain unverified. Parent must compile and rehearse all three exact methods before recording acceptance. Global reconciliation actions add 8-second before/after holds to explicit reading holds; assess actual event duration against the approximately 175-second recorder budget. No runtime duration failure is asserted from static review. No new pilot was accepted or modified.

No Gradle, emulator, device action, APK install, bank contact, recording, sub-agent spawn, commit or push occurred. Production app, translations, website, shared capture files and other chapters were not edited. Shared preparation and videos remain parent-owned work.
