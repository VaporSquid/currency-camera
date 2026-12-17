package com.devsquid.convertercamera.business

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.camera.core.ImageProxy
import java.math.BigDecimal

interface TextScanner {

    /**
     * Recognizes prices in the given [imageProxy] and returns them converted.
     * Implementations are responsible for closing the [imageProxy].
     *
     * @param tiltDegrees how far, clockwise, the phone was rolled away from the upright image
     *   orientation when the frame was taken; 0 if unknown. Scanners that support it rotate the
     *   frame by this much before OCR so tilted text reads straight, and report the boxes rotated
     *   back ([ScannedTextData.rotation]). Others ignore it.
     */
    suspend fun recognizePrices(imageProxy: ImageProxy, tiltDegrees: Float = 0f): List<ScannedTextData>

    /**
     * Recognizes prices in an already upright (rotation-corrected) [bitmap]. Returned rects are in
     * the [bitmap]'s pixel space. The caller keeps ownership of the [bitmap]; it is not recycled.
     */
    suspend fun recognizePrices(bitmap: Bitmap): List<ScannedTextData>

    fun close()

    data class ScannedTextData(
        val id: String,
        /**
         * The text's box in the upright image's pixel space, before [rotation]: the box is drawn
         * rotated by [rotation] around this rect's center.
         */
        val rect: RectF,
        val originalValue: BigDecimal,
        val originalText: String,
        val replacementText: String,
        val likelyNotPrice: Boolean,
        /**
         * "-" or "+" printed before the price (discounts, add-ons), else "". [originalValue] is
         * the unsigned amount; the sign is prefixed to [replacementText].
         */
        val sign: String = "",
        /** Clockwise rotation, in degrees, of the text box around the center of [rect]. */
        val rotation: Float = 0f,
    )
}
