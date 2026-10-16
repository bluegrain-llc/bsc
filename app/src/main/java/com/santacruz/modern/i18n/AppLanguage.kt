package com.santacruz.modern.i18n

import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.os.LocaleListCompat
import java.util.Locale

object AppLanguage {
    val supported = linkedMapOf("es" to "Español", "en" to "English", "de" to "Deutsch",
        "fr" to "Français", "ru" to "Русский", "uk" to "Українська", "pt" to "Português")

    /** Match language subtags in preference order, preserving the selected regional formatting. */
    fun select(preferences: List<Locale>): Locale = preferences.firstOrNull { it.language in supported }
        ?: Locale.forLanguageTag("es-DO")

    var revision by mutableIntStateOf(0)
        private set

    fun configurationChanged() { revision++ }

    fun set(tag: String?) {
        require(tag == null || tag in supported)
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag.orEmpty()))
        revision++
    }
}

/** Used only for presentation; protocol dates, CSV and amount parsing never use this locale. */
object DisplayLocale {
    var current: Locale by mutableStateOf(Locale.forLanguageTag("es-DO"))
        internal set
}

internal val LocalAppLocale = compositionLocalOf<Locale?> { null }

private class LocaleContext(base: Context) : ContextWrapper(base) {
    var localizedResources: Resources = base.resources
    override fun getResources(): Resources = localizedResources
    override fun getAssets() = localizedResources.assets
}

/** Keep one Activity-based context and composition identity throughout locale changes. */
@Composable
fun AppLanguageProvider(content: @Composable () -> Unit) {
    val host = LocalContext.current
    val configuration = LocalConfiguration.current
    val revision = AppLanguage.revision
    val requested = remember(configuration, revision) { AppCompatDelegate.getApplicationLocales() }
    val system = if (Build.VERSION.SDK_INT >= 33) host.getSystemService(LocaleManager::class.java).systemLocales
        else Resources.getSystem().configuration.locales
    val preferences = if (!requested.isEmpty) List(requested.size()) { requested[it]!! }
        else List(system.size()) { system[it] }
    val locale = AppLanguage.select(preferences)
    val localized = Configuration(configuration).apply { setLocales(LocaleList(locale)) }
    val context = remember(host) { LocaleContext(host) }
    context.localizedResources = host.createConfigurationContext(localized).resources
    DisplayLocale.current = locale
    // All supported catalogs are left-to-right, including fallback from an unsupported RTL system locale.
    CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides localized,
        LocalAppLocale provides locale, LocalLayoutDirection provides LayoutDirection.Ltr, content = content)
}
