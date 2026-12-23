package com.example.virtualhuman.world

import com.example.virtualhuman.engine.AnimationStateMachine
import kotlin.math.atan2
import kotlin.math.hypot

data class NavigationStatus(
    val currentRoomId: String = "study_room",
    val posX: Float = 0f,
    val posZ: Float = 0.35f,
    val yawDeg: Float = 0f,
    val targetLabel: String = "Study Room Center",
    val isMoving: Boolean = false,
    val activeObjectId: String? = null,
)

class WorldNavigationEngine(
    private val stateMachine: AnimationStateMachine,
) {
    private var currentRoom: VirtualRoom = VirtualWorldCatalog.findRoom("study_room")
    private var posX: Float = currentRoom.defaultAnchor.x
    private var posZ: Float = currentRoom.defaultAnchor.z
    private var yawDeg: Float = 0f

    private var targetX: Float = posX
    private var targetZ: Float = posZ
    private var targetFaceYawDeg: Float = 0f
    private var targetLabel: String = currentRoom.name
    private var isMoving: Boolean = false
    private var moveTimeMs: Long = 0L

    private var pendingArrivalObject: RoomObject? = null
    private var pendingSitAfterArrival: Boolean = false
    private var pendingPickAfterArrival: Boolean = false
    private var activeObjectId: String? = null

    fun currentStatus(): NavigationStatus = NavigationStatus(
        currentRoomId = currentRoom.id,
        posX = posX,
        posZ = posZ,
        yawDeg = yawDeg,
        targetLabel = targetLabel,
        isMoving = isMoving,
        activeObjectId = activeObjectId,
    )

    fun currentRoom(): VirtualRoom = currentRoom

    fun enterRoom(roomId: String): VirtualRoom {
        val next = VirtualWorldCatalog.findRoom(roomId)
        if (stateMachine.isSeated) {
            stateMachine.standUp()
        }
        currentRoom = next
        posX = next.defaultAnchor.x
        posZ = next.defaultAnchor.z
        targetX = posX
        targetZ = posZ
        yawDeg = 0f
        targetFaceYawDeg = 0f
        targetLabel = "${next.name} Anchor"
        isMoving = false
        moveTimeMs = 0L
        pendingArrivalObject = null
        activeObjectId = null
        return next
    }

    fun navigateToObject(
        objectId: String,
        sitOnArrive: Boolean = false,
        pickUpOnArrive: Boolean = false,
    ): RoomObject? {
        val obj = currentRoom.objects.firstOrNull { it.id == objectId } ?: return null
        if (stateMachine.isSeated) {
            stateMachine.standUp()
        }
        stateMachine.startWalking()
        val clamped = clampInsideWalkableBounds(obj.standAnchor.x, obj.standAnchor.z)
        targetX = clamped.first
        targetZ = clamped.second
        targetFaceYawDeg = obj.faceYawDeg
        targetLabel = obj.label
        pendingArrivalObject = obj
        pendingSitAfterArrival = sitOnArrive && obj.isSittable
        pendingPickAfterArrival = pickUpOnArrive && obj.isPickable
        activeObjectId = obj.id
        isMoving = true
        moveTimeMs = 0L
        return obj
    }

    fun navigateToCenterAnchor() {
        if (stateMachine.isSeated) stateMachine.standUp()
        stateMachine.startWalking()
        targetX = currentRoom.defaultAnchor.x
        targetZ = currentRoom.defaultAnchor.z
        targetFaceYawDeg = 0f
        targetLabel = "${currentRoom.name} Center"
        pendingArrivalObject = null
        pendingSitAfterArrival = false
        pendingPickAfterArrival = false
        activeObjectId = null
        isMoving = true
        moveTimeMs = 0L
    }

    fun recoverToSafeAnchor(): NavigationStatus {
        stateMachine.triggerRecovery()
        posX = currentRoom.defaultAnchor.x
        posZ = currentRoom.defaultAnchor.z
        targetX = posX
        targetZ = posZ
        yawDeg = 0f
        isMoving = false
        moveTimeMs = 0L
        pendingArrivalObject = null
        targetLabel = "${currentRoom.name} Safe Anchor"
        return currentStatus()
    }

    fun step(deltaMs: Long): RoomObject? {
        if (!isMoving) return null
        moveTimeMs += deltaMs
        // Timeout recovery guard (> 6.5s stuck navigation)
        if (moveTimeMs > 6500L) {
            recoverToSafeAnchor()
            return null
        }

        val dx = targetX - posX
        val dz = targetZ - posZ
        val dist = hypot(dx, dz)
        if (dist < 0.06f) {
            posX = targetX
            posZ = targetZ
            yawDeg = targetFaceYawDeg
            isMoving = false
            moveTimeMs = 0L
            val arrivedObj = pendingArrivalObject
            pendingArrivalObject = null
            if (arrivedObj != null) {
                when {
                    pendingSitAfterArrival -> stateMachine.sitDown(
                        forInterview = currentRoom.id == "interview_room" || currentRoom.id == "conference_room"
                    )
                    pendingPickAfterArrival -> stateMachine.interactWithObject(arrivedObj.label, pickup = true)
                    arrivedObj.isDoor -> stateMachine.interactWithObject(arrivedObj.label, pickup = false)
                    else -> stateMachine.standUp()
                }
            } else {
                stateMachine.standUp()
            }
            return arrivedObj
        }

        val speedMps = 1.25f
        val stepDist = (speedMps * (deltaMs / 1000f)).coerceAtMost(dist)
        var nextX = posX + (dx / dist) * stepDist
        var nextZ = posZ + (dz / dist) * stepDist

        // Furniture collision nudge: keep clear of non-target solid furniture boxes
        for (obj in currentRoom.objects) {
            if (obj.id == pendingArrivalObject?.id) continue
            val halfW = obj.size.x * 0.5f + 0.24f
            val halfD = obj.size.z * 0.5f + 0.24f
            if (kotlin.math.abs(nextX - obj.position.x) < halfW && kotlin.math.abs(nextZ - obj.position.z) < halfD) {
                if (kotlin.math.abs(nextX - obj.position.x) > kotlin.math.abs(nextZ - obj.position.z)) {
                    nextX += if (nextX >= obj.position.x) 0.08f else -0.08f
                } else {
                    nextZ += if (nextZ >= obj.position.z) 0.08f else -0.08f
                }
            }
        }

        val clamped = clampInsideWalkableBounds(nextX, nextZ)
        posX = clamped.first
        posZ = clamped.second
        yawDeg = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
        return null
    }

    fun pickObjectNearScreenPoint(
        normX: Float,
        normY: Float,
    ): RoomObject? {
        // Map normalized screen coordinates (-1..1) onto the room depth zone for intuitive 3D tap selection
        val worldApproxX = normX * 2.1f
        val worldApproxZ = -0.35f - (normY * 1.4f)
        return currentRoom.objects.minByOrNull { obj ->
            val dx = obj.position.x - worldApproxX
            val dz = obj.position.z - worldApproxZ
            dx * dx + dz * dz
        }?.takeIf { obj ->
            val dx = obj.position.x - worldApproxX
            val dz = obj.position.z - worldApproxZ
            (dx * dx + dz * dz) < 1.35f
        }
    }

    private fun clampInsideWalkableBounds(x: Float, z: Float): Pair<Float, Float> {
        return Pair(x.coerceIn(-1.65f, 1.65f), z.coerceIn(-1.45f, 1.45f))
    }
}
