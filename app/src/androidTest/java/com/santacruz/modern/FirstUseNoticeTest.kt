package com.santacruz.modern

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.ui.TermsAcceptanceStore
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class FirstUseNoticeTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var scenario: ActivityScenario<MainActivity>
    @Before fun reset() {
        context.getSharedPreferences("santacruz_terms", 0).edit().clear().commit()
        context.getSharedPreferences("santacruz_sms_settings", 0).edit().clear().commit()
        context.getSharedPreferences("santacruz_demo", 0).edit().clear().commit()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { com.santacruz.modern.i18n.AppLanguage.set("es") }
        compose.waitForIdle()
    }
    @After fun close() { if (this::scenario.isInitialized) scenario.close() }
    private fun waitFor(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForBankEntry() = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag("live-login-entry").fetchSemanticsNodes().isNotEmpty() ||
            compose.onAllNodesWithText(context.createConfigurationContext(android.content.res.Configuration(context.resources.configuration).apply { setLocale(java.util.Locale.forLanguageTag("es")) }).getString(R.string.msg_bank_configuration_missing)).fetchSemanticsNodes().isNotEmpty() ||
            compose.onAllNodesWithText(context.createConfigurationContext(android.content.res.Configuration(context.resources.configuration).apply { setLocale(java.util.Locale.forLanguageTag("es")) }).getString(R.string.msg_we_could_not_prepare_the_connection_reopen_the_app)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun bankingStaysBlockedUntilTermsOpenedAndExplicitlyAcceptedThenAcceptancePersists() {
        waitFor("terms-open")
        compose.onNodeWithText("Esta no es una app oficial del banco").assertExists()
        compose.onNodeWithTag("welcome-enter").assertDoesNotExist()
        compose.onNodeWithTag("terms-agree").assertIsNotEnabled()
        compose.onNodeWithTag("terms-continue").assertIsNotEnabled()
        assertFalse(TermsAcceptanceStore(context).hasAccepted())
        compose.onNodeWithTag("terms-open").performScrollTo().performClick()
        compose.onNodeWithText("1. Una aplicación independiente").assertExists()
        compose.onNodeWithTag("terms-return").performScrollTo().performClick()
        compose.onNodeWithTag("terms-continue").assertIsNotEnabled()
        compose.onNodeWithTag("terms-agree").performScrollTo().performClick()
        compose.onNodeWithTag("terms-continue").performScrollTo().performClick()
        waitFor("sms-assistance-enable")
        compose.onNodeWithTag("live-username").assertDoesNotExist()
        compose.onNodeWithTag("sms-assistance-enable").performScrollTo().performClick()
        assertTrue(com.santacruz.modern.ui.SmsAccessSettings(context).assistanceEnabled())
        waitForBankEntry()
        assertTrue(TermsAcceptanceStore(context).hasAccepted())
        scenario.recreate()
        waitForBankEntry()
        compose.onNodeWithTag("terms-open").assertDoesNotExist()
    }

    @Test fun liveWindowSecurityAndAutofillExclusionSurviveBackgroundAndRecreation() {
        scenario.close()
        check(TermsAcceptanceStore(context).accept())
        com.santacruz.modern.ui.SmsAccessSettings(context).setAssistanceEnabled(false)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        fun assertProtected() {
            waitForBankEntry()
            compose.waitForIdle()
            scenario.onActivity { activity ->
                assertTrue(activity.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE != 0)
                fun composeViews(view: android.view.View): List<android.view.View> =
                    (if (view.javaClass.name == "androidx.compose.ui.platform.AndroidComposeView") listOf(view) else emptyList()) +
                        (if (view is android.view.ViewGroup) (0 until view.childCount).flatMap { composeViews(view.getChildAt(it)) } else emptyList())
                val roots = composeViews(activity.window.decorView)
                assertTrue("Live Compose hierarchy is missing", roots.isNotEmpty())
                roots.forEach { root ->
                    val ancestors = generateSequence(root) { it.parent as? android.view.View }
                    assertTrue("Live fields must exclude autofill saving", ancestors.any {
                        it.importantForAutofill == android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
                    })
                }
            }
        }
        assertProtected()
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        assertProtected()
        scenario.recreate()
        assertProtected()
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        assertProtected()
    }

    @Test fun optionalSmsDeclinePersistsWithoutBlockingLogin() {
        scenario.close()
        check(TermsAcceptanceStore(context).accept())
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("sms-assistance-skip")
        compose.onNodeWithTag("sms-assistance-skip").performScrollTo().performClick()
        waitForBankEntry()
        assertFalse(com.santacruz.modern.ui.SmsAccessSettings(context).assistanceEnabled())
        scenario.recreate()
        waitForBankEntry()
        compose.onNodeWithTag("sms-assistance-enable").assertDoesNotExist()
    }

    @Test fun privacyIsAvailableBeforeTermsAndNeverAcceptsThem() {
        waitFor("privacy-open-notice")
        compose.onNodeWithTag("privacy-open-notice").performScrollTo().performClick()
        compose.onNodeWithTag("privacy-policy-body").assertExists()
        assertFalse(TermsAcceptanceStore(context).hasAccepted())
        compose.onNode(hasText("Volver") or hasContentDescription("Volver")).performClick()
        compose.onNodeWithTag("terms-continue").assertIsNotEnabled()
        assertFalse(TermsAcceptanceStore(context).hasAccepted())
    }

    @Test fun openingTermsAndGoingBackDoesNotAcceptThem() {
        waitFor("terms-open")
        compose.onNodeWithTag("terms-open").performScrollTo().performClick()
        compose.onNode(hasText("Volver") or hasContentDescription("Volver")).performClick()
        compose.onNodeWithTag("terms-continue").assertIsNotEnabled()
        assertFalse(TermsAcceptanceStore(context).hasAccepted())
        scenario.recreate()
        waitFor("terms-open")
        compose.onNodeWithTag("live-username").assertDoesNotExist()
    }

    @Test fun acceptedLaunchIgnoresPersistedDemoSessionAndShowsRealLogin() {
        scenario.close()
        check(TermsAcceptanceStore(context).accept())
        com.santacruz.modern.ui.SmsAccessSettings(context).setAssistanceEnabled(false)
        context.getSharedPreferences("santacruz_demo", 0).edit().putBoolean("entered", true).commit()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForBankEntry()
        if (compose.onAllNodesWithTag("live-login-entry").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("live-password").assertDoesNotExist()
            openFixtureLogin(compose)
            compose.onNodeWithTag("live-password").assertExists()
        } else {
            // No independently issued integration: setup must expose neither credential field.
            compose.onNodeWithTag("live-password").assertDoesNotExist()
        }
        compose.onNodeWithTag("nav-home").assertDoesNotExist()
        compose.onNodeWithText("Modo de prueba").assertDoesNotExist()
        scenario.recreate()
        waitForBankEntry()
        compose.onNodeWithTag("nav-home").assertDoesNotExist()
    }
}
