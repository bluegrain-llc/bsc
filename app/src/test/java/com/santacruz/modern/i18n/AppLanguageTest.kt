package com.santacruz.modern.i18n

import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class AppLanguageTest {
    @Test fun systemPreferencesUseFirstSupportedLanguageAndPreserveRegion() {
        fun select(vararg tags: String) = AppLanguage.select(tags.map(Locale::forLanguageTag)).toLanguageTag()
        assertEquals("fr-CA", select("ja-JP", "fr-CA", "en-US"))
        assertEquals("es-MX", select("es-MX", "de-DE"))
        assertEquals("uk-UA", select("uk-UA", "ru-RU"))
        assertEquals("de-CH", select("ar", "de-CH"))
        assertEquals("ru-RU", select("ru-RU"))
        assertEquals("en-GB", select("en-GB"))
        assertEquals("pt-BR", select("ja-JP", "pt-BR", "en-US"))
        assertEquals("pt-PT", select("pt-PT", "es-DO"))
    }
    @Test fun unsupportedOrEmptyListsFallBackToSpanish() {
        assertEquals("es", AppLanguage.select(listOf(Locale.forLanguageTag("ar-SA"), Locale.JAPANESE, Locale.ITALIAN)).language)
        assertEquals("es", AppLanguage.select(emptyList()).language)
    }
    @Test fun onlyTheDeclaredLanguagesAreSupported() {
        assertEquals(setOf("es", "en", "de", "fr", "ru", "uk", "pt"), AppLanguage.supported.keys)
    }
}
