package com.hyun.aurajelly.overlay

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.hyun.aurajelly.AuraJellyApp
import com.hyun.aurajelly.data.JellyRuntimeController
import com.hyun.aurajelly.render.JellyTextureView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Sanctioned AccessibilityService overlay host using TYPE_ACCESSIBILITY_OVERLAY + FLAG_NOT_TOUCHABLE.
 * Does not inspect or read any window content (canRetrieveWindowContent = false).
 */
class JellyAccessibilityOverlayService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var jellyView: JellyTextureView? = null
    private var screenOff: Boolean = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenOff = true
                    applyVisibility()
                }
                Intent.ACTION_SCREEN_ON -> {
                    screenOff = false
                    applyVisibility()
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "AccessibilityService connected on display=${display?.displayId}")
        _isConnected.value = true
        _overlayEnabled.value = true
        JellyRuntimeController.stopAll()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)

        attachOverlay()

        val repo = (application as AuraJellyApp).configRepository
        scope.launch {
            repo.config.collect { cfg ->
                jellyView?.setConfig(cfg)
            }
        }
        scope.launch {
            _overlayEnabled.collect {
                applyVisibility()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        teardown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }

    private fun attachOverlay() {
        val wm = getSystemService(WindowManager::class.java)
        val repo = (application as AuraJellyApp).configRepository
        val view = JellyTextureView(this).apply {
            setConfig(repo.config.value)
            setPaused(false)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )

        runCatching {
            wm.addView(view, params)
            windowManager = wm
            jellyView = view
            _lastError.value = null
            Log.i(TAG, "Attached TYPE_ACCESSIBILITY_OVERLAY successfully")
        }.onFailure { err ->
            Log.e(TAG, "Failed to attach TYPE_ACCESSIBILITY_OVERLAY", err)
            _lastError.value = err.message ?: err.javaClass.simpleName
            view.release()
        }
    }

    private fun applyVisibility() {
        val visible = _overlayEnabled.value && !screenOff
        jellyView?.setPaused(!visible)
        jellyView?.visibility = if (_overlayEnabled.value) View.VISIBLE else View.INVISIBLE
    }

    private fun teardown() {
        _isConnected.value = false
        val view = jellyView
        val wm = windowManager
        jellyView = null
        windowManager = null
        if (view != null) {
            view.release()
            if (wm != null) {
                runCatching { wm.removeViewImmediate(view) }
            }
        }
        runCatching { unregisterReceiver(screenReceiver) }
        scope.cancel()
    }

    companion object {
        private const val TAG = "AuraJellyA11y"

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _overlayEnabled = MutableStateFlow(true)
        val overlayEnabled: StateFlow<Boolean> = _overlayEnabled.asStateFlow()

        private val _lastError = MutableStateFlow<String?>(null)
        val lastError: StateFlow<String?> = _lastError.asStateFlow()

        fun setOverlayEnabled(enabled: Boolean) {
            _overlayEnabled.value = enabled
        }
    }
}
