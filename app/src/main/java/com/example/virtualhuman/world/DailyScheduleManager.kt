package com.example.virtualhuman.world

import com.example.virtualhuman.model.BehaviorIntent
import com.example.virtualhuman.model.SimulatedEmotion

data class DailyScheduleSlot(
    val id: String,
    val timeWindow: String,
    val title: String,
    val roomId: String,
    val targetObjectId: String,
    val behaviorIntent: BehaviorIntent,
    val emotion: SimulatedEmotion,
    val practiceTopic: String,
    val sitOnArrival: Boolean = false,
)

object DailyScheduleCatalog {
    val slots: List<DailyScheduleSlot> = listOf(
        DailyScheduleSlot("morning_prep", "07:00", "Morning Preparation", "bathroom", "vanity_mirror", BehaviorIntent.DAILY_ROUTINE, SimulatedEmotion.CALM, "Vocal warmups & calm morning breathing", false),
        DailyScheduleSlot("breakfast_chat", "08:00", "Kitchen & Coffee Chat", "kitchen", "coffee_cup", BehaviorIntent.GREETING, SimulatedEmotion.HAPPY, "Morning hospitality & everyday conversation", false),
        DailyScheduleSlot("study_reading", "09:30", "Guided Study & Reading", "study_room", "study_notebook", BehaviorIntent.EXPLAINING, SimulatedEmotion.FOCUSED, "Structuring 3 clear speaking points", true),
        DailyScheduleSlot("interview_drill", "11:00", "Executive Interview Prep", "interview_room", "interview_chair", BehaviorIntent.INTERVIEW, SimulatedEmotion.CONFIDENT, "STAR behavioral answer practice", true),
        DailyScheduleSlot("client_empathy", "13:00", "Client Care Briefing", "customer_service_center", "support_chair", BehaviorIntent.ENCOURAGEMENT, SimulatedEmotion.CARING, "Empathetic active listening & de-escalation", true),
        DailyScheduleSlot("networking_coffee", "15:00", "Networking Coffee Chat", "virtual_cafe", "cafe_table", BehaviorIntent.OPEN_PALM, SimulatedEmotion.CURIOUS, "30-second elevator introduction", false),
        DailyScheduleSlot("keynote_rehearsal", "16:30", "Stage Keynote Rehearsal", "presentation_auditorium", "stage_podium", BehaviorIntent.PRESENTATION, SimulatedEmotion.CONFIDENT, "Audience scanning & vocal projection", false),
        DailyScheduleSlot("body_language_lab", "18:00", "Body Language Practice", "training_lab", "lab_board", BehaviorIntent.COUNTING_POINTS, SimulatedEmotion.ENCOURAGING, "Posture alignment & open-palm framing", false),
        DailyScheduleSlot("living_unwind", "20:00", "Living Room Unwind", "living_room", "living_sofa", BehaviorIntent.LISTENING, SimulatedEmotion.CALM, "Reflective storytelling & gentle dialogue", true),
        DailyScheduleSlot("night_reflection", "22:00", "Night Journal Reflection", "bedroom", "journal_book", BehaviorIntent.ENDING_CONVERSATION, SimulatedEmotion.CARING, "Daily communication progress wrap-up", false),
    )

    fun findById(id: String): DailyScheduleSlot =
        slots.firstOrNull { it.id == id } ?: slots.first()
}
