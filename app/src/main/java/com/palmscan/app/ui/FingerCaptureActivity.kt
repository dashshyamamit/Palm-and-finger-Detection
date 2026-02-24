package com.palmscan.app.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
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
import com.palmscan.app.databinding.ActivityFingerCaptureBinding
import com.palmscan.app.service.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class FingerCaptureActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFingerCaptureBinding
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var imageCapture: ImageCapture
    private lateinit var analysisService: ImageAnalysisService
    private lateinit var handDetection: HandDetectionHelper
    private lateinit var storageService: StorageService

    private val fingerNames = listOf("Thumb", "Index", "Middle", "Ring", "Little")
    private var currentFingerIndex = 0
    private val progressDotIds get() = listOf(
        binding.dot1, binding.dot2, binding.dot3, binding.dot4, binding.dot5
    )

    companion object { private const val TAG = "FingerCapture" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFingerCaptureBinding.inflate(layoutInflater)
        setContentView(binding.root)

        cameraExecutor  = Executors.newSingleThreadExecutor()
        analysisService = ImageAnalysisService()
        handDetection   = HandDetectionHelper(this)
        storageService  = StorageService(this)

        updateUI()
        startCamera()
        binding.btnCapture.setOnClickListener { takePicture() }
    }

    private fun updateUI() {
        val name = fingerNames[currentFingerIndex]
        val num  = currentFingerIndex + 1
        binding.tvFingerPrompt.text = "Finger $num/5 — $name"

        // Progress dots
        progressDotIds.forEachIndexed { idx, dot ->
            dot.setBackgroundColor(
                if (idx < currentFingerIndex) Color.parseColor("#00FF88")
                else if (idx == currentFingerIndex) Color.parseColor("#00D4FF")
                else Color.argb(0x44, 0xFF, 0xFF, 0xFF)
            )
        }
        binding.fingerOval.setFingerName(name)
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

            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build().also { ia ->
                    ia.setAnalyzer(cameraExecutor) { proxy ->
                        val bmp = proxy.toBitmap()
                        proxy.close()
                        val a = analysisService.analyse(bmp)
                        val h = handDetection.detect(bmp)
                        bmp.recycle()
                        runOnUiThread { updateHud(a, h) }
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

    private fun updateHud(a: ImageAnalysisService.AnalysisResult, h: HandDetectionHelper.HandResult) {
        binding.chipBrightness.setMetric("☀ ${a.brightnessScore.toInt()}", a.lightType)
        binding.chipBlur.setMetric("◎ ${a.blurScore.toInt()}", if (a.isBlurry) "blurry" else "sharp")
        binding.chipFocus.setMetric("⌖ ${a.focusDistance}", "")
    }

    private fun takePicture() {
        binding.btnCapture.isEnabled = false
        imageCapture.takePicture(ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bmp = image.toBitmap(); image.close()
                    processCapturedFinger(bmp)
                }
                override fun onError(e: ImageCaptureException) {
                    Log.e(TAG, "Capture failed", e)
                    binding.btnCapture.isEnabled = true
                }
            })
    }

    private fun processCapturedFinger(bitmap: Bitmap) {
        cameraExecutor.execute {
            val analysis = analysisService.analyse(bitmap)
            val hand     = handDetection.detect(bitmap)
            runOnUiThread {
                binding.btnCapture.isEnabled = true

                // Blur check
                if (analysis.isBlurry) {
                    showBlurDialog(bitmap); return@runOnUiThread
                }

                // Hand checks & validation
                val session  = SessionManager.getInstance()
                val handName = hand.handedness ?: session.handedness ?: "Right"

                if (hand.handDetected) {
                    // Extract descriptor for current finger index
                    val descs = hand.raw?.let {
                        handDetection.minutiaeExtractor.extractDescriptors(it)
                    }
                    val descriptor = descs?.getOrNull(currentFingerIndex)

                    if (descriptor != null) {
                        val result = session.validateFinger(
                            handName, descriptor, fingerNames[currentFingerIndex]
                        )
                        if (!result.matched &&
                            result.error?.contains("does not match recorded palm") == true) {
                            showBanner(result.error ?: "Incorrect hand", true)
                            bitmap.recycle()
                            return@runOnUiThread
                        }
                        // Soft mismatch is fine — still save
                    }
                }

                saveFingerAndAdvance(bitmap, analysis, hand)
            }
        }
    }

    private fun saveFingerAndAdvance(
        bitmap: Bitmap,
        analysis: ImageAnalysisService.AnalysisResult,
        hand: HandDetectionHelper.HandResult
    ) {
        val session    = SessionManager.getInstance()
        val handedness = hand.handedness ?: session.handedness ?: "Right"
        val fingerName = fingerNames[currentFingerIndex]

        val filename = StorageService.buildFingerFilename(handedness, fingerName)
        storageService.save(bitmap, filename)
        bitmap.recycle()

        session.addCapturedFinger(filename)
        session.addLuminosityPoint(
            SessionManager.LuminosityPoint(
                java.time.Instant.now().toString(),
                analysis.brightnessScore, analysis.lightType,
                analysis.blurScore, analysis.focusDistance, "rear"
            )
        )

        currentFingerIndex++
        if (currentFingerIndex >= fingerNames.size) {
            Toast.makeText(this, getString(R.string.fingers_complete), Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, ResultsActivity::class.java))
            finish()
        } else {
            clearBanner()
            updateUI()
            Toast.makeText(this, "$fingerName captured!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showBlurDialog(bitmap: Bitmap) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.blur_warning_title))
            .setMessage(getString(R.string.blur_warning_msg))
            .setPositiveButton(getString(R.string.retake)) { _, _ -> bitmap.recycle() }
            .setCancelable(false).show()
    }

    private fun showBanner(msg: String, isError: Boolean) {
        binding.tvStatusBanner.text = msg
        binding.tvStatusBanner.setTextColor(
            ContextCompat.getColor(this, if (isError) R.color.accent_error else R.color.accent_warn)
        )
        binding.tvStatusBanner.visibility = View.VISIBLE
    }

    private fun clearBanner() { binding.tvStatusBanner.visibility = View.GONE }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        handDetection.close()
    }
}
