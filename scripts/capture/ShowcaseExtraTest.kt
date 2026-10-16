package com.santacruz.modern
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

/** Fictional offline showcase additions, copied into capture checkout only. */
class ShowcaseExtraTest {
    @get:Rule val compose = createAndroidComposeRule<DemoActivity>()
    private fun enter() {
        compose.runOnUiThread { com.santacruz.modern.i18n.AppLanguage.set("es") }
        compose.onNodeWithTag("welcome-enter").showcaseClick()
    }
    @Test fun accountsAndPrivacy() {
        enter()
        compose.onNodeWithTag("balance-privacy").showcaseClick()
        compose.onNodeWithTag("balance-privacy").showcaseClick()
        compose.onNodeWithText("USD",useUnmergedTree=false).showcaseClick()
        compose.onNodeWithText("DOP",useUnmergedTree=false).showcaseClick()
        compose.onRoot().showcaseSwipe(true)
        compose.onRoot().showcaseSwipe(false)
        compose.onNodeWithText("Ahorro en pesos").showcaseClick()
        Thread.sleep(4000)
    }
    @Test fun settingsProfileHelpAndLogout() {
        enter();compose.onNodeWithTag("nav-more").showcaseClick()
        compose.onNodeWithText("Mi perfil").performScrollTo().showcaseClick()
        Thread.sleep(3000)
        compose.onNodeWithText("Volver").showcaseClick()
        compose.onNodeWithText("Seguridad",substring=false).performScrollTo().showcaseClick()
        Thread.sleep(3000)
        compose.onNodeWithText("Volver").showcaseClick()
        compose.onNodeWithText("Ayuda",substring=false).performScrollTo().showcaseClick()
        Thread.sleep(3000)
        compose.onNodeWithText("Volver").showcaseClick()
        compose.onNodeWithText("Cerrar sesión de prueba").performScrollTo().showcaseClick()
        compose.onNodeWithText("Cerrar sesión",substring=false).showcaseClick()
        Thread.sleep(3000)
    }

    @Test fun languageSelection() {
        enter();compose.onNodeWithTag("nav-more").showcaseClick()
        compose.onNodeWithTag("language-setting").performScrollTo().showcaseClick()
        showcaseHold()
        compose.onNodeWithTag("language-es").showcaseClick()
        showcaseHold()
    }
    @Test fun csvExport() {
        enter();compose.onNodeWithText("Ahorro en pesos").showcaseClick()
        compose.onNodeWithTag("account-history-entry").performScrollTo().showcaseClick()
        compose.onNodeWithText(compose.activity.getString(R.string.msg_share_csv_status)).performScrollTo().showcaseClick()
        showcaseHold()
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        showcaseHold()
    }
    @Test fun saveFictionalBeneficiary() {
        enter();compose.onNodeWithTag("nav-more").showcaseClick()
        compose.onNodeWithText("Beneficiarios",substring=false).performScrollTo().showcaseClick()
        compose.onNodeWithText(compose.activity.getString(R.string.msg_add_beneficiary)).performScrollTo().showcaseClick()
        compose.onNodeWithText(compose.activity.getString(R.string.msg_other_bank)).showcaseClick()
        compose.onNodeWithText(compose.activity.getString(R.string.msg_name_of_beneficiary)).showcaseTextInput("Persona de ejemplo")
        compose.onNodeWithText(compose.activity.getString(R.string.msg_bank),substring=false).showcaseTextInput("Banco ficticio")
        compose.onNodeWithText(compose.activity.getString(R.string.msg_test_account_number)).showcaseTextInput("0000054321")
        compose.onNodeWithText(compose.activity.getString(R.string.msg_save_beneficiary)).performScrollTo().showcaseClick()
        compose.onNodeWithText("Persona de ejemplo").performScrollTo().assertExists()
        showcaseHold()
    }
    @Test fun savedBeneficiaryTransfers() {
        enter()
        for (resource in listOf(R.string.msg_to_banco_santa_cruz,R.string.msg_to_other_banks)) {
            compose.onNodeWithText("Ahorro en pesos").showcaseClick()
            compose.onNodeWithTag("account-transfer-entry").performScrollTo().showcaseClick()
            compose.onNodeWithText(compose.activity.getString(resource)).performScrollTo().showcaseClick()
            compose.onNodeWithTag("transfer-amount").showcaseTextInput("7.50")
            compose.onNodeWithTag("transfer-next").performScrollTo().showcaseClick()
            compose.onNodeWithTag("confirm-code").showcaseTextInput("123456")
            compose.onNodeWithTag("confirm-submit").performScrollTo().showcaseClick()
            showcaseHold()
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
            Thread.sleep(1500)
        }
    }
}
