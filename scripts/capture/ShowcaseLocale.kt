package com.santacruz.modern

import android.content.res.Configuration
import androidx.compose.ui.test.*
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import org.json.JSONObject

/** Capture-only localization. Never maps real bank responses or production UI. */
object ShowcaseLocale {
    val language: String get() = InstrumentationRegistry.getArguments().getString("showcaseLanguage") ?: "es"
    val locale: Locale get() = Locale.forLanguageTag(if (language == "es") "es-DO" else if (language == "pt") "pt-BR" else language)
    val name: String get() = com.santacruz.modern.i18n.AppLanguage.supported.getValue(language)
    private val catalogue by lazy {
        JSONObject(InstrumentationRegistry.getInstrumentation().context.assets.open("showcase-localization.json")
            .bufferedReader().use { it.readText() })
    }
    private val rows get() = catalogue.getJSONArray("resources")
    private val fixtures get() = catalogue.getJSONObject("fixtures")
    private val placeholders = Regex("%([1-9][0-9]*)\\\$[sdf]")

    fun text(source: String): String {
        Regex("^(DOP|USD) ([0-9]+),([0-9]{2})$").matchEntire(source)?.let {
            val number = java.math.BigDecimal(it.groupValues[2] + "." + it.groupValues[3])
            val formatted = java.text.NumberFormat.getNumberInstance(locale).apply {
                minimumFractionDigits = 2; maximumFractionDigits = 2
            }.format(number)
            return it.groupValues[1] + " " + formatted
        }
        if (language == "es") return source
        // Exact UI labels and formatted messages use the app's own catalogues.
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            if (row.getString("es") == source) return row.getString(language)
        }
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            val original = row.getString("es")
            val slots = placeholders.findAll(original).toList()
            // Pass-through formats such as %1$s must never swallow arbitrary
            // fixture data before its explicit fictional-data translations.
            if (slots.isEmpty() || placeholders.replace(original, "").count { it.isLetter() } < 3) continue
            var pattern = ""
            var cursor = 0
            for (slot in slots) {
                pattern += Regex.escape(original.substring(cursor, slot.range.first)) + "(.+?)"
                cursor = slot.range.last + 1
            }
            pattern += Regex.escape(original.substring(cursor))
            val match = Regex(pattern).matchEntire(source) ?: continue
            val arguments = slots.mapIndexed { index, slot -> slot.groupValues[1] to match.groupValues[index + 1] }.toMap()
            return placeholders.replace(row.getString(language)) { arguments.getValue(it.groupValues[1]) }
        }
        // These values belong exclusively to the fictional capture transport.
        var result = source
        val keys = fixtures.keys().asSequence().toList().sortedByDescending { it.length }
        for (key in keys) result = result.replace(key, fixtures.getJSONObject(key).getString(language))
        return result
    }

    fun canonical(source: String): String {
        if (language == "es") return source
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            if (row.getString(language) == source) return row.getString("es")
        }
        return source
    }

    fun resources(): android.content.res.Resources {
        val host = InstrumentationRegistry.getInstrumentation().targetContext
        return host.createConfigurationContext(Configuration(host.resources.configuration).apply { setLocale(ShowcaseLocale.locale) }).resources
    }

    fun verify() {
        check(text("Página 1 de 2") == resources().getString(R.string.st_page, 1, 2))
        check(text("Guardar selección (2)") == resources().getString(R.string.st_save_selected, 2))
        check(text("Origen ficticio") == fixtures.getJSONObject("Origen ficticio").getString(language))
    }
}

fun androidx.compose.ui.test.SemanticsNodeInteractionsProvider.showcaseNodeWithText(text: String, substring: Boolean = false, ignoreCase: Boolean = false, useUnmergedTree: Boolean = false) =
    onNodeWithText(ShowcaseLocale.text(text), substring, ignoreCase, useUnmergedTree)
fun androidx.compose.ui.test.SemanticsNodeInteractionsProvider.showcaseAllNodesWithText(text: String, substring: Boolean = false, ignoreCase: Boolean = false, useUnmergedTree: Boolean = false) =
    onAllNodesWithText(ShowcaseLocale.text(text), substring, ignoreCase, useUnmergedTree)
fun showcaseHasText(text: String, substring: Boolean = false, ignoreCase: Boolean = false) = hasText(ShowcaseLocale.text(text), substring, ignoreCase)
fun androidx.compose.ui.test.SemanticsNodeInteractionsProvider.showcaseNodeWithContentDescription(label: String, substring: Boolean = false, ignoreCase: Boolean = false, useUnmergedTree: Boolean = false) =
    onNodeWithContentDescription(ShowcaseLocale.text(label), substring, ignoreCase, useUnmergedTree)
fun SemanticsNodeInteraction.showcaseAssertTextEquals(vararg values: String, includeEditableText: Boolean = true) = assertTextEquals(*values.map(ShowcaseLocale::text).toTypedArray(), includeEditableText = includeEditableText)
fun SemanticsNodeInteraction.showcaseAssertTextContains(value: String, substring: Boolean = false, ignoreCase: Boolean = false) = assertTextContains(ShowcaseLocale.text(value), substring, ignoreCase)
