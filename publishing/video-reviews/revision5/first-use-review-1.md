# First-use — independent review cycle 1 of 5

Result: **0 verified findings.** No changes required to the current chapter fragment or capture test. This review retained all three scenarios, their original order and beat IDs. Only this report was written.

## Scope and evidence inspected

- Repository `AGENTS.md`, `README.md` current scope, website ownership and build/integration boundaries; `feature-specs/README.md` and `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Compared session/login Behavior, Invariants, Entry Points and mapped Test Places, `login` flow, and `notice`, `app-terms`, `sms-choice` and signed-out layouts. Language/privacy remain explicitly unmigrated boundaries rather than inferred pilot coverage.
- Read `feature-specs/language-and-accessibility.md`, including language persistence, first-use entry and consent invariants.
- Current fragment: `/extra/dkropachev/bsc-video-revision5-work/chapters/first-use.json`; current owned capture class: `scripts/capture/ShowcaseFirstUseChapterTest.kt`.
- Full `scripts/capture/video-scripts.json` parsed, including all global SMS restrictions and 14 pacing rules; inspected shared `ShowcaseScript.kt`, `ShowcasePacing.kt`, preparation and recorder code as read-only evidence.
- Actual composables/state: `MainActivity.kt`, `ui/FirstUseNotice.kt`, `ui/PrivacyPolicy.kt`, `ui/LanguagePicker.kt`, `ui/SmsSettings.kt`, `ui/BankingApp.kt:Page`, relevant signed-out entry/client setup in `ui/LiveBankScreen.kt`, and `i18n/AppLanguage.kt`. Checked standalone client constructor/configuration signatures in network sources.
- Mapped tests: `FirstUseNoticeTest` consent, privacy, Back, persisted acceptance/demo bypass and SMS decline cases; relevant `LanguageIntegrationTest` first-use/terms, language picker/platform synchronization and SMS-choice coverage. Existing tests were inspected, not executed or modified.

## Scene-by-scene review

| Beat | Exact capture method in `ShowcaseFirstUseChapterTest` | Verified agreement |
| --- | --- | --- |
| `first-use-01` — Privacy before consent | `privacyBeforeConsentLeavesBankingClosed` | Actual notice starts with disabled unchecked agreement and disabled Continue. Offline privacy opens through `privacy-open-notice`; actual top Back returns without opening app terms, accepting them, choosing SMS assistance or entering banking. Assertions check acceptance, independent SMS choice and absent credential/login entry. |
| `first-use-02` — Terms are a separate choice | `explicitTermsAcceptanceThenSeparateSmsChoice` | Actual app terms set the opened gate immediately. Top Back leaves agreement unchecked, enables its checkbox and keeps Continue disabled. Explicit agreement plus Continue persists current terms before the separate SMS choice. The manual alternative is present; Enable persists assistance and SMS preference, then configured signed-out welcome appears without opening the credential dialog. This local choice is not an Android message-sharing dialog. |
| `first-use-03` — Language selection | `languageChoiceOnNoticeDoesNotAcceptTerms` | Uses the actual pre-consent `LanguageSetting`, starting English before paced capture. English is selected; all seven supported language rows exist. Spanish selection updates platform locale, the notice and selected-language label. Consent remains unchecked/disabled and SMS remains unchosen. No obsolete demo, nav-more or Settings entry. |

No replacement/addition needed this cycle. The current fragment already documents the prior old-to-new mapping: scenario 3 replaces obsolete demo navigation with first-use language selection; scenario 2 includes the current separate first-use SMS choice. Counts and order remain 3/3, preserving caption anchors.

## Consent, transport and capture checks

- App notice requires opening terms plus explicit agreement; it has no end-of-document gate. The scene accurately previews the opening and does not claim complete reading or acceptance of a bank contract. Bank enrollment/operation consent has different gates and is outside this chapter.
- Privacy viewing and language selection do not create bank authority. No credentials, balances, account IDs, bank responses or financial outcomes are fabricated here.
- Existing disposable preparation explicitly injects `showcaseFirstUseClient` into actual MainActivity. Its fictional signing/device configuration is self-contained and its transport rejects every request. No inherited real integration configuration is needed. No preparation changes requested.
- Dedicated scenes use `.showcaseClick()` and `showcaseBeat`. Ordinary navigation gets shared 3.5-second pacing; privacy and terms opening get shared 10-second consent holds. Agreement gets shared 6 seconds before / 5 seconds after. The SMS choice receives an explicit 10-second hold plus the shared 8-second pre-enable pause. Signed-out ending receives an explicit 8-second hold.
- Static hold/click totals are approximately 44 / 95 / 35 seconds, excluding setup, assertions, screenshots and scroll work. Existing fragment estimates of about 45 / 105 / 40 seconds remain reasonable planning estimates and below the 175-second recorder budget. Parent must measure actual native-speed durations.
- SMS preference is restored before the owned teardown calls `ShowcaseScript.finish()` while Activity remains open. Shared lifecycle finish remains idempotent. First-use intentionally leaves assistance unchosen in scenarios 1/3; shared policy exempts this chapter from enabled-assistance teardown checks.

## Checks performed

- `python3 scripts/check-feature-specs.py` — **passed**, 12 features, 0 explicit declared coverage gaps. This establishes structural references/declared mappings only; it does not establish semantic exhaustiveness or passing Android tests.
- Read-only Python check — **passed**: valid JSON, required chapter/scene/beat keys, unchanged `first-use` ID, `quietSetup=false`, three ordered scene/beat pairs, original beat IDs, actual `@Test fun` bindings, global prohibition on manual bank SMS typing and autofill-as-submission.

## Limitations and handoff

No Gradle, compilation, emulator, device, APK installation, bank contact, recording, commit, push or sub-agent was run. No rendered Markdown/UI or new screenshots were inspected; this is source/contract/test-assertion agreement review. Language rows are asserted to exist, not all to fit simultaneously on every screen size. Rehearsal must confirm visibility, screenshot quality, lifecycle ordering and real timings at the selected capture configuration. No owner-account or actual Android one-message-consent claim is made.

**Shared-fix requests: none.** Parent should merge the unchanged fragment, retain the existing standalone MainActivity fake-client injection, then compile/rehearse/record all three methods.
