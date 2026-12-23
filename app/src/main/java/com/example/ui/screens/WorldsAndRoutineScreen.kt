package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.VirtualHumanViewModel
import com.example.virtualhuman.world.DailyScheduleCatalog
import com.example.virtualhuman.world.EnvironmentCategory
import com.example.virtualhuman.world.VirtualWorldCatalog

@Composable
fun WorldsAndRoutineScreen(
    viewModel: VirtualHumanViewModel,
    onJumpToStage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentRoom by viewModel.currentRoom.collectAsStateWithLifecycle()
    val routineEnabled by viewModel.routineEnabled.collectAsStateWithLifecycle()
    val activeSlot by viewModel.activeScheduleSlot.collectAsStateWithLifecycle()

    var selectedCategory by remember { mutableStateOf(EnvironmentCategory.VIRTUAL_HOME) }
    val filteredRooms = remember(selectedCategory) {
        VirtualWorldCatalog.rooms.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "3D Worlds & Daily Routine",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Active Space: ${currentRoom.name} • ${currentRoom.learningFocus}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // Category Switcher: 6 Home Rooms vs 12 Professional Worlds
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = selectedCategory == EnvironmentCategory.VIRTUAL_HOME,
                    onClick = { selectedCategory = EnvironmentCategory.VIRTUAL_HOME },
                    leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text("Virtual Home (6 Rooms)") },
                    modifier = Modifier.testTag("filter_virtual_home"),
                )
                FilterChip(
                    selected = selectedCategory == EnvironmentCategory.PROFESSIONAL,
                    onClick = { selectedCategory = EnvironmentCategory.PROFESSIONAL },
                    leadingIcon = { Icon(Icons.Default.Apartment, contentDescription = null) },
                    label = { Text("Professional (12 Worlds)") },
                    modifier = Modifier.testTag("filter_professional_worlds"),
                )
            }
        }

        items(filteredRooms, key = { it.id }) { room ->
            val isActive = room.id == currentRoom.id
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = room.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = room.learningFocus,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = {
                                viewModel.switchRoom(room.id)
                                onJumpToStage()
                            },
                            modifier = Modifier.testTag("enter_room_${room.id}"),
                        ) {
                            Text(if (isActive) "View 3D" else "Enter")
                        }
                    }
                    Text(
                        text = "Interactive Props: ${room.objects.joinToString(", ") { it.label }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Daily Schedule Simulation Section
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Column {
                            Text(
                                text = "Simulated Daily Schedule (10 Slots)",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Auto-stage room, prop, posture & topic transitions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = routineEnabled,
                        onCheckedChange = { viewModel.toggleRoutineSimulation(it) },
                        modifier = Modifier.testTag("routine_simulation_switch"),
                    )
                }
            }
        }

        items(DailyScheduleCatalog.slots, key = { it.id }) { slot ->
            val isSelected = slot.id == activeSlot.id
            Surface(
                color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                tonalElevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${slot.timeWindow} • ${slot.title}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${VirtualWorldCatalog.findRoom(slot.roomId).name} — ${slot.practiceTopic}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.applyScheduleSlot(slot)
                            onJumpToStage()
                        },
                        enabled = routineEnabled,
                        modifier = Modifier.testTag("schedule_slot_${slot.id}"),
                    ) {
                        Text("Run")
                    }
                }
            }
        }
    }
}
