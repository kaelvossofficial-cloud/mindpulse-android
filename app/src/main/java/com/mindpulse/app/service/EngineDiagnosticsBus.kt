package com.mindpulse.app.service

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class EngineDiagnostics(
    val serviceConnected: Boolean = false,
    val lastActivePackage: String = "None",
    val lastPlatformLabel: String = "Waiting for Reels/Shorts",
    val inShortFormFeed: Boolean = false,
    val lastDecisionSummary: String = "Idle",
    val sessionReelsCount: Int = 0,
    val lastEventTimestampMs: Long = 0L
)

@Singleton
class EngineDiagnosticsBus @Inject constructor() {
    private val _diagnostics = MutableStateFlow(EngineDiagnostics())
    val diagnostics: StateFlow<EngineDiagnostics> = _diagnostics.asStateFlow()

    fun setConnected(connected: Boolean) {
        _diagnostics.update {
            it.copy(
                serviceConnected = connected,
                lastDecisionSummary = if (connected) "Sensor listening" else "Service disconnected"
            )
        }
    }

    fun recordEvent(
        packageName: String,
        platformLabel: String,
        inShortFormFeed: Boolean,
        decisionSummary: String,
        incremented: Boolean
    ) {
        _diagnostics.update { prev ->
            prev.copy(
                serviceConnected = true,
                lastActivePackage = packageName,
                lastPlatformLabel = platformLabel,
                inShortFormFeed = inShortFormFeed,
                lastDecisionSummary = decisionSummary,
                sessionReelsCount = if (incremented) prev.sessionReelsCount + 1 else prev.sessionReelsCount,
                lastEventTimestampMs = System.currentTimeMillis()
            )
        }
    }
}
