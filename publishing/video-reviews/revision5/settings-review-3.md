# Settings — independent review and fix cycle 3 of 5

Result: **0 verified findings.** Independently traced the current three scenarios against current Android composables, service behavior and mapped tests. No fixes justified; `chapters/settings.json` and `scripts/capture/ShowcaseSettingsChapterTest.kt` remain unchanged. No findings were invented to satisfy a cycle count.

## Evidence inspected

- Repository `AGENTS.md`, `README.md` current scope, security/integration and website publishing boundaries, `feature-specs/README.md`, `feature-specs/ui/README.md`, and `.agents/skills/audit-ui-contracts/SKILL.md`. Applied the audit skill. No startup refresh error was reported.
- Current owned JSON and full shared `scripts/capture/video-scripts.json`: global SMS policy, quiet setup, timing rules, original chapter order and overview excerpt.
- Behavior/Invariants and mapped test places in `session-and-login.md`, `accounts-and-history.md`, `bank-authorization.md`, `language-and-accessibility.md` and `native-token.md`. Compared accounts/history/reconciliation/logout flow rows against corresponding layout tables and referenced glossary concepts. Settings/privacy/FAQ internals remain explicit behavior boundaries, not inferred pilot coverage.
- Actual `SmsSettingsScreen` / `SmsAccessSettings` in `ui/SmsSettings.kt`; `PrivacyPolicyScreen` and its Back handler; `BankingApp.kt:Page` scroll container; `TokenBscHelp.kt:TokenBscSettings`; `LiveBankScreen.kt` quiet login entry, toolbar menu, Settings/FAQ return, logout dialog, history loading/rendering, reconciliation controls and passive result feedback; `network/SubmissionGuard.kt` marker semantics.
- Current mapped assertions in `LiveScreenTest.moneyReconciliationNeedsLoadedHistoryAndFreshCheckedConfirmation` and `failedHistoryReadCannotEnableMoneyReconciliation`; `SmsPermissionFlowTest.launchAndSettingsNeverRequestBroadSmsPermission`; `LanguageIntegrationTest.privacyAndSystemOtpGuidanceRenderAcrossLanguagesAndTextSizes`. Also inspected actual `SpanishTestTheme`, login/keyboard helper signatures and `ShowcaseSmsSettingsTest` as a capture example.
- Shared `ShowcaseScript.kt`, `ShowcasePacing.kt`, preparation lifecycle/interaction transforms and recorder limit. Existing review reports were read only after tracing current implementation independently, to cross-check handoff limitations.

## Scene conclusions

| Stable beat | Exact scene | Current evidence |
| --- | --- | --- |
| `settings-01` | `ShowcaseSettingsChapterTest#deliveryPreferenceReturnsToSms` | Uses authenticated toolbar Settings. Reads app SMS guidance, toggles actual assistance, selects Ask/Email/SMS with persisted-preference assertions and prohibits extra bank calls. Production enabling assistance resets delivery to SMS, matching the assertions. Shows no Android consent dialog or code entry. Local `finally` restores enabled assistance and SMS before generated capture completion. Existing `settings-enabled` overview anchor remains intact. |
| `settings-02` | `ShowcaseSettingsChapterTest#privacyFaqAndLogoutConfirmation` | Opens actual offline privacy, scrolls, returns through privacy and Settings, reads/expands one fictional FAQ and cancels real logout confirmation. The privacy conditional removes Settings' `Page` and recreates its initial scroll state on return; the language assertion therefore matches implementation. Assertions retain accounts, exclude login and permit only one additional FAQ read. No live profile editor or completed logout is claimed. |
| `settings-03` | `ShowcaseSettingsChapterTest#loadedHistoryAndExplicitReconciliation` | Seeds an opaque synthetic uncertainty marker, displays actual warning, requires loaded source-account history, reads actual parsed description/reference, then opens unchecked reconciliation with disabled Confirm. Explicit checkbox and Confirm remove the marker and display actual review-recorded feedback. Assertions prohibit financial writes and require exactly one history request. This demonstrates owner acknowledgment, not settlement, cancellation, reversal or retry. Cleanup resolves only its own synthetic marker. |

All three scenes bind existing concrete owned `@Test` methods. Three-scene order and `settings-01`/`settings-02`/`settings-03` IDs remain stable. Fake transport fails on unexpected routes and retains them for final assertions even when optional reads catch exceptions. Standalone fictional signing/client/device/login/account/FAQ/history values require no private integration configuration. Saved-login/token-store doubles reject biometric requests, credential saving and token mutations. Token activation/revocation remain in the token chapter.

## Checks performed

- `python3 scripts/check-feature-specs.py` passed: 12 feature references verified, no structural errors or explicit declared coverage gaps. This checks declarations; it did not run Android tests or prove complete semantic coverage.
- Read-only Python validation passed for required fragment fields, stable scene/beat count and order, exact method bindings, SMS flags and preserved overview anchor.
- Parent preparation's `instrument_interactions` and `instrument_fixture` ran in memory for the owned class. All three methods accepted; exactly three generated lifecycle entries and finish calls were verified. No disposable checkout or generated file was written.
- Installed process tooling observed at `/home/dmitry.kropachev/.local/bin/codex`, reporting `codex-cli 0.163.0`. No alternate agent process or sub-agent was started.

## Parent handoff and limits

No new shared-code fixes requested. Parent must perform the already planned manifest merge: replace shared Settings' stale `ShowcaseSmsSettingsTest`, demo Settings tour and reused reconciliation scene with the three bindings and wording in the owned fragment. Preserve `settings-enabled` for the overview. Existing caption remapping remains: offline demo profile/security/help/logout tour → current banking privacy, FAQ and canceled logout. This cycle adds no remapping or scene split.

Compilation, actual touch/clipping behavior, visual playback and native-speed duration remain unverified. Reconciliation inherits 8-second before/after holds from global rules in addition to explicit reading holds; parent must inspect actual elapsed events against the approximately 175-second scenario budget before recording acceptance. Static inspection establishes no runtime budget failure. No rendered Markdown/UI inspection was performed; no new pilot was accepted or modified.

No Gradle, emulator, device action, APK install, bank contact, recording, agent spawning, commit or push occurred. Only this report was written. Videos, shared preparation and rehearsals remain parent-owned.
