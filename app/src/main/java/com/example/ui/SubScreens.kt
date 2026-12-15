package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.CatalogItem
import com.example.physics.BloodIntensity
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.AccentYellow
import com.example.ui.theme.MonkeyGreen
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelMid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.MonkeyAvatarConfig
import com.example.viewmodel.SandboxUiState

@Composable
fun StoreScreen(
    items: List<CatalogItem>,
    favorites: Set<String>,
    onBack: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSpawnInSandbox: (CatalogItem) -> Unit
) {
    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PanelDark)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp)
    ) {
        SubScreenHeader(title = "BLUEPRINT STORE", subtitle = "INSPECT & FAVORITE SANDBOX OBJECTS", onBack = onBack)
        Spacer(modifier = Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 185.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(items, key = { it.id }) { item ->
                val isFav = item.id in favorites
                Column(
                    modifier = Modifier
                        .background(PanelMid)
                        .border(1.dp, PanelBorder)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(PanelDark)
                                .border(1.dp, PanelBorder),
                            contentAlignment = Alignment.Center
                        ) {
                            CatalogItemThumbnail(item = item, modifier = Modifier.size(38.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { onToggleFavorite(item.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "Toggle Favorite",
                                tint = if (isFav) AccentYellow else TextMuted
                            )
                        }
                    }

                    Text(item.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1)
                    Text("${item.category.title} • MASS ${item.mass.toInt()}", style = MaterialTheme.typography.labelSmall, color = TextMuted)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(AccentOrange)
                            .border(1.dp, AccentYellow)
                            .clickable { onSpawnInSandbox(item) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("SPAWN NOW", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
fun EditorScreen(
    onBack: () -> Unit,
    onCreateItem: (String, Boolean, Long, Long, Float) -> Unit
) {
    BackHandler { onBack() }

    var itemName by remember { mutableStateOf("CYBER MONKEY") }
    var isMonkey by remember { mutableStateOf(true) }
    var selectedFur by remember { mutableStateOf(0xFF4BA832L) }
    var selectedBelly by remember { mutableStateOf(0xFFD0F0A8L) }
    var scale by remember { mutableFloatStateOf(1.0f) }

    val palette = listOf(0xFF8E562EL, 0xFF69B824L, 0xFFB83D2BL, 0xFF2B6CB0L, 0xFFE5B822L, 0xFF606870L)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PanelDark)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp)
    ) {
        SubScreenHeader(title = "OBJECT EDITOR", subtitle = "BUILD CUSTOM MONKEYS & PROPS FOR YOUR INVENTORY", onBack = onBack)
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Preview Box
            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxSize()
                    .background(PanelMid)
                    .border(1.5.dp, PanelBorder),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val s = scale * 1.4f
                    if (isMonkey) {
                        drawRect(Color(selectedFur), Offset(cx - 16f * s, cy - 10f * s), Size(32f * s, 46f * s))
                        drawCircle(Color(selectedFur), 22f * s, Offset(cx, cy - 36f * s))
                        drawOval(Color(selectedBelly), Offset(cx - 14f * s, cy - 33f * s), Size(28f * s, 20f * s))
                        drawCircle(Color.White, 7f * s, Offset(cx - 8f * s, cy - 41f * s))
                        drawCircle(Color.White, 7f * s, Offset(cx + 8f * s, cy - 41f * s))
                        drawCircle(Color.Black, 4f * s, Offset(cx - 8f * s, cy - 41f * s))
                        drawCircle(Color.Black, 4f * s, Offset(cx + 8f * s, cy - 41f * s))
                    } else {
                        drawRect(Color(selectedFur), Offset(cx - 40f * s, cy - 40f * s), Size(80f * s, 80f * s))
                        drawRect(Color(selectedBelly), Offset(cx - 28f * s, cy - 28f * s), Size(56f * s, 56f * s))
                    }
                }
            }

            // Config Column
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxSize()
                    .background(PanelMid)
                    .border(1.dp, PanelBorder)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(true to "MONKEY", false to "PROP BLOCK").forEach { (flag, label) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .background(if (isMonkey == flag) AccentOrange else PanelDark)
                                .border(1.dp, if (isMonkey == flag) AccentYellow else PanelBorder)
                                .clickable { isMonkey = flag },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                }

                OutlinedTextField(
                    value = itemName,
                    onValueChange = { itemName = it },
                    label = { Text("ITEM NAME") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("PRIMARY COLOR", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { col ->
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color(col))
                                .border(2.dp, if (selectedFur == col) AccentYellow else PanelBorder)
                                .clickable { selectedFur = col }
                        )
                    }
                }

                Text("SCALE: ${"%.2f".format(scale)}x", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                Slider(
                    value = scale,
                    onValueChange = { scale = it },
                    valueRange = 0.6f..1.6f,
                    colors = SliderDefaults.colors(thumbColor = AccentOrange, activeTrackColor = AccentOrange)
                )

                Spacer(modifier = Modifier.weight(1f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(MonkeyGreen)
                        .border(1.dp, TextPrimary)
                        .clickable {
                            onCreateItem(itemName, isMonkey, selectedFur, selectedBelly, scale)
                            onBack()
                        }
                        .testTag("editor_save_button"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Save to Inventory", tint = PanelDark)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ADD TO INVENTORY", style = MaterialTheme.typography.labelMedium, color = PanelDark)
                }
            }
        }
    }
}

@Composable
fun AvatarScreen(
    current: MonkeyAvatarConfig,
    onBack: () -> Unit,
    onSave: (MonkeyAvatarConfig) -> Unit
) {
    BackHandler { onBack() }

    var name by remember(current) { mutableStateOf(current.name) }
    var fur by remember(current) { mutableStateOf(current.furColor) }
    var belly by remember(current) { mutableStateOf(current.bellyColor) }
    var scale by remember(current) { mutableFloatStateOf(current.scale) }

    val furOptions = listOf(0xFF69B824L, 0xFF8E562EL, 0xFFD96514L, 0xFFB83D2BL, 0xFF3E6899L, 0xFF5A5F65L)
    val bellyOptions = listOf(0xFFC8E69AL, 0xFFE6C5A3L, 0xFFF5D8BAL, 0xFFD8D5CEL)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PanelDark)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp)
    ) {
        SubScreenHeader(title = "PLAYER AVATAR", subtitle = "CUSTOMIZE YOUR MONKEY CHARACTER", onBack = onBack)
        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PanelMid)
                .border(1.dp, PanelBorder)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("AVATAR NAME") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("FUR COLOR", style = MaterialTheme.typography.labelMedium, color = TextMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                furOptions.forEach { col ->
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color(col))
                            .border(2.dp, if (fur == col) AccentYellow else PanelBorder)
                            .clickable { fur = col }
                    )
                }
            }

            Text("MUZZLE & BELLY COLOR", style = MaterialTheme.typography.labelMedium, color = TextMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                bellyOptions.forEach { col ->
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color(col))
                            .border(2.dp, if (belly == col) AccentYellow else PanelBorder)
                            .clickable { belly = col }
                    )
                }
            }

            Text("BODY SIZE: ${"%.2f".format(scale)}x", style = MaterialTheme.typography.labelMedium, color = TextMuted)
            Slider(
                value = scale,
                onValueChange = { scale = it },
                valueRange = 0.7f..1.4f,
                colors = SliderDefaults.colors(thumbColor = AccentOrange, activeTrackColor = AccentOrange)
            )

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(AccentOrange)
                    .border(1.dp, AccentYellow)
                    .clickable {
                        onSave(MonkeyAvatarConfig(name = name, furColor = fur, bellyColor = belly, scale = scale))
                        onBack()
                    }
                    .testTag("avatar_save_button"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Check, contentDescription = "Save Avatar", tint = TextPrimary)
                Spacer(modifier = Modifier.width(6.dp))
                Text("SAVE AVATAR MONKEY", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
            }
        }
    }
}

