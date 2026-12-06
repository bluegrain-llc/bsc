package com.santacruz.modern

import android.content.res.Configuration
import androidx.compose.ui.test.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.santacruz.modern.i18n.LocalAppLocale
import com.santacruz.modern.ui.SantaCruzTheme
import java.util.Locale

/** Fixed-language fixtures retain their Activity/intent wrappers and localize popup windows too. */
@Composable
internal fun SpanishTestTheme(content: @Composable () -> Unit) {
    val locale = Locale.forLanguageTag("es-DO")
    val host = LocalContext.current
    val configuration = Configuration(host.resources.configuration).apply { setLocale(locale) }
    val resources = host.createConfigurationContext(configuration).resources
    val context = androidx.compose.runtime.remember(host) {
        object : android.content.ContextWrapper(host) {
            override fun getResources() = resources
            override fun getAssets() = resources.assets
        }
    }
    CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides configuration, LocalAppLocale provides locale) {
        SantaCruzTheme(content)
    }
}

/** Use Espresso's input-method acknowledgement and redraw synchronization. */
internal fun hideFixtureKeyboard(compose: androidx.compose.ui.test.junit4.ComposeContentTestRule) {
    compose.waitForIdle()
    androidx.test.espresso.Espresso.closeSoftKeyboard()
    compose.waitForIdle()
}

/** Settle IME resizing before activating an optional-details disclosure. */
internal fun toggleFixtureDetails(compose: androidx.compose.ui.test.junit4.ComposeContentTestRule, tag: String) {
    hideFixtureKeyboard(compose)
    compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().assertIsEnabled()
        .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
}

/** Open the public login entry before interacting with the credential modal. */
internal fun openFixtureLogin(compose: androidx.compose.ui.test.junit4.ComposeTestRule) {
    compose.waitUntil(10_000) {
        compose.onAllNodesWithTag("live-username").fetchSemanticsNodes().isNotEmpty() ||
            compose.onAllNodesWithTag("live-login-entry").fetchSemanticsNodes().isNotEmpty()
    }
    if (compose.onAllNodesWithTag("live-username").fetchSemanticsNodes().isEmpty()) {
        val manual = compose.onAllNodesWithTag("live-use-another-account").fetchSemanticsNodes().isNotEmpty()
        compose.onNodeWithTag(if (manual) "live-use-another-account" else "live-login-entry").performScrollTo().performClick()
    }
    compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-username").fetchSemanticsNodes().isNotEmpty() }
}

/** Open the bank toolbar menu before choosing its secondary actions. */
internal fun openFixtureBankMenu(compose: androidx.compose.ui.test.junit4.ComposeTestRule) {
    if (compose.onAllNodesWithTag("bank-tab-more").fetchSemanticsNodes().isNotEmpty()) {
        compose.onNodeWithTag("bank-tab-more").performClick()
    } else compose.onNodeWithTag("live-more-actions").performClick()
}

/** Banking fixtures wait for the unified Home rather than a removed Products tab. */
internal fun openFixtureHome(compose: androidx.compose.ui.test.junit4.ComposeTestRule) {
    compose.waitUntil(10_000) {
        compose.onAllNodesWithTag("bank-home").fetchSemanticsNodes().isNotEmpty() ||
            compose.onAllNodesWithTag("live-history").fetchSemanticsNodes().isNotEmpty() ||
            compose.onAllNodesWithTag("live-read-error").fetchSemanticsNodes().isNotEmpty()
    }
}

internal fun expandFixtureHomeDetails(compose: androidx.compose.ui.test.junit4.ComposeTestRule) {
    if (compose.onAllNodesWithTag("live-account-reveal").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("home-account-details").performScrollTo().performClick()
}

internal fun openFixtureCatalogue(compose: androidx.compose.ui.test.junit4.ComposeTestRule) {
    openFixtureHome(compose)
    if (compose.onAllNodesWithTag("home-catalogue").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("home-account-selector").performScrollTo().performClick()
    compose.waitUntil(5_000) { compose.onAllNodesWithTag("home-catalogue").fetchSemanticsNodes().isNotEmpty() }
}

internal fun selectFixtureHomeAccount(compose: androidx.compose.ui.test.junit4.ComposeTestRule, name: String) {
    openFixtureCatalogue(compose)
    compose.onNode(hasText(name) and hasAnyAncestor(hasTestTag("home-catalogue"))).performScrollTo().performClick()
    expandFixtureHomeDetails(compose)
}

/** Child Back now returns directly to Home; there is no intermediate deposit page. */
internal fun backFixtureToHome(compose: androidx.compose.ui.test.junit4.ComposeTestRule) {
    if (compose.onAllNodesWithContentDescription("Volver").fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithContentDescription("Volver").performClick()
    else compose.onNodeWithTag("bank-home").assertExists()
}

internal fun openFixtureHistory(compose: androidx.compose.ui.test.junit4.ComposeTestRule, number: String) {
    openFixtureCatalogue(compose)
    compose.onNodeWithTag("home-account-$number-DOP").performScrollTo().performClick()
    compose.onNodeWithTag("home-receipts").performScrollTo().performClick()
}
