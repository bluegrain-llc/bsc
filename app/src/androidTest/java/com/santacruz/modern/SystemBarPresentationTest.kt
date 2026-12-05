package com.santacruz.modern

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import com.santacruz.modern.data.BankRepository
import com.santacruz.modern.data.MemoryPersistence
import com.santacruz.modern.ui.FirstUseNotice
import com.santacruz.modern.ui.MoreScreen
import com.santacruz.modern.ui.SantaCruzTheme
import com.santacruz.modern.ui.SmsSettingsScreen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SystemBarPresentationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun settingsRetainDarkStatusIconsAboveTheirPaleInset() {
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        compose.setContent { SpanishTestTheme { SmsSettingsScreen {} } }
        compose.waitForIdle()
        assertTrue(WindowCompat.getInsetsController(compose.activity.window, compose.activity.window.decorView).isAppearanceLightStatusBars)
    }

    @Test fun firstUseRetainsDarkStatusIconsAboveItsPaleInset() {
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        compose.setContent { SpanishTestTheme { FirstUseNotice { true } } }
        compose.waitForIdle()
        assertTrue(WindowCompat.getInsetsController(compose.activity.window, compose.activity.window.decorView).isAppearanceLightStatusBars)
    }

    @Test fun darkDemoProfileQualifierHasReadableContrast() {
        val state = BankRepository(MemoryPersistence()).snapshot()
        compose.setContent {
            val configuration = Configuration(LocalConfiguration.current).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
            }
            SpanishTestTheme {
                CompositionLocalProvider(LocalConfiguration provides configuration) {
                    SantaCruzTheme { MoreScreen(state, {}, {}, {}) }
                }
            }
        }
        val pixels = compose.onNodeWithText("Perfil de prueba", useUnmergedTree = true).captureToImage().toPixelMap()
        var low = 1f; var high = 0f
        for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
            val luminance = pixels[x,y].luminance()
            low = minOf(low,luminance); high = maxOf(high,luminance)
        }
        assertTrue((high+.05f)/(low+.05f) >= 4.5f)
    }
}
