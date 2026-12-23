package com.example.virtualhuman.engine

import com.example.virtualhuman.model.BodyPosture
import com.example.virtualhuman.model.EmotionalInstruction
import com.example.virtualhuman.model.EyeMovementMode
import com.example.virtualhuman.model.HandGesture
import com.example.virtualhuman.model.SimulatedEmotion
import kotlin.math.abs

data class BlendedExpressionState(
    val primaryEmotion: SimulatedEmotion,
    val secondaryEmotion: SimulatedEmotion?,
    val smileWeight: Float,
    val browLiftWeight: Float,
    val browFurrowWeight: Float,
    val eyeOpenWeight: Float,
    val headTiltWeight: Float,
    val effectiveIntensity: Float,
    val subtleBlendSummary: String,
)

class EmotionExpressionEngine {
    private var currentPrimary: SimulatedEmotion = SimulatedEmotion.NEUTRAL
    private var currentSecondary: SimulatedEmotion? = null
    private var targetPrimary: SimulatedEmotion = SimulatedEmotion.NEUTRAL
    private var targetSecondary: SimulatedEmotion? = null

    private var currentIntensity: Float = 0.55f
    private var targetIntensity: Float = 0.55f
    private var transitionDurationMs: Long = 520L
    private var elapsedTransitionMs: Long = 520L

    private data class FacialTargets(
        val smile: Float,
        val browLift: Float,
        val browFurrow: Float,
        val eyeOpen: Float,
        val headTilt: Float,
    )

    private var curSmile = 0.25f
    private var curBrowLift = 0.10f
    private var curBrowFurrow = 0.0f
    private var curEyeOpen = 1.0f
    private var curHeadTilt = 0.0f

    fun applyInstruction(
        instruction: EmotionalInstruction,
        isProfessionalContext: Boolean,
        userExpressionScale: Float,
    ): BlendedExpressionState {
        val rawCap = if (isProfessionalContext) instruction.expressionType.professionalCap else 1.0f
        val clampedIntensity = (instruction.expressionIntensity * userExpressionScale).coerceIn(0.15f, rawCap)

        // Smooth bridge: if jumping between unrelated polarities, keep previous subtle tone as secondary blend
        targetSecondary = if (currentPrimary != instruction.expressionType) currentPrimary else null
        targetPrimary = instruction.expressionType
        targetIntensity = clampedIntensity
        transitionDurationMs = instruction.transitionTimeMs.coerceIn(280L, 1200L)
        elapsedTransitionMs = 0L

        return currentStateSnapshot()
    }

    fun step(deltaMs: Long): BlendedExpressionState {
        if (elapsedTransitionMs < transitionDurationMs) {
            elapsedTransitionMs = (elapsedTransitionMs + deltaMs).coerceAtMost(transitionDurationMs)
        }
        val t = if (transitionDurationMs <= 0L) 1f else (elapsedTransitionMs.toFloat() / transitionDurationMs.toFloat()).coerceIn(0f, 1f)
        val smoothT = t * t * (3f - 2f * t)

        val primaryVec = targetForEmotion(targetPrimary)
        val secVec = targetSecondary?.let { targetForEmotion(it) }
        val blendSmile = if (secVec != null) primaryVec.smile * 0.82f + secVec.smile * 0.18f else primaryVec.smile
        val blendBrowLift = if (secVec != null) primaryVec.browLift * 0.82f + secVec.browLift * 0.18f else primaryVec.browLift
        val blendBrowFurrow = if (secVec != null) primaryVec.browFurrow * 0.82f + secVec.browFurrow * 0.18f else primaryVec.browFurrow
        val blendEyeOpen = if (secVec != null) primaryVec.eyeOpen * 0.82f + secVec.eyeOpen * 0.18f else primaryVec.eyeOpen
        val blendHeadTilt = if (secVec != null) primaryVec.headTilt * 0.82f + secVec.headTilt * 0.18f else primaryVec.headTilt

        val lerpFactor = (deltaMs / 160f).coerceIn(0.05f, 0.35f) * (0.4f + 0.6f * smoothT)
        curSmile += (blendSmile * targetIntensity - curSmile) * lerpFactor
        curBrowLift += (blendBrowLift * targetIntensity - curBrowLift) * lerpFactor
        curBrowFurrow += (blendBrowFurrow * targetIntensity - curBrowFurrow) * lerpFactor
        curEyeOpen += ((0.85f + (blendEyeOpen - 0.85f) * targetIntensity) - curEyeOpen) * lerpFactor
        curHeadTilt += (blendHeadTilt * targetIntensity - curHeadTilt) * lerpFactor
        currentIntensity += (targetIntensity - currentIntensity) * lerpFactor

        if (abs(currentIntensity - targetIntensity) < 0.03f && t >= 0.99f) {
            currentPrimary = targetPrimary
            currentSecondary = targetSecondary
        }

        return currentStateSnapshot()
    }

