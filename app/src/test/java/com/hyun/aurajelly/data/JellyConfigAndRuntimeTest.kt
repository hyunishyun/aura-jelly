package com.hyun.aurajelly.data

import com.hyun.aurajelly.sim.JellyPaletteId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JellyConfigAndRuntimeTest {

    @Test
    fun defaultConfigMatchesSpec() {
        val cfg = JellyConfig()
        assertEquals(JellyPaletteId.ORCHID, cfg.palette)
        assertEquals(0.45f, cfg.glow, 0.001f)
        assertEquals(1, cfg.count)
        assertEquals(1.0f, cfg.speed, 0.001f)
        assertEquals(1.0f, cfg.size, 0.001f)
        assertEquals(DisplayMode.OVERLAY, cfg.preferredMode)
    }

    @Test
    fun sanitizedClampsOutOfRangeValues() {
        val low = JellyConfig(
            glow = -5f,
            count = 0,
            speed = 0.01f,
            size = -1f
        ).sanitized()
        assertEquals(0.15f, low.glow, 0.001f)
        assertEquals(1, low.count)
        assertEquals(0.5f, low.speed, 0.001f)
        assertEquals(0.6f, low.size, 0.001f)

        val high = JellyConfig(
            glow = 99f,
            count = 42,
            speed = 10f,
            size = 9f
        ).sanitized()
        assertEquals(1.0f, high.glow, 0.001f)
        assertEquals(3, high.count)
        assertEquals(1.6f, high.speed, 0.001f)
        assertEquals(1.4f, high.size, 0.001f)
    }

    @Test
    fun runtimeStateMachineEnforcesMutualExclusionAndPauseResume() {
        val sm = RuntimeStateMachine()
        assertEquals(ActiveMode.NONE, sm.activeMode)
        assertFalse(sm.isPaused)

        val startOverlay = sm.requestStart(DisplayMode.OVERLAY)
        assertEquals(ActiveMode.OVERLAY, sm.activeMode)
        assertFalse(startOverlay.stopOverlay)
        assertTrue(startOverlay.stopPanel)

        sm.setPaused(true)
        assertTrue(sm.isPaused)

        // Switching to Panel while Overlay is active must stop Overlay and clear pause
        val switchPanel = sm.requestStart(DisplayMode.PANEL)
        assertEquals(ActiveMode.PANEL, sm.activeMode)
        assertFalse(sm.isPaused)
        assertTrue(switchPanel.stopOverlay)
        assertFalse(switchPanel.stopPanel)

        val stopAll = sm.requestStop()
        assertEquals(ActiveMode.NONE, sm.activeMode)
        assertFalse(sm.isPaused)
        assertTrue(stopAll.stopOverlay)
        assertTrue(stopAll.stopPanel)
    }
}
