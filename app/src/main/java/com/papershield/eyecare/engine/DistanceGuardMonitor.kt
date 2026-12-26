package com.papershield.eyecare.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Battery-friendly periodic distance check:
 * Opens front camera for a single analyzed frame, estimates proximity from
 * face bounding-box width ratio (without saving any image), and immediately unbinds.
 * Includes an overlap guard and timeout so the camera can never stay stuck open.
 */
class DistanceGuardMonitor(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private val isChecking = AtomicBoolean(false)
    private val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .build()
    )

    private var activeTimeout: Runnable? = null

    fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    @OptIn(ExperimentalGetImage::class)
    fun runSingleCheck(
        faceWidthThreshold: Float,
        onResult: (isTooClose: Boolean) -> Unit
    ) {
        if (!hasCameraPermission()) {
            onResult(false)
            return
        }
        if (!isChecking.compareAndSet(false, true)) {
            return
        }

        val finished = AtomicBoolean(false)
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        fun complete(cameraProvider: ProcessCameraProvider?, tooClose: Boolean) {
            if (!finished.compareAndSet(false, true)) return
            activeTimeout?.let { mainHandler.removeCallbacks(it) }
            activeTimeout = null
            ContextCompat.getMainExecutor(context).execute {
                runCatching { cameraProvider?.unbindAll() }
                isChecking.set(false)
                onResult(tooClose)
            }
        }

        val timeoutRunnable = Runnable {
            val provider = runCatching { cameraProviderFuture.get() }.getOrNull()
            complete(provider, false)
        }
        activeTimeout = timeoutRunnable
        mainHandler.postDelayed(timeoutRunnable, CHECK_TIMEOUT_MS)

        cameraProviderFuture.addListener({
            if (finished.get()) return@addListener
            val cameraProvider = runCatching { cameraProviderFuture.get() }.getOrNull()
            if (cameraProvider == null) {
                complete(null, false)
                return@addListener
            }

            val handled = AtomicBoolean(false)
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            analysis.setAnalyzer(executor) { imageProxy ->
                if (!handled.compareAndSet(false, true)) {
                    imageProxy.close()
                    return@setAnalyzer
                }

                val mediaImage = imageProxy.image
                if (mediaImage == null) {
                    imageProxy.close()
                    complete(cameraProvider, false)
                    return@setAnalyzer
                }

                val rotation = imageProxy.imageInfo.rotationDegrees
                val frameWidth = if (rotation == 90 || rotation == 270) {
                    imageProxy.height.toFloat()
                } else {
                    imageProxy.width.toFloat()
                }.coerceAtLeast(1f)

                val inputImage = InputImage.fromMediaImage(mediaImage, rotation)
                detector.process(inputImage)
                    .addOnSuccessListener { faces ->
                        val widestFace = faces.maxOfOrNull { it.boundingBox.width() } ?: 0
                        val ratio = widestFace / frameWidth
                        complete(cameraProvider, ratio >= faceWidthThreshold)
                    }
                    .addOnFailureListener {
                        complete(cameraProvider, false)
                    }
                    .addOnCompleteListener {
                        imageProxy.close()
                    }
            }

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_FRONT_CAMERA,
                    analysis
                )
            } catch (_: Exception) {
                complete(cameraProvider, false)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun shutdown() {
        activeTimeout?.let { mainHandler.removeCallbacks(it) }
        activeTimeout = null
        isChecking.set(false)
        runCatching { detector.close() }
        executor.shutdown()
    }

    private companion object {
        const val CHECK_TIMEOUT_MS = 5_000L
    }
}
