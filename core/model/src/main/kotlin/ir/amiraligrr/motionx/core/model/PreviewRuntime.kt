package ir.amiraligrr.motionx.core.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Last real preview measurements published by the 3D viewport. The main screen shows
 * these values (or "not measured yet") and never fabricates FPS/memory numbers.
 */
object PreviewRuntime {
    private val _stats = MutableStateFlow<PreviewRuntimeStats?>(null)
    val stats: StateFlow<PreviewRuntimeStats?> = _stats

    fun publish(stats: PreviewRuntimeStats) {
        _stats.value = stats
    }

    fun clear() {
        _stats.value = null
    }
}
