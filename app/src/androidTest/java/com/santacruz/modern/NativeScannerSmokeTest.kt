package com.santacruz.modern

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.ui.RecipientScanScreen
import com.santacruz.modern.ui.SantaCruzTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Opens and cancels the real on-device camera scanner without capturing/recording codes. */
class NativeScannerSmokeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun nativeCameraScannerOpensAndCancellationReturnsToRecipientEntry() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val info = automation.serviceInfo
        info.flags = info.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        automation.serviceInfo = info
        compose.setContent { SantaCruzTheme { RecipientScanScreen(false, {}, {}) } }
        try {
            compose.waitUntil(45_000) {
                automation.windows.any { it.root?.packageName?.toString() == "com.google.android.gms" }
            }
            assertTrue("Native scanner camera window did not open", automation.windows.any {
                it.root?.packageName?.toString() == "com.google.android.gms"
            })
        } finally {
            automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        }
        compose.waitUntil(10_000) {
            runCatching {
                compose.onAllNodesWithText("Abrir cámara").fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
        compose.onNodeWithTag("recipient-scan-camera").assertIsEnabled()
        compose.onNodeWithTag("recipient-scan-continue").assertDoesNotExist()
    }
}
