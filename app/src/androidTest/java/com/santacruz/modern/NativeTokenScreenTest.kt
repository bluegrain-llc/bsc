package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import com.santacruz.modern.network.*
import com.santacruz.modern.security.*
import com.santacruz.modern.ui.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** All identities, seeds and transport replies are fixtures. Never invokes real enrollment. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class NativeTokenScreenTest {
    private lateinit var autofillTree: androidx.compose.ui.autofill.AutofillTree
    private var proofLaunch: (String) -> Unit = {}
    @androidx.compose.runtime.Composable
    private fun SpanishFixture(content: @androidx.compose.runtime.Composable () -> Unit) {
        autofillTree = androidx.compose.ui.platform.LocalAutofillTree.current
        val host = androidx.compose.ui.platform.LocalContext.current
        val locale = java.util.Locale.forLanguageTag("es")
        val configuration = android.content.res.Configuration(host.resources.configuration).apply { setLocale(locale) }
        val context = androidx.compose.runtime.remember(host) { host.createConfigurationContext(configuration) }
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalContext provides context,
            androidx.compose.ui.platform.LocalConfiguration provides configuration,
            com.santacruz.modern.i18n.LocalAppLocale provides locale,
            LocalTokenProofLauncher provides { url -> proofLaunch(url) },
        ) { SantaCruzTheme(content = content) }
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    internal class Store : TokenStore {
        var value: TokenRecord? = null
        override fun read() = value
        override fun write(record: TokenRecord) { value = record }
        override fun clear() { value = null }
    }
    internal class Bank(val failConfirm: Boolean = false, val rejectEnroll: Boolean = false, val challengeEnroll: Boolean = false, val challengeType: String = "SMS", val listenerReady: (() -> Unit)? = null, val failDisable: Boolean = false, val personal: Boolean = true) : BankTransport {
        val paths = mutableListOf<String>()
        var enrollmentGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
        var approved = false
        var proofResponse: String? = null
        var proofFailure = false
        var completeChallenge = false
        var enrolledStatus: Boolean? = null
        val bodies = mutableListOf<JsonObject>()
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val path = java.net.URI(request.url).path.substringAfterLast('/'); paths += path
            request.body?.let { bodies += BankProtocol.json.parseToJsonElement(it).jsonObject }
            if (path in setOf("TOTPEnroll", "askToken", "TOTPEnrollmentConfirm")) listenerReady?.invoke()
            if (path == "TOTPEnroll") enrollmentGate?.await()
            val body = when {
                request.url.contains("initAnonymous") -> """{"Code":"0000","Data":{"Token":"fake-public"}}"""
                request.url.contains("/auth/api/auth/init/") -> """{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true,"customerId":"fake-customer","IsPersonalUser":$personal,"hasTotpEnrolled":$enrolledStatus}}"""
                path == "getTemplateContractFilled" -> """{"Contract":"&amp;lt;style&amp;gt;p { padding-inline-start: 8px; }&amp;lt;/style&amp;gt;&amp;lt;p&amp;gt;Contrato bancario ficticio sin traducir&amp;lt;/p&amp;gt;"}"""
                path == "GetCustomerAllowedMedias" -> """{"Medias":[{"ShortName":"SMS","Label":"&lt;b&gt;SMS ficticio&lt;/b&gt;","ContactInfos":[]}]}"""
                path == "askToken" -> """{"__challengeId":"fake-delivered"}"""
                path == "TOTPEnroll" && challengeEnroll && !(completeChallenge && request.body?.contains("challenge") == true) -> """{"Code":"SEC-0001","Message":"<style>p { padding-inline-start: 8px; }</style><p>Verifica tu identidad</p>","Data":{"__type":"$challengeType","__challengeId":"fake-code","__challengeContent":"&amp;lt;b&amp;gt;Código enviado al teléfono ficticio&amp;lt;/b&amp;gt;"}}"""
                path == "TOTPEnroll" && rejectEnroll -> """{"Code":"BANK_REJECTED","Message":"&lt;p&gt;Mensaje del banco sin traducir&lt;/p&gt;"}"""
                path == "TOTPEnroll" -> """{"secretB32":"GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ","totpId":"fake-id","requiresLiveProof":true,"liveProofLink":"https://verify.bank.example/fake"}"""
                path == "checkLiveProofStatus" -> {
                    if (proofFailure) throw java.io.IOException("Fake proof timeout")
                    proofResponse ?: if (approved) """{"Code":"200"}""" else """{"Code":"204","KeepChecking":false}"""
                }
                path == "TOTPEnrollmentConfirm" -> { if (failConfirm) throw java.io.IOException("Fake timeout"); """{"Code":"0000","Data":{}}""" }
                path == "TOTPDisable" -> { if (failDisable) throw java.io.IOException("Fictional revoke timeout"); """{"Code":"0000","Data":{}}""" }
                else -> error("Unexpected fake route $path")
            }
            return BankHttpResponse(200, body)
        }
        fun client(store: TokenStore? = null) = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"), DeviceIdentity("fake-device", "Pixel", "Google", "Android"), this,
            tokenRecoveryMarker = { store?.read()?.let { it.localId to it.phase } }).also {
            runBlocking { it.login("fake-user", "fake-password") }
        }
    }
    private fun waitFor(tag: String) = compose.waitUntil(8000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun begin(bank: Bank, store: Store, expectedTag: String = "native-token-proof", consent: SmsConsentSession? = null) {
        val client = bank.client()
        compose.setContent { CompositionLocalProvider(LocalSmsConsent provides consent) { SpanishFixture { NativeTokenScreen(client, {}, store) } } }
        waitFor("native-token-contract-text")
        compose.onNodeWithText("Contrato bancario ficticio sin traducir").assertExists()
        compose.onNodeWithTag("native-token-consent").assertDoesNotExist()
        compose.onNodeWithTag("native-token-read-contract").assertDoesNotExist()
        assertFalse(bank.paths.contains("TOTPEnroll"))
        compose.onNodeWithTag("native-token-enroll").performScrollTo().performClick()
        waitFor(expectedTag)
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
        compose.onNodeWithTag("native-token-code").assertDoesNotExist()
        compose.onNodeWithTag("native-token-active").assertDoesNotExist()
    }
    @Test fun contractConsentAndBankProofPrecedeActiveCompletion() {
        val bank = Bank(); val store = Store(); begin(bank, store)
        compose.onNodeWithTag("native-token-check-proof").performScrollTo().performClick()
        compose.waitForIdle(); assertFalse(bank.paths.contains("TOTPEnrollmentConfirm"))
        bank.approved = true
        compose.onNodeWithTag("native-token-check-proof").performScrollTo().performClick()
        waitFor("native-token-active")
        assertEquals(TokenPhase.ACTIVE, store.value!!.phase)
        assertEquals(1, bank.paths.count { it == "TOTPEnrollmentConfirm" })
        compose.onNodeWithTag("native-token-disable").assertDoesNotExist()
        compose.onNodeWithTag("native-token-code").assertDoesNotExist()
        compose.onNodeWithTag("native-token-done").performScrollTo().assertIsDisplayed()
        assertFalse(bank.paths.contains("TOTPDisable"))
    }
    @Test fun systemBackFromContractDeclinesWithoutEnrollment() {
        val bank = Bank(); val store = Store(); var closed = false
        val client = bank.client()
        compose.setContent { SpanishFixture { NativeTokenScreen(client, { closed = true }, store) } }
        waitFor("native-token-contract-text")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        assertTrue(closed)
        assertFalse(bank.paths.contains("TOTPEnroll"))
        assertNull(store.value)
    }
    @Test fun identityPageOpensOnceAndReturnChecksBeforePollingInterval() {
        var opened = 0
        proofLaunch = { url -> assertEquals("https://verify.bank.example/fake", url); opened++ }
        val bank = Bank(); val store = Store(); begin(bank, store)
        compose.runOnIdle { assertEquals(1, opened) }
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        bank.approved = true
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("native-token-active").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, opened)
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
        assertEquals(1, bank.paths.count { it == "TOTPEnrollmentConfirm" })
    }
    @Test fun failedAutomaticIdentityLaunchKeepsExplicitRetryWithoutReenrollment() {
        var opened = 0
        proofLaunch = { opened++; throw android.content.ActivityNotFoundException() }
        val bank = Bank(); begin(bank, Store())
        compose.onNodeWithText("Entendido").performClick()
        compose.onNodeWithTag("native-token-open-proof").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(2, opened) }
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
        assertFalse(bank.paths.contains("TOTPEnrollmentConfirm"))
    }
    @Test fun disagreeLeavesWithoutEnrollment() {
        val bank = Bank(); val store = Store(); var closed = false
        val client = bank.client()
        compose.setContent { SpanishFixture { NativeTokenScreen(client, { closed = true }, store) } }
        waitFor("native-token-disagree")
        compose.onNodeWithTag("native-token-disagree").performScrollTo().performClick()
        assertTrue(closed); assertNull(store.value)
        assertFalse(bank.paths.contains("TOTPEnroll"))
    }
    @Test fun expiredSessionAtEntryClosesPrivateFlowWithoutLoopingSignInOrChangingRecoveryState() {
        var now = 0L
        val bank = Bank()
        val client = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android"), bank, monotonicMillis = { now })
        runBlocking { client.login("fake-user", "fake-password") }
        now = 31 * 60_000L
        val store = Store().apply { value = TokenRecord(TokenAccount("fake-user", "fake-customer", "fake-device"), TokenPhase.CONFIRMING) }
        val record = store.value
        var signIns = 0
        var closures = 0
        compose.setContent { SpanishFixture { NativeTokenScreen(client, {}, store,
            onSignIn = { signIns++ }, onSessionFailure = { closures++ }) } }
        compose.waitUntil(5000) { closures == 1 }
        compose.runOnIdle { assertEquals(0, signIns); assertSame(record, store.value) }
        assertFalse(bank.paths.contains("TOTPEnroll"))
    }
    @Test fun bankStoppedProofShowsReasonAndExplicitRecheckCanActivate() {
        val bank = Bank().apply { proofResponse = """{"Code":"501","KeepChecking":false,"Message":"&lt;p&gt;Verificación ficticia pendiente&lt;/p&gt;"}""" }
        val store = Store(); begin(bank, store)
        compose.onNodeWithTag("native-token-check-proof").performScrollTo().performClick()
        waitFor("native-token-proof-message")
        compose.onNodeWithTag("native-token-proof-message").assertTextEquals("Verificación ficticia pendiente")
        compose.onNodeWithTag("native-token-proof-paused").assertExists()
        compose.onNodeWithTag("native-token-code").assertDoesNotExist()
        bank.proofResponse = null; bank.approved = true
        compose.onNodeWithTag("native-token-check-proof").performScrollTo().performClick()
        waitFor("native-token-active")
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
        assertEquals(1, bank.paths.count { it == "TOTPEnrollmentConfirm" })
    }
    @Test fun explicitProofRetryRestartsPollingAfterReadFailure() {
        val bank = Bank().apply { proofFailure = true }; val store = Store(); begin(bank, store)
        compose.onNodeWithTag("native-token-check-proof").performScrollTo().performClick()
        waitFor("native-token-proof-paused")
        compose.onNodeWithText("Entendido").performClick()
        bank.proofFailure = false; bank.proofResponse = """{"Code":"204","KeepChecking":true}"""
        compose.onNodeWithTag("native-token-check-proof").performScrollTo().performClick()
        compose.waitForIdle()
        bank.proofResponse = null; bank.approved = true
        compose.mainClock.advanceTimeBy(10_000)
        compose.waitUntil(15_000) { compose.onAllNodesWithTag("native-token-active").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
        assertEquals(1, bank.paths.count { it == "TOTPEnrollmentConfirm" })
    }
    @Test fun enrollmentChallengeDeliveryThenBrowserReturnConfirmsOnlyAfterBankApproval() {
        val bank = Bank(challengeEnroll = true).apply { completeChallenge = true }; val store = Store()
        begin(bank, store, "native-token-answer")
        waitFor("native-token-token-send-SMS")
        assertFalse(bank.paths.contains("askToken"))
        compose.onNodeWithTag("native-token-resend").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(1, bank.paths.count { it == "askToken" })
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
        compose.onNodeWithTag("native-token-answer").performScrollTo().performTextInput("042719")
        compose.onNodeWithTag("native-token-answer-submit").performScrollTo().performClick()
        waitFor("native-token-proof")
        val replay = bank.bodies.single { it.containsKey("challenge") }
        assertEquals("fake-delivered", replay["challenge"]!!.jsonObject["__challengeId"]!!.jsonPrimitive.content)
        assertEquals("042719", replay["challenge"]!!.jsonObject["__answerChallengeId"]!!.jsonPrimitive.content)
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        bank.approved = true
        assertFalse(bank.paths.contains("TOTPEnrollmentConfirm"))
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitUntil(15_000) { compose.onAllNodesWithTag("native-token-active").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(2, bank.paths.count { it == "TOTPEnroll" })
        assertEquals(1, bank.paths.count { it == "TOTPEnrollmentConfirm" })
    }
    @Test fun challengeArrivingWhilePausedLoadsDeliveryMediaAfterResume() {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val bank = Bank(challengeEnroll = true, challengeType = "CHALLENGE-TOKEN").apply { enrollmentGate = gate }
        val store = Store()
        val client = bank.client()
        val owner = object : androidx.lifecycle.LifecycleOwner {
            override val lifecycle = androidx.lifecycle.LifecycleRegistry(this)
        }
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.setContent { CompositionLocalProvider(androidx.lifecycle.compose.LocalLifecycleOwner provides owner) {
            SpanishFixture { NativeTokenScreen(client, {}, store) }
        } }
        waitFor("native-token-contract-text")
        compose.onNodeWithTag("native-token-enroll").performScrollTo().performClick()
        compose.waitUntil(30_000) { bank.paths.contains("TOTPEnroll") }
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.STARTED }
        gate.complete(Unit)
        waitFor("native-token-answer")
        assertFalse(bank.paths.contains("GetCustomerAllowedMedias"))
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        waitFor("native-token-token-send-SMS")
        compose.waitUntil(30_000) { bank.paths.count { it == "askToken" } == 1 }
        compose.waitForIdle()
        val reads = bank.paths.count { it == "GetCustomerAllowedMedias" }
        assertTrue(reads > 0) // Delivery may also perform its required fresh eligibility read.
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.STARTED }
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        assertEquals(reads, bank.paths.count { it == "GetCustomerAllowedMedias" })
        assertEquals(1, bank.paths.count { it == "askToken" })
    }

    @Test fun uncertainConfirmationShowsRecoveryAndNeverDisplaysAnActiveCode() {
        val bank = Bank(true); val store = Store(); begin(bank, store)
        bank.approved = true
        compose.onNodeWithTag("native-token-check-proof").performScrollTo().performClick()
        waitFor("native-token-unknown")
        compose.onNodeWithTag("native-token-code").assertDoesNotExist()
        compose.onNodeWithTag("native-token-active").assertDoesNotExist()
        assertEquals(TokenPhase.CONFIRMING, store.value!!.phase)
        assertEquals(1, bank.paths.count { it == "TOTPEnrollmentConfirm" })
    }
    @Test fun reopeningPendingProofChecksTheBankAndActivatesWithoutDeletingOrReenrolling() {
        val bank = Bank().apply { approved = true }
        val store = Store().apply { value = TokenRecord(
            TokenAccount("fake-user", "fake-customer", "fake-device"), TokenPhase.PROOF,
            TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"), JsonPrimitive("fake-id")) }
        val original = store.value!!
        val client = bank.client()
        compose.setContent { SpanishFixture { NativeTokenScreen(client, {}, store) } }
        waitFor("native-token-active")
        assertEquals(1, bank.paths.count { it == "checkLiveProofStatus" })
        assertEquals(1, bank.paths.count { it == "TOTPEnrollmentConfirm" })
        assertFalse(bank.paths.contains("TOTPEnroll"))
        assertFalse(bank.paths.contains("TOTPDisable"))
        assertEquals(original.localId, store.value!!.localId)
        assertEquals(TokenPhase.ACTIVE, store.value!!.phase)
        compose.onAllNodes(isToggleable()).assertCountEquals(0)
    }
    @Test fun reopenedUnknownOutcomeKeepsRecordAndOffersNoUnlinkDeclarationOrDeletion() {
        val bank = Bank()
        val client = bank.client()
        val store = activeStore().apply { value = value!!.withPhase(TokenPhase.CONFIRMING) }
        val original = store.value
        var closed = false
        compose.setContent { SpanishFixture { NativeTokenScreen(client, { closed = true }, store) } }
        waitFor("native-token-unknown")
        compose.onAllNodes(isToggleable()).assertCountEquals(0)
        compose.onNodeWithTag("native-token-enroll").assertDoesNotExist()
        compose.onNodeWithTag("native-token-check-proof").assertDoesNotExist()
        compose.onNodeWithTag("native-token-disable").assertDoesNotExist()
        compose.onNodeWithText("Configura Token BSC", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("native-token-done").performScrollTo().performClick()
        assertTrue(closed)
        assertSame(original, store.value)
        assertEquals(2, bank.paths.size) // Only the explicit fixture login.
    }
    @Test fun bankAbsenceReopensContractButKeepsTheOldAttemptUntilRenewedConsent() {
        val bank = Bank().apply { enrolledStatus = false }
        val store = Store().apply { value = TokenRecord(TokenAccount("fake-user", "fake-customer", "fake-device"), TokenPhase.REQUESTING) }
        val original = store.value!!
        val client = bank.client(store)
        compose.setContent { SpanishFixture { NativeTokenScreen(client, {}, store) } }
        waitFor("native-token-enroll")
        compose.onNodeWithTag("native-token-bank-not-enrolled").assertExists()
        assertSame(original, store.value)
        assertFalse(bank.paths.contains("TOTPEnroll"))
        compose.onAllNodes(isToggleable()).assertCountEquals(0)
        compose.onNodeWithTag("native-token-enroll").performScrollTo().performClick()
        waitFor("native-token-proof")
        assertNotEquals(original.localId, store.value!!.localId)
        assertEquals(TokenPhase.PROOF, store.value!!.phase)
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
        assertFalse(bank.paths.contains("TOTPDisable"))
    }
    @Test fun existingBankEnrollmentExplainsTheRequiredNextStepsWithoutChangingIt() {
        val bank = Bank().apply { enrolledStatus = true }
        val store = Store().apply { value = TokenRecord(TokenAccount("fake-user", "fake-customer", "fake-device"), TokenPhase.REQUESTING) }
        val original = store.value
        val client = bank.client(store)
        compose.setContent { SpanishFixture { NativeTokenScreen(client, {}, store) } }
        waitFor("native-token-unknown")
        compose.onNodeWithTag("native-token-unknown").assertTextContains("canales oficiales", substring = true)
        compose.onNodeWithTag("native-token-enroll").assertDoesNotExist()
        compose.onNodeWithTag("native-token-resume-confirm").assertDoesNotExist()
        assertSame(original, store.value)
        assertEquals(2, bank.paths.size)
    }
    @Test fun savedEnrollmentIsConfirmedOnlyAfterTheOwnerTapsFollowingFreshLogin() {
        val bank = Bank().apply { enrolledStatus = true }
        val store = Store().apply { value = TokenRecord(TokenAccount("fake-user", "fake-customer", "fake-device"), TokenPhase.CONFIRMING,
            TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"), JsonPrimitive("fake-id")) }
        val original = store.value!!
        val client = bank.client(store)
        compose.setContent { SpanishFixture { NativeTokenScreen(client, {}, store) } }
        waitFor("native-token-resume-confirm")
        assertFalse(bank.paths.contains("TOTPEnrollmentConfirm"))
        assertSame(original, store.value)
        compose.onNodeWithTag("native-token-resume-confirm").performScrollTo().performClick()
        waitFor("native-token-active")
        assertEquals(1, bank.paths.count { it == "TOTPEnrollmentConfirm" })
        assertFalse(bank.paths.contains("TOTPEnroll"))
        assertFalse(bank.paths.contains("checkLiveProofStatus"))
        assertSame(original.parameters, store.value!!.parameters)
        assertEquals(original.totpId, store.value!!.totpId)
    }
    @Test fun failedSeedlessSetupNeedsANewLoginBeforeItCanReopenTheContract() {
        val bank = Bank(rejectEnroll = true).apply { enrolledStatus = false }
        val store = Store()
        val client = bank.client(store)
        var revision by mutableIntStateOf(0)
        compose.setContent { SpanishFixture { key(revision) { NativeTokenScreen(client, {}, store) } } }
        waitFor("native-token-enroll")
        compose.onNodeWithTag("native-token-enroll").performScrollTo().performClick()
        waitFor("native-token-unknown")
        compose.onNodeWithText("Entendido").performClick()
        compose.onNodeWithTag("native-token-unknown").assertTextContains("cierra sesión", substring = true)
        compose.onNodeWithTag("native-token-enroll").assertDoesNotExist()
        val interrupted = store.value
        runBlocking { client.login("fake-user", "fake-password") }
        compose.runOnIdle { revision++ }
        waitFor("native-token-enroll")
        compose.onNodeWithTag("native-token-bank-not-enrolled").assertExists()
        assertSame(interrupted, store.value)
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
    }
    @Test fun bankRejectionMessageIsPreservedAndEnrollmentIsNotRepeated() {
        val bank = Bank(rejectEnroll = true); val store = Store()
        begin(bank, store, "native-token-unknown")
        compose.onNodeWithText("Mensaje del banco sin traducir", substring = true).assertExists()
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
        assertEquals(TokenPhase.REQUESTING, store.value!!.phase)
        compose.onNodeWithTag("native-token-code").assertDoesNotExist()
    }
    @Test fun mainTokenChallengeAndDeliveryLabelsRenderWithoutHtml() {
        val bank = Bank(challengeEnroll = true); val store = Store()
        begin(bank, store, "native-token-answer")
        compose.onNodeWithText("Verifica tu identidad").assertExists()
        compose.onNodeWithText("padding-inline-start", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Código enviado al teléfono ficticio").assertExists()
        waitFor("native-token-token-send-SMS")
        compose.onNodeWithTag("native-token-token-send-SMS").performScrollTo().assertIsDisplayed()
        assertEquals(TokenPhase.CHALLENGE, store.value!!.phase)
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
        assertFalse(bank.paths.contains("askToken"))
    }
    @Test fun nativeTokenSmsAutofillStillRequiresVerify() {
        val bank = Bank(challengeEnroll = true); val store = Store()
        begin(bank, store, "native-token-answer")
        compose.waitUntil(5000) { autofillTree.children.isNotEmpty() }
        compose.runOnIdle { autofillTree.children.values.single().onFill!!("042719") }
        compose.waitForIdle()
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
        compose.onNodeWithTag("native-token-answer-submit").performScrollTo().performClick()
        compose.waitUntil(5000) { bank.paths.count { it == "TOTPEnroll" } == 2 }
        compose.waitForIdle()
        assertEquals(2, bank.paths.count { it == "TOTPEnroll" })
    }

    @Test fun genericSmsActivationStartsListenerBeforeDeliveryAndSubmitsApprovedMessageOnce() {
        var starts = 0
        val consent = SmsConsentSession(compose.activity) { starts++ }.apply { enabled = true }
        val bank = Bank(challengeEnroll = true, challengeType = "CHALLENGE-TOKEN",
            listenerReady = { assertTrue(consent.listening) }).apply { completeChallenge = true }
        val store = Store()
        begin(bank, store, "native-token-answer", consent)
        compose.waitUntil(8000) { bank.paths.count { it == "askToken" } == 1 && consent.target != null }
        compose.runOnIdle {
            consent.pendingTarget = consent.target
            consent.receive("Banco Santa Cruz: código 042719")
        }
        waitFor("native-token-proof")
        assertEquals(2, bank.paths.count { it == "TOTPEnroll" })
        assertEquals(1, bank.paths.count { it == "askToken" })
        assertTrue(starts >= 2)
        compose.runOnIdle { consent.receive("Banco Santa Cruz: código 042719") }
        assertEquals(2, bank.paths.count { it == "TOTPEnroll" })
    }

    @Test fun deniedConsentAndManualTypingCannotSubmitOrOverwriteActivation() {
        val consent = SmsConsentSession(compose.activity) {}.apply { enabled = true }
        val bank = Bank(challengeEnroll = true).apply { completeChallenge = true }
        begin(bank, Store(), "native-token-answer", consent)
        compose.waitUntil(8000) { consent.target != null }
        compose.runOnIdle { consent.pendingTarget = consent.target; consent.receive(null) }
        compose.onNodeWithTag("native-token-answer").performScrollTo().performTextInput("654321")
        compose.runOnIdle { consent.pendingTarget = consent.target; consent.receive("Banco Santa Cruz: código 042719") }
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
        assertFalse(bank.paths.contains("askToken"))
        compose.onNodeWithTag("native-token-answer-submit").performScrollTo().performClick()
        waitFor("native-token-proof")
        val submitted = bank.bodies.single { it.containsKey("challenge") }["challenge"]!!.jsonObject
        assertEquals("654321", submitted["__answerChallengeId"]!!.jsonPrimitive.content)
    }

    @Test fun earlyActivationSmsWaitsForItsFieldAndResendInvalidatesAnOpenPrompt() {
        val consent = SmsConsentSession(compose.activity) {}.apply { enabled = true }
        var queued = false
        val bank = Bank(challengeEnroll = true, challengeType = "CHALLENGE-TOKEN", listenerReady = {
            if (!queued) { queued = true; consent.queueConsent(android.content.Intent("fictional-consent")) }
        }).apply { completeChallenge = true }
        begin(bank, Store(), "native-token-answer", consent)
        // The enrollment listener's early message belongs to the initial request. A subsequent
        // explicit delivery starts a different attempt and must discard it.
        compose.waitUntil(8000) { consent.target != null && bank.paths.count { it == "askToken" } == 1 }
        compose.runOnIdle {
            assertNull(consent.takePendingConsent())
            consent.queueConsent(android.content.Intent("fictional-consent"))
            assertNotNull(consent.takePendingConsent())
        }
        compose.onNodeWithTag("native-token-resend").performScrollTo().performClick()
        compose.waitUntil(8000) { bank.paths.count { it == "askToken" } == 2 && consent.target != null }
        compose.runOnIdle { consent.receive("Banco Santa Cruz: código 042719") }
        assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
    }

    @Test fun rejectedActivationStopsAutomaticDeliveryAndContinuation() {
        val consent = SmsConsentSession(compose.activity) {}.apply { enabled = true }
        val bank = Bank(challengeEnroll = true, challengeType = "CHALLENGE-TOKEN")
        begin(bank, Store(), "native-token-answer", consent)
        compose.waitUntil(8000) { consent.target != null && bank.paths.count { it == "askToken" } == 1 }
        val previous = consent.target
        compose.runOnIdle { consent.pendingTarget = consent.target; consent.receive("Banco Santa Cruz: código 042719") }
        compose.waitUntil(8000) { bank.paths.count { it == "TOTPEnroll" } == 2 && consent.target != null && consent.target !== previous }
        compose.runOnIdle { consent.pendingTarget = consent.target; consent.receive("Banco Santa Cruz: código 123456") }
        compose.waitForIdle()
        assertEquals(2, bank.paths.count { it == "TOTPEnroll" })
        assertEquals(1, bank.paths.count { it == "askToken" })
        compose.onNodeWithTag("native-token-answer-submit").assertExists()
    }

    @Test fun contractAgreementWaitsForReadableTermsToReachTheirEnd() {
        var accepted = 0
        val contract = (1..80).joinToString("\n") { "Cláusula bancaria ficticia $it." }
        compose.setContent { SpanishFixture { Page("Token BSC") {
            TokenActivationContract(contract, false, { accepted++ }, {})
        } } }
        compose.onNodeWithTag("native-token-enroll").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("native-token-contract-scroll").performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) { it(0f, 100000f) }
        compose.onNodeWithTag("native-token-enroll").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1, accepted) }
    }

    private fun activeStore() = Store().apply {
        value = TokenRecord(TokenAccount("fake-user", "fake-customer", "fake-device"), TokenPhase.ACTIVE,
            TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"))
    }

    @Test fun activeCompletionHasDoneWithoutSetupCodeOrRevocationActions() {
        val bank = Bank(); val client = bank.client(); val store = activeStore()
        var closed = false
        compose.setContent { SpanishFixture { NativeTokenScreen(client, { closed = true }, store) } }
        waitFor("native-token-active")
        compose.onNodeWithTag("native-token-enroll").assertDoesNotExist()
        compose.onNodeWithTag("native-token-code").assertDoesNotExist()
        compose.onNodeWithTag("native-token-copy").assertDoesNotExist()
        compose.onNodeWithTag("native-token-disable").assertDoesNotExist()
        compose.onNodeWithTag("native-token-done").performScrollTo().performClick()
        assertTrue(closed)
        assertFalse(bank.paths.contains("TOTPEnroll"))
    }

    @Test fun signedOutActiveTokenShowsStatusAndSignInForRevocationWithoutExposingCode() {
        val store = activeStore()
        var signIns = 0
        compose.setContent { SpanishFixture { NativeTokenScreen(null, {}, store,
            management = true, onSignIn = { signIns++ }) } }
        waitFor("native-token-active")
        compose.onNodeWithTag("native-token-code").assertDoesNotExist()
        compose.onNodeWithTag("native-token-unlock").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, signIns) }
        compose.onNodeWithTag("native-token-signin").performScrollTo().performClick()
        assertEquals(1, signIns)
        assertEquals(TokenPhase.ACTIVE, store.value!!.phase)
    }

    @Test fun settingsRevocationRequiresConfirmationAndShowsRevokedWithoutRestartingSetup() {
        val bank = Bank(); val client = bank.client(); val store = activeStore()
        var closed = false
        compose.setContent { SpanishFixture { NativeTokenScreen(client, { closed = true }, store, management = true) } }
        waitFor("native-token-disable-confirm")
        assertFalse(bank.paths.contains("TOTPDisable"))
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithTag("native-token-active").assertExists()
        compose.onNodeWithTag("native-token-code").assertDoesNotExist()
        compose.onNodeWithTag("native-token-disable").performScrollTo().performClick()
        compose.onNodeWithTag("native-token-disable-confirm").performClick()
        waitFor("native-token-revoked")
        assertNull(store.value)
        assertEquals(1, bank.paths.count { it == "TOTPDisable" })
        assertFalse(bank.paths.contains("getTemplateContractFilled"))
        assertFalse(bank.paths.contains("TOTPEnroll"))
        compose.onNodeWithTag("native-token-done").performScrollTo().performClick()
        assertTrue(closed)
    }
    @Test fun uncertainSettingsRevocationRetainsRecoveryAndNeverClaimsRevoked() {
        val bank = Bank(failDisable = true); val client = bank.client(); val store = activeStore()
        compose.setContent { SpanishFixture { NativeTokenScreen(client, {}, store, management = true) } }
        waitFor("native-token-disable-confirm")
        compose.onNodeWithTag("native-token-disable-confirm").performClick()
        waitFor("native-token-unknown")
        compose.onNodeWithTag("native-token-revoked").assertDoesNotExist()
        compose.onNodeWithTag("native-token-active").assertDoesNotExist()
        compose.onNodeWithTag("native-token-enroll").assertDoesNotExist()
        assertEquals(TokenPhase.DISABLING, store.value!!.phase)
        assertEquals(1, bank.paths.count { it == "TOTPDisable" })
        assertFalse(bank.paths.contains("getTemplateContractFilled"))
    }

    @Test fun authenticatedIneligibleAccountDoesNotLoopSignInOrClaimActivation() {
        val bank = Bank(personal = false); val client = bank.client()
        var signIns = 0
        compose.setContent { SpanishFixture { NativeTokenScreen(client, {}, Store(), onSignIn = { signIns++ }) } }
        waitFor("native-token-ineligible")
        compose.runOnIdle { assertEquals(0, signIns) }
        compose.onNodeWithTag("native-token-signin").assertDoesNotExist()
        compose.onNodeWithTag("native-token-active").assertDoesNotExist()
        compose.onNodeWithTag("native-token-enroll").assertDoesNotExist()
        assertFalse(bank.paths.contains("getTemplateContractFilled"))
    }

}
