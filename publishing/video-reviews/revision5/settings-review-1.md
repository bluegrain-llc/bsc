# Settings — independent review cycle 1 of 5

## Result

**0 verified findings.** No changes required in `chapters/settings.json` or `scripts/capture/ShowcaseSettingsChapterTest.kt`. This cycle reviewed the current revised files independently; it did not reuse an earlier review result. Three scenes and beat IDs remain unchanged.

## Evidence inspected

- Repository `AGENTS.md`, current scope and website/public-distribution boundaries in `README.md`, `feature-specs/README.md`, `feature-specs/ui/README.md`, and the repository Audit UI contracts skill.
- Relevant Behavior/Invariants and test mappings in `session-and-login.md`, `accounts-and-history.md`, `bank-authorization.md`, `language-and-accessibility.md`, and `native-token.md`. Traced the accounts flow's Settings boundary, loaded-history/reconciliation states and logout cancellation against the corresponding layouts/glossary. Settings/privacy remain explicit pilot boundaries rather than inferred modeled coverage.
- Actual composables/state transitions: `SmsSettings.kt`, `PrivacyPolicy.kt`, `BankingApp.kt:Page`, `TokenBscHelp.kt:TokenBscSettings`, and `LiveBankScreen.kt` login/setup, toolbar menu, Settings return, FAQ, history, reconciliation, logout confirmation and transaction-row presentation. Checked `SubmissionGuard.kt` and relevant `MobileBankClient.kt` FAQ/history parsing.
- Current owned JSON and complete shared `scripts/capture/video-scripts.json`, including SMS policy, action-specific timing rules, overview anchors and Settings' original three-scene order. Inspected `ShowcaseScript.kt`, `ShowcasePacing.kt`, preparation interaction/lifecycle handling and recorder budget constraints.
- Existing mapped examples/assertions: `LiveScreenTest.moneyReconciliationNeedsLoadedHistoryAndFreshCheckedConfirmation`, `failedHistoryReadCannotEnableMoneyReconciliation`, `publicFaqDoesNotSubmitPersonalLogin`, `faqReadFailureRetriesOnlyAfterExplicitTap`, SMS delivery/combined-question cases, `SmsPermissionFlowTest.launchAndSettingsNeverRequestBroadSmsPermission`, relevant `LanguageIntegrationTest` Settings cases, plus `SpanishTestTheme` and its login/keyboard helpers. Existing capture examples include `ShowcaseSmsSettingsTest`.

## Scene-by-scene agreement

1. `ShowcaseSettingsChapterTest.deliveryPreferenceReturnsToSms` / `settings-01`: opens current toolbar Settings after quiet fictional login; observes language/inactive token content; reads app SMS guidance for 10 seconds; changes the actual assistance switch and Ask/Email/SMS chips with persistent-setting assertions. Assistance enabled resets preferred medium to SMS in production, matching this test. No Android approval dialog, code delivery, typed SMS or autofill is claimed. Captured `settings-enabled` hold preserves the overview anchor. A local `finally` restores both settings before generated capture completion.
2. `ShowcaseSettingsChapterTest.privacyFaqAndLogoutConfirmation` / `settings-02`: shows actual offline privacy from banking Settings, returns through privacy and Settings, reads/expands a fictional FAQ, then cancels the real logout confirmation. The privacy conditional removes/recreates `Page`, so the language control returns at the top rather than retaining the old Settings scroll position. Assertions retain authenticated accounts, exclude login and limit subsequent transport activity to one FAQ read. Direction explicitly describes canceled logout and omits unsupported live profile editing.
3. `ShowcaseSettingsChapterTest.loadedHistoryAndExplicitReconciliation` / `settings-03`: seeds only an opaque fictional uncertainty marker; shows the real pending warning; opens actual source-account history; displays parsed description/reference; opens actual reconciliation with unchecked acknowledgement and disabled Confirm; checks then explicitly confirms. Assertions require the marker until confirmation, remove it afterward, show real review-recorded feedback and prohibit bank writes. Production renders the supplied reference separately in `LiveTransactionRow`; neither scenario nor fixture claims settlement, reversal or replay. Cleanup resolves only its own marker.

Every fake transport route is explicitly matched; unexpected routes throw and are retained for final assertions even if an optional app read catches the exception. Saved-login/token-store doubles reject credential storage, biometric unlocking and token mutations. Client signing configuration and identities are standalone fictional values.

## Validation performed

- `python3 scripts/check-feature-specs.py` — passed: 12 features, no structural/reference errors or explicit declared coverage gaps; no bank requests or Android tests executed.
- Read-only JSON/method validation — passed: valid fragment; `settings` ID and quiet setup retained; exactly three scenes; stable `settings-01` through `settings-03`; every binding resolves to a concrete owned `@Test` method; no scene requires SMS autofill.
- Installed process tooling observed: `/home/dmitry.kropachev/.local/bin/codex`, reporting `codex-cli 0.163.0`. No alternate agent process or sub-agent was started.

## Limits and parent handoff

No Gradle, emulator, device, APK installation, bank contact, recording, commit or push occurred. Kotlin compilation, exact clipping/touch behavior, screenshots and actual native-speed duration are unverified; parent must run compilation and all three rehearsals before recording. Checked-in capture timing is bounded, but static inspection cannot certify the recorder's elapsed budget. No rendered Markdown/UI inspection was performed; no new pilot was accepted or modified.

No new shared-fix requests. Parent's planned fragment merge must replace the stale Settings entries in shared `video-scripts.json`. Preserve the existing documented caption mapping for scene 2: offline demo profile/security/help/logout tour → current banking privacy, FAQ and canceled logout. This review introduced no additional caption, scene-count or scene-order changes. Settings token activation/revocation journeys remain owned by the token chapter.
