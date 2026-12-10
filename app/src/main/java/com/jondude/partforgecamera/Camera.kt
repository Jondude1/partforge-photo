package com.jondude.partforgecamera

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max

/** The back camera: a preview, full-quality photos, and QR codes read from the preview. */
class CameraRig(private val ctx: Context) {
    class Shot(val jpeg: ByteArray, val w: Int, val h: Int, val focal: Double?)

    private val worker = Executors.newSingleThreadExecutor()
    private var camera: Camera? = null
    private var capture: ImageCapture? = null
    private var analysis: ImageAnalysis? = null
    @Volatile var onQr: ((String) -> Unit)? = null

    fun bind(owner: LifecycleOwner, view: PreviewView, onError: (String) -> Unit) {
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            try {
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                val cap = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setJpegQuality(95)
                    .build()
                val an = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                an.setAnalyzer(worker) { img -> readQr(img) }
                provider.unbindAll()
                camera = provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, cap, an)
                // The main lens, not zoomed: the board's markers carry the scale.
                camera?.cameraControl?.setZoomRatio(1f)
                capture = cap; analysis = an
            } catch (e: Exception) {
                onError("The camera couldn't start: ${e.message}")
            }
        }, ContextCompat.getMainExecutor(ctx))
    }

    private val reader = MultiFormatReader().apply {
        setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE), DecodeHintType.TRY_HARDER to true))
    }

    private fun readQr(img: ImageProxy) {
        try {
            val cb = onQr ?: return
            val plane = img.planes[0]
            val buf = plane.buffer
            val stride = plane.rowStride
            val data = ByteArray(buf.remaining()); buf.get(data)
            val rows = data.size / stride
            val src = PlanarYUVLuminanceSource(data, stride, rows, 0, 0, img.width, minOf(img.height, rows), false)
            val text = runCatching { reader.decodeWithState(BinaryBitmap(HybridBinarizer(src))).text }.getOrNull()
            reader.reset()
            if (text != null) cb(text)
        } finally {
            img.close()
        }
    }

    /** Takes one full-quality photo. */
    suspend fun shoot(): Shot = suspendCancellableCoroutine { cont ->
        val cap = capture ?: run { cont.resumeWithException(IllegalStateException("The camera isn't ready yet")); return@suspendCancellableCoroutine }
        cap.takePicture(worker, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                try {
                    val buf = image.planes[0].buffer
                    val bytes = ByteArray(buf.remaining()); buf.get(bytes)
                    val w = image.width; val h = image.height
                    cont.resume(Shot(bytes, w, h, focalPixels(max(w, h))))
                } catch (e: Exception) {
                    cont.resumeWithException(e)
                } finally {
                    image.close()
                }
            }
            override fun onError(exception: ImageCaptureException) { cont.resumeWithException(exception) }
        })
    }

    /** The focal length in pixels for a photo [imageLong] pixels along its long side. */
    @SuppressLint("UnsafeOptInUsageError")
    @androidx.annotation.OptIn(markerClass = [ExperimentalCamera2Interop::class])
    private fun focalPixels(imageLong: Int): Double? {
        val info = camera?.cameraInfo ?: return null
        return try {
            val c = Camera2CameraInfo.from(info)
            val active = c.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
            val calib = c.getCameraCharacteristic(CameraCharacteristics.LENS_INTRINSIC_CALIBRATION)
            // The calibration counts pixels of the sensor area before distortion correction.
            val pre = c.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PRE_CORRECTION_ACTIVE_ARRAY_SIZE) ?: active
            val fromCalib = if (calib != null && calib.size >= 2 && pre != null) Lens.fromCalibration(calib[0].toDouble(), max(pre.width(), pre.height()), imageLong) else null
            fromCalib ?: run {
                val f = c.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: return null
                val size = c.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE) ?: return null
                val array = c.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE) ?: return null
                val a = active ?: return null
                Lens.fromFocalLength(f.toDouble(), size.width.toDouble(), size.height.toDouble(), array.width, array.height, a.width(), a.height(), imageLong)
            }
        } catch (e: Exception) {
            null
        }
    }

    fun close() { worker.shutdown() }
}
