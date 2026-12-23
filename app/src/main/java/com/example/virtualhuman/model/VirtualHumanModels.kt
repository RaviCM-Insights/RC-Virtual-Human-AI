package com.example.virtualhuman.model

import androidx.annotation.DrawableRes
import com.example.R

enum class SimulatedEmotion(val label: String, val professionalCap: Float) {
    NEUTRAL("Neutral", 0.70f),
    HAPPY("Happy", 0.78f),
    EXCITED("Excited", 0.65f),
    CALM("Calm", 0.85f),
    CARING("Caring", 0.80f),
    CONCERNED("Concerned", 0.72f),
    CURIOUS("Curious", 0.80f),
    THINKING("Thinking", 0.78f),
    SURPRISED("Surprised", 0.60f),
    CONFUSED("Confused", 0.58f),
    SERIOUS("Serious", 0.82f),
    DISAPPOINTED("Disappointed", 0.55f),
    CONFIDENT("Confident", 0.88f),
    ENCOURAGING("Encouraging", 0.86f),
    FOCUSED("Focused", 0.88f),
    ASSERTIVE("Assertive", 0.76f),
}

enum class AnimationState(val label: String) {
    IDLE_STANDING("Idle Standing"),
    IDLE_SITTING("Idle Sitting"),
    WALKING("Walking"),
    TURNING("Turning"),
    GREETING("Greeting"),
    LISTENING("Listening"),
    THINKING("Thinking"),
    EXPLAINING("Explaining"),
    SPEAKING("Speaking"),
    INTERVIEW_POSTURE("Interview Posture"),
    PRESENTATION_POSTURE("Presentation Posture"),
    DAILY_ACTIVITY("Daily Activity"),
    REACHING("Reaching"),
    HOLDING_OBJECT("Holding Object"),
    BAD_POSTURE_DEMO("Demo: Slumped Posture"),
    RECOVERING("Recovering Position"),
}

enum class BehaviorIntent(val label: String) {
    GREETING("Greeting"),
    LISTENING("Listening"),
    THINKING("Thinking"),
    EXPLAINING("Explaining"),
    INTERVIEW("Professional Interview"),
    PRESENTATION("Presentation"),
    ENCOURAGEMENT("Encouragement"),
    COUNTING_POINTS("Counting Points"),
    OPEN_PALM("Open-Palm Emphasis"),
    POINTING("Pointing at Prop"),
    DAILY_ROUTINE("Daily Activity"),
    ASKING_QUESTION("Asking Question"),
    POLITE_DISAGREEMENT("Polite Disagreement"),
    ENDING_CONVERSATION("Closing Summary"),
}

enum class HandGesture(val label: String) {
    RELAXED("Relaxed"),
    WAVE_GREET("Greeting Wave"),
    OPEN_PALM("Open Palm"),
    COUNT_ONE("Count 1 Finger"),
    COUNT_TWO("Count 2 Fingers"),
    COUNT_THREE("Count 3 Fingers"),
    POINT_BOARD("Point to Board"),
    POINT_LAPTOP("Point to Laptop"),
    FOLDED_LISTEN("Attentive Clasp"),
    THOUGHTFUL_CHIN("Thoughtful Chin"),
    EMPHASIS_BOTH("Balanced Both-Hands"),
    REACH_FORWARD("Reach for Object"),
}

enum class EyeMovementMode(val label: String) {
    USER_FOCUS("Natural Eye Contact"),
    NATURAL_GLANCE("Natural Room Glance"),
    UPWARD_THINK("Thoughtful Glancing"),
    PRESENTATION_SCAN("Audience Scan"),
    DOWNWARD_NOTES("Check Notes"),
    OBJECT_FOCUS("Object Focus"),
}

enum class BodyPosture(val label: String) {
    UPRIGHT_POISED("Upright Poised"),
    RELAXED_OPEN("Relaxed Open"),
    LEAN_FORWARD_ATTENTIVE("Attentive Lean"),
    SEATED_INTERVIEW("Seated Interview"),
    PRESENTER_STANCE("Presenter Stance"),
    SLUMPED_BAD_DEMO("Demo: Closed/Slumped"),
}

enum class OutfitMode(val label: String) {
    PROFESSIONAL("Professional"),
    CASUAL("Casual"),
}

enum class GraphicsQuality(val label: String, val targetFps: Int, val lightingDetail: Int) {
    ULTRA_LOW("Ultra Low (Portrait)", 15, 0),
    LOW("Low (3D Simple)", 24, 1),
    MEDIUM("Medium (3D Balanced)", 36, 2),
    HIGH("High (3D Detailed)", 60, 3),
    ULTRA("Ultra (3D Studio)", 60, 4),
}

