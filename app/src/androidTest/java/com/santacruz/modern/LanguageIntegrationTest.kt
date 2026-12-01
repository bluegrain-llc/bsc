package com.santacruz.modern

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.app.LocaleManager
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.data.*
import com.santacruz.modern.i18n.*
import com.santacruz.modern.network.*
import com.santacruz.modern.security.*
import com.santacruz.modern.ui.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/** Locale changes exercise actual AppCompat callbacks; every banking request uses this fake. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class LanguageIntegrationTest {
    private val effectDispatcher = StandardTestDispatcher()
    @get:Rule val compose = createAndroidComposeRule<MainActivity>(effectContext = effectDispatcher)
    private lateinit var displayContext: Context
    private var contentGeneration = 0
    private val activity get() = compose.activity
    private val noSavedLogin = object : SavedLogin {
        override fun available() = false
        override fun hasSavedCredentials() = false
        override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) = Unit
        override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) = Unit
        override fun forget() = Unit
        override fun cancel() = Unit
    }
    @Before fun prepare() {
        // IO snapshot notifications must resume locale/receipt fixtures on Android main.
        compose.registerIdlingResource(object : IdlingResource {
            override val isIdleNow: Boolean
                get() { effectDispatcher.scheduler.runCurrent(); return true }
        })
        compose.runOnUiThread {
            AppLanguage.set("es")
            SmsAccessSettings(activity).apply { setPreferredMedium(null) }
            PersistentSubmissionGuard(activity).acknowledgeReconciled()
        }
        compose.waitForIdle()
    }
    @After fun restore() { compose.runOnUiThread { AppLanguage.set(null) } }
    private fun content(body: @Composable () -> Unit) {
        val rootTag = "language-fixture-${++contentGeneration}"
        var fixtureActivity: MainActivity? = null
        fun install() = compose.activityRule.scenario.onActivity { host ->
            fixtureActivity = host
            host.setContent {
                AppLanguageProvider {
                    val context = LocalContext.current
                    SideEffect { displayContext = context }
                    SantaCruzTheme {
                        // Only an explicit fixture replacement resets state, never a locale change.
                        key(rootTag) {
                            Box(Modifier.fillMaxSize().testTag(rootTag), propagateMinConstraints = true) { body() }
                        }
                    }
                }
            }
        }
        install()
        var lastRoots = "not sampled"
        try {
            compose.waitUntil(10_000) {
                // A queued startup configuration change can replace the host after installation.
                // Follow it only until the fixture is ready; language() still forbids recreation.
                if (activity !== fixtureActivity) install()
                val roots = compose.onAllNodesWithTag(rootTag).fetchSemanticsNodes()
                lastRoots = roots.joinToString(prefix = "count=${roots.size}: ") { "id=${it.id} bounds=${it.boundsInRoot}" }
                roots.size == 1 && roots.single().boundsInRoot.let { it.width > 0 && it.height > 0 }
            }
        } catch (failure: ComposeTimeoutException) {
            // Capture the failed first frame itself; end-of-job logs may describe a later Activity.
            val trees = runCatching {
                val roots = compose.onAllNodes(isRoot(), useUnmergedTree = true)
                roots.fetchSemanticsNodes().indices.joinToString("\n") { roots[it].printToString() }
            }.getOrElse { "Semantics unavailable: ${it.javaClass.simpleName}" }
            val lifecycle = runCatching {
                "activity=${activity.lifecycle.currentState}; finishing=${activity.isFinishing}; destroyed=${activity.isDestroyed}"
            }.getOrElse { "Activity unavailable: ${it.javaClass.simpleName}" }
            val diagnostic = buildString {
                appendLine("fixture=$rootTag; last roots=$lastRoots")
                appendLine(lifecycle)
                appendLine("application locales=${AppCompatDelegate.getApplicationLocales().toLanguageTags()}; context initialized=${::displayContext.isInitialized}")
                append(trees)
            }
            runCatching {
                val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
                java.io.File(folder, "$rootTag-readiness.txt").writeText(diagnostic)
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()?.let { bitmap ->
                    java.io.File(folder, "$rootTag-readiness.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
            failure.addSuppressed(AssertionError(diagnostic))
            throw failure
        }
        compose.waitForIdle()
    }
    private fun dialogScreenshot(): android.graphics.Bitmap =
        if (Build.VERSION.SDK_INT >= 28) compose.onNode(isDialog()).captureToImage().asAndroidBitmap()
        else androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()

    private fun language(tag: String?) {
        val original = activity
        compose.runOnUiThread { AppLanguage.set(tag) }
        compose.waitUntil(5_000) { AppCompatDelegate.getApplicationLocales().toLanguageTags() == tag.orEmpty() }
        compose.waitForIdle()
        assertSame("Changing locale must retain the Activity and banking composition", original, activity)
        if (tag != null) assertEquals(tag, displayContext.resources.configuration.locales[0].language)
        if (Build.VERSION.SDK_INT >= 33) assertEquals(tag.orEmpty(), activity.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags())
    }
    private fun bankScreen(bank: FakeBank) {
        val client = bank.client()
        content { LiveBankScreen({}, { client }, { noSavedLogin }) }
        openFixtureLogin(compose)
    }
    private fun signIn() {
        // Locale callbacks and the first lazy-list layout may finish after setContent.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("live-username").fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithTag("live-username").performScrollTo().performTextInput("fake-user")
        compose.onNodeWithTag("live-password").performScrollTo().performTextInput("fake-password")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-login").performScrollTo().performClick()
    }
    @Test fun receiptPdfFitsEveryLanguageAtNormalAndLargeText() {
        val state = BankRepository(MemoryPersistence()).snapshot()
        val receipt = Receipt("fictional-pdf", "DEMO-PDF", "Entre mis cuentas", state.accounts.first().id,
            "María / Марія / João · •••• 5678", 123456, 0, state.accounts.first().currency,
            1_790_000_000_000, "Factura ficticia / Тестовий платіж")
        var scale by mutableFloatStateOf(1f)
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                key(scale) { ReceiptScreen(receipt, state, {}) }
            }
        }
        val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            for (size in listOf(1f, 1.5f)) {
                compose.runOnIdle { scale = size }
                compose.waitUntil(15_000) { compose.onAllNodesWithTag("receipt-preview").fetchSemanticsNodes().isNotEmpty() }
                for (action in listOf("receipt-save", "receipt-share", "receipt-print")) {
                    compose.onNodeWithTag(action).performScrollTo().assertIsDisplayed().assertIsEnabled()
                }
                val screenshot = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(folder, "$tag-receipt-$size.png").outputStream().use {
                    screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                }
            }
        }
    }

    @Test fun historyReceiptFitsEveryLanguageAtNormalAndLargeText() {
        val state = DemoFixtures.state()
        val transaction = state.transactions.first()
        val account = state.accounts.first { it.id == transaction.accountId }
        var scale by mutableFloatStateOf(1f)
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                key(scale) { Page(message(R.string.history_receipt_title)) { TransactionReceipt(transaction, account, demo = true) } }
            }
        }
        val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            for (size in listOf(1f, 1.5f)) {
                compose.runOnIdle { scale = size }
                compose.waitUntil(15_000) { compose.onAllNodesWithTag("receipt-preview").fetchSemanticsNodes().isNotEmpty() }
                for (action in listOf("receipt-save", "receipt-share", "receipt-print")) {
                    compose.onNodeWithTag(action).performScrollTo().assertIsDisplayed().assertIsEnabled()
                }
                compose.onNodeWithTag("receipt-preview").assertContentDescriptionContains(displayContext.getString(R.string.history_receipt_title), substring = true)
                compose.onNodeWithText(displayContext.getString(R.string.history_receipt_title)).performScrollTo().assertIsDisplayed()
                val screenshot = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(folder, "$tag-history-receipt-$size.png").outputStream().use { screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    @Test fun firstSmsChoiceAndReadOnlyCardsFitEveryLanguageAtNormalAndLargeText() {
        var stage by mutableIntStateOf(0)
        var scale by mutableFloatStateOf(1f)
        val card = LiveCard("fixture", LiveCardType.DEBIT, "Visa", "1111", "ACTIVA", records = mapOf("wallet" to
            BankProtocol.json.parseToJsonElement("""{"cardId":"FICTIONAL-CARD-ID","cardHolderName":"ANA EJEMPLO","cardNumber":"4111111111111111"}""").jsonObject))
        val folder = java.io.File(activity.getExternalFilesDir(null), "revision-language-qa").apply { mkdirs() }
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                key(LocalAppLocale.current?.language, stage, scale) {
                    when (stage) {
                        0 -> FirstSmsAccess {}
                        1 -> SmsSettingsScreen {}
                        else -> Column(Modifier.fillMaxSize().then(Modifier.verticalScroll(rememberScrollState())).padding(20.dp)) {
                            if (stage == 2) LiveCardDetails(card, emptyList(), false, {}, {}, {})
                            else UnavailableCardServices(card)
                        }
                    }
                }
            }
        }
        for (textScale in listOf(1f, 1.5f)) {
            compose.runOnIdle { scale = textScale }
            for (tag in AppLanguage.supported.keys) {
                language(tag)
                for (screen in 0..3) {
                    compose.runOnIdle { stage = screen }
                    compose.waitForIdle()
                    val target = when (screen) {
                        0 -> "sms-assistance-enable"
                        1 -> "sms-assistance-switch"
                        2 -> "live-card-reveal"
                        else -> "live-card-services-unavailable"
                    }
                    if (screen < 3) compose.onNodeWithTag(target).performScrollTo().assertIsDisplayed()
                    else compose.onNodeWithTag(target).assertExists()
                    if (screen == 2) {
                        compose.onNodeWithTag(target).performClick()
                        compose.onNodeWithTag("live-card-copy-number").performScrollTo().assertIsDisplayed()
                        compose.onNodeWithText("4111111111111111", substring = true).assertDoesNotExist()
                        compose.onAllNodesWithText("•••• 1111").assertCountEquals(2)
                    }
                    val image = compose.onRoot().captureToImage().asAndroidBitmap()
                    java.io.File(folder, "$tag-screen-$screen-$textScale.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        }
    }

    @Test fun privacyAndSystemOtpGuidanceRenderAcrossLanguagesAndTextSizes() {
        val folder = java.io.File(activity.getExternalFilesDir(null), "publishing-qa").apply { mkdirs() }
        for (scale in listOf(1f, 1.5f)) {
            content {
                val density = androidx.compose.ui.platform.LocalDensity.current
                CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, scale)) {
                    PrivacyPolicyScreen {}
                }
            }
            for (tag in AppLanguage.supported.keys) {
                language(tag)
                compose.onNodeWithTag("privacy-policy-body").assertExists()
                val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(folder, "$tag-privacy-$scale.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                compose.onNode(hasScrollAction()).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) { it(0f, 100000f) }
                compose.waitForIdle()
                val end = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(folder, "$tag-privacy-end-$scale.png").outputStream().use { end.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                compose.onNode(hasScrollAction()).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) { it(0f, -100000f) }
            }
            content {
                val density = androidx.compose.ui.platform.LocalDensity.current
                CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, scale)) {
                    SmsSettingsScreen {}
                }
            }
            for (tag in AppLanguage.supported.keys) {
                language(tag)
                compose.onNodeWithTag("privacy-open-settings").performScrollTo().assertIsDisplayed()
                val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(folder, "$tag-settings-$scale.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    @Test fun loginDialogFitsEveryLanguageAtNormalAndLargeTextWithoutRequests() {
        val bank = FakeBank()
        val client = bank.client()
        var textScale by mutableStateOf(1f)
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, textScale)) {
                LiveBankScreen({}, { client }, { noSavedLogin })
            }
        }
        compose.onNodeWithTag("live-login-preview", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("live-username").assertDoesNotExist()
        openFixtureLogin(compose)
        compose.onNodeWithTag("live-username").performTextInput("fictional-user")
        compose.onNodeWithTag("live-password").performScrollTo().performTextInput("fictional-password")
        hideFixtureKeyboard(compose)
        val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            for (scale in listOf(1f, 1.5f)) {
                compose.runOnIdle { textScale = scale }
                val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                compose.onNode(hasText(message(R.string.msg_log_in).resolve(displayContext)) and hasAnyAncestor(isDialog()))
                    .performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
                assertEquals(scale, layouts.single().layoutInput.density.fontScale, 0.01f)
                compose.onNodeWithTag("live-username").performScrollTo().assertIsDisplayed().assertTextContains("fictional-user")
                compose.onNodeWithTag("live-password").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("live-remember-access").performScrollTo().assertIsDisplayed()
                captureFictionalLoginDialog(compose).let { image ->
                    java.io.File(folder, "$tag-login-fields-$scale.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                }
                compose.onNodeWithTag("live-login").performScrollTo().assertIsDisplayed().assertIsEnabled()
                captureFictionalLoginDialog(compose).let { image ->
                    java.io.File(folder, "$tag-login-submit-$scale.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                }
                assertTrue(bank.requests.isEmpty())
            }
        }
        compose.onNodeWithTag("live-login-close").performScrollTo().performClick()
        compose.onNodeWithTag("live-password").assertDoesNotExist()
        compose.onNodeWithTag("live-login-preview", useUnmergedTree = true).assertDoesNotExist()
        assertTrue(bank.requests.isEmpty())
    }

    @Test fun switchingAllLanguagesRetainsLoginInputsAndMakesNoRequests() {
        val bank = FakeBank(); bankScreen(bank)
        compose.onNodeWithTag("live-username").performTextInput("fake-user")
        compose.onNodeWithTag("live-password").performScrollTo().performTextInput("fake-password")
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            compose.onNodeWithTag("live-username").assertTextContains("fake-user")
            compose.onNodeWithTag("live-password").assertTextContains("•••••••••••••")
            assertTrue(bank.requests.isEmpty())
        }
        language(null)
        compose.onNodeWithTag("live-username").assertTextContains("fake-user")
        assertTrue(bank.requests.isEmpty())
    }

    @Test fun tokenDeliveryFallbackRendersInEveryLanguageAtDeviceFontSize() {
        content { BankFeedbackHost(false, "", message(R.string.msg_token_delivery_unavailable), 1) { } }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            compose.onNodeWithText(message(R.string.msg_token_delivery_unavailable).resolve(displayContext)).assertIsDisplayed()
            compose.onNodeWithText(message(R.string.msg_got_it).resolve(displayContext)).assertIsDisplayed()
            val screenshot = dialogScreenshot()
            val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
            val scale = displayContext.resources.configuration.fontScale
            java.io.File(folder, "$tag-token-delivery-$scale.png").outputStream().use { screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun statementSelectionAndSaveActionsRetainStateAcrossLanguages() {
        val bank = StatementFakeBank().apply { periods = """[
            {"DateStart":"2026-09-01","DateEnd":"2026-09-30","ExportStatement":true},
            {"DateStart":"2026-08-01","DateEnd":"2026-08-31","ExportStatement":true}]""" }
        val client = bank.client()
        val account = runBlocking { client.login("fake-user", "fake-password"); client.accounts().single() }
        content { LiveStatementsScreen(client, account, {}) }
        compose.waitUntil(5000) { compose.onAllNodesWithTag("statements-select-all").fetchSemanticsNodes().isNotEmpty() }
        fun scroll(tag: String) = compose.onNodeWithTag("statements-period-list").performScrollToNode(hasTestTag(tag))
        scroll("statements-select-all"); compose.onNodeWithTag("statements-select-all").performClick()
        fun capture(stage: String, tag: String) {
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
            val scale = displayContext.resources.configuration.fontScale
            java.io.File(folder, "$tag-statements-save-$stage-$scale.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            scroll("statements-save-selected")
            compose.onNodeWithTag("statements-save-selected").assertTextContains(message(R.string.st_save_selected, 2).resolve(displayContext))
            capture("bulk", tag)
            scroll("statement-check-0"); compose.onNodeWithTag("statement-check-0").assertIsOn()
            capture("selection", tag)
            assertFalse(bank.calls.any { it.responseType == BankResponseType.PDF })
        }
        scroll("statement-period-0"); compose.onNodeWithTag("statement-period-0").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("statement-save").fetchSemanticsNodes().isNotEmpty() }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            compose.onNodeWithTag("statement-save").assertIsDisplayed()
            compose.onNodeWithTag("statement-share").assertIsDisplayed()
            capture("preview", tag)
        }
        assertEquals(1, bank.calls.count { it.responseType == BankResponseType.PDF })
    }

    @Test fun qrPaymentRequestRetainsServiceAndAmountAcrossLanguages() {
        val account = Account("fictional", "Cuenta ficticia", "0000123456", Currency.DOP, 10000)
        var textScale by mutableStateOf(1f)
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, textScale)) {
                RecipientShareScreen(account, false, {})
            }
        }
        compose.onNodeWithTag("recipient-share-payment-mode").performClick()
        compose.onNodeWithTag("recipient-share-service").performTextInput("Servicio ficticio")
        compose.onNodeWithTag("recipient-share-amount").performTextInput("123,45")
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            compose.onNodeWithTag("recipient-share-service").performScrollTo().assertTextContains("Servicio ficticio")
            compose.onNodeWithTag("recipient-share-amount").assertTextContains("123,45")
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
            val scale = displayContext.resources.configuration.fontScale
            java.io.File(folder, "$tag-qr-payment-$scale.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            for (fontScale in listOf(1f, 1.5f)) {
                compose.runOnIdle { textScale = fontScale }
                compose.onNodeWithTag("recipient-share-send").performScrollTo().assertIsDisplayed().assertIsEnabled()
                compose.onNodeWithContentDescription(displayContext.getString(R.string.qr_save)).assertIsDisplayed().assertIsEnabled()
                compose.onNodeWithContentDescription(displayContext.getString(R.string.qr_print)).assertIsDisplayed().assertIsEnabled()
                val actions = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(folder, "$tag-qr-actions-$fontScale.png").outputStream().use { actions.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    @Test fun contractTranslationFollowsAppLanguageAndKeepsOriginal() {
        val calls = mutableListOf<String>()
        val translator = com.santacruz.modern.translation.ContractTranslator { original, target ->
            assertEquals("Contrato ficticio. No autoriza pagos.", original)
            calls += target
            "[$target] Fictitious translated contract."
        }
        content { Page(message(R.string.nt_contract)) {
            TokenContractContent("<style>p { padding-inline-start: 8px; }</style><p>Contrato ficticio. No autoriza pagos.</p>", translator)
        } }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            compose.onNodeWithText("Contrato ficticio. No autoriza pagos.").assertExists()
            if (tag == "es") compose.onNodeWithTag("token-contract-translate").assertDoesNotExist()
            else {
                compose.onNodeWithTag("token-contract-translate").performScrollTo().performClick()
                compose.onNodeWithText("[$tag] Fictitious translated contract.").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("token-contract-translation-warning").assertExists()
            }
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
            val scale = displayContext.resources.configuration.fontScale
            java.io.File(folder, "$tag-token-translation-$scale.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            if (tag != "es") {
                compose.onNodeWithTag("token-contract-translate").performScrollTo().performClick()
                compose.onNodeWithText("Contrato ficticio. No autoriza pagos.").assertExists()
            }
        }
        assertEquals(AppLanguage.supported.keys.filter { it != "es" }, calls)
    }

    @Test fun tokenBankHtmlRendersAcrossLanguagesWithoutRepeatingRequests() {
        val bank = NativeTokenScreenTest.Bank(challengeEnroll = true)
        val client = bank.client()
        val store = NativeTokenScreenTest.Store()
        content { NativeTokenScreen(client, {}, store) }
        compose.waitUntil(8000) { compose.onAllNodesWithTag("native-token-contract-text").fetchSemanticsNodes().isNotEmpty() }
        fun capture(stage: String, tag: String) {
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
            val scale = displayContext.resources.configuration.fontScale
            java.io.File(folder, "$tag-token-html-$stage-$scale.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        val contractRequests = bank.paths.size
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            compose.onNodeWithText("Contrato bancario ficticio sin traducir").assertIsDisplayed()
            compose.onNodeWithTag("native-token-enroll").performScrollTo().assertIsDisplayed()
            capture("contract", tag)
            assertEquals(contractRequests, bank.paths.size)
        }
        compose.onNodeWithTag("native-token-enroll").performScrollTo().performClick()
        compose.waitUntil(8000) { compose.onAllNodesWithTag("native-token-answer").fetchSemanticsNodes().isNotEmpty() }
        val challengeRequests = bank.paths.size
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            compose.onNodeWithText("Verifica tu identidad").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Código enviado al teléfono ficticio").assertIsDisplayed()
            capture("main", tag)
            assertEquals(challengeRequests, bank.paths.size)
        }
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
        assertFalse(bank.paths.contains("askToken"))
    }

    @Test fun tokenOnboardingContractAndSmsFallbackFitAllLanguagesAndTextSizes() {
        val bank = NativeTokenScreenTest.Bank(challengeEnroll = true)
        val client = bank.client()
        val store = NativeTokenScreenTest.Store()
        val consent = SmsConsentSession(activity) {}
        var textScale by mutableStateOf(1f)
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, textScale), LocalSmsConsent provides consent) {
                NativeTokenScreen(client, {}, store)
            }
        }
        compose.waitUntil(8000) { compose.onAllNodesWithTag("native-token-enroll").fetchSemanticsNodes().isNotEmpty() }
        fun capture(stage: String, tag: String) {
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
            java.io.File(folder, "$tag-token-onboarding-$stage-$textScale.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        for (scale in listOf(1f, 1.5f)) {
            compose.runOnUiThread { textScale = scale }
            for (tag in AppLanguage.supported.keys) {
                language(tag)
                compose.onNodeWithTag("native-token-contract-text").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("native-token-enroll").performScrollTo().assertIsEnabled().assertIsDisplayed()
                compose.onNodeWithTag("native-token-disagree").performScrollTo().assertIsDisplayed()
                capture("contract", tag)
            }
        }
        assertEquals(1, bank.paths.count { it == "getTemplateContractFilled" })
        assertFalse(bank.paths.contains("TOTPEnroll"))
        compose.onNodeWithTag("native-token-enroll").performScrollTo().performClick()
        compose.waitUntil(8000) { compose.onAllNodesWithTag("native-token-answer").fetchSemanticsNodes().isNotEmpty() }
        val requests = bank.paths.size
        for (scale in listOf(1f, 1.5f)) {
            compose.runOnUiThread { textScale = scale }
            for (tag in AppLanguage.supported.keys) {
                language(tag)
                compose.onNodeWithTag("native-token-enable-sms").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("native-token-resend").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("native-token-answer").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("native-token-answer-submit").performScrollTo().assertIsDisplayed()
                capture("sms", tag)
                assertEquals(requests, bank.paths.size)
            }
        }
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
        assertFalse(bank.paths.contains("askToken"))
    }

    @Test fun bankStatementListAndPdfRetainSelectionAcrossLanguagesAtDeviceFontSize() {
        val bank = StatementFakeBank()
        val client = bank.client()
        val account = runBlocking { client.login("fake-user", "fake-password"); client.accounts().single() }
        content { LiveStatementsScreen(client, account, {}) }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("statement-period-0").fetchSemanticsNodes().isNotEmpty() }
        val listingCalls = bank.calls.size
        val scale = displayContext.resources.configuration.fontScale
        fun capture(stage: String, tag: String) {
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
            java.io.File(folder, "$tag-statements-$stage-$scale.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            compose.onNodeWithTag("statement-period-0").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("statement-period-1").assertIsNotEnabled()
            assertEquals(listingCalls, bank.calls.size)
            capture("list", tag)
        }
        compose.onNodeWithTag("statement-period-0").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("statement-viewer").fetchSemanticsNodes().isNotEmpty() }
        val downloadedCalls = bank.calls.size
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            compose.onNodeWithTag("statement-share").assertIsDisplayed()
            compose.onNodeWithTag("statement-page").assertTextEquals(message(R.string.st_page, 1, 2).resolve(displayContext))
            compose.onNodeWithTag("statement-viewer").assertIsDisplayed()
            assertEquals(downloadedCalls, bank.calls.size)
            capture("preview", tag)
        }
        assertEquals(1, bank.calls.count { it.responseType == BankResponseType.PDF })
    }

    @Test fun compiledTranslationsPreserveReceiptSpacingAndResolveNestedArguments() {
        content { LocalizedText(message(R.string.language)) }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            for (id in listOf(R.string.msg_reference_65d0b, R.string.msg_response_code,
                R.string.msg_bank_response_08f2f, R.string.msg_result_pending_reconciliation_reference_received)) {
                val prefix = message(id).resolve(displayContext)
                assertTrue("$tag: receipt prefix must keep its separator", prefix.endsWith(" "))
                assertFalse("$tag: Android quote delimiters must not be visible", prefix.contains('"'))
            }
            assertTrue(message(R.string.msg_reference_65d0b).resolve(displayContext).startsWith("\n"))
            for (count in listOf(0, 1, 2, 5, 21, 22, 25, 101)) {
                val text = joinedText(pluralMessage(R.plurals.loaded_count, count, count),
                    message(R.string.of_total, 125)).resolve(displayContext)
                assertTrue(text.contains(count.toString()))
                assertTrue(text.contains("125"))
                assertFalse(text.contains("ResourceText"))
                assertFalse(text.contains("%1\$"))
            }
            val category = demoText("Energía")
            val label = message(R.string.msg_outstanding_balance_f27a9, category).resolve(displayContext)
            assertTrue(label.contains(message(R.string.demo_energy).resolve(displayContext)))
            val currency = message(R.string.msg_in, "DOP").resolve(displayContext)
            assertEquals(currency.trim(), currency)
            for (suffix in listOf("", " $currency")) {
                val help = message(R.string.msg_without_thousands_separators_the_bank_quotes_the_debit_before, suffix).resolve(displayContext)
                assertFalse("$tag: optional currency must not leave doubled spaces", help.contains("  "))
                assertFalse(help.contains("%1\$"))
            }
        }
    }
    @Test fun pendingLoginChallengeRetainsAnswerWithoutLoginOrCodeDelivery() {
        val bank = FakeBank(challenge = true); bankScreen(bank); signIn()
        compose.waitUntil(8_000) { compose.onAllNodesWithTag("live-challenge-answer").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("live-challenge-answer").performScrollTo().performTextInput("fake-answer")
        val requests = bank.requests.toList()
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            compose.onNodeWithTag("live-challenge-answer").assertTextContains("•••••••••••")
            compose.onNodeWithText("Pregunta del banco sin traducir").assertExists()
            compose.onNodeWithText(message(R.string.msg_complete_the_bank_validation).resolve(displayContext)).assertExists()
            assertEquals(requests, bank.requests.toList())
        }
    }
    @Test fun authenticatedAccountAndNavigationSurviveSwitching() {
        val bank = FakeBank(); bankScreen(bank); signIn()
        compose.waitUntil(8_000) { compose.onAllNodesWithText("Nombre del banco sin traducir").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Nombre del banco sin traducir").performClick()
        compose.waitForIdle()
        val requests = bank.requests.toList()
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            compose.onNodeWithTag("live-account-actions").assertExists()
            compose.onNodeWithText("Nombre del banco sin traducir").assertExists()
            compose.onNodeWithTag("live-account-reveal").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription(message(R.string.msg_show_number).resolve(displayContext)).assertIsDisplayed()
            compose.onNodeWithContentDescription(message(R.string.msg_copy).resolve(displayContext)).assertIsDisplayed()
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
            val scale = displayContext.resources.configuration.fontScale
            java.io.File(folder, "$tag-account-actions-$scale.png").outputStream().use {
                image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            assertEquals(requests, bank.requests.toList())
        }
    }
    private fun assertHomeRegionGeometry(sample: String) {
        compose.waitForIdle()
        val actionTags = listOf("live-login-entry") +
            if (compose.onAllNodesWithTag("live-use-another-account").fetchSemanticsNodes().isNotEmpty()) listOf("live-use-another-account") else emptyList()
        val tags = listOf("live-home-regions", "live-welcome", "live-home-actions", "live-home-supporting") + actionTags
        val nodes = tags.associateWith { compose.onNodeWithTag(it, useUnmergedTree = true).fetchSemanticsNode() }
        // Scroll/layout can advance between test queries. Sample every region in one main-thread callback.
        val measured = compose.runOnIdle {
            nodes.mapValues { (_, node) ->
                with(node.layoutInfo.density) {
                    val position = node.positionInRoot
                    val size = node.size
                    androidx.compose.ui.unit.DpRect(position.x.toDp(), position.y.toDp(),
                        (position.x + size.width).toDp(), (position.y + size.height).toDp())
                }
            }
        }
        fun bounds(tag: String) = measured.getValue(tag)
        val region = bounds("live-home-regions")
        val welcome = bounds("live-welcome")
        val actions = bounds("live-home-actions")
        val supporting = bounds("live-home-supporting")
        assertTrue("Welcome/actions overlap: $sample", actions.top.value >= welcome.bottom.value + 23f)
        assertTrue("Actions/support overlap: $sample", supporting.top.value >= actions.bottom.value + 23f)
        val idealTop = region.top.value + ((region.bottom.value - region.top.value) - (actions.bottom.value - actions.top.value)) / 2f
        // Exact centering whenever the measured neighbours leave enough room;
        // otherwise retain both gaps and allow the naturally sized item to scroll.
        if (idealTop >= welcome.bottom.value + 24f && idealTop + (actions.bottom.value - actions.top.value) <= supporting.top.value - 24f) {
            assertEquals("Complete action group is not centered: $sample", idealTop, actions.top.value, 1f)
        }
        for (tag in actionTags) {
            assertTrue("Short touch target $tag: $sample", (bounds(tag).bottom.value - bounds(tag).top.value) >= 47.9f)
        }
    }

    @Test fun signedOutWelcomeFitsAllLanguagesAndTextSizesWithoutRequests() {
        val bank = FakeBank()
        val client = bank.client()
        var scale by mutableFloatStateOf(1f)
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                // Each font-size sample starts with a fresh text-layout cache.
                key(scale) { LiveBankScreen({}, { client }, { noSavedLogin }) }
            }
        }
        val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
        fun capture(tag: String, size: Float, stage: String) {
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            java.io.File(folder, "$tag-welcome-$size-$stage.png").outputStream().use {
                image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            for (size in listOf(1f, 1.5f)) {
                compose.runOnIdle { scale = size }
                compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
                assertHomeRegionGeometry("$tag/$size/collapsed")
                compose.onNodeWithTag("live-login-entry").performScrollTo().assertIsDisplayed().assertIsEnabled()
                capture(tag, size, "login")
                val headline = displayContext.getString(R.string.ux_welcome_bank)
                compose.onNodeWithTag("live-welcome-headline").performScrollTo().assertIsDisplayed().assertTextEquals(headline)
                val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                compose.onNodeWithTag("live-welcome-headline").performSemanticsAction(
                    androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult
                ) { it(layouts) }
                val measurement = layouts.joinToString { layout ->
                    "size=${layout.size}, lines=${layout.lineCount}, overflowWidth=${layout.didOverflowWidth}, overflowHeight=${layout.didOverflowHeight}, lastBottom=${layout.getLineBottom(layout.lineCount - 1)}"
                }
                java.io.File(folder, "$tag-welcome-$size-layout.txt").writeText(measurement)
                assertTrue("Headline has no text layout: $tag/$size", layouts.isNotEmpty())
                layouts.forEach { layout ->
                    // Intrinsic widths can round down by a fraction of a pixel;
                    // check actual line bounds rather than intrinsic overflow.
                    for (line in 0 until layout.lineCount) {
                        assertFalse("Ellipsized headline: $tag/$size", layout.isLineEllipsized(line))
                        assertTrue("Clipped headline start: $tag/$size", layout.getLineLeft(line) >= -1f)
                        assertTrue("Clipped headline end: $tag/$size", layout.getLineRight(line) <= layout.size.width + 1f)
                    }
                    assertTrue("Clipped headline height: $tag/$size", layout.getLineBottom(layout.lineCount - 1) <= layout.size.height + 1f)
                }
                capture(tag, size, "headline")
                compose.onNodeWithText(displayContext.getString(R.string.msg_independent_application_of_banco_santa_cruz_the_bank_may)).performScrollTo()
                // At large text sizes the notice can exceed a viewport; use the same
                // upward gesture a reader uses to reach the independent notice.
                compose.onNode(hasScrollAction()).performTouchInput { swipeUp() }
                compose.onNodeWithText(displayContext.getString(R.string.msg_independent_application_of_banco_santa_cruz_the_bank_may)).assertIsDisplayed()
                capture(tag, size, "footer")
                compose.onNodeWithTag("token-bsc-notice").assertDoesNotExist()
                compose.onNodeWithTag("token-bsc-help").assertDoesNotExist()
                compose.onNodeWithTag("live-login-entry").performScrollTo().performClick()
                compose.onNodeWithTag("live-password").assertExists()
                compose.onNodeWithTag("live-login-close").performClick()
                compose.onNodeWithTag("live-password").assertDoesNotExist()
                assertTrue("Rendering welcome content must never call the bank", bank.requests.isEmpty())
            }
        }
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                WelcomeScreen(onEnter = {}, onOnline = {}, onLive = {})
            }
        }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            for (size in listOf(1f, 1.5f)) {
                compose.runOnIdle { scale = size }
                compose.onNodeWithTag("welcome-live").performScrollTo().assertIsDisplayed().assertIsEnabled()
                compose.onNodeWithTag("welcome-enter").performScrollTo().assertIsDisplayed().assertIsEnabled()
                capture("$tag-demo", size, "actions")
                compose.onNodeWithText(displayContext.getString(R.string.msg_the_demo_uses_dummy_data_it_does_not_ask))
                    .performScrollTo().assertIsDisplayed()
                compose.onNodeWithText(displayContext.getString(R.string.msg_independent_concept_not_an_official_app))
                    .performScrollTo().assertIsDisplayed()
                capture("$tag-demo", size, "footer")
                assertTrue("Rendering demo welcome must never call the bank", bank.requests.isEmpty())
            }
        }
    }

    @Test fun savedLoginActionsFitAllLanguagesAndRequireAnExplicitBiometricTap() {
        val bank = FakeBank()
        val client = bank.client()
        var scale by mutableStateOf(1f)
        var unlocks = 0
        val saved = object : SavedLogin {
            override fun available() = true
            override fun hasSavedCredentials() = true
            override fun savedUsername() = "Fictional-long-username-for-layout-validation-1234567890"
            override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) = error("No credential saving during rendering")
            override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) { unlocks++ }
            override fun forget() = error("No credential deletion during rendering")
            override fun cancel() = Unit
        }
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                LiveBankScreen({}, { client }, { saved })
            }
        }
        val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            for (size in listOf(1f, 1.5f)) {
                compose.runOnIdle { scale = size }
                compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
                assertHomeRegionGeometry("$tag/$size/saved")
                compose.onNodeWithTag("live-login-entry").performScrollTo().assertIsDisplayed().assertIsEnabled()
                compose.onNodeWithTag("live-use-another-account").performScrollTo().assertIsDisplayed().assertIsEnabled()
                compose.onNodeWithTag("live-login-preview", useUnmergedTree = true).assertTextContains("Fictional-long-username-for-layout-validation-1234567890", substring = true)
                compose.onNodeWithTag("live-password").assertDoesNotExist()
                val image = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(folder, "$tag-saved-login-$size.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                assertEquals(0, unlocks)
                assertTrue(bank.requests.isEmpty())
            }
        }
        compose.onNodeWithTag("live-login-entry").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, unlocks) }
        assertTrue(bank.requests.isEmpty())
    }

    @Test fun compactTokenStatusesRemainDistinctAndAccessibleAcrossLanguagesAndTextSizes() {
        var status by mutableStateOf(TokenNoticeStatus.GUIDANCE)
        var scale by mutableFloatStateOf(1f)
        var openedManagement = 0
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale),
                LocalNativeTokenAction provides { openedManagement++ }) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                    TokenBscNotice(compact = true, status = status)
                }
            }
        }
        val labels = mapOf(TokenNoticeStatus.GUIDANCE to R.string.token_bsc_title,
            TokenNoticeStatus.READY to R.string.ux_token_ready,
            TokenNoticeStatus.NEEDS_ATTENTION to R.string.ux_token_attention,
            TokenNoticeStatus.UNAVAILABLE to R.string.ux_token_status_unavailable)
        val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            assertEquals("All four status meanings need distinct accessible text", 4,
                labels.values.map { message(it).resolve(displayContext).toString() }.toSet().size)
            for (size in listOf(1f, 1.5f)) {
                for ((value, label) in labels) {
                    compose.runOnIdle { scale = size; status = value }
                    if (value == TokenNoticeStatus.READY) {
                        compose.onNodeWithTag("token-bsc-notice").assertDoesNotExist()
                        compose.onNodeWithTag("token-bsc-help").assertDoesNotExist()
                        continue
                    }
                    compose.onNodeWithTag("token-bsc-status").performScrollTo()
                        .assertTextEquals(message(label).resolve(displayContext).toString()).assertIsDisplayed()
                    compose.onNodeWithTag("token-bsc-help").performScrollTo().assertIsDisplayed().assertIsEnabled()
                    if (value == TokenNoticeStatus.NEEDS_ATTENTION || value == TokenNoticeStatus.UNAVAILABLE) {
                        val image = compose.onRoot().captureToImage().asAndroidBitmap()
                        java.io.File(folder, "$tag-token-${value.name.lowercase(Locale.ROOT)}-$size.png").outputStream().use {
                            image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                        }
                    }
                    assertEquals(0, openedManagement)
                }
            }
        }
        compose.onNodeWithTag("token-bsc-notice-expand").performScrollTo().performClick()
        compose.onNodeWithText(message(R.string.token_bsc_notice).resolve(displayContext).toString()).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("token-bsc-help").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, openedManagement) }
    }

    @Test fun activeTokenHomeIsQuietAndSettingsStatusFitsAllLanguagesAndTextSizes() {
        val bank = FakeBank()
        val client = bank.client()
        val store = NativeTokenScreenTest.Store().apply { value = TokenRecord(
            TokenAccount("fake-user", "fake-customer", "fake-device"), TokenPhase.ACTIVE,
            TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")) }
        var scale by mutableFloatStateOf(1f)
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                LiveBankScreen({}, { client }, { noSavedLogin }, tokenStoreFactory = { store })
            }
        }
        val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
        fun capture(stage: String, tag: String) {
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            java.io.File(folder, "$tag-token-active-$stage-$scale.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            for (size in listOf(1f, 1.5f)) {
                compose.runOnIdle { scale = size }
                compose.onNodeWithTag("live-more-actions").performClick()
                compose.onNodeWithTag("live-settings").performClick()
                compose.waitUntil(5000) { compose.onAllNodesWithTag("token-settings-active").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithTag("token-settings-active").performScrollTo().assertTextEquals(message(R.string.nt_active).resolve(displayContext).toString())
                compose.onNodeWithTag("token-settings-revoke").performScrollTo().assertIsDisplayed().assertIsEnabled()
                compose.onNodeWithTag("token-bsc-help").assertDoesNotExist()
                compose.onNodeWithTag("native-token-code").assertDoesNotExist()
                capture("settings", tag)
                compose.onNodeWithText(message(R.string.msg_back).resolve(displayContext).toString()).performClick()
                compose.onNodeWithTag("live-login-entry").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("token-bsc-notice").assertDoesNotExist()
                compose.onNodeWithTag("token-bsc-help").assertDoesNotExist()
                compose.onAllNodesWithText("Token BSC", substring = true).assertCountEquals(0)
                capture("home", tag)
                assertTrue(bank.requests.isEmpty())
            }
        }
    }

    @Test fun tokenSettingsDistinguishPendingRecoveryAndUnavailableAcrossLanguages() {
        var presence by mutableStateOf(TokenPresence.PENDING)
        var scale by mutableFloatStateOf(1f)
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale), LocalTokenPresence provides presence) {
                Page(message(R.string.msg_settings)) { TokenBscSettings() }
            }
        }
        val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            for (size in listOf(1f, 1.5f)) {
                for ((state, label) in listOf(TokenPresence.PENDING to R.string.nt_not_active,
                    TokenPresence.RECOVERY to R.string.nt_state_uncertain, TokenPresence.UNAVAILABLE to R.string.ux_token_status_unavailable)) {
                    compose.runOnIdle { presence = state; scale = size }
                    compose.onNodeWithTag("token-settings-inactive").assertTextEquals(message(label).resolve(displayContext).toString())
                    compose.onNodeWithTag("token-settings-active").assertDoesNotExist()
                    compose.onNodeWithTag("token-settings-revoke").assertDoesNotExist()
                    compose.onNodeWithTag("token-bsc-help").performScrollTo().assertIsDisplayed()
                    val image = compose.onRoot().captureToImage().asAndroidBitmap()
                    java.io.File(folder, "$tag-token-settings-$state-$scale.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        }
    }

    @Test fun activationAndRevocationCompletionsRemainDistinctAcrossLanguagesAndTextSizes() {
        val bank = NativeTokenScreenTest.Bank()
        val client = bank.client()
        val store = NativeTokenScreenTest.Store().apply { value = TokenRecord(TokenAccount("fake-user", "fake-customer", "fake-device"),
            TokenPhase.ACTIVE, TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")) }
        var scale by mutableFloatStateOf(1f)
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                NativeTokenScreen(client, {}, store, management = true)
            }
        }
        compose.waitUntil(5000) { compose.onAllNodesWithTag("native-token-disable-confirm").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("native-token-disable-confirm").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("native-token-revoked").fetchSemanticsNodes().isNotEmpty() }
        val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
        fun inspect(stage: String, statusTag: String, label: Int) {
            for (tag in AppLanguage.supported.keys) {
                language(tag)
                for (size in listOf(1f, 1.5f)) {
                    compose.runOnIdle { scale = size }
                    compose.onNodeWithTag(statusTag).performScrollTo().assertTextEquals(message(label).resolve(displayContext).toString())
                    compose.onNodeWithTag("native-token-code").assertDoesNotExist()
                    compose.onNodeWithTag("native-token-enroll").assertDoesNotExist()
                    compose.onNodeWithTag("native-token-done").performScrollTo().assertIsDisplayed()
                    val image = compose.onRoot().captureToImage().asAndroidBitmap()
                    java.io.File(folder, "$tag-token-$stage-$scale.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        }
        inspect("revoked", "native-token-revoked", R.string.nt_revoked)
        val active = NativeTokenScreenTest.Store().apply { value = TokenRecord(TokenAccount("fake-user", "fake-customer", "fake-device"),
            TokenPhase.ACTIVE, TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")) }
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) { NativeTokenScreen(client, {}, active) }
        }
        inspect("activated", "native-token-active", R.string.nt_activation_complete)
        assertEquals(1, bank.paths.count { it == "TOTPDisable" })
        assertFalse(bank.paths.contains("TOTPEnroll"))
        assertFalse(bank.paths.contains("getTemplateContractFilled"))
    }

    @Test fun simplifiedHomeAndReviewFitEveryLanguageAtNormalAndLargeText() {
        val bank = FakeBank()
        val client = bank.client()
        var scale by mutableStateOf(1f)
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                LiveBankScreen({}, { client }, { noSavedLogin })
            }
        }
        openFixtureLogin(compose)
        signIn()
        compose.waitUntil(8_000) { compose.onAllNodesWithTag("live-accounts").fetchSemanticsNodes().isNotEmpty() }
        val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            for (size in listOf(1f, 1.5f)) {
                compose.runOnIdle { scale = size }
                compose.onNodeWithTag("live-home-transfer").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("live-home-payment").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("live-more-actions").assertIsDisplayed()
                val image = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(folder, "$tag-simplified-home-$size.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        compose.onNodeWithTag("live-home-transfer").performScrollTo().performClick()
        compose.waitUntil(8_000) { compose.onAllNodesWithTag("live-transfer-destination").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("live-transfer-destination").performScrollTo().performClick()
        compose.onAllNodesWithText("Fake recipient", substring = true).onFirst().performClick()
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("10.01")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        compose.waitUntil(8_000) { compose.onAllNodesWithTag("live-transfer-submit").fetchSemanticsNodes().isNotEmpty() }
        val reviewedRequests = bank.requests.toList()
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            for (size in listOf(1f, 1.5f)) {
                compose.runOnIdle { scale = size }
                compose.onNodeWithTag("live-transfer-submit").performScrollTo().assertIsDisplayed().assertIsEnabled()
                val image = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(folder, "$tag-simplified-review-$size.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                assertEquals("Locale or font changes cannot authorize money", reviewedRequests, bank.requests.toList())
            }
        }
        assertFalse(bank.requests.any { it.endsWith("submitTransaction") })
    }

    @Test fun pendingTransferChallengeKeepsCodeAndNeverResubmits() {
        val bank = FakeBank(); val client = bank.client()
        runBlocking { client.login("fake-user", "fake-password") }
        content { LiveTransferScreen(client, {}, {}, initialSourceAccount = Account("00123456", "Fake account", "00123456", Currency.DOP, 100000)) }
        compose.waitUntil(8_000) { compose.onAllNodesWithTag("live-transfer-destination").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("live-transfer-destination").performScrollTo().performClick()
        compose.onAllNodesWithText("Fake recipient", substring = true).onFirst().performClick()
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("10.01")
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        compose.waitUntil(8_000) { compose.onAllNodesWithTag("live-transfer-submit").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("live-transfer-submit").performScrollTo().performClick()
        compose.waitUntil(8_000) { compose.onAllNodesWithTag("live-transaction-code").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("live-transaction-code").performScrollTo().performTextInput("0427")
        val requests = bank.requests.toList()
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            compose.onNodeWithTag("live-transaction-code").assertTextContains("••••")
            assertEquals(requests, bank.requests.toList())
        }
        assertEquals(1, bank.requests.count { it.endsWith("submitTransaction") })
    }
    @Test fun pickerUpdatesPlatformAndSurvivesActivityRelaunch() {
        content { FirstUseNotice { true } }
        compose.onNodeWithTag("language-setting").performClick()
        compose.onNodeWithTag("language-pt").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("pt", AppCompatDelegate.getApplicationLocales()[0]?.language)
        compose.activityRule.scenario.recreate()
        compose.waitUntil(5_000) { activity.resources.configuration.locales[0].language == "pt" }
        compose.waitForIdle()
        assertEquals("pt", AppCompatDelegate.getApplicationLocales()[0]?.language)
    }
    @Test fun tokenRecoveryBranchesFitAllLanguagesAndTextSizesWithoutMutations() {
        var client by mutableStateOf<MobileBankClient?>(null)
        var store by mutableStateOf<NativeTokenScreenTest.Store?>(null)
        var revision by mutableIntStateOf(0)
        var scale by mutableFloatStateOf(1f)
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                key(revision) { client?.let { NativeTokenScreen(it, {}, store!!) } }
            }
        }
        val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            for (size in listOf(1f, 1.5f)) for (branch in listOf("restart", "linked", "confirm", "login")) {
                val bank = NativeTokenScreenTest.Bank().apply { enrolledStatus = branch in setOf("linked", "confirm") }
                val fixture = NativeTokenScreenTest.Store()
                val record = TokenRecord(TokenAccount("fake-user", "fake-customer", "fake-device"),
                    if (branch == "confirm") TokenPhase.CONFIRMING else TokenPhase.REQUESTING,
                    if (branch == "confirm") TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ") else null,
                    if (branch == "confirm") kotlinx.serialization.json.JsonPrimitive("fake-id") else null)
                if (branch != "login") fixture.value = record
                val bankClient = bank.client(fixture)
                fixture.value = record
                compose.runOnIdle { scale = size; store = fixture; client = bankClient; revision++ }
                val target = when (branch) { "restart" -> "native-token-enroll"; "confirm" -> "native-token-resume-confirm"; else -> "native-token-done" }
                compose.waitUntil(5000) { compose.onAllNodesWithTag(target).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithTag(target).performScrollTo().assertIsDisplayed().assertIsEnabled()
                if (branch == "restart") compose.onNodeWithText(displayContext.getString(R.string.nt_intro)).assertDoesNotExist()
                compose.onNodeWithText(displayContext.getString(R.string.nt_clear)).assertDoesNotExist()
                compose.onNodeWithText(displayContext.getString(R.string.nt_reconciled)).assertDoesNotExist()
                assertSame(record, fixture.value)
                assertEquals(if (branch == "restart") 3 else 2, bank.paths.size)
                assertTrue(bank.paths.none { it in setOf("TOTPEnroll", "TOTPEnrollmentConfirm", "TOTPDisable") })
                val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(folder, "$tag-token-recovery-$branch-$size.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    /** Uses actual device font size; run at 1.0 and 1.5 for native token layout review. */
    @Test fun nativeTokenStatesRenderInEveryLanguageWithoutStartingBankOperations() {
        val requests = mutableListOf<String>()
        val client = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"), DeviceIdentity("fake-device", "Pixel", "Google", "Android"), BankTransport { request ->
            requests += request.url
            BankHttpResponse(200, when {
                request.url.contains("getTemplateContractFilled") -> """{"Contract":"<p>Contrato bancario ficticio</p>"}"""
                request.url.endsWith("checkLiveProofStatus") -> """{"Code":"501","KeepChecking":false,"Message":"Verificación ficticia pendiente"}"""
                request.url.contains("initAnonymous") -> """{"Code":"0000","Data":{"Token":"fake-public"}}"""
                else -> """{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true,"customerId":"fake-customer","IsPersonalUser":true}}"""
            })
        })
        runBlocking { client.login("fake-user", "fake-password") }
        val owner = TokenAccount("fake-user", "fake-customer", "fake-device")
        val parameters = TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")
        val store = object : TokenStore {
            var value: TokenRecord? = null
            override fun read() = value
            override fun write(record: TokenRecord) { value = record }
            override fun clear() { value = null }
        }
        var screen by mutableStateOf(0)
        var signedOut by mutableStateOf(false)
        var proofChecks = 0
        var contractReads = 0
        content { key(screen) { if (screen > 0) NativeTokenScreen(if (signedOut) null else client, {}, store, onSignIn = {}) } }
        val fontScale = displayContext.resources.configuration.fontScale
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            for ((index, phase) in listOf(null, TokenPhase.PROOF, TokenPhase.ACTIVE, TokenPhase.CONFIRMING, null, TokenPhase.PROOF).withIndex()) {
                compose.runOnUiThread {
                    store.value = phase?.let { TokenRecord(owner, it, parameters, kotlinx.serialization.json.JsonPrimitive("fake-id")) }
                    signedOut = index == 4
                    screen++
                }
                if (phase == TokenPhase.PROOF) {
                    proofChecks++
                    compose.waitUntil(5_000) { compose.onAllNodesWithTag("native-token-proof-paused").fetchSemanticsNodes().isNotEmpty() }
                    compose.onNodeWithTag("native-token-proof-message").assertTextEquals("Verificación ficticia pendiente")
                }
                val target = when (index) { 0 -> "native-token-enroll"; 1 -> "native-token-check-proof"; 2 -> "native-token-active"; 3 -> "native-token-unknown"; 4 -> "native-token-signin"; else -> "native-token-check-proof" }
                compose.waitUntil(5_000) { compose.onAllNodesWithTag(target).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithTag(target).performScrollTo().assertIsDisplayed()
                if (index == 0) { compose.onNodeWithTag(target).assertIsEnabled(); contractReads++ }
                if (phase != null) compose.onNodeWithText(displayContext.getString(R.string.nt_intro)).assertDoesNotExist()
                compose.onNodeWithText(displayContext.getString(R.string.nt_reconciled)).assertDoesNotExist()
                compose.onNodeWithText(displayContext.getString(R.string.nt_clear)).assertDoesNotExist()
                if (phase == TokenPhase.CONFIRMING) {
                    compose.onNodeWithTag("native-token-done").performScrollTo().assertIsDisplayed().assertIsEnabled()
                    assertEquals(TokenPhase.CONFIRMING, store.value!!.phase)
                }
                val screenshot = compose.onRoot().captureToImage().asAndroidBitmap()
                val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
                java.io.File(folder, "$tag-native-token-$index-$fontScale.png").outputStream().use { screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                assertEquals(2 + proofChecks + contractReads, requests.size)
            }
        }
    }

    /** Run at system font_scale 1.0 and 1.5: dialogs use their own Android window density. */
    @Test fun tokenGuidanceRemainsReadableInEveryLanguageAtDeviceFontSize() {
        content { TokenBscNotice() }
        val fontScale = displayContext.resources.configuration.fontScale
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            compose.onNodeWithTag("token-bsc-help").performClick()
            compose.onNodeWithText(message(R.string.token_bsc_activation).resolve(displayContext)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText(message(R.string.token_bsc_code_help).resolve(displayContext)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("token-bsc-open-native").assertIsDisplayed()
            val screenshot = dialogScreenshot()
            val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
            java.io.File(folder, "$tag-token-$fontScale.png").outputStream().use { screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            compose.onNodeWithText(message(R.string.msg_back).resolve(displayContext)).performClick()
        }
    }

    @Test fun screensAndTermsRenderInAllLanguagesAtLargeFontSizes() {
        var page by mutableStateOf(0)
        val demo = BankRepository(MemoryPersistence()).snapshot()
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.5f)) {
                when (page) {
                    0 -> FirstUseNotice { true }
                    1 -> SmsSettingsScreen {}
                    2 -> AccountDetailScreen(demo, demo.accounts.first().id, false, {}, {}, {}, {}, {}, {})
                    else -> TransactionScreen(demo, demo.transactions.first().id, {})
                }
            }
        }
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            for (screen in 0..3) {
                compose.runOnUiThread { page = screen }
                compose.waitForIdle()
                compose.onRoot().assertExists()
                val screenshot = compose.onRoot().captureToImage().asAndroidBitmap()
                val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
                java.io.File(folder, "$tag-$screen.png").outputStream().use { screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
            compose.runOnUiThread { page = 0 }
            compose.onNodeWithTag("terms-open").performScrollTo().performClick()
            compose.onNodeWithTag("terms-return").performScrollTo().performClick()
        }
    }

    @Test fun visibleFailureRefreshesWithoutRepeatingItsRequest() {
        val bank = FakeBank(failLogin = true)
        bankScreen(bank)
        signIn()
        val failure = bankConnectionError(java.net.UnknownHostException())
        compose.waitUntil(5_000) { compose.onAllNodesWithText(failure.resolve(displayContext)).fetchSemanticsNodes().isNotEmpty() }
        val requests = bank.requests.toList()
        for (tag in AppLanguage.supported.keys) {
            language(tag)
            compose.waitUntil(5_000) { compose.onAllNodesWithText(failure.resolve(displayContext)).fetchSemanticsNodes().isNotEmpty() }
            assertEquals(requests, bank.requests.toList())
            val value = java.math.BigDecimal("92233720368547758.07123")
            val expected = "DOP " + java.text.NumberFormat.getNumberInstance(Locale.forLanguageTag(tag)).apply {
                minimumFractionDigits = 2; maximumFractionDigits = 5
            }.format(value)
            assertEquals(expected, decimalText(value, "DOP").resolve(displayContext))
        }
        compose.onNodeWithText(message(R.string.msg_got_it).resolve(displayContext)).performClick()
        language("de")
        compose.onNodeWithText(failure.resolve(displayContext)).assertDoesNotExist()
        assertEquals(requests, bank.requests.toList())
    }

    @Test fun externalAndroidLanguageSelectionUpdatesThePicker() {
        org.junit.Assume.assumeTrue(Build.VERSION.SDK_INT >= 33)
        content { FirstUseNotice { true } }
        compose.runOnUiThread {
            activity.getSystemService(LocaleManager::class.java).applicationLocales = android.os.LocaleList.forLanguageTags("fr")
        }
        compose.waitUntil(5_000) { displayContext.resources.configuration.locales[0].language == "fr" }
        compose.onNodeWithTag("language-setting").assertTextContains("Français", substring = true)
        language(null)
        compose.onNodeWithTag("language-setting").assertTextContains(message(R.string.follow_system).resolve(displayContext), substring = true)
    }

    @Test fun supportedUiStaysLeftToRightWithAnUnsupportedSystemLayout() {
        var direction: androidx.compose.ui.unit.LayoutDirection? = null
        content {
            CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl) {
                AppLanguageProvider {
                    val current = androidx.compose.ui.platform.LocalLayoutDirection.current
                    SideEffect { direction = current }
                    LocalizedText(message(R.string.language))
                }
            }
        }
        compose.waitUntil(5_000) { direction != null }
        assertEquals(androidx.compose.ui.unit.LayoutDirection.Ltr, direction)
    }

    private class FakeBank(val challenge: Boolean = false, val failLogin: Boolean = false) : BankTransport {
        val requests = CopyOnWriteArrayList<String>()
        fun client() = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"), DeviceIdentity("fake-device", "Pixel", "Google", "Android"), this)
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val path = java.net.URI(request.url).path
            requests += path
            if (failLogin) throw java.net.UnknownHostException("fake diagnostic")
            val result = when {
                path.endsWith("initAnonymous") -> """{"Code":"0000","Data":{"Token":"fake-anonymous"}}"""
                path.endsWith("/auth/api/auth/init/") && challenge -> """{"Code":"SEC-0001","Data":{"Token":"fake-provisional","__type":"QUESTIONS","__challengeId":"fake-question","__challengeContent":"Pregunta del banco sin traducir","ShowTokenMediaOption":false}}"""
                path.endsWith("/auth/api/auth/init/") -> """{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true}}"""
                path.endsWith("summary/summary/accounts") -> """[{"accountNumber":"00123456","alias":"Nombre del banco sin traducir","accountCurrency":"DOP","availableBalance":1000.01}]"""
                path.endsWith("getMyAccountsPayees") || path.endsWith("getAccountsThirdPartyPayees") || path.endsWith("getInterbankingPayees") -> """{"Accounts":[{"number":"00123456","currency":"DOP","alias":"Fake source","availableBalance":1000}],"Payees":[{"number":"00998877","currency":"DOP","alias":"Fake recipient","payeeType":"ACCOUNT"}]}"""
                path.endsWith("checkTransaction") -> {
                    val raw = BankProtocol.json.parseToJsonElement(request.body!!).let { it as kotlinx.serialization.json.JsonObject }
                    kotlinx.serialization.json.JsonObject(raw + BankProtocol.json.parseToJsonElement("""{"currencyFrom":"DOP","currencyTo":"DOP","taxAmountFrom":0,"taxAmountTo":0,"commissionAmount":0,"electronicTaxAmount":0,"electronicTaxPercent":0,"exchangeRate":1}""").let { it as kotlinx.serialization.json.JsonObject }).toString()
                }
                path.endsWith("submitTransaction") -> """{"Code":"SEC-0001","Data":{"__type":"SOFT_TOKEN","__challengeId":"fake-transfer-challenge","__challengeContent":"Código del banco","ShowTokenMediaOption":false}}"""
                path.endsWith("GetCustomerAllowedMedias") -> """{"Medias":[]}"""
                path.endsWith("creditcardsforactivateblock") -> """{"CreditCards":[]}"""
                path.endsWith("getVisaCreditCards") || path.endsWith("getCardListNonUI") -> "[]"
                else -> error("Unexpected fake route $path")
            }
            return BankHttpResponse(200, result)
        }
    }
    @Test fun nativeCardOperationReviewRetainsConsentAcrossLanguagesAndFontSizes() {
        val writes = mutableListOf<kotlinx.serialization.json.JsonObject>()
        var active = false
        fun json(text: String) = BankProtocol.json.parseToJsonElement(text)
        val service = LiveCardOperations(CardOperation.STATUS, { _, path, body, _ ->
            when (path.substringAfterLast('/')) {
                "creditcardsforactivateblock" -> json("""{"CreditCards":[{"id":"fake-id","number":"4000000000001234","currency":"DOP","action":"ACTIVATE|BLOCK","applyFor":"ACTIVATE|BLOCK","uses":[{"value":"LOCAL","description":"Uso ficticio","active":$active}]}]}""")
                "processactivateblock" -> { writes += body!!; active = true; json("""{"Code":"0000","Data":{}}""") }
                else -> error("Unexpected fake card route")
            }
        }, MemorySubmissionGuard())
        var fontScale by mutableStateOf(1f)
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                LiveCardOperationsScreen(service, {}, {})
            }
        }
        compose.onNodeWithTag("card-operation-card-0").performScrollTo().performClick()
        compose.onNodeWithTag("card-operation-use-0").performScrollTo().performClick()
        for (size in listOf(1f, 1.5f)) {
            compose.runOnUiThread { fontScale = size }
            for (tag in AppLanguage.supported.keys) {
                language(tag)
                compose.onNodeWithText(message(R.string.co_review).resolve(displayContext)).performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("card-operation-confirm").performScrollTo().assertIsDisplayed().assertIsEnabled()
                assertTrue("Locale and font changes must not submit the review", writes.isEmpty())
                val screenshot = compose.onRoot().captureToImage().asAndroidBitmap()
                val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
                java.io.File(folder, "$tag-card-operation-$size.png").outputStream().use { screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        compose.onNodeWithTag("card-operation-confirm").performClick()
        compose.onNodeWithTag("card-operation-completed").assertIsDisplayed()
        assertEquals(1, writes.size)
    }

    @Test fun nativeSetupAndTravelFieldsRenderAcrossLanguages() {
        var page by mutableStateOf(0)
        var fontScale by mutableStateOf(1f)
        val service = LiveCardOperations(CardOperation.TRAVEL, { _, path, _, _ ->
            BankProtocol.json.parseToJsonElement(when (path.substringAfterLast('/')) {
                "creditcardsfortravel" -> """{"CreditCards":[{"id":"fake-id","number":"4000000000001234","currency":"DOP","applyFor":"TRAVEL"}]}"""
                "getCountries" -> """[{"ID":12,"iscode2":"XX","description":"País ficticio"}]"""
                else -> error("Rendering must not submit requests")
            })
        }, MemorySubmissionGuard())
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                key(page) {
                    if (page == 2) LiveCardOperationsScreen(service, {}, {})
                    else Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) { Page(message(R.string.msg_access_the_bank)) {
                        LoginSetupFields(page == 0, if (page == 1) (1..5).map { kotlinx.serialization.json.JsonPrimitive("Pregunta ficticia $it") } else emptyList(), false, {}, { _, _ -> error("Unexpected write") }, { error("Unexpected write") })
                    } }
                }
            }
        }
        for (size in listOf(1f, 1.5f)) {
            compose.runOnUiThread { fontScale = size }
            for (screen in 0..2) {
                compose.runOnUiThread { page = screen }
                if (screen == 2) compose.onNodeWithTag("card-operation-card-0").performScrollTo().performClick()
                for (tag in AppLanguage.supported.keys) {
                    language(tag)
                    val button = when (screen) { 0 -> "login-setup-submit"; 1 -> "login-setup-review"; else -> "card-operation-add-destination" }
                    compose.onNodeWithTag(button).performScrollTo().assertIsDisplayed()
                    if (screen < 2) compose.onNodeWithTag(button).assertIsNotEnabled()
                    val screenshot = compose.onRoot().captureToImage().asAndroidBitmap()
                    val folder = java.io.File(activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
                    java.io.File(folder, "$tag-native-form-$screen-$size.png").outputStream().use { screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        }
    }

}
