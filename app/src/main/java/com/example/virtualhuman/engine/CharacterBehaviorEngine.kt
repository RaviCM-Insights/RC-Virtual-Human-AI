package com.example.virtualhuman.engine

import com.example.virtualhuman.model.BehaviorIntent
import com.example.virtualhuman.model.BodyPosture
import com.example.virtualhuman.model.EmotionalInstruction
import com.example.virtualhuman.model.EyeMovementMode
import com.example.virtualhuman.model.HandGesture
import com.example.virtualhuman.model.LearningMode
import com.example.virtualhuman.model.SimulatedEmotion

data class ValidatedBehaviorCommand(
    val intent: BehaviorIntent,
    val emotionalInstruction: EmotionalInstruction,
    val targetRoomId: String?,
    val targetObjectId: String?,
    val moveAction: String,
    val shouldSpeak: Boolean,
)

class CharacterBehaviorEngine {

    private val allowedRoomIds = setOf(
        "home_entrance", "study_room", "bedroom", "bathroom", "living_room", "kitchen",
        "interview_room", "conference_room", "presentation_auditorium", "virtual_classroom",
        "data_analytics_office", "software_dev_office", "customer_service_center", "virtual_cafe",
        "business_exhibition", "online_meeting_studio", "training_lab", "public_speaking_stage",
    )

    private val allowedMoveActions = setOf(
        "STAND", "SIT", "WALK_TO_ANCHOR", "OPEN_DOOR", "REACH_OBJECT", "PRESENT_BOARD", "NONE"
    )

    fun resolveCommand(
        rawIntent: String?,
        rawEmotion: String?,
        rawIntensity: Float?,
        rawGesture: String?,
        rawPosture: String?,
        rawEyeMode: String?,
        rawMoveAction: String?,
        rawTargetRoomId: String?,
        rawTargetObjectId: String?,
        learningMode: LearningMode,
    ): ValidatedBehaviorCommand {
        val intent = BehaviorIntent.entries.firstOrNull {
            it.name.equals(rawIntent?.trim(), ignoreCase = true)
        } ?: defaultIntentForMode(learningMode)

        val emotion = SimulatedEmotion.entries.firstOrNull {
            it.name.equals(rawEmotion?.trim(), ignoreCase = true)
        } ?: defaultEmotionForIntent(intent)

        val gesture = HandGesture.entries.firstOrNull {
            it.name.equals(rawGesture?.trim(), ignoreCase = true)
        } ?: defaultGestureForIntent(intent)

        val posture = BodyPosture.entries.firstOrNull {
            it.name.equals(rawPosture?.trim(), ignoreCase = true)
        } ?: defaultPostureForIntent(intent, learningMode)

        val eyeMode = EyeMovementMode.entries.firstOrNull {
            it.name.equals(rawEyeMode?.trim(), ignoreCase = true)
        } ?: defaultEyeModeForIntent(intent)

        val moveAction = rawMoveAction?.trim()?.uppercase()?.takeIf { it in allowedMoveActions } ?: "NONE"
        val safeRoom = rawTargetRoomId?.trim()?.lowercase()?.takeIf { it in allowedRoomIds }
        val safeObject = rawTargetObjectId?.trim()?.lowercase()
            ?.takeIf { it.matches(Regex("^[a-z0-9_]{2,40}$")) }

        val rawScore = (rawIntensity ?: 0.72f).coerceIn(0.2f, 1.0f)
        val cappedIntensity = if (learningMode.isProfessionalContext) {
            rawScore.coerceAtMost(emotion.professionalCap)
        } else {
            rawScore
        }

        val instruction = EmotionalInstruction(
            expressionType = emotion,
            expressionIntensity = cappedIntensity,
            facialAnimation = "blended_${emotion.name.lowercase()}",
            voiceTone = if (learningMode.isProfessionalContext) "measured_coach" else "friendly_mentor",
            eyeMovement = eyeMode,
            bodyPosture = posture,
            handGesture = gesture,
            durationMs = 2800L,
            transitionTimeMs = 460L,
        )

        return ValidatedBehaviorCommand(
            intent = intent,
            emotionalInstruction = instruction,
            targetRoomId = safeRoom,
            targetObjectId = safeObject,
            moveAction = moveAction,
            shouldSpeak = intent != BehaviorIntent.LISTENING,
        )
    }

