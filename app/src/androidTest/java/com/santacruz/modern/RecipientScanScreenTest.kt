package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.data.*
import com.santacruz.modern.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class RecipientScanScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun cameraResultOnlyBecomesRecipientAfterExplicitReviewAction() {
        var selected: ScannedRecipient? = null
        val payload = PaymentRecipientCode.encode(ScannedRecipient("0000123456", BeneficiaryKind.OTHER_BANK,
            "Otro banco dominicano", Currency.USD, "Persona de prueba", false))
        compose.setContent { SpanishTestTheme {
            RecipientScanScreen(false, {}, { selected = it }, scannerFactory = {
                RecipientScanner { onRead, _, _ -> onRead(payload) }
            })
        } }
        compose.onNodeWithText("0000123456").assertExists()
        assertNull(selected)
        compose.onNodeWithTag("recipient-scan-continue").performScrollTo().performClick()
        assertEquals("0000123456", selected!!.accountNumber)
        assertEquals(BeneficiaryKind.OTHER_BANK, selected!!.kind)
        assertEquals(Currency.USD, selected!!.currency)
    }
    @Test fun paymentRequestShowsAmountAndPurposeBeforeExplicitRecipientReview() {
        var selected: ScannedRecipient? = null
        val payload = PaymentRecipientCode.encode(ScannedRecipient("0000123456", BeneficiaryKind.SAME_BANK,
            "Banco Santa Cruz", Currency.DOP, "Persona ficticia", false, RecipientPaymentRequest("Servicio ficticio", 12345)))
        compose.setContent { SpanishTestTheme {
            RecipientScanScreen(false, {}, { selected = it }, scannerFactory = { RecipientScanner { read, _, _ -> read(payload) } })
        } }
        compose.onNodeWithText("Servicio ficticio").assertExists()
        assertNull(selected)
        compose.onNodeWithTag("recipient-scan-continue").performScrollTo().performClick()
        assertEquals(12345L, selected!!.payment!!.amountMinor)
        assertEquals(Currency.DOP, selected!!.currency)
    }
    @Test fun plainBarcodeRequiresBankAndCurrencyBeforeProceeding() {
        var selected: ScannedRecipient? = null
        compose.setContent { SpanishTestTheme {
            RecipientScanScreen(false, {}, { selected = it }, scannerFactory = {
                RecipientScanner { onRead, _, _ -> onRead("0000123456") }
            })
        } }
        compose.onNodeWithTag("recipient-scan-continue").assertIsNotEnabled()
        assertNull(selected)
    }
    @Test fun incompatibleAndInternationalCodesShowErrorWithoutContinuing() {
        var selected: ScannedRecipient? = null
        compose.setContent { SpanishTestTheme {
            RecipientScanScreen(false, {}, { selected = it }, scannerFactory = {
                RecipientScanner { onRead, _, _ -> onRead("US120000123456789") }
            })
        } }
        compose.onNodeWithText("Los códigos IBAN y destinatarios internacionales", substring = true).assertExists()
        compose.onNodeWithTag("recipient-scan-continue").assertDoesNotExist()
        assertNull(selected)
    }
    @Test fun automaticScannerLaunchRunsOnceAndKeepsManualFallback() {
        var scans = 0
        compose.setContent { SpanishTestTheme {
            RecipientScanScreen(false, {}, {}, scannerFactory = {
                RecipientScanner { _, cancelled, _ -> scans++; cancelled() }
            })
        } }
        compose.waitForIdle()
        assertEquals(1, scans)
        compose.onNodeWithTag("recipient-scan-text").assertDoesNotExist()
        compose.onNodeWithTag("recipient-scan-manual").performClick()
        compose.onNodeWithTag("recipient-scan-text").performTextInput("0000123456")
        assertEquals(1, scans)
        compose.onNodeWithTag("recipient-scan-read").performScrollTo().performClick()
        compose.onNodeWithTag("recipient-scan-continue").assertIsNotEnabled()
    }
    @Test fun scanAnotherCodeStartsCameraWithoutAnotherEntryTap() {
        var scans = 0
        compose.setContent { SpanishTestTheme {
            RecipientScanScreen(false, {}, {}, scannerFactory = {
                RecipientScanner { read, _, _ -> scans++; read(if (scans == 1) "0000123456" else "0000234567") }
            })
        } }
        compose.onNodeWithText("0000123456").assertExists()
        compose.onNodeWithText("Escanear otro código").performScrollTo().performClick()
        assertEquals(2, scans)
        compose.onNodeWithText("0000234567").assertExists()
    }
    @Test fun leavingCancelsScannerAndIgnoresLateCameraResult() {
        val visible = mutableStateOf(true)
        var read: ((String) -> Unit)? = null
        var cancellations = 0
        compose.setContent { SpanishTestTheme {
            if (visible.value) RecipientScanScreen(false, {}, {}, scannerFactory = {
                object : RecipientScanner {
                    override fun scan(onRead: (String) -> Unit, onCancelled: () -> Unit, onError: (CharSequence) -> Unit) { read = onRead }
                    override fun cancel() { cancellations++ }
                }
            }) else Text("Cerrado")
        } }
        compose.waitForIdle()
        compose.runOnIdle { visible.value = false }
        compose.waitForIdle()
        assertEquals(1, cancellations)
        compose.runOnIdle { read!!("0000123456") }
        compose.onNodeWithText("Cerrado").assertExists()
        compose.onNodeWithTag("recipient-scan-continue").assertDoesNotExist()
    }

}
