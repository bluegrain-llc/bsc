# First-use initial revision

Revised the complete chapter before review cycles. Only the owned chapter fragment, the new capture-only Kotlin class and this report were written. No shared storyboard, production app, existing app tests, translations or website files changed. No agents spawned, Gradle run, emulator/device used, APK installed, commit/push made or bank contacted.

## Inspected evidence

- `AGENTS.md`; `README.md` current scope, first-use/login behavior and separate website/media ownership; `feature-specs/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read `feature-specs/ui/README.md`, the `notice`, `app-terms`, `sms-choice` layout tables and session/login flow transitions. Cross-checked `session-and-login.md` Behavior/Invariants and mapped first-use tests; `language-and-accessibility.md` Behavior/Invariants and mapped locale/privacy/SMS tests.
- Actual `MainActivity.kt`, `FirstUseNotice.kt`, `PrivacyPolicy.kt`, `LanguagePicker.kt`, `SmsSettings.kt`, `AppLanguage.kt`, `Page` implementation in `BankingApp.kt`, signed-out client setup in `LiveBankScreen.kt`.
- Existing `FirstUseNoticeTest.kt`; applicable `LanguageIntegrationTest.kt` locale picker/persistence, first-SMS-choice and privacy guidance methods. Their declarations/assertions are evidence of intended coverage, not claims that instrumentation was executed here.
- Owned initial fragment, full global storyboard schema/policy/rules, existing capture helper examples, `ShowcaseScript.kt`, `ShowcasePacing.kt`, `prepare-showcase-capture.py`.

## Findings and changes

1. Old language scene entered `DemoActivity` and used obsolete `nav-more`. Current language choice exists directly on the independent-app notice. Replaced scene 3 with that real first-use entry, initially English, selecting Spanish. This makes the existing `language-es` overview anchor meaningful and preserves the localized caption's language-choice purpose. No demo welcome/login appears.
2. Original first-use scene bindings delegated pacing/assertions to existing tests. Added `ShowcaseFirstUseChapterTest` using the actual `MainActivity` and explicit capture wrappers/reading holds. Every visible tap uses `showcaseClick`; no manually typed SMS or artificial result screen exists.
3. Privacy scene now asserts both initial gates, shows the actual offline policy, returns without acceptance, and asserts banking remains closed. Holds: independent notice 8 seconds, policy opening 10 seconds through global pacing, returned disabled Continue 8 seconds.
4. Terms scene now follows the actual separate SMS choice after explicit Continue. It shows Enable and manual alternative, holds that choice 10 seconds, explicitly enables assistance, then holds the actual signed-out welcome 8 seconds without tapping login. No bank response or biometric callback is needed. This is local SMS preference selection, not a native Android one-message consent dialog.
5. App terms and bank enrollment contracts differ in actual code: `FirstUseNotice` enables agreement after opening app terms; it has no end-of-document gate. Scene 2 previews opening app terms, returns through actual top Back, shows Continue still disabled until agreement, and explicitly continues. It does not claim the whole document was read or that a bank contract was accepted. End-reading requirements on bank enrollment contracts remain outside this chapter.
6. Language scene asserts all seven options exist, confirms Spanish override and visible Spanish notice, and verifies language choice has neither accepted terms nor chosen SMS assistance. Terms/SMS stores are reset per scene; SMS delivery preference is explicitly restored before teardown's `ShowcaseScript.finish()` and before Activity closure.

## Exact scene bindings and caption mapping

| Position / beat | Previous scene | New scene | Mapping |
| --- | --- | --- | --- |
| 1 / `first-use-01` | `FirstUseNoticeTest.privacyIsAvailableBeforeTermsAndNeverAcceptsThem` | `ShowcaseFirstUseChapterTest.privacyBeforeConsentLeavesBankingClosed` | Same privacy-before-consent purpose, stronger visible gate assertions. |
| 2 / `first-use-02` | `FirstUseNoticeTest.bankingStaysBlockedUntilTermsOpenedAndExplicitlyAcceptedThenAcceptancePersists` | `ShowcaseFirstUseChapterTest.explicitTermsAcceptanceThenSeparateSmsChoice` | Same explicit app acceptance; adds the current separate SMS choice and stops before login. Capture no longer replays Activity recreation to demonstrate persistence. |
| 3 / `first-use-03` | `ShowcaseExtraTest.languageSelection` | `ShowcaseFirstUseChapterTest.languageChoiceOnNoticeDoesNotAcceptTerms` | Replaces stale demo Settings route with actual pre-consent language control; retains Spanish-selection action and scenario number. |

Chapter ID, three-scene count/order, required schema keys, beat IDs and titles remain stable. All `requiresSmsAutofill` values remain false: these scenes receive no incoming SMS. `quietSetup` remains false because the first-use notice itself is the subject. Entry text now explicitly limits scene 2 to signed-out welcome; username/password dialog never opens.

## Verification and limits

- `python3 scripts/check-feature-specs.py`: passed, 12 features, no declared reference errors; no tests or bank requests executed by the checker.
- Python JSON/schema checks: passed required fields, stable scene/beat count and IDs, exact three `@Test` method bindings, wrapper usage, and absence of obsolete navigation/manual taps.
- Source-level timing estimate with current global wrapper rules: roughly 45 / 100 / 40 seconds plus UI synchronization; all below the 175-second native recorder budget. These are estimates, not measured recordings.
- Compilation, emulator execution, visual legibility, actual event provenance and measured runtime remain for parent preparation/rehearsal/recording. No rendered Android screen was inspected in this revision. No live account compatibility or complete legal-document reading is claimed.
- This is initial revision only. Five separate review/fix cycles and regenerated videos remain parent-coordinated work; none claimed complete here.

## Shared preparation dependency / requests

No new shared fix required. Existing `prepare-showcase-capture.py` already replaces `MainActivity`'s live client factory with standalone `showcaseFirstUseClient`, constructed with fictional signing/device values and a transport rejecting every request. Preserve that replacement when preparing these scenes. Scene 2 asserts the configured signed-out `live-login-entry`; a preparation that omits the replacement will correctly fail instead of accepting the unconfigured APK's setup screen. No inherited real integration/signing configuration is needed.

Parent lifecycle injection recognizes the exact `class ShowcaseFirstUseChapterTest {` declaration. The owned teardown explicitly restores SMS preference, calls idempotent `ShowcaseScript.finish()` while the Activity remains visible, then closes it. Parent's generated finish call may run before or after this teardown without losing the final frame.
