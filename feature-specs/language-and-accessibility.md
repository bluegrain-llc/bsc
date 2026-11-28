# Language and Accessibility

## Summary

Provide seven offline interface languages with exact local formatting, stable
banking state and readable accessible screens, preserving bank/user meaning.

## Behavior

Spanish is source/fallback; English, German, French, Russian, Ukrainian and
Portuguese ship in the APK. Follow system picks the first supported language in
Android preferences and preserves regional formatting. Manual choices persist
through AppCompat and synchronize with Android 13+ app-language settings. Returning
to Follow system clears the override. Supported screens retain left-to-right layout.

Language changes update presentation while retaining Activity/session, navigation,
forms, selected periods, QR request inputs and pending bank challenges. They never
initiate login, delivery, reads or writes. App-owned messages retain resource keys
and arguments until display, biometric prompt, clipboard or sharing boundaries.
Exact monetary/date formatting changes with locale; ISO currencies, amount-input
rules, Spanish bank-request language, QR and CSV wire formats stay stable.

App-owned strings/plurals follow TRANSLATIONS.md, including adjacent mirrored
English context comments in all seven catalogues, numbered argument parity,
appropriate plural categories and full rendered-sentence review. Bank/user names,
descriptions, FAQ, contracts and unknown control labels preserve original wording.
HTML display conversion removes hidden styles/scripts/metadata and encoded markup
while preserving visible text, line breaks and literal angle brackets.

Token contracts offer explicit ML Kit/Google Translate translation into the selected
app language. Spanish original remains available; translations are labeled as
machine reading aids, not bank-approved contracts. Text stays on-device and in
memory. First use may download language models over Wi-Fi (about 30 MB per model),
retained for reuse. Leaving/canceling/language changes discard pending results.
Failure retains the original and permits explicit retry. Translation never accepts
a contract or repeats a bank request; attribution/service information stays available.

Language selection is in Settings, reached from the banking toolbar overflow.
The first-use notice retains its language choice before consent.

Use accessible labels, reachable controls, keyboard-safe forms and readable 150%
text layouts. Blocking bank work uses the shared loading modal. Read-only transfer/payment choice preparation instead shows inline progress and keeps Back and loaded fields responsive. Nested message rendering and picker search resolve text without repeated per-character reconstruction; search metadata uses the current display locale. Correctable form validation and account, history, FAQ, destination and balance
read failures use inline feedback with explicit retry; session
closure and uncertain operation outcomes remain prominent and announceable. Optional card
read presentation follows its separate quiet-read contract. Automated structural
or screenshot checks do not certify translation quality or legal meaning.

## Entry Points

- [TRANSLATIONS.md](../TRANSLATIONS.md)
- [AppLanguage.kt](../app/src/main/java/com/santacruz/modern/i18n/AppLanguage.kt)
- [UiText.kt](../app/src/main/java/com/santacruz/modern/i18n/UiText.kt)
- [BankHtml.kt](../app/src/main/java/com/santacruz/modern/i18n/BankHtml.kt)
- [LanguagePicker.kt](../app/src/main/java/com/santacruz/modern/ui/LanguagePicker.kt)
- [BankFeedback.kt](../app/src/main/java/com/santacruz/modern/ui/BankFeedback.kt)
- [TokenContractContent.kt](../app/src/main/java/com/santacruz/modern/ui/TokenContractContent.kt)
- [ContractTranslator.kt](../app/src/main/java/com/santacruz/modern/translation/ContractTranslator.kt)
- [Translation checker](../scripts/check-translations.py)

## Subfeatures

### Data and consent meaning

Preserve requested/pending/rejected/confirmed/unknown distinctions. Translation
does not change consent, terms version, retention, non-waivable rights or operation
consequences. Demo text mapping applies only to fictional presentation, not live
data or persisted/exported records.

### Large text and screen readers

Review actual screens at normal/150% text in all seven languages, including scroll,
wrapping, currency visibility, touch targets and TalkBack descriptions. Test fixture
coverage is a starting point, not proof of every screen's accessibility.

## Invariants

- Presentation changes preserve operation identity and never repeat banking effects.
- Display localization cannot alter exact amounts or protocol identifiers.
- Bank/user text is not silently rewritten or translated.
- Optional translation is distinct from accepting the original bank contract.

## Test Places

### domain-unit (exact money, local data and token algorithms)

#### Description

Money representation remains exact under localized display/input conventions.

#### Test cases

- Parsing and formatting avoid floating-point rounding: app/src/test/java/com/santacruz/modern/data/MoneyTest.kt:parsesDecimalSeparatorsWithoutLosingMinorUnits,formatsCurrencyAndLongWithoutFloatingPointRounding

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Locale behavior is presentation-owned. Fake banking request counts during locale
changes are asserted through instrumentation rather than a separate API contract.

#### Status

Not covered

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Verify locale fallback/support and lossless translation text partitioning.

#### Test cases

