package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.virtualhuman.ai.ChatHistoryTurn
import com.example.virtualhuman.ai.GeminiVirtualHumanService
import com.example.virtualhuman.data.AcademyRepository
import com.example.virtualhuman.data.AcademyUserProfile
import com.example.virtualhuman.data.CharacterMemory
import com.example.virtualhuman.data.LearningSessionRecord
import com.example.virtualhuman.engine.AnimationStateMachine
import com.example.virtualhuman.engine.BlendedExpressionState
import com.example.virtualhuman.engine.CharacterBehaviorEngine
import com.example.virtualhuman.engine.EmotionExpressionEngine
import com.example.virtualhuman.engine.HumanoidPose
import com.example.virtualhuman.engine.LipSyncEngine
import com.example.virtualhuman.engine.SessionTimeline
import com.example.virtualhuman.engine.ProceduralPoseSolver
import com.example.virtualhuman.model.AcademyLanguage
import com.example.virtualhuman.model.AnimationState
import com.example.virtualhuman.model.BehaviorIntent
import com.example.virtualhuman.model.BodyPosture
import com.example.virtualhuman.model.CameraPreset
import com.example.virtualhuman.model.CharacterCustomization
import com.example.virtualhuman.model.ControlCenterTelemetry
import com.example.virtualhuman.model.GraphicsQuality
import com.example.virtualhuman.model.HairstyleOption
import com.example.virtualhuman.model.HandGesture
import com.example.virtualhuman.model.LearningMode
import com.example.virtualhuman.model.OutfitMode
import com.example.virtualhuman.model.SimulatedEmotion
import com.example.virtualhuman.model.VirtualHumanCatalog
import com.example.virtualhuman.model.VirtualHumanCharacter
import com.example.virtualhuman.posture.BodyLanguageAcademyCatalog
import com.example.virtualhuman.posture.BodyLanguageStepLesson
import com.example.virtualhuman.posture.ObservablePostureMetrics
import com.example.virtualhuman.voice.VoiceCallbacks
import com.example.virtualhuman.voice.VoiceController
import com.example.virtualhuman.world.DailyScheduleCatalog
import com.example.virtualhuman.world.DailyScheduleSlot
import com.example.virtualhuman.world.NavigationStatus
import com.example.virtualhuman.world.RoomObject
import com.example.virtualhuman.world.VirtualRoom
import com.example.virtualhuman.world.VirtualWorldCatalog
import com.example.virtualhuman.world.WorldNavigationEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TranscriptMessage(
    val id: Long,
    val isUser: Boolean,
    val senderName: String,
    val text: String,
    val coachingTip: String? = null,
    val emotionLabel: String? = null,
    val gestureLabel: String? = null,
    val modelTag: String? = null,
)

sealed interface FirestoreFeedState<out T> {
    data object Loading : FirestoreFeedState<Nothing>
    data class Success<T>(val data: T) : FirestoreFeedState<T>
    data class Error(val message: String) : FirestoreFeedState<Nothing>
}

