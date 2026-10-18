package com.santacruz.modern

import android.content.res.Configuration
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
