package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.santacruz.modern.data.*
import com.santacruz.modern.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class RecipientShareScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private class Picker : androidx.activity.result.ActivityResultRegistry(), androidx.activity.result.ActivityResultRegistryOwner {
        override val activityResultRegistry get() = this
        var code = 0
        var intent: android.content.Intent? = null
        override fun <I, O> onLaunch(requestCode: Int, contract: androidx.activity.result.contract.ActivityResultContract<I, O>,
            input: I, options: androidx.core.app.ActivityOptionsCompat?) {
            code = requestCode
            intent = contract.createIntent(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext, input)
        }
        fun result(uri: android.net.Uri?) {
            dispatchResult(code, if (uri == null) android.app.Activity.RESULT_CANCELED else android.app.Activity.RESULT_OK,
                uri?.let { android.content.Intent().setData(it) })
        }
    }
    private val account = Account("fictional", "Ahorros de prueba", "0000123456", Currency.DOP, 10000)
    private fun show(scale: Float = 1f) {
        compose.setContent { SantaCruzTheme {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                RecipientShareScreen(account, false, {})
            }
        } }
    }
    @Test fun qrIsFirstContentAndShareActionIsVisible() {
        show()
        compose.onNodeWithTag("recipient-share-qr").assertIsDisplayed()
        compose.onNodeWithTag("recipient-share-share").assertIsDisplayed()
        compose.onNodeWithTag("recipient-share-save").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithTag("recipient-share-print").assertIsDisplayed().assertIsEnabled()
        val qr = compose.onNodeWithTag("recipient-share-qr").fetchSemanticsNode().boundsInRoot
        val details = compose.onNodeWithTag("recipient-share-account").fetchSemanticsNode().boundsInRoot
        val action = compose.onNodeWithTag("recipient-share-share").fetchSemanticsNode().boundsInRoot
        assertTrue(qr.bottom <= details.top)
        assertTrue(details.bottom <= action.top)
        compose.onNodeWithTag("recipient-share-holder").assertDoesNotExist()
    }
    @Test fun accountOnlyQrOpensTheSameReadablePngAndKeepsTheFourDocumentActions() {
        var launched: android.content.Intent? = null
        val context = object : android.content.ContextWrapper(compose.activity) {
            override fun startActivity(intent: android.content.Intent) { launched = intent }
        }
        compose.setContent { CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides context) {
            SantaCruzTheme { RecipientShareScreen(account, false, {}, accountOnly = true) }
        } }
        compose.onNodeWithTag("recipient-share-payment-mode").assertDoesNotExist()
        compose.onNodeWithTag("recipient-share-account-label").assertTextEquals(account.name)
        val actions = listOf("share", "print", "save", "open").map {
            compose.onNodeWithTag("recipient-share-$it").performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        }
        assertTrue(actions.zipWithNext().all { (left, right) -> left.right <= right.left })
        compose.onNodeWithTag("recipient-share-open").performClick()
        assertEquals(android.content.Intent.ACTION_VIEW, launched!!.action)
        assertEquals("image/png", launched!!.type)
        assertTrue(launched!!.flags and android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val image = android.graphics.BitmapFactory.decodeStream(context.contentResolver.openInputStream(launched!!.data!!)!!)
        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
        val payload = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(image.width, image.height, pixels)))).text
        val decoded = PaymentRecipientCode.decode(payload, false)
        assertEquals(account.number, decoded.accountNumber)
        assertEquals(account.currency, decoded.currency)
        assertNull(decoded.payment)
        compose.onNodeWithTag("recipient-share-share").performScrollTo().performClick()
        @Suppress("DEPRECATION") val shared = launched!!.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)!!
        assertTrue(shared.getStringExtra(android.content.Intent.EXTRA_TEXT)!!.lines().contains(account.name))
        val sharedImage = android.graphics.BitmapFactory.decodeStream(context.contentResolver.openInputStream(shared.clipData!!.getItemAt(0).uri)!!)
        assertTrue("Open and Share retain the same readable account card", image.sameAs(sharedImage))
        sharedImage.recycle()
        image.recycle()
    }

    @Test fun optionalHolderUpdatesReadableQrWithoutChangingAccountOrCurrency() {
        show()
        compose.onNodeWithTag("recipient-share-edit-holder").performScrollTo().performClick()
        compose.onNodeWithTag("recipient-share-holder").performTextInput("Persona ficticia")
        // Capture the complete QR after the IME has closed and the window resized.
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("recipient-share-qr").performScrollTo()
        val bitmap = compose.onNodeWithTag("recipient-share-qr").captureToImage().asAndroidBitmap()
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val payload = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width, bitmap.height, pixels)))).text
        val recipient = PaymentRecipientCode.decode(payload, false)
        assertEquals("0000123456", recipient.accountNumber)
        assertEquals(Currency.DOP, recipient.currency)
        assertEquals("Persona ficticia", recipient.holder)
    }
    @Test fun paymentModeEncodesServiceAndExactAmountAndAccountModeClearsRequest() {
        show()
        compose.onNodeWithTag("recipient-share-payment-mode").performClick()
        compose.onNodeWithTag("recipient-share-share").assertIsNotEnabled()
        compose.onNodeWithTag("recipient-share-save").assertIsNotEnabled()
        compose.onNodeWithTag("recipient-share-print").assertIsNotEnabled()
        compose.onNodeWithTag("recipient-share-service").performTextInput("Servicio ficticio")
        compose.onNodeWithTag("recipient-share-amount").performTextInput("123,45")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("recipient-share-qr").performScrollTo()
        fun decoded(): ScannedRecipient {
            val image = compose.onNodeWithTag("recipient-share-qr").captureToImage().asAndroidBitmap()
            val pixels = IntArray(image.width * image.height)
            image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
            val payload = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(image.width, image.height, pixels)))).text
            return PaymentRecipientCode.decode(payload, false)
        }
        assertEquals("Servicio ficticio", decoded().payment!!.service)
        assertEquals(12345L, decoded().payment!!.amountMinor)
        assertEquals(Currency.DOP, decoded().currency)
        compose.onNodeWithTag("recipient-share-details-mode").performScrollTo().performClick()
        assertNull(decoded().payment)
        assertEquals(account.number, decoded().accountNumber)
    }
    @Test fun sharedPaymentImageAndTextContainTheSameRequest() {
        var sent: android.content.Intent? = null
        val context = object : android.content.ContextWrapper(compose.activity) {
            override fun startActivity(intent: android.content.Intent) { sent = intent }
        }
        compose.setContent { CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides context) {
            SantaCruzTheme { RecipientShareScreen(account, false, {}) }
        } }
        compose.onNodeWithTag("recipient-share-payment-mode").performClick()
        compose.onNodeWithTag("recipient-share-service").performTextInput("Servicio ficticio")
        compose.onNodeWithTag("recipient-share-amount").performTextInput("123.45")
        compose.onNodeWithTag("recipient-share-share").performScrollTo().performClick()
        @Suppress("DEPRECATION") val share = sent!!.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)!!
        val uri = share.clipData!!.getItemAt(0).uri
        val image = android.graphics.BitmapFactory.decodeStream(context.contentResolver.openInputStream(uri)!!)
        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
        val payload = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(image.width, image.height, pixels)))).text
        val request = PaymentRecipientCode.decode(payload, false)
        assertEquals("Servicio ficticio", request.payment!!.service)
        assertEquals(12345L, request.payment!!.amountMinor)
        assertTrue(share.getStringExtra(android.content.Intent.EXTRA_TEXT)!!.contains("Servicio ficticio"))
        assertTrue(share.getStringExtra(android.content.Intent.EXTRA_TEXT)!!.contains(Money.format(12345, Currency.DOP)))
        assertEquals("image/png", share.type)
        image.recycle()
    }
    @Test fun qrStaysAboveAccountDetailsWithLargeText() {
        show(2f)
        compose.onNodeWithTag("recipient-share-qr").assertIsDisplayed()
        val qr = compose.onNodeWithTag("recipient-share-qr").fetchSemanticsNode().boundsInRoot
        val details = compose.onNodeWithTag("recipient-share-account").fetchSemanticsNode().boundsInRoot
        assertTrue(qr.bottom <= details.top)
        compose.onNodeWithTag("recipient-share-share").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("recipient-share-save").assertIsDisplayed()
        compose.onNodeWithTag("recipient-share-print").assertIsDisplayed()
    }
    @Test fun savePreservesSelectedRequestAndCancelAllowsRetry() {
        val picker = Picker()
        compose.setContent { CompositionLocalProvider(androidx.activity.compose.LocalActivityResultRegistryOwner provides picker) {
            SantaCruzTheme { RecipientShareScreen(account, false, {}) }
        } }
        compose.onNodeWithTag("recipient-share-save").performClick()
        assertEquals(android.content.Intent.ACTION_CREATE_DOCUMENT, picker.intent!!.action)
        assertEquals("image/png", picker.intent!!.type)
        compose.runOnIdle { picker.result(null) }
        compose.onNodeWithTag("recipient-share-save").assertIsEnabled()
        compose.onNodeWithText(compose.activity.getString(R.string.qr_saved)).assertDoesNotExist()

        compose.onNodeWithTag("recipient-share-payment-mode").performClick()
        compose.onNodeWithTag("recipient-share-service").performTextInput("Servicio ficticio")
        compose.onNodeWithTag("recipient-share-amount").performTextInput("123.45")
        compose.onNodeWithTag("recipient-share-save").performScrollTo().performClick()
        // Changing the form while a result is pending must not change the selected export.
        compose.onNodeWithTag("recipient-share-details-mode").performScrollTo().performClick()
        val file = java.io.File.createTempFile("qr-save-test", ".png", compose.activity.cacheDir)
        try {
            compose.runOnIdle { picker.result(android.net.Uri.fromFile(file)) }
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText(compose.activity.getString(R.string.qr_saved)).fetchSemanticsNodes().isNotEmpty()
            }
            val image = android.graphics.BitmapFactory.decodeFile(file.path)
            val pixels = IntArray(image.width * image.height)
            image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
            val payload = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(image.width, image.height, pixels)))).text
            val recipient = PaymentRecipientCode.decode(payload, false)
            assertEquals(account.number, recipient.accountNumber)
            assertEquals(account.currency, recipient.currency)
            assertEquals("Servicio ficticio", recipient.payment!!.service)
            assertEquals(12345L, recipient.payment!!.amountMinor)
            assertTrue("Readable request details are included below the QR", image.height > 608)
            image.recycle()
        } finally { file.delete() }
    }
    @Test fun pendingSaveCompletesAfterTheBankingScreenIsDisposed() {
        val picker = Picker()
        val visible = androidx.compose.runtime.mutableStateOf(true)
        lateinit var model: RecipientQrSaveModel
        compose.setContent { CompositionLocalProvider(androidx.activity.compose.LocalActivityResultRegistryOwner provides picker) {
            SantaCruzTheme { RecipientQrSaveHost { if (visible.value) RecipientShareScreen(account, false, {}) } }
        } }
        compose.onNodeWithTag("recipient-share-save").performClick()
        compose.runOnIdle {
            model = androidx.lifecycle.ViewModelProvider(compose.activity)[RecipientQrSaveModel::class.java]
            visible.value = false
        }
        val file = java.io.File.createTempFile("qr-disposed-test", ".png", compose.activity.cacheDir)
        try {
            compose.runOnIdle { picker.result(android.net.Uri.fromFile(file)) }
            // PNG headers can reach the file before compression and stream closure finish.
            compose.waitUntil(30_000) { model.saved }
            val image = android.graphics.BitmapFactory.decodeFile(file.path)
            assertNotNull(image)
            image.recycle()
        } finally { file.delete() }
    }

    @Test fun requestedQrSnapshotSurvivesActivityRecreation() {
        lateinit var model: RecipientQrSaveModel
        val file = java.io.File.createTempFile("qr-recreated-test", ".png", compose.activity.cacheDir)
        compose.activityRule.scenario.onActivity {
            model = androidx.lifecycle.ViewModelProvider(it)[RecipientQrSaveModel::class.java]
            model.prepare(android.graphics.Bitmap.createBitmap(8, 8, android.graphics.Bitmap.Config.ARGB_8888))
        }
        try {
            compose.activityRule.scenario.recreate()
            compose.activityRule.scenario.onActivity {
                val restored = androidx.lifecycle.ViewModelProvider(it)[RecipientQrSaveModel::class.java]
                assertSame(model, restored)
                assertNotNull(restored.pending)
                restored.result(android.net.Uri.fromFile(file))
            }
            compose.waitUntil(30_000) { model.saved }
            val image = android.graphics.BitmapFactory.decodeFile(file.path)
            assertEquals(8, image.width)
            image.recycle()
        } finally { file.delete() }
    }

    @Test fun failedSaveReportsErrorAndAllowsRetry() {
        val picker = Picker()
        compose.setContent { CompositionLocalProvider(androidx.activity.compose.LocalActivityResultRegistryOwner provides picker) {
            SantaCruzTheme { RecipientShareScreen(account, false, {}) }
        } }
        compose.onNodeWithTag("recipient-share-save").performClick()
        compose.runOnIdle { picker.result(android.net.Uri.parse("content://invalid.qr.test/destination")) }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(compose.activity.getString(R.string.qr_save_failed)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("recipient-share-save").assertIsEnabled()
        compose.onNodeWithText(compose.activity.getString(R.string.qr_saved)).assertDoesNotExist()
    }
    @Test fun printOpensAndroidPrintPreview() {
        show()
        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val activity = compose.activity
        val automation = instrumentation.uiAutomation
        compose.onNodeWithTag("recipient-share-print").performClick()
        try {
            compose.waitUntil(15_000) { automation.rootInActiveWindow?.packageName?.toString() == "com.android.printspooler" }
        } finally {
            if (automation.rootInActiveWindow?.packageName?.toString() == "com.android.printspooler")
                assertTrue(automation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK))
        }
        compose.waitUntil(15_000) {
            var focused = false
            instrumentation.runOnMainSync { focused = activity.hasWindowFocus() }
            focused
        }
        compose.onNodeWithTag("recipient-share-print").assertIsEnabled()
    }
}
