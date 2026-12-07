package com.example.core.perf

import com.example.core.model.PerformanceMetrics
import com.example.core.model.ResolvedKeyboardMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object PerformanceTracker {
  private val _metrics = MutableStateFlow(PerformanceMetrics())
  val metrics: StateFlow<PerformanceMetrics> = _metrics.asStateFlow()

  fun recordStartup(isCold: Boolean, durationMs: Long) {
    val cur = _metrics.value
    _metrics.value =
      if (isCold) cur.copy(coldStartupMs = durationMs)
      else cur.copy(warmStartupMs = durationMs)
  }

  fun recordKeystroke(renderLatencyMicros: Long, suggestionLatencyMicros: Long) {
    val cur = _metrics.value
    val rt = Runtime.getRuntime()
    val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024f * 1024f)
    _metrics.value =
      cur.copy(
        lastKeyLatencyMicros = renderLatencyMicros,
        lastSuggestionLatencyMicros = suggestionLatencyMicros,
        javaHeapUsedMb = usedMb,
        totalSessionKeystrokes = cur.totalSessionKeystrokes + 1,
      )
  }

  fun updateContext(
    mode: ResolvedKeyboardMode,
    packageName: String,
    incognitoActive: Boolean,
  ) {
    val rt = Runtime.getRuntime()
    val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024f * 1024f)
    _metrics.value =
      _metrics.value.copy(
        activeMode = mode,
        activePackageName = packageName,
        incognitoActive = incognitoActive,
        javaHeapUsedMb = usedMb,
      )
  }
}
