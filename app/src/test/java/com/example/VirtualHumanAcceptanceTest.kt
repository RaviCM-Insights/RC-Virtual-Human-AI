package com.example

import com.example.virtualhuman.engine.AnimationStateMachine
import com.example.virtualhuman.engine.CharacterBehaviorEngine
import com.example.virtualhuman.engine.EmotionExpressionEngine
import com.example.virtualhuman.engine.LipSyncEngine
import com.example.virtualhuman.engine.VisemeShape
import com.example.virtualhuman.model.AnimationState
import com.example.virtualhuman.model.BehaviorIntent
import com.example.virtualhuman.model.HandGesture
import com.example.virtualhuman.model.LearningMode
import com.example.virtualhuman.model.SimulatedEmotion
import com.example.virtualhuman.model.VirtualHumanCatalog
import com.example.virtualhuman.posture.BodyLanguageAcademyCatalog
import com.example.virtualhuman.world.DailyScheduleCatalog
import com.example.virtualhuman.world.EnvironmentCategory
import com.example.virtualhuman.world.VirtualWorldCatalog
import com.example.virtualhuman.world.WorldNavigationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VirtualHumanAcceptanceTest {

    @Test
    fun stateMachineStandsBeforeWalkingAndInterruptsSpeechSafely() {
        val sm = AnimationStateMachine()
        sm.sitDown(forInterview = true)
        assertTrue(sm.isSeated)
        assertEquals(AnimationState.INTERVIEW_POSTURE, sm.currentState)

        // Walking while seated must physically stand first
        val walkEvt = sm.startWalking()
        assertFalse(sm.isSeated)
        assertEquals(AnimationState.WALKING, walkEvt.newState)

        // Holding an object must release cleanly on incompatible two-hand gesture
        sm.interactWithObject("Notebook", pickup = true)
        assertNotNull(sm.heldObjectName)
        val releaseEvt = sm.requestBehavior(
            intent = BehaviorIntent.COUNTING_POINTS,
            gesture = HandGesture.COUNT_TWO,
            posture = sm.activePosture,
        )
        assertTrue(releaseEvt.releasedHeldObject)

        // Interrupting speech transitions immediately to listening
        sm.startSpeaking(HandGesture.OPEN_PALM)
        assertTrue(sm.isSpeaking)
        val stopEvt = sm.stopSpeaking(interrupt = true)
        assertFalse(sm.isSpeaking)
        assertEquals(AnimationState.LISTENING, stopEvt.newState)
    }

    @Test
    fun emotionEngineSupportsAll16StatesAndProfessionalRestraint() {
        assertEquals(16, SimulatedEmotion.entries.size)
        val engine = EmotionExpressionEngine()
        val excitedInstr = engine.defaultInstructionFor(SimulatedEmotion.EXCITED, isProfessionalContext = true)
            .copy(expressionIntensity = 1.0f)
        engine.applyInstruction(excitedInstr, isProfessionalContext = true, userExpressionScale = 1.2f)
        repeat(12) { engine.step(80L) }
        val snap = engine.currentStateSnapshot()
        assertTrue(snap.effectiveIntensity <= SimulatedEmotion.EXCITED.professionalCap + 0.05f)
    }

    @Test
    fun behaviorEngineNeverAllowsUnsafeCommands() {
        val engine = CharacterBehaviorEngine()
        val cmd = engine.resolveCommand(
            rawIntent = "exec_arbitrary_code()",
            rawEmotion = "EXCITED",
            rawIntensity = 9.9f,
            rawGesture = "INVALID",
            rawPosture = "UNKNOWN",
            rawEyeMode = "UNKNOWN",
            rawMoveAction = "TELEPORT_UNSAFE",
            rawTargetRoomId = "../root",
            rawTargetObjectId = "bad;drop",
            learningMode = LearningMode.INTERVIEW_PREP,
        )
        assertEquals(BehaviorIntent.INTERVIEW, cmd.intent)
        assertEquals("NONE", cmd.moveAction)
        assertEquals(null, cmd.targetRoomId)
        assertEquals(null, cmd.targetObjectId)
        assertTrue(cmd.emotionalInstruction.expressionIntensity <= SimulatedEmotion.EXCITED.professionalCap)
    }

    @Test
    fun worldCatalogNavigationAndDailyScheduleComplete() {
        assertEquals(6, VirtualWorldCatalog.homeRooms().size)
        assertEquals(12, VirtualWorldCatalog.professionalRooms().size)
        assertEquals(10, DailyScheduleCatalog.slots.size)
        assertEquals(8, BodyLanguageAcademyCatalog.steps.size)
        assertEquals(3, VirtualHumanCatalog.characters.size)

        val sm = AnimationStateMachine()
        val nav = WorldNavigationEngine(sm)
        nav.enterRoom("interview_room")
        val chair = nav.navigateToObject("interview_chair", sitOnArrive = true)
        assertNotNull(chair)
        repeat(35) { nav.step(120L) }
        assertFalse(nav.currentStatus().isMoving)
        assertTrue(sm.isSeated)
    }

    @Test
    fun lipSyncEngineClosesMouthOnPauseAndAudioStop() {
        val lip = LipSyncEngine()
        lip.startUtterance("Hello, team.", 1000L)
        lip.onWordRange(0, 6, 1020L)
        val activeFrame = lip.step(1100L, 40L, 1.0f)
        assertTrue(activeFrame.jawOpen > 0.01f)

        val pauseFrame = lip.step(1600L, 40L, 1.0f)
        assertEquals(VisemeShape.REST, pauseFrame.viseme)

        lip.onAudioDone()
        repeat(5) { lip.step(1700L + it * 50L, 50L, 1.0f) }
        val idleFrame = lip.step(2000L, 50L, 1.0f)
        assertTrue(idleFrame.jawOpen < 0.05f)
    }
}
