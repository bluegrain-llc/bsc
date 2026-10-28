# Settings chapter — initial revision

Initial revision complete. This report does not claim the five later independent review/fix cycles, compilation, rehearsal or new recordings occurred. No subagents, Gradle, emulator/device actions, bank requests, APK installation, commits or pushes were used.

## Owned changes

- `/extra/dkropachev/bsc-video-revision5-work/chapters/settings.json`
- `scripts/capture/ShowcaseSettingsChapterTest.kt`
- This report.

Three scenarios remain in their original order. Chapter ID, `quietSetup`, required schema, and `settings-01`, `settings-02`, `settings-03` beat IDs remain. All scene bindings now use concrete `@Test` methods in `ShowcaseSettingsChapterTest`. Each scene retains `requiresSmsAutofill: false`; none depicts or claims SMS delivery, autofill, or an Android approval dialog. Goals and directions now describe actual user actions and their consequences.

## Inspected evidence

Read `AGENTS.md`, `README.md` current scope and website/integration boundaries, `TRANSLATIONS.md`, `feature-specs/README.md`, `feature-specs/ui/README.md`, and `.agents/skills/audit-ui-contracts/SKILL.md`. Applied the audit skill to the affected boundary and reconciliation flow. Read affected Behavior/Invariants and test mappings in accounts/history, bank authorization, language/accessibility, demo/persistence and native-token contracts; inspected session/login SMS and Settings rules as well.

Actual UI inspected:

- `ui/LiveBankScreen.kt`: real toolbar `live-more-actions` → `live-settings`, `live-faq`, `live-logout`; FAQ request/expand/Back; logout confirmation/cancel; loaded-history reconciliation gate; unchecked acknowledgement and explicit confirmation; review-recorded feedback; direct home account history action.
- `ui/SmsSettings.kt`: language, Token BSC status, guidance, optional assistance switch, Ask/SMS/Email chips, delivery eligibility guidance, privacy entry. Enabling assistance also restores SMS preference.
- `ui/TokenBscHelp.kt`: actual inactive/active/recovery status presentation; Settings is persistent status/revocation surface. Capture fixtures use an absent local token and never open enrollment or revocation.
- `ui/LanguagePicker.kt`, `ui/PrivacyPolicy.kt`, `ui/BankingApp.kt:Page`, demo More/security/help screens, and `ui/People.kt:ProfileScreen`. Confirmed the demo still has `nav-more` and a local fictional profile editor; these are not current live Settings controls.
- `ui/LiveAccountTools.kt`, `LiveTransactionRow`, `LiveMessageCard`, `network/SubmissionGuard.kt`, `MobileBankClient.faqs`, `BankProtocol.API`, `SavedLogin` and `TokenStore` helper signatures.
- Linked `ui/layouts.md` account/history/reconcile rows and `accounts-and-history.md` reconciliation and logout flow rows. Their loaded-history gate, checked/idle confirmation, marker-only clearing, retained feedback and canceled logout behavior agree with inspected implementation. Settings/privacy/FAQ remain explicit behavior boundaries; no claim that they have full linked pilot layouts.

Tests/helpers inspected:

- Existing `ShowcaseSmsSettingsTest.deliveryPreferenceReturnsToSms` and `ShowcaseExtraTest.settingsProfileHelpAndLogout`.
- `LiveScreenTest.moneyReconciliationNeedsLoadedHistoryAndFreshCheckedConfirmation` and failed-history companion; existing active-token Settings cases and SMS-related mappings.
- `SmsPermissionFlowTest.launchAndSettingsNeverRequestBroadSmsPermission`.
- `SpanishTestTheme`, `openFixtureLogin`, `hideFixtureKeyboard`, and capture Accounts/History examples.
- Full `scripts/capture/video-scripts.json`, `ShowcaseScript.kt`, `ShowcasePacing.kt`, preparation instrumenter and capture event validation.

## Findings and concrete corrections

1. **First scene was an isolated settings composition.** It omitted actual toolbar navigation and the live token context. New scene signs in through a standalone fictional client quietly, then opens current toolbar Settings visibly. Asserts current language entry and inactive token status exist. Reads actual SMS guidance, switches assistance off/on, verifies persisted state, shows selected Ask/Email/SMS chips and restores SMS. Asserts local configuration caused no bank request.

2. **Second scene mixed the demo profile/security tour with the public Settings chapter.** The retained demo `nav-more` is real in demo mode, but cannot represent live Settings. Replaced it with current live Settings → privacy → back to accounts → toolbar Help → expanded fictional bank FAQ → logout confirmation → Continue here. This deliberately shows canceling logout, with assertions that accounts remain and login is absent. It does not claim logout completed. Completing logout would display signed-out login in a chapter expressly required to exclude login footage. No live profile-editing capability is implied.

3. **Third scene reused a broad regression test with a delayed history gate plus two reconciliation dialogs.** New focused scene begins with a synthetic existing money marker and uses the actual app banner, actual account history, actual reconciliation dialog and actual recorded-review feedback. Keeps the fictional movement title and reference readable together. Asserts acknowledgement is absent before loading history, confirmation is disabled while unchecked, checking alone retains the marker, explicit confirmation clears it, and only one history read occurred. The fixture never submits a transfer, constructs a result screen, or claims settlement/cancellation/reversal. Existing broader cancellation/reset/failure regression coverage remains untouched.

