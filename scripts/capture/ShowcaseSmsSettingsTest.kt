package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.i18n.AppLanguage
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import com.santacruz.modern.i18n.LocalAppLocale
import com.santacruz.modern.ui.*
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ShowcaseSmsSettingsTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun deliveryPreferenceReturnsToSms() {
        val settings=SmsAccessSettings(InstrumentationRegistry.getInstrumentation().targetContext)
        compose.runOnUiThread { AppLanguage.set("es") }
        compose.setContent {
            val host=LocalContext.current
            val locale=java.util.Locale.forLanguageTag("es")
            val configuration=android.content.res.Configuration(host.resources.configuration).apply { setLocale(locale) }
            CompositionLocalProvider(LocalContext provides host.createConfigurationContext(configuration),
                LocalConfiguration provides configuration,LocalAppLocale provides locale) {
                SantaCruzTheme { SmsSettingsScreen {} }
            }
        }
        showcaseBeat("configuration",10000)
        compose.onNodeWithTag("sms-assistance-switch").performScrollTo().assertIsOn().showcaseClick()
        assertFalse(settings.assistanceEnabled());showcaseBeat("settings-disabled",6000)
        compose.onNodeWithTag("sms-assistance-switch").showcaseClick()
        assertTrue(settings.assistanceEnabled());showcaseBeat("settings-enabled",8000)
        compose.onNodeWithText("SMS",substring=false).performScrollTo().assertIsSelected()
        compose.onNodeWithText("Preguntar",substring=false).performScrollTo().showcaseClick()
        assertNull(settings.preferredMedium());showcaseBeat("settings-ask",6000)
        compose.onNodeWithText("Correo",substring=false).performScrollTo().showcaseClick()
        assertEquals("EMAIL",settings.preferredMedium());showcaseBeat("settings-email",6000)
        compose.onNodeWithText("SMS",substring=false).performScrollTo().showcaseClick()
        assertEquals("SMS",settings.preferredMedium());showcaseBeat("settings-sms",8000)
    }
}
