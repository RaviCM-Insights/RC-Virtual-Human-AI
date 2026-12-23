package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.VirtualHumanViewModel
import com.example.virtualhuman.model.SimulatedEmotion

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlCenterScreen(
    viewModel: VirtualHumanViewModel,
    onJumpToStage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()

    val manualActions = listOf(
        "walk" to "Walk",
        "sit" to "Sit",
        "stand" to "Stand",
        "greet" to "Greet",
        "smile" to "Smile",
        "think" to "Think",
        "listen" to "Listen",
        "present" to "Present",
        "read" to "Read/Pick",
        "recover" to "Safe Recover",
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Virtual Human Control Center", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Real-time telemetry, engine diagnostics, and manual behavioral triggers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Real-Time Diagnostics Readout
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Live Telemetry", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TelemetryRow("Active Character", telemetry.characterName)
                    TelemetryRow("Emotion Blend", telemetry.activeEmotion)
                    TelemetryRow("Behavior Intent", telemetry.activeBehavior)
                    TelemetryRow("Animation State", telemetry.animationState)
                    TelemetryRow("Current 3D Room", telemetry.currentRoom)
                    TelemetryRow("Navigation Target", telemetry.navTarget)
                    TelemetryRow("Hand Gesture", telemetry.gestureState)
                    TelemetryRow("Voice / TTS", telemetry.ttsStatus)
                    TelemetryRow("Lip-Sync Mode", "${telemetry.lipSyncMode} (${telemetry.audioLipDelayMs}ms)")
                    TelemetryRow("Firebase AI", telemetry.aiConnectionStatus)
                    TelemetryRow("Speech Recognition", telemetry.speechRecognitionStatus)
                    TelemetryRow("Performance", "${telemetry.fpsEstimate} FPS • ${telemetry.memoryUsageMb} MB • ${telemetry.responseLatencyMs}ms")
                }
            }
        }

        // Manual Action Triggers
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Manual Action Test Buttons", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        manualActions.forEach { (key, label) ->
                            Button(
                                onClick = {
                                    viewModel.triggerManualTestAction(key)
                                    onJumpToStage()
                                },
                                modifier = Modifier.testTag("control_action_$key"),
                            ) {
                                Text(label)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { viewModel.interruptSpeech() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Trigger Immediate Interruption / Listening Recovery")
                    }
                }
            }
        }

        // All 16 Simulated Emotion Previews
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Test All 16 Simulated Emotions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SimulatedEmotion.entries.forEach { emotion ->
                            AssistChip(
                                onClick = {
                                    viewModel.triggerEmotionPreview(emotion)
                                    onJumpToStage()
                                },
                                label = { Text(emotion.label) },
                                modifier = Modifier.testTag("emotion_chip_${emotion.name.lowercase()}"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryRow(label: String, value: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = MaterialTheme.shapes.extraSmall,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}
