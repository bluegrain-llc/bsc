package com.santacruz.modern

import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.ui.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Opt-in Google Play services emulator check. The host injects fictional SMS through its console.
 * Accessibility is used only by this test to press the system permission button, never to read codes.
 */
class SmsUserConsentDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun exercise(approve: Boolean) {
        assumeTrue(InstrumentationRegistry.getArguments().getString("realSmsUserConsent") == "true")
        check(android.os.Build.FINGERPRINT.contains("generic") || android.os.Build.MODEL.contains("sdk")) { "Emulator only" }
        SmsAccessSettings(compose.activity).setAssistanceEnabled(true)
        val bank = NativeTokenScreenTest.Bank(challengeEnroll = true, challengeType = "CHALLENGE-TOKEN").apply { completeChallenge = true }
        val client = bank.client()
        val store = NativeTokenScreenTest.Store()
        var session: SmsConsentSession? = null
        compose.setContent { SantaCruzTheme { SmsConsentProvider {
            session = LocalSmsConsent.current
            CompositionLocalProvider(LocalTokenProofLauncher provides { _ -> }) {
                NativeTokenScreen(client, {}, store)
            }
        } } }
        compose.waitUntil(15_000) { compose.onAllNodesWithTag("native-token-enroll").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("native-token-enroll").performScrollTo().performClick()
        compose.waitUntil(15_000) { bank.paths.count { it == "askToken" } == 1 && session?.target != null }
        assertTrue("Play services listener must start before synthetic delivery", session!!.listening)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.sendStatus(2, Bundle().apply { putString("smsConsentReady", if (approve) "approval" else "denial") })
        val automation = instrumentation.uiAutomation
        fun button(node: AccessibilityNodeInfo?, wanted: String): AccessibilityNodeInfo? {
            if (node == null) return null
            if (node.isClickable && node.text?.toString()?.equals(wanted, ignoreCase = true) == true) return node
            for (i in 0 until node.childCount) button(node.getChild(i), wanted)?.let { return it }
            return null
        }
        var permissionButton: AccessibilityNodeInfo? = null
        val deadline = android.os.SystemClock.elapsedRealtime() + 45_000
        while (android.os.SystemClock.elapsedRealtime() < deadline) {
            // Drive Compose's test clock so the receiver's pending-consent effect can launch Android.
            compose.waitForIdle()
            val root = automation.rootInActiveWindow
            if (root?.packageName?.toString() == "com.google.android.gms") permissionButton = button(root, if (approve) "Allow" else "Deny")
            if (permissionButton != null) break
            Thread.sleep(100)
        }
        assertNotNull("Actual Android SMS consent prompt did not appear", permissionButton)
        val folder = java.io.File(compose.activity.getExternalFilesDir(null), "sms-consent-qa").apply { mkdirs() }
        automation.takeScreenshot()?.let { image -> java.io.File(folder, if (approve) "approval.png" else "denial.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        assertTrue(permissionButton!!.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        if (approve) {
            compose.waitUntil(15_000) { compose.onAllNodesWithTag("native-token-proof").fetchSemanticsNodes().isNotEmpty() }
            assertEquals(2, bank.paths.count { it == "TOTPEnroll" })
        } else {
            compose.waitUntil(10_000) { session?.requestingConsent == false }
            assertEquals(1, bank.paths.count { it == "TOTPEnroll" })
            compose.onNodeWithTag("native-token-answer").performScrollTo().performTextInput("042719")
            compose.onNodeWithTag("native-token-answer-submit").performScrollTo().performClick()
            compose.waitUntil(15_000) { compose.onAllNodesWithTag("native-token-proof").fetchSemanticsNodes().isNotEmpty() }
        }
        assertEquals(1, bank.paths.count { it == "askToken" })
        assertEquals(2, bank.paths.count { it == "TOTPEnroll" })
    }

    @Test fun actualAndroidApprovalContinuesFakeActivationOnce() = exercise(true)
    @Test fun actualAndroidDenialKeepsManualActivationUsable() = exercise(false)
}
