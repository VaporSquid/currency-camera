package com.vaporsquid.currencycamera.scanner.api

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.camera.core.ImageProxy
import java.math.BigDecimal

/**
 * Finds prices in an image. Scanners only read amounts; converting them into another currency is
 * up to the caller.
 */
interface TextScanner {

    /**
     * Recognizes prices in the given [imageProxy].
     * Implementations are responsible for closing the [imageProxy].
     *
     * @param sourceIsoCode ISO 4217 code of the currency the prices are in, e.g. "JPY". Used to
     *   read them: which script the labels are in, and how many decimals the currency has.
     * @param tiltDegrees how far, clockwise, the phone was rolled away from the upright image
     *   orientation when the frame was taken; 0 if unknown. Scanners that support it rotate the
     *   frame by this much before OCR so tilted text reads straight, and report the boxes rotated
     *   back ([ScannedTextData.rotation]). Others ignore it.
     * @return the prices found, with boxes in the pixel space of the full-size upright frame.
     */
    suspend fun recognizePrices(
        imageProxy: ImageProxy,
        sourceIsoCode: String,
        tiltDegrees: Float = 0f,
    ): List<ScannedTextData>

    /**
     * Recognizes prices in an already upright (rotation-corrected) [bitmap]. Returned rects are in
     * the [bitmap]'s pixel space. The caller keeps ownership of the [bitmap]; it is not recycled.
     *
     * @param sourceIsoCode ISO 4217 code of the currency the prices are in.
     */
    suspend fun recognizePrices(bitmap: Bitmap, sourceIsoCode: String): List<ScannedTextData>

    /** Releases the scanner's native resources. */
    fun close()

    data class ScannedTextData(
        val id: String,
        /**
         * The text's box in the upright image's pixel space, before [rotation]: the box is drawn
         * rotated by [rotation] around this rect's center.
         */
        val rect: RectF,
        /** The amount read, without its sign; see [sign]. */
        val originalValue: BigDecimal,
        /** The text the amount was read from, e.g. "¥1,200". */
        val originalText: String,
        /** True if the scanner thinks this number probably isn't a price, e.g. a quantity. */
        val likelyNotPrice: Boolean,
        /** "-" or "+" printed before the price (discounts, add-ons), else "". */
        val sign: String = "",
        /** Clockwise rotation, in degrees, of the text box around the center of [rect]. */
        val rotation: Float = 0f,
    )
}
