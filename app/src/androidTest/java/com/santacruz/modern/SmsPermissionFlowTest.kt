package com.santacruz.modern

import android.content.pm.PackageManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.ui.TermsAcceptanceStore
import com.santacruz.modern.i18n.AppLanguage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class SmsPermissionFlowTest {
    @get:Rule val compose = createEmptyComposeRule()
    @Test fun launchAndSettingsNeverRequestBroadSmsPermission() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        @Suppress("DEPRECATION") val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertFalse(info.requestedPermissions.orEmpty().any { it in setOf("android.permission.READ_SMS", "android.permission.RECEIVE_SMS", "android.permission.SEND_SMS") })
        check(TermsAcceptanceStore(context).accept())
        context.getSharedPreferences("santacruz_sms_settings",0).edit().clear().commit()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { AppLanguage.set("es") }
            compose.waitUntil(10000) { compose.onAllNodesWithTag("sms-assistance-enable").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("sms-assistance-enable").performScrollTo().performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithTag("live-more-actions").fetchSemanticsNodes().isNotEmpty() }
            openFixtureBankMenu(compose)
            compose.onNodeWithTag("live-settings").performClick()
            compose.onNodeWithText("Solicitar acceso a SMS").assertDoesNotExist()
            compose.onNodeWithTag("privacy-open-settings").performScrollTo().performClick()
            compose.onNodeWithTag("privacy-policy-body").assertExists()
            scenario.recreate()
            compose.waitUntil(10000) { compose.onAllNodesWithTag("live-more-actions").fetchSemanticsNodes().isNotEmpty() }
            openFixtureBankMenu(compose)
            compose.onNodeWithTag("live-settings").performClick()
            compose.onNodeWithText("Solicitar acceso a SMS").assertDoesNotExist()
            compose.onNodeWithTag("privacy-open-settings").performScrollTo().performClick()
            compose.onNodeWithTag("privacy-policy-body").assertExists()
        }
    }
}
