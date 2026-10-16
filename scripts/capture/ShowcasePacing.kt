package com.santacruz.modern

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.ViewGroup
import androidx.compose.ui.test.*
import androidx.compose.ui.geometry.Offset
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import java.io.File

/** Generated into the disposable instrumentation checkout only. No network or bank configuration. */
private object ShowcasePacing {
    val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    val folder get() = File(instrumentation.targetContext.getExternalFilesDir(null), "showcase").apply { mkdirs() }
    var sequence = 0
    fun log(event: JSONObject) { File(folder, "events.jsonl").appendText(event.put("epochMs", System.currentTimeMillis()).toString() + "\n") }
    fun screenshot() {
        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
            File(folder, "screen-${sequence++.toString().padStart(3, '0')}.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            bitmap.recycle()
        }
    }
    fun ring(x: Float, y: Float, endY: Float? = null) {
        val activities = androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
        instrumentation.runOnMainSync {
            val activity = activities.getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).firstOrNull() ?: return@runOnMainSync
            val view = activity.window.decorView as ViewGroup
            val point = IntArray(2); view.getLocationOnScreen(point)
            var progress = 0f
            val circle = object : Drawable() {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
                override fun draw(canvas: Canvas) {
                    val radius = 14f + 60f * progress
                    paint.alpha = ((1f - progress) * 255).toInt()
                    paint.color = Color.BLACK; paint.strokeWidth = 10f
                    canvas.drawCircle(x-point[0], y-point[1], radius, paint)
                    paint.color = Color.rgb(204,255,128); paint.strokeWidth = 5f
                    canvas.drawCircle(x-point[0], y-point[1], radius, paint)
                    if (endY != null) {
                        val direction = if (endY < y) 1f else -1f
                        paint.color = Color.BLACK;paint.strokeWidth = 12f
                        canvas.drawLine(x-point[0],y-point[1],x-point[0],endY-point[1],paint)
                        paint.color = Color.rgb(204,255,128);paint.strokeWidth = 6f
                        canvas.drawLine(x-point[0],y-point[1],x-point[0],endY-point[1],paint)
                        canvas.drawLine(x-point[0],endY-point[1],x-point[0]-20,endY-point[1]+30*direction,paint)
                        canvas.drawLine(x-point[0],endY-point[1],x-point[0]+20,endY-point[1]+30*direction,paint)
                    }
                }
                override fun setAlpha(alpha: Int) {}
                override fun setColorFilter(filter: ColorFilter?) {}
                @Deprecated("Drawable API") override fun getOpacity() = PixelFormat.TRANSLUCENT
            }
            circle.setBounds(0,0,view.width,view.height);view.overlay.add(circle)
            ValueAnimator.ofFloat(0f,1f).apply {
                duration = 1000
                addUpdateListener { progress = it.animatedValue as Float;circle.invalidateSelf();if(progress>=1f)view.overlay.remove(circle) }
                start()
            }
        }
    }
}

fun SemanticsNodeInteraction.showcaseClick(): SemanticsNodeInteraction {
    Thread.sleep(1000)
    ShowcasePacing.screenshot()
    val node = fetchSemanticsNode()
    val center = node.boundsInWindow.center
    ShowcasePacing.log(JSONObject().put("type","tap").put("x",center.x).put("y",center.y).put("semantics",node.config.toString()))
    ShowcasePacing.ring(center.x,center.y)
    performTouchInput { click() }
    Thread.sleep(3000)
    ShowcasePacing.screenshot()
    return this
}
fun SemanticsNodeInteraction.showcaseTextInput(text: String): SemanticsNodeInteraction {
    Thread.sleep(1000)
    ShowcasePacing.log(JSONObject().put("type","typing").put("characters",text.length))
    text.forEach { performTextInput(it.toString());Thread.sleep(130) }
    Thread.sleep(1500)
    ShowcasePacing.screenshot()
    return this
}
fun showcaseHold(millis: Long = 4000) {
    ShowcasePacing.screenshot();Thread.sleep(millis);ShowcasePacing.screenshot()
}
fun SemanticsNodeInteraction.showcaseSwipe(up: Boolean): SemanticsNodeInteraction {
    Thread.sleep(1000)
    val bounds = fetchSemanticsNode().boundsInWindow
    val x = bounds.center.x
    val y = bounds.top + bounds.height * (if (up) 0.72f else 0.38f)
    val end = bounds.top + bounds.height * (if (up) 0.38f else 0.72f)
    ShowcasePacing.log(JSONObject().put("type","swipe").put("x",x).put("y",y).put("endX",x).put("endY",end))
    ShowcasePacing.ring(x,y,end)
    performTouchInput {
        swipe(Offset(width / 2f, height * (if (up) 0.72f else 0.38f)),
            Offset(width / 2f, height * (if (up) 0.38f else 0.72f)), 600L)
    }
    Thread.sleep(3000);ShowcasePacing.screenshot();return this
}
