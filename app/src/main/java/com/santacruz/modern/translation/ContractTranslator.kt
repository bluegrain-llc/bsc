package com.santacruz.modern.translation

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

fun interface ContractTranslator {
    suspend fun translate(spanish: String, targetLanguage: String): String
}

/** Only language models are downloaded. Contract text is translated on-device and never logged. */
object OnDeviceContractTranslator : ContractTranslator {
    override suspend fun translate(spanish: String, targetLanguage: String): String {
        require(targetLanguage in setOf("en", "de", "fr", "ru", "uk", "pt"))
        require(spanish.isNotBlank() && spanish.length <= 500_000)
        val translator = Translation.getClient(TranslatorOptions.Builder()
            .setSourceLanguage("es").setTargetLanguage(targetLanguage).build())
        try {
            return withTimeout(240_000) {
                translator.downloadModelIfNeeded(DownloadConditions.Builder().requireWifi().build()).awaitResult()
                buildString {
                    for (part in translationParts(spanish)) {
                        currentCoroutineContext().ensureActive()
                        append(if (part.isBlank()) part else translator.translate(part).awaitResult().also { check(it.isNotBlank()) })
                    }
                }
            }
        } finally { translator.close() }
    }
}

/** Preserve paragraphs and whitespace while bounding each model invocation, without dropping text. */
internal fun translationParts(text: String): List<String> = buildList {
    for (line in Regex("[^\\r\\n]+|[\\r\\n]+").findAll(text).map { it.value }) {
        var start = 0
        while (start < line.length) {
            if (line[start].isWhitespace()) {
                var end = start + 1
                while (end < line.length && line[end].isWhitespace()) end++
                add(line.substring(start, end)); start = end
            } else {
                var end = minOf(start + 1000, line.length)
                if (end < line.length) {
                    val space = (end downTo start + 1).firstOrNull { line[it].isWhitespace() }
                    if (space != null) end = space
                    else if (line[end - 1].isHighSurrogate() && line[end].isLowSurrogate()) end--
                }
                while (end > start && line[end - 1].isWhitespace()) end--
                add(line.substring(start, end)); start = end
            }
        }
    }
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        if (continuation.isActive) {
            if (task.isSuccessful) continuation.resume(task.result)
            else continuation.resumeWithException(task.exception ?: IllegalStateException("Translation unavailable"))
        }
    }
}
