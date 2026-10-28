Token — independent review + fix cycle 1 of 5

Reviewed current revised fragment against production composables, service transitions and mapped assertions. One verified capture defect fixed; no additional user-visible behavior mismatch found in these three scenarios. No agents spawned.

Inspected:

- `AGENTS.md`; `README.md` current scope, native completion, website/public-distribution and integration boundaries; `feature-specs/README.md`; `feature-specs/ui/README.md`.
- Applied `.agents/skills/audit-ui-contracts/SKILL.md`. Read native-token Behavior, Invariants, Entry Points and Test Places; bank-authorization behavior, invariants, login/token boundary flow and mapped tests; UI glossary and accounts/login-challenge layout token boundaries. Native token remains an explicit unmigrated boundary, not a claimed modeled pilot journey.
- `NativeTokenScreen.kt`, `TokenContractContent.kt`, `TokenBscHelp.kt`, `SmsSettings.kt`, token navigation in `LiveBankScreen.kt`, `BankSmsCodeReader.kt`, SMS-consent provider, `LiveToken.kt` and its proof/confirmation/challenge replay logic.
- Mapped `NativeTokenScreenTest` cases for contract-end gating, activation completion, paused proof, keyboard SMS autofill and Settings revocation; `LiveScreenTest:activeTokenIsHiddenOnHomeAndOnlySettingsCanRevokeIt` and Settings return/cancellation; `LiveTokenTest` consent/proof, stopped-proof and uncertain-revocation assertions.
- Owned fragment and capture class, full global `scripts/capture/video-scripts.json`, shared pacing/lifecycle helpers, capture preparation transformation and neighboring capture examples.

Verified findings and fixes:

1. Wrong beat provenance during SMS contract reading. `ShowcaseTokenChapterTest.kt:216` previously hard-coded `token-01` into both shared contract holds, including calls from the third SMS scene. Fixed by requiring the owning beat prefix; activation passes `token-01`, SMS passes `token-03` at line 347. Contract and storage-consent holds remain 10 seconds. This corrects event attribution without changing visible UI or adding a scenario.
Pacing cross-check: global `native-token-check-proof` rule already provides an 8-second result hold and 6 seconds before checking. An initially suspected short result hold was rejected after inspecting that exact matching rule; no extra hold remains. Fragment direction now names the existing 8-second pending-reason/paused-result hold. Unmeasured duration estimates were replaced with a parent measurement requirement.

Exact scene bindings retained, all in `ShowcaseTokenChapterTest`:

- Scene 1 / token-01: `contractEndAndBankProofPrecedeActivatedCompletion` — hidden authentication; actual authenticated home setup entry; contract end and encrypted-storage agreement; intercepted identity-page launch; pending bank proof; simulated approval; actual production Activated/Done and quiet home.
- Scene 2 / token-02: `settingsStatusAndExplicitRevocationShowRevokedCompletion` — active fixture; toolbar Settings; status/Revoke; cancel confirmation without mutation; explicit revocation; actual production Revoked/Done; inactive Settings. Reviewed, no verified defect; method unchanged.
- Scene 3 / token-03: `enrollmentKeyboardSmsAutofillWaitsForExplicitVerifyAndProof` — hidden fake login then production contract; actual AutofillTree OTP callback; masked empty/filled field; explicit Verify; proof still required. Only contract cue attribution changed.

Chapter ID/schema, scene count/order/methods, SMS flags and token-01/token-02/token-03 beat IDs/order retained. Original revision mapping remains intact: old activation/code/unlink combined footage became activation and Settings revocation scenes; SMS is third. No further replacement or split in this review. All identities/accounts/URLs/seeds are fictional. Bank transport rejects unexpected routes. No generated-code viewer, extra storage checkbox, browser-as-approval claim, bank SMS typing, fake result UI or production behavior change introduced.

Validation performed:

- `python3 scripts/check-feature-specs.py` passed: 12 features, zero explicit mapped coverage gaps. This validates references only; it did not run Android/JVM tests.
- Parsed fragment, checked required shape, three scene bindings and stable beat order; passed.
- Ran existing capture `instrument_fixture` transformation in memory against all three methods; passed, with three enterTest/finish wrappers and expected contract beat cues. No disposable checkout generated.
- Checked owned Kotlin diff whitespace; passed. Capture helper is currently untracked relative to repository HEAD, so this diff check alone is not compile evidence.

Limitations / parent checks:

- No Gradle, emulator/device command, APK install, bank contact, commit, push or video recording. Kotlin compilation and Android runtime assertions are unverified here.
- Parent must compile and rehearse these exact methods, then record and measure each native-speed scene against ~175 seconds including global opening/ending, navigation and confirmation holds. Existing global token proof pacing remains unchanged. Confirm full contract/consent and result visibility in actual recording dimensions; no rendered pilot acceptance or screenshot audit claimed.
- Direct SMS scene deliberately demonstrates keyboard/service autofill, not an actual Android one-message consent dialog or its automatic activation continuation. Direct mounting uses production NativeTokenScreen and LiveTokenService with fake transport; it does not prove dialog-root autofill, encrypted-vault persistence, browser UI, identity capture, bank eligibility or live acceptance.

Shared-fix requests (not edited, outside ownership):

- When merging fragments, update global `smsPolicy.automaticSubmission` in `scripts/capture/video-scripts.json`: current “Only an approved one-message SMS-only login” omits current eligible SMS-only Token BSC activation/confirmation. Suggested exact replacement: “Only an approved one-message SMS-only login or eligible Token BSC activation/confirmation; keyboard autofill, combined questions, revocation and operations retain explicit Verify.” Evidence: `NativeTokenScreen.kt` onConsentFill and `feature-specs/native-token.md` activation delivery behavior. Current third scene still correctly requires explicit Verify because it injects the keyboard autofill callback.
- Merge revised token fragment into shared policy/docs before capture preparation; shared token entry currently still references obsolete methods and visible-code directions. Parent already owns this merge.
