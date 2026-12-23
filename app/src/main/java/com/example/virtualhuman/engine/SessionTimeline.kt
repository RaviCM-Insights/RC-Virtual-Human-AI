package com.example.virtualhuman.engine

import com.example.virtualhuman.model.EmotionalInstruction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

data class SessionTimelineSnapshot(
    val turnId: Long = 0L,
    val activeSubtitle: String = "",
    val fullResponseText: String = "",
    val isAudioPlaying: Boolean = false,
    val wasInterrupted: Boolean = false,
    val activeInstruction: EmotionalInstruction? = null,
    val playbackStartedMs: Long = 0L,
)

class SessionTimeline {
    private val turnCounter = AtomicLong(0L)

    private val _snapshot = MutableStateFlow(SessionTimelineSnapshot())
    val snapshot: StateFlow<SessionTimelineSnapshot> = _snapshot.asStateFlow()

    fun beginResponseTurn(fullText: String, instruction: EmotionalInstruction): Long {
        val id = turnCounter.incrementAndGet()
        _snapshot.value = SessionTimelineSnapshot(
            turnId = id,
            activeSubtitle = fullText.take(180),
            fullResponseText = fullText,
            isAudioPlaying = true,
            wasInterrupted = false,
            activeInstruction = instruction,
            playbackStartedMs = System.currentTimeMillis(),
        )
        return id
    }

    fun updateActiveSubtitleWordRange(turnId: Long, fullText: String, start: Int, end: Int) {
        if (_snapshot.value.turnId != turnId) return
        val safeEnd = end.coerceIn(0, fullText.length)
        val windowStart = (start - 48).coerceAtLeast(0)
        val windowEnd = (safeEnd + 92).coerceAtMost(fullText.length)
        val snippet = fullText.substring(windowStart, windowEnd).trim()
        _snapshot.value = _snapshot.value.copy(activeSubtitle = snippet)
    }

    fun completeAudioTurn(turnId: Long) {
        if (_snapshot.value.turnId != turnId) return
        _snapshot.value = _snapshot.value.copy(isAudioPlaying = false)
    }

    fun interruptAll() {
        turnCounter.incrementAndGet()
        _snapshot.value = _snapshot.value.copy(
            isAudioPlaying = false,
            wasInterrupted = true,
            activeSubtitle = "Listening...",
        )
    }
}
