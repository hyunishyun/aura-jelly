package com.hyun.aurajelly.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

object JellyRuntimeController {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _stopPanelSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val stopPanelSignal: SharedFlow<Unit> = _stopPanelSignal.asSharedFlow()

    fun markRunning() {
        _isRunning.value = true
    }

    fun requestStop() {
        _isRunning.value = false
        _stopPanelSignal.tryEmit(Unit)
    }

    fun markStopped() {
        _isRunning.value = false
    }
}
