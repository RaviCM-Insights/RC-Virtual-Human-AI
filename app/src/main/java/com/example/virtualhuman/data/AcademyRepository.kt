package com.example.virtualhuman.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AcademyRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProfile(): Flow<AcademyUserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/profile/settings"
        emitAll(
            db.collection("users").document(uid)
                .collection("profile").document("settings")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        AcademyUserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCharacterMemories(): Flow<List<CharacterMemory>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/characterMemories"
        emitAll(
            db.collection("users").document(uid)
                .collection("characterMemories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CharacterMemory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSessions(): Flow<List<LearningSessionRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sessions"
        emitAll(
            db.collection("users").document(uid)
                .collection("sessions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LearningSessionRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveOrUpdateProfile(profile: AcademyUserProfile): Result<Unit> {
        var docPath = "users/unauthenticated/profile/settings"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("profile").document("settings")
            docPath = docRef.path
            val safeName = profile.displayName.trim().ifBlank { "Learner" }.take(80)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "selectedCharacterId" to profile.selectedCharacterId.take(40),
                    "selectedRoomId" to profile.selectedRoomId.take(60),
                    "languageCode" to profile.languageCode,
                    "graphicsQuality" to profile.graphicsQuality,
                    "outfitMode" to profile.outfitMode,
                    "hairstyleId" to profile.hairstyleId.take(40),
                    "hairColorHex" to profile.hairColorHex.take(16),
                    "eyeColorHex" to profile.eyeColorHex.take(16),
                    "voiceStyle" to profile.voiceStyle.take(40),
                    "speakingSpeed" to profile.speakingSpeed.coerceIn(0.6, 1.6),
                    "gestureIntensity" to profile.gestureIntensity.coerceIn(0.2, 1.6),
                    "expressionIntensity" to profile.expressionIntensity.coerceIn(0.2, 1.5),
                    "routineSimulationEnabled" to profile.routineSimulationEnabled,
                    "slowMotionEnabled" to profile.slowMotionEnabled,
                    "fixedCameraEnabled" to profile.fixedCameraEnabled,
                    "cameraPreset" to profile.cameraPreset.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "displayName" to safeName,
                    "selectedCharacterId" to profile.selectedCharacterId.take(40),
                    "selectedRoomId" to profile.selectedRoomId.take(60),
                    "languageCode" to profile.languageCode,
                    "graphicsQuality" to profile.graphicsQuality,
                    "outfitMode" to profile.outfitMode,
                    "hairstyleId" to profile.hairstyleId.take(40),
                    "hairColorHex" to profile.hairColorHex.take(16),
                    "eyeColorHex" to profile.eyeColorHex.take(16),
                    "voiceStyle" to profile.voiceStyle.take(40),
                    "speakingSpeed" to profile.speakingSpeed.coerceIn(0.6, 1.6),
                    "gestureIntensity" to profile.gestureIntensity.coerceIn(0.2, 1.6),
                    "expressionIntensity" to profile.expressionIntensity.coerceIn(0.2, 1.5),
                    "routineSimulationEnabled" to profile.routineSimulationEnabled,
                    "slowMotionEnabled" to profile.slowMotionEnabled,
                    "fixedCameraEnabled" to profile.fixedCameraEnabled,
                    "cameraPreset" to profile.cameraPreset.take(40),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertCharacterMemory(
        characterId: String,
        topic: String,
        summaryUpdate: String,
        preferredLanguage: String,
        lastRoomId: String,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/characterMemories/$characterId"
        return try {
            val uid = requireUserId()
            require(characterId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "Invalid characterId"
            }
            val docRef = db.collection("users").document(uid)
                .collection("characterMemories").document(characterId)
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            val cleanTopic = topic.trim().take(80)
            val cleanSummary = summaryUpdate.trim().take(1200)
            if (!existingSnap.exists()) {
                val topics = if (cleanTopic.isNotBlank()) listOf(cleanTopic) else emptyList()
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "characterId" to characterId,
                        "summary" to cleanSummary,
                        "recentTopics" to topics,
                        "preferredLanguage" to preferredLanguage,
                        "interactionCount" to 1L,
                        "lastRoomId" to lastRoomId.take(60),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val existingModel = existingSnap.toObject(
                    CharacterMemory::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val mergedTopics = buildList {
                    if (cleanTopic.isNotBlank()) add(cleanTopic)
                    existingModel?.recentTopics.orEmpty()
                        .filter { it != cleanTopic && it.isNotBlank() }
                        .forEach { add(it) }
                }.take(10)
                docRef.update(
                    mapOf(
                        "summary" to cleanSummary,
                        "recentTopics" to mergedTopics,
                        "preferredLanguage" to preferredLanguage,
                        "interactionCount" to FieldValue.increment(1L),
                        "lastRoomId" to lastRoomId.take(60),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resetCharacterMemory(characterId: String): Result<Unit> {
        var docPath = "users/unauthenticated/characterMemories/$characterId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("characterMemories").document(characterId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSessionRecord(record: LearningSessionRecord): Result<Unit> {
        var docPath = "users/unauthenticated/sessions"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("sessions").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "characterId" to record.characterId.take(40),
                    "mode" to record.mode.take(60),
                    "environmentId" to record.environmentId.take(60),
                    "languageCode" to record.languageCode,
                    "title" to record.title.trim().ifBlank { "Practice Session" }.take(120),
                    "overallScore" to record.overallScore.coerceIn(0, 100),
                    "clarityScore" to record.clarityScore.coerceIn(0, 100),
                    "postureScore" to record.postureScore.coerceIn(0, 100),
                    "eyeOrientationScore" to record.eyeOrientationScore.coerceIn(0, 100),
                    "gestureScore" to record.gestureScore.coerceIn(0, 100),
                    "feedbackSummary" to record.feedbackSummary.take(1200),
                    "turnsCount" to record.turnsCount.coerceIn(0, 5000),
                    "cameraPracticeUsed" to record.cameraPracticeUsed,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
