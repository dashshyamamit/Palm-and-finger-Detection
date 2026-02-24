package com.palmscan.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.palmscan.app.databinding.ActivityMainBinding
import com.palmscan.app.service.SessionManager
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchPalmCapture()
        else Toast.makeText(this, getString(com.palmscan.app.R.string.permission_required),
            Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Device ID — persisted in SharedPreferences
        val prefs    = getSharedPreferences("palmscan", MODE_PRIVATE)
        val deviceId = prefs.getString("device_id", null) ?: run {
            val id = UUID.randomUUID().toString()
            prefs.edit().putString("device_id", id).apply()
            id
        }
        binding.tvDeviceId.text = deviceId

        binding.btnStartScan.setOnClickListener {
            SessionManager.getInstance().reset()
            checkCameraAndLaunch()
        }
    }

    private fun checkCameraAndLaunch() {
        when {
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED -> launchPalmCapture()
            else -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun launchPalmCapture() {
        startActivity(Intent(this, PalmCaptureActivity::class.java))
    }
}
