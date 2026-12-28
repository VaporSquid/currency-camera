package com.vaporsquid.currencycamera.scanner.basic

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.camera.core.ImageProxy
import com.vaporsquid.currencycamera.scanner.api.TextParser
import com.vaporsquid.currencycamera.scanner.api.TextScanner
import com.vaporsquid.currencycamera.scanner.api.TextScanner.ScannedTextData
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * A straightforward price scanner: one pass of ML Kit's Latin text recognizer, and every word
 * that contains a number becomes a price.
 *
 * It's what the public source builds with. The released app uses the full scanner instead, which
 * also reads Japanese, Chinese and Korean labels, levels tilted photos, enhances the image for
 * OCR, and filters out numbers that aren't prices.
 *
 * @param textParser parses the numbers found into amounts.
 */
class BasicTextScanner(private val textParser: TextParser) : TextScanner {

    private val recognizer: TextRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    /** [tiltDegrees] is ignored. */
    override suspend fun recognizePrices(
        imageProxy: ImageProxy,
        sourceIsoCode: String,
        tiltDegrees: Float,
    ): List<ScannedTextData> {
        val [bitmap, rotationDegrees] = withContext(Dispatchers.Default) {
            imageProxy.use { it.toBitmap() to it.imageInfo.rotationDegrees }
        }
        return try {
            // ML Kit applies the rotation itself and returns boxes in the upright image.
            recognize(InputImage.fromBitmap(bitmap, rotationDegrees), sourceIsoCode)
        } finally {
            bitmap.recycle()
        }
    }

    override suspend fun recognizePrices(bitmap: Bitmap, sourceIsoCode: String): List<ScannedTextData> =
        recognize(InputImage.fromBitmap(bitmap, 0), sourceIsoCode)

    private suspend fun recognize(image: InputImage, sourceIsoCode: String): List<ScannedTextData> {
        val text = suspendCancellableCoroutine<Text> { cont ->
            recognizer.process(image)
                .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                .addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
        }
        return text.textBlocks.flatMap { it.lines }.flatMap { it.elements }.mapNotNull { element ->
            val box = element.boundingBox ?: return@mapNotNull null
            val number = NUMBER.find(element.text)?.value ?: return@mapNotNull null
            val parsed = textParser.parsePriceText(number, sourceIsoCode)
            val value = parsed.value
            if (parsed.status == TextParser.Status.MALFORMED || value == null || value <= BigDecimal.ZERO) {
                return@mapNotNull null
            }
            ScannedTextData(
                id = UUID.randomUUID().toString(),
                rect = RectF(box),
                originalValue = value,
                originalText = element.text,
                likelyNotPrice = false,
            )
        }
    }

    override fun close() {
        recognizer.close()
    }

    private companion object {
        /** Digits, optionally with separators between them, e.g. "1,200" or "3.50". */
        val NUMBER = Regex("""\d(?:[\d.,]*\d)?""")
    }
}
