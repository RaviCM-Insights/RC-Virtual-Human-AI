package com.example.virtualhuman.render

import android.content.Context
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import com.example.virtualhuman.engine.HumanoidPose
import com.example.virtualhuman.model.CameraPreset
import com.example.virtualhuman.model.CharacterCustomization
import com.example.virtualhuman.model.GraphicsQuality
import com.example.virtualhuman.model.HairstyleOption
import com.example.virtualhuman.model.OutfitMode
import com.example.virtualhuman.model.VirtualHumanCharacter
import com.example.virtualhuman.world.PropShape
import com.example.virtualhuman.world.RoomObject
import com.example.virtualhuman.world.VirtualRoom
import com.example.virtualhuman.world.VirtualWorldCatalog
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

class VirtualHumanGLSurfaceView(
    context: Context,
    private val onTapNormalized: (Float, Float) -> Unit = { _, _ -> },
    private val onFpsMeasured: (Int) -> Unit = {},
) : GLSurfaceView(context) {

    private val renderer: VirtualHumanGLRenderer

    private var downX = 0f
    private var downY = 0f
    private var prevX = 0f
    private var movedDistance = 0f

    init {
        setEGLContextClientVersion(2)
        renderer = VirtualHumanGLRenderer(onFpsMeasured)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun updateSceneState(
        character: VirtualHumanCharacter,
        customization: CharacterCustomization,
        room: VirtualRoom,
        pose: HumanoidPose,
        cameraPreset: CameraPreset,
        fixedCamera: Boolean,
        highlightedObjectId: String?,
    ) {
        renderer.updateScene(
            character = character,
            customization = customization,
            room = room,
            pose = pose,
            cameraPreset = cameraPreset,
            fixedCamera = fixedCamera,
            highlightedObjectId = highlightedObjectId,
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                prevX = event.x
                movedDistance = 0f
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - prevX
                movedDistance += abs(dx)
                prevX = event.x
                renderer.orbitCameraBy(dx * 0.28f)
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (movedDistance < 18f && width > 0 && height > 0) {
                    val nx = ((event.x / width.toFloat()) * 2f) - 1f
                    val ny = 1f - ((event.y / height.toFloat()) * 2f)
                    onTapNormalized(nx, ny)
                }
                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}

private class VirtualHumanGLRenderer(
    private val onFpsMeasured: (Int) -> Unit,
) : GLSurfaceView.Renderer {

    @Volatile private var activeCharacter: VirtualHumanCharacter? = null
    @Volatile private var activeCustomization: CharacterCustomization = CharacterCustomization()
    @Volatile private var activeRoom: VirtualRoom = VirtualWorldCatalog.findRoom("study_room")
    @Volatile private var activePose: HumanoidPose = HumanoidPose()
    @Volatile private var activePreset: CameraPreset = CameraPreset.MEDIUM_SHOT
    @Volatile private var isFixedCamera: Boolean = false
    @Volatile private var highlightedObjectId: String? = null
    @Volatile private var userOrbitOffsetDeg: Float = 0f

    private var smoothCamYaw = CameraPreset.MEDIUM_SHOT.yawDeg
    private var smoothCamDist = CameraPreset.MEDIUM_SHOT.distance
    private var smoothCamHeight = CameraPreset.MEDIUM_SHOT.height

    private var program = 0
    private var aPositionHandle = 0
    private var aNormalHandle = 0
    private var uMvpHandle = 0
    private var uModelHandle = 0
    private var uColorHandle = 0
    private var uLightDirHandle = 0
    private var uAmbientHandle = 0

    private lateinit var cubeVertices: FloatBuffer
    private var cubeVertexCount = 0

    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var frameCounter = 0
    private var fpsWindowStartNs = System.nanoTime()

    fun updateScene(
        character: VirtualHumanCharacter,
        customization: CharacterCustomization,
        room: VirtualRoom,
        pose: HumanoidPose,
        cameraPreset: CameraPreset,
        fixedCamera: Boolean,
        highlightedObjectId: String?,
    ) {
        activeCharacter = character
        activeCustomization = customization
        activeRoom = room
        activePose = pose
        activePreset = cameraPreset
        isFixedCamera = fixedCamera
        this.highlightedObjectId = highlightedObjectId
    }

    fun orbitCameraBy(deltaDeg: Float) {
        if (!isFixedCamera) {
            userOrbitOffsetDeg = (userOrbitOffsetDeg + deltaDeg).coerceIn(-85f, 85f)
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glClearColor(0.06f, 0.09f, 0.16f, 1f)

        val vs = """
            uniform mat4 uMVP;
            uniform mat4 uModel;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vNormal;
            void main() {
                vNormal = mat3(uModel) * aNormal;
                gl_Position = uMVP * vec4(aPosition, 1.0);
            }
        """.trimIndent()

        val fs = """
            precision mediump float;
            uniform vec4 uColor;
            uniform vec3 uLightDir;
            uniform float uAmbient;
            varying vec3 vNormal;
            void main() {
                vec3 n = normalize(vNormal);
                float diff = max(dot(n, normalize(uLightDir)), 0.0);
                float rim = 0.14 * (1.0 - max(n.z, 0.0));
                vec3 lit = uColor.rgb * (uAmbient + (1.0 - uAmbient) * diff) + vec3(0.08, 0.12, 0.14) * rim;
                gl_FragColor = vec4(clamp(lit, 0.0, 1.0), uColor.a);
            }
        """.trimIndent()

        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vShader)
            GLES20.glAttachShader(it, fShader)
            GLES20.glLinkProgram(it)
        }

        aPositionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        aNormalHandle = GLES20.glGetAttribLocation(program, "aNormal")
        uMvpHandle = GLES20.glGetUniformLocation(program, "uMVP")
        uModelHandle = GLES20.glGetUniformLocation(program, "uModel")
        uColorHandle = GLES20.glGetUniformLocation(program, "uColor")
        uLightDirHandle = GLES20.glGetUniformLocation(program, "uLightDir")
        uAmbientHandle = GLES20.glGetUniformLocation(program, "uAmbient")

        buildUnitCubeBuffer()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 42f, aspect, 0.1f, 35f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val room = activeRoom
        val character = activeCharacter
        val custom = activeCustomization
        val pose = activePose

        val wallColor = parseHex(room.wallColorHex)
        GLES20.glClearColor(wallColor[0] * 0.55f, wallColor[1] * 0.55f, wallColor[2] * 0.55f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        GLES20.glUseProgram(program)
        val ambientLevel = when (custom.graphicsQuality) {
            GraphicsQuality.ULTRA_LOW, GraphicsQuality.LOW -> 0.58f
            GraphicsQuality.MEDIUM -> 0.48f
            else -> 0.40f
        }
        GLES20.glUniform3f(uLightDirHandle, 0.55f, 0.85f, 0.65f)
        GLES20.glUniform1f(uAmbientHandle, ambientLevel)

        val targetYaw = activePreset.yawDeg + if (isFixedCamera) 0f else userOrbitOffsetDeg
        smoothCamYaw += (targetYaw - smoothCamYaw) * 0.12f
        smoothCamDist += (activePreset.distance - smoothCamDist) * 0.12f
        smoothCamHeight += (activePreset.height - smoothCamHeight) * 0.12f

        val yawRad = Math.toRadians(smoothCamYaw.toDouble())
        val lookAtX = pose.rootPosX * 0.65f
        val lookAtY = (pose.pelvisHeight + 0.36f).coerceIn(0.75f, 1.55f)
        val lookAtZ = pose.rootPosZ * 0.65f
        val eyeX = lookAtX + (kotlin.math.sin(yawRad) * smoothCamDist).toFloat()
        val eyeY = smoothCamHeight
        val eyeZ = lookAtZ + (kotlin.math.cos(yawRad) * smoothCamDist).toFloat()

        Matrix.setLookAtM(viewMatrix, 0, eyeX, eyeY, eyeZ, lookAtX, lookAtY, lookAtZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        cubeVertices.position(0)
        GLES20.glVertexAttribPointer(aPositionHandle, 3, GLES20.GL_FLOAT, false, 24, cubeVertices)
        GLES20.glEnableVertexAttribArray(aPositionHandle)
        cubeVertices.position(3)
        GLES20.glVertexAttribPointer(aNormalHandle, 3, GLES20.GL_FLOAT, false, 24, cubeVertices)
        GLES20.glEnableVertexAttribArray(aNormalHandle)

        // 1. Render 3D Room Architecture & Furniture
        renderRoom(room, custom.graphicsQuality)

        // 2. Render Articulated Full-Body Adult Female Virtual Human
        if (character != null) {
            renderVirtualHuman(character, custom, pose)
        }

        // FPS telemetry
        frameCounter++
        val nowNs = System.nanoTime()
        if (nowNs - fpsWindowStartNs >= 1_000_000_000L) {
            onFpsMeasured(frameCounter)
            frameCounter = 0
            fpsWindowStartNs = nowNs
        }
    }

    private fun renderRoom(room: VirtualRoom, quality: GraphicsQuality) {
        val floorCol = parseHex(room.floorColorHex)
        val wallCol = parseHex(room.wallColorHex)
        val accentCol = parseHex(room.accentColorHex)

        // Floor slab & accent rug
        drawBox(0f, -0.04f, 0f, 5.2f, 0.08f, 4.8f, floorCol)
        if (quality.ordinal >= GraphicsQuality.MEDIUM.ordinal) {
            drawBox(0f, 0.005f, 0.1f, 2.3f, 0.015f, 1.9f, blendColor(floorCol, accentCol, 0.25f))
        }
        // Back wall & side walls
        drawBox(0f, 1.4f, -2.1f, 5.2f, 2.8f, 0.12f, wallCol)
        drawBox(-2.55f, 1.4f, 0f, 0.12f, 2.8f, 4.8f, shadeColor(wallCol, 0.90f))
        drawBox(2.55f, 1.4f, 0f, 0.12f, 2.8f, 4.8f, shadeColor(wallCol, 0.90f))
        // Trim strip
        drawBox(0f, 2.65f, -2.02f, 5.0f, 0.08f, 0.06f, accentCol)

        room.objects.forEach { obj ->
            renderRoomObject(obj, obj.id == highlightedObjectId, accentCol)
        }
    }

    private fun renderRoomObject(obj: RoomObject, highlighted: Boolean, accentCol: FloatArray) {
        val base = parseHex(obj.colorHex)
        val col = if (highlighted) blendColor(base, accentCol, 0.45f) else base
        val p = obj.position
        val s = obj.size
        when (obj.shape) {
            PropShape.CHAIR -> {
                drawBox(p.x, p.y + s.y * 0.15f, p.z, s.x, 0.08f, s.z, col) // seat
                drawBox(p.x, p.y + s.y * 0.65f, p.z - s.z * 0.42f, s.x, s.y * 0.85f, 0.08f, shadeColor(col, 0.88f)) // backrest
                drawBox(p.x, p.y * 0.45f, p.z, 0.10f, p.y * 0.9f, 0.10f, floatArrayOf(0.2f, 0.22f, 0.26f, 1f)) // pedestal
            }
            PropShape.SOFA -> {
                drawBox(p.x, p.y, p.z, s.x, s.y * 0.52f, s.z, col)
                drawBox(p.x, p.y + s.y * 0.42f, p.z - s.z * 0.36f, s.x, s.y * 0.58f, 0.18f, shadeColor(col, 0.9f))
            }
            PropShape.LAPTOP -> {
                drawBox(p.x, p.y, p.z, s.x, 0.03f, s.z, col)
                drawBox(p.x, p.y + s.y * 0.55f, p.z - s.z * 0.42f, s.x, s.y, 0.03f, floatArrayOf(0.18f, 0.65f, 0.88f, 1f))
            }
            PropShape.WHITEBOARD, PropShape.SCREEN_DISPLAY -> {
                drawBox(p.x, p.y, p.z, s.x + 0.08f, s.y + 0.08f, s.z * 0.8f, floatArrayOf(0.15f, 0.18f, 0.24f, 1f))
                drawBox(p.x, p.y, p.z + 0.03f, s.x, s.y, s.z * 0.5f, col)
            }
            PropShape.DOOR -> {
                drawBox(p.x, p.y, p.z, s.x, s.y, s.z, col)
                drawBox(p.x + s.x * 0.32f, p.y, p.z + s.z * 0.65f, 0.06f, 0.06f, 0.06f, floatArrayOf(0.92f, 0.78f, 0.32f, 1f))
            }
            else -> drawBox(p.x, p.y, p.z, s.x, s.y, s.z, col)
        }
    }

    private fun renderVirtualHuman(
        character: VirtualHumanCharacter,
        custom: CharacterCustomization,
        pose: HumanoidPose,
    ) {
        val skin = parseHex(character.palette.skinToneHex)
        val suit = parseHex(
            if (custom.outfitMode == OutfitMode.PROFESSIONAL) character.palette.proSuitHex else character.palette.casualTopHex
        )
        val blouse = parseHex(character.palette.proBlouseHex)
        val bottom = parseHex(
            if (custom.outfitMode == OutfitMode.PROFESSIONAL) character.palette.proSuitHex else character.palette.casualBottomHex
        )
        val hair = parseHex(custom.hairColorHex)
        val eyeIris = parseHex(custom.eyeColorHex)
        val lipCol = blendColor(skin, floatArrayOf(0.72f, 0.28f, 0.32f, 1f), 0.55f)
        val shoeCol = floatArrayOf(0.12f, 0.12f, 0.15f, 1f)

        val rootMat = FloatArray(16)
        Matrix.setIdentityM(rootMat, 0)
        Matrix.translateM(rootMat, 0, pose.rootPosX, pose.rootPosY + pose.pelvisHeight, pose.rootPosZ)
        Matrix.rotateM(rootMat, 0, pose.rootYawDeg, 0f, 1f, 0f)

        // Pelvis
        drawLocalBox(rootMat, 0f, 0f, 0f, 0.27f, 0.13f, 0.17f, bottom)

        // Left Leg & Right Leg
        drawLeg(rootMat, -0.095f, pose.leftHipPitchDeg, pose.leftKneeBendDeg, bottom, skin, shoeCol)
        drawLeg(rootMat, 0.095f, pose.rightHipPitchDeg, pose.rightKneeBendDeg, bottom, skin, shoeCol)

        // Spine & Upper Torso
        val torsoMat = FloatArray(16)
        System.arraycopy(rootMat, 0, torsoMat, 0, 16)
        Matrix.translateM(torsoMat, 0, 0f, 0.08f, 0f)
        Matrix.rotateM(torsoMat, 0, pose.spineLeanDeg, 1f, 0f, 0f)
        Matrix.rotateM(torsoMat, 0, pose.chestTwistDeg, 0f, 1f, 0f)

        // Waist & Chest (tapered feminine silhouette + breathing expansion)
        drawLocalBox(torsoMat, 0f, 0.11f, 0f, 0.24f, 0.20f, 0.15f, suit)
        val breathScale = 1f + pose.breathingExpand * 1.8f
        drawLocalBox(torsoMat, 0f, 0.30f, 0.01f, 0.30f * breathScale, 0.22f, 0.17f * breathScale, suit)
        // Inner blouse lapel
        drawLocalBox(torsoMat, 0f, 0.31f, 0.075f, 0.10f, 0.19f, 0.04f, blouse)

        // Left & Right Arms + Hands + Fingers
        drawArm(
            torsoMat = torsoMat,
            sideSign = -1f,
            shPitch = pose.leftShoulderPitchDeg,
            shRoll = pose.leftShoulderRollDeg,
            elbowBend = pose.leftElbowBendDeg,
            wristAngle = pose.leftWristAngleDeg,
            fingerSpread = pose.leftFingerSpread,
            extendedFingers = 5,
            sleeveCol = suit,
            skinCol = skin,
            hasProp = false,
        )
        drawArm(
            torsoMat = torsoMat,
            sideSign = 1f,
            shPitch = pose.rightShoulderPitchDeg,
            shRoll = pose.rightShoulderRollDeg,
            elbowBend = pose.rightElbowBendDeg,
            wristAngle = pose.rightWristAngleDeg,
            fingerSpread = pose.rightFingerSpread,
            extendedFingers = pose.rightFingerExtendCount,
            sleeveCol = suit,
            skinCol = skin,
            hasProp = pose.heldObjectActive,
        )

        // Neck & Head
        val headMat = FloatArray(16)
        System.arraycopy(torsoMat, 0, headMat, 0, 16)
        Matrix.translateM(headMat, 0, 0f, 0.44f, 0f)
        Matrix.rotateM(headMat, 0, pose.neckPitchDeg, 1f, 0f, 0f)
        drawLocalBox(headMat, 0f, 0.04f, 0f, 0.085f, 0.10f, 0.085f, skin)

        Matrix.translateM(headMat, 0, 0f, 0.16f, 0f)
        Matrix.rotateM(headMat, 0, pose.headYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(headMat, 0, pose.headPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(headMat, 0, pose.headRollDeg, 0f, 0f, 1f)

        // Head Sculpt (Cranium + Lower Jaw)
        drawLocalBox(headMat, 0f, 0.02f, 0f, 0.17f, 0.19f, 0.18f, skin)
        val jawDrop = pose.jawOpenWeight * 0.028f
        drawLocalBox(headMat, 0f, -0.075f - jawDrop * 0.7f, 0.015f, 0.115f, 0.055f, 0.135f, skin)

        // Eyes, Brows & Eyelid Blink
        val scleraCol = floatArrayOf(0.96f, 0.97f, 0.99f, 1f)
        val eyeScaleY = (1f - pose.blinkClosed * 0.88f).coerceAtLeast(0.12f)
        val eyeOffX = (pose.eyeYawDeg / 35f).coerceIn(-0.01f, 0.01f)
        val eyeOffY = (pose.eyePitchDeg / 45f).coerceIn(-0.008f, 0.008f)
        for (side in listOf(-1f, 1f)) {
            val ex = side * 0.042f
            drawLocalBox(headMat, ex, 0.025f, 0.086f, 0.036f, 0.022f * eyeScaleY, 0.015f, scleraCol)
            if (pose.blinkClosed < 0.75f) {
                drawLocalBox(headMat, ex + eyeOffX, 0.025f + eyeOffY, 0.094f, 0.018f, 0.018f * eyeScaleY, 0.01f, eyeIris)
            }
            val browY = 0.052f + pose.browLiftWeight * 0.012f - pose.browFurrowWeight * 0.009f
            drawLocalBox(headMat, ex, browY, 0.092f, 0.042f, 0.009f, 0.012f, hair)
        }

        // Nose & Mouth / Lips synced to LipSyncEngine
        drawLocalBox(headMat, 0f, -0.005f, 0.096f, 0.018f, 0.032f, 0.022f, shadeColor(skin, 0.92f))
        val mouthWidth = 0.042f + pose.lipWidthWeight * 0.022f + (pose.smileWeight.coerceAtLeast(0f) * 0.016f) - (pose.lipRoundWeight * 0.018f)
        val mouthHeight = 0.010f + pose.jawOpenWeight * 0.028f
        if (pose.jawOpenWeight > 0.08f) {
            drawLocalBox(headMat, 0f, -0.042f - jawDrop * 0.35f, 0.090f, mouthWidth * 0.85f, mouthHeight, 0.012f, floatArrayOf(0.18f, 0.06f, 0.08f, 1f))
        }
        drawLocalBox(headMat, 0f, -0.035f + pose.smileWeight * 0.005f, 0.093f, mouthWidth, 0.009f, 0.012f, lipCol)
        drawLocalBox(headMat, 0f, -0.048f - jawDrop * 0.8f, 0.092f, mouthWidth * 0.92f, 0.010f, 0.012f, lipCol)

        // Hairstyle Geometry + Dynamic Sway
        drawLocalBox(headMat, 0f, 0.095f, -0.01f, 0.19f, 0.065f, 0.20f, hair)
        val hairSwayMat = FloatArray(16)
        System.arraycopy(headMat, 0, hairSwayMat, 0, 16)
        Matrix.rotateM(hairSwayMat, 0, pose.hairSwayDeg, 0f, 0f, 1f)
        when (custom.hairstyle) {
            HairstyleOption.LAYERED_BOB -> {
                drawLocalBox(hairSwayMat, -0.085f, -0.01f, -0.01f, 0.035f, 0.18f, 0.16f, hair)
                drawLocalBox(hairSwayMat, 0.085f, -0.01f, -0.01f, 0.035f, 0.18f, 0.16f, hair)
                drawLocalBox(hairSwayMat, 0f, -0.02f, -0.095f, 0.185f, 0.20f, 0.045f, hair)
            }
            HairstyleOption.SHOULDER_WAVES -> {
                drawLocalBox(hairSwayMat, -0.09f, -0.05f, -0.02f, 0.04f, 0.28f, 0.15f, hair)
                drawLocalBox(hairSwayMat, 0.09f, -0.05f, -0.02f, 0.04f, 0.28f, 0.15f, hair)
                drawLocalBox(hairSwayMat, 0f, -0.06f, -0.095f, 0.19f, 0.30f, 0.05f, hair)
            }
            HairstyleOption.LOW_CHIGNON -> {
                drawLocalBox(headMat, 0f, 0.01f, -0.105f, 0.095f, 0.095f, 0.075f, hair)
            }
            HairstyleOption.HIGH_PONYTAIL -> {
                drawLocalBox(hairSwayMat, 0f, 0.05f, -0.125f, 0.075f, 0.24f, 0.075f, hair)
            }
        }
    }

    private fun drawLeg(
        rootMat: FloatArray,
        offsetX: Float,
        hipPitch: Float,
        kneeBend: Float,
        trouserCol: FloatArray,
        skinCol: FloatArray,
        shoeCol: FloatArray,
    ) {
        val hipMat = FloatArray(16)
        System.arraycopy(rootMat, 0, hipMat, 0, 16)
        Matrix.translateM(hipMat, 0, offsetX, -0.05f, 0f)
        Matrix.rotateM(hipMat, 0, hipPitch, 1f, 0f, 0f)
        drawLocalBox(hipMat, 0f, -0.20f, 0f, 0.11f, 0.38f, 0.115f, trouserCol)

        val kneeMat = FloatArray(16)
        System.arraycopy(hipMat, 0, kneeMat, 0, 16)
        Matrix.translateM(kneeMat, 0, 0f, -0.40f, 0f)
        Matrix.rotateM(kneeMat, 0, kneeBend, 1f, 0f, 0f)
        drawLocalBox(kneeMat, 0f, -0.19f, 0f, 0.088f, 0.36f, 0.092f, trouserCol)
        drawLocalBox(kneeMat, 0f, -0.39f, 0.03f, 0.085f, 0.06f, 0.16f, shoeCol)
    }

    private fun drawArm(
        torsoMat: FloatArray,
        sideSign: Float,
        shPitch: Float,
        shRoll: Float,
        elbowBend: Float,
        wristAngle: Float,
        fingerSpread: Float,
        extendedFingers: Int,
        sleeveCol: FloatArray,
        skinCol: FloatArray,
        hasProp: Boolean,
    ) {
        val shMat = FloatArray(16)
        System.arraycopy(torsoMat, 0, shMat, 0, 16)
        Matrix.translateM(shMat, 0, sideSign * 0.185f, 0.37f, 0f)
        Matrix.rotateM(shMat, 0, -shPitch, 1f, 0f, 0f)
        Matrix.rotateM(shMat, 0, shRoll, 0f, 0f, 1f)
        drawLocalBox(shMat, 0f, -0.13f, 0f, 0.078f, 0.25f, 0.078f, sleeveCol)

        val elMat = FloatArray(16)
        System.arraycopy(shMat, 0, elMat, 0, 16)
        Matrix.translateM(elMat, 0, 0f, -0.26f, 0f)
        Matrix.rotateM(elMat, 0, -elbowBend, 1f, 0f, 0f)
        drawLocalBox(elMat, 0f, -0.115f, 0f, 0.066f, 0.22f, 0.066f, skinCol)

        val handMat = FloatArray(16)
        System.arraycopy(elMat, 0, handMat, 0, 16)
        Matrix.translateM(handMat, 0, 0f, -0.24f, 0f)
        Matrix.rotateM(handMat, 0, wristAngle, 0f, 0f, 1f)
        drawLocalBox(handMat, 0f, -0.035f, 0f, 0.056f, 0.068f, 0.025f, skinCol)

        // Articulated fingers for counting (1-3), pointing, and open-palm clarity
        for (i in 0 until 4) {
            val isExtended = i < extendedFingers
            val fx = (-0.018f + i * 0.012f) * (1f + fingerSpread * 0.45f)
            val fy = if (isExtended) -0.088f else -0.055f
            val fLen = if (isExtended) 0.044f else 0.020f
            drawLocalBox(handMat, fx, fy, if (isExtended) 0f else 0.015f, 0.009f, fLen, 0.009f, skinCol)
        }
        // Thumb
        drawLocalBox(handMat, -sideSign * 0.034f, -0.04f, 0.01f, 0.012f, 0.032f, 0.012f, skinCol)

        if (hasProp) {
            drawLocalBox(handMat, 0f, -0.05f, 0.055f, 0.09f, 0.12f, 0.07f, floatArrayOf(0.95f, 0.65f, 0.15f, 1f))
        }
    }

    private fun drawBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, color: FloatArray) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, cx, cy, cz)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelHandle, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniform4fv(uColorHandle, 1, color, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cubeVertexCount)
    }

    private fun drawLocalBox(
        parentMat: FloatArray,
        cx: Float,
        cy: Float,
        cz: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        color: FloatArray,
    ) {
        System.arraycopy(parentMat, 0, modelMatrix, 0, 16)
        Matrix.translateM(modelMatrix, 0, cx, cy, cz)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelHandle, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniform4fv(uColorHandle, 1, color, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cubeVertexCount)
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    private fun parseHex(hex: String): FloatArray {
        val c = try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            Color.GRAY
        }
        return floatArrayOf(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f, 1f)
    }

    private fun shadeColor(c: FloatArray, factor: Float): FloatArray =
        floatArrayOf(c[0] * factor, c[1] * factor, c[2] * factor, 1f)

    private fun blendColor(a: FloatArray, b: FloatArray, t: Float): FloatArray =
        floatArrayOf(
            a[0] + (b[0] - a[0]) * t,
            a[1] + (b[1] - a[1]) * t,
            a[2] + (b[2] - a[2]) * t,
            1f,
        )

    private fun buildUnitCubeBuffer() {
        val data = floatArrayOf(
            // Front (+Z)
            -0.5f, -0.5f,  0.5f, 0f, 0f, 1f,   0.5f, -0.5f,  0.5f, 0f, 0f, 1f,   0.5f,  0.5f,  0.5f, 0f, 0f, 1f,
            -0.5f, -0.5f,  0.5f, 0f, 0f, 1f,   0.5f,  0.5f,  0.5f, 0f, 0f, 1f,  -0.5f,  0.5f,  0.5f, 0f, 0f, 1f,
            // Back (-Z)
            -0.5f, -0.5f, -0.5f, 0f, 0f, -1f,  0.5f,  0.5f, -0.5f, 0f, 0f, -1f,  0.5f, -0.5f, -0.5f, 0f, 0f, -1f,
            -0.5f, -0.5f, -0.5f, 0f, 0f, -1f, -0.5f,  0.5f, -0.5f, 0f, 0f, -1f,  0.5f,  0.5f, -0.5f, 0f, 0f, -1f,
            // Left (-X)
            -0.5f, -0.5f, -0.5f, -1f, 0f, 0f, -0.5f, -0.5f,  0.5f, -1f, 0f, 0f, -0.5f,  0.5f,  0.5f, -1f, 0f, 0f,
            -0.5f, -0.5f, -0.5f, -1f, 0f, 0f, -0.5f,  0.5f,  0.5f, -1f, 0f, 0f, -0.5f,  0.5f, -0.5f, -1f, 0f, 0f,
            // Right (+X)
            0.5f, -0.5f, -0.5f,  1f, 0f, 0f,  0.5f,  0.5f,  0.5f,  1f, 0f, 0f,  0.5f, -0.5f,  0.5f,  1f, 0f, 0f,
            0.5f, -0.5f, -0.5f,  1f, 0f, 0f,  0.5f,  0.5f, -0.5f,  1f, 0f, 0f,  0.5f,  0.5f,  0.5f,  1f, 0f, 0f,
            // Top (+Y)
            -0.5f,  0.5f, -0.5f, 0f, 1f, 0f, -0.5f,  0.5f,  0.5f, 0f, 1f, 0f,   0.5f,  0.5f,  0.5f, 0f, 1f, 0f,
            -0.5f,  0.5f, -0.5f, 0f, 1f, 0f,  0.5f,  0.5f,  0.5f, 0f, 1f, 0f,   0.5f,  0.5f, -0.5f, 0f, 1f, 0f,
            // Bottom (-Y)
            -0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 0.5f, -0.5f,  0.5f, 0f, -1f, 0f, -0.5f, -0.5f,  0.5f, 0f, -1f, 0f,
            -0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 0.5f, -0.5f, -0.5f, 0f, -1f, 0f,  0.5f, -0.5f,  0.5f, 0f, -1f, 0f,
        )
        cubeVertexCount = data.size / 6
        cubeVertices = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }
    }
}
