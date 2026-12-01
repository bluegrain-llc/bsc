package com.santacruz.modern

import android.os.Bundle
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.runner.Description
import org.junit.runner.notification.RunListener

/** Report test durations without changing the runner's pass/fail or isolation rules. */
class CiTimingListener : RunListener() {
    private val started = mutableMapOf<Description, Long>()

    override fun testStarted(description: Description) {
        started[description] = SystemClock.elapsedRealtime()
    }

    override fun testFinished(description: Description) {
        val start = started.remove(description) ?: return
        val timing = JSONObject()
            .put("classname", description.className)
            .put("name", description.methodName)
            .put("milliseconds", SystemClock.elapsedRealtime() - start)
        InstrumentationRegistry.getInstrumentation().sendStatus(2, Bundle().apply {
            putString("ciTiming", timing.toString())
        })
    }
}