class VirtualHumanViewModel(
    private val repository: AcademyRepository,
    appContext: Context,
    private val currentUserId: String,
    initialDisplayName: String,
) : ViewModel(), VoiceCallbacks {

    companion object {
        private const val TAG = "VirtualHumanVM"
    }

    // Core Virtual Human Subsystems
    private val animationStateMachine = AnimationStateMachine()
    private val emotionEngine = EmotionExpressionEngine()
    private val behaviorEngine = CharacterBehaviorEngine()
    private val lipSyncEngine = LipSyncEngine()
    private val sessionTimeline = SessionTimeline()
    private val poseSolver = ProceduralPoseSolver()
    private val worldNavEngine = WorldNavigationEngine(animationStateMachine)
    private val geminiService = GeminiVirtualHumanService()
    private val voiceController = VoiceController(appContext, this)

    // Firestore StateFlows with Two-Tier CancellationException Unwrapping
    val profileFeed: StateFlow<FirestoreFeedState<AcademyUserProfile?>> =
        repository.observeProfile()
            .map<AcademyUserProfile?, FirestoreFeedState<AcademyUserProfile?>> { FirestoreFeedState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(FirestoreFeedState.Error(root.message ?: "Failed to load Academy profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), FirestoreFeedState.Loading)

    val memoriesFeed: StateFlow<FirestoreFeedState<List<CharacterMemory>>> =
        repository.observeCharacterMemories()
            .map<List<CharacterMemory>, FirestoreFeedState<List<CharacterMemory>>> { FirestoreFeedState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(FirestoreFeedState.Error(root.message ?: "Failed to load character memories"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), FirestoreFeedState.Loading)

    val sessionsFeed: StateFlow<FirestoreFeedState<List<LearningSessionRecord>>> =
        repository.observeSessions()
            .map<List<LearningSessionRecord>, FirestoreFeedState<List<LearningSessionRecord>>> { FirestoreFeedState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(FirestoreFeedState.Error(root.message ?: "Failed to load practice sessions"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), FirestoreFeedState.Loading)

    // Active Runtime State
    private val _displayName = MutableStateFlow(initialDisplayName.ifBlank { "Learner" })
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    private val _selectedCharacter = MutableStateFlow(VirtualHumanCatalog.characters.first())
    val selectedCharacter: StateFlow<VirtualHumanCharacter> = _selectedCharacter.asStateFlow()

    private val _customization = MutableStateFlow(CharacterCustomization())
    val customization: StateFlow<CharacterCustomization> = _customization.asStateFlow()

    private val _selectedLanguage = MutableStateFlow(AcademyLanguage.ENGLISH)
    val selectedLanguage: StateFlow<AcademyLanguage> = _selectedLanguage.asStateFlow()

    private val _selectedMode = MutableStateFlow(LearningMode.FREE_CONVERSATION)
    val selectedMode: StateFlow<LearningMode> = _selectedMode.asStateFlow()

    private val _currentRoom = MutableStateFlow(worldNavEngine.currentRoom())
    val currentRoom: StateFlow<VirtualRoom> = _currentRoom.asStateFlow()

    private val _navigationStatus = MutableStateFlow(worldNavEngine.currentStatus())
    val navigationStatus: StateFlow<NavigationStatus> = _navigationStatus.asStateFlow()

    private val _cameraPreset = MutableStateFlow(CameraPreset.MEDIUM_SHOT)
    val cameraPreset: StateFlow<CameraPreset> = _cameraPreset.asStateFlow()

    private val _fixedCameraEnabled = MutableStateFlow(false)
    val fixedCameraEnabled: StateFlow<Boolean> = _fixedCameraEnabled.asStateFlow()

    private val _slowMotionEnabled = MutableStateFlow(false)
    val slowMotionEnabled: StateFlow<Boolean> = _slowMotionEnabled.asStateFlow()

    private val _routineEnabled = MutableStateFlow(true)
    val routineEnabled: StateFlow<Boolean> = _routineEnabled.asStateFlow()

    private val _activeScheduleSlot = MutableStateFlow(DailyScheduleCatalog.slots[2]) // 09:30 Guided Study
    val activeScheduleSlot: StateFlow<DailyScheduleSlot> = _activeScheduleSlot.asStateFlow()

    private val _poseState = MutableStateFlow(HumanoidPose())
    val poseState: StateFlow<HumanoidPose> = _poseState.asStateFlow()

    private val _expressionState = MutableStateFlow(emotionEngine.currentStateSnapshot())
    val expressionState: StateFlow<BlendedExpressionState> = _expressionState.asStateFlow()

    val timelineSnapshot = sessionTimeline.snapshot

    private val _transcript = MutableStateFlow(
        listOf(
            TranscriptMessage(
                id = 1L,
                isUser = false,
                senderName = "Ananya",
                text = "Welcome to RC Communication Skills AI Academy Pro! I am Ananya, your simulated AI communication mentor. Pick a practice mode, tap any object in the 3D room, or say hello to begin.",
                coachingTip = "Educational simulation — choose English, Marathi, or Hindi anytime.",
                emotionLabel = "Encouraging",
                gestureLabel = "Greeting Wave",
            )
        )
    )
    val transcript: StateFlow<List<TranscriptMessage>> = _transcript.asStateFlow()

    private val _isAiBusy = MutableStateFlow(false)
    val isAiBusy: StateFlow<Boolean> = _isAiBusy.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _isVoiceListening = MutableStateFlow(false)
    val isVoiceListening: StateFlow<Boolean> = _isVoiceListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _postureMetrics = MutableStateFlow(ObservablePostureMetrics())
    val postureMetrics: StateFlow<ObservablePostureMetrics> = _postureMetrics.asStateFlow()

    private val _bodyLanguageStepIndex = MutableStateFlow(1)
    val bodyLanguageStepIndex: StateFlow<Int> = _bodyLanguageStepIndex.asStateFlow()

    private val _telemetry = MutableStateFlow(ControlCenterTelemetry())
    val telemetry: StateFlow<ControlCenterTelemetry> = _telemetry.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var ttsStatus = "Ready"
    private var asrStatus = "Idle"
    private var aiStatus = "Firebase AI Ready"
    private var lastLatencyMs = 0L
    private var measuredFps = 60
    private var activeBehaviorLabel = "Greeting"
    private var activeUtteranceText = ""
    private var activeTurnId = 0L
    private var lastScoreEstimate = 84
    private var turnsInCurrentSession = 0
    private var profileAppliedFromCloud = false

    init {
        startSimulationLoop()
        syncProfileListener()
        performGreetingIntro()
    }

    private fun syncProfileListener() {
        viewModelScope.launch {
            profileFeed.collect { state ->
                if (state is FirestoreFeedState.Success && !profileAppliedFromCloud) {
                    val cloud = state.data
                    if (cloud != null) {
                        profileAppliedFromCloud = true
                        applyCloudProfile(cloud)
                    } else {
                        profileAppliedFromCloud = true
                        persistProfile()
                    }
                }
            }
        }
    }

    private fun applyCloudProfile(cloud: AcademyUserProfile) {
        val mentor = VirtualHumanCatalog.findById(cloud.selectedCharacterId)
        _selectedCharacter.value = mentor
        _displayName.value = cloud.displayName
        _selectedLanguage.value = AcademyLanguage.fromCode(cloud.languageCode)
        _customization.value = CharacterCustomization(
            hairstyle = HairstyleOption.entries.firstOrNull { it.id == cloud.hairstyleId } ?: mentor.defaultHairstyle,
            hairColorHex = cloud.hairColorHex.ifBlank { mentor.defaultHairColorHex },
            eyeColorHex = cloud.eyeColorHex.ifBlank { mentor.defaultEyeColorHex },
            outfitMode = OutfitMode.entries.firstOrNull { it.name == cloud.outfitMode } ?: OutfitMode.PROFESSIONAL,
            voiceStyle = cloud.voiceStyle.ifBlank { mentor.defaultVoiceStyle },
            speakingSpeed = cloud.speakingSpeed.toFloat().coerceIn(0.6f, 1.5f),
            gestureIntensity = cloud.gestureIntensity.toFloat().coerceIn(0.3f, 1.5f),
            expressionIntensity = cloud.expressionIntensity.toFloat().coerceIn(0.3f, 1.3f),
            graphicsQuality = GraphicsQuality.entries.firstOrNull { it.name == cloud.graphicsQuality } ?: GraphicsQuality.HIGH,
        )
        val room = worldNavEngine.enterRoom(cloud.selectedRoomId)
        _currentRoom.value = room
        _navigationStatus.value = worldNavEngine.currentStatus()
        _routineEnabled.value = cloud.routineSimulationEnabled
        _slowMotionEnabled.value = cloud.slowMotionEnabled
        _fixedCameraEnabled.value = cloud.fixedCameraEnabled
        _cameraPreset.value = CameraPreset.entries.firstOrNull { it.name == cloud.cameraPreset } ?: CameraPreset.MEDIUM_SHOT
    }

    private fun startSimulationLoop() {
        viewModelScope.launch {
            var lastTickMs = System.currentTimeMillis()
            while (isActive) {
                val now = System.currentTimeMillis()
                val deltaMs = (now - lastTickMs).coerceIn(10L, 60L)
                lastTickMs = now

                val arrivedObj = worldNavEngine.step(deltaMs)
                if (arrivedObj != null) {
                    _statusBanner.value = "${_selectedCharacter.value.name}: ${arrivedObj.interactionPrompt}"
                }

                val expr = emotionEngine.step(deltaMs)
                _expressionState.value = expr

                val lip = lipSyncEngine.step(now, deltaMs, _customization.value.speakingSpeed)
                val nav = worldNavEngine.currentStatus()
                _navigationStatus.value = nav

                val pose = poseSolver.solve(
                    deltaSec = deltaMs / 1000f,
                    worldX = nav.posX,
                    worldZ = nav.posZ,
                    yawDeg = nav.yawDeg,
                    animationState = animationStateMachine.currentState,
                    posture = animationStateMachine.activePosture,
                    gesture = animationStateMachine.activeGesture,
                    eyeMode = emotionEngine.defaultInstructionFor(expr.primaryEmotion, _selectedMode.value.isProfessionalContext).eyeMovement,
                    expression = expr,
                    lipSync = lip,
                    gestureIntensity = _customization.value.gestureIntensity,
                    slowMotion = _slowMotionEnabled.value,
                    hasHeldObject = animationStateMachine.heldObjectName != null,
                )
                _poseState.value = pose

                val runtime = Runtime.getRuntime()
                val usedMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)).toInt().coerceAtLeast(16)
                _telemetry.value = ControlCenterTelemetry(
                    characterName = _selectedCharacter.value.name,
                    activeEmotion = expr.subtleBlendSummary,
                    activeBehavior = activeBehaviorLabel,
                    animationState = animationStateMachine.currentState.label,
                    currentRoom = _currentRoom.value.name,
                    navTarget = nav.targetLabel,
                    gestureState = animationStateMachine.activeGesture.label,
                    ttsStatus = ttsStatus,
                    lipSyncMode = lip.syncModeLabel,
                    audioLipDelayMs = lip.estimatedDelayMs,
                    aiConnectionStatus = aiStatus,
                    speechRecognitionStatus = asrStatus,
                    fpsEstimate = measuredFps,
                    memoryUsageMb = usedMb,
                    responseLatencyMs = lastLatencyMs,
                )

                val frameDelay = when (_customization.value.graphicsQuality) {
                    GraphicsQuality.ULTRA_LOW -> 80L
                    GraphicsQuality.LOW -> 42L
                    GraphicsQuality.MEDIUM -> 28L
                    else -> 18L
                }
                delay(frameDelay)
            }
        }
    }

    private fun performGreetingIntro() {
        val instr = emotionEngine.defaultInstructionFor(SimulatedEmotion.ENCOURAGING, false)
            .copy(handGesture = HandGesture.WAVE_GREET)
        emotionEngine.applyInstruction(instr, isProfessionalContext = false, userExpressionScale = _customization.value.expressionIntensity)
        animationStateMachine.requestBehavior(BehaviorIntent.GREETING, HandGesture.WAVE_GREET, BodyPosture.UPRIGHT_POISED)
        activeBehaviorLabel = BehaviorIntent.GREETING.label
    }

    fun sendUserMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isBlank()) return
        interruptSpeech(silent = true)
        _aiError.value = null
        _partialTranscript.value = ""

        val userMsg = TranscriptMessage(
            id = System.currentTimeMillis(),
            isUser = true,
            senderName = _displayName.value,
            text = text,
        )
        _transcript.value = (_transcript.value + userMsg).takeLast(30)

        // Character shows attentive thinking posture while Gemini responds
        activeBehaviorLabel = BehaviorIntent.THINKING.label
        val thinkInstr = emotionEngine.defaultInstructionFor(SimulatedEmotion.THINKING, _selectedMode.value.isProfessionalContext)
        emotionEngine.applyInstruction(thinkInstr, _selectedMode.value.isProfessionalContext, _customization.value.expressionIntensity)
        animationStateMachine.requestBehavior(BehaviorIntent.THINKING, HandGesture.THOUGHTFUL_CHIN, BodyPosture.LEAN_FORWARD_ATTENTIVE)

        viewModelScope.launch {
            _isAiBusy.value = true
            aiStatus = "Streaming Gemini..."
            try {
                val activeChar = _selectedCharacter.value
                val activeMem = (memoriesFeed.value as? FirestoreFeedState.Success)?.data
                    ?.firstOrNull { it.characterId == activeChar.id }
                val historyTurns = _transcript.value.dropLast(1).takeLast(8).map {
                    ChatHistoryTurn(isUser = it.isUser, text = it.text)
                }

                val result = geminiService.generateMentorResponse(
                    userMessage = text,
                    character = activeChar,
                    language = _selectedLanguage.value,
                    mode = _selectedMode.value,
                    room = _currentRoom.value,
                    memory = activeMem,
                    recentHistory = historyTurns,
                )

                lastLatencyMs = result.latencyMs
                aiStatus = "Connected (${result.modelUsed})"
                lastScoreEstimate = result.scoreEstimate
                turnsInCurrentSession += 1

                val cmd = behaviorEngine.resolveCommand(
                    rawIntent = result.rawIntent,
                    rawEmotion = result.rawEmotion,
                    rawIntensity = result.expressionIntensity,
                    rawGesture = result.rawGesture,
                    rawPosture = result.rawPosture,
                    rawEyeMode = result.rawEyeMode,
                    rawMoveAction = result.rawMoveAction,
                    rawTargetRoomId = null,
                    rawTargetObjectId = result.targetObjectId,
                    learningMode = _selectedMode.value,
                )

                activeBehaviorLabel = cmd.intent.label
                emotionEngine.applyInstruction(
                    instruction = cmd.emotionalInstruction,
                    isProfessionalContext = _selectedMode.value.isProfessionalContext,
                    userExpressionScale = _customization.value.expressionIntensity,
                )
                animationStateMachine.requestBehavior(
                    intent = cmd.intent,
                    gesture = cmd.emotionalInstruction.handGesture,
                    posture = cmd.emotionalInstruction.bodyPosture,
                )

                // Safe navigation if requested by AI behavior command
                when (cmd.moveAction) {
                    "SIT" -> _currentRoom.value.objects.firstOrNull { it.isSittable }?.let {
                        worldNavEngine.navigateToObject(it.id, sitOnArrive = true)
                    }
                    "WALK_TO_ANCHOR", "PRESENT_BOARD" -> {
                        val obj = cmd.targetObjectId?.let { id -> _currentRoom.value.objects.firstOrNull { it.id == id } }
                            ?: _currentRoom.value.objects.firstOrNull()
                        if (obj != null) worldNavEngine.navigateToObject(obj.id, sitOnArrive = false)
                    }
                    "REACH_OBJECT" -> {
                        val obj = cmd.targetObjectId?.let { id -> _currentRoom.value.objects.firstOrNull { it.id == id } }
                            ?: _currentRoom.value.objects.firstOrNull { it.isPickable }
                        if (obj != null) worldNavEngine.navigateToObject(obj.id, pickUpOnArrive = true)
                    }
                    "STAND" -> animationStateMachine.standUp()
                }

                val mentorMsg = TranscriptMessage(
                    id = System.currentTimeMillis() + 1L,
                    isUser = false,
                    senderName = activeChar.name,
                    text = result.replyText,
                    coachingTip = result.coachingTip,
                    emotionLabel = cmd.emotionalInstruction.expressionType.label,
                    gestureLabel = cmd.emotionalInstruction.handGesture.label,
                    modelTag = "${result.modelUsed} • ${result.latencyMs}ms",
                )
                _transcript.value = (_transcript.value + mentorMsg).takeLast(30)

                // Speak & Lip-Sync
                speakWithTimeline(result.replyText, cmd.emotionalInstruction)

                // Persist updated character memory in Firestore
                repository.upsertCharacterMemory(
                    characterId = activeChar.id,
                    topic = _selectedMode.value.label,
                    summaryUpdate = result.memorySummary,
                    preferredLanguage = _selectedLanguage.value.code,
                    lastRoomId = _currentRoom.value.id,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini mentor response failed", e)
                aiStatus = "Error: ${e.javaClass.simpleName}"
                _aiError.value = e.localizedMessage ?: "Unable to reach Firebase AI mentor right now."
                animationStateMachine.triggerRecovery()
            } finally {
                _isAiBusy.value = false
            }
        }
    }

    private fun speakWithTimeline(
        text: String,
        instruction: com.example.virtualhuman.model.EmotionalInstruction,
    ) {
        activeUtteranceText = text
        activeTurnId = sessionTimeline.beginResponseTurn(text, instruction)
        val now = System.currentTimeMillis()
        lipSyncEngine.startUtterance(text, now)
        animationStateMachine.startSpeaking(instruction.handGesture)
        val char = _selectedCharacter.value
        val custom = _customization.value
        val voicePitch = (char.basePitch * custom.speakingPitch).coerceIn(0.8f, 1.3f)
        val voiceRate = (char.baseRate * custom.speakingSpeed).coerceIn(0.7f, 1.4f)
        voiceController.speak(
            text = text,
            language = _selectedLanguage.value,
            rate = voiceRate,
            pitch = voicePitch,
            volume = custom.speakingVolume,
        )
    }

    fun interruptSpeech(silent: Boolean = false) {
        sessionTimeline.interruptAll()
        lipSyncEngine.onAudioDone()
        voiceController.stopSpeaking()
        animationStateMachine.stopSpeaking(interrupt = true)
        activeBehaviorLabel = BehaviorIntent.LISTENING.label
        if (!silent) {
            emotionEngine.applyInstruction(
                emotionEngine.defaultInstructionFor(SimulatedEmotion.CURIOUS, _selectedMode.value.isProfessionalContext),
                _selectedMode.value.isProfessionalContext,
                _customization.value.expressionIntensity,
            )
            _statusBanner.value = "${_selectedCharacter.value.name} paused immediately and is listening."
        }
    }

    fun startVoiceInput() {
        interruptSpeech(silent = true)
        _isVoiceListening.value = true
        _partialTranscript.value = ""
        animationStateMachine.requestBehavior(BehaviorIntent.LISTENING, HandGesture.FOLDED_LISTEN, BodyPosture.LEAN_FORWARD_ATTENTIVE)
        voiceController.startListening(_selectedLanguage.value)
    }

    fun stopVoiceInput() {
        _isVoiceListening.value = false
        voiceController.stopListening()
    }

    // --- Customization, Language & Mode Controls ---
    fun selectCharacter(characterId: String) {
        val next = VirtualHumanCatalog.findById(characterId)
        _selectedCharacter.value = next
        _customization.value = _customization.value.copy(
            hairstyle = next.defaultHairstyle,
            hairColorHex = next.defaultHairColorHex,
            eyeColorHex = next.defaultEyeColorHex,
            voiceStyle = next.defaultVoiceStyle,
        )
        performGreetingIntro()
        persistProfile()
        _statusBanner.value = "Switched mentor to ${next.name} (${next.roleTitle})."
    }

    fun updateCustomization(transform: (CharacterCustomization) -> CharacterCustomization) {
        _customization.value = transform(_customization.value)
        persistProfile()
    }

    fun selectLanguage(lang: AcademyLanguage) {
        _selectedLanguage.value = lang
        persistProfile()
        _statusBanner.value = "Language set to ${lang.displayName} (${lang.nativeLabel})."
    }

    fun selectLearningMode(mode: LearningMode) {
        _selectedMode.value = mode
        val recommendedRoom = when (mode) {
            LearningMode.INTERVIEW_PREP -> "interview_room"
            LearningMode.PRESENTATION_COACH -> "presentation_auditorium"
            LearningMode.BODY_LANGUAGE_ACADEMY -> "training_lab"
            LearningMode.DAILY_LIFE_ENGLISH -> "living_room"
            LearningMode.CUSTOMER_CARE -> "customer_service_center"
            LearningMode.FREE_CONVERSATION -> "study_room"
        }
        switchRoom(recommendedRoom)
    }

    // --- 3D World Navigation, Camera & Routine ---
    fun switchRoom(roomId: String) {
        val room = worldNavEngine.enterRoom(roomId)
        _currentRoom.value = room
        _navigationStatus.value = worldNavEngine.currentStatus()
        persistProfile()
        _statusBanner.value = "Entered ${room.name} — ${room.learningFocus}"
    }

    fun interactWithRoomObject(obj: RoomObject) {
        worldNavEngine.navigateToObject(
            objectId = obj.id,
            sitOnArrive = obj.isSittable,
            pickUpOnArrive = obj.isPickable,
        )
        _statusBanner.value = "${_selectedCharacter.value.name} moving to ${obj.label}..."
    }

    fun onStageTapNormalized(nx: Float, ny: Float) {
        val picked = worldNavEngine.pickObjectNearScreenPoint(nx, ny)
        if (picked != null) {
            interactWithRoomObject(picked)
        } else {
            worldNavEngine.navigateToCenterAnchor()
        }
    }

    fun setCameraPreset(preset: CameraPreset) {
        _cameraPreset.value = preset
        persistProfile()
    }

    fun toggleFixedCamera(enabled: Boolean) {
        _fixedCameraEnabled.value = enabled
        persistProfile()
    }

    fun toggleSlowMotion(enabled: Boolean) {
        _slowMotionEnabled.value = enabled
        persistProfile()
    }

    fun toggleRoutineSimulation(enabled: Boolean) {
        _routineEnabled.value = enabled
        persistProfile()
    }

    fun applyScheduleSlot(slot: DailyScheduleSlot) {
        _activeScheduleSlot.value = slot
        val room = worldNavEngine.enterRoom(slot.roomId)
        _currentRoom.value = room
        worldNavEngine.navigateToObject(slot.targetObjectId, sitOnArrive = slot.sitOnArrival)
        val instr = emotionEngine.defaultInstructionFor(slot.emotion, isProfessionalContext = false)
        emotionEngine.applyInstruction(instr, false, _customization.value.expressionIntensity)
        animationStateMachine.requestBehavior(slot.behaviorIntent, instr.handGesture, instr.bodyPosture)
        activeBehaviorLabel = slot.behaviorIntent.label
        _statusBanner.value = "${slot.timeWindow} • ${slot.title}: ${slot.practiceTopic}"
    }

    // --- Body Language Academy & Posture Telemetry ---
    fun selectBodyLanguageStep(step: BodyLanguageStepLesson) {
        _bodyLanguageStepIndex.value = step.stepIndex
        if (_currentRoom.value.id != "training_lab") {
            switchRoom("training_lab")
        }
        val instr = emotionEngine.defaultInstructionFor(step.emotion, isProfessionalContext = true)
            .copy(bodyPosture = step.posture, handGesture = step.gesture)
        emotionEngine.applyInstruction(instr, isProfessionalContext = true, _customization.value.expressionIntensity)
        animationStateMachine.requestBehavior(step.intent, step.gesture, step.posture)
        activeBehaviorLabel = step.stageName
        speakWithTimeline(step.spokenDemoLine, instr)
    }

    fun updatePostureMetrics(metrics: ObservablePostureMetrics) {
        _postureMetrics.value = metrics
    }

    fun recordBodyLanguageAssessment(cameraUsed: Boolean, manualSelfCheckScore: Int) {
        val posture = if (cameraUsed && _postureMetrics.value.poseDetected) {
            _postureMetrics.value.overallScore
        } else {
            manualSelfCheckScore.coerceIn(50, 100)
        }
        val clarity = ((posture + lastScoreEstimate) / 2).coerceIn(50, 100)
        val record = LearningSessionRecord(
            userId = currentUserId,
            characterId = _selectedCharacter.value.id,
            mode = _selectedMode.value.id,
            environmentId = _currentRoom.value.id,
            languageCode = _selectedLanguage.value.code,
            title = "${_selectedMode.value.label} • ${_selectedCharacter.value.name}",
            overallScore = ((posture + clarity) / 2).coerceIn(0, 100),
            clarityScore = clarity,
            postureScore = posture,
            eyeOrientationScore = if (cameraUsed && _postureMetrics.value.poseDetected) _postureMetrics.value.headFramingScore else posture,
            gestureScore = if (cameraUsed && _postureMetrics.value.poseDetected) _postureMetrics.value.gestureVisibilityScore else (posture - 2).coerceAtLeast(50),
            feedbackSummary = if (cameraUsed) _postureMetrics.value.coachingCue else "Completed accessible self-practice assessment in ${_currentRoom.value.name}.",
            turnsCount = turnsInCurrentSession.coerceAtLeast(1),
            cameraPracticeUsed = cameraUsed,
        )
        viewModelScope.launch {
            val res = repository.saveSessionRecord(record)
            _statusBanner.value = if (res.isSuccess) {
                "Assessment saved to cloud progress (${record.overallScore}/100)."
            } else {
                "Failed to save assessment: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun resetMemoryForCharacter(characterId: String) {
        viewModelScope.launch {
            val res = repository.resetCharacterMemory(characterId)
            _statusBanner.value = if (res.isSuccess) {
                "Cleared stored learning memory for ${VirtualHumanCatalog.findById(characterId).name}."
            } else {
                "Could not clear memory: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    // --- Control Center Manual Diagnostics & Acceptance Triggers ---
    fun triggerManualTestAction(action: String) {
        when (action) {
            "walk" -> {
                val obj = _currentRoom.value.objects.firstOrNull()
                if (obj != null) worldNavEngine.navigateToObject(obj.id, sitOnArrive = false)
                else worldNavEngine.navigateToCenterAnchor()
                activeBehaviorLabel = "Manual Walk Test"
            }
            "sit" -> {
                val chair = _currentRoom.value.objects.firstOrNull { it.isSittable }
                if (chair != null) worldNavEngine.navigateToObject(chair.id, sitOnArrive = true)
                else animationStateMachine.sitDown()
                activeBehaviorLabel = "Manual Sit Test"
            }
            "stand" -> {
                animationStateMachine.standUp()
                activeBehaviorLabel = "Manual Stand Test"
            }
            "greet" -> {
                val instr = emotionEngine.defaultInstructionFor(SimulatedEmotion.HAPPY, false).copy(handGesture = HandGesture.WAVE_GREET)
                emotionEngine.applyInstruction(instr, false, _customization.value.expressionIntensity)
                animationStateMachine.requestBehavior(BehaviorIntent.GREETING, HandGesture.WAVE_GREET, BodyPosture.UPRIGHT_POISED)
                speakWithTimeline("Hello! Welcome back to your communication studio.", instr)
                activeBehaviorLabel = "Greeting Test"
            }
            "smile" -> {
                val instr = emotionEngine.defaultInstructionFor(SimulatedEmotion.HAPPY, false)
                emotionEngine.applyInstruction(instr, false, 0.95f)
                activeBehaviorLabel = "Smile Expression Test"
            }
            "think" -> {
                val instr = emotionEngine.defaultInstructionFor(SimulatedEmotion.THINKING, true).copy(handGesture = HandGesture.THOUGHTFUL_CHIN)
                emotionEngine.applyInstruction(instr, true, _customization.value.expressionIntensity)
                animationStateMachine.requestBehavior(BehaviorIntent.THINKING, HandGesture.THOUGHTFUL_CHIN, BodyPosture.LEAN_FORWARD_ATTENTIVE)
                activeBehaviorLabel = "Thinking Test"
            }
            "listen" -> {
                interruptSpeech(silent = false)
                activeBehaviorLabel = "Listening Test"
            }
            "present" -> {
                val instr = emotionEngine.defaultInstructionFor(SimulatedEmotion.CONFIDENT, true).copy(
                    handGesture = HandGesture.COUNT_THREE,
                    bodyPosture = BodyPosture.PRESENTER_STANCE,
                )
                emotionEngine.applyInstruction(instr, true, _customization.value.expressionIntensity)
                animationStateMachine.requestBehavior(BehaviorIntent.PRESENTATION, HandGesture.COUNT_THREE, BodyPosture.PRESENTER_STANCE)
                speakWithTimeline("Here are three clear steps for persuasive executive communication.", instr)
                activeBehaviorLabel = "Presentation Test"
            }
            "read" -> {
                val prop = _currentRoom.value.objects.firstOrNull { it.isPickable } ?: _currentRoom.value.objects.firstOrNull()
                if (prop != null) worldNavEngine.navigateToObject(prop.id, pickUpOnArrive = prop.isPickable)
                val instr = emotionEngine.defaultInstructionFor(SimulatedEmotion.FOCUSED, true)
                emotionEngine.applyInstruction(instr, true, _customization.value.expressionIntensity)
                activeBehaviorLabel = "Reading Study Test"
            }
            "recover" -> {
                worldNavEngine.recoverToSafeAnchor()
                activeBehaviorLabel = "Safe Anchor Recovery"
            }
        }
    }

    fun triggerEmotionPreview(emotion: SimulatedEmotion) {
        val instr = emotionEngine.defaultInstructionFor(emotion, _selectedMode.value.isProfessionalContext)
        emotionEngine.applyInstruction(instr, _selectedMode.value.isProfessionalContext, _customization.value.expressionIntensity)
        animationStateMachine.requestBehavior(BehaviorIntent.EXPLAINING, instr.handGesture, instr.bodyPosture)
        activeBehaviorLabel = "Emotion: ${emotion.label}"
    }

    fun reportRendererFps(fps: Int) {
        measuredFps = fps.coerceIn(1, 120)
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    private fun persistProfile() {
        val char = _selectedCharacter.value
        val c = _customization.value
        val profile = AcademyUserProfile(
            userId = currentUserId,
            displayName = _displayName.value,
            selectedCharacterId = char.id,
            selectedRoomId = _currentRoom.value.id,
            languageCode = _selectedLanguage.value.code,
            graphicsQuality = c.graphicsQuality.name,
            outfitMode = c.outfitMode.name,
            hairstyleId = c.hairstyle.id,
            hairColorHex = c.hairColorHex,
            eyeColorHex = c.eyeColorHex,
            voiceStyle = c.voiceStyle,
            speakingSpeed = c.speakingSpeed.toDouble(),
            gestureIntensity = c.gestureIntensity.toDouble(),
            expressionIntensity = c.expressionIntensity.toDouble(),
            routineSimulationEnabled = _routineEnabled.value,
            slowMotionEnabled = _slowMotionEnabled.value,
            fixedCameraEnabled = _fixedCameraEnabled.value,
            cameraPreset = _cameraPreset.value.name,
        )
        viewModelScope.launch {
            repository.saveOrUpdateProfile(profile)
        }
    }

    // --- VoiceCallbacks ---
    override fun onTtsStatusChanged(status: String) {
        ttsStatus = status
    }

    override fun onTtsStart(utteranceId: String) {
        lipSyncEngine.startUtterance(activeUtteranceText, System.currentTimeMillis())
    }

    override fun onTtsWordRange(utteranceId: String, start: Int, end: Int) {
        val now = System.currentTimeMillis()
        lipSyncEngine.onWordRange(start, end, now)
        sessionTimeline.updateActiveSubtitleWordRange(activeTurnId, activeUtteranceText, start, end)
    }

    override fun onTtsDone(utteranceId: String, interrupted: Boolean) {
        lipSyncEngine.onAudioDone()
        sessionTimeline.completeAudioTurn(activeTurnId)
        animationStateMachine.stopSpeaking(interrupt = interrupted)
    }

    override fun onAsrStatusChanged(status: String) {
        asrStatus = status
    }

    override fun onAsrPartialResult(text: String) {
        _partialTranscript.value = text
    }

    override fun onAsrFinalResult(text: String) {
        _isVoiceListening.value = false
        _partialTranscript.value = ""
        if (text.isNotBlank()) {
            sendUserMessage(text)
        }
    }

    override fun onAsrError(message: String) {
        _isVoiceListening.value = false
        _statusBanner.value = message
    }

    override fun onCleared() {
        voiceController.release()
        super.onCleared()
    }
}
