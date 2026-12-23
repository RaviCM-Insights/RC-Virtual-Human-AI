package com.example.virtualhuman.posture

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlin.math.abs
import kotlin.math.hypot

data class ObservablePostureMetrics(
    val poseDetected: Boolean = false,
    val shoulderAlignmentScore: Int = 0,
    val headFramingScore: Int = 0,
    val torsoOpennessScore: Int = 0,
    val gestureVisibilityScore: Int = 0,
    val overallScore: Int = 0,
    val coachingCue: String = "Step into frame with shoulders level and hands visible.",
)

class PostureCoachAnalyzer(
    private val onMetricsUpdated: (ObservablePostureMetrics) -> Unit,
) : ImageAnalysis.Analyzer {

    private val options = PoseDetectorOptions.Builder()
        .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
        .build()
    private val detector = PoseDetection.getClient(options)

    private var lastAnalyzedMs = 0L

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastAnalyzedMs < 180L) {
            imageProxy.close()
            return
        }
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }
        lastAnalyzedMs = now
        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        detector.process(inputImage)
            .addOnSuccessListener { pose ->
                onMetricsUpdated(evaluateObservableMetrics(pose))
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    fun evaluateObservableMetrics(pose: Pose): ObservablePostureMetrics {
        val leftShoulder = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
        val rightShoulder = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
        val nose = pose.getPoseLandmark(PoseLandmark.NOSE)
        val leftWrist = pose.getPoseLandmark(PoseLandmark.LEFT_WRIST)
        val rightWrist = pose.getPoseLandmark(PoseLandmark.RIGHT_WRIST)

        if (leftShoulder == null || rightShoulder == null || nose == null) {
            return ObservablePostureMetrics(
                poseDetected = false,
                coachingCue = "Position upper torso and shoulders clearly in the camera frame.",
            )
        }

        val shoulderWidth = hypot(
            (rightShoulder.position.x - leftShoulder.position.x).toDouble(),
            (rightShoulder.position.y - leftShoulder.position.y).toDouble()
        ).toFloat().coerceAtLeast(1f)

        val shoulderSlopeRatio = abs(leftShoulder.position.y - rightShoulder.position.y) / shoulderWidth
        val shoulderScore = (100f - (shoulderSlopeRatio * 180f)).toInt().coerceIn(45, 100)

        val shoulderMidX = (leftShoulder.position.x + rightShoulder.position.x) * 0.5f
        val shoulderMidY = (leftShoulder.position.y + rightShoulder.position.y) * 0.5f
        val headOffsetRatio = abs(nose.position.x - shoulderMidX) / shoulderWidth
        val neckDropRatio = (shoulderMidY - nose.position.y) / shoulderWidth
        val headScore = (92f - (headOffsetRatio * 85f) + if (neckDropRatio > 0.42f) 8f else -10f)
            .toInt().coerceIn(45, 100)

        val torsoScore = if (shoulderWidth > 40f) {
            ((shoulderScore * 0.6f) + (headScore * 0.4f)).toInt().coerceIn(50, 100)
        } else 68

        val wristsVisible = listOfNotNull(leftWrist, rightWrist).count { it.inFrameLikelihood > 0.45f }
        val gestureScore = when (wristsVisible) {
            2 -> 94
            1 -> 80
            else -> 62
        }

        val overall = ((shoulderScore + headScore + torsoScore + gestureScore) / 4f).toInt().coerceIn(0, 100)
        val cue = when {
            shoulderScore < 75 -> "Level both shoulders evenly to project calm balance."
            headScore < 75 -> "Center your head cleanly over your shoulders and look near the lens."
            wristsVisible == 0 -> "Bring hands slightly higher so natural open-palm gestures stay visible."
            else -> "Strong observable posture: balanced shoulders, centered eye line, open presence."
        }

        return ObservablePostureMetrics(
            poseDetected = true,
            shoulderAlignmentScore = shoulderScore,
            headFramingScore = headScore,
            torsoOpennessScore = torsoScore,
            gestureVisibilityScore = gestureScore,
            overallScore = overall,
            coachingCue = cue,
        )
    }

    fun close() {
        detector.close()
    }
}
