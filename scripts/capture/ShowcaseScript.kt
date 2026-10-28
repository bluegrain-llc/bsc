package com.santacruz.modern

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.ui.SmsAccessSettings
import org.json.JSONObject

/** Storyboard controls exist only in the disposable recording test APK. */
object ShowcaseScript {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val policyBytes by lazy { instrumentation.context.assets.open("showcase-script.json").use { it.readBytes() } }
    val policy by lazy { JSONObject(String(policyBytes, Charsets.UTF_8)) }
    val scriptHash by lazy { java.security.MessageDigest.getInstance("SHA-256").digest(policyBytes).joinToString("") { "%02x".format(it.toInt() and 0xff) } }
    val chapter get() = InstrumentationRegistry.getArguments().getString("showcaseChapter") ?: error("Explicit showcaseChapter required")
    private val settings get() = SmsAccessSettings(instrumentation.targetContext)
    val timing get() = policy.getJSONObject("timing")
    val fast get() = InstrumentationRegistry.getArguments().getString("showcaseFast") == "true"
    private var initialized = false
    private var insideTest = false
    private var started = false
    private var finished = false
    private var failed = false
    var quiet = false
        private set

    fun lifecycleRule() = org.junit.rules.TestRule { base, description ->
        object : org.junit.runners.model.Statement() {
            override fun evaluate() {
                start()
                var passed = false
                try {
                    base.evaluate()
                    check(finished && started && !failed) { "Capture test must start and finish a visible scene" }
                    passed = true
                } catch (failure: Throwable) {
                    fail(failure)
                    throw failure
                } finally {
                    // Runs after all fixture/rule cleanup. Never holds a destroyed Activity.
                    ShowcasePacing.log(JSONObject().put("type", "test-finished").put("passed", passed)
                        .put("test", description.className + "#" + description.methodName))
                    initialized = false
                    insideTest = false
                }
            }
        }
    }

    fun start() {
        check(!initialized) { "Capture lifecycle started twice" }
        initialized = true
        insideTest = false
        started = false
        finished = false
        failed = false
        ShowcasePacing.sequence = 0
        java.io.File(ShowcasePacing.folder, "events.jsonl").writeText("")
        quiet = policy.getJSONArray("chapters").let { array ->
            (0 until array.length()).map { array.getJSONObject(it) }.single { it.getString("id") == chapter }.getBoolean("quietSetup")
        }
    }

    fun enterTest() {
        check(initialized && !insideTest) { "Missing or duplicated capture lifecycle rule" }
        ShowcaseLocale.verify()
        com.santacruz.modern.i18n.DisplayLocale.current = ShowcaseLocale.locale
        insideTest = true
        // @Before fixtures may clear preferences; configure after them, before the body.
        settings.setPreferredMedium("SMS")
        if (chapter != "first-use") settings.setAssistanceEnabled(true)
        ShowcasePacing.log(JSONObject().put("type", "configuration").put("chapter", chapter)
            .put("language", ShowcaseLocale.language)
            .put("preferredMedium", settings.preferredMedium()).put("smsAssistanceEnabled", settings.assistanceEnabled())
            .put("storyboardRevision", policy.getInt("revision")).put("scriptSha256", scriptHash)
            .put("recordingMode", if (fast) "rehearsal" else "recording"))
    }

    fun fail(failure: Throwable) {
        if (failed) return
        failed = true
        // Exception messages may contain fixture inputs. Record type only.
        ShowcasePacing.log(JSONObject().put("type", "scene-failure").put("exception", failure.javaClass.name))
    }

    fun action(node: SemanticsNodeInteraction): String {
        val configuration = node.fetchSemanticsNode().config
        return configuration.getOrNull(SemanticsProperties.TestTag)
            ?: configuration.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }?.let(ShowcaseLocale::canonical)
            ?: configuration.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")?.let(ShowcaseLocale::canonical)
            ?: "native-control"
    }

    fun quietSetup(action: String) = !insideTest || (quiet && !started && action in setOf(
        "welcome-enter", "live-login-entry", "live-use-another-account", "live-username", "live-password", "live-login"
    ))

    fun begin() {
        check(initialized && insideTest && !finished && !failed) { "Scene cannot begin outside an active test body" }
        if (started) return
        started = true
        ShowcasePacing.log(JSONObject().put("type", "scene-start").put("preferredMedium", settings.preferredMedium()))
        hold("opening", timing.getLong("openingMs"))
    }

    fun hold(cue: String, millis: Long) {
        check(started && !finished && !failed) { "Hold outside an active scene: $cue" }
        check(millis >= 0) { "Negative capture hold" }
        if (!fast) ShowcasePacing.screenshot()
        ShowcasePacing.log(JSONObject().put("type", "hold").put("cue", cue).put("durationMs", millis))
        if (!fast) Thread.sleep(millis)
        if (!fast) ShowcasePacing.screenshot()
    }

    fun rule(action: String): JSONObject? {
        val rules = policy.getJSONArray("rules")
        for (i in 0 until rules.length()) {
            val rule = rules.getJSONObject(i)
            val matches = rule.getJSONArray("match")
            for (j in 0 until matches.length()) if (matches.getString(j) == action) return rule
        }
        return null
    }

    fun before(action: String) {
        begin()
        val rule = rule(action)
        val ms = rule?.optLong("beforeMs", timing.getLong("beforeActionMs")) ?: timing.getLong("beforeActionMs")
        if (ms >= 4000) hold(rule?.optString("cue", "read") ?: "read", ms) else if (!fast) Thread.sleep(ms)
    }

    fun after(action: String) {
        val rule = rule(action)
        val milliseconds = if (action in setOf("Enviar pago", "Enviar transferencia")) 3500L
            else rule?.optLong("afterMs", timing.getLong("afterNavigationMs")) ?: timing.getLong("afterNavigationMs")
        val cue = if (action == "confirm-submit" || action.endsWith("code-submit") || action == "Verificar cambio" || action == "native-token-answer-submit") "receipt"
            else rule?.optString("cue", "navigation") ?: "navigation"
        hold(cue, milliseconds)
    }

    fun rejectManualSms(action: String) {
        check(action !in setOf("live-challenge-token", "live-transaction-code", "live-payment-code", "live-beneficiaries-code", "live-card-answer", "native-token-answer")) {
            "Manual SMS entry is forbidden in the storyboard: $action"
        }
    }

    fun finish() {
        if (finished || failed || !insideTest) return
        check(started) { "Capture fixture never began a scene" }
        if (chapter != "first-use") check(settings.assistanceEnabled()) { "SMS assistance must be restored before fixture cleanup" }
        check(settings.preferredMedium() == "SMS") { "Every scene must restore SMS before fixture cleanup" }
        // Keep Activity alive through the final reading hold; generated @Test finally calls this before @After.
        hold("read", timing.getLong("endingMs"))
        ShowcasePacing.log(JSONObject().put("type", "scene-end").put("preferredMedium", "SMS")
            .put("smsAssistanceEnabled", settings.assistanceEnabled()))
        finished = true
    }
}

fun showcaseBeforeSms() { ShowcaseScript.begin(); ShowcaseScript.hold("sms-wait", ShowcaseScript.timing.getLong("smsEmptyMs")) }
fun showcaseAfterSms() {
    ShowcasePacing.log(JSONObject().put("type", "sms-autofill").put("method", "synthetic Android autofill callback").put("manualTyping", false))
    ShowcaseScript.hold("sms-filled", ShowcaseScript.timing.getLong("smsFilledMs"))
}
fun showcaseBeat(cue: String, millis: Long) { ShowcaseScript.begin(); ShowcaseScript.hold(cue, millis) }
