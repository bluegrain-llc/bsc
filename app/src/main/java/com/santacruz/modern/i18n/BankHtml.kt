package com.santacruz.modern.i18n

import android.text.Html

/** Display-only conversion for bank prose. Never use for identifiers, user input or wire data. */
fun plainBankText(value: CharSequence): CharSequence = when (value) {
    is ResourceText, is PluralText -> value // Keep resource arguments and locale resolution intact.
    is JoinedText -> JoinedText(value.parts.map(::plainBankText))
    is String -> bankHtmlText(value)
    else -> value
}

private val htmlTag = Regex("</?(?:html|head|body|title|meta|link|style|script|div|p|br|hr|b|strong|i|em|u|s|span|font|a|img|h[1-6]|ul|ol|li|table|thead|tbody|tfoot|tr|td|th|blockquote|pre|small|sup|sub)(?=[\\s/>])", RegexOption.IGNORE_CASE)
private val entity = Regex("&(?:#[0-9]+|#x[0-9a-fA-F]+|[a-zA-Z][a-zA-Z0-9]+);")
private val nonVisible = Regex("<(head|style|script)\\b[^>]*>[\\s\\S]*?</\\1\\s*>", RegexOption.IGNORE_CASE)
private val comments = Regex("<!--[\\s\\S]*?-->")

private fun decodeEntities(value: String): String = entity.replace(value) {
    Html.fromHtml(it.value, Html.FROM_HTML_MODE_LEGACY).toString()
}

private fun bankHtmlText(value: String): String {
    if (value.isBlank()) return value // Preserve separators in JoinedText.
    var html = value
    // Some bank templates are entity-escaped HTML. Unwrap only while there is no
    // actual markup; never reparse the rendered text (which may contain literal <...>).
    repeat(3) {
        if (!htmlTag.containsMatchIn(html)) {
            val decoded = decodeEntities(html)
            if (decoded == html) return html
            html = decoded
        }
    }
    if (!htmlTag.containsMatchIn(html)) return html
    html = comments.replace(nonVisible.replace(html, ""), "")
    // Android's text converter does not separate table cells or rows.
    html = html.replace(Regex("</t[dh]\\s*>\\s*(?=<t[dh]\\b)", RegexOption.IGNORE_CASE), " · ")
        .replace(Regex("</tr\\s*>", RegexOption.IGNORE_CASE), "<br>")
    return Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString().replace('\uFFFC', ' ').trim()
}
