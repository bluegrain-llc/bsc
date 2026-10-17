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
    fun log(event: JSONObject) { File(folder, "events.jsonl").appendText(event.put("epochMs", System.currentTimeMillis()).toString() + "\n") }
    fun screenshot() {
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
    fun input(type: String, windowX: Float, windowY: Float, endWindowY: Float? = null) {
        if(ShowcaseScript.fast)return
        val draw = Runnable {
            val view = WindowInspector.getGlobalWindowViews().lastOrNull { it.isShown && it.hasWindowFocus() } as? ViewGroup
                ?: error("Capture requires a focused native window")
            val origin = IntArray(2);view.getLocationOnScreen(origin)
            val event = JSONObject().put("type",type).put("x",windowX + origin[0]).put("y",windowY + origin[1])
            if (endWindowY != null) event.put("endX",windowX + origin[0]).put("endY",endWindowY + origin[1])
            log(event)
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

fun SemanticsNodeInteraction.showcaseClick(): SemanticsNodeInteraction {
    if(fetchSemanticsNode().boundsInWindow.isEmpty) performScrollTo()
    assertIsDisplayed()
    val action=ShowcaseScript.action(this)
    if(ShowcaseScript.quietSetup(action)) { performClick();return this }
    ShowcaseScript.before(action)
    val point=fetchSemanticsNode().boundsInWindow.center
    performTouchInput { ShowcasePacing.input("tap",point.x,point.y);click() }
    try { fetchSemanticsNode() } catch (_: AssertionError) {
    } catch (failure: IllegalStateException) {
        if(failure.message?.startsWith("No compose hierarchies found")!=true)throw failure
    }
    ShowcaseScript.after(action)
    return this
}
fun SemanticsNodeInteraction.showcaseTextInput(text: String): SemanticsNodeInteraction {
    val action=ShowcaseScript.action(this)
    if(ShowcaseScript.quietSetup(action)) { performTextInput(text);return this }
    ShowcaseScript.rejectManualSms(action)
    ShowcaseScript.before(action)
    val paste=text.length>100 && text.startsWith("{")
    ShowcasePacing.log(JSONObject().put("type",if(paste)"paste" else "typing").put("characters",text.length).put("action",action))
    if(paste)performTextInput(text) else {
        val original = fetchSemanticsNode().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.EditableText)?.text.orEmpty()
        text.indices.forEach { index ->
            performTextReplacement(original + text.take(index + 1))
            fetchSemanticsNode() // Apply selection/composition before the next character; avoid stale IME cursors.
            if(!ShowcaseScript.fast)Thread.sleep(130)
        }
    }
    fetchSemanticsNode()
    ShowcaseScript.hold(if(paste)"paste" else "read",ShowcaseScript.timing.getLong("afterTypingMs"))
    return this
}
fun showcaseHold(millis: Long = 6000) { ShowcaseScript.begin();ShowcaseScript.hold("read",millis) }
fun SemanticsNodeInteraction.showcaseSwipe(up: Boolean): SemanticsNodeInteraction {
    ShowcaseScript.before("swipe")
    val bounds=fetchSemanticsNode().boundsInWindow
    val y=bounds.top+bounds.height*(if(up)0.72f else 0.38f)
    val end=bounds.top+bounds.height*(if(up)0.38f else 0.72f)
    performTouchInput {
        ShowcasePacing.input("swipe",bounds.center.x,y,end)
        swipe(Offset(width/2f,height*(if(up)0.72f else 0.38f)),Offset(width/2f,height*(if(up)0.38f else 0.72f)),600L)
    }
    fetchSemanticsNode();ShowcaseScript.hold("navigation",3500);return this
}
