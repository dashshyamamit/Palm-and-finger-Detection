package com.palmscan.app.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.palmscan.app.R
import com.palmscan.app.databinding.ActivityResultsBinding
import com.palmscan.app.service.SessionManager

class ResultsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityResultsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityResultsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val session = SessionManager.getInstance()

        // Summary
        binding.tvHandedness.text   = "Hand: ${session.handedness ?: "Unknown"}"
        binding.tvPalmFile.text     = "Palm file: ${session.palmFile ?: "—"}"
        binding.tvCapturedCount.text = "✅ ${session.capturedCount}/5 fingers captured"

        // Fingers list
        binding.rvFingers.layoutManager = LinearLayoutManager(this)
        binding.rvFingers.adapter       = StringListAdapter(session.capturedFingers)

        // Luminosity log
        binding.rvLuminosity.layoutManager = LinearLayoutManager(this)
        binding.rvLuminosity.adapter       = LuminosityAdapter(session.luminosityLog)

        binding.btnDone.setOnClickListener {
            session.reset()
            startActivity(Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
        }
    }

    // Simple string list adapter for captured finger filenames
    private class StringListAdapter(private val items: List<String>)
        : RecyclerView.Adapter<StringListAdapter.VH>() {

        inner class VH(val tv: TextView) : RecyclerView.ViewHolder(tv)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val tv = TextView(parent.context).apply {
                setPadding(0, 8, 0, 8)
                setTextColor(0xFFAAAAAA.toInt())
                textSize = 12f
            }
            return VH(tv)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            holder.tv.text = "• ${items[position]}"
        }

        override fun getItemCount() = items.size
    }

    // Luminosity log adapter
    private class LuminosityAdapter(private val items: List<SessionManager.LuminosityPoint>)
        : RecyclerView.Adapter<LuminosityAdapter.VH>() {

        inner class VH(val tv: TextView) : RecyclerView.ViewHolder(tv)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val tv = TextView(parent.context).apply {
                setPadding(0, 6, 0, 6)
                setTextColor(0xFF888888.toInt())
                textSize = 11f
            }
            return VH(tv)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val p = items[position]
            val ts = p.timestamp.substringAfterLast("T").substringBefore(".")
            holder.tv.text =
                "$ts  ☀${p.brightnessScore.toInt()}  ◎${p.blurScore.toInt()}  ${p.lightType}  ${p.focusDistance}"
        }

        override fun getItemCount() = items.size
    }
}
