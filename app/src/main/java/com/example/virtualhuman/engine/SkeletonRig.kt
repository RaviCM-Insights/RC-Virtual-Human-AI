package com.example.virtualhuman.engine

import com.example.virtualhuman.model.AnimationState
import com.example.virtualhuman.model.BodyPosture
import com.example.virtualhuman.model.EyeMovementMode
import com.example.virtualhuman.model.HandGesture
import kotlin.math.cos
import kotlin.math.sin

data class HumanoidPose(
    val rootPosX: Float = 0f,
    val rootPosY: Float = 0f,
    val rootPosZ: Float = 0f,
    val rootYawDeg: Float = 0f,
    val pelvisHeight: Float = 0.92f,
    val spineLeanDeg: Float = 0f,
    val chestTwistDeg: Float = 0f,
    val breathingExpand: Float = 0f,
    val neckPitchDeg: Float = 0f,
    val headPitchDeg: Float = 0f,
    val headYawDeg: Float = 0f,
    val headRollDeg: Float = 0f,
    val eyeYawDeg: Float = 0f,
    val eyePitchDeg: Float = 0f,
    val blinkClosed: Float = 0f,
    val smileWeight: Float = 0.2f,
    val browLiftWeight: Float = 0.1f,
    val browFurrowWeight: Float = 0f,
    val jawOpenWeight: Float = 0f,
    val lipRoundWeight: Float = 0f,
    val lipWidthWeight: Float = 0.25f,
    val leftShoulderPitchDeg: Float = 6f,
    val leftShoulderRollDeg: Float = -10f,
    val leftElbowBendDeg: Float = 18f,
    val leftWristAngleDeg: Float = 0f,
    val leftFingerSpread: Float = 0.2f,
    val rightShoulderPitchDeg: Float = 6f,
    val rightShoulderRollDeg: Float = 10f,
    val rightElbowBendDeg: Float = 18f,
    val rightWristAngleDeg: Float = 0f,
    val rightFingerSpread: Float = 0.2f,
    val rightFingerExtendCount: Int = 5,
    val leftHipPitchDeg: Float = 0f,
    val leftKneeBendDeg: Float = 0f,
    val rightHipPitchDeg: Float = 0f,
    val rightKneeBendDeg: Float = 0f,
    val hairSwayDeg: Float = 0f,
    val heldObjectActive: Boolean = false,
)

class ProceduralPoseSolver {
    private var simTimeSec = 0f
    private var nextBlinkAtSec = 2.8f
    private var currentPose = HumanoidPose()

