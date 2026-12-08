package com.hyun.aurajelly.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.input.InputManager
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.hyun.aurajelly.AuraJellyApp
import com.hyun.aurajelly.R
import com.hyun.aurajelly.data.ActiveMode
import com.hyun.aurajelly.data.DisplayMode
import com.hyun.aurajelly.data.JellyRuntimeController
import com.hyun.aurajelly.render.JellyTextureView
import com.hyun.aurajelly.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.min

class JellyOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var displayResolver: DisplayTargetResolver

    private var currentTarget: OverlayTarget? = null
    private var jellyView: JellyTextureView? = null
    private var userPaused: Boolean = false
    private var screenOff: Boolean = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenOff = true
                    applyPauseState()
                }
                Intent.ACTION_SCREEN_ON -> {
                    screenOff = false
                    applyPauseState()
                }
            }
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = reattachIfDisplayChanged()
        override fun onDisplayRemoved(displayId: Int) = reattachIfDisplayChanged()
        override fun onDisplayChanged(displayId: Int) = Unit
    }

    override fun onCreate() {
        super.onCreate()
        displayResolver = DisplayTargetResolver(applicationContext)
        ensureNotificationChannel()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
        displayResolver.registerListener(displayListener)

        val repo = (application as AuraJellyApp).configRepository
        serviceScope.launch {
            repo.config.collect { cfg ->
                jellyView?.setConfig(cfg)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                JellyRuntimeController.stopAll()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                userPaused = !userPaused
                JellyRuntimeController.setPaused(userPaused)
                applyPauseState()
                updateNotification()
                return START_STICKY
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            Log.w(TAG, "SYSTEM_ALERT_WINDOW not granted; stopping overlay service")
            JellyRuntimeController.notifyHostStopped(ActiveMode.OVERLAY)
            stopSelf()
            return START_NOT_STICKY
        }

        userPaused = false
        JellyRuntimeController.beginMode(DisplayMode.OVERLAY)
        startForeground(
            NOTIFICATION_ID,
            buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )

        if (jellyView == null) {
            attachOverlay()
        } else {
            applyPauseState()
            updateNotification()
        }

        return START_STICKY
    }

    override fun onDestroy() {
        detachOverlay()
        runCatching { unregisterReceiver(screenReceiver) }
        runCatching { displayResolver.unregisterListener(displayListener) }
        serviceScope.cancel()
        JellyRuntimeController.notifyHostStopped(ActiveMode.OVERLAY)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun attachOverlay() {
        val target = runCatching { displayResolver.resolve() }.getOrElse { err ->
            Log.e(TAG, "Failed to resolve display target", err)
            stopSelf()
            return
        }

        val repo = (application as AuraJellyApp).configRepository
        val view = JellyTextureView(target.windowContext).apply {
            setConfig(repo.config.value)
            setPaused(userPaused || screenOff)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            alpha = computeSafePassThroughAlpha()
        }

        runCatching {
            target.windowManager.addView(view, params)
            currentTarget = target
            jellyView = view
        }.onFailure { err ->
            Log.e(TAG, "Failed to attach overlay view on display ${target.displayId}", err)
            view.release()
            stopSelf()
        }
    }

    private fun detachOverlay() {
        val view = jellyView
        val target = currentTarget
        jellyView = null
        currentTarget = null
        if (view != null) {
            view.release()
            if (target != null) {
                runCatching { target.windowManager.removeViewImmediate(view) }
            }
        }
    }

    private fun reattachIfDisplayChanged() {
        val next = runCatching { displayResolver.resolve() }.getOrNull() ?: return
        if (currentTarget?.displayId != next.displayId) {
            detachOverlay()
            attachOverlay()
        }
    }

    private fun computeSafePassThroughAlpha(): Float {
        val inputManager = getSystemService(InputManager::class.java)
        val maxObscuring = runCatching { inputManager?.maximumObscuringOpacityForTouch ?: 0.8f }
            .getOrDefault(0.8f)
        return min(0.75f, maxObscuring - 0.02f).coerceIn(0.15f, 0.75f)
    }

    private fun applyPauseState() {
        val shouldPause = userPaused || screenOff
        jellyView?.setPaused(shouldPause)
        jellyView?.visibility = if (userPaused) View.INVISIBLE else View.VISIBLE
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val togglePauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, JellyOverlayService::class.java).setAction(ACTION_TOGGLE_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, JellyOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = if (userPaused) {
            getString(R.string.notif_title_paused)
        } else {
            getString(R.string.notif_title_running)
        }
        val pauseLabel = if (userPaused) {
            getString(R.string.notif_action_resume)
        } else {
            getString(R.string.notif_action_pause)
        }

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_jelly_notif)
            .setContentTitle(title)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, pauseLabel, togglePauseIntent).build())
            .addAction(Notification.Action.Builder(null, getString(R.string.notif_action_stop), stopIntent).build())
            .build()
    }

    companion object {
        private const val TAG = "JellyOverlayService"
        private const val CHANNEL_ID = "aurajelly_overlay_channel"
        private const val NOTIFICATION_ID = 1042

        const val ACTION_START = "com.hyun.aurajelly.ACTION_START"
        const val ACTION_TOGGLE_PAUSE = "com.hyun.aurajelly.ACTION_TOGGLE_PAUSE"
        const val ACTION_STOP = "com.hyun.aurajelly.ACTION_STOP"

        fun start(context: Context) {
            val intent = Intent(context, JellyOverlayService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, JellyOverlayService::class.java))
        }
    }
}
