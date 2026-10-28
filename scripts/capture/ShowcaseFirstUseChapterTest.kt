package com.santacruz.modern

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.i18n.AppLanguage
import com.santacruz.modern.ui.SmsAccessSettings
import com.santacruz.modern.ui.TermsAcceptanceStore
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Actual first-use Activity, copied into the disposable capture checkout only.
 * prepare-showcase-capture.py replaces MainActivity's client factory with a
 * standalone fictional client whose transport rejects every request. No login,
 * private integration configuration or bank response is needed by these scenes.
 */
class ShowcaseFirstUseChapterTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val terms get() = TermsAcceptanceStore(context)
    private val sms get() = SmsAccessSettings(context)
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before fun resetFirstUse() {
        check(context.getSharedPreferences("santacruz_terms", 0).edit().clear().commit())
        check(context.getSharedPreferences("santacruz_sms_settings", 0).edit().clear().commit())
        // Preserve the global capture invariant while leaving assistance unchosen.
        sms.setPreferredMedium("SMS")
        scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { AppLanguage.set(ShowcaseLocale.language) }
        waitFor("terms-open")
        assertFalse(terms.hasAccepted())
        assertFalse(sms.assistanceChosen())
    }

    @After fun restoreAndClose() {
        sms.setPreferredMedium("SMS")
        // Finish while the Activity is visible; the generated lifecycle call is idempotent.
        ShowcaseScript.finish()
        if (this::scenario.isInitialized) scenario.close()
    }

    private fun waitFor(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun assertBankingClosed() {
        compose.onNodeWithTag("live-login-entry").assertDoesNotExist()
        compose.onNodeWithTag("live-username").assertDoesNotExist()
        compose.onNodeWithTag("live-password").assertDoesNotExist()
        compose.onNodeWithTag("welcome-enter").assertDoesNotExist()
    }

    @Test fun privacyBeforeConsentLeavesBankingClosed() {
        compose.onNodeWithTag("terms-agree").assertIsNotEnabled().assertIsOff()
        compose.onNodeWithTag("terms-continue").assertIsNotEnabled()
        assertBankingClosed()
        showcaseBeat("independent-app-notice", 8000)
        compose.onNodeWithTag("privacy-open-notice").performScrollTo().showcaseClick()
        compose.onNodeWithTag("privacy-policy-body").assertIsDisplayed()
        assertFalse(terms.hasAccepted())
        // privacy-open-notice already holds the policy opening for ten seconds.
        compose.onNodeWithText("Volver", substring = false).showcaseClick()
        compose.onNodeWithTag("terms-agree").performScrollTo().assertIsNotEnabled().assertIsOff()
        compose.onNodeWithTag("terms-continue").performScrollTo().assertIsNotEnabled()
        assertFalse(terms.hasAccepted())
        assertFalse(sms.assistanceChosen())
        assertBankingClosed()
        showcaseBeat("privacy-is-not-consent", 8000)
    }

    @Test fun explicitTermsAcceptanceThenSeparateSmsChoice() {
        compose.onNodeWithTag("terms-agree").assertIsNotEnabled().assertIsOff()
        compose.onNodeWithTag("terms-continue").performScrollTo().assertIsNotEnabled()
        assertBankingClosed()
        showcaseBeat("terms-required", 5000)
        compose.onNodeWithTag("terms-open").performScrollTo().showcaseClick()
        compose.onNodeWithText("1. Una aplicación independiente").assertIsDisplayed()
        assertFalse(terms.hasAccepted())
        // App terms require opening plus explicit agreement. Unlike bank enrollment
        // contracts, this screen does not impose an end-of-contract scroll gate.
        // Preview the opening, then use its actual top Back control.
        compose.onNodeWithText("Volver", substring = false).showcaseClick()
        compose.onNodeWithTag("terms-agree").performScrollTo().assertIsEnabled().assertIsOff()
        compose.onNodeWithTag("terms-continue").assertIsNotEnabled()
        assertFalse(terms.hasAccepted())
        showcaseBeat("opening-terms-is-not-acceptance", 5000)
        compose.onNodeWithTag("terms-agree").showcaseClick()
        compose.onNodeWithTag("terms-continue").performScrollTo().assertIsEnabled()
        assertFalse(terms.hasAccepted())
        compose.onNodeWithTag("terms-continue").showcaseClick()
        waitFor("sms-assistance-enable")
        assertTrue(terms.hasAccepted())
        assertFalse(sms.assistanceChosen())
        assertBankingClosed()
        compose.onNodeWithTag("sms-assistance-skip").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("sms-assistance-enable").performScrollTo().assertIsEnabled()
        showcaseBeat("separate-sms-assistance-choice", 10000)
        compose.onNodeWithTag("sms-assistance-enable").showcaseClick()
        assertTrue(sms.assistanceChosen())
        assertTrue(sms.assistanceEnabled())
        assertEquals("SMS", sms.preferredMedium())
        waitFor("live-login-entry")
        compose.onNodeWithTag("live-username").assertDoesNotExist()
        compose.onNodeWithTag("live-password").assertDoesNotExist()
        compose.onNodeWithTag("terms-open").assertDoesNotExist()
        showcaseBeat("ready-for-explicit-login", 8000)
        // No login tap, biometric prompt or bank request is part of first use.
    }

    @Test fun languageChoiceOnNoticeDoesNotAcceptTerms() {
        // Keep the page language throughout the demonstration. Choosing a
        // language is independent of accepting terms, even if already selected.
        scenario.onActivity { AppLanguage.set(ShowcaseLocale.language) }
        compose.waitForIdle()
        compose.onNodeWithTag("language-setting").showcaseScrollTo().showcaseClick()
        compose.onNodeWithTag("language-${ShowcaseLocale.language}").assertIsSelected()
        compose.onNodeWithTag("language-system").showcaseScrollTo().assertIsDisplayed()
        showcaseBeat("language-list-and-system-option", 6000)
        // The dialog scrolls: existence alone cannot prove the recording shows
        // every language. Expose each row before selecting the final language.
        for (tag in AppLanguage.supported.keys) {
            compose.onNodeWithTag("language-$tag").showcaseScrollTo().assertIsDisplayed()
            showcaseBeat("language-option-$tag", 3500)
        }
        compose.onNodeWithTag("language-${ShowcaseLocale.language}").showcaseScrollTo().showcaseClick()
        compose.waitForIdle()
        assertEquals(ShowcaseLocale.language, AppCompatDelegate.getApplicationLocales()[0]?.language)
        compose.onNodeWithText("Esta no es una app oficial del banco").assertIsDisplayed()
        compose.onNodeWithTag("language-setting").assertTextContains(ShowcaseLocale.name, substring = true)
        assertFalse(terms.hasAccepted())
        assertFalse(sms.assistanceChosen())
        assertBankingClosed()
        showcaseBeat("spanish-notice-before-consent", 5000)
        compose.onNodeWithTag("terms-agree").performScrollTo().assertIsNotEnabled().assertIsOff()
        compose.onNodeWithTag("terms-continue").performScrollTo().assertIsNotEnabled()
    }
}
