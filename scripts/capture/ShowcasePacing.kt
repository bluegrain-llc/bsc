package com.santacruz.modern

import android.animation.ValueAnimator
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.Looper
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.getOrNull
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import java.io.File

/** Copied into a disposable API35 instrumentation checkout, never production. */
object ShowcasePacing {
    val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    val folder get() = File(instrumentation.targetContext.getExternalFilesDir(null), "showcase").apply { mkdirs() }
    var sequence = 0
    @Synchronized
    fun log(event: JSONObject) { File(folder, "events.jsonl").appendText(event.put("epochMs", System.currentTimeMillis()).toString() + "\n") }
    fun screenshot() {
        // A native tap can replace its Compose window. Synchronize globally rather
        // than fetching the destroyed node, so a reading hold starts on drawn UI.
        androidx.test.espresso.Espresso.onIdle()
        instrumentation.waitForIdleSync()
        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
            val name = "screen-${sequence++.toString().padStart(3, '0')}.png"
            File(folder, name).outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bitmap.recycle()
            log(JSONObject().put("type","screenshot").put("file",name))
        }
    }
    // Called INSIDE performTouchInput, after Compose has synchronized the node.
    // No Compose/ Espresso idle wait can separate the ring from input dispatch.
    fun input(type: String, windowX: Float, windowY: Float, endWindowY: Float? = null, action: String = type) {
        // Dialog dismissal can briefly leave every application window unfocused.
        // Fast rehearsals expose that transition because reading holds are skipped.
        // Wait for the real window rather than drawing a marker on a stale one.
        if (Looper.myLooper() != Looper.getMainLooper()) {
            val deadline = android.os.SystemClock.uptimeMillis() + 5000
            var focused = false
            while (!focused && android.os.SystemClock.uptimeMillis() < deadline) {
                instrumentation.runOnMainSync {
                    focused = WindowInspector.getGlobalWindowViews().any { it.isShown && it.hasWindowFocus() }
                }
                if (!focused) Thread.sleep(25)
            }
            check(focused) { "Capture requires a focused native window" }
        }
        val draw = Runnable {
            val view = WindowInspector.getGlobalWindowViews().lastOrNull { it.isShown && it.hasWindowFocus() } as? ViewGroup
                ?: error("Capture requires a focused native window")
            val origin = IntArray(2);view.getLocationOnScreen(origin)
            val event = JSONObject().put("type",type).put("action",action).put("x",windowX + origin[0]).put("y",windowY + origin[1])
            if (endWindowY != null) event.put("endX",windowX + origin[0]).put("endY",endWindowY + origin[1])
            log(event)
            if (ShowcaseScript.fast) return@Runnable
            var progress = 0f
            val mark = object : Drawable() {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
                override fun draw(canvas: Canvas) {
                    val radius = 14f + 60f * progress
                    fun stroke(color: Int,width: Float) {
                        paint.color=color;paint.strokeWidth=width;paint.alpha=((1-progress)*255).toInt()
                        canvas.drawCircle(windowX,windowY,radius,paint)
                        if (endWindowY != null) {
                            val direction=if(endWindowY<windowY)1f else -1f
                            canvas.drawLine(windowX,windowY,windowX,endWindowY,paint)
                            canvas.drawLine(windowX,endWindowY,windowX-20,endWindowY+30*direction,paint)
                            canvas.drawLine(windowX,endWindowY,windowX+20,endWindowY+30*direction,paint)
                        }
                    }
                    stroke(Color.BLACK,10f);stroke(Color.rgb(204,255,128),5f)
                }
                override fun setAlpha(alpha: Int) {}
                override fun setColorFilter(filter: ColorFilter?) {}
                @Deprecated("Drawable API") override fun getOpacity() = PixelFormat.TRANSLUCENT
            }
            mark.setBounds(0,0,view.width,view.height);view.overlay.add(mark)
            ValueAnimator.ofFloat(0f,1f).apply {
                duration=1000
                addUpdateListener { progress=it.animatedValue as Float;mark.invalidateSelf();if(progress>=1)view.overlay.remove(mark) }
                start()
            }
        }
        if(Looper.myLooper()==Looper.getMainLooper())draw.run() else instrumentation.runOnMainSync(draw)
    }
}

/** Hide only a visible IME; never send Back that could dismiss a dialog. */
fun showcaseHideKeyboard() {
    val instrumentation = ShowcasePacing.instrumentation
    var hidden = false
    val hide = Runnable {
        val view = WindowInspector.getGlobalWindowViews().lastOrNull { it.isShown && it.hasWindowFocus() }
        if (view != null && androidx.core.view.ViewCompat.getRootWindowInsets(view)
                ?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) == true) {
            val manager = view.context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            hidden = manager.hideSoftInputFromWindow(view.windowToken, 0)
        }
    }
    if (Looper.myLooper() == Looper.getMainLooper()) hide.run() else instrumentation.runOnMainSync(hide)
    if (hidden && !ShowcaseScript.quietSetup("live-login")) {
        ShowcasePacing.log(JSONObject().put("type", "keyboard-hide").put("method", "InputMethodManager"))
    }
    if (Looper.myLooper() != Looper.getMainLooper()) instrumentation.waitForIdleSync()
}

fun SemanticsNodeInteraction.showcaseClick(): SemanticsNodeInteraction {
    val action = ShowcaseScript.action(this)
    if (ShowcaseScript.quietSetup(action)) { performClick(); return this }
    if (!fetchSemanticsNode().config.contains(androidx.compose.ui.semantics.SemanticsActions.SetText)) showcaseHideKeyboard()
    assertIsDisplayed()
    ShowcaseScript.before(action)
    val point = fetchSemanticsNode().boundsInWindow.center
    performTouchInput { ShowcasePacing.input("tap", point.x, point.y, action = action); click() }
    // A click may legitimately destroy its node/window. Do not fetch it again.
    ShowcaseScript.after(action)
    return this
}

