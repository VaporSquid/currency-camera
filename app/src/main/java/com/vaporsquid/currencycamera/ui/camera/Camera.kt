package com.vaporsquid.currencycamera.ui.camera

import android.content.Context
import android.util.Size
import android.view.Surface
import androidx.annotation.OptIn
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ExperimentalZeroShutterLag
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@OptIn(ExperimentalGetImage::class, ExperimentalZeroShutterLag::class)
class Camera(private val executor: Executor) {

    private var imageCapture: ImageCapture? = null
    private var cameraControl: CameraControl? = null
    private var tiltSensor: TiltSensor? = null
    private var boundLifecycleOwner: LifecycleOwner? = null

    /** Releases everything when the lifecycle the camera is bound to is destroyed. */
    private val releaseOnDestroy = object : DefaultLifecycleObserver {
        override fun onDestroy(owner: LifecycleOwner) = release()
    }

    /** True if the bound camera has a flash unit (so the torch can be used). */
    var hasFlashUnit: Boolean = false
        private set

    fun setZoom(zoomRatio: Float) {
        cameraControl?.setZoomRatio(zoomRatio)
    }

    /**
     * Turns the flash on as a continuous torch (lights both the preview and the capture, and
     * keeps zero shutter lag working, which a capture-time flash would disable).
     * Does nothing if no camera is bound or it has no flash unit.
     */
    fun enableTorch(enabled: Boolean) {
        if (hasFlashUnit) cameraControl?.enableTorch(enabled)
    }

    suspend fun bindCamera(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView
    ) {
        val cameraProvider = ProcessCameraProvider.awaitInstance(context)
        val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
        // OCR needs a sharp frame quickly, not maximum image quality. Zero shutter lag returns a
        // frame already in the camera's ring buffer; elsewhere, minimize latency skips the
        // AE/AF convergence wait and multi-frame processing that MAXIMIZE_QUALITY does.
        val zslSupported = cameraProvider.getCameraInfo(cameraSelector).isZslSupported
        val imageCapture = ImageCapture.Builder()
            .setCaptureMode(
                if (zslSupported) ImageCapture.CAPTURE_MODE_ZERO_SHUTTER_LAG
                else ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
            )
            .setResolutionSelector(CAPTURE_RESOLUTION)
            .build()
        this.imageCapture = imageCapture
        val preview = Preview.Builder()
            .build()
            .also { it.surfaceProvider = previewView.surfaceProvider }
        cameraProvider.unbindAll()
        val camera = cameraProvider.bindToLifecycle(
            lifecycleOwner,
            cameraSelector,
            preview,
            imageCapture
        )
        this.cameraControl = camera.cameraControl
        this.hasFlashUnit = camera.cameraInfo.hasFlashUnit()

        // Track the phone's tilt while the camera is in use, for leveling captured frames.
        val sensor = tiltSensor ?: TiltSensor(context).also { tiltSensor = it }
        if (boundLifecycleOwner !== lifecycleOwner) {
            boundLifecycleOwner?.lifecycle?.let {
                it.removeObserver(sensor)
                it.removeObserver(releaseOnDestroy)
            }
            lifecycleOwner.lifecycle.addObserver(sensor)
            lifecycleOwner.lifecycle.addObserver(releaseOnDestroy)
            boundLifecycleOwner = lifecycleOwner
        }
    }

    /**
     * Drops the references to the bound lifecycle and camera use cases and stops the tilt sensor,
     * so nothing outlives the screen. Called when the bound lifecycle is destroyed and when the
     * owning ViewModel is cleared; [bindCamera] sets everything up again. Main thread only.
     */
    fun release() {
        boundLifecycleOwner?.lifecycle?.let { lifecycle ->
            tiltSensor?.let(lifecycle::removeObserver)
            lifecycle.removeObserver(releaseOnDestroy)
        }
        boundLifecycleOwner = null
        tiltSensor?.stop()
        tiltSensor = null
        imageCapture = null
        cameraControl = null
        hasFlashUnit = false
    }

    /**
     * How far the phone is rolled away from the orientation captured frames are made upright for
     * (the capture's target rotation, i.e. the display's). Read it when the shutter is pressed.
     *
     * @return clockwise roll in degrees, in (-180, 180]; 0 if unknown (no sensor, no camera
     *   bound, or the phone is held nearly flat).
     */
    fun tiltDegrees(): Float {
        val roll = tiltSensor?.rollDegrees() ?: return 0f
        // A display rotated 90 degrees means the phone was turned 90 degrees counterclockwise,
        // so the frame's upright orientation already accounts for that much roll.
        val displayDegrees = when (imageCapture?.targetRotation ?: return 0f) {
            Surface.ROTATION_90 -> 90f
            Surface.ROTATION_180 -> 180f
            Surface.ROTATION_270 -> 270f
            else -> 0f
        }
        val tilt = (roll + displayDegrees) % 360f
        return when {
            tilt > 180f -> tilt - 360f
            tilt <= -180f -> tilt + 360f
            else -> tilt
        }
    }

    suspend fun captureImage(): ImageProxy? {
        if (imageCapture == null) return null
        return imageCapture!!.takePictureSuspend()
    }

    private suspend fun ImageCapture.takePictureSuspend(): ImageProxy =
        suspendCancellableCoroutine { cont ->
            takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(imageProxy: ImageProxy) {
                    if (cont.isActive) cont.resume(imageProxy)
                }

                override fun onError(exception: ImageCaptureException) {
                    if (cont.isActive) cont.resumeWithException(exception)
                }
            })
        }

    companion object {
        private const val TAG = "Camera"

        /**
         * ~3.3 MP 4:3 instead of the sensor's full 12-50+ MP: OCR only uses ~2000px, and this
         * still leaves detail for pinch-zoom, while cutting JPEG encode and decode time several
         * times over. Sizes are in the sensor's (landscape) orientation; the closest supported
         * size is used, preferring larger.
         */
        private val CAPTURE_RESOLUTION = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(
                ResolutionStrategy(
                    Size(2112, 1584),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                )
            )
            .build()
    }
}