package com.hyun.aurajelly.overlay

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.WindowManager

internal data class OverlayTarget(
    val displayId: Int,
    val windowContext: Context,
    val windowManager: WindowManager
)

/**
 * Resolves the active display for the overlay window, preferring a connected external/XR display
 * when present and falling back to the default display otherwise.
 */
internal class DisplayTargetResolver(private val appContext: Context) {

    private val displayManager: DisplayManager =
        appContext.getSystemService(DisplayManager::class.java)

    fun resolve(): OverlayTarget {
        val displays = displayManager.displays
        val preferred = displays.firstOrNull { d ->
            d.displayId != Display.DEFAULT_DISPLAY && d.state != Display.STATE_OFF
        } ?: displayManager.getDisplay(Display.DEFAULT_DISPLAY)
            ?: displays.first()

        val displayContext = appContext.createDisplayContext(preferred)
        val windowContext = displayContext.createWindowContext(
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            null
        )
        val wm = windowContext.getSystemService(WindowManager::class.java)
        return OverlayTarget(
            displayId = preferred.displayId,
            windowContext = windowContext,
            windowManager = wm
        )
    }

    fun registerListener(listener: DisplayManager.DisplayListener) {
        displayManager.registerDisplayListener(listener, null)
    }

    fun unregisterListener(listener: DisplayManager.DisplayListener) {
        displayManager.unregisterDisplayListener(listener)
    }
}
