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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.model.WorldEntry
import com.example.model.WorldThemeType
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.AccentYellow
import com.example.ui.theme.DangerRed
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelMid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

@Composable
fun WorldsScreen(
    worlds: List<WorldEntry>,
    activeWorldId: String,
    onBack: () -> Unit,
    onSelectAndPlay: (String) -> Unit,
    onCreateWorld: (String, WorldThemeType) -> Unit,
    onRenameWorld: (String, String) -> Unit,
    onDuplicateWorld: (String) -> Unit,
    onDeleteWorld: (String) -> Unit
) {
    BackHandler { onBack() }

    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<WorldEntry?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PanelDark)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelMid)
                .border(1.dp, PanelBorder)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(PanelElevated)
                        .border(1.dp, PanelBorder)
                        .clickable(onClick = onBack)
                        .testTag("worlds_back_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Column {
                    Text("WORLDS", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("SELECT OR MANAGE SANDBOX ENVIRONMENTS", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }

            Row(
                modifier = Modifier
                    .height(48.dp)
                    .background(AccentOrange)
                    .border(1.dp, AccentYellow)
                    .clickable { showCreateDialog = true }
                    .padding(horizontal = 14.dp)
                    .testTag("create_world_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "New World", tint = TextPrimary)
                Text("NEW WORLD", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 230.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(worlds, key = { it.id }) { world ->
                WorldCard(
                    world = world,
                    isActive = world.id == activeWorldId,
                    onPlay = { onSelectAndPlay(world.id) },
                    onRename = { renameTarget = world },
                    onDuplicate = { onDuplicateWorld(world.id) },
                    onDelete = { onDeleteWorld(world.id) }
                )
            }
        }
    }

    if (showCreateDialog) {
        var newName by remember { mutableStateOf("CUSTOM LAB") }
        var selectedTheme by remember { mutableStateOf(WorldThemeType.INDUSTRIAL_LAB) }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = PanelMid,
            title = { Text("CREATE WORLD", style = MaterialTheme.typography.titleMedium, color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("WORLD NAME") },
                        singleLine = true
                    )
                    Text("ENVIRONMENT PRESET", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.height(150.dp)
                    ) {
                        items(WorldThemeType.entries) { theme ->
                            val isSel = theme == selectedTheme
                            Box(
                                modifier = Modifier
                                    .height(36.dp)
                                    .background(if (isSel) AccentOrange else PanelDark)
                                    .border(1.dp, if (isSel) AccentYellow else PanelBorder)
                                    .clickable { selectedTheme = theme }
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = theme.name.replace('_', ' '),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateWorld(newName, selectedTheme)
                        showCreateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentOrange)
                ) {
                    Text("CREATE", style = MaterialTheme.typography.labelMedium)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("CANCEL", color = TextMuted)
                }
            }
        )
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = PanelMid,
            title = { Text("RENAME WORLD", style = MaterialTheme.typography.titleMedium, color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("NAME") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameWorld(target.id, text)
                        renameTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentOrange)
                ) {
                    Text("SAVE", style = MaterialTheme.typography.labelMedium)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("CANCEL", color = TextMuted)
                }
            }
        )
    }
}

@Composable
private fun WorldCard(
    world: WorldEntry,
    isActive: Boolean,
    onPlay: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .background(PanelMid)
            .border(1.5.dp, if (isActive) AccentOrange else PanelBorder)
            .padding(8.dp)
            .testTag("world_card_${world.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // World environment preview thumbnail
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .border(1.dp, PanelBorder)
                .clickable(onClick = onPlay)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(Color(world.bgColor))
                val step = 22f
                var gx = 0f
                while (gx < size.width) {
                    drawLine(Color(world.gridColor), Offset(gx, 0f), Offset(gx, size.height), 1f)
                    gx += step
                }
                var gy = 0f
                while (gy < size.height) {
                    drawLine(Color(world.gridColor), Offset(0f, gy), Offset(size.width, gy), 1f)
                    gy += step
                }
                // Walls & Floor
                drawRect(Color(world.wallColor), Offset.Zero, Size(12f, size.height))
                drawRect(Color(world.wallColor), Offset(size.width - 12f, 0f), Size(12f, size.height))
                drawRect(Color(world.floorColor), Offset(0f, size.height * 0.72f), Size(size.width, size.height * 0.28f))
                drawLine(Color(world.accentColor), Offset(0f, size.height * 0.72f), Offset(size.width, size.height * 0.72f), 2f)
            }
            if (isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(AccentOrange)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
            }
        }

        Text(
            text = world.name,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            maxLines = 1
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .background(AccentOrange)
                    .border(1.dp, AccentYellow)
                    .clickable(onClick = onPlay)
                    .testTag("play_world_${world.id}"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Play ${world.name}", tint = TextPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("PLAY", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
            }

            SmallActionIcon(Icons.Default.Edit, "Rename", onClick = onRename)
            SmallActionIcon(Icons.Default.ContentCopy, "Duplicate", onClick = onDuplicate)
            if (world.isCustom) {
                SmallActionIcon(Icons.Default.Delete, "Delete", tint = DangerRed, onClick = onDelete)
            }
        }
    }
}

@Composable
private fun SmallActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color = TextPrimary,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(PanelDark)
            .border(1.dp, PanelBorder)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(18.dp))
    }
}
