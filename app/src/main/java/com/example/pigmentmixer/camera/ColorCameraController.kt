package com.example.pigmentmixer.camera

import android.content.Context
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import kotlin.math.roundToInt

data class WhiteBalanceCalibration(
    val kR: Double = 1.0,
    val kG: Double = 1.0,
    val kB: Double = 1.0,
    val isCalibrated: Boolean = false
)

@OptIn(ExperimentalCamera2Interop::class)
class ColorCameraController(private val context: Context) {

    private var cameraControl: CameraControl? = null
    private var cameraInfo: CameraInfo? = null
    private var imageAnalysis: ImageAnalysis? = null
    @Volatile
    private var isShutdown = false
    private val analysisExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    var currentRawRgb: Triple<Int, Int, Int> = Triple(128, 128, 128)
        private set

    private var lockedIso: Int? = null
    private var lockedExposureTime: Long? = null
    private var lockedFocusDistance: Float? = null

    var calibration = WhiteBalanceCalibration()
        private set

    fun startCamera(
        lifecycleOwner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider
    ) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val previewBuilder = Preview.Builder()
            val ext = Camera2Interop.Extender(previewBuilder)
            ext.setSessionCaptureCallback(object : CameraCaptureSession.CaptureCallback() {
                override fun onCaptureCompleted(
                    session: CameraCaptureSession,
                    request: CaptureRequest,
                    result: TotalCaptureResult
                ) {
                    if (!calibration.isCalibrated) {
                        lockedIso = result.get(CaptureResult.SENSOR_SENSITIVITY)
                        lockedExposureTime = result.get(CaptureResult.SENSOR_EXPOSURE_TIME)
                        lockedFocusDistance = result.get(CaptureResult.LENS_FOCUS_DISTANCE)
                    }
                }
            })

            val preview = previewBuilder.build().also {
                it.setSurfaceProvider(surfaceProvider)
            }

            if (isShutdown) return@addListener

            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()
                .also {
                    imageAnalysis = it
                    it.setAnalyzer(analysisExecutor) { imageProxy ->
                        currentRawRgb = extractCenterAverageRgb(imageProxy, boxSize = 40)
                        imageProxy.close()
                    }
                }

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            try {
                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageAnalyzer
                )
                cameraControl = camera.cameraControl
                cameraInfo = camera.cameraInfo

                val centerPoint = SurfaceOrientedMeteringPointFactory(1f, 1f).createPoint(0.5f, 0.5f)
                val action = FocusMeteringAction.Builder(centerPoint).build()
                cameraControl?.startFocusAndMetering(action)

            } catch (exc: Exception) {
                Log.e("ColorCamera", "Ошибка запуска камеры", exc)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun calibrateOnWhiteSheet(): WhiteBalanceCalibration {
        val raw = currentRawRgb
        val r = raw.first.coerceAtLeast(10)
        val g = raw.second.coerceAtLeast(10)
        val b = raw.third.coerceAtLeast(10)

        val targetWhite = 245.0
        calibration = WhiteBalanceCalibration(
            kR = targetWhite / r,
            kG = targetWhite / g,
            kB = targetWhite / b,
            isCalibrated = true
        )

        lockHardwareSettings()
        return calibration
    }

    fun resetCalibration() {
        calibration = WhiteBalanceCalibration(isCalibrated = false)
        val control = cameraControl ?: return
        val camera2Control = Camera2CameraControl.from(control)

        val options = CaptureRequestOptions.Builder()
            .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, false)
            .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, false)
            .build()

        camera2Control.setCaptureRequestOptions(options)
    }

    fun captureCalibratedRgb(): Triple<Int, Int, Int> {
        val raw = currentRawRgb
        val calR = (raw.first * calibration.kR).roundToInt().coerceIn(0, 255)
        val calG = (raw.second * calibration.kG).roundToInt().coerceIn(0, 255)
        val calB = (raw.third * calibration.kB).roundToInt().coerceIn(0, 255)
        return Triple(calR, calG, calB)
    }

    private fun lockHardwareSettings() {
        val control = cameraControl ?: return
        val camera2Control = Camera2CameraControl.from(control)

        // Фиксируем текущую экспозицию и баланс белого, не переключая камеру в ручной режим
        val options = CaptureRequestOptions.Builder()
            .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
            .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
            .build()

        camera2Control.setCaptureRequestOptions(options)
    }

    private fun extractCenterAverageRgb(image: ImageProxy, boxSize: Int): Triple<Int, Int, Int> {
        val plane = image.planes[0]
        val buffer: ByteBuffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride

        val width = image.width
        val height = image.height

        val startX = (width / 2 - boxSize / 2).coerceAtLeast(0)
        val endX = (width / 2 + boxSize / 2).coerceAtMost(width)
        val startY = (height / 2 - boxSize / 2).coerceAtLeast(0)
        val endY = (height / 2 + boxSize / 2).coerceAtMost(height)

        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var count = 0

        for (y in startY until endY) {
            for (x in startX until endX) {
                val offset = y * rowStride + x * pixelStride
                val r = buffer.get(offset).toInt() and 0xFF
                val g = buffer.get(offset + 1).toInt() and 0xFF
                val b = buffer.get(offset + 2).toInt() and 0xFF

                sumR += r
                sumG += g
                sumB += b
                count++
            }
        }

        if (count == 0) return Triple(0, 0, 0)
        return Triple(
            (sumR / count).toInt(),
            (sumG / count).toInt(),
            (sumB / count).toInt()
        )
    }

    fun shutdown() {
        isShutdown = true
        imageAnalysis?.clearAnalyzer()
        imageAnalysis = null
        analysisExecutor.shutdown()
    }
}
