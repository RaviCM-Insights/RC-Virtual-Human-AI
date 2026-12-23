package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.VirtualHumanViewModel
import com.example.virtualhuman.posture.BodyLanguageAcademyCatalog
import com.example.virtualhuman.posture.PostureCoachAnalyzer
import java.util.concurrent.Executors

@Composable
fun BodyLanguageLabScreen(
    viewModel: VirtualHumanViewModel,
    onJumpToStage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentStepIndex by viewModel.bodyLanguageStepIndex.collectAsStateWithLifecycle()
    val metrics by viewModel.postureMetrics.collectAsStateWithLifecycle()
    val currentStep = remember(currentStepIndex) {
        BodyLanguageAcademyCatalog.steps.firstOrNull { it.stepIndex == currentStepIndex }
            ?: BodyLanguageAcademyCatalog.steps.first()
    }

    var cameraEnabled by remember { mutableStateOf(false) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var selfCheckConfidence by remember { mutableFloatStateOf(84f) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        cameraEnabled = granted
        if (!granted) {
            cameraError = "Camera permission declined. Use the Accessible Self-Practice check below."
        } else {
            cameraError = null
        }
    }

    val analyzer = remember {
        PostureCoachAnalyzer { observed ->
            viewModel.updatePostureMetrics(observed)
        }
    }
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            analyzer.close()
            executor.shutdown()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Body Language Academy",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "8-step interactive demonstration + observable posture feedback (no unsupported emotion or lie claims).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 8 Step Selector Pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BodyLanguageAcademyCatalog.steps, key = { it.stepIndex }) { step ->
                    FilterChip(
                        selected = step.stepIndex == currentStep.stepIndex,
                        onClick = { viewModel.selectBodyLanguageStep(step) },
                        label = { Text("${step.stepIndex}. ${step.stageName}") },
                        modifier = Modifier.testTag("body_step_${step.stepIndex}"),
                    )
                }
            }
        }

        // Active Step Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = currentStep.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = currentStep.instruction,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            text = "Demo Cue: \"${currentStep.spokenDemoLine}\"",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                viewModel.selectBodyLanguageStep(currentStep)
                                onJumpToStage()
                            },
                            modifier = Modifier.testTag("play_body_demo_button"),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Demonstrate in 3D")
                        }
                        if (currentStep.stepIndex < BodyLanguageAcademyCatalog.steps.size) {
                            OutlinedButton(
                                onClick = {
                                    val next = BodyLanguageAcademyCatalog.steps[currentStep.stepIndex]
                                    viewModel.selectBodyLanguageStep(next)
                                },
                            ) {
                                Text("Next Step")
                            }
                        }
                    }
                }
            }
        }

        // Optional CameraX + ML Kit Pose Coaching
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Webcam Posture Coach (Optional)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Measures shoulder level, head alignment & gesture visibility on-device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (cameraEnabled) {
                                    cameraEnabled = false
                                } else if (hasCameraPermission) {
                                    cameraEnabled = true
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier.testTag("toggle_camera_posture_button"),
                        ) {
                            Icon(
                                imageVector = if (cameraEnabled) Icons.Default.VideocamOff else Icons.Default.Videocam,
                                contentDescription = null,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (cameraEnabled) "Stop" else "Enable")
                        }
                    }

                    if (cameraError != null) {
                        Text(
                            text = cameraError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }

                    if (cameraEnabled && hasCameraPermission) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    try {
                                        val cameraProvider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        val analysis = ImageAnalysis.Builder()
                                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                            .build()
                                            .also { it.setAnalyzer(executor, analyzer) }
                                        cameraProvider.unbindAll()
                                        cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_FRONT_CAMERA,
                                            preview,
                                            analysis,
                                        )
                                    } catch (e: Exception) {
                                        cameraError = "Camera preview unavailable on this device (${e.localizedMessage})."
                                        cameraEnabled = false
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                        )

                        PostureBar("Shoulder Alignment", metrics.shoulderAlignmentScore)
                        PostureBar("Head Framing", metrics.headFramingScore)
                        PostureBar("Torso Openness", metrics.torsoOpennessScore)
                        PostureBar("Gesture Visibility", metrics.gestureVisibilityScore)

                        Text(
                            text = metrics.coachingCue,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        // No-Camera Accessible Practice Mode
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccessibilityNew,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "Accessible Self-Check Practice (No Camera Needed)",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }
                                Text(
                                    text = "Check shoulders back, chin level, hands above waist, and rate your posture control: ${selfCheckConfidence.toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Slider(
                                    value = selfCheckConfidence,
                                    onValueChange = { selfCheckConfidence = it },
                                    valueRange = 50f..100f,
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.recordBodyLanguageAssessment(
                                cameraUsed = cameraEnabled && metrics.poseDetected,
                                manualSelfCheckScore = selfCheckConfidence.toInt(),
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_posture_assessment_button"),
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Step 8 Assessment to Progress")
                    }
                }
            }
        }
    }
}

@Composable
private fun PostureBar(label: String, score: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("$score/100", style = MaterialTheme.typography.labelSmall)
        }
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
