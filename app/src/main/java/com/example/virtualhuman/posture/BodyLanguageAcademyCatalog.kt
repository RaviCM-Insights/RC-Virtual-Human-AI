package com.example.virtualhuman.posture

import com.example.virtualhuman.model.BehaviorIntent
import com.example.virtualhuman.model.BodyPosture
import com.example.virtualhuman.model.HandGesture
import com.example.virtualhuman.model.SimulatedEmotion

data class BodyLanguageStepLesson(
    val stepIndex: Int,
    val title: String,
    val stageName: String,
    val instruction: String,
    val spokenDemoLine: String,
    val posture: BodyPosture,
    val gesture: HandGesture,
    val emotion: SimulatedEmotion,
    val intent: BehaviorIntent,
)

object BodyLanguageAcademyCatalog {
    val steps: List<BodyLanguageStepLesson> = listOf(
        BodyLanguageStepLesson(
            stepIndex = 1,
            title = "1. Clear Explanation",
            stageName = "Concept",
            instruction = "Open, balanced posture signals readiness and keeps listeners focused on your message.",
            spokenDemoLine = "Notice how keeping shoulders relaxed and open makes your message easier to trust.",
            posture = BodyPosture.UPRIGHT_POISED,
            gesture = HandGesture.OPEN_PALM,
            emotion = SimulatedEmotion.CALM,
            intent = BehaviorIntent.EXPLAINING,
        ),
        BodyLanguageStepLesson(
            stepIndex = 2,
            title = "2. Positive Demonstration",
            stageName = "Good Example",
            instruction = "Upright spine, relaxed shoulders, steady eye level, and natural chest-height open palms.",
            spokenDemoLine = "Hello everyone, today I will outline three concise steps to improve clarity.",
            posture = BodyPosture.PRESENTER_STANCE,
            gesture = HandGesture.COUNT_THREE,
            emotion = SimulatedEmotion.CONFIDENT,
            intent = BehaviorIntent.PRESENTATION,
        ),
        BodyLanguageStepLesson(
            stepIndex = 3,
            title = "3. Unhelpful Habit Demo",
            stageName = "Bad Example",
            instruction = "Watch how rounded shoulders, tucked arms, and downward gaze reduce vocal projection.",
            spokenDemoLine = "Um, I guess maybe we could look at the first point if you want.",
            posture = BodyPosture.SLUMPED_BAD_DEMO,
            gesture = HandGesture.FOLDED_LISTEN,
            emotion = SimulatedEmotion.CONCERNED,
            intent = BehaviorIntent.EXPLAINING,
        ),
        BodyLanguageStepLesson(
            stepIndex = 4,
            title = "4. Improved Correction",
            stageName = "Improved Demo",
            instruction = "Reset feet shoulder-width apart, lift crown gently, and frame ideas with open palms.",
            spokenDemoLine = "Let us examine the first milestone with clear evidence and calm pacing.",
            posture = BodyPosture.UPRIGHT_POISED,
            gesture = HandGesture.EMPHASIS_BOTH,
            emotion = SimulatedEmotion.ENCOURAGING,
            intent = BehaviorIntent.COUNTING_POINTS,
        ),
        BodyLanguageStepLesson(
            stepIndex = 5,
            title = "5. Guided User Practice",
            stageName = "Practice",
            instruction = "Use Camera Posture Coach (or Accessible Self-Check below) while speaking your intro aloud.",
            spokenDemoLine = "Your turn: keep your shoulders level and frame two key points clearly.",
            posture = BodyPosture.LEAN_FORWARD_ATTENTIVE,
            gesture = HandGesture.FOLDED_LISTEN,
            emotion = SimulatedEmotion.CURIOUS,
            intent = BehaviorIntent.LISTENING,
        ),
        BodyLanguageStepLesson(
            stepIndex = 6,
            title = "6. Observable Feedback",
            stageName = "Feedback",
            instruction = "Review measurable shoulder level, head alignment, and visible gesture framing—no assumptions.",
            spokenDemoLine = "Your shoulder alignment and open hand framing improved clarity right away.",
            posture = BodyPosture.UPRIGHT_POISED,
            gesture = HandGesture.OPEN_PALM,
            emotion = SimulatedEmotion.ENCOURAGING,
            intent = BehaviorIntent.ENCOURAGEMENT,
        ),
        BodyLanguageStepLesson(
            stepIndex = 7,
            title = "7. Refinement Retry",
            stageName = "Retry",
            instruction = "Repeat your 15-second intro slower, pausing 0.5 seconds between your two main ideas.",
            spokenDemoLine = "Try one more round with a crisp pause after your opening statement.",
            posture = BodyPosture.PRESENTER_STANCE,
            gesture = HandGesture.COUNT_TWO,
            emotion = SimulatedEmotion.FOCUSED,
            intent = BehaviorIntent.EXPLAINING,
        ),
        BodyLanguageStepLesson(
            stepIndex = 8,
            title = "8. Final Assessment",
            stageName = "Assessment",
            instruction = "Save your Body Language Lab score card and progress summary to your Academy profile.",
            spokenDemoLine = "Great discipline! Let us record your body language assessment to your progress log.",
            posture = BodyPosture.UPRIGHT_POISED,
            gesture = HandGesture.WAVE_GREET,
            emotion = SimulatedEmotion.HAPPY,
            intent = BehaviorIntent.ENDING_CONVERSATION,
        ),
    )
}