@Composable
fun SettingsDialog(
    uiState: SandboxUiState,
    onDismiss: () -> Unit,
    onGravityChange: (Float) -> Unit,
    onToggleGrid: () -> Unit,
    onToggleJoints: () -> Unit,
    onToggleXray: () -> Unit,
    onToggleWater: () -> Unit,
    onWaterLevelChange: (Float) -> Unit,
    onToggleSound: () -> Unit,
    onBloodIntensityChange: (BloodIntensity) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelMid,
        title = { Text("SANDBOX SETTINGS", style = MaterialTheme.typography.titleMedium, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("GRAVITY: ${"%.2f".format(uiState.gravityMultiplier)}G", style = MaterialTheme.typography.labelMedium, color = AccentYellow)
                Slider(
                    value = uiState.gravityMultiplier,
                    onValueChange = onGravityChange,
                    valueRange = 0f..2.5f,
                    colors = SliderDefaults.colors(thumbColor = AccentOrange, activeTrackColor = AccentOrange)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("FLOOD SANDBOX WITH WATER", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    Switch(checked = uiState.waterEnabled, onCheckedChange = { onToggleWater() })
                }
                if (uiState.waterEnabled) {
                    Text("WATER DEPTH: ${(uiState.waterLevelRatio * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = AccentYellow)
                    Slider(
                        value = uiState.waterLevelRatio,
                        onValueChange = onWaterLevelChange,
                        valueRange = 0.1f..0.78f,
                        colors = SliderDefaults.colors(thumbColor = Color(0xFF4CC9F0), activeTrackColor = Color(0xFF1D7FB8))
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SHOW BACKGROUND GRID", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    Switch(checked = uiState.showGrid, onCheckedChange = { onToggleGrid() })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SHOW PHYSICS JOINTS", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    Switch(checked = uiState.showJointsOverlay, onCheckedChange = { onToggleJoints() })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("X-RAY ANATOMY", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    Switch(checked = uiState.showXrayAnatomy, onCheckedChange = { onToggleXray() })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SOUND EFFECTS", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    Switch(checked = uiState.soundEnabled, onCheckedChange = { onToggleSound() })
                }
                Text("BLOOD INTENSITY", style = MaterialTheme.typography.labelMedium, color = AccentYellow)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    BloodIntensity.entries.forEach { level ->
                        val active = uiState.bloodIntensity == level
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .background(if (active) AccentOrange else PanelDark)
                                .border(1.dp, if (active) AccentYellow else PanelBorder)
                                .clickable { onBloodIntensityChange(level) }
                                .testTag("blood_intensity_${level.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(level.label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                }
                Text(
                    "ACTIVE BODIES: ${uiState.bodyCount} / 190",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = AccentOrange)
            ) {
                Text("CLOSE", style = MaterialTheme.typography.labelMedium)
            }
        }
    )
}

@Composable
fun SaveLoadDialog(
    savedSlots: List<String>,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onLoad: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    var slotName by remember { mutableStateOf("EXPERIMENT_1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelMid,
        title = { Text("SAVE / LOAD SANDBOX SCENE", style = MaterialTheme.typography.titleMedium, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = slotName,
                        onValueChange = { slotName = it },
                        label = { Text("SCENE NAME") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onSave(slotName) },
                        colors = ButtonDefaults.buttonColors(containerColor = MonkeyGreen),
                        modifier = Modifier.height(48.dp).testTag("save_scene_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = "Save Scene", tint = PanelDark)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("SAVE", color = PanelDark, style = MaterialTheme.typography.labelMedium)
                    }
                }

                Text("SAVED SCENES", style = MaterialTheme.typography.labelSmall, color = AccentYellow)

                if (savedSlots.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PanelDark)
                            .border(1.dp, PanelBorder)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("NO SAVED SCENES YET", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(savedSlots, key = { it }) { slot ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(PanelDark)
                                    .border(1.dp, PanelBorder)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = slot,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1
                                )
                                Box(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .background(AccentOrange)
                                        .border(1.dp, AccentYellow)
                                        .clickable { onLoad(slot) }
                                        .padding(horizontal = 10.dp)
                                        .testTag("load_slot_$slot"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.FolderOpen, contentDescription = "Load $slot", tint = TextPrimary, modifier = Modifier.size(16.dp))
                                        Text("LOAD", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(PanelElevated)
                                        .border(1.dp, PanelBorder)
                                        .clickable { onDelete(slot) }
                                        .testTag("delete_slot_$slot"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete $slot", tint = Color(0xFFD63838))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("CLOSE", color = TextMuted)
            }
        }
    )
}

@Composable
private fun SubScreenHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PanelMid)
            .border(1.dp, PanelBorder)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(PanelElevated)
                .border(1.dp, PanelBorder)
                .clickable(onClick = onBack)
                .testTag("subscreen_back_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }
    }
}
