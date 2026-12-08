package com.hyun.aurajelly.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class TransitionActions(
    val stopOverlay: Boolean,
    val stopPanel: Boolean
)

/**
 * Pure state machine enforcing mutual exclusion between Overlay Mode and Panel Mode.
 */
class RuntimeStateMachine {
    var activeMode: ActiveMode = ActiveMode.NONE
        private set
    var isPaused: Boolean = false
        private set

    fun requestStart(mode: DisplayMode): TransitionActions {
        val next = when (mode) {
            DisplayMode.OVERLAY -> ActiveMode.OVERLAY
            DisplayMode.PANEL -> ActiveMode.PANEL
        }
        val stopOverlay = next != ActiveMode.OVERLAY
        val stopPanel = next != ActiveMode.PANEL
        activeMode = next
        isPaused = false
        return TransitionActions(stopOverlay = stopOverlay, stopPanel = stopPanel)
    }

    fun setPaused(paused: Boolean) {
        if (activeMode != ActiveMode.NONE) {
            isPaused = paused
        }
    }

    fun requestStop(): TransitionActions {
        activeMode = ActiveMode.NONE
        isPaused = false
        return TransitionActions(stopOverlay = true, stopPanel = true)
    }

    fun onHostStopped(mode: ActiveMode) {
        if (activeMode == mode) {
            activeMode = ActiveMode.NONE
            isPaused = false
        }
    }
}

object JellyRuntimeController {
    private val lock = Any()
    private val stateMachine = RuntimeStateMachine()

    private val _activeMode = MutableStateFlow(ActiveMode.NONE)
    val activeMode: StateFlow<ActiveMode> = _activeMode.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _stopPanelSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val stopPanelSignal: SharedFlow<Unit> = _stopPanelSignal.asSharedFlow()

    fun beginMode(mode: DisplayMode): TransitionActions = synchronized(lock) {
        val actions = stateMachine.requestStart(mode)
        syncFlows()
        if (actions.stopPanel) {
            _stopPanelSignal.tryEmit(Unit)
        }
        actions
    }

    fun setPaused(paused: Boolean) = synchronized(lock) {
        stateMachine.setPaused(paused)
        syncFlows()
    }

    fun stopAll(): TransitionActions = synchronized(lock) {
        val actions = stateMachine.requestStop()
        syncFlows()
        if (actions.stopPanel) {
            _stopPanelSignal.tryEmit(Unit)
        }
        actions
    }

    fun notifyHostStopped(mode: ActiveMode) = synchronized(lock) {
        stateMachine.onHostStopped(mode)
        syncFlows()
    }

    private fun syncFlows() {
        _activeMode.value = stateMachine.activeMode
        _isPaused.value = stateMachine.isPaused
    }
}
