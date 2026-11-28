package com.santacruz.modern.i18n

import android.content.Context
import androidx.annotation.StringRes
import androidx.annotation.PluralsRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

/** A resource key and unformatted arguments. Bank/user strings remain plain CharSequences. */
data class ResourceText(@StringRes val id: Int, val arguments: List<Any> = emptyList()) : CharSequence {
    // Diagnostic only. Display code must resolve with its Activity's locale, never the app context.
    override fun toString(): String = "ResourceText($id)"
    override val length: Int get() = toString().length
    override fun get(index: Int): Char = toString()[index]
    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = toString().subSequence(startIndex, endIndex)
}

data class JoinedText(val parts: List<CharSequence>) : CharSequence {
    // StringBuilder otherwise reads nested CharSequences one character at a time,
    // and each get() renders the entire child again.
    override fun toString(): String = parts.joinToString("") { it.toString() }
    override val length: Int get() = toString().length
    override fun get(index: Int): Char = toString()[index]
    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = toString().subSequence(startIndex, endIndex)
}

fun message(@StringRes id: Int, vararg arguments: Any): ResourceText = ResourceText(id, arguments.toList())
data class PluralText(@PluralsRes val id: Int, val quantity: Int, val arguments: List<Any>) : CharSequence {
    override fun toString() = "PluralText($id)"
    override val length: Int get() = toString().length
    override fun get(index: Int) = toString()[index]
    override fun subSequence(startIndex: Int, endIndex: Int) = toString().subSequence(startIndex, endIndex)
}
fun pluralMessage(@PluralsRes id: Int, count: Int, vararg arguments: Any): PluralText = PluralText(id, count, arguments.toList())
fun joinedText(vararg parts: CharSequence): CharSequence = JoinedText(parts.toList())
operator fun CharSequence.plus(other: CharSequence): CharSequence = joinedText(this, other)

fun CharSequence.resolve(context: Context): String = when (this) {
    is ResourceText -> {
        val args = arguments.map { if (it is CharSequence) it.resolve(context) else it }.toTypedArray()
        context.getString(id, *args)
    }
    is PluralText -> context.resources.getQuantityString(id, quantity, *arguments.map {
        if (it is CharSequence) it.resolve(context) else it
    }.toTypedArray())
    is JoinedText -> parts.joinToString("") { it.resolve(context) }
    is DecimalText -> render(context)
    else -> toString()
}

@Composable
fun localized(text: CharSequence): String {
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val locale = LocalAppLocale.current
    // Compose dialogs can cache their own ContextThemeWrapper resources on Android 8–12.
    // Our inherited locale also invalidates those windows and resolves their text in place.
    val displayContext = remember(context, configuration, locale) {
        if (locale == null || context.resources.configuration.locales[0] == locale) context
        else context.createConfigurationContext(android.content.res.Configuration(configuration).apply {
            setLocales(android.os.LocaleList(locale))
        })
    }
    return text.resolve(displayContext)
}

interface MessageFailure { val displayMessage: CharSequence }
val Throwable.displayMessage: CharSequence? get() = (this as? MessageFailure)?.displayMessage ?: message

fun joinText(parts: List<CharSequence>, separator: String): CharSequence = JoinedText(parts.flatMapIndexed { index, part -> if (index == 0) listOf(part) else listOf(separator, part) })
class MessageArgumentException(override val displayMessage: CharSequence) : IllegalArgumentException(displayMessage.toString()), MessageFailure
class MessageIOException(override val displayMessage: CharSequence) : java.io.IOException(displayMessage.toString()), MessageFailure
class MessageStateException(override val displayMessage: CharSequence) : IllegalStateException(displayMessage.toString()), MessageFailure
fun requireMessage(value: Boolean, lazyMessage: () -> CharSequence = { "Invalid value" }) {
    if (!value) throw MessageArgumentException(lazyMessage())
}
fun checkMessage(value: Boolean, lazyMessage: () -> CharSequence) {
    if (!value) throw MessageStateException(lazyMessage())
}

private data class DecimalText(val value: java.math.BigDecimal, val currency: String) : CharSequence {
    override fun toString() = "DecimalText([redacted])"
    override val length: Int get() = toString().length
    override fun get(index: Int) = toString()[index]
    override fun subSequence(startIndex: Int, endIndex: Int) = toString().subSequence(startIndex, endIndex)
    fun render(context: Context): String = (if (currency.isBlank()) "" else "$currency ") + java.text.NumberFormat.getNumberInstance(context.resources.configuration.locales[0]).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = maxOf(2, value.scale())
    }.format(value)
}
fun decimalText(value: java.math.BigDecimal, currency: String): CharSequence = DecimalText(value, currency)
fun moneyText(minor: Long, currency: com.santacruz.modern.data.Currency): CharSequence = decimalText(java.math.BigDecimal.valueOf(minor, 2),
    if (currency == com.santacruz.modern.data.Currency.DOP) "RD$" else "US$")

/** Parse recognized bank date formats only for display; never change the server value. */
fun displayDate(value: String): String {
    for (pattern in listOf("uuuu-MM-dd", "uuuu/MM/dd", "dd/MM/uuuu")) {
        val date = runCatching { java.time.LocalDate.parse(value,
            java.time.format.DateTimeFormatter.ofPattern(pattern).withResolverStyle(java.time.format.ResolverStyle.STRICT)) }.getOrNull()
        if (date != null) return date.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(DisplayLocale.current))
    }
    return value
}
