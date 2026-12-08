package com.hyun.aurajelly.data

import android.content.Context
import android.content.SharedPreferences
import com.hyun.aurajelly.sim.JellyPaletteId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class JellyConfigRepository(private val prefs: SharedPreferences) {

    private val _config = MutableStateFlow(load())
    val config: StateFlow<JellyConfig> = _config.asStateFlow()

    fun update(transform: (JellyConfig) -> JellyConfig) {
        val next = transform(_config.value).sanitized()
        _config.value = next
        save(next)
    }

    private fun load(): JellyConfig {
        val palName = prefs.getString(KEY_PALETTE, JellyPaletteId.ORCHID.name)
        val palette = JellyPaletteId.entries.firstOrNull { it.name == palName } ?: JellyPaletteId.ORCHID
        val modeName = prefs.getString(KEY_MODE, DisplayMode.OVERLAY.name)
        val mode = DisplayMode.entries.firstOrNull { it.name == modeName } ?: DisplayMode.OVERLAY
        return JellyConfig(
            palette = palette,
            glow = prefs.getFloat(KEY_GLOW, 0.45f),
            count = prefs.getInt(KEY_COUNT, 1),
            speed = prefs.getFloat(KEY_SPEED, 1.0f),
            size = prefs.getFloat(KEY_SIZE, 1.0f),
            preferredMode = mode
        ).sanitized()
    }

    private fun save(cfg: JellyConfig) {
        prefs.edit()
            .putString(KEY_PALETTE, cfg.palette.name)
            .putFloat(KEY_GLOW, cfg.glow)
            .putInt(KEY_COUNT, cfg.count)
            .putFloat(KEY_SPEED, cfg.speed)
            .putFloat(KEY_SIZE, cfg.size)
            .putString(KEY_MODE, cfg.preferredMode.name)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "aurajelly_config"
        private const val KEY_PALETTE = "palette"
        private const val KEY_GLOW = "glow"
        private const val KEY_COUNT = "count"
        private const val KEY_SPEED = "speed"
        private const val KEY_SIZE = "size"
        private const val KEY_MODE = "preferred_mode"

        fun create(context: Context): JellyConfigRepository =
            JellyConfigRepository(context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }
}
