package com.vaporsquid.currencycamera.ui.camera

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.PreviewView
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaporsquid.currencycamera.R
import com.vaporsquid.currencycamera.domain.AmountFormatter
import com.vaporsquid.currencycamera.domain.PriceConverter
import com.vaporsquid.currencycamera.domain.isPossibleYenSignMisread
import com.vaporsquid.currencycamera.scanner.api.LabelColorSampler
import com.vaporsquid.currencycamera.scanner.api.LabelColors
import com.vaporsquid.currencycamera.scanner.api.TextScanner
import com.vaporsquid.currencycamera.scanner.api.TextScanner.ScannedTextData
import com.vaporsquid.currencycamera.ui.camera.CameraViewModel.Companion.MAX_GALLERY_IMAGE_SIDE
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.math.BigDecimal
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * ViewModel for the camera content: binds the camera, captures a frame, recognizes the prices on
 * it and exposes the result as converted overlays.
 *
 * All UI-facing state is published through a single [captureUiState], which is either the live
 * preview ([CaptureUiState.Camera]) or a captured image with its overlays ([CaptureUiState.Viewer]).
 *
 * @param textScanner Finds the prices in captured frames and gallery photos.
 * @param priceConverter Converts recognized amounts into the selected target currency.
 * @param camera Wrapper around the CameraX preview, capture and zoom controls.
 * @param amountFormatter Writes the converted amounts in the user's number style.
 * @param labelColorSampler Picks each label's colors from the photo under its price.
 */