enum class CameraPreset(val label: String, val distance: Float, val height: Float, val yawDeg: Float) {
    CLOSE_UP("Close-up", 1.35f, 1.48f, 0f),
    MEDIUM_SHOT("Medium Shot", 2.15f, 1.32f, 8f),
    FULL_BODY("Full Body", 3.35f, 1.05f, 12f),
    ROOM_OVERVIEW("Room Overview", 5.20f, 2.35f, 34f),
    DESK_VIEW("Desk View", 2.45f, 1.42f, -26f),
    INTERVIEW_VIEW("Interview View", 2.10f, 1.24f, 14f),
    PRESENTATION_VIEW("Stage View", 3.40f, 1.38f, -18f),
    WHITEBOARD_VIEW("Board View", 3.10f, 1.45f, 24f),
    HOME_TOUR_VIEW("Home Tour", 4.65f, 2.05f, -32f),
}

enum class HairstyleOption(val id: String, val label: String) {
    LAYERED_BOB("layered_bob", "Layered Bob"),
    LOW_CHIGNON("low_chignon", "Executive Bun"),
    SHOULDER_WAVES("shoulder_waves", "Soft Waves"),
    HIGH_PONYTAIL("high_ponytail", "Active Ponytail"),
}

enum class AcademyLanguage(val code: String, val displayName: String, val nativeLabel: String) {
    ENGLISH("en-US", "English", "English"),
    MARATHI("mr-IN", "Marathi", "मराठी"),
    HINDI("hi-IN", "Hindi", "हिन्दी"),
    ;

