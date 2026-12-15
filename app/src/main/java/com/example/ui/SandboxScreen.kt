package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CatalogItem
import com.example.model.InventoryCategory
import com.example.physics.PhysicsWorld
import com.example.physics.SandboxTool
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.AccentYellow
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.MonkeyGreen
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelBorderBright
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelMid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.SandboxUiState

@Composable
fun SandboxScreen(
    viewModel: GameViewModel,
    uiState: SandboxUiState,
    onExitToMenu: () -> Unit
) {
    BackHandler {
        if (uiState.screenshotMode) {
            viewModel.toggleScreenshotMode()
        } else {
            onExitToMenu()
        }
    }

    // Main 60fps simulation loop
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    viewModel.stepSimulation(dt)
                }
                lastNanos = now
            }
        }
    }

    val context = LocalContext.current
    var showMenuDrawer by remember { mutableStateOf(false) }
    var showToolsPanel by remember { mutableStateOf(false) }
    var showCameraPanel by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed physics canvas
        SandboxCanvas(
            physicsWorld = viewModel.physicsWorld,
            uiState = uiState,
            onTapWorld = { wx, wy -> viewModel.handleCanvasTap(wx, wy) },
            onLongPressWorld = { wx, wy -> viewModel.handleCanvasTap(wx, wy, multiSelect = false) },
            onPanCamera = { dx, dy -> viewModel.panCamera(dx, dy) },
            onZoomCamera = { f -> viewModel.zoomCamera(f) },
            onUpdateFocus = { wx, wy ->
                viewModel.focusWorldX = wx
                viewModel.focusWorldY = wy
            },
            onSyncMeta = { viewModel.syncPhysicsMeta() }
        )

        if (uiState.screenshotMode) {
            Box(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(10.dp)
                    .align(Alignment.TopEnd)
                    .size(48.dp)
                    .background(PanelDark.copy(alpha = 0.7f))
                    .border(1.dp, PanelBorder)
                    .clickable { viewModel.toggleScreenshotMode() }
                    .testTag("exit_screenshot_mode_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Visibility, contentDescription = "Show UI", tint = TextPrimary)
            }
            return@Box
        }

        // Foreground HUD overlay respecting system safe areas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // LEFT INVENTORY PANEL + COLLAPSE TOGGLE
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
            ) {
                AnimatedVisibility(visible = uiState.isInventoryExpanded) {
                    LeftInventoryPanel(
                        uiState = uiState,
                        onSelectCategory = { viewModel.selectCategory(it) },
                        onSearchChange = { viewModel.updateSearchQuery(it) },
                        onToggleFavoritesFilter = { viewModel.toggleFavoritesFilter() },
                        onToggleFavoriteItem = { viewModel.toggleFavoriteItem(it) },
                        onSpawnItem = { viewModel.spawnCatalogItem(it) },
                        onOpenMenuDrawer = { showMenuDrawer = !showMenuDrawer }
                    )
                }

                // Collapse / Expand Arrow & Clear/Menu Quick Column (inspired by Reference 1)
                Column(
                    modifier = Modifier
                        .padding(start = 4.dp, top = 4.dp, bottom = 4.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        HudSquareButton(
                            icon = if (uiState.isInventoryExpanded) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Toggle Inventory",
                            testTag = "toggle_inventory_button",
                            onClick = { viewModel.toggleInventoryExpanded() }
                        )
                        if (!uiState.isInventoryExpanded) {
                            HudSquareButton(
                                icon = Icons.Default.Menu,
                                contentDescription = "Sandbox Menu",
                                testTag = "collapsed_menu_button",
                                onClick = { showMenuDrawer = !showMenuDrawer }
                            )
                        }
                    }

                    if (showMenuDrawer) {
                        Column(
                            modifier = Modifier
                                .background(PanelDark.copy(alpha = 0.96f))
                                .border(1.5.dp, PanelBorderBright)
                                .padding(6.dp)
                                .width(170.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DrawerActionButton(
                                label = "MAIN MENU",
                                icon = Icons.Default.Home,
                                bg = PanelMid,
                                onClick = {
                                    showMenuDrawer = false
                                    onExitToMenu()
                                }
                            )
                            DrawerActionButton(
                                label = "SAVE / LOAD",
                                icon = Icons.Default.Save,
                                bg = PanelElevated,
                                onClick = {
                                    viewModel.refreshSavedSlots(context)
                                    viewModel.toggleSaveLoadDialog(true)
                                    showMenuDrawer = false
                                }
                            )
                            DrawerActionButton(
                                label = "CLEAN BLOOD",
                                icon = Icons.Default.CleaningServices,
                                bg = PanelMid,
                                onClick = {
                                    viewModel.cleanBlood()
                                    showMenuDrawer = false
                                }
                            )
                            DrawerActionButton(
                                label = stringResource(R.string.clear_living),
                                icon = Icons.Default.Face,
                                bg = PanelMid,
                                onClick = {
                                    viewModel.clearLiving()
                                    showMenuDrawer = false
                                }
                            )
                            DrawerActionButton(
                                label = stringResource(R.string.clear_everything),
                                icon = Icons.Default.Delete,
                                bg = DangerRed,
                                onClick = {
                                    showClearConfirm = true
                                    showMenuDrawer = false
                                }
                            )
                        }
                    }
                }
            }

            // TOP-RIGHT TIME & UNDO/REDO TOOLBAR
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // World & Active Tool Pill
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .background(PanelDark.copy(alpha = 0.88f))
                        .border(1.dp, PanelBorder)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${uiState.activeTool.label} • ${uiState.bodyCount} OBJ",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentYellow
                    )
                }

                HudSquareButton(
                    icon = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    enabled = uiState.canUndo,
                    testTag = "undo_button",
                    onClick = { viewModel.undo() }
                )
                HudSquareButton(
                    icon = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    enabled = uiState.canRedo,
                    testTag = "redo_button",
                    onClick = { viewModel.redo() }
                )

                // Time Scale Cycle (0.25x / 1x / 2x)
                val nextScale = when {
                    uiState.timeScale < 0.5f -> 1.0f
                    uiState.timeScale < 1.5f -> 2.0f
                    else -> 0.25f
                }
                val timeLabel = when {
                    uiState.timeScale < 0.5f -> "0.25X"
                    uiState.timeScale < 1.5f -> "1X"
                    else -> "2X"
                }
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .background(if (uiState.timeScale != 1f) AccentOrange else PanelDark.copy(alpha = 0.9f))
                        .border(1.5.dp, PanelBorderBright)
                        .clickable { viewModel.setTimeScale(nextScale) }
                        .padding(horizontal = 10.dp)
                        .testTag("time_scale_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = if (uiState.timeScale < 1f) Icons.Default.SlowMotionVideo else Icons.Default.FastForward,
                            contentDescription = "Time Speed",
                            tint = TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(timeLabel, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }
                }

                HudSquareButton(
                    icon = if (uiState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = if (uiState.isPaused) "Resume Physics" else "Pause Physics",
                    active = uiState.isPaused,
                    testTag = "pause_play_button",
                    onClick = { viewModel.togglePause() }
                )
            }

            // RIGHT-SIDE TOOLBAR (CAMERA, TOOLS, SETTINGS)
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(visible = showCameraPanel) {
                    Column(
                        modifier = Modifier
                            .background(PanelDark.copy(alpha = 0.95f))
                            .border(1.5.dp, PanelBorderBright)
                            .padding(6.dp)
                            .width(142.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("CAMERA", style = MaterialTheme.typography.labelSmall, color = AccentYellow)
                        DrawerActionButton("ZOOM IN", Icons.Default.ZoomIn, PanelMid) { viewModel.zoomCamera(1.25f) }
                        DrawerActionButton("ZOOM OUT", Icons.Default.ZoomOut, PanelMid) { viewModel.zoomCamera(0.8f) }
                        DrawerActionButton("RESET CAM", Icons.Default.CenterFocusStrong, PanelMid) { viewModel.resetCamera() }
                        DrawerActionButton(
                            label = if (uiState.followSelected) "UNFOLLOW" else "FOLLOW SEL",
                            icon = Icons.Default.Visibility,
                            bg = if (uiState.followSelected) AccentOrange else PanelMid
                        ) { viewModel.toggleFollowSelected() }
                        DrawerActionButton("SCREENSHOT", Icons.Default.CameraAlt, PanelMid) {
                            showCameraPanel = false
                            viewModel.toggleScreenshotMode()
                        }
                    }
                }

                AnimatedVisibility(visible = showToolsPanel) {
                    Column(
                        modifier = Modifier
                            .background(PanelDark.copy(alpha = 0.95f))
                            .border(1.5.dp, PanelBorderBright)
                            .padding(6.dp)
                            .width(154.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("INTERACTION TOOLS", style = MaterialTheme.typography.labelSmall, color = AccentYellow)
                        LazyColumn(
                            modifier = Modifier.height(230.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(SandboxTool.entries) { tool ->
                                val isSel = uiState.activeTool == tool
                                DrawerActionButton(
                                    label = tool.label,
                                    icon = toolIcon(tool),
                                    bg = if (isSel) AccentOrange else PanelMid
                                ) {
                                    viewModel.setActiveTool(tool)
                                    showToolsPanel = false
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HudSquareButton(
                        icon = Icons.Default.CameraAlt,
                        contentDescription = "Camera Controls",
                        active = showCameraPanel,
                        testTag = "camera_controls_button",
                        onClick = {
                            showCameraPanel = !showCameraPanel
                            showToolsPanel = false
                        }
                    )
                    HudSquareButton(
                        icon = Icons.Default.Build,
                        contentDescription = "Interaction Tools",
                        active = showToolsPanel || uiState.activeTool != SandboxTool.GRAB,
                        testTag = "tools_menu_button",
                        onClick = {
                            showToolsPanel = !showToolsPanel
                            showCameraPanel = false
                        }
                    )
                    HudSquareButton(
                        icon = Icons.Default.Biotech,
                        contentDescription = "X-Ray Anatomy",
                        active = uiState.showXrayAnatomy,
                        testTag = "xray_anatomy_button",
                        onClick = { viewModel.toggleXrayAnatomy() }
                    )
                    HudSquareButton(
                        icon = Icons.Default.WaterDrop,
                        contentDescription = "Toggle Water Pool",
                        active = uiState.waterEnabled,
                        testTag = "water_toggle_button",
                        onClick = { viewModel.toggleWater() }
                    )
                    HudSquareButton(
                        icon = Icons.Default.Settings,
                        contentDescription = "Sandbox Settings",
                        testTag = "sandbox_settings_button",
                        onClick = { viewModel.toggleSettingsDialog(true) }
                    )
                }
            }

            // CONNECT PROMPT OR INSPECTION OVERLAY
            if (uiState.pendingConnectBodyId != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .background(AccentOrange)
                        .border(1.dp, AccentYellow)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "TAP SECOND OBJECT FOR ${uiState.activeTool.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                }
            } else if (uiState.inspectionInfo != null) {
                val info = uiState.inspectionInfo
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .background(PanelDark.copy(alpha = 0.94f))
                        .border(1.dp, MonkeyGreen)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    val statusSuffix = buildString {
                        if (info.expression.isNotEmpty()) append(" • ${info.expression}")
                        if (info.isDetached) append(" • DETACHED")
                        if (info.isFractured) append(" • FRACTURED")
                    }
                    Text("${info.label}$statusSuffix", style = MaterialTheme.typography.labelMedium, color = MonkeyGreen)
                    Text(
                        text = "HP: ${"%.0f".format(info.health)} | SUP: ${"%.0f".format(info.superficialDamage)}% | INT: ${"%.0f".format(info.internalDamage)}% | BLEED: ${"%.1f".format(info.bleedRate)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                    if (info.intactOrgans.isNotEmpty()) {
                        Text(
                            text = "ORGANS: ${info.intactOrgans}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentYellow
                        )
                    } else {
                        Text(
                            text = "MASS: ${"%.1f".format(info.mass)} | SPD: ${"%.0f".format(info.speed)} | FROZEN: ${info.isFrozen}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }

            // SELECTION ACTION BAR (BOTTOM-CENTER)
            if (uiState.selectedBodyIds.isNotEmpty()) {
                val firstSelected = viewModel.physicsWorld.bodies.firstOrNull { it.id in uiState.selectedBodyIds }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .background(PanelDark.copy(alpha = 0.94f))
                        .border(1.5.dp, PanelBorderBright)
                        .padding(4.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (firstSelected != null) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .background(PanelMid)
                                .border(1.dp, PanelBorder)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (uiState.selectedBodyIds.size == 1) firstSelected.label else "${uiState.selectedBodyIds.size} PARTS",
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentYellow,
                                maxLines = 1
                            )
                        }
                    }
                    if (firstSelected != null && firstSelected.isLiving && uiState.selectedBodyIds.size == 1) {
                        HudSquareButton(Icons.Default.AccessibilityNew, "Select Whole Character", testTag = "sel_whole_character") {
                            viewModel.selectWholeCharacter()
                        }
                    }
                    if (firstSelected != null && viewModel.physicsWorld.isTriggerable(firstSelected.shape)) {
                        HudSquareButton(
                            icon = Icons.Default.Bolt,
                            contentDescription = "Activate or Fire",
                            active = firstSelected.isActivated,
                            tint = AccentYellow,
                            testTag = "sel_activate"
                        ) {
                            viewModel.activateSelected()
                        }
                    }
                    HudSquareButton(Icons.AutoMirrored.Filled.RotateLeft, "Rotate Left", testTag = "sel_rotate_left") {
                        viewModel.rotateSelected(-15f)
                    }
                    HudSquareButton(Icons.AutoMirrored.Filled.RotateRight, "Rotate Right", testTag = "sel_rotate_right") {
                        viewModel.rotateSelected(15f)
                    }
                    HudSquareButton(Icons.Default.Remove, "Shrink", testTag = "sel_shrink") {
                        viewModel.resizeSelected(0.88f)
                    }
                    HudSquareButton(Icons.Default.Add, "Grow", testTag = "sel_grow") {
                        viewModel.resizeSelected(1.14f)
                    }
                    HudSquareButton(Icons.Default.AcUnit, "Freeze/Unfreeze", testTag = "sel_freeze") {
                        viewModel.freezeSelected()
                    }
                    HudSquareButton(Icons.Default.ContentCopy, "Duplicate", testTag = "sel_duplicate") {
                        viewModel.duplicateSelected()
                    }
                    HudSquareButton(Icons.Default.Delete, "Delete", tint = DangerRed, testTag = "sel_delete") {
                        viewModel.deleteSelected()
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = PanelMid,
            title = { Text("CLEAR EVERYTHING?", style = MaterialTheme.typography.titleMedium, color = TextPrimary) },
            text = { Text("Remove all spawned monkeys, props, and joints from the sandbox?", style = MaterialTheme.typography.bodyMedium, color = TextMuted) },
            confirmButton = {
                androidx.compose.material3.Button(
                    onClick = {
                        viewModel.clearEverything()
                        showClearConfirm = false
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("CLEAR ALL", style = MaterialTheme.typography.labelMedium)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showClearConfirm = false }) {
                    Text("CANCEL", color = TextMuted)
                }
            }
        )
    }
}

@Composable
private fun LeftInventoryPanel(
    uiState: SandboxUiState,
    onSelectCategory: (InventoryCategory) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleFavoritesFilter: () -> Unit,
    onToggleFavoriteItem: (String) -> Unit,
    onSpawnItem: (CatalogItem) -> Unit,
    onOpenMenuDrawer: () -> Unit
) {
    val allItems = uiState.allCatalogItems
    val filteredItems = remember(allItems, uiState.selectedCategory, uiState.searchQuery, uiState.showFavoritesOnly, uiState.favoriteItemIds) {
        val q = uiState.searchQuery.trim().lowercase()
        allItems.filter { item ->
            val matchesFav = !uiState.showFavoritesOnly || item.id in uiState.favoriteItemIds
            val matchesSearch = q.isEmpty() || item.name.lowercase().contains(q) || item.subGroup.lowercase().contains(q)
            val matchesCategory = q.isNotEmpty() || uiState.showFavoritesOnly || item.category == uiState.selectedCategory
            matchesFav && matchesSearch && matchesCategory
        }
    }

    val grouped = remember(filteredItems) {
        filteredItems.groupBy { it.subGroup }
    }

    Column(
        modifier = Modifier
            .width(234.dp)
            .fillMaxHeight()
            .background(PanelDark.copy(alpha = 0.94f))
            .border(1.5.dp, PanelBorderBright)
    ) {
        // Category Icon Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelMid)
                .border(1.dp, PanelBorder)
                .horizontalScroll(rememberScrollState())
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            InventoryCategory.entries.forEach { cat ->
                val isSelected = !uiState.showFavoritesOnly && uiState.selectedCategory == cat
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(if (isSelected) AccentOrange else PanelDark)
                        .border(1.dp, if (isSelected) AccentYellow else PanelBorder)
                        .clickable { onSelectCategory(cat) }
                        .testTag("cat_tab_${cat.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = categoryIcon(cat),
                        contentDescription = cat.title,
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Search + Favorites Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelDark)
                .border(1.dp, PanelBorder)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(Icons.Default.Search, contentDescription = "Search", tint = TextMuted, modifier = Modifier.size(16.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (uiState.searchQuery.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                BasicTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChange,
                    singleLine = true,
                    textStyle = TextStyle(color = TextPrimary, fontFamily = MonoFamily, fontSize = 11.sp),
                    cursorBrush = SolidColor(AccentOrange),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (uiState.searchQuery.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clickable { onSearchChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Clear Search", tint = TextMuted, modifier = Modifier.size(14.dp))
                }
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(if (uiState.showFavoritesOnly) AccentOrange else PanelMid)
                    .border(1.dp, PanelBorder)
                    .clickable(onClick = onToggleFavoritesFilter)
                    .testTag("favorites_filter_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (uiState.showFavoritesOnly) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Favorites",
                    tint = AccentYellow,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Scrollable Category Grid
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (uiState.searchQuery.isEmpty() && !uiState.showFavoritesOnly) {
                item {
                    val title = if (uiState.selectedCategory == InventoryCategory.MONKEYS) "MONKEYS" else uiState.selectedCategory.title
                    Text(title, style = MaterialTheme.typography.titleSmall, color = MonkeyGreen)
                }
            }

            grouped.forEach { (subGroup, groupItems) ->
                item(key = "header_$subGroup") {
                    Text(
                        text = subGroup,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                val rows = groupItems.chunked(3)
                items(rows) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        rowItems.forEach { item ->
                            InventoryCell(
                                item = item,
                                isFavorite = item.id in uiState.favoriteItemIds,
                                onSpawn = { onSpawnItem(item) },
                                onToggleFavorite = { onToggleFavoriteItem(item.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Bottom Menu Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelMid)
                .border(1.dp, PanelBorder)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(PanelDark)
                    .border(1.dp, PanelBorderBright)
                    .clickable(onClick = onOpenMenuDrawer)
                    .testTag("inventory_menu_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(uiState.activeWorld.name, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
                Text("TAP ITEM TO SPAWN", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
            }
        }
    }
}

@Composable
private fun InventoryCell(
    item: CatalogItem,
    isFavorite: Boolean,
    onSpawn: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(PanelMid)
            .border(1.dp, PanelBorderBright.copy(alpha = 0.7f))
            .clickable(onClick = onSpawn)
            .padding(3.dp)
            .testTag("spawn_item_${item.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(PanelDark),
            contentAlignment = Alignment.Center
        ) {
            CatalogItemThumbnail(item = item, modifier = Modifier.size(40.dp))
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Favorite ${item.name}",
                    tint = if (isFavorite) AccentYellow else TextMuted.copy(alpha = 0.5f),
                    modifier = Modifier.size(11.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.name,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, lineHeight = 10.sp),
            color = TextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun HudSquareButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    enabled: Boolean = true,
    tint: Color = TextPrimary,
    testTag: String,
    onClick: () -> Unit
) {
    val bg = when {
        !enabled -> PanelDark.copy(alpha = 0.45f)
        active -> AccentOrange
        else -> PanelDark.copy(alpha = 0.9f)
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(bg)
            .border(1.5.dp, if (active) AccentYellow else PanelBorderBright)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else TextMuted.copy(alpha = 0.4f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun DrawerActionButton(
    label: String,
    icon: ImageVector,
    bg: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(bg)
            .border(1.dp, PanelBorder)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = TextPrimary, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
    }
}

private fun categoryIcon(cat: InventoryCategory): ImageVector = when (cat) {
    InventoryCategory.MONKEYS -> Icons.Default.Face
    InventoryCategory.DUMMIES -> Icons.Default.PanTool
    InventoryCategory.WEAPONS -> Icons.Default.Hardware
    InventoryCategory.PROPS -> Icons.Default.Inventory2
    InventoryCategory.VEHICLES -> Icons.Default.DirectionsCar
    InventoryCategory.ELECTRONICS -> Icons.Default.Bolt
    InventoryCategory.EXPLOSIVES -> Icons.Default.Warning
    InventoryCategory.MISC -> Icons.Default.Extension
}

private fun toolIcon(tool: SandboxTool): ImageVector = when (tool) {
    SandboxTool.GRAB -> Icons.Default.PanTool
    SandboxTool.SELECT -> Icons.Default.TouchApp
    SandboxTool.ACTIVATE -> Icons.Default.Bolt
    SandboxTool.IGNITE -> Icons.Default.LocalFireDepartment
    SandboxTool.SHOCK -> Icons.Default.FlashOn
    SandboxTool.KNIFE -> Icons.Default.ContentCut
    SandboxTool.SYRINGE -> Icons.Default.Vaccines
    SandboxTool.HEAL -> Icons.Default.Healing
    SandboxTool.FREEZE -> Icons.Default.AcUnit
    SandboxTool.ROPE -> Icons.Default.Link
    SandboxTool.CHAIN -> Icons.Default.Link
    SandboxTool.WELD -> Icons.Default.Build
    SandboxTool.RESIZE -> Icons.Default.OpenWith
    SandboxTool.ROTATE -> Icons.AutoMirrored.Filled.RotateRight
    SandboxTool.CLONE -> Icons.Default.ContentCopy
    SandboxTool.INSPECT -> Icons.Default.Info
    SandboxTool.DELETE -> Icons.Default.Delete
}
