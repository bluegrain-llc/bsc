# First-use — independent review cycle 2 of 5

Result: **1 verified scenario/evidence gap, fixed.** No production UI defect found. Three scenarios, their order, method bindings and beat IDs remain unchanged.

## Inspected evidence

- Repository `AGENTS.md`, `README.md` current scope, build/integration and separate website ownership boundaries; `feature-specs/README.md` and `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Compared session/login Behavior, Invariants, Entry Points and Test Places, `login` flow, and notice/app-terms/SMS-choice/signed-out layout rows. Reviewed language/privacy behavior boundaries in `feature-specs/language-and-accessibility.md`.
- Owned chapter fragment and capture class; full shared `scripts/capture/video-scripts.json`, including global SMS restrictions, pacing rules and scenario-3 `language-es` overview anchor.
- Actual implementation: `MainActivity.kt`, `ui/FirstUseNotice.kt`, `ui/PrivacyPolicy.kt`, `ui/LanguagePicker.kt`, `ui/SmsSettings.kt`, `ui/BankingApp.kt:Page`, relevant signed-out/client setup in `ui/LiveBankScreen.kt`, and `i18n/AppLanguage.kt`.
- Mapped instrumentation evidence: `FirstUseNoticeTest` privacy, explicit acceptance, Back, SMS decline, persisted consent and demo-bypass cases; `LanguageIntegrationTest` first-SMS-choice/read-only presentation, `pickerUpdatesPlatformAndSurvivesActivityRelaunch`, and `screensAndTermsRenderInAllLanguagesAtLargeFontSizes`. Tests were inspected, not executed.
- Shared capture preparation, lifecycle and pacing helpers read only. Current preparation already transforms raw `performScrollTo` calls into logged `showcaseScrollTo` calls; raw calls therefore were not a separate provenance finding.

## Finding and fix

**FU-R2-01 — Language beat promised all seven options, but capture did not establish that each appeared.** Before this cycle, `first-use-03` instructed holding all seven language options for six seconds. `languageChoiceOnNoticeDoesNotAcceptTerms` only called `assertExists()` for each row, then held the initial viewport and selected Spanish. Actual `LanguageDialog` in `ui/LanguagePicker.kt` uses a scrollable column containing Follow system plus seven language rows. Existence checks do not establish that lower rows are visible, and the previous sequence never exposed them deliberately. This is a source-proven visibility/evidence gap, not a claim that clipping was observed on an emulator.

Fixed `scripts/capture/ShowcaseFirstUseChapterTest.kt:122`: expose and assert Follow system, hold the opening list six seconds, then scroll every supported language row into view, assert it displayed, and hold each for 3.5 seconds. Return to Spanish and retain the existing selection tap and translated-notice assertions. Uses current shared `showcaseScrollTo` directly, which logs semantic navigation honestly without claiming a physical swipe.

Updated the owned fragment's `first-use-03` direction to describe this sequential list review rather than simultaneous visibility. Updated its estimated scenario-3 budget to about 70 seconds; actual rehearsal must confirm duration. No scenario replacement/addition this cycle. Existing scenario-3 overview `tap: language-es` anchor remains valid.

## Exact scenes reviewed

All scenes bind to `ShowcaseFirstUseChapterTest`:

| Beat | Method | Review result |
| --- | --- | --- |
| `first-use-01` | `privacyBeforeConsentLeavesBankingClosed` | No further finding. Offline policy viewing returns with terms unaccepted, SMS choice unset and banking closed. Initial and returned Continue/checkbox gates match current composable. |
| `first-use-02` | `explicitTermsAcceptanceThenSeparateSmsChoice` | No further finding. Opening local app terms enables agreement without accepting; explicit checked agreement and Continue persist acceptance. Separate SMS choice includes manual alternative; enabling ends at signed-out welcome without opening credential entry. Local app terms have no end-of-document gate; bank-contract reading gates remain outside this scene. |
| `first-use-03` | `languageChoiceOnNoticeDoesNotAcceptTerms` | Fixed FU-R2-01. English start, seven explicit visible-row holds, final Spanish selection and unchanged unaccepted/disabled consent assertions. No demo or obsolete Settings entry. |

No bank SMS, autofill, generated token, biometric result, account data or bank outcome is fabricated by this chapter. SMS setup is a local preference choice, not Android's per-message approval dialog. Existing preparation injects standalone fictional signing/device configuration and a transport rejecting every route into actual MainActivity; retain that injection. SMS preference remains restored before finish/Activity teardown. Assistance stays intentionally unchosen in privacy/language scenes, consistent with first-use policy exemption.

## Verification

- `python3 scripts/check-feature-specs.py` — passed: 12 features, no explicit declared coverage gaps. Structural mapping result only; no Android execution claim.
- Read-only Python validation — passed: JSON schema keys, `first-use` ID, `quietSetup=false`, three ordered beat IDs, all three actual `@Test` method bindings, and shared prohibition on manual bank SMS typing.
- Ran current preparation's `instrument_fixture` in memory against the owned class — passed supported declaration/lexical transformation checks. Verified one lifecycle rule, three `enterTest` calls, three finish-finally blocks and retained visible-language/hold anchors. This is not Kotlin compilation.

## Limits and handoff

Only the owned fragment, capture class and this report were written. Shared files and other agents' work were not edited. No Gradle, emulator/device actions, APK installation, bank contact, recording, commit, push or sub-agent execution occurred. No rendered Markdown, captured UI or new screenshot inspected; this is source/contract/assertion review. Installed CLI resolved to `/home/dmitry.kropachev/.local/bin/codex`, reporting `codex-cli 0.163.0`; no separate Codex/Claude process was launched.

Parent must merge the fragment, compile and rehearse all three scenes, verify actual visible content and timing below the approximately 175-second per-scenario recorder budget, then record. Planned budgets remain approximately 45 / 105 / 70 seconds. Readable policy/terms opening holds remain ten seconds and signed-out result hold remains eight seconds.

**Shared-fix requests: none.**
