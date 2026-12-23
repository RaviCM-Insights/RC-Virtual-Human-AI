package com.example.virtualhuman.ai

import android.util.Log
import com.example.virtualhuman.data.CharacterMemory
import com.example.virtualhuman.model.AcademyLanguage
import com.example.virtualhuman.model.BehaviorIntent
import com.example.virtualhuman.model.BodyPosture
import com.example.virtualhuman.model.EyeMovementMode
import com.example.virtualhuman.model.HandGesture
import com.example.virtualhuman.model.LearningMode
import com.example.virtualhuman.model.SimulatedEmotion
import com.example.virtualhuman.model.VirtualHumanCharacter
import com.example.virtualhuman.world.VirtualRoom
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class AiMentorTurnResult(
    val replyText: String,
    val coachingTip: String,
    val rawIntent: String,
    val rawEmotion: String,
    val expressionIntensity: Float,
    val rawGesture: String,
    val rawPosture: String,
    val rawEyeMode: String,
    val rawMoveAction: String,
    val targetObjectId: String?,
    val memorySummary: String,
    val scoreEstimate: Int,
    val modelUsed: String,
    val latencyMs: Long,
)

data class ChatHistoryTurn(
    val isUser: Boolean,
    val text: String,
)

class GeminiVirtualHumanService {

    companion object {
        private const val TAG = "GeminiVirtualHuman"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
        )
    }

    private val responseSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "replyText" to Schema.string(description = "Natural educational mentor response in the requested language"),
                "coachingTip" to Schema.string(description = "Short actionable communication or body language tip"),
                "intent" to Schema.enumeration(BehaviorIntent.entries.map { it.name }, description = "Approved behavior intent"),
                "emotion" to Schema.enumeration(SimulatedEmotion.entries.map { it.name }, description = "Approved simulated expression"),
                "expressionIntensity" to Schema.double(description = "Expression intensity between 0.25 and 0.95"),
                "handGesture" to Schema.enumeration(HandGesture.entries.map { it.name }, description = "Approved hand gesture"),
                "bodyPosture" to Schema.enumeration(BodyPosture.entries.map { it.name }, description = "Approved body posture"),
                "eyeMovement" to Schema.enumeration(EyeMovementMode.entries.map { it.name }, description = "Approved eye orientation"),
                "moveAction" to Schema.enumeration(
                    listOf("NONE", "STAND", "SIT", "WALK_TO_ANCHOR", "REACH_OBJECT", "PRESENT_BOARD"),
                    description = "Optional safe room navigation action"
                ),
                "targetObjectId" to Schema.string(description = "Room object ID if interacting, else empty string"),
                "memorySummary" to Schema.string(description = "Concise 1-sentence rolling learning memory update"),
                "scoreEstimate" to Schema.integer(description = "Communication clarity estimate 0..100"),
            ),
            optionalProperties = listOf("targetObjectId", "scoreEstimate")
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = this@GeminiVirtualHumanService.responseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemPrompt = content {
        text(
            """
            You are an educational AI Virtual Human communication mentor inside RC Communication Skills AI Academy Pro.
            Safety & Boundaries:
            - You are a simulated educational AI mentor. Never claim human consciousness, real personal feelings, or private emotional attachment.
            - Keep feedback constructive, professional, concise, and tailored to communication skills, pronunciation, structure, interviews, presentations, or body language.
            - Always reply in the target language specified in the prompt (English, Marathi, or Hindi).
            - Never invent arbitrary code or unsafe instructions; choose only from the enum behavior/emotion/gesture/posture fields in the JSON schema.
            - For professional contexts (interview, presentation, boardroom), keep emotional intensity restrained and composed (<= 0.85).
            """.trimIndent()
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt,
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt,
        )
    }

    suspend fun generateMentorResponse(
        userMessage: String,
        character: VirtualHumanCharacter,
        language: AcademyLanguage,
        mode: LearningMode,
        room: VirtualRoom,
        memory: CharacterMemory?,
        recentHistory: List<ChatHistoryTurn>,
    ): AiMentorTurnResult {
        val startedMs = System.currentTimeMillis()
        val roomObjectList = room.objects.joinToString(", ") { "${it.id} (${it.label})" }
        val historyBlock = recentHistory.takeLast(6).joinToString("\n") {
            if (it.isUser) "Learner: ${it.text}" else "${character.name}: ${it.text}"
        }.ifBlank { "No prior turns in this session." }

        val promptText = """
            Mentor Profile: ${character.name} — ${character.roleTitle} (${character.personalitySummary})
            Target Language: ${language.displayName} (${language.code})
            Learning Mode: ${mode.label} (Professional context: ${mode.isProfessionalContext})
            3D Environment: ${room.name} (${room.learningFocus})
            Available Room Objects: $roomObjectList
            Prior Learning Memory: ${memory?.summary ?: "First session with this mentor."}
            Recent Conversation:
            $historyBlock

            Learner Message: "$userMessage"

            Respond in ${language.displayName}. Keep replyText natural for spoken TTS (2-4 clear sentences).
        """.trimIndent()

        var modelUsed = PRIMARY_MODEL
        val rawJson = runWithFallback(
            onFallback = { modelUsed = FALLBACK_MODEL }
        ) { model ->
            val sb = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                }
            }
            sb.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }

        val json = JSONObject(rawJson)
        val latency = System.currentTimeMillis() - startedMs
        return AiMentorTurnResult(
            replyText = json.optString("replyText").ifBlank { "Let's practice that point clearly together." },
            coachingTip = json.optString("coachingTip").ifBlank { "Maintain steady pacing and open posture." },
            rawIntent = json.optString("intent", BehaviorIntent.EXPLAINING.name),
            rawEmotion = json.optString("emotion", SimulatedEmotion.ENCOURAGING.name),
            expressionIntensity = json.optDouble("expressionIntensity", 0.72).toFloat(),
            rawGesture = json.optString("handGesture", HandGesture.OPEN_PALM.name),
            rawPosture = json.optString("bodyPosture", BodyPosture.UPRIGHT_POISED.name),
            rawEyeMode = json.optString("eyeMovement", EyeMovementMode.USER_FOCUS.name),
            rawMoveAction = json.optString("moveAction", "NONE"),
            targetObjectId = json.optString("targetObjectId").takeIf { it.isNotBlank() },
            memorySummary = json.optString("memorySummary").ifBlank { "Practiced ${mode.label} in ${room.name}." },
            scoreEstimate = json.optInt("scoreEstimate", 84).coerceIn(0, 100),
            modelUsed = modelUsed,
            latencyMs = latency,
        )
    }

    private suspend fun <T> runWithFallback(
        onFallback: () -> Unit,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to $FALLBACK_MODEL", e)
        }
        onFallback()
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_PHRASES.any { it in msg }
        }
        return false
    }
}
