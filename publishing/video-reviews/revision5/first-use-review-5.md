# First-use — independent review and fix cycle 5 of 5

Result: **0 verified findings; 0 fixes required.** Independently traced all three current scenes against Android source, linked contracts and mapped test assertions. No artificial finding or scenario change was introduced. Only this report was written.

## Evidence inspected

- Repository `AGENTS.md`, `README.md` current scope and Android/website publishing boundaries, `feature-specs/README.md`, and `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read session/login Behavior, Invariants, declared test mappings and the notice → app terms → SMS choice → signed-out transitions in its `login` flow. Compared the notice, app-terms and sms-choice semantic layouts. Read language/accessibility Behavior, Invariants, entry points and mapped tests. Privacy and language remain explicit boundaries rather than falsely claimed complete pilot coverage.
- Current owned `chapters/first-use.json`, `scripts/capture/ShowcaseFirstUseChapterTest.kt`, shared `scripts/capture/video-scripts.json` (SMS policy, timing/action rules, chapter scenarios and overview anchor), and capture preparation/lifecycle/pacing helpers.
- Actual implementation: `MainActivity.kt`, `ui/FirstUseNotice.kt`, `ui/PrivacyPolicy.kt`, `ui/SmsSettings.kt`, `ui/LanguagePicker.kt`, `i18n/AppLanguage.kt`, `ui/BankingApp.kt:Page`, and relevant `ui/LiveBankScreen.kt` client initialization and signed-out entry.
- Existing mapped instrumentation source: full `FirstUseNoticeTest.kt`, including privacy, Back, explicit terms acceptance, persistent manual SMS choice, consent persistence and demo isolation. Inspected `LanguageIntegrationTest.kt` methods `firstSmsChoiceAndReadOnlyCardsFitEveryLanguageAtNormalAndLargeText`, `pickerUpdatesPlatformAndSurvivesActivityRelaunch`, and `screensAndTermsRenderInAllLanguagesAtLargeFontSizes`. These tests were read, not executed.

## Exact scenes and review results

All scenes bind to concrete `@Test` methods in `ShowcaseFirstUseChapterTest`.

| Beat | Method | Source/assertion agreement |
| --- | --- | --- |
| `first-use-01` | `privacyBeforeConsentLeavesBankingClosed` | Agreement starts disabled/off and Continue disabled. Privacy is offline; opening it does not set the terms-opened gate. Back returns without accepting terms or choosing SMS assistance. The test checks both consent gates, stored state and absence of banking/credential entry. The `privacy-open-notice` wrapper rule supplies the ten-second policy-opening hold. |
| `first-use-02` | `explicitTermsAcceptanceThenSeparateSmsChoice` | Opening local app terms enables agreement but does not accept. Top Back leaves agreement unchecked and Continue disabled. Explicit checking plus Continue saves versioned terms before the separate SMS-choice screen. Both local SMS choices are exposed; explicit Enable persists assistance and SMS preference. The scene stops at signed-out welcome without opening credentials. Terms-opening hold is ten seconds, separate SMS-choice hold ten seconds, final welcome hold eight seconds. |
| `first-use-03` | `languageChoiceOnNoticeDoesNotAcceptTerms` | The notice directly exposes language selection. English is initially selected; Follow system and each of seven supported rows are deliberately brought into view and held. Selecting Spanish preserves unaccepted terms and closed banking, with Spanish notice/setting and platform locale assertions. Scenario 3 still emits the existing overview `tap: language-es` anchor. |

The local app-terms implementation requires opening and a checked agreement; it has no end-of-document gate. This chapter truthfully previews the opening and uses Back. It does not claim full reading or acceptance of a bank enrollment contract. Local SMS preference enable is correctly distinguished from Android approval of an individual incoming message. No bank SMS typing, token display, bank result fabrication, automatic biometric startup or obsolete demo/More navigation appears.

The standalone capture-preparation factory supplies fictional signing/device values, rejects every transport route and uses an empty token store. It does not inherit real integration configuration. Preserve that existing injection when preparing actual MainActivity. Shared preparation converts remaining raw `performScrollTo` calls into logged `showcaseScrollTo` calls; the language loop uses the wrapper directly. These are honest semantic-scroll events, not claims of physical swipes. Generated lifecycle finishes before fixture teardown while Activity remains visible; cleanup's explicit finish is idempotent and SMS delivery is restored before Activity closure. First-use deliberately permits assistance to remain unchosen in scenes 1 and 3.

## Verification performed

- `python3 scripts/check-feature-specs.py` passed: 12 features, no structural errors or explicit declared coverage gaps. This is reference/structure validation, not execution of mapped tests.
- Read-only Python checks passed: fragment schema, three ordered stable beat IDs, concrete method bindings, boolean SMS flags, manual-SMS prohibition and retained scenario-3 overview anchor.
- Applied the actual preparer's `instrument_fixture` in memory. Verified exactly one lifecycle rule, three `enterTest` calls, three test-body finish-finally blocks, no remaining direct click/scroll/text-input calls, retained language visibility holds and rejecting-transport injection. No output checkout was created. This is not Kotlin compilation.
- Reviewed fragment SHA-256: `a534eecd47b9fe60e9896d1c5d0e429fdc94dae9f830f5b3ed8dd0a651bcc80b`.
- Reviewed capture-test SHA-256: `b525f0f68190f498f9c6ec8e8af6ba22474f4a8d6bb26c3402c966856ee9c695`.
- Installed `codex` resolves through `/home/dmitry.kropachev/.local/bin/codex` to `/home/dmitry.kropachev/.codex/packages/standalone/releases/dkropachev-0.163.0-x86_64-unknown-linux-musl/bin/codex`, consistent with the requested fork. No alternate CLI or nested agent was launched.

## Limits and parent handoff

Scenario count/order, chapter ID, method bindings and beat IDs remain unchanged; no new old-to-new mapping is needed. Shared-fix requests: **none**.

Source/semantic review only. No Gradle, Kotlin compilation, instrumentation, emulator, device, APK installation, bank contact, video recording, commit, push or sub-agent use. No rendered Markdown, screenshots or captured UI were inspected; no new pilot was accepted. This establishes no live-bank or owner-account compatibility.

Parent owns fragment merge, compilation, explicit-emulator rehearsal and recording. Confirm runtime framing, all intended content, readable holds and measured native-speed duration below approximately 175 seconds per scenario. Existing fragment estimates of about 45 / 105 / 70 seconds remain estimates.
