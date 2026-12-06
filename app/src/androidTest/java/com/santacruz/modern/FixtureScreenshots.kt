package com.santacruz.modern

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.ParcelFileDescriptor
import android.view.WindowManager
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.test.espresso.Espresso
import androidx.test.espresso.matcher.RootMatchers
import androidx.test.espresso.matcher.ViewMatchers
import androidx.test.platform.app.InstrumentationRegistry

/** Captures only fictional login fixtures on an explicitly selected emulator. */
internal fun captureFictionalLoginDialog(compose: ComposeTestRule, target: SemanticsNodeInteraction? = null): Bitmap {
    val shell = InstrumentationRegistry.getInstrumentation().uiAutomation
        .executeShellCommand("getprop ro.kernel.qemu")
    val emulator = ParcelFileDescriptor.AutoCloseInputStream(shell).bufferedReader().use { it.readText().trim() }
    check(emulator == "1") { "Fictional dialog capture is confined to emulators." }
    compose.waitForIdle()
    val image = if (Build.VERSION.SDK_INT >= 28) {
        compose.onNodeWithTag("live-login-viewport").captureToImage().asAndroidBitmap()
    } else {
        // Compose captureToImage cannot capture dialog windows below API 28.
        // Draw this test-owned view in-process; never clear FLAG_SECURE or use
        // an OS screenshot of another window (which would hide secure content).
        captureFictionalModalWindow(compose)
    }
    val readable = if (image.config == Bitmap.Config.HARDWARE) checkNotNull(image.copy(Bitmap.Config.ARGB_8888, false)) else image
    val colors = mutableSetOf<Int>()
    for (y in 0 until readable.height step maxOf(1, readable.height / 64)) {
        for (x in 0 until readable.width step maxOf(1, readable.width / 64)) colors += readable.getPixel(x, y)
    }
    check(colors.size > 2) { "The fictional dialog capture is blank or uniformly obscured." }
    if (target == null) return readable
    val bounds = target.fetchSemanticsNode().boundsInWindow
    val left = kotlin.math.floor(bounds.left).toInt().coerceAtLeast(0)
    val top = kotlin.math.floor(bounds.top).toInt().coerceAtLeast(0)
    val right = kotlin.math.ceil(bounds.right).toInt().coerceAtMost(readable.width)
    val bottom = kotlin.math.ceil(bounds.bottom).toInt().coerceAtMost(readable.height)
    check(right > left && bottom > top) { "The fictional dialog target has no visible drawable bounds." }
    return Bitmap.createBitmap(readable, left, top, right - left, bottom - top)
}

/** API-independent in-process capture of a secure test-owned modal and optional text crop. */
internal fun captureFictionalModalWindow(compose: ComposeTestRule, target: SemanticsNodeInteraction? = null,
    includeActivityBackdrop: Boolean = false): Bitmap {
    val shell = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("getprop ro.kernel.qemu")
    check(ParcelFileDescriptor.AutoCloseInputStream(shell).bufferedReader().use { it.readText().trim() } == "1")
    compose.waitForIdle()
    var captured: Bitmap? = null
    Espresso.onView(ViewMatchers.isRoot()).inRoot(RootMatchers.isDialog()).check { root, failure ->
        if (failure != null) throw failure
        check((root.layoutParams as WindowManager.LayoutParams).flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
        check(root.width > 0 && root.height > 0)
        val backdrop = if (includeActivityBackdrop) {
            var context = root.context
            while (context is android.content.ContextWrapper && context !is android.app.Activity && context.baseContext !== context) {
                context = context.baseContext
            }
            val activity = checkNotNull(context as? android.app.Activity)
            check(activity.packageName == InstrumentationRegistry.getInstrumentation().targetContext.packageName)
            check(activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
            activity.window.decorView.also {
                check(it.width == root.width && it.height == root.height) { "Modal and Activity capture bounds differ" }
                val activityOrigin = IntArray(2); val modalOrigin = IntArray(2)
                it.getLocationOnScreen(activityOrigin); root.getLocationOnScreen(modalOrigin)
                check(activityOrigin.contentEquals(modalOrigin)) { "Modal and Activity capture origins differ" }
            }
        } else null
        captured = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also {
            val canvas = Canvas(it)
            // Draw the actual retained Activity before the translucent modal scrim.
            // Both secure, test-owned views remain in-process; no synthetic backing.
            backdrop?.draw(canvas)
            root.draw(canvas)
        }
    }
    val image = checkNotNull(captured)
    if (target == null) return image
    val bounds = target.fetchSemanticsNode().boundsInWindow
    val left = kotlin.math.floor(bounds.left).toInt().coerceAtLeast(0)
    val top = kotlin.math.floor(bounds.top).toInt().coerceAtLeast(0)
    val right = kotlin.math.ceil(bounds.right).toInt().coerceAtMost(image.width)
    val bottom = kotlin.math.ceil(bounds.bottom).toInt().coerceAtMost(image.height)
    check(right > left && bottom > top)
    return Bitmap.createBitmap(image, left, top, right - left, bottom - top)
}

/** Engineering captures of production composables with fictional transports only. */
internal fun captureClassicFixture(compose: ComposeTestRule, name: String, dialog: Boolean = false, modalWindow: Boolean = false) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    if (InstrumentationRegistry.getArguments().getString("captureClassic") != "true") return
    val shell = instrumentation.uiAutomation.executeShellCommand("getprop ro.kernel.qemu")
    check(ParcelFileDescriptor.AutoCloseInputStream(shell).bufferedReader().use { it.readText().trim() } == "1")
    compose.waitForIdle()
    val bitmap = if (modalWindow || dialog) {
        // Include the complete drawable modal window; the
        // login content node excludes the system navigation area on API 35.
        // Draw in-process without disabling screenshot protection or using OS capture.
        captureFictionalModalWindow(compose, includeActivityBackdrop = modalWindow)
    } else compose.onRoot().captureToImage().asAndroidBitmap()
    val readable = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false)!! else bitmap
    val colors = mutableSetOf<Int>()
    // Sparse tablet landing screens need enough samples to include text edges;
    // keep the same color-variety requirement for blank/obscured image rejection.
    for (y in 0 until readable.height step maxOf(1, readable.height / 256))
        for (x in 0 until readable.width step maxOf(1, readable.width / 256)) {
            val pixel = readable.getPixel(x, y)
            check(android.graphics.Color.alpha(pixel) == 255) { "Incomplete fictional window composition" }
            colors += pixel
        }
    check(colors.size > 8) { "Blank or obscured fictional capture (${colors.size} sampled colors)" }
    val variant = InstrumentationRegistry.getArguments().getString("captureVariant", "phone-light")
    check(variant.matches(Regex("[a-z0-9-]+")))
    val directory = java.io.File(instrumentation.targetContext.getExternalFilesDir(null), "classic-qa/$variant").apply { mkdirs() }
    java.io.File(directory, name + ".png").outputStream().use { readable.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
