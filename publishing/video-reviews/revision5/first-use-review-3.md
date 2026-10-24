# First-use — independent review cycle 3 of 5

Result: **0 new verified findings.** Reviewed all three current scenes against implementation, contracts and mapped tests. No scenario/test edits were warranted. Only this report was written; existing chapter revisions remain intact.

## Evidence inspected

- Repository `AGENTS.md`; `README.md` current scope, integration and separate `bsc-pages` website/media ownership boundaries; `feature-specs/README.md` and `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read session/login Behavior, Invariants, Entry Points and Test Places; traced the `login` flow's notice, app-terms, privacy, SMS-choice and signed-out transitions against their semantic layouts. Read language/privacy boundaries in `feature-specs/language-and-accessibility.md` and relevant glossary links.
- Current owned `chapters/first-use.json`, full shared `scripts/capture/video-scripts.json`, global SMS rules, timing rules and scenario-3 `language-es` overview anchor.
- Actual composables/state: `MainActivity.kt`, `ui/FirstUseNotice.kt`, `ui/PrivacyPolicy.kt`, `ui/SmsSettings.kt`, `ui/LanguagePicker.kt`, `ui/BankingApp.kt:Page`, signed-out/client/token initialization in `ui/LiveBankScreen.kt`, and `i18n/AppLanguage.kt`. Read Spanish SMS guidance and current acceptance labels at their resource call sites; no strings changed.
- Mapped instrumentation source: `FirstUseNoticeTest` privacy, explicit acceptance, Back, persistent SMS decline, persisted consent/demo isolation and window lifecycle checks; `SmsPermissionFlowTest`; relevant `LanguageIntegrationTest` first-SMS-choice, large-text terms, language picker persistence/platform synchronization cases.
- Shared preparation/lifecycle/pacing source, read only: `prepare-showcase-capture.py`, `ShowcaseScript.kt`, `ShowcasePacing.kt`. Confirmed preparation supplies actual MainActivity with standalone fictional signing/device values, a transport rejecting every route, and an empty token store. No inherited real integration configuration is needed.

## Scene-by-scene semantic review

All scenes bind to existing concrete `@Test` methods in `ShowcaseFirstUseChapterTest`.

| Beat | Exact method | Result |
| --- | --- | --- |
| `first-use-01` | `privacyBeforeConsentLeavesBankingClosed` | Matches current UI. Agreement starts disabled/off and Continue disabled. Offline privacy opens without acceptance; actual Back returns to notice with both gates unchanged, SMS choice unset and credential entry absent. Opening-policy ten-second hold comes from the shared `privacy-open-notice` pacing rule. |
| `first-use-02` | `explicitTermsAcceptanceThenSeparateSmsChoice` | Matches current UI. Opening terms sets only the opened gate. Back leaves agreement unchecked and Continue disabled; explicit checkbox and Continue persist acceptance. `FirstUseNotice` has no end-of-document gate, so previewing the opening and using Back truthfully matches this local app-consent scene. Bank-contract end-reading requirements are outside this journey. Separate persisted SMS choice exposes manual fallback before explicit enable; scene ends at signed-out welcome without opening credentials or requesting biometrics. |
| `first-use-03` | `languageChoiceOnNoticeDoesNotAcceptTerms` | Matches current scrollable dialog. Starts English, exposes Follow system and each of seven supported language rows with visible assertions/holds, then selects Spanish through `language-es`. Spanish notice/setting and unchanged consent gates are asserted. No obsolete demo or nav-more entry. |

Checked alternate meanings relevant to these scenes: opening privacy does not open terms; opening terms does not accept; language selection does not grant banking access; local SMS enable is distinct from Android's approval of an individual incoming message. No SMS is typed, no bank outcome or token code is fabricated, and no login or biometric prompt is demonstrated. Other alternate journeys retain existing test/contract boundaries; these three clips do not claim exhaustive onboarding coverage.

Shared lifecycle transforms existing raw `performScrollTo` calls into logged `showcaseScrollTo` calls. They therefore retain event provenance in the generated capture source. The dedicated language loop already calls that wrapper directly. Semantic scrolling is logged honestly, without claiming a physical swipe. Cleanup restores SMS delivery before finish and Activity closure; deliberately unchosen assistance remains allowed for first-use scenes.

## Verification

- `python3 scripts/check-feature-specs.py` passed: all 12 feature mappings validated, zero explicit declared coverage gaps. This is structural verification, not Android execution or proof of bank compatibility.
- Read-only Python checks passed: required fragment schema, chapter ID, three ordered beat IDs, all three actual `@Test` bindings, `quietSetup=false`, no SMS-autofill requirements, global manual-SMS prohibition and retained overview scenario-3 `tap:language-es` anchor.
- Ran current preparation's `instrument_fixture` in memory only. Confirmed one lifecycle rule, three `enterTest` calls, three finish-finally blocks, raw-scroll conversion and retained per-language visible-row holds. Checked standalone rejecting transport/fake signing anchors. This does not establish Kotlin compilation.
- Existing planned native-speed budgets remain approximately 45 / 105 / 70 seconds, below the 175-second target on paper. Shared ten-second policy/terms holds, separate ten-second SMS-choice hold and eight-second final welcome hold remain present. Actual recorder duration and screen visibility need parent rehearsal.

## Limits and handoff

No Gradle, emulator/device actions, APK installation, bank contact, recording, commits, pushes or sub-agents. No production, translation, shared helper/policy, website or other chapter files changed. No rendered Markdown, captured UI or screenshots reviewed; this was source/contract/assertion review, not acceptance of a new pilot.

Installed Codex resolves to `/home/dmitry.kropachev/.codex/packages/standalone/releases/dkropachev-0.163.0-x86_64-unknown-linux-musl/bin/codex`, consistent with the requested fork. No separate Codex or Claude process was launched.

Parent retains fragment merge, Kotlin compilation, explicit-emulator rehearsal, visibility/timing checks and all recording. Three-scene count/order, method bindings, beat IDs and existing replacement mapping remain unchanged this cycle.

**Shared-fix requests: none.**