    fun currentStateSnapshot(): BlendedExpressionState {
        val blendNote = if (targetSecondary != null && targetSecondary != targetPrimary) {
            "${targetPrimary.label} + subtle ${targetSecondary?.label}"
        } else {
            targetPrimary.label
        }
        return BlendedExpressionState(
            primaryEmotion = targetPrimary,
            secondaryEmotion = targetSecondary,
            smileWeight = curSmile.coerceIn(-0.4f, 1.0f),
            browLiftWeight = curBrowLift.coerceIn(0f, 1f),
            browFurrowWeight = curBrowFurrow.coerceIn(0f, 1f),
            eyeOpenWeight = curEyeOpen.coerceIn(0.6f, 1.2f),
            headTiltWeight = curHeadTilt.coerceIn(-0.4f, 0.4f),
            effectiveIntensity = currentIntensity.coerceIn(0f, 1f),
            subtleBlendSummary = blendNote,
        )
    }

    fun defaultInstructionFor(
        emotion: SimulatedEmotion,
        isProfessionalContext: Boolean,
    ): EmotionalInstruction = EmotionalInstruction(
        expressionType = emotion,
        expressionIntensity = if (isProfessionalContext) emotion.professionalCap else 0.85f,
        facialAnimation = "smooth_${emotion.name.lowercase()}",
        voiceTone = if (isProfessionalContext) "calm_professional" else "warm_educational",
        eyeMovement = when (emotion) {
            SimulatedEmotion.THINKING, SimulatedEmotion.CURIOUS -> EyeMovementMode.UPWARD_THINK
            SimulatedEmotion.FOCUSED, SimulatedEmotion.ASSERTIVE -> EyeMovementMode.PRESENTATION_SCAN
            else -> EyeMovementMode.USER_FOCUS
        },
        bodyPosture = if (isProfessionalContext) BodyPosture.UPRIGHT_POISED else BodyPosture.RELAXED_OPEN,
        handGesture = when (emotion) {
            SimulatedEmotion.HAPPY, SimulatedEmotion.ENCOURAGING -> HandGesture.OPEN_PALM
            SimulatedEmotion.THINKING -> HandGesture.THOUGHTFUL_CHIN
            SimulatedEmotion.CONFIDENT, SimulatedEmotion.ASSERTIVE -> HandGesture.EMPHASIS_BOTH
            else -> HandGesture.RELAXED
        },
        durationMs = 2600L,
        transitionTimeMs = 480L,
    )

    private fun targetForEmotion(emotion: SimulatedEmotion): FacialTargets = when (emotion) {
        SimulatedEmotion.NEUTRAL -> FacialTargets(0.12f, 0.08f, 0.00f, 1.00f, 0.00f)
        SimulatedEmotion.HAPPY -> FacialTargets(0.75f, 0.30f, 0.00f, 1.04f, 0.08f)
        SimulatedEmotion.EXCITED -> FacialTargets(0.85f, 0.52f, 0.00f, 1.12f, 0.12f)
        SimulatedEmotion.CALM -> FacialTargets(0.28f, 0.10f, 0.00f, 0.96f, 0.02f)
        SimulatedEmotion.CARING -> FacialTargets(0.45f, 0.25f, 0.05f, 0.98f, 0.14f)
        SimulatedEmotion.CONCERNED -> FacialTargets(-0.10f, 0.18f, 0.42f, 0.95f, -0.10f)
        SimulatedEmotion.CURIOUS -> FacialTargets(0.22f, 0.48f, 0.05f, 1.08f, 0.18f)
        SimulatedEmotion.THINKING -> FacialTargets(0.05f, 0.14f, 0.22f, 0.92f, 0.16f)
        SimulatedEmotion.SURPRISED -> FacialTargets(0.15f, 0.72f, 0.00f, 1.18f, -0.05f)
        SimulatedEmotion.CONFUSED -> FacialTargets(-0.08f, 0.28f, 0.45f, 0.98f, -0.16f)
        SimulatedEmotion.SERIOUS -> FacialTargets(0.00f, 0.02f, 0.26f, 0.96f, 0.00f)
        SimulatedEmotion.DISAPPOINTED -> FacialTargets(-0.26f, 0.04f, 0.34f, 0.88f, -0.08f)
        SimulatedEmotion.CONFIDENT -> FacialTargets(0.42f, 0.20f, 0.00f, 1.02f, 0.04f)
        SimulatedEmotion.ENCOURAGING -> FacialTargets(0.62f, 0.36f, 0.00f, 1.05f, 0.10f)
        SimulatedEmotion.FOCUSED -> FacialTargets(0.10f, 0.08f, 0.14f, 1.04f, 0.02f)
        SimulatedEmotion.ASSERTIVE -> FacialTargets(0.16f, 0.14f, 0.12f, 1.05f, 0.00f)
    }
}
