package com.santacruz.modern

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.ParcelFileDescriptor
import android.view.WindowManager
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeTestRule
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
        compose.onNodeWithTag("live-login-dialog").captureToImage().asAndroidBitmap()
    } else {
        // Compose captureToImage cannot capture dialog windows below API 28.
        // Draw this test-owned view in-process; never clear FLAG_SECURE or use
        // an OS screenshot of another window (which would hide secure content).
        var captured: Bitmap? = null
        Espresso.onView(ViewMatchers.isRoot()).inRoot(RootMatchers.isDialog()).check { root, failure ->
            if (failure != null) throw failure
            val flags = (root.layoutParams as WindowManager.LayoutParams).flags
            check(flags and WindowManager.LayoutParams.FLAG_SECURE != 0) { "The credential fixture must remain secure." }
            check(root.width > 0 && root.height > 0) { "The fixture window has no drawable bounds." }
            captured = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also {
                root.draw(Canvas(it))
            }
        }
        checkNotNull(captured)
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
