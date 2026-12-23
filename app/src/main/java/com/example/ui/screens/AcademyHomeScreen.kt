package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.TranscriptMessage
import com.example.viewmodel.VirtualHumanViewModel
import com.example.virtualhuman.model.AcademyLanguage
import com.example.virtualhuman.model.CameraPreset
import com.example.virtualhuman.model.GraphicsQuality
import com.example.virtualhuman.model.LearningMode
import com.example.virtualhuman.render.VirtualHumanGLSurfaceView

@Composable
fun AcademyHomeScreen(
    viewModel: VirtualHumanViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val character by viewModel.selectedCharacter.collectAsStateWithLifecycle()
    val customization by viewModel.customization.collectAsStateWithLifecycle()
    val room by viewModel.currentRoom.collectAsStateWithLifecycle()
    val navStatus by viewModel.navigationStatus.collectAsStateWithLifecycle()
    val pose by viewModel.poseState.collectAsStateWithLifecycle()
    val expression by viewModel.expressionState.collectAsStateWithLifecycle()
    val timeline by viewModel.timelineSnapshot.collectAsStateWithLifecycle()
    val cameraPreset by viewModel.cameraPreset.collectAsStateWithLifecycle()
    val fixedCamera by viewModel.fixedCameraEnabled.collectAsStateWithLifecycle()
    val slowMotion by viewModel.slowMotionEnabled.collectAsStateWithLifecycle()
    val language by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val mode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val transcript by viewModel.transcript.collectAsStateWithLifecycle()
    val isAiBusy by viewModel.isAiBusy.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val isVoiceListening by viewModel.isVoiceListening.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var inputDraft by remember { mutableStateOf("") }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceInput()
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp

        val stagePanel: @Composable (Modifier) -> Unit = { stageMod ->
            Card(
                modifier = stageMod,
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isWide) 420.dp else 300.dp)
                            .background(Color(0xFF0A101D)),
                    ) {
                        if (customization.graphicsQuality == GraphicsQuality.ULTRA_LOW) {
                            // Low-memory / Ultra-Low Static Portrait Fallback
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Image(
                                    painter = painterResource(id = character.portraitResId),
                                    contentDescription = "${character.name} portrait",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(140.dp)
                                        .clip(CircleShape),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "${character.name} — Ultra Low Mode",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = "Room: ${room.name}\nEmotion: ${expression.subtleBlendSummary}\nState: ${telemetry.animationState}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFCBD5E1),
                                    )
                                }
                            }
                        } else {
                            AndroidView(
                                factory = { ctx ->
                                    VirtualHumanGLSurfaceView(
                                        context = ctx,
                                        onTapNormalized = { nx, ny -> viewModel.onStageTapNormalized(nx, ny) },
                                        onFpsMeasured = { fps -> viewModel.reportRendererFps(fps) },
                                    )
                                },
                                update = { glView ->
                                    glView.updateSceneState(
                                        character = character,
                                        customization = customization,
                                        room = room,
                                        pose = pose,
                                        cameraPreset = cameraPreset,
                                        fixedCamera = fixedCamera,
                                        highlightedObjectId = navStatus.activeObjectId,
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("virtual_human_3d_stage"),
                            )
                        }

                        // Top Stage Status Overlay
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${character.name} • ${room.name}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${expression.subtleBlendSummary} | ${telemetry.animationState}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF5EEAD4),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { viewModel.toggleFixedCamera(!fixedCamera) },
                                    modifier = Modifier.testTag("toggle_fixed_camera"),
                                ) {
                                    Icon(
                                        imageVector = if (fixedCamera) Icons.Default.Lock else Icons.Default.LockOpen,
                                        contentDescription = if (fixedCamera) "Unlock camera orbit" else "Lock camera preset",
                                        tint = Color.White,
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.toggleSlowMotion(!slowMotion) },
                                    modifier = Modifier.testTag("toggle_slow_motion"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SlowMotionVideo,
                                        contentDescription = "Toggle slow motion animation",
                                        tint = if (slowMotion) Color(0xFFFBBF24) else Color.White,
                                    )
                                }
                            }
                        }

                        // Subtitle & Interrupt Overlay at Bottom of 3D Stage
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                    )
                                )
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (timeline.activeSubtitle.isNotBlank()) {
                                Surface(
                                    color = Color(0xCC0F172A),
                                    shape = MaterialTheme.shapes.small,
                                ) {
                                    Text(
                                        text = timeline.activeSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Drag to orbit • Tap 3D object to interact",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1),
                                )
                                Button(
                                    onClick = { viewModel.interruptSpeech() },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary,
                                    ),
                                    modifier = Modifier.testTag("interrupt_avatar_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.StopCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Interrupt", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    // Camera Presets Row
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(end = 4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = "Camera presets",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        items(CameraPreset.entries) { preset ->
                            FilterChip(
                                selected = preset == cameraPreset,
                                onClick = { viewModel.setCameraPreset(preset) },
                                label = { Text(preset.label, style = MaterialTheme.typography.labelMedium) },
                            )
                        }
                    }

                    // Interactive Room Objects Row
                    LazyRow(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(room.objects) { obj ->
                            AssistChip(
                                onClick = { viewModel.interactWithRoomObject(obj) },
                                label = {
                                    val actionVerb = when {
                                        obj.isSittable -> "Sit: "
                                        obj.isPickable -> "Pick: "
                                        obj.isDoor -> "Door: "
                                        else -> "Go: "
                                    }
                                    Text("$actionVerb${obj.label}")
                                },
                            )
                        }
                    }
                }
            }
        }

        val coachingPanel: @Composable (Modifier) -> Unit = { chatMod ->
            Column(
                modifier = chatMod,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Mode & Language Selectors
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AcademyLanguage.entries) { lang ->
                        FilterChip(
                            selected = lang == language,
                            onClick = { viewModel.selectLanguage(lang) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Translate,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("${lang.displayName} (${lang.nativeLabel})") },
                            modifier = Modifier.testTag("lang_chip_${lang.name.lowercase()}"),
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LearningMode.entries) { m ->
                        FilterChip(
                            selected = m == mode,
                            onClick = { viewModel.selectLearningMode(m) },
                            label = { Text(m.label) },
                        )
                    }
                }

                if (statusBanner != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small,
                        onClick = { viewModel.clearBanner() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = statusBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "Dismiss",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }

                if (aiError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "AI Service Notice: $aiError",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                // Quick Prompt Suggestions
                val quickPrompts = remember(mode, language) {
                    when (language) {
                        AcademyLanguage.MARATHI -> listOf(
                            "नमस्कार, मला आत्मविश्वासाने संवाद सराव करायचा आहे.",
                            "माझ्या मुलाखतीच्या उत्तरावर अभिप्राय द्या.",
                            "सादर करताना हातवारे कसे वापरावेत ते दाखवा.",
                        )
                        AcademyLanguage.HINDI -> listOf(
                            "नमस्ते, मैं आत्मविश्वास से बोलने का अभ्यास करना चाहता हूँ।",
                            "इंटरव्यू के लिए तीन मुख्य सुझाव बताइए।",
                            "प्रस्तुति के समय सही बॉडी लैंग्वेज दिखाइए।",
                        )
                        AcademyLanguage.ENGLISH -> listOf(
                            "Hello ${character.name}, let's practice an executive 3-point introduction.",
                            "Ask me a challenging interview question and critique my pacing.",
                            "Demonstrate open-palm gestures and explain why they build clarity.",
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickPrompts) { prompt ->
                        AssistChip(
                            onClick = { viewModel.sendUserMessage(prompt) },
                            label = {
                                Text(
                                    text = prompt,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(200.dp),
                                )
                            },
                        )
                    }
                }

                // Transcript Feed
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .height(if (isWide) 320.dp else 230.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(transcript, key = { it.id }) { msg ->
                            TranscriptBubble(msg)
                        }
                        if (isAiBusy) {
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = "${character.name} is thinking...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                if (partialTranscript.isNotBlank()) {
                    Text(
                        text = "Hearing: $partialTranscript",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                // Composer Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            if (isVoiceListening) {
                                viewModel.stopVoiceInput()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    viewModel.startVoiceInput()
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mic_voice_button"),
                    ) {
                        Icon(
                            imageVector = if (isVoiceListening) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = if (isVoiceListening) "Stop voice input" else "Speak to mentor",
                            tint = if (isVoiceListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                    }

                    OutlinedTextField(
                        value = inputDraft,
                        onValueChange = { inputDraft = it },
                        placeholder = { Text("Practice speaking or ask ${character.name}...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_field"),
                    )

                    FilledTonalIconButton(
                        onClick = {
                            val toSend = inputDraft.trim()
                            if (toSend.isNotBlank()) {
                                inputDraft = ""
                                viewModel.sendUserMessage(toSend)
                            }
                        },
                        enabled = inputDraft.isNotBlank() && !isAiBusy,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("send_message_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                        )
                    }
                }
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                stagePanel(Modifier.weight(1.1f))
                coachingPanel(Modifier.weight(1f))
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item { stagePanel(Modifier.fillMaxWidth()) }
                item { coachingPanel(Modifier.fillMaxWidth()) }
            }
        }
    }
}

@Composable
private fun TranscriptBubble(msg: TranscriptMessage) {
    val bg = if (msg.isUser) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = if (msg.isUser) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = bg,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = msg.senderName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
                if (msg.emotionLabel != null || msg.gestureLabel != null) {
                    Text(
                        text = listOfNotNull(msg.emotionLabel, msg.gestureLabel).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(
                text = msg.text,
                style = MaterialTheme.typography.bodyMedium,
                color = fg,
            )
            if (!msg.coachingTip.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.PanTool,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = "Tip: ${msg.coachingTip}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}