    private fun defaultIntentForMode(mode: LearningMode): BehaviorIntent = when (mode) {
        LearningMode.INTERVIEW_PREP -> BehaviorIntent.INTERVIEW
        LearningMode.PRESENTATION_COACH -> BehaviorIntent.PRESENTATION
        LearningMode.BODY_LANGUAGE_ACADEMY -> BehaviorIntent.EXPLAINING
        LearningMode.DAILY_LIFE_ENGLISH -> BehaviorIntent.DAILY_ROUTINE
        LearningMode.CUSTOMER_CARE -> BehaviorIntent.ENCOURAGEMENT
        LearningMode.FREE_CONVERSATION -> BehaviorIntent.EXPLAINING
    }

    private fun defaultEmotionForIntent(intent: BehaviorIntent): SimulatedEmotion = when (intent) {
        BehaviorIntent.GREETING -> SimulatedEmotion.HAPPY
        BehaviorIntent.LISTENING -> SimulatedEmotion.CURIOUS
        BehaviorIntent.THINKING -> SimulatedEmotion.THINKING
        BehaviorIntent.EXPLAINING -> SimulatedEmotion.CONFIDENT
        BehaviorIntent.INTERVIEW -> SimulatedEmotion.FOCUSED
        BehaviorIntent.PRESENTATION -> SimulatedEmotion.CONFIDENT
        BehaviorIntent.ENCOURAGEMENT -> SimulatedEmotion.ENCOURAGING
        BehaviorIntent.COUNTING_POINTS -> SimulatedEmotion.FOCUSED
        BehaviorIntent.OPEN_PALM -> SimulatedEmotion.CALM
        BehaviorIntent.POINTING -> SimulatedEmotion.FOCUSED
        BehaviorIntent.DAILY_ROUTINE -> SimulatedEmotion.CALM
        BehaviorIntent.ASKING_QUESTION -> SimulatedEmotion.CURIOUS
        BehaviorIntent.POLITE_DISAGREEMENT -> SimulatedEmotion.SERIOUS
        BehaviorIntent.ENDING_CONVERSATION -> SimulatedEmotion.CARING
    }

    private fun defaultGestureForIntent(intent: BehaviorIntent): HandGesture = when (intent) {
        BehaviorIntent.GREETING -> HandGesture.WAVE_GREET
        BehaviorIntent.LISTENING -> HandGesture.FOLDED_LISTEN
        BehaviorIntent.THINKING -> HandGesture.THOUGHTFUL_CHIN
        BehaviorIntent.EXPLAINING, BehaviorIntent.OPEN_PALM -> HandGesture.OPEN_PALM
        BehaviorIntent.INTERVIEW -> HandGesture.FOLDED_LISTEN
        BehaviorIntent.PRESENTATION -> HandGesture.EMPHASIS_BOTH
        BehaviorIntent.ENCOURAGEMENT -> HandGesture.OPEN_PALM
        BehaviorIntent.COUNTING_POINTS -> HandGesture.COUNT_TWO
        BehaviorIntent.POINTING -> HandGesture.POINT_BOARD
        BehaviorIntent.DAILY_ROUTINE -> HandGesture.REACH_FORWARD
        BehaviorIntent.ASKING_QUESTION -> HandGesture.OPEN_PALM
        BehaviorIntent.POLITE_DISAGREEMENT -> HandGesture.OPEN_PALM
        BehaviorIntent.ENDING_CONVERSATION -> HandGesture.WAVE_GREET
    }

    private fun defaultPostureForIntent(intent: BehaviorIntent, mode: LearningMode): BodyPosture = when {
        intent == BehaviorIntent.INTERVIEW || mode == LearningMode.INTERVIEW_PREP -> BodyPosture.SEATED_INTERVIEW
        intent == BehaviorIntent.PRESENTATION || mode == LearningMode.PRESENTATION_COACH -> BodyPosture.PRESENTER_STANCE
        intent == BehaviorIntent.LISTENING -> BodyPosture.LEAN_FORWARD_ATTENTIVE
        else -> BodyPosture.UPRIGHT_POISED
    }

    private fun defaultEyeModeForIntent(intent: BehaviorIntent): EyeMovementMode = when (intent) {
        BehaviorIntent.THINKING -> EyeMovementMode.UPWARD_THINK
        BehaviorIntent.PRESENTATION -> EyeMovementMode.PRESENTATION_SCAN
        BehaviorIntent.POINTING -> EyeMovementMode.OBJECT_FOCUS
        else -> EyeMovementMode.USER_FOCUS
    }
}