    fun solve(
        deltaSec: Float,
        worldX: Float,
        worldZ: Float,
        yawDeg: Float,
        animationState: AnimationState,
        posture: BodyPosture,
        gesture: HandGesture,
        eyeMode: EyeMovementMode,
        expression: BlendedExpressionState,
        lipSync: LipSyncFrame,
        gestureIntensity: Float,
        slowMotion: Boolean,
        hasHeldObject: Boolean,
    ): HumanoidPose {
        val dt = (deltaSec * if (slowMotion) 0.45f else 1.0f).coerceIn(0.001f, 0.08f)
        simTimeSec += dt

        // Blink pulse every 2.8s - 4.4s
        val blink = if (simTimeSec >= nextBlinkAtSec) {
            val phase = simTimeSec - nextBlinkAtSec
            if (phase < 0.16f) {
                sin((phase / 0.16f) * Math.PI).toFloat()
            } else {
                nextBlinkAtSec = simTimeSec + 3.0f + (sin(simTimeSec) + 1f) * 0.7f
                0f
            }
        } else {
            0f
        }

        val breath = (0.5f + 0.5f * sin(simTimeSec * 1.9f)) * 0.022f
        val weightShift = sin(simTimeSec * 0.75f) * 0.025f
        val gScale = gestureIntensity.coerceIn(0.3f, 1.5f)

        val isSeated = animationState == AnimationState.IDLE_SITTING ||
            animationState == AnimationState.INTERVIEW_POSTURE ||
            posture == BodyPosture.SEATED_INTERVIEW

        val targetPelvisY = when {
            isSeated -> 0.56f
            animationState == AnimationState.WALKING -> 0.91f + kotlin.math.abs(sin(simTimeSec * 7.2f)) * 0.032f
            else -> 0.92f
        }

        val spineLean = when {
            posture == BodyPosture.SLUMPED_BAD_DEMO -> 22f
            posture == BodyPosture.LEAN_FORWARD_ATTENTIVE -> 7f
            posture == BodyPosture.SEATED_INTERVIEW -> -2f
            animationState == AnimationState.WALKING -> 5f
            else -> 1f
        }

        val nodPulse = if (animationState == AnimationState.LISTENING) {
            sin(simTimeSec * 2.4f).coerceAtLeast(0f) * 5.5f
        } else 0f

        val (eyeYaw, eyePitch) = when (eyeMode) {
            EyeMovementMode.USER_FOCUS -> Pair(sin(simTimeSec * 0.6f) * 2.5f, 0f)
            EyeMovementMode.NATURAL_GLANCE -> Pair(sin(simTimeSec * 0.9f) * 10f, cos(simTimeSec * 0.7f) * 3f)
            EyeMovementMode.UPWARD_THINK -> Pair(11f, 8f)
            EyeMovementMode.PRESENTATION_SCAN -> Pair(sin(simTimeSec * 1.1f) * 18f, 1f)
            EyeMovementMode.DOWNWARD_NOTES -> Pair(sin(simTimeSec * 0.8f) * 4f, -12f)
            EyeMovementMode.OBJECT_FOCUS -> Pair(-8f, -6f)
        }

        val (headYaw, headPitch) = when (animationState) {
            AnimationState.THINKING -> Pair(8f + sin(simTimeSec * 1.1f) * 3f, 6f)
            AnimationState.PRESENTATION_POSTURE -> Pair(sin(simTimeSec * 0.85f) * 14f, 1f)
            AnimationState.BAD_POSTURE_DEMO -> Pair(-14f, -12f)
            AnimationState.LISTENING -> Pair(sin(simTimeSec * 0.5f) * 4f, -nodPulse)
            else -> Pair(sin(simTimeSec * 0.45f) * 4f, sin(simTimeSec * 0.8f) * 1.8f)
        }

        val headRoll = expression.headTiltWeight * 14f +
            if (posture == BodyPosture.SLUMPED_BAD_DEMO) -8f else 0f

        // Legs
        val (lHip, lKnee, rHip, rKnee) = when {
            isSeated -> listOf(-86f, 88f, -86f, 88f)
            animationState == AnimationState.WALKING -> {
                val stride = sin(simTimeSec * 7.2f) * 28f
                val lK = (-sin(simTimeSec * 7.2f)).coerceAtLeast(0f) * 34f + 8f
                val rK = (sin(simTimeSec * 7.2f)).coerceAtLeast(0f) * 34f + 8f
                listOf(stride, lK, -stride, rK)
            }
            else -> listOf(0f, 3f, 0f, 3f)
        }

        // Arms & hands
        val speakWave = if (animationState == AnimationState.SPEAKING || animationState == AnimationState.EXPLAINING || animationState == AnimationState.PRESENTATION_POSTURE) {
            sin(simTimeSec * 4.2f) * 14f * gScale
        } else 0f

        var lShPitch = 6f
        var lShRoll = -10f
        var lElbow = 18f
        var rShPitch = 6f
        var rShRoll = 10f
        var rElbow = 18f
        var rFingers = 5

        if (animationState == AnimationState.WALKING) {
            val armSwing = sin(simTimeSec * 7.2f) * 20f
            lShPitch = -armSwing
            rShPitch = armSwing
            lElbow = 20f
            rElbow = 20f
        } else if (posture == BodyPosture.SLUMPED_BAD_DEMO) {
            lShPitch = 16f
            lShRoll = 12f
            lElbow = 65f
            rShPitch = 16f
            rShRoll = -12f
            rElbow = 65f
        } else {
            when (gesture) {
                HandGesture.RELAXED -> {
                    lShPitch = 5f; lShRoll = -8f; lElbow = 16f
                    rShPitch = 5f; rShRoll = 8f; rElbow = 16f
                }
                HandGesture.WAVE_GREET -> {
                    lShPitch = 6f; lShRoll = -10f; lElbow = 18f
                    rShPitch = 105f; rShRoll = 26f + sin(simTimeSec * 8f) * 14f * gScale; rElbow = 68f
                }
                HandGesture.OPEN_PALM -> {
                    lShPitch = 36f + speakWave * 0.4f; lShRoll = -22f; lElbow = 64f
                    rShPitch = 44f + speakWave * 0.6f; rShRoll = 26f; rElbow = 72f
                }
                HandGesture.COUNT_ONE -> {
                    rShPitch = 52f; rShRoll = 18f; rElbow = 82f; rFingers = 1
                }
                HandGesture.COUNT_TWO -> {
                    rShPitch = 54f; rShRoll = 18f; rElbow = 82f; rFingers = 2
                }
                HandGesture.COUNT_THREE -> {
                    rShPitch = 56f; rShRoll = 18f; rElbow = 82f; rFingers = 3
                }
                HandGesture.POINT_BOARD, HandGesture.POINT_LAPTOP -> {
                    rShPitch = 68f; rShRoll = 22f; rElbow = 24f; rFingers = 1
                }
                HandGesture.FOLDED_LISTEN -> {
                    lShPitch = 28f; lShRoll = 8f; lElbow = 76f
                    rShPitch = 28f; rShRoll = -8f; rElbow = 76f
                }
                HandGesture.THOUGHTFUL_CHIN -> {
                    lShPitch = 12f; lShRoll = -8f; lElbow = 32f
                    rShPitch = 68f; rShRoll = -6f; rElbow = 112f
                }
                HandGesture.EMPHASIS_BOTH -> {
                    lShPitch = 46f + speakWave * 0.5f; lShRoll = -28f; lElbow = 70f
                    rShPitch = 46f - speakWave * 0.5f; rShRoll = 28f; rElbow = 70f
                }
                HandGesture.REACH_FORWARD -> {
                    lShPitch = 12f; lShRoll = -10f; lElbow = 24f
                    rShPitch = 62f; rShRoll = 10f; rElbow = 26f
                }
            }
        }

        val target = HumanoidPose(
            rootPosX = worldX + weightShift,
            rootPosY = 0f,
            rootPosZ = worldZ,
            rootYawDeg = yawDeg,
            pelvisHeight = targetPelvisY,
            spineLeanDeg = spineLean,
            chestTwistDeg = sin(simTimeSec * 1.4f) * if (animationState == AnimationState.WALKING) 6f else 2f,
            breathingExpand = breath,
            neckPitchDeg = headPitch * 0.35f,
            headPitchDeg = headPitch,
            headYawDeg = headYaw,
            headRollDeg = headRoll,
            eyeYawDeg = eyeYaw,
            eyePitchDeg = eyePitch,
            blinkClosed = blink,
            smileWeight = expression.smileWeight,
            browLiftWeight = expression.browLiftWeight,
            browFurrowWeight = expression.browFurrowWeight,
            jawOpenWeight = lipSync.jawOpen,
            lipRoundWeight = lipSync.lipRound,
            lipWidthWeight = lipSync.lipWidth,
            leftShoulderPitchDeg = lShPitch,
            leftShoulderRollDeg = lShRoll,
            leftElbowBendDeg = lElbow,
            leftWristAngleDeg = speakWave * 0.5f,
            leftFingerSpread = if (gesture == HandGesture.OPEN_PALM) 0.55f else 0.2f,
            rightShoulderPitchDeg = rShPitch,
            rightShoulderRollDeg = rShRoll,
            rightElbowBendDeg = rElbow,
            rightWristAngleDeg = -speakWave * 0.5f,
            rightFingerSpread = if (gesture == HandGesture.OPEN_PALM || gesture == HandGesture.WAVE_GREET) 0.6f else 0.2f,
            rightFingerExtendCount = rFingers,
            leftHipPitchDeg = lHip,
            leftKneeBendDeg = lKnee,
            rightHipPitchDeg = rHip,
            rightKneeBendDeg = rKnee,
            hairSwayDeg = sin(simTimeSec * 2.2f) * (if (animationState == AnimationState.WALKING) 10f else 2.5f) - headRoll * 0.35f,
            heldObjectActive = hasHeldObject,
        )

        val alpha = (dt * 11f).coerceIn(0.12f, 0.55f)
        currentPose = lerpPose(currentPose, target, alpha)
        return currentPose
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    private fun lerpPose(a: HumanoidPose, b: HumanoidPose, t: Float) = HumanoidPose(
        rootPosX = b.rootPosX,
        rootPosY = b.rootPosY,
        rootPosZ = b.rootPosZ,
        rootYawDeg = lerp(a.rootYawDeg, b.rootYawDeg, t),
        pelvisHeight = lerp(a.pelvisHeight, b.pelvisHeight, t),
        spineLeanDeg = lerp(a.spineLeanDeg, b.spineLeanDeg, t),
        chestTwistDeg = lerp(a.chestTwistDeg, b.chestTwistDeg, t),
        breathingExpand = b.breathingExpand,
        neckPitchDeg = lerp(a.neckPitchDeg, b.neckPitchDeg, t),
        headPitchDeg = lerp(a.headPitchDeg, b.headPitchDeg, t),
        headYawDeg = lerp(a.headYawDeg, b.headYawDeg, t),
        headRollDeg = lerp(a.headRollDeg, b.headRollDeg, t),
        eyeYawDeg = lerp(a.eyeYawDeg, b.eyeYawDeg, t),
        eyePitchDeg = lerp(a.eyePitchDeg, b.eyePitchDeg, t),
        blinkClosed = b.blinkClosed,
        smileWeight = lerp(a.smileWeight, b.smileWeight, t),
        browLiftWeight = lerp(a.browLiftWeight, b.browLiftWeight, t),
        browFurrowWeight = lerp(a.browFurrowWeight, b.browFurrowWeight, t),
        jawOpenWeight = b.jawOpenWeight,
        lipRoundWeight = b.lipRoundWeight,
        lipWidthWeight = b.lipWidthWeight,
        leftShoulderPitchDeg = lerp(a.leftShoulderPitchDeg, b.leftShoulderPitchDeg, t),
        leftShoulderRollDeg = lerp(a.leftShoulderRollDeg, b.leftShoulderRollDeg, t),
        leftElbowBendDeg = lerp(a.leftElbowBendDeg, b.leftElbowBendDeg, t),
        leftWristAngleDeg = lerp(a.leftWristAngleDeg, b.leftWristAngleDeg, t),
        leftFingerSpread = lerp(a.leftFingerSpread, b.leftFingerSpread, t),
        rightShoulderPitchDeg = lerp(a.rightShoulderPitchDeg, b.rightShoulderPitchDeg, t),
        rightShoulderRollDeg = lerp(a.rightShoulderRollDeg, b.rightShoulderRollDeg, t),
        rightElbowBendDeg = lerp(a.rightElbowBendDeg, b.rightElbowBendDeg, t),
        rightWristAngleDeg = lerp(a.rightWristAngleDeg, b.rightWristAngleDeg, t),
        rightFingerSpread = lerp(a.rightFingerSpread, b.rightFingerSpread, t),
        rightFingerExtendCount = b.rightFingerExtendCount,
        leftHipPitchDeg = lerp(a.leftHipPitchDeg, b.leftHipPitchDeg, t),
        leftKneeBendDeg = lerp(a.leftKneeBendDeg, b.leftKneeBendDeg, t),
        rightHipPitchDeg = lerp(a.rightHipPitchDeg, b.rightHipPitchDeg, t),
        rightKneeBendDeg = lerp(a.rightKneeBendDeg, b.rightKneeBendDeg, t),
        hairSwayDeg = lerp(a.hairSwayDeg, b.hairSwayDeg, t),
        heldObjectActive = b.heldObjectActive,
    )
}
