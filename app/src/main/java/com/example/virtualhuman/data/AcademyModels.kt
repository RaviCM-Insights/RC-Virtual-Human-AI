package com.example.virtualhuman.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class AcademyUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Learner",
    val selectedCharacterId: String = "ananya",
    val selectedRoomId: String = "study_room",
    val languageCode: String = "en-US",
    val graphicsQuality: String = "HIGH",
    val outfitMode: String = "PROFESSIONAL",
    val hairstyleId: String = "layered_bob",
    val hairColorHex: String = "#1E1B18",
    val eyeColorHex: String = "#3B281E",
    val voiceStyle: String = "warm_mentor",
    val speakingSpeed: Double = 1.0,
    val gestureIntensity: Double = 1.0,
    val expressionIntensity: Double = 0.9,
    val routineSimulationEnabled: Boolean = true,
    val slowMotionEnabled: Boolean = false,
    val fixedCameraEnabled: Boolean = false,
    val cameraPreset: String = "MEDIUM_SHOT",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CharacterMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val characterId: String = "",
    val summary: String = "",
    val recentTopics: List<String> = emptyList(),
    val preferredLanguage: String = "en-US",
    val interactionCount: Long = 0L,
    val lastRoomId: String = "study_room",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LearningSessionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val characterId: String = "ananya",
    val mode: String = "CONVERSATION",
    val environmentId: String = "study_room",
    val languageCode: String = "en-US",
    val title: String = "Communication Practice",
    val overallScore: Int = 80,
    val clarityScore: Int = 80,
    val postureScore: Int = 80,
    val eyeOrientationScore: Int = 80,
    val gestureScore: Int = 80,
    val feedbackSummary: String = "",
    val turnsCount: Int = 1,
    val cameraPracticeUsed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