class CameraViewModel(
    private val textScanner: TextScanner,
    private val priceConverter: PriceConverter,
    private val camera: Camera,
    private val amountFormatter: AmountFormatter,
    private val labelColorSampler: LabelColorSampler,
): ViewModel() {

    private val _captureUiState = MutableStateFlow<CaptureUiState>(CaptureUiState.Camera())

    val captureUiState: StateFlow<CaptureUiState> = _captureUiState

    private val _hasFlashUnit = MutableStateFlow(false)

    /** True once a camera with a flash unit is bound; the flash button is hidden otherwise. */
    val hasFlashUnit: StateFlow<Boolean> = _hasFlashUnit.asStateFlow()

    private val _torchEnabled = MutableStateFlow(false)

    /** True while the flash is on (as a continuous torch). */
    val torchEnabled: StateFlow<Boolean> = _torchEnabled.asStateFlow()

    init {
        viewModelScope.launch {
            // Rewrite the labels when the currencies, the rate or the number style change.
            combine(
                priceConverter.currencyDataState.map {
                    Triple(
                        it?.fromCurrencyData?.isoCode,
                        it?.toCurrencyData?.isoCode,
                        it?.conversionRate
                    )
                },
                amountFormatter.numberStyle
            ) { currencies, style -> currencies to style }
                .collect { reconvertOverlays() }
        }
    }

    /**
     * Releases the text scanner's native resources and the camera's references to the screen
     * when the ViewModel is destroyed.
     */
    override fun onCleared() {
        textScanner.close()
        camera.release()
    }

    /** The running capture or rescan, if any; see [cancelProcessing]. */
    private var processingJob: Job? = null

    /**
     * Cancels the running capture or rescan (e.g. on system back). Does nothing if no job is
     * running. A cancelled capture resets the UI to [CaptureUiState.Camera].
     */
    fun cancelProcessing() {
        processingJob?.cancel()
    }

    /**
     * Clears [CaptureUiState.errorMsg] if it is still [message], once the UI has shown it, so it
     * isn't shown again when the camera screen is recreated. A newer error is left alone.
     */
    fun errorShown(@StringRes message: Int) {
        _captureUiState.update { state ->
            if (state.errorMsg != message) state
            else when (state) {
                is CaptureUiState.Camera -> state.copy(errorMsg = null)
                is CaptureUiState.Viewer -> state.copy(errorMsg = null)
            }
        }
    }

    /**
     * Discards the captured image and its overlays and returns the UI to the live camera preview
     * ([CaptureUiState.Camera]) with no error or processing indicator.
     */
    fun clearCapturedImage() {
        _captureUiState.update { CaptureUiState.Camera() }
    }

    /**
     * Sets the zoom level of the bound camera.
     *
     * @param zoomRatio The desired zoom ratio (1.0 = no zoom), forwarded to [Camera.setZoom].
     */
    fun setZoom(zoomRatio: Float) {
        camera.setZoom(zoomRatio)
    }

    /** Turns the flash on if it's off, or off if it's on. */
    fun toggleTorch() = setTorchEnabled(!_torchEnabled.value)

    /**
     * Turns the flash (torch) on or off. Ignored when turning on if the camera has no flash unit.
     *
     * @param enabled True to turn the flash on.
     */
    fun setTorchEnabled(enabled: Boolean) {
        val on = enabled && camera.hasFlashUnit
        _torchEnabled.value = on
        camera.enableTorch(on)
    }

    /**
     * Captures one frame and recognizes its prices with [textScanner]. The frame is displayed as
     * soon as it has been decoded; overlays appear once recognition finishes.
     *
     * Runs in [viewModelScope] and is tracked as [processingJob] so it can be stopped with
     * [cancelProcessing]; on cancellation the UI returns to the camera preview. Progress, the
     * captured image, overlays and errors are all reported through [captureUiState].
     */
    fun captureImage() {
        processingJob?.cancel()
        processingJob = viewModelScope.launch {
            _captureUiState.value = CaptureUiState.Camera(processing = true)
            try {
                captureAndScan(textScanner)
            } catch (e: CancellationException) {
                clearCapturedImage()
                throw e
            }
        }
    }

    /**
     * Opens a photo picked from the gallery, shows it and scans it for prices, like a capture.
     *
     * The image is decoded upright (EXIF orientation applied) and downscaled so its longest side
     * is at most [MAX_GALLERY_IMAGE_SIDE] pixels. Tracked as [processingJob], so it can be stopped
     * with [cancelProcessing]. If the photo can't be read, the UI returns to the camera with an
     * error message.
     *
     * @param uri The content URI returned by the photo picker.
     * @param contentResolver Used to read [uri].
     */
    fun scanGalleryImage(uri: Uri, contentResolver: ContentResolver) {
        processingJob?.cancel()
        processingJob = viewModelScope.launch {
            _captureUiState.value = CaptureUiState.Camera(processing = true)
            try {
                val bitmap = withContext(Dispatchers.IO) { decodeGalleryImage(contentResolver, uri) }
                if (bitmap == null) {
                    _captureUiState.value = CaptureUiState.Camera(errorMsg = R.string.error_open_photo)
                    return@launch
                }
                _captureUiState.value = CaptureUiState.Viewer(image = bitmap, processing = true)
                val sourceIsoCode = priceConverter.fromIsoCode()
                publish(recognize { textScanner.recognizePrices(bitmap, sourceIsoCode) })
            } catch (e: CancellationException) {
                clearCapturedImage()
                throw e
            }
        }
    }

    /**
     * Decodes [uri] into an upright, software-backed bitmap no larger than
     * [MAX_GALLERY_IMAGE_SIDE] on its longest side. Blocking; call off the main thread.
     *
     * @return The decoded bitmap, or null if the image couldn't be read.
     */
    private fun decodeGalleryImage(contentResolver: ContentResolver, uri: Uri): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder applies the EXIF orientation itself.
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
                // OCR and overlay drawing need readable pixels, so no hardware bitmap.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > MAX_GALLERY_IMAGE_SIDE) {
                    val scale = MAX_GALLERY_IMAGE_SIDE.toFloat() / longest
                    decoder.setTargetSize(
                        (info.size.width * scale).roundToInt().coerceAtLeast(1),
                        (info.size.height * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            decodeGalleryImageLegacy(contentResolver, uri)
        }
    } catch (e: IOException) {
        Log.e(TAG, "Could not decode gallery image", e)
        null
    } catch (e: SecurityException) {
        Log.e(TAG, "No access to gallery image", e)
        null
    }

    /** [decodeGalleryImage] for API 26–27: BitmapFactory with power-of-two sampling plus EXIF rotation. */
    private fun decodeGalleryImageLegacy(contentResolver: ContentResolver, uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (max(bounds.outWidth, bounds.outHeight) / sampleSize > MAX_GALLERY_IMAGE_SIDE) {
            sampleSize *= 2
        }
        val bitmap = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })
        } ?: return null

        val orientation = contentResolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
        return bitmap.rotated(degrees)
    }

    /**
     * Captures one frame, shows it, and publishes the prices [scanner] finds on it. The display
     * decode runs in parallel with recognition: the frame's JPEG is copied out first (a memcpy),
     * because the scanner closes the frame once it has decoded it.
     *
     * If the capture itself fails, the UI is set to [CaptureUiState.Camera] with an error message
     * and nothing is scanned.
     *
     * @param scanner The text scanner used to recognize prices on the captured frame.
     */
    private suspend fun captureAndScan(scanner: TextScanner) = coroutineScope {
        // The tilt at the moment the shutter is pressed, so the scanner can level the frame.
        val tiltDegrees = camera.tiltDegrees()
        val sourceIsoCode = priceConverter.fromIsoCode()
        val image = try {
            camera.captureImage()
        } catch (e: ImageCaptureException) {
            Log.e(TAG, "Capture failed", e)
            _captureUiState.update { CaptureUiState.Camera(errorMsg = R.string.error_image_capture) }
            null
        } finally {
            // The torch is only needed for the shot; turn it off once the frame is taken (or the
            // capture failed or was cancelled).
            setTorchEnabled(false)
        } ?: return@coroutineScope

        val displayJob = showForDisplay(image)

        val results = recognize { scanner.recognizePrices(image, sourceIsoCode, tiltDegrees) }
        // publish() only applies to the Viewer state, so wait for the image to be shown first;
        // otherwise a fast recognition would be dropped and the spinner never cleared.
        displayJob?.join()
        publish(results)
    }

    /**
     * Decodes [image] for display off the main thread and publishes it when ready. Must be called
     * before the frame is handed to a scanner, which closes it.
     *
     * JPEG frames are copied and decoded in a child coroutine of the receiver scope on
     * [Dispatchers.Default]; other formats are decoded synchronously. On success the UI moves to
     * [CaptureUiState.Viewer] (still processing); if decoding fails it returns to
     * [CaptureUiState.Camera] with an error message.
     *
     * @receiver The scope the background decode is launched in.
     * @param image The captured frame; it is read but not closed.
     * @return The background decode job, or null if the frame was decoded synchronously.
     */
    private fun CoroutineScope.showForDisplay(image: ImageProxy): Job? {
        val rotationDegrees = image.imageInfo.rotationDegrees
        val jpeg = image.jpegBytesOrNull()
        if (jpeg == null) {
            // Not JPEG (unusual for ImageCapture): decode now, while the frame is still open.
            _captureUiState.update { CaptureUiState.Viewer(
                image = image.toUprightBitmap(),
                processing = true
            ) }
            return null
        }
        return launch {
            val display = withContext(Dispatchers.Default) { decodeUpright(jpeg, rotationDegrees) }
            if (display != null) {
                _captureUiState.update { CaptureUiState.Viewer(
                    image = display,
                    processing = true
                ) }
            } else {
                Log.e(TAG, "Could not decode the captured JPEG for display")
                _captureUiState.update { CaptureUiState.Camera(errorMsg = R.string.error_image_decode) }
            }
        }
    }

    /**
     * Converts this frame to a bitmap rotated by the frame's rotation so it displays upright.
     *
     * @receiver The camera frame to convert; it is not closed.
     * @return An upright [Bitmap] of the frame.
     */
    private fun ImageProxy.toUprightBitmap(): Bitmap = toBitmap().rotated(imageInfo.rotationDegrees)

    /**
     * Copies out the frame's JPEG bytes. Doesn't consume or close the frame: the plane buffer is
     * duplicated, so its position is left untouched.
     *
     * @receiver The camera frame to read.
     * @return The encoded JPEG bytes, or null if the frame isn't in [ImageFormat.JPEG] format.
     */
    private fun ImageProxy.jpegBytesOrNull(): ByteArray? {
        if (format != ImageFormat.JPEG) return null
        val buffer = planes[0].buffer.duplicate().apply { rewind() }
        return ByteArray(buffer.remaining()).also { buffer.get(it) }
    }

    /**
     * Decodes a camera JPEG (not yet rotated, like [ImageProxy.toBitmap]) into an upright bitmap.
     *
     * @param jpeg The encoded JPEG bytes as delivered by the camera.
     * @param rotationDegrees Clockwise rotation needed to make the image upright.
     * @return The decoded, upright [Bitmap], or null if the bytes couldn't be decoded.
     */
    private fun decodeUpright(jpeg: ByteArray, rotationDegrees: Int): Bitmap? =
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)?.rotated(rotationDegrees)

    /**
     * Rotates this bitmap clockwise. The unrotated original is recycled, so it must not be used
     * after this call (unless [degrees] is 0, in which case it is returned as-is).
     *
     * @receiver The bitmap to rotate.
     * @param degrees Clockwise rotation in degrees.
     * @return The rotated bitmap, or the receiver itself if [degrees] is 0.
     */
    private fun Bitmap.rotated(degrees: Int): Bitmap {
        if (degrees == 0) return this
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
            .also { if (it !== this) recycle() }
    }

    /**
     * Runs a price recognition [block], turning failures into an error state instead of a crash.
     * Cancellation is rethrown; any other exception is logged and the UI is set to
     * [CaptureUiState.Camera] with an error message.
     *
     * @param block The recognition to run, typically a call to [TextScanner.recognizePrices].
     * @return The recognized prices, or an empty list if recognition failed.
     */
    private suspend fun recognize(block: suspend () -> List<ScannedTextData>): List<ScannedTextData> =
        try {
            block()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error recognizing prices", e)
            _captureUiState.update { CaptureUiState.Camera(errorMsg = R.string.error_image_processing) }
            emptyList()
        }

    /**
     * Shows [results] as the overlays for the current image. Results whose converted amount isn't
     * positive (a "0" read off the tag, or a missing rate) are dropped, since they can't be formatted.
     *
     * Only applies while the UI is showing a [CaptureUiState.Viewer]; otherwise the state is left
     * unchanged. Clears the processing flag. When nothing displayable remains, the overlays are
     * left empty and the viewer says so in place of its toggle (no error snackbar).
     *
     * Each overlay gets the background and text colors of the photo under its price (see
     * [labelColorSampler]), sampled off the main thread, so its label blends into the tag.
     *
     * @param results The prices recognized on the current image.
     */
    private suspend fun publish(results: List<ScannedTextData>) {
        val fromIsoCode = priceConverter.fromIsoCode()
        val displayable = results.filter {
            (priceConverter.convertPrice(it.originalValue) ?: BigDecimal.ZERO) > BigDecimal.ZERO
        }

        val image = (_captureUiState.value as? CaptureUiState.Viewer)?.image
        val colors = if (image == null) emptyMap() else withContext(Dispatchers.Default) {
            displayable.associate { it.id to labelColorSampler.sample(image, it.rect, it.rotation) }
        }

        _captureUiState.update { current ->
            if (current is CaptureUiState.Viewer)
                current.copy(
                    // The converted text is filled in here, at the current rate, which also
                    // covers currencies that changed while the scan was running.
                    overlays = displayable.map {
                        it.toOverlayText(fromIsoCode, colors[it.id].takeIf { current.image === image })
                            .reconverted(fromIsoCode, priceConverter.toIsoCode())
                    },
                    errorMsg = null,
                    processing = false
                )
            else current
        }
    }

    /**
     * Maps a recognized price to the overlay drawn on top of the captured image.
     *
     * @receiver The recognized price and its location in bitmap coordinates.
     * @param fromIsoCode ISO 4217 code of the source currency, used to flag a possible ¥ misread.
     * @param colors Colors sampled from the image under the price, or null to use the theme's.
     * @return The [OverlayText] for this price; it starts hidden if it is likely not a price.
     */
    private fun ScannedTextData.toOverlayText(fromIsoCode: String, colors: LabelColors?) = OverlayText(
        id = id,
        rectInBitmapCoords = RectF(rect),
        originalText = originalText,
        // Filled in by reconverted().
        replacementText = "",
        originalValue = originalValue,
        converted = true,
        hidden = likelyNotPrice,
        possibleMisread = isPossibleYenSignMisread(originalValue, fromIsoCode),
        sign = sign,
        rotation = rotation,
        colors = colors,
    )

    /**
     * Rebuilds every overlay's converted text from its original value using the currently selected
     * currencies and rate. Has no effect unless the UI is showing a [CaptureUiState.Viewer] with
     * overlays.
     */
    private fun reconvertOverlays() {
        val fromIsoCode = priceConverter.fromIsoCode()
        val toIsoCode = priceConverter.toIsoCode()
        if (toIsoCode.isEmpty()) return
        _captureUiState.update { current ->
            if (current is CaptureUiState.Viewer && current.overlays.isNotEmpty())
                current.copy(overlays = current.overlays.map { it.reconverted(fromIsoCode, toIsoCode) })
            else current
        }
    }

    /**
     * Returns this overlay with its text converted into [toIsoCode] at the current rate. If no
     * positive conversion is available (e.g. rates not loaded yet), the overlay is left unchanged.
     *
     * @param fromIsoCode The source currency, used to re-check for a possible ¥ misread.
     * @param toIsoCode The target currency the text is formatted in.
     */
    private fun OverlayText.reconverted(fromIsoCode: String, toIsoCode: String): OverlayText {
        if (toIsoCode.isEmpty()) return this
        val formatted = priceConverter.convertPrice(originalValue)
            ?.let { amountFormatter.formatPrice(it, toIsoCode) } ?: return this
        return copy(
            replacementText = sign + formatted,
            possibleMisread = isPossibleYenSignMisread(originalValue, fromIsoCode),
        )
    }

    /**
     * Shows or hides a single overlay on the captured image. Has no effect unless the UI is
     * showing a [CaptureUiState.Viewer].
     *
     * @param id The [OverlayText.id] of the overlay to change.
     * @param hidden True to hide the overlay, false to show it.
     */
    fun setOverlayHidden(id: String, hidden: Boolean) {
        _captureUiState.update { current ->
            if (current is CaptureUiState.Viewer)
                current.copy(
                    overlays =
                        current.overlays.map { if (it.id == id) it.copy(hidden = hidden) else it }
                )
            else current
        }
    }

    /**
     * Binds the camera's preview and capture use cases to [lifecycleOwner] and starts rendering the
     * preview into [previewView].
     *
     * @param context Context used to obtain the camera provider.
     * @param lifecycleOwner Lifecycle the camera is bound to; it is released when this is destroyed.
     * @param previewView The view the live camera preview is shown in.
     */
    @OptIn(ExperimentalGetImage::class)
    suspend fun bindCamera(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView
    ) {
        camera.bindCamera(context, lifecycleOwner, previewView)
        _hasFlashUnit.value = camera.hasFlashUnit
        // Rebinding resets the torch; restore the user's choice.
        if (_torchEnabled.value) camera.enableTorch(true)
    }

    companion object {
        private const val TAG = "CameraViewModel"

        /** Longest side, in pixels, a gallery photo is downscaled to before scanning. */
        private const val MAX_GALLERY_IMAGE_SIDE = 4096
    }
}