4. **Scene provenance and cleanup needed direct coverage.** Dedicated tests directly use `showcaseClick`, `showcaseTextInput`, `showcaseSwipe`, `showcaseGlobalAction`, and named `showcaseBeat` calls. Only initial login's scroll uses raw `performScrollTo`; parent preparation converts it under quiet setup. All visible list movement uses real bounded touch swipes. Targets must be fully visible, not viewport-edge slivers. SMS restoration occurs in the first test's own `finally`, before parent-generated `ShowcaseScript.finish`; no `@After` settings reset can race finish. The reconciliation cleanup resolves only the exact marker seeded by that test.

5. **Fake transport and platform state are self-contained.** Private nested bank/login/token classes avoid shared names. Standalone fictional signing configuration and device identity require no private integration assets. All routes match explicit HTTP method/path pairs; unknown requests are recorded and fail. Credentials, owner identity, account, history and FAQ are fictional. Request assertions prohibit financial/administrative writes and duplicate login. No biometrics or token writes are allowed.

6. **Resource matching must follow the rendered locale.** Capture selectors resolve existing Spanish resource labels through an explicit `es-DO` configuration matching `SpanishTestTheme`, even if emulator system language differs. No production resources, text, translation comments or call sites changed.

## Exact scenes and pacing

| Scenario / beat | Test method | Deliberate reading holds |
| --- | --- | --- |
| 1 / settings-01 | `ShowcaseSettingsChapterTest.deliveryPreferenceReturnsToSms` | Guidance 10s; disabled 6s; enabled 8s; Ask 6s; Email 6s; restored SMS/delivery guidance 8s |
| 2 / settings-02 | `ShowcaseSettingsChapterTest.privacyFaqAndLogoutConfirmation` | Settings 5s; privacy 10s plus 6s after scroll; FAQ answer 8s; logout consequences 8s; retained accounts 5s |
| 3 / settings-03 | `ShowcaseSettingsChapterTest.loadedHistoryAndExplicitReconciliation` | Existing uncertainty 10s; loaded movement 10s; unchecked reconciliation 10s; recorded review 8s |

Existing shared opening/ending and action pacing also apply. Reconciliation's existing global rules add 8s before/after each reconciliation control. These scenes contain one short journey each and preserve readability rather than combining multiple bank operations. Approximate base times before variable swipe counts are about 90s / 113s / 102s, excluding quiet setup; each swipe adds roughly 5s with shared pacing. These are static estimates, not runtime evidence. Parent must verify each complete test plus quiet setup stays within the native recorder budget, inspect all pixels/holds and trim setup using actual lifecycle events.

The overview's existing `settings-enabled` hold cue remains unchanged, with an 8s hold, preserving its 7s excerpt anchor.

## Old → new mapping and parent handoff

- Scenario 1: `ShowcaseSmsSettingsTest.deliveryPreferenceReturnsToSms` → `ShowcaseSettingsChapterTest.deliveryPreferenceReturnsToSms`. Same core configuration coverage, now through current live toolbar and explicit state assertions.
- Scenario 2: `ShowcaseExtraTest.settingsProfileHelpAndLogout` → `ShowcaseSettingsChapterTest.privacyFaqAndLogoutConfirmation`. **Substantive caption replacement:** demo profile/security/help/completed demo logout → live privacy/FAQ/canceled logout. Caption must name privacy, help and logout choice; remove profile-editing and successful-logout implications in all localized website captions. Title is now “Privacy, help and logout choice”.
- Scenario 3: `LiveScreenTest.moneyReconciliationNeedsLoadedHistoryAndFreshCheckedConfirmation` → `ShowcaseSettingsChapterTest.loadedHistoryAndExplicitReconciliation`. Same user-facing uncertainty/check/acknowledge coverage, one confirmation journey instead of regression repetition.

No shared Kotlin helper or app fix is required by this revision. Parent must merge the owned JSON fragment into shared storyboard, retain auto-lifecycle instrumentation and quiet-setup processing, compile/rehearse this new class, run the five independent review/fix cycles, and produce/verify final recordings and caption changes. Shared files were not edited here.

## Checks performed and limits

Passed:

- `python3 scripts/check-feature-specs.py`: all 12 feature references verified; pilot/unmigrated boundaries reported; no structural errors. This establishes declarations, not semantic completeness or executed Android coverage.
- `python3 scripts/check-translations.py`: 1,090 entries validated across seven languages.
- In-memory invocation of existing `instrument_fixture` using the three new scene methods: all methods found; three test-body entry/finish wrappers generated successfully. No disposable checkout generated.
- JSON schema shape, stable three-scene/three-beat count and beat order, all bindings to concrete new tests, all `R.string` references against existing Spanish XML catalogs, no demo `nav-more` reference in the new class.
- `git diff --check -- scripts/capture/ShowcaseSettingsChapterTest.kt` returned success; because the owned Kotlin file is newly untracked, this alone does not validate its content. Source was additionally read and passed through capture preparation in memory.

Not performed: Gradle/Kotlin compilation, Android resource build, JVM or instrumentation execution, native-speed timing, rendered screenshots or Markdown rendering, seven-language visual inspection, actual Android one-message approval, live-bank compatibility, emulator/owner-device actions, new video production, or the later independent reviews. Parent owns these requested stages. No claim of a passing recording or owner-account support is made.
