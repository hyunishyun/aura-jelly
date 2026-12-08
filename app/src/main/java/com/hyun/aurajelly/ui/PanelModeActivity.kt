package com.hyun.aurajelly.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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
 * Edge-to-edge pure-black optical-see-through Home Space panel hosting JellyTextureView.
 * On optical see-through optics (XREAL Aura), #000000 renders optically transparent.
 */
class PanelModeActivity : ComponentActivity() {

    private var jellyView: JellyTextureView? = null
    private var controlsRow: LinearLayout? = null
    private var hideControlsJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        JellyRuntimeController.beginMode(DisplayMode.PANEL)
        val repo = (application as AuraJellyApp).configRepository

        val root = FrameLayout(this).apply {
            // Pure black is optically transparent on additive see-through glasses (XREAL Aura)
            setBackgroundColor(Color.BLACK)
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

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE

            val settingsBtn = TextView(context).apply {
                text = "Controls"
                textSize = 13f
                setTextColor(Color.WHITE)
                setBackgroundColor(0x99121A2B.toInt())
                setPadding(26, 14, 26, 14)
                setOnClickListener {
                    startActivity(
                        Intent(context, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    )
                }
            }
            val closeBtn = TextView(context).apply {
                text = "Close"
                textSize = 13f
                setTextColor(0xFFF8B4E0.toInt())
                setBackgroundColor(0x99261626.toInt())
                setPadding(26, 14, 26, 14)
                setOnClickListener {
                    JellyRuntimeController.stopAll()
                    finish()
                }
            }

            addView(settingsBtn)
            addView(
                closeBtn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = 12 }
            )
        }
        controlsRow = controls
        root.addView(
            controls,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply {
                topMargin = 20
                marginEnd = 20
            }
        )

        root.setOnClickListener {
            showControlsBriefly()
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
        hideControlsJob?.cancel()
        jellyView?.release()
        jellyView = null
        JellyRuntimeController.notifyHostStopped(ActiveMode.PANEL)
        super.onDestroy()
    }

    private fun showControlsBriefly() {
        val row = controlsRow ?: return
        row.visibility = View.VISIBLE
        hideControlsJob?.cancel()
        hideControlsJob = lifecycleScope.launch {
            delay(3000)
            row.visibility = View.GONE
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