    companion object {
        fun fromCode(code: String): AcademyLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

enum class LearningMode(val id: String, val label: String, val isProfessionalContext: Boolean) {
    FREE_CONVERSATION("CONVERSATION", "Natural Conversation", false),
    INTERVIEW_PREP("INTERVIEW", "Executive Interview", true),
    PRESENTATION_COACH("PRESENTATION", "Keynote Presentation", true),
    BODY_LANGUAGE_ACADEMY("BODY_LANGUAGE", "Body Language Lab", true),
    DAILY_LIFE_ENGLISH("DAILY_ROUTINE", "Daily Home Practice", false),
    CUSTOMER_CARE("CUSTOMER_SERVICE", "Client Empathy", true),
}

data class EmotionalInstruction(
    val expressionType: SimulatedEmotion,
    val expressionIntensity: Float,
    val facialAnimation: String,
    val voiceTone: String,
    val eyeMovement: EyeMovementMode,
    val bodyPosture: BodyPosture,
    val handGesture: HandGesture,
    val durationMs: Long,
    val transitionTimeMs: Long,
)

data class CharacterPalette(
    val skinToneHex: String,
    val proSuitHex: String,
    val proBlouseHex: String,
    val casualTopHex: String,
    val casualBottomHex: String,
    val accentHex: String,
)

data class VirtualHumanCharacter(
    val id: String,
    val name: String,
    val roleTitle: String,
    val specialty: String,
    val personalitySummary: String,
    val disclaimer: String,
    val defaultHairstyle: HairstyleOption,
    val defaultHairColorHex: String,
    val defaultEyeColorHex: String,
    val defaultVoiceStyle: String,
    val basePitch: Float,
    val baseRate: Float,
    val palette: CharacterPalette,
    @DrawableRes val portraitResId: Int,
)

data class CharacterCustomization(
    val hairstyle: HairstyleOption = HairstyleOption.LAYERED_BOB,
    val hairColorHex: String = "#1E1B18",
    val eyeColorHex: String = "#3B281E",
    val outfitMode: OutfitMode = OutfitMode.PROFESSIONAL,
    val voiceStyle: String = "warm_mentor",
    val speakingSpeed: Float = 1.0f,
    val speakingPitch: Float = 1.0f,
    val speakingVolume: Float = 1.0f,
    val pauseDurationMs: Long = 220L,
    val gestureIntensity: Float = 1.0f,
    val expressionIntensity: Float = 0.9f,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
)

data class ControlCenterTelemetry(
    val characterName: String = "Ananya",
    val activeEmotion: String = "Neutral",
    val activeBehavior: String = "Greeting",
    val animationState: String = "Idle Standing",
    val currentRoom: String = "Study Room",
    val navTarget: String = "Study Desk",
    val gestureState: String = "Relaxed",
    val ttsStatus: String = "Ready",
    val lipSyncMode: String = "Audio-Word Sync",
    val audioLipDelayMs: Long = 0L,
    val aiConnectionStatus: String = "Firebase AI Ready",
    val speechRecognitionStatus: String = "Idle",
    val fpsEstimate: Int = 60,
    val memoryUsageMb: Int = 64,
    val responseLatencyMs: Long = 0L,
)

object VirtualHumanCatalog {
    const val EDUCATIONAL_SIMULATION_NOTICE =
        "Simulated AI educational mentor — does not possess human consciousness, personal feelings, or private agency."

    val characters: List<VirtualHumanCharacter> = listOf(
        VirtualHumanCharacter(
            id = "ananya",
            name = "Ananya",
            roleTitle = "Executive Communication Coach",
            specialty = "Structured speaking, active listening & cross-cultural clarity",
            personalitySummary = "Warm, poised, and structured mentor focused on clear vocal pacing and calm posture.",
            disclaimer = EDUCATIONAL_SIMULATION_NOTICE,
            defaultHairstyle = HairstyleOption.SHOULDER_WAVES,
            defaultHairColorHex = "#231915",
            defaultEyeColorHex = "#3E2723",
            defaultVoiceStyle = "warm_mentor",
            basePitch = 1.02f,
            baseRate = 0.96f,
            palette = CharacterPalette(
                skinToneHex = "#C68B64",
                proSuitHex = "#2D3A8C",
                proBlouseHex = "#F5EFE6",
                casualTopHex = "#0F766E",
                casualBottomHex = "#1E293B",
                accentHex = "#F59E0B",
            ),
            portraitResId = R.drawable.img_mentor_ananya_1797321544218,
        ),
        VirtualHumanCharacter(
            id = "sarah",
            name = "Sarah",
            roleTitle = "Keynote & Stage Presence Coach",
            specialty = "Public speaking, stage sweeps, audience engagement & body language",
            personalitySummary = "Energetic, encouraging presentation specialist emphasizing open-palm gestures and vocal projection.",
            disclaimer = EDUCATIONAL_SIMULATION_NOTICE,
            defaultHairstyle = HairstyleOption.LAYERED_BOB,
            defaultHairColorHex = "#5A3E2B",
            defaultEyeColorHex = "#4E6E58",
            defaultVoiceStyle = "articulate_presenter",
            basePitch = 1.06f,
            baseRate = 1.00f,
            palette = CharacterPalette(
                skinToneHex = "#E4B89B",
                proSuitHex = "#0F766E",
                proBlouseHex = "#F8FAFC",
                casualTopHex = "#B45309",
                casualBottomHex = "#273449",
                accentHex = "#2DD4BF",
            ),
            portraitResId = R.drawable.img_mentor_sarah_1797321545115,
        ),
        VirtualHumanCharacter(
            id = "kavya",
            name = "Kavya",
            roleTitle = "Technical Interview & Leadership Advisor",
            specialty = "STAR interview drills, analytical briefing & calm assertiveness",
            personalitySummary = "Focused, analytical mentor trained on executive interviews and data-backed storytelling.",
            disclaimer = EDUCATIONAL_SIMULATION_NOTICE,
            defaultHairstyle = HairstyleOption.LOW_CHIGNON,
            defaultHairColorHex = "#1B1717",
            defaultEyeColorHex = "#2F2420",
            defaultVoiceStyle = "composed_executive",
            basePitch = 0.96f,
            baseRate = 0.95f,
            palette = CharacterPalette(
                skinToneHex = "#D7A484",
                proSuitHex = "#4C3B4D",
                proBlouseHex = "#1E293B",
                casualTopHex = "#3730A3",
                casualBottomHex = "#1E293B",
                accentHex = "#A5B4FC",
            ),
            portraitResId = R.drawable.img_mentor_kavya_1797321545146,
        ),
    )

    fun findById(id: String?): VirtualHumanCharacter =
        characters.firstOrNull { it.id == id } ?: characters.first()

    val hairColors: List<Pair<String, String>> = listOf(
        "Espresso" to "#1E1B18",
        "Chestnut" to "#5A3E2B",
        "Auburn" to "#7C3221",
        "Warm Honey" to "#B5844E",
        "Silver Slate" to "#7E8794",
    )

    val eyeColors: List<Pair<String, String>> = listOf(
        "Dark Amber" to "#3B281E",
        "Hazel" to "#6D5A38",
        "Emerald" to "#3C6E58",
        "Sapphire" to "#335C81",
    )

    val voiceStyles: List<Pair<String, String>> = listOf(
        "warm_mentor" to "Warm Mentor",
        "articulate_presenter" to "Articulate Presenter",
        "composed_executive" to "Composed Executive",
    )
}
