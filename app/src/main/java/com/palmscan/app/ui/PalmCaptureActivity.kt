package com.palmscan.app.ui

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import com.palmscan.app.R
import com.palmscan.app.databinding.ActivityPalmCaptureBinding
import com.palmscan.app.service.*
import com.palmscan.app.ui.view.PalmOverlayView
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class PalmCaptureActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPalmCaptureBinding
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var imageCapture: ImageCapture
    private lateinit var analysisService: ImageAnalysisService
    private lateinit var handDetection: HandDetectionHelper
    private lateinit var storageService: StorageService

    private var lastAnalysis: ImageAnalysisService.AnalysisResult? = null
    private var lastHandResult: HandDetectionHelper.HandResult? = null

    companion object { private const val TAG = "PalmCapture" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPalmCaptureBinding.inflate(layoutInflater)
        setContentView(binding.root)

        cameraExecutor   = Executors.newSingleThreadExecutor()
        analysisService  = ImageAnalysisService()
        handDetection    = HandDetectionHelper(this)
        storageService   = StorageService(this)

        startCamera()
        binding.btnCapture.setOnClickListener { takePicture() }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val provider = cameraProviderFuture.get()

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(binding.previewView.surfaceProvider)
            }

            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .build()

            // Live analysis — runs on every frame for HUD update
            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build().also { ia ->
                    ia.setAnalyzer(cameraExecutor) { proxy ->
                        analyzeFrame(proxy)
                    }
                }

            try {
                provider.unbindAll()
                provider.bindToLifecycle(
                    this, CameraSelector.DEFAULT_BACK_CAMERA,
                    preview, imageCapture, imageAnalyzer
                )
            } catch (e: Exception) {
                Log.e(TAG, "Camera bind failed", e)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun analyzeFrame(proxy: ImageProxy) {
        val bitmap = proxy.toBitmap()
        proxy.close()

        val analysis = analysisService.analyse(bitmap)
        val hand     = handDetection.detect(bitmap)
        bitmap.recycle()

        lastAnalysis   = analysis
        lastHandResult = hand

        runOnUiThread { updateHud(analysis, hand) }
    }

    private fun updateHud(
        a: ImageAnalysisService.AnalysisResult,
        h: HandDetectionHelper.HandResult
    ) {
        binding.chipBrightness.setMetric("☀ ${a.brightnessScore.toInt()}", a.lightType)
        binding.chipBlur.setMetric("◎ ${a.blurScore.toInt()}", if (a.isBlurry) "blurry" else "sharp")
        binding.chipFocus.setMetric("⌖ ${a.focusDistance}", "")

        if (h.handDetected) {
            binding.tvHandedness.text = "${h.handedness} hand  ✋"
            binding.tvFingers.text   = "Fingers: ${h.fingerCount}"
            binding.palmOverlay.setState(PalmOverlayView.State.OK)
        } else {
            binding.tvHandedness.text = "No hand detected"
            binding.tvFingers.text   = ""
            binding.palmOverlay.setState(PalmOverlayView.State.GUIDE)
        }

        // Dorsal detection warning
        if (h.handDetected && h.dorsalSide) {
            showBanner(getString(R.string.dorsal_error), isError = true)
        } else {
            clearBanner()
        }
    }

    private fun takePicture() {
        binding.btnCapture.isEnabled = false

        imageCapture.takePicture(ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bitmap = image.toBitmap()
                    image.close()
                    processCapturedPalm(bitmap)
                }
                override fun onError(e: ImageCaptureException) {
                    Log.e(TAG, "Capture failed", e)
                    binding.btnCapture.isEnabled = true
                }
            })
    }

    private fun processCapturedPalm(bitmap: Bitmap) {
        cameraExecutor.execute {
            val analysis = analysisService.analyse(bitmap)
            val hand     = handDetection.detect(bitmap)

            runOnUiThread {
                binding.btnCapture.isEnabled = true

                // Blur check
                if (analysis.isBlurry) {
                    showBlurDialog(bitmap, analysis, hand)
                    return@runOnUiThread
                }

                // Dorsal check
                if (hand.handDetected && hand.dorsalSide) {
                    showBanner(getString(R.string.dorsal_error), isError = true)
                    bitmap.recycle()
                    return@runOnUiThread
                }

                savePalmAndProceed(bitmap, analysis, hand)
            }
        }
    }

    private fun savePalmAndProceed(
        bitmap: Bitmap,
        analysis: ImageAnalysisService.AnalysisResult,
        hand: HandDetectionHelper.HandResult
    ) {
        val handedness = hand.handedness ?: "Right"
        val fingerRecords = hand.raw?.let {
            handDetection.minutiaeExtractor.buildFingerRecords(it)
        } ?: emptyList()

        val filename = StorageService.buildPalmFilename(handedness)
        storageService.save(bitmap, filename)
        bitmap.recycle()

        // Update session
        SessionManager.getInstance().setPalmData(handedness, filename, fingerRecords)
        SessionManager.getInstance().addLuminosityPoint(
            SessionManager.LuminosityPoint(
                java.time.Instant.now().toString(),
                analysis.brightnessScore, analysis.lightType,
                analysis.blurScore, analysis.focusDistance, "rear"
            )
        )

        Toast.makeText(this, getString(R.string.palm_scan_complete), Toast.LENGTH_SHORT).show()
        startActivity(Intent(this, FingerCaptureActivity::class.java))
        finish()
    }

    private fun showBlurDialog(
        bitmap: Bitmap,
        analysis: ImageAnalysisService.AnalysisResult,
        hand: HandDetectionHelper.HandResult
    ) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.blur_warning_title))
            .setMessage(getString(R.string.blur_warning_msg) +
                    "\nBlur score: ${analysis.blurScore}")
            .setPositiveButton(getString(R.string.retake)) { _, _ -> bitmap.recycle() }
            .setNegativeButton("Use anyway") { _, _ ->
                savePalmAndProceed(bitmap, analysis, hand)
            }
            .setCancelable(false)
            .show()
    }

    private fun showBanner(msg: String, isError: Boolean) {
        binding.tvStatusBanner.text = msg
        binding.tvStatusBanner.setTextColor(
            ContextCompat.getColor(this,
                if (isError) R.color.accent_error else R.color.accent_warn)
        )
        binding.tvStatusBanner.visibility = View.VISIBLE
    }

    private fun clearBanner() {
        binding.tvStatusBanner.visibility = View.GONE
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        handDetection.close()
    }
}