/**
 * A recognized price drawn on top of the captured image.
 *
 * @property id Unique id of the recognized price, used to show or hide it.
 * @property rectInBitmapCoords Where the price was found, in the captured bitmap's pixel coordinates,
 *   before [rotation] is applied around its center.
 * @property originalValue The parsed price in the source currency.
 * @property originalText The text as it was read from the image.
 * @property replacementText The converted price text drawn in place of [originalText].
 * @property converted True if [replacementText] holds a converted price.
 * @property hidden True if the overlay is hidden; set initially for values that are likely not prices.
 */
data class OverlayText(
    val id: String,
    val rectInBitmapCoords: RectF,
    val originalValue: BigDecimal,
    val originalText: String,
    val replacementText: String,
    val converted: Boolean,
    val hidden: Boolean = false,
    /** The value may contain a misread ¥ (see [isPossibleYenSignMisread]); drawn in red. */
    val possibleMisread: Boolean = false,
    /** "-" or "+" printed before the price, kept in front of [replacementText]. */
    val sign: String = "",
    /** Clockwise rotation, in degrees, of the price box around the center of [rectInBitmapCoords]. */
    val rotation: Float = 0f,
    /** Background and text colors sampled from the image under the price; null to use the theme's. */
    val colors: LabelColors? = null,
)

/**
 * UI state of the camera content.
 *
 * @property processing True while a capture or price recognition is running.
 * @property errorMsg String resource of the message to show the user, or null if there is no error.
 */
sealed interface CaptureUiState {
    val processing: Boolean
    @get:StringRes val errorMsg: Int?

    /** The live camera preview is shown; no image has been captured, or it was discarded. */
    data class Camera(
        override val processing: Boolean = false,
        @StringRes override val errorMsg: Int? = null
    ): CaptureUiState

    /**
     * A captured image is shown with its price overlays.
     *
     * @property image The captured frame, rotated upright.
     * @property overlays The prices recognized on [image]; empty until recognition finishes.
     */
    data class Viewer(
        val image: Bitmap,
        val overlays: List<OverlayText> = emptyList(),
        override val processing: Boolean = false,
        @StringRes override val errorMsg: Int? = null,
    ) : CaptureUiState
}