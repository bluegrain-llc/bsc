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

/** Let IME-driven window resizing finish before tapping a different control. */
internal fun hideFixtureKeyboard(activity: android.app.Activity, compose: androidx.compose.ui.test.junit4.ComposeContentTestRule) {
    compose.runOnIdle {
        activity.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
            .hideSoftInputFromWindow(activity.window.decorView.windowToken, 0)
        activity.currentFocus?.clearFocus()
    }
    compose.waitUntil(5_000) {
        var hidden = false
        compose.runOnUiThread {
            hidden = androidx.core.view.ViewCompat.getRootWindowInsets(activity.window.decorView)
                ?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) != true
        }
        hidden
    }
}
