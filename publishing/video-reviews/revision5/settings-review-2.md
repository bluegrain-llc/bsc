# Settings — independent review and fix cycle 2 of 5

Result: **0 verified findings.** Reviewed all three current scenes and beats. No scenario or capture-test changes were justified; both owned implementation files remain unchanged in this cycle.

## Scope and evidence

Read repository `AGENTS.md`, `README.md` current scope, coding/security guidance and website handoff boundaries; `feature-specs/README.md`; `feature-specs/ui/README.md`; and `.agents/skills/audit-ui-contracts/SKILL.md`. Applied the audit skill to current implementation and declared tests rather than treating diagrams or test mappings as execution evidence.

Reviewed the current settings fragment, full `scripts/capture/video-scripts.json` including global SMS/pacing policy and overview anchor, and all of `scripts/capture/ShowcaseSettingsChapterTest.kt`.

Compared against:

- `app/src/main/java/com/santacruz/modern/ui/SmsSettings.kt`: assistance persistence, enabling assistance restoring SMS, Ask/SMS/Email chips, eligibility guidance and privacy entry.
- `app/src/main/java/com/santacruz/modern/ui/LiveBankScreen.kt`: toolbar Settings/FAQ/Logout, Settings return, privacy/FAQ Back context, logout cancellation, account/history rendering, loaded-history reconciliation gate, unchecked confirmation gate and passive review-recorded feedback.
- `ui/PrivacyPolicy.kt`, `ui/BankingApp.kt:Page`, `ui/LanguagePicker.kt`, `ui/TokenBscHelp.kt`: actual content order, scroll containers, privacy Back handler and inactive Token BSC surface.
- `network/MobileBankClient.kt` and `network/SubmissionGuard.kt`: fake response shapes, history account query, token-owner access, session timeout units and marker resolution semantics.
- Behavior/Invariants and test mappings in `feature-specs/accounts-and-history.md`, `feature-specs/session-and-login.md`, `feature-specs/language-and-accessibility.md` and affected authorization guidance. Inspected linked history/reconciliation/logout layout and accounts flow rows.
- `app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt`, especially `moneyReconciliationNeedsLoadedHistoryAndFreshCheckedConfirmation`, `failedHistoryReadCannotEnableMoneyReconciliation`, Settings/token entries and fake transport conventions; `SpanishTestTheme.kt` login/keyboard helper signatures.
- Shared `ShowcaseScript.kt`, `ShowcasePacing.kt`, `prepare-showcase-capture.py` and recorder result validation: quiet setup, direct interaction wrappers, lifecycle wrapping, SMS restoration, action holds and required capture provenance.

## Scene conclusions

| Stable beat | Exact scene | Verified agreement |
| --- | --- | --- |
| `settings-01` | `ShowcaseSettingsChapterTest#deliveryPreferenceReturnsToSms` | Opens authenticated toolbar Settings; reads actual assistance guidance; toggles off/on; chooses Ask and Email; restores SMS; checks local preferences and unchanged bank-request list. `finally` restores assistance and SMS before parent-generated `ShowcaseScript.finish()`. Does not claim an Android approval dialog or type an SMS code. Existing `settings-enabled` overview anchor remains present. |
| `settings-02` | `ShowcaseSettingsChapterTest#privacyFaqAndLogoutConfirmation` | Uses current banking Settings and offline privacy, then one explicit fake FAQ read and expanded answer. Opens real logout confirmation and chooses Continue here; retained accounts and absent login entry support the canceled-logout claim. No profile editor or completed logout is claimed. |
| `settings-03` | `ShowcaseSettingsChapterTest#loadedHistoryAndExplicitReconciliation` | Seeds only a synthetic outstanding marker before quiet login; checks reconciliation absent on account home; reads source-account history and fictional reference; requires an unchecked checkbox and disabled Confirm before explicit acknowledgment. Checks marker removal, one history request and no financial write. Feedback describes review registration, not settlement or replay. Cleanup resolves only this scene's marker. |

All three scenes use standalone fake client configuration and fictional credentials/accounts/documents. Unexpected routes fail and are retained for assertion. Read-only card catalogue POST is explicitly distinguished from a financial write. No real integration or signing configuration is needed.

Three-scene order, `settings-01` through `settings-03`, required JSON fields and existing method bindings remain stable. Previous cycle's documented replacement of offline demo profile/security footage with current live privacy/help/canceled-logout footage remains accurate; this cycle adds no caption remapping.

## Checks performed

- `python3 scripts/check-feature-specs.py`: passed; all 12 feature references validated. This is structural validation, not Android execution or proof of complete semantic coverage.
- Read-only Python validation of fragment schema, stable scene/beat count and order, required fields, scene class/flags and shared policy assumptions: passed.
- Called parent preparation's `instrument_fixture` in memory with the three current scene methods: passed; all methods found, exactly three lifecycle entries and three generated finish blocks. No disposable checkout or generated source files were written.

## Shared preparation requests and limits

No new shared-code fix requested. Parent must perform the already-planned fragment merge: the shared manifest still references older Settings fixtures and wording, while the owned fragment correctly binds the current dedicated class. Preserve its three method names and the `settings-enabled` anchor when merging.

Compilation, emulator rehearsal, real swipe/readability assessment, visual playback and native-speed recording budget remain unverified here. Reconciliation inherits 8-second before/after action holds from the global rules in addition to its explicit reading holds; parent should assess total elapsed recorder time from actual events before accepting footage. No duration failure is asserted without runtime evidence.

No Gradle, emulator, device, APK installation, bank contact, agent spawning, commit or push performed. No production app, translations, website, contracts or shared capture files changed. Videos remain parent-owned work.
