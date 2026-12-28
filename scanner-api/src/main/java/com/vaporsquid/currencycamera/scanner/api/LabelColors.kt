package com.vaporsquid.currencycamera.scanner.api

import android.graphics.Bitmap
import android.graphics.RectF

/**
 * Colors taken from the photo under a recognized price, so its converted label blends in: drawn
 * on the tag's own background in the tag's own ink.
 *
 * @property background ARGB color of the area around the printed text (opaque).
 * @property text ARGB color of the printed text (opaque), adjusted if needed to stay readable on
 *   [background].
 */
data class LabelColors(val background: Int, val text: Int)

/** Picks [LabelColors] for a recognized price from the photo it was found in. */
fun interface LabelColorSampler {

    /**
     * Samples the photo under a recognized text box.
     *
     * @param bitmap the upright image the box is in. Must be a software (readable) bitmap.
     * @param rect the box in [bitmap]'s pixel space, before [rotation].
     * @param rotation clockwise rotation, in degrees, of the box around [rect]'s center.
     * @return the colors, or null to draw the label in the theme's colors.
     */
    fun sample(bitmap: Bitmap, rect: RectF, rotation: Float): LabelColors?
}
