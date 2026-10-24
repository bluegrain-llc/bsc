# QR initial revision

Status: all three QR recording scenarios revised before review cycles. Only owned JSON fragment, new capture-only Kotlin fixture and this report written. No agents spawned; no commit/push, bank contact, Gradle, installation, device/emulator action or recording performed. Parent owns five separate-agent review/fix cycles and final videos.

## Guidance and inspected evidence

- Read root AGENTS.md, README.md current scope, website ownership and integration boundaries, feature-specs/README.md, feature-specs/ui/README.md, TRANSLATIONS.md and repository audit-ui-contracts skill.
- Startup hook timed out. Applied dk-config refresh; refresh succeeded and returned current index. Read applicable AGENTS/README summaries and source guidance. No stale-index fallback needed. dk-config lifecycle completed; other concurrent invocations defer updates.
- Read full scripts/capture/video-scripts.json and owned qr.json, current ShowcaseScript/ShowcasePacing, capture preparation transform and neighboring chapter fixture patterns.
- Read recipient-qr Behavior/Invariants/Entry Points/Test Places, beneficiaries Behavior/Invariants and mapped tests. Inspected full RecipientCodes.kt share/scan composables, PaymentRecipientCode.kt codec/request invariants, relevant LiveBeneficiariesScreen.kt state and draft, LiveBeneficiaries.kt catalogue paths and LiveBankScreen.kt actual scan/share/beneficiary handoff.
- Inspected RecipientShareScreenTest.kt and RecipientScanScreenTest.kt, PaymentRecipientCodeTest.kt, SpanishTestTheme and keyboard helper signatures. Inspected Page/DetailLine layout and bankDisplayLabel formatting.
- QR stays an explicit unmigrated boundary of the UI pilot. No new pilot/linked contract introduced; no contract or production behavior changed. Semantic audit used current composables, callbacks and assertions, not diagrams as proof of full coverage.

## Concrete findings and corrections

1. Old save scenario reused a regression test that canceled an account-details export, then created a request and changed back to account mode while its save destination was pending. Valid snapshot regression coverage, but confusing recording: visible form could differ from saved request. New capture cancels and retries the same valid request, verifies the actual written PNG, holds native saved feedback, then separately returns to account mode and decodes its QR to prove request fields are absent. Existing production snapshot regression test remains untouched.
2. Old scanner test asserted only service/selected callback amount and ended on the same review screen; no actual beneficiary draft appeared. New scenario reads account/holder, purpose, exact USD amount and retained USD currency before explicit continuation, then renders the real prefilled beneficiary draft. Validate remains untapped; Save/transfer amount absent. Strict fake transport permits only login plus three catalogue reads, failing any validation, registration or money route. No catalogue reads before explicit Continue.
3. Old print test returned immediately after Android printspooler appeared. New capture holds native print UI eight seconds, returns through logged system Back, and holds restored enabled controls.
4. All actions use current segmented Share/Save/Print controls and current mode chips. Visible navigation uses physical showcaseSwipe, input/click wrappers provide event provenance. No fake bank result screen, unsupported camera claim, SMS input, extra confirmation dialog or production alteration.
5. File destination and decoded scanner payload remain explicit synthetic callbacks with fixture-callback provenance. Save still generates/writes the production PNG; print uses actual production PrintHelper and Android print UI. Callbacks must be identified as simulated in final presentation.

## Exact scene bindings and mapping

All scenes use class `ShowcaseQrChapterTest` in `scripts/capture/ShowcaseQrChapterTest.kt`, requiresSmsAutofill=false. Three scenes, beat IDs, titles and order preserved:

| Beat | Previous binding | New method |
| --- | --- | --- |
| qr-01 Create and save | RecipientShareScreenTest.savePreservesSelectedRequestAndCancelAllowsRetry | createRequestAndSaveAfterCanceledDestination |
| qr-02 Scanner review | RecipientScanScreenTest.paymentRequestShowsAmountAndPurposeBeforeExplicitRecipientReview | scannedPaymentNeedsExplicitContinuationToBeneficiaryDraft |
| qr-03 Print | RecipientShareScreenTest.printOpensAndroidPrintPreview | accountQrOpensNativePrintPreviewThenReturns |

Entry and quietSetup retained. Goal now names creating a clear request and reviewing scanned details. qr-01 uses fictional DOP account 0000123456, Servicio ficticio, 123.45 (12345 hundredths). qr-02 uses same fictional number with USD to make retained scan currency explicit. Fake credentials/configuration/device identity are local constants; no private integration assets needed. Helper classes/types are private nested QrCapturePicker/QrCaptureBank.

Read/review/result holds are eight seconds; ordinary navigation/return holds 3.5 seconds. Global scene opening/ending and existing review rules remain applicable. Estimated scenes: roughly 150 / under 100 / under 50 seconds; these are estimates, not recorded durations. Parent rehearsal must verify 175-second native-speed budget, especially physical swipes in qr-01.

## Checks performed

- `python3 scripts/check-feature-specs.py`: passed, 12 features, 0 explicit coverage gaps; this validates declarations, not Android behavior.
- `python3 scripts/check-translations.py`: passed, 1090 entries across seven languages. No resources/call sites changed.
- Owned JSON schema keys, scene/beat count/order, quiet setup, SMS flags and exact @Test bindings: passed read-only assertions.
- In-memory `instrument_fixture` using current shared preparation module: all three tests receive enterTest/finish and one lifecycle rule; Kotlin literal/brace scan passed. No generated checkout created.
- Whitespace check passed. Kotlin API signatures copied from current production tests/helper patterns and checked statically. No Kotlin compilation or instrumentation execution claimed.

## Parent handoff / shared work requests

- Merge owned fragment into shared video-scripts.json; keep three existing QR caption/scenario positions. No shared helper code fix identified.
- Preserve overview QR scenario-1 `hold` cue `review`; new fixture emits that exact cue for eight seconds.
- Ensure final captions/direction label scanner and document-result callbacks simulated; no Android camera or real document-picker dialog is shown. Saved test PNG is disposable cache output, removed after assertions; public user-selected saves are persistent, but no persistent DocumentsProvider destination is tested here.
- Compile and rehearse all three methods in explicit fake-data capture environment. Real print scene requires functional Android printspooler. Package detection and eight-second hold do not assert printer choice or completed physical printing. Inspect full-page print image in review.
- Verify physical swipe visibility and final saved-message placement in rehearsal. Preview/full PNG is decoded by ZXing and exact request/currency checked; image height checks readable-details area exists, not OCR accuracy.
- This capture intentionally stops before bank validation, saving a beneficiary, payment authorization, third-party sharing or camera capture. Existing app tests retain wider malformed-input, pending-save snapshot, cancellation/retry and sharing coverage; no broader claim follows from these scenes.
