package com.example.virtualhuman.engine

import kotlin.math.sin

enum class VisemeShape {
    REST,
    WIDE_A,
    ROUND_O,
    CLOSED_BMP,
    LABIODENTAL_FV,
    NARROW_EE,
}

data class LipSyncFrame(
    val viseme: VisemeShape,
    val jawOpen: Float,
    val lipRound: Float,
    val lipWidth: Float,
    val lipPress: Float,
    val syncModeLabel: String,
    val estimatedDelayMs: Long,
)

class LipSyncEngine {
    private var isActive: Boolean = false
    private var currentUtterance: String = ""
    private var activeWord: String = ""
    private var lastWordEventMs: Long = 0L
    private var lastPulsePhase: Float = 0f

    private var smoothedJaw = 0f
    private var smoothedRound = 0f
    private var smoothedWidth = 0.25f
    private var smoothedPress = 0f

    fun startUtterance(text: String, nowMs: Long) {
        currentUtterance = text
        activeWord = ""
        isActive = true
        lastWordEventMs = nowMs
    }

    fun onWordRange(start: Int, end: Int, nowMs: Long) {
        if (!isActive || currentUtterance.isEmpty()) return
        val safeStart = start.coerceIn(0, currentUtterance.length)
        val safeEnd = end.coerceIn(safeStart, currentUtterance.length)
        if (safeEnd > safeStart) {
            activeWord = currentUtterance.substring(safeStart, safeEnd)
            lastWordEventMs = nowMs
        }
    }

    fun onAudioDone() {
        isActive = false
        activeWord = ""
    }

    fun step(nowMs: Long, deltaMs: Long, speakingSpeed: Float): LipSyncFrame {
        if (!isActive) {
            val closeAlpha = (deltaMs / 75f).coerceIn(0.18f, 0.6f)
            smoothedJaw += (0f - smoothedJaw) * closeAlpha
            smoothedRound += (0f - smoothedRound) * closeAlpha
            smoothedWidth += (0.20f - smoothedWidth) * closeAlpha
            smoothedPress += (0f - smoothedPress) * closeAlpha
            return LipSyncFrame(
                viseme = VisemeShape.REST,
                jawOpen = smoothedJaw.coerceIn(0f, 1f),
                lipRound = smoothedRound.coerceIn(0f, 1f),
                lipWidth = smoothedWidth.coerceIn(0f, 1f),
                lipPress = smoothedPress.coerceIn(0f, 1f),
                syncModeLabel = "Audio-Word Idle",
                estimatedDelayMs = 0L,
            )
        }

        val sinceWord = (nowMs - lastWordEventMs).coerceAtLeast(0L)
        // Pause awareness: during sentence/comma pauses (>480ms with no word boundary), close mouth cleanly
        val isPauseGap = sinceWord in 480L..1200L && activeWord.endsWith(",") ||
            (sinceWord > 580L && activeWord.isNotEmpty() && activeWord.lastOrNull() in setOf('.', '!', '?', '।'))

        val target = if (isPauseGap) {
            VisemeShape.REST
        } else {
            classifyWordViseme(activeWord, nowMs, speakingSpeed)
        }

        lastPulsePhase += (deltaMs / 1000f) * (7.5f * speakingSpeed.coerceIn(0.7f, 1.5f))
        val syllablePulse = if (target == VisemeShape.REST) 0f else (0.65f + 0.35f * sin(lastPulsePhase * 3.2f))

        val (tJaw, tRound, tWidth, tPress) = when (target) {
            VisemeShape.REST -> listOf(0.02f, 0.05f, 0.22f, 0.05f)
            VisemeShape.WIDE_A -> listOf(0.76f * syllablePulse, 0.18f, 0.55f, 0.0f)
            VisemeShape.ROUND_O -> listOf(0.54f * syllablePulse, 0.85f, 0.25f, 0.0f)
            VisemeShape.CLOSED_BMP -> listOf(0.03f, 0.08f, 0.28f, 0.85f)
            VisemeShape.LABIODENTAL_FV -> listOf(0.18f, 0.12f, 0.46f, 0.45f)
            VisemeShape.NARROW_EE -> listOf(0.32f * syllablePulse, 0.08f, 0.88f, 0.0f)
        }

        val alpha = (deltaMs / 65f).coerceIn(0.20f, 0.68f)
        smoothedJaw += (tJaw - smoothedJaw) * alpha
        smoothedRound += (tRound - smoothedRound) * alpha
        smoothedWidth += (tWidth - smoothedWidth) * alpha
        smoothedPress += (tPress - smoothedPress) * alpha

        return LipSyncFrame(
            viseme = target,
            jawOpen = smoothedJaw.coerceIn(0f, 1f),
            lipRound = smoothedRound.coerceIn(0f, 1f),
            lipWidth = smoothedWidth.coerceIn(0f, 1f),
            lipPress = smoothedPress.coerceIn(0f, 1f),
            syncModeLabel = if (activeWord.isNotBlank()) "Audio-Word Sync" else "Speech Envelope Sync",
            estimatedDelayMs = (sinceWord.coerceAtMost(95L)),
        )
    }

    private fun classifyWordViseme(word: String, nowMs: Long, speed: Float): VisemeShape {
        val clean = word.lowercase().trim()
        if (clean.isEmpty()) {
            val cycle = ((nowMs * speed / 150f).toInt()) % 4
            return when (cycle) {
                0 -> VisemeShape.WIDE_A
                1 -> VisemeShape.NARROW_EE
                2 -> VisemeShape.ROUND_O
                else -> VisemeShape.CLOSED_BMP
            }
        }
        val idx = ((nowMs / 110L).toInt()).coerceAtLeast(0) % clean.length
        return when (clean[idx]) {
            'b', 'm', 'p', 'ब', 'म', 'प', 'भ' -> VisemeShape.CLOSED_BMP
            'f', 'v', 'फ', 'व' -> VisemeShape.LABIODENTAL_FV
            'o', 'u', 'w', 'ओ', 'उ', 'ऊ', 'औ' -> VisemeShape.ROUND_O
            'e', 'i', 'y', 'इ', 'ई', 'ए', 'ऐ' -> VisemeShape.NARROW_EE
            else -> VisemeShape.WIDE_A
        }
    }
}
