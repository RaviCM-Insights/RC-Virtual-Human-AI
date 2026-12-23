package com.example.virtualhuman.engine

import com.example.virtualhuman.model.AnimationState
import com.example.virtualhuman.model.BehaviorIntent
import com.example.virtualhuman.model.BodyPosture
import com.example.virtualhuman.model.HandGesture

data class AnimationTransitionEvent(
    val previousState: AnimationState,
    val newState: AnimationState,
    val reason: String,
    val releasedHeldObject: Boolean = false,
)

class AnimationStateMachine {
    var currentState: AnimationState = AnimationState.IDLE_STANDING
        private set
    var isSeated: Boolean = false
        private set
    var isSpeaking: Boolean = false
        private set
    var heldObjectName: String? = null
        private set
    var activeGesture: HandGesture = HandGesture.RELAXED
        private set
    var activePosture: BodyPosture = BodyPosture.UPRIGHT_POISED
        private set

    fun requestBehavior(
        intent: BehaviorIntent,
        gesture: HandGesture,
        posture: BodyPosture,
    ): AnimationTransitionEvent {
        val prev = currentState
        var released = false

        val next = when (intent) {
            BehaviorIntent.GREETING -> {
                if (heldObjectName != null) {
                    heldObjectName = null
                    released = true
                }
                if (isSeated) isSeated = false
                AnimationState.GREETING
            }
            BehaviorIntent.LISTENING -> {
                isSpeaking = false
                if (isSeated) AnimationState.IDLE_SITTING else AnimationState.LISTENING
            }
            BehaviorIntent.THINKING -> AnimationState.THINKING
            BehaviorIntent.EXPLAINING,
            BehaviorIntent.COUNTING_POINTS,
            BehaviorIntent.OPEN_PALM,
            BehaviorIntent.POINTING,
            BehaviorIntent.ASKING_QUESTION,
            BehaviorIntent.POLITE_DISAGREEMENT,
            BehaviorIntent.ENCOURAGEMENT,
            BehaviorIntent.ENDING_CONVERSATION -> {
                if (heldObjectName != null && (gesture == HandGesture.COUNT_TWO || gesture == HandGesture.EMPHASIS_BOTH)) {
                    heldObjectName = null
                    released = true
                }
                if (posture == BodyPosture.SLUMPED_BAD_DEMO) {
                    AnimationState.BAD_POSTURE_DEMO
                } else {
                    AnimationState.EXPLAINING
                }
            }
            BehaviorIntent.INTERVIEW -> {
                isSeated = true
                AnimationState.INTERVIEW_POSTURE
            }
            BehaviorIntent.PRESENTATION -> {
                if (isSeated) isSeated = false
                AnimationState.PRESENTATION_POSTURE
            }
            BehaviorIntent.DAILY_ROUTINE -> AnimationState.DAILY_ACTIVITY
        }

        if (posture == BodyPosture.SEATED_INTERVIEW) isSeated = true
        if (posture == BodyPosture.PRESENTER_STANCE || posture == BodyPosture.UPRIGHT_POISED) {
            if (next != AnimationState.INTERVIEW_POSTURE && next != AnimationState.IDLE_SITTING) {
                isSeated = false
            }
        }

        currentState = next
        activeGesture = gesture
        activePosture = posture

        return AnimationTransitionEvent(
            previousState = prev,
            newState = next,
            reason = "Intent: ${intent.label}",
            releasedHeldObject = released,
        )
    }

    fun startWalking(): AnimationTransitionEvent {
        val prev = currentState
        // Physical rule: stand up safely before walking; never glide while sitting
        if (isSeated) {
            isSeated = false
        }
        activePosture = BodyPosture.UPRIGHT_POISED
        activeGesture = HandGesture.RELAXED
        currentState = AnimationState.WALKING
        return AnimationTransitionEvent(
            previousState = prev,
            newState = currentState,
            reason = if (prev == AnimationState.IDLE_SITTING || prev == AnimationState.INTERVIEW_POSTURE) {
                "Stood up safely before walking"
            } else {
                "Walking along navigation path"
            },
        )
    }

    fun sitDown(forInterview: Boolean = false): AnimationTransitionEvent {
        val prev = currentState
        isSeated = true
        activePosture = if (forInterview) BodyPosture.SEATED_INTERVIEW else BodyPosture.RELAXED_OPEN
        activeGesture = HandGesture.FOLDED_LISTEN
        currentState = if (forInterview) AnimationState.INTERVIEW_POSTURE else AnimationState.IDLE_SITTING
        return AnimationTransitionEvent(prev, currentState, "Seated smoothly")
    }

    fun standUp(): AnimationTransitionEvent {
        val prev = currentState
        isSeated = false
        activePosture = BodyPosture.UPRIGHT_POISED
        activeGesture = HandGesture.RELAXED
        currentState = AnimationState.IDLE_STANDING
        return AnimationTransitionEvent(prev, currentState, "Standing upright")
    }

    fun startSpeaking(gesture: HandGesture = activeGesture): AnimationTransitionEvent {
        val prev = currentState
        isSpeaking = true
        activeGesture = gesture
        currentState = when (activePosture) {
            BodyPosture.SLUMPED_BAD_DEMO -> AnimationState.BAD_POSTURE_DEMO
            BodyPosture.SEATED_INTERVIEW -> AnimationState.INTERVIEW_POSTURE
            BodyPosture.PRESENTER_STANCE -> AnimationState.PRESENTATION_POSTURE
            else -> AnimationState.SPEAKING
        }
        return AnimationTransitionEvent(prev, currentState, "TTS speech active")
    }

    fun stopSpeaking(interrupt: Boolean = false): AnimationTransitionEvent {
        val prev = currentState
        isSpeaking = false
        activeGesture = if (interrupt) HandGesture.FOLDED_LISTEN else HandGesture.RELAXED
        currentState = when {
            interrupt -> if (isSeated) AnimationState.IDLE_SITTING else AnimationState.LISTENING
            isSeated -> AnimationState.IDLE_SITTING
            activePosture == BodyPosture.PRESENTER_STANCE -> AnimationState.PRESENTATION_POSTURE
            else -> AnimationState.IDLE_STANDING
        }
        return AnimationTransitionEvent(
            previousState = prev,
            newState = currentState,
            reason = if (interrupt) "Interrupted by user -> Listening" else "Audio playback finished",
        )
    }

    fun interactWithObject(objectName: String, pickup: Boolean): AnimationTransitionEvent {
        val prev = currentState
        if (isSeated && pickup) {
            isSeated = false
        }
        var released = false
        if (pickup) {
            if (heldObjectName != null) released = true
            heldObjectName = objectName
            activeGesture = HandGesture.REACH_FORWARD
            currentState = AnimationState.HOLDING_OBJECT
        } else {
            if (heldObjectName != null) {
                heldObjectName = null
                released = true
            }
            activeGesture = HandGesture.REACH_FORWARD
            currentState = AnimationState.REACHING
        }
        return AnimationTransitionEvent(prev, currentState, "Object interaction: $objectName", released)
    }

    fun triggerRecovery(): AnimationTransitionEvent {
        val prev = currentState
        isSeated = false
        isSpeaking = false
        heldObjectName = null
        activeGesture = HandGesture.RELAXED
        activePosture = BodyPosture.UPRIGHT_POISED
        currentState = AnimationState.IDLE_STANDING
        return AnimationTransitionEvent(prev, currentState, "Recovered to safe standing anchor", true)
    }
}
