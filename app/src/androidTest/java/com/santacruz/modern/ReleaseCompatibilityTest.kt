package com.santacruz.modern

import android.system.Os
import android.system.OsConstants
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Select only on an explicit 16 KB emulator; no bank requests or model downloads. */
class ReleaseCompatibilityTest {
    @Test fun nativeLibrariesLoadWithSixteenKiBPages() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("pageSize16k") == "true")
        assertEquals(16384L, Os.sysconf(OsConstants._SC_PAGESIZE))
        System.loadLibrary("androidx.graphics.path")
        System.loadLibrary("translate_jni")
    }
}