- System preferences preserve supported regions and unsupported languages fall back: app/src/test/java/com/santacruz/modern/i18n/AppLanguageTest.kt:systemPreferencesUseFirstSupportedLanguageAndPreserveRegion,unsupportedOrEmptyListsFallBackToSpanish,onlyTheDeclaredLanguagesAreSupported
- Nested joined labels render each leaf once per render rather than reconstructing it for every character: app/src/test/java/com/santacruz/modern/i18n/JoinedTextTest.kt:nestedTextRendersEachLeafOnceRatherThanOncePerCharacter
- Long contract partitioning loses no text or Unicode: app/src/test/java/com/santacruz/modern/translation/ContractTranslationPartsTest.kt:longContractHasNoDroppedTextOrBrokenUnicode

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Verify compiled resources, locale persistence, stable flows, large text and optional
translation using fake translators; real downloaded-model checks are separate.
Screen-reader regression coverage uses Android's accessibility bridge with touch
exploration, labeled actions and focus across login, accounts, history and transfer
navigation. It does not certify TalkBack speech output or every gesture; retain
manual TalkBack review on the owner's device.

#### Test cases

- First-use SMS choice, assistance settings, bank card fields and unavailable services remain reachable in all seven languages at normal and large text: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:firstSmsChoiceAndReadOnlyCardsFitEveryLanguageAtNormalAndLargeText

- Native card review, login setup and travel forms retain state and accessible buttons across languages and font sizes: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:nativeCardOperationReviewRetainsConsentAcrossLanguagesAndFontSizes,nativeSetupAndTravelFieldsRenderAcrossLanguages

- Language switching retains input, challenges and navigation without repeated banking: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:switchingAllLanguagesRetainsLoginInputsAndMakesNoRequests,pendingLoginChallengeRetainsAnswerWithoutLoginOrCodeDelivery,pendingTransferChallengeKeepsCodeAndNeverResubmits,authenticatedAccountAndNavigationSurviveSwitching
- Locale synchronization and relaunch persistence preserve supported layout: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:pickerUpdatesPlatformAndSurvivesActivityRelaunch,externalAndroidLanguageSelectionUpdatesThePicker,supportedUiStaysLeftToRightWithAnUnsupportedSystemLayout
- Compiled spacing/plurals and large-text screens remain usable: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:compiledTranslationsPreserveReceiptSpacingAndResolveNestedArguments,screensAndTermsRenderInAllLanguagesAtLargeFontSizes,statementSelectionAndSaveActionsRetainStateAcrossLanguages,qrPaymentRequestRetainsServiceAndAmountAcrossLanguages
- Hidden/escaped markup is removed without losing literal text: app/src/androidTest/java/com/santacruz/modern/BankHtmlTest.kt:rawAndEscapedTemplatesKeepParagraphsWithoutMarkup,documentMetadataIsHiddenAndTableValuesRemainSeparated,plainTextWhitespaceComparisonsAndLiteralAngleBracketsSurvive
- Translation is explicit and canceled/failing results retain the original: app/src/androidTest/java/com/santacruz/modern/TokenContractTranslationTest.kt:translatesOnlyOnTapAndKeepsTheOriginalAvailable,failureLeavesOriginalReadableAndExplicitRetryCanSucceed,canceledLateResultCannotReplaceTheOriginalOrANewTranslation
- Loading blocks Back and repeated failures remain announced: app/src/androidTest/java/com/santacruz/modern/BankFeedbackTest.kt:loadingBlocksBackThenShowsErrorAndAnnouncesRepeatedFailure
- TalkBack traversal and action descriptions remain usable across primary banking flows: app/src/androidTest/java/com/santacruz/modern/LiveScreenTest.kt:accessibilityActionsExposeLabelsAndFocusAcrossLoginAccountsHistoryAndTransfer

- Privacy and system OTP guidance remain readable in seven languages at normal and enlarged text: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:privacyAndSystemOtpGuidanceRenderAcrossLanguagesAndTextSizes

- Simplified home and review fit every shipped language at normal and large text without locale/font-triggered submission: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:simplifiedHomeAndReviewFitEveryLanguageAtNormalAndLargeText

- Saved-login actions fit every shipped language at normal and large text and require an explicit biometric tap: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:savedLoginActionsFitAllLanguagesAndRequireAnExplicitBiometricTap
- Beneficiary form, review and continuation fit every shipped language at normal and large text without repeating banking actions: app/src/androidTest/java/com/santacruz/modern/BeneficiaryContinuationTest.kt:beneficiaryFormReviewAndContinuationFitEveryLanguageAtNormalAndLargeTextWithoutRepeatingBankActions

- Compact token guidance, readiness, attention and unavailable states remain textually distinct and accessible across all seven languages and text sizes: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:compactTokenStatusesRemainDistinctAndAccessibleAcrossLanguagesAndTextSizes

- Formatted PDF receipt preview and export controls remain reachable across all seven languages at normal and enlarged text sizes: app/src/androidTest/java/com/santacruz/modern/LanguageIntegrationTest.kt:receiptPdfFitsEveryLanguageAtNormalAndLargeText

## Test Generation Notes

Use fictional names, long bank text, empty optional arguments and plural counts
0/1/2/5/21/22/25/101. Run the translation checker plus relevant Android checks for
copy changes. Inspect rendered all-language screens; preserve uncertainty, legal
meaning and explicit currency even where translated labels wrap.
