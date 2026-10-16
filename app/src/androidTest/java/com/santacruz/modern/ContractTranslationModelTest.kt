package com.santacruz.modern

import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.translation.OnDeviceContractTranslator
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Assert.*
import org.junit.Test

class ContractTranslationModelTest {
    /** Opt-in model download on an explicitly selected emulator; synthetic text only. */
    @Test fun downloadedModelTranslatesSyntheticSpanishOnDevice() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("translationModelSmoke") == "true")
        val result = runBlocking { OnDeviceContractTranslator.translate("Este contrato es ficticio. No autoriza pagos.", "en") }
        assertTrue(result.contains("contract", ignoreCase = true))
        assertTrue(result.contains("payment", ignoreCase = true))
        assertFalse(result.contains("Este contrato"))
    }
}
