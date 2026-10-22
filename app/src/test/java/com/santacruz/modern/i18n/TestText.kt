package com.santacruz.modern.i18n

import com.santacruz.modern.R
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/** Read the same Spanish catalog as Android without making pure domain tests use Android. */
private val spanishStrings by lazy {
    File("src/main/res/values").listFiles().orEmpty().filter { it.extension == "xml" }.sortedBy { it.name }.flatMap { source ->
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(source).getElementsByTagName("string")
        (0 until nodes.length).map { index ->
            val node = nodes.item(index)
            node.attributes.getNamedItem("name").nodeValue to node.textContent.replace("\\'", "'").replace("\\\"", "\"").replace("\\n", "\n")
        }
    }.toMap()
}
fun CharSequence.spanish(): String = when (this) {
    is ResourceText -> {
        val name = R.string::class.java.fields.first { it.getInt(null) == id }.name
        String.format(Locale.forLanguageTag("es-DO"), spanishStrings.getValue(name),
            *arguments.map { if (it is CharSequence) it.spanish() else it }.toTypedArray())
    }
    is JoinedText -> parts.joinToString("") { it.spanish() }
    else -> toString()
}
