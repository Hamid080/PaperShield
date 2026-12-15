package com.papershield.eyecare.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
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
 */
class DistanceGuardMonitor(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner
) {
    private val executor = Executors.newSingleThreadExecutor()
    private val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .build()
    )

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

        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            val cameraProvider = runCatching { cameraProviderFuture.get() }.getOrNull() ?: return@addListener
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
                    ContextCompat.getMainExecutor(context).execute {
                        cameraProvider.unbindAll()
                        onResult(false)
                    }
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
                        ContextCompat.getMainExecutor(context).execute {
                            cameraProvider.unbindAll()
                            onResult(ratio >= faceWidthThreshold)
                        }
                    }
                    .addOnFailureListener {
                        ContextCompat.getMainExecutor(context).execute {
                            cameraProvider.unbindAll()
                            onResult(false)
                        }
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
                onResult(false)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun shutdown() {
        runCatching { detector.close() }
        executor.shutdown()
    }
}
