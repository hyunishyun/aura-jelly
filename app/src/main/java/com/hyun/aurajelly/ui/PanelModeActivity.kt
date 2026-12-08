package com.hyun.aurajelly.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.hyun.aurajelly.AuraJellyApp
import com.hyun.aurajelly.data.ActiveMode
import com.hyun.aurajelly.data.DisplayMode
import com.hyun.aurajelly.data.JellyRuntimeController
import com.hyun.aurajelly.render.JellyTextureView
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Translucent separate-task Home Space panel fallback hosting the exact same JellyTextureView.
 */
class PanelModeActivity : ComponentActivity() {

    private var jellyView: JellyTextureView? = null
    private var closeButton: TextView? = null
    private var hideButtonJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        JellyRuntimeController.beginMode(DisplayMode.PANEL)
        val repo = (application as AuraJellyApp).configRepository

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
        }

        val textureView = JellyTextureView(this).apply {
            setConfig(repo.config.value)
        }
        jellyView = textureView
        root.addView(
            textureView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val closeBtn = TextView(this).apply {
            text = "Close"
            textSize = 13f
            setTextColor(Color.WHITE)
            setBackgroundColor(0x88141B29.toInt())
            setPadding(28, 14, 28, 14)
            visibility = View.GONE
            setOnClickListener {
                JellyRuntimeController.stopAll()
                finish()
            }
        }
        closeButton = closeBtn
        root.addView(
            closeBtn,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply {
                topMargin = 24
                marginEnd = 24
            }
        )

        root.setOnClickListener {
            showCloseBriefly()
        }

        setContentView(root)

        lifecycleScope.launch {
            repo.config.collect { cfg ->
                jellyView?.setConfig(cfg)
            }
        }

        lifecycleScope.launch {
            JellyRuntimeController.stopPanelSignal.collect {
                finish()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        jellyView?.setPaused(false)
    }

    override fun onPause() {
        jellyView?.setPaused(true)
        super.onPause()
    }

    override fun onDestroy() {
        hideButtonJob?.cancel()
        jellyView?.release()
        jellyView = null
        JellyRuntimeController.notifyHostStopped(ActiveMode.PANEL)
        super.onDestroy()
    }

    private fun showCloseBriefly() {
        val btn = closeButton ?: return
        btn.visibility = View.VISIBLE
        hideButtonJob?.cancel()
        hideButtonJob = lifecycleScope.launch {
            delay(3000)
            btn.visibility = View.GONE
        }
    }

    companion object {
        fun launch(context: Context) {
            val intent = Intent(context, PanelModeActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            }
            context.startActivity(intent)
        }
    }
}
