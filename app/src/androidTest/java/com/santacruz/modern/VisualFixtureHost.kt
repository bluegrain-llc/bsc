package com.santacruz.modern

import android.content.ComponentName
import android.content.Intent
import android.os.ParcelFileDescriptor
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry

/** Full visual instrumentation is separate from the restricted signed upgrade harness. */
internal fun visualFixtureRule(): AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity> {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val visual = InstrumentationRegistry.getArguments().getString("visualCandidate") == "true"
    if (visual) requireVisualCandidate()
    val activityName = if (visual) MainActivity::class.java.name else ComponentActivity::class.java.name
    val rule = ActivityScenarioRule<ComponentActivity>(Intent().setComponent(
        ComponentName(instrumentation.targetContext.packageName, activityName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    return AndroidComposeTestRule(rule) { selected ->
        lateinit var activity: ComponentActivity
        selected.scenario.onActivity { activity = it }
        activity
    }
}

/** Replace the fresh candidate's consent surface with fictional production-composable fixtures. */
internal fun AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>.setFixtureContent(
    content: @Composable () -> Unit,
) {
    if (InstrumentationRegistry.getArguments().getString("visualCandidate") != "true") setContent(content)
    else {
        // MainActivity is a shipping host. Its fresh consent screen makes no bank request.
        // No fixture Activity, transport or instrumentation enters the production APK.
        runOnUiThread { activity.setContent(content = content) }
        runOnIdle { activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

/** Runs before test discovery or Activity launch in the distribution-signed visual runner. */
internal fun requireVisualCandidate() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    check(InstrumentationRegistry.getArguments().getString("visualCandidate") == "true")
    fun shell(command: String): String = ParcelFileDescriptor.AutoCloseInputStream(
        instrumentation.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText().trim() }
    val expected = InstrumentationRegistry.getArguments().getString("candidateSha256").orEmpty()
    check(expected.matches(Regex("[0-9a-f]{64}"))) { "Candidate hash is required" }
    check(shell("getprop ro.kernel.qemu") == "1") { "Visual candidates require an emulator" }
    for (binary in listOf("iptables", "ip6tables")) {
        check(shell("su 0 $binary -S OUTPUT").lineSequence().firstOrNull { it.startsWith("-A OUTPUT ") }
            ?.matches(Regex("-A OUTPUT ! -o lo -j REJECT(?: --reject-with [a-z0-9-]+)?")) == true) {
            "Guest network isolation is required"
        }
    }
    val apk = shell("pm path com.santacruz.modern").removePrefix("package:")
    check(apk.matches(Regex("/data/app/[A-Za-z0-9_./+=~-]+/base\\.apk"))) { "Unexpected candidate path" }
    check(shell("sha256sum $apk").substringBefore(' ') == expected) { "Installed candidate hash differs" }
}
