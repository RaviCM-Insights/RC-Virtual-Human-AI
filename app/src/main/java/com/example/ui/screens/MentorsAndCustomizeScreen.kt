package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.FirestoreFeedState
import com.example.viewmodel.VirtualHumanViewModel
import com.example.virtualhuman.model.GraphicsQuality
import com.example.virtualhuman.model.HairstyleOption
import com.example.virtualhuman.model.OutfitMode
import com.example.virtualhuman.model.VirtualHumanCatalog

@Composable
fun MentorsAndCustomizeScreen(
    viewModel: VirtualHumanViewModel,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedCharacter by viewModel.selectedCharacter.collectAsStateWithLifecycle()
    val customization by viewModel.customization.collectAsStateWithLifecycle()
    val memoriesFeed by viewModel.memoriesFeed.collectAsStateWithLifecycle()
    val sessionsFeed by viewModel.sessionsFeed.collectAsStateWithLifecycle()
    val displayName by viewModel.displayName.collectAsStateWithLifecycle()

    var pendingResetCharId by remember { mutableStateOf<String?>(null) }

    if (pendingResetCharId != null) {
        val targetMentor = VirtualHumanCatalog.findById(pendingResetCharId)
        AlertDialog(
            onDismissRequest = { pendingResetCharId = null },
            title = { Text("Reset ${targetMentor.name} Memory?") },
            text = { Text("This removes your saved practice summary and topic history for ${targetMentor.name}. Your session scores remain intact.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetMemoryForCharacter(targetMentor.id)
                        pendingResetCharId = null
                    },
                ) {
                    Text("Reset Memory")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingResetCharId = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mentors, Style & Progress",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = "Signed in as $displayName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sign Out")
                }
            }
        }

        // Character Roster
        items(VirtualHumanCatalog.characters, key = { it.id }) { mentor ->
            val isSelected = mentor.id == selectedCharacter.id
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Image(
                        painter = painterResource(id = mentor.portraitResId),
                        contentDescription = "${mentor.name} portrait",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(mentor.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(mentor.roleTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        Text(mentor.specialty, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = { viewModel.selectCharacter(mentor.id) },
                        modifier = Modifier.testTag("select_mentor_${mentor.id}"),
                    ) {
                        Text(if (isSelected) "Active" else "Select")
                    }
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        text = VirtualHumanCatalog.EDUCATIONAL_SIMULATION_NOTICE,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        // Appearance, Voice & Quality Customization
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Appearance, Voice & 3D Quality", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Text("Outfit Mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutfitMode.entries.forEach { outfit ->
                            FilterChip(
                                selected = customization.outfitMode == outfit,
                                onClick = { viewModel.updateCustomization { it.copy(outfitMode = outfit) } },
                                label = { Text(outfit.label) },
                            )
                        }
                    }

                    Text("Hairstyle", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(HairstyleOption.entries) { style ->
                            FilterChip(
                                selected = customization.hairstyle == style,
                                onClick = { viewModel.updateCustomization { it.copy(hairstyle = style) } },
                                label = { Text(style.label) },
                            )
                        }
                    }

                    Text("Hair & Eye Color", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(VirtualHumanCatalog.hairColors) { (name, hex) ->
                            val parsed = Color(android.graphics.Color.parseColor(hex))
                            val active = customization.hairColorHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(parsed)
                                    .border(
                                        width = if (active) 3.dp else 1.dp,
                                        color = if (active) MaterialTheme.colorScheme.primary else Color.Gray,
                                        shape = CircleShape,
                                    )
                                    .clickable { viewModel.updateCustomization { it.copy(hairColorHex = hex) } },
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VirtualHumanCatalog.eyeColors) { (name, hex) ->
                            FilterChip(
                                selected = customization.eyeColorHex.equals(hex, ignoreCase = true),
                                onClick = { viewModel.updateCustomization { it.copy(eyeColorHex = hex) } },
                                label = { Text("Eyes: $name") },
                            )
                        }
                    }

                    Text("Speaking Speed: ${String.format("%.2fx", customization.speakingSpeed)}", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = customization.speakingSpeed,
                        onValueChange = { v -> viewModel.updateCustomization { it.copy(speakingSpeed = v) } },
                        valueRange = 0.7f..1.35f,
                    )

                    Text("Gesture Intensity: ${String.format("%.2fx", customization.gestureIntensity)}", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = customization.gestureIntensity,
                        onValueChange = { v -> viewModel.updateCustomization { it.copy(gestureIntensity = v) } },
                        valueRange = 0.4f..1.4f,
                    )

                    Text("Expression Intensity: ${String.format("%.2fx", customization.expressionIntensity)}", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = customization.expressionIntensity,
                        onValueChange = { v -> viewModel.updateCustomization { it.copy(expressionIntensity = v) } },
                        valueRange = 0.4f..1.25f,
                    )

                    Text("3D Graphics Quality", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(GraphicsQuality.entries) { q ->
                            FilterChip(
                                selected = customization.graphicsQuality == q,
                                onClick = { viewModel.updateCustomization { it.copy(graphicsQuality = q) } },
                                label = { Text(q.label) },
                                modifier = Modifier.testTag("quality_${q.name.lowercase()}"),
                            )
                        }
                    }
                }
            }
        }

        // Character Memory Section (User-Controlled & Resettable)
        item {
            Text("Mentor Learning Memory", style = MaterialTheme.typography.titleLarge)
        }
        when (val memState = memoriesFeed) {
            is FirestoreFeedState.Loading -> item { CircularProgressIndicator(modifier = Modifier.size(24.dp)) }
            is FirestoreFeedState.Error -> item {
                Text(memState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            is FirestoreFeedState.Success -> {
                if (memState.data.isEmpty()) {
                    item {
                        Text(
                            text = "No saved mentor memories yet. Start a conversation to build personalized coaching continuity.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(memState.data, key = { it.characterId }) { mem ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "${VirtualHumanCatalog.findById(mem.characterId).name} • ${mem.interactionCount} turns",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(mem.summary, style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(
                                    onClick = { pendingResetCharId = mem.characterId },
                                    modifier = Modifier.testTag("reset_memory_${mem.characterId}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Reset memory for ${mem.characterId}",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Session History Section
        item {
            Text("Recent Assessment & Progress Log", style = MaterialTheme.typography.titleLarge)
        }
        when (val sessState = sessionsFeed) {
            is FirestoreFeedState.Loading -> item { CircularProgressIndicator(modifier = Modifier.size(24.dp)) }
            is FirestoreFeedState.Error -> item {
                Text(sessState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            is FirestoreFeedState.Success -> {
                if (sessState.data.isEmpty()) {
                    item {
                        Text(
                            text = "Complete a Body Language Lab assessment to record your progress dashboard.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(sessState.data, key = { it.id }) { s ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(s.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${s.overallScore}/100",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(s.feedbackSummary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
