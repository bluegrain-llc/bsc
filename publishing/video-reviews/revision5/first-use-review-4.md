# First-use — independent review and fix cycle 4 of 5

Result: **0 verified findings.** Current chapter already agrees with the inspected Android implementation. No scenario or capture-test changes were needed. This review writes only this report; it does not modify another agent's files.

## Reviewed inputs and evidence

- Repository `AGENTS.md`, `README.md` Current scope, Native completion work, Website and public distribution, App language and Integration boundaries; `feature-specs/README.md` and `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Compared `session-and-login.md` Behavior, Invariants, `login` flow and declared tests with `ui/layouts.md` notice, app-terms and sms-choice layouts. Read `language-and-accessibility.md` Behavior, Invariants and mapped tests. Privacy/language remain explicit pilot boundaries; their implementation was inspected directly.
- Owned `chapters/first-use.json`, complete shared capture policy `scripts/capture/video-scripts.json`, `ShowcaseFirstUseChapterTest.kt`, and shared `ShowcasePacing.kt`, `ShowcaseScript.kt`, `prepare-showcase-capture.py`.
- Actual composables/state: `MainActivity.kt`, `ui/FirstUseNotice.kt`, `ui/PrivacyPolicy.kt`, `ui/SmsSettings.kt` (`FirstSmsAccess`, preference persistence), `ui/LanguagePicker.kt`, `i18n/AppLanguage.kt`, and `ui/BankingApp.kt` (`Page`). Also inspected live-screen client initialization and signed-out/login entry controls.
- Existing mapped evidence: full `FirstUseNoticeTest.kt`, plus `LanguageIntegrationTest.kt` methods `firstSmsChoiceAndReadOnlyCardsFitEveryLanguageAtNormalAndLargeText`, `pickerUpdatesPlatformAndSurvivesActivityRelaunch`, and `screensAndTermsRenderInAllLanguagesAtLargeFontSizes`. Read compiled-resource source for Spanish SMS guidance and notice labels. No resources or resource usages changed.

## Scene review

| Beat / scene | Verified agreement |
| --- | --- |
| `first-use-01` / `ShowcaseFirstUseChapterTest.privacyBeforeConsentLeavesBankingClosed` | Privacy opens offline from the notice. Returning does not set `termsOpened` or acceptance. Test checks initially disabled unchecked agreement, disabled Continue, unchanged terms/SMS-choice state and absence of banking/login entry. Privacy-opening wrapper provides the policy's 10-second consent hold; explicit notice and return holds remain readable. |
| `first-use-02` / `ShowcaseFirstUseChapterTest.explicitTermsAcceptanceThenSeparateSmsChoice` | `FirstUseNotice` enables agreement after opening terms; Continue still requires agreement. Top Back preserves the opened gate without acceptance. Continue persists terms, then `MainActivity` selects `FirstSmsAccess` independently. Test checks both SMS choices are available, explicitly enables assistance, asserts saved choice/enabled state and SMS preference, then stops at signed-out welcome without opening credentials. Current local app terms have no end-scroll gate; chapter correctly previews only their opening and does not claim bank-contract acceptance. |
| `first-use-03` / `ShowcaseFirstUseChapterTest.languageChoiceOnNoticeDoesNotAcceptTerms` | First-use exposes `language-setting` directly. Dialog uses Follow system plus all seven `AppLanguage.supported` rows. Test asserts English selection, exposes each language row with a 3.5-second hold, selects Spanish and asserts platform locale and translated notice/setting. Acceptance and banking remain closed. Existing scenario-3 `language-es` overview anchor survives. |

No obsolete demo More navigation, automatic biometric startup, SMS typing, token code display, fabricated bank outcome or simulated Android consent dialog occurs in these scenes. Enabling local SMS assistance is accurately distinguished from later Android one-message approval.

The capture preparer's standalone fictional `showcaseFirstUseClient` rejects every transport request and its empty token store rejects writes/clear. The first-use scenes need no private bank integration or signing configuration. Reviewed first-use navigation does not initiate a bank journey.

Raw `performScrollTo` calls in the owned source were checked against the actual preparation transform, not treated as missing capture events: `instrument_fixture` runs `instrument_interactions`, converting these to `showcaseScrollTo` before capture. Shared lifecycle finishes while the Activity remains visible, before `@After`; first-use cleanup retains SMS preference and its explicit finish is idempotent.

## Verification performed

- `python3 scripts/check-feature-specs.py`: **passed**, 12 features, no structural errors or explicit coverage gaps. This verifies declarations/references; it does not mean mapped tests ran.
- Read-only in-memory Python validation: **passed**. Parsed fragment and shared policy; checked required schema fields, three scenes/three stable beat IDs, boolean SMS flags, exact existing `@Test` method bindings and retained overview anchor. Applied the real `instrument_fixture` to the owned class and checked exactly three `enterTest` calls, three test-body finish blocks, one lifecycle rule, and no remaining direct click/scroll/text-input calls in transformed code.
- Reviewed fragment SHA-256: `a534eecd47b9fe60e9896d1c5d0e429fdc94dae9f830f5b3ed8dd0a651bcc80b`.
- Reviewed capture-test SHA-256: `b525f0f68190f498f9c6ec8e8af6ba22474f4a8d6bb26c3402c966856ee9c695`.

## Fixes, mapping and shared requests

- Findings/fixes: **0 / 0**. No artificial finding added to fill a quota.
- Scenario count/order, chapter ID, all beat IDs, scene bindings and user-focused coverage preserved. No additional old-to-new mapping required in this cycle.
- Shared-fix requests: **none**. Parent still merges this fragment into shared policy and runs preparation/recording as assigned.

## Limits

Static semantic/source review only. No Kotlin compilation, Gradle, Android instrumentation, emulator, device, APK install, bank access, commit, push or sub-agent use. Existing instrumentation assertions were inspected, not executed. No rendered UI, screenshots, video or Markdown rendering was produced in this cycle; no new pilot was accepted. Parent must verify runtime visibility, native-speed durations below approximately 175 seconds per scene, framing and readable holds during compilation/rehearsal/recording. Timing estimates in the fragment remain estimates. This review establishes no actual bank compatibility or owner-account behavior.