private fun SemanticsNodeInteraction.captureText(text: String, replace: Boolean): SemanticsNodeInteraction {
    val action = ShowcaseScript.action(this)
    if (ShowcaseScript.quietSetup(action)) {
        if (replace) performTextReplacement(text) else performTextInput(text)
        return this
    }
    ShowcaseScript.rejectManualSms(action)
    ShowcaseScript.before(action)
    val paste = text.length > 100 && text.startsWith("{")
    ShowcasePacing.log(JSONObject().put("type", if (paste) "paste" else "typing")
        .put("characters", text.length).put("action", action).put("replacement", replace))
    if (paste || ShowcaseScript.fast) {
        if (replace) performTextReplacement(text) else performTextInput(text)
    } else {
        if (replace) performTextClearance()
        // Preserve actual selection/cursor semantics; never replace a password with a guessed prefix.
        text.forEach { character ->
            performTextInput(character.toString())
            fetchSemanticsNode() // Synchronize input/selection before sending the next character.
            if (!ShowcaseScript.fast) Thread.sleep(130)
        }
    }
    ShowcaseScript.hold(if (paste) "paste" else "read", ShowcaseScript.timing.getLong("afterTypingMs"))
    return this
}

fun SemanticsNodeInteraction.showcaseTextInput(text: String) = captureText(text, false)
fun SemanticsNodeInteraction.showcaseTextReplacement(text: String) = captureText(text, true)
fun SemanticsNodeInteraction.showcaseTextClearance(): SemanticsNodeInteraction {
    val action = ShowcaseScript.action(this)
    if (ShowcaseScript.quietSetup(action)) { performTextClearance(); return this }
    ShowcaseScript.before(action)
    performTextClearance()
    ShowcasePacing.log(JSONObject().put("type", "clear-text").put("action", action))
    ShowcaseScript.after(action)
    return this
}
fun SemanticsNodeInteraction.showcaseImeAction(): SemanticsNodeInteraction {
    val action = ShowcaseScript.action(this)
    if (ShowcaseScript.quietSetup(action)) { performImeAction(); return this }
    ShowcaseScript.before(action)
    ShowcasePacing.log(JSONObject().put("type", "ime-action").put("action", action))
    performImeAction()
    ShowcaseScript.after(action)
    return this
}

// Compose's semantic scrolling has no physical touch path. Log it honestly, without a fake swipe ring.
fun SemanticsNodeInteraction.showcaseScrollTo(): SemanticsNodeInteraction {
    val action = ShowcaseScript.action(this)
    if (ShowcaseScript.quietSetup(action)) return performScrollTo()
    ShowcaseScript.begin()
    performScrollTo()
    ShowcasePacing.log(JSONObject().put("type", "semantic-scroll").put("action", action))
    return this
}
fun SemanticsNodeInteraction.showcaseScrollToNode(matcher: SemanticsMatcher): SemanticsNodeInteraction {
    if (ShowcaseScript.quietSetup("native-control")) return performScrollToNode(matcher)
    ShowcaseScript.begin()
    performScrollToNode(matcher)
    ShowcasePacing.log(JSONObject().put("type", "semantic-scroll").put("action", "scroll-to-node"))
    return this
}
fun showcaseHold(millis: Long = 6000) { ShowcaseScript.begin(); ShowcaseScript.hold("read", millis) }
fun SemanticsNodeInteraction.showcaseSwipe(up: Boolean): SemanticsNodeInteraction {
    ShowcaseScript.before("swipe")
    val bounds = fetchSemanticsNode().boundsInWindow
    val y = bounds.top + bounds.height * (if (up) 0.72f else 0.38f)
    val end = bounds.top + bounds.height * (if (up) 0.38f else 0.72f)
    performTouchInput {
        ShowcasePacing.input("swipe", bounds.center.x, y, end)
        swipe(Offset(width / 2f, height * (if (up) 0.72f else 0.38f)), Offset(width / 2f, height * (if (up) 0.38f else 0.72f)), 600L)
    }
    ShowcaseScript.hold("navigation", 3500)
    return this
}

fun SemanticsNodeInteraction.showcaseScrollToIndex(index: Int): SemanticsNodeInteraction {
    if (ShowcaseScript.quietSetup("native-control")) return performScrollToIndex(index)
    ShowcaseScript.begin()
    performScrollToIndex(index)
    ShowcasePacing.log(JSONObject().put("type", "semantic-scroll").put("action", "scroll-to-index").put("index", index))
    return this
}
fun android.app.UiAutomation.showcaseGlobalAction(action: Int): Boolean {
    ShowcaseScript.before("system-action")
    val result = performGlobalAction(action)
    ShowcasePacing.log(JSONObject().put("type", "system-action").put("actionId", action).put("accepted", result))
    ShowcaseScript.after("system-action")
    return result
}
fun androidx.activity.OnBackPressedDispatcher.showcaseBackPressed() {
    val mainThread = Looper.myLooper() == Looper.getMainLooper()
    if (mainThread) ShowcaseScript.begin() else ShowcaseScript.before("system-back")
    onBackPressed()
    ShowcasePacing.log(JSONObject().put("type", "system-back").put("method", "OnBackPressedDispatcher"))
    // Main-thread callbacks must return so Compose can render the Back destination.
    if (!mainThread) ShowcaseScript.after("system-back")
}
