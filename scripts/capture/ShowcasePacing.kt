package com.santacruz.modern

import android.animation.ValueAnimator
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.Looper
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import java.io.File

/** Copied into a disposable API35 instrumentation checkout, never production. */
private object ShowcasePacing {
    val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    val folder get() = File(instrumentation.targetContext.getExternalFilesDir(null), "showcase").apply { mkdirs() }
    var sequence = 0
    fun log(event: JSONObject) { File(folder, "events.jsonl").appendText(event.put("epochMs", System.currentTimeMillis()).toString() + "\n") }
    fun screenshot() {
        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
            File(folder, "screen-${sequence++.toString().padStart(3, '0')}.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bitmap.recycle()
        }
    }
    // Called INSIDE performTouchInput, after Compose has synchronized the node.
    // No Compose/ Espresso idle wait can separate the ring from input dispatch.
    fun input(type: String, windowX: Float, windowY: Float, endWindowY: Float? = null) {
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
    // Make clipped controls visible, including a button in a long lazy-list item.
    if(fetchSemanticsNode().boundsInWindow.isEmpty) performScrollTo()
    assertIsDisplayed()
    Thread.sleep(1000)
    ShowcasePacing.screenshot()
    val point=fetchSemanticsNode().boundsInWindow.center
    performTouchInput {
        ShowcasePacing.input("tap",point.x,point.y)
        click()
    }
    // Advance the instrumentation frame clock before the readable post-action hold.
    // A navigation can legitimately remove this node after synchronization.
    try { fetchSemanticsNode() } catch (_: AssertionError) {
        // Navigation can remove the clicked node.
    } catch (failure: IllegalStateException) {
        // Android Sharesheet/print activities legitimately own the foreground.
        if (failure.message?.startsWith("No compose hierarchies found") != true) throw failure
    }
    Thread.sleep(2500)
    ShowcasePacing.screenshot()
    return this
}
fun SemanticsNodeInteraction.showcaseTextInput(text: String): SemanticsNodeInteraction {
    Thread.sleep(1000)
    ShowcasePacing.log(JSONObject().put("type","typing").put("characters",text.length))
    text.forEach { performTextInput(it.toString());Thread.sleep(130) }
    fetchSemanticsNode()
    Thread.sleep(1500);ShowcasePacing.screenshot();return this
}
fun showcaseHold(millis: Long = 4000) {
    ShowcasePacing.screenshot();Thread.sleep(millis);ShowcasePacing.screenshot()
}
fun SemanticsNodeInteraction.showcaseSwipe(up: Boolean): SemanticsNodeInteraction {
    Thread.sleep(1000)
    val bounds=fetchSemanticsNode().boundsInWindow
    val y=bounds.top+bounds.height*(if(up)0.72f else 0.38f)
    val end=bounds.top+bounds.height*(if(up)0.38f else 0.72f)
    performTouchInput {
        ShowcasePacing.input("swipe",bounds.center.x,y,end)
        swipe(Offset(width/2f,height*(if(up)0.72f else 0.38f)),
            Offset(width/2f,height*(if(up)0.38f else 0.72f)),600L)
    }
    fetchSemanticsNode()
    Thread.sleep(2500);ShowcasePacing.screenshot();return this
}
