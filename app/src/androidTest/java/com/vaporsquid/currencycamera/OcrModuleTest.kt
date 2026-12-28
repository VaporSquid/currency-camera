package com.vaporsquid.currencycamera

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vaporsquid.currencycamera.scanner.api.LabelColorSampler
import com.vaporsquid.currencycamera.scanner.api.TextScanner
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext.get

/**
 * Checks the scanner module built into the app, whichever one it is. Uses the Koin graph started
 * by [Application], which also runs in the instrumentation process.
 */
@RunWith(AndroidJUnit4::class)
class OcrModuleTest {

    @Test
    fun eachScannerIsANewInstance() {
        // The camera screen closes its scanner when it's destroyed, so reopening it needs a new one.
        val scanner1 = get().get<TextScanner>()
        scanner1.close()
        val scanner2 = get().get<TextScanner>()
        assertNotSame(scanner1, scanner2)
        scanner2.close()
    }

    @Test
    fun labelColorSamplerResolves() {
        assertNotNull(get().get<LabelColorSampler>())
    }
}
