package com.devsquid.convertercamera

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.devsquid.convertercamera.domain.MLKitTextScanner
import com.google.mlkit.vision.text.TextRecognizer
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext.get

/** Uses the Koin graph started by [Application], which also runs in the instrumentation process. */
@RunWith(AndroidJUnit4::class)
class OcrModuleTest {

    @Test
    fun testTextRecognizerFactoryLifecycleAndRecreation() {
        val recognizer1 = get().get<TextRecognizer>()
        assertNotNull(recognizer1)

        // Close the first instance simulating ViewModel.onCleared closing the detector
        recognizer1.close()

        // Get second TextRecognizer instance simulating reopening the app or returning to camera
        val recognizer2 = get().get<TextRecognizer>()
        assertNotNull(recognizer2)

        assertNotSame(recognizer1, recognizer2)

        recognizer2.close()
    }

    @Test
    fun testScannersResolution() {
        val mlKitScanner = get().get<MLKitTextScanner>()
        assertNotNull(mlKitScanner)
        mlKitScanner.close()
    }
}
