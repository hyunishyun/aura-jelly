package com.hyun.aurajelly.data

import com.hyun.aurajelly.sim.JellyPaletteId

enum class DisplayMode(val label: String) {
    OVERLAY("Overlay (Top-Most)"),
    PANEL("Panel (Fallback)")
}

enum class ActiveMode {
    NONE,
    OVERLAY,
    PANEL
}

data class JellyConfig(
    val palette: JellyPaletteId = JellyPaletteId.ORCHID,
    val glow: Float = 0.45f,
    val count: Int = 1,
    val speed: Float = 1.0f,
    val size: Float = 1.0f,
    val preferredMode: DisplayMode = DisplayMode.OVERLAY
) {
    fun sanitized(): JellyConfig = copy(
        glow = if (glow.isFinite()) glow.coerceIn(0.15f, 1.0f) else 0.45f,
        count = count.coerceIn(1, 3),
        speed = if (speed.isFinite()) speed.coerceIn(0.5f, 1.6f) else 1.0f,
        size = if (size.isFinite()) size.coerceIn(0.6f, 1.4f) else 1.0f
    )
}
