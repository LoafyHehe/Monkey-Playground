package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.WorldEntry
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.AccentYellow
import com.example.ui.theme.MonkeyGreen
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelBorderBright
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelMid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MonkeyAvatarConfig
import com.example.viewmodel.SandboxUiState
import kotlin.math.sin

@Composable
fun MainMenuScreen(
    uiState: SandboxUiState,
    onPlaySandbox: () -> Unit,
    onLaunchWorld: (String) -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onOpenSettings: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "menu_anim")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF43464A))
    ) {
        // Industrial cracked concrete & animated hazard floor background
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle dark concrete panels
            val step = 68f
            var x = 0f
            while (x < w) {
                drawLine(Color(0xFF393C40), Offset(x, 0f), Offset(x, h), strokeWidth = 1.5f)
                x += step
            }
            var y = 0f
            while (y < h) {
                drawLine(Color(0xFF393C40), Offset(0f, y), Offset(w, y), strokeWidth = 1.5f)
                y += step
            }

            // Cracked industrial breach silhouette on right wall (inspired by Reference 2)
            val crackPath = Path().apply {
                moveTo(w * 0.42f, h * 0.14f)
                lineTo(w * 0.62f, h * 0.10f)
                lineTo(w * 0.86f, h * 0.18f)
                lineTo(w * 0.90f, h * 0.48f)
                lineTo(w * 0.72f, h * 0.62f)
                lineTo(w * 0.45f, h * 0.56f)
                lineTo(w * 0.36f, h * 0.34f)
                close()
            }
            drawPath(crackPath, color = Color(0xFF5D6166))
            drawPath(crackPath, color = Color(0xFF25272A), style = Stroke(width = 7f))

            // Hazard floor band
            val floorTop = h * 0.77f
            drawRect(Color(0xFF2A2C2E), topLeft = Offset(0f, floorTop), size = Size(w, h - floorTop))
            val stripeW = 36f
            var sx = -h
            while (sx < w + h) {
                val p = Path().apply {
                    moveTo(sx, floorTop)
                    lineTo(sx + stripeW, floorTop)
                    lineTo(sx + stripeW - 44f, h)
                    lineTo(sx - 44f, h)
                    close()
                }
                drawPath(p, color = Color(0xFF3B3624))
                sx += stripeW * 2.2f
            }
            drawLine(Color(0xFF1A1C1E), Offset(0f, floorTop), Offset(w, floorTop), strokeWidth = 4f)

            // Ambient floating industrial embers in background breach
            for (i in 0..7) {
                val drift = ((pulse + i * 0.9f) % 6.28318f) / 6.28318f
                val sx = w * (0.42f + ((i * 37) % 45) / 100f)
                val sy = h * (0.62f - drift * 0.48f)
                drawCircle(AccentOrange.copy(alpha = (1f - drift) * 0.55f), 2.8f, Offset(sx, sy))
            }

            // Idle bouncing monkey mascot inside the cracked alcove
            val bob = sin(pulse) * 6f
            val wave = sin(pulse * 2f) * 8f
            drawMenuMonkeyMascot(
                cx = w * 0.63f,
                cy = h * 0.44f + bob,
                armWave = wave,
                furColor = Color(uiState.avatarConfig.furColor),
                bellyColor = Color(uiState.avatarConfig.bellyColor),
                eyeColor = Color(uiState.avatarConfig.eyeColor)
            )
        }

        // Foreground HUD content respecting safe areas
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar: Logo + Version + Worlds + Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.monkey_icon_fg_1797320862518),
                        contentDescription = "Monkey Playground Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .border(1.5.dp, MonkeyGreen)
                    )
                    Column {
                        Text(
                            text = "MONKEY",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                color = MonkeyGreen
                            )
                        )
                        Text(
                            text = "PLAYGROUND",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 13.sp,
                                color = TextPrimary
                            )
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(AccentOrange)
                            .border(1.dp, AccentYellow)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "${stringResource(R.string.version_label)} • ${uiState.activeWorld.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }

                    MenuIconSquareButton(
                        icon = Icons.Default.Public,
                        contentDescription = "Quick Worlds",
                        testTag = "top_worlds_button",
                        onClick = { onNavigate(AppScreen.WORLDS) }
                    )

                    MenuIconSquareButton(
                        icon = Icons.Default.Settings,
                        contentDescription = "Settings",
                        testTag = "top_settings_button",
                        onClick = onOpenSettings
                    )
                }
            }

            // Middle: Left compact navigation stack
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.width(216.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MainMenuButton(
                        label = stringResource(R.string.menu_sandbox),
                        icon = Icons.Default.PlayArrow,
                        highlighted = true,
                        testTag = "menu_sandbox_button",
                        onClick = onPlaySandbox
                    )
                    MainMenuButton(
                        label = stringResource(R.string.menu_worlds),
                        icon = Icons.Default.Public,
                        highlighted = false,
                        testTag = "menu_worlds_button",
                        onClick = { onNavigate(AppScreen.WORLDS) }
                    )
                    MainMenuButton(
                        label = stringResource(R.string.menu_store),
                        icon = Icons.Default.ShoppingBag,
                        highlighted = false,
                        testTag = "menu_store_button",
                        onClick = { onNavigate(AppScreen.STORE) }
                    )
                    MainMenuButton(
                        label = stringResource(R.string.menu_editor),
                        icon = Icons.Default.Build,
                        highlighted = false,
                        testTag = "menu_editor_button",
                        onClick = { onNavigate(AppScreen.EDITOR) }
                    )
                    MainMenuButton(
                        label = stringResource(R.string.menu_avatar),
                        icon = Icons.Default.Checkroom,
                        highlighted = false,
                        testTag = "menu_avatar_button",
                        onClick = { onNavigate(AppScreen.AVATAR) }
                    )
                }

                // Right column: Avatar quick badge
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    AvatarQuickCard(
                        avatar = uiState.avatarConfig,
                        onClick = { onNavigate(AppScreen.AVATAR) }
                    )
                }
            }

            // Bottom: Latest Activities + Recent Worlds bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelDark.copy(alpha = 0.92f))
                    .border(1.dp, PanelBorder)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.width(170.dp)) {
                    Text(
                        text = stringResource(R.string.latest_activities),
                        style = MaterialTheme.typography.labelMedium,
                        color = AccentYellow
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = uiState.latestActivityText,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(34.dp)
                        .background(PanelBorder)
                )

                Text(
                    text = stringResource(R.string.recent_worlds),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted
                )

                val recentWorlds = uiState.recentWorldIds.mapNotNull { id ->
                    uiState.worlds.firstOrNull { it.id == id }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(recentWorlds, key = { it.id }) { world ->
                        RecentWorldChip(
                            world = world,
                            isActive = world.id == uiState.activeWorldId,
                            onClick = { onLaunchWorld(world.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainMenuButton(
    label: String,
    icon: ImageVector,
    highlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val bg = if (highlighted) AccentOrange else PanelMid.copy(alpha = 0.94f)
    val borderColor = if (highlighted) AccentYellow else PanelBorder
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(bg)
            .border(1.5.dp, borderColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = TextPrimary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            ),
            color = TextPrimary
        )
    }
}

@Composable
private fun MenuIconSquareButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(PanelMid)
            .border(1.5.dp, PanelBorder)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = TextPrimary,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun AvatarQuickCard(
    avatar: MonkeyAvatarConfig,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(120.dp)
            .background(PanelDark.copy(alpha = 0.92f))
            .border(1.5.dp, AccentOrange)
            .clickable(onClick = onClick)
            .testTag("avatar_quick_card"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(AccentOrange)
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.menu_avatar),
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(Color(avatar.furColor))
                    .border(1.dp, PanelBorderBright)
            )
            Text(
                text = avatar.name.take(9),
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RecentWorldChip(
    world: WorldEntry,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .background(if (isActive) PanelElevated else PanelMid)
            .border(1.dp, if (isActive) AccentOrange else PanelBorder)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag("recent_world_${world.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(Color(world.bgColor))
                .border(1.dp, Color(world.accentColor))
        )
        Text(
            text = world.name,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            maxLines = 1
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMenuMonkeyMascot(
    cx: Float,
    cy: Float,
    armWave: Float,
    furColor: Color,
    bellyColor: Color,
    eyeColor: Color
) {
    val s = (size.height / 420f).coerceIn(0.75f, 1.35f)
    // Tail
    drawLine(
        color = furColor,
        start = Offset(cx - 18f * s, cy + 32f * s),
        end = Offset(cx - 58f * s, cy + 10f * s),
        strokeWidth = 9f * s,
        cap = StrokeCap.Round
    )
    // Legs
    drawLine(furColor, Offset(cx - 12f * s, cy + 36f * s), Offset(cx - 16f * s, cy + 84f * s), 13f * s, StrokeCap.Round)
    drawLine(furColor, Offset(cx + 12f * s, cy + 36f * s), Offset(cx + 16f * s, cy + 84f * s), 13f * s, StrokeCap.Round)
    // Torso
    drawRect(furColor, Offset(cx - 20f * s, cy - 20f * s), Size(40f * s, 58f * s))
    drawOval(bellyColor, Offset(cx - 12f * s, cy - 8f * s), Size(24f * s, 36f * s))
    // Raised cheering arms
    drawLine(furColor, Offset(cx - 20f * s, cy - 12f * s), Offset(cx - 46f * s + armWave, cy - 52f * s), 12f * s, StrokeCap.Round)
    drawLine(furColor, Offset(cx + 20f * s, cy - 12f * s), Offset(cx + 46f * s - armWave, cy - 52f * s), 12f * s, StrokeCap.Round)
    // Ears
    drawCircle(furColor, 12f * s, Offset(cx - 26f * s, cy - 48f * s))
    drawCircle(bellyColor, 7f * s, Offset(cx - 26f * s, cy - 48f * s))
    drawCircle(furColor, 12f * s, Offset(cx + 26f * s, cy - 48f * s))
    drawCircle(bellyColor, 7f * s, Offset(cx + 26f * s, cy - 48f * s))
    // Head
    drawCircle(furColor, 26f * s, Offset(cx, cy - 48f * s))
    // Muzzle
    drawOval(bellyColor, Offset(cx - 18f * s, cy - 44f * s), Size(36f * s, 26f * s))
    // Large expressive eyes
    drawCircle(Color.White, 9.5f * s, Offset(cx - 9.5f * s, cy - 54f * s))
    drawCircle(Color.White, 9.5f * s, Offset(cx + 9.5f * s, cy - 54f * s))
    drawCircle(eyeColor, 5.5f * s, Offset(cx - 9f * s, cy - 54f * s))
    drawCircle(eyeColor, 5.5f * s, Offset(cx + 9f * s, cy - 54f * s))
    drawCircle(Color.White, 2f * s, Offset(cx - 10.5f * s, cy - 56f * s))
    drawCircle(Color.White, 2f * s, Offset(cx + 7.5f * s, cy - 56f * s))
    // Nostrils & Mouth
    drawCircle(Color(0xFF2D221C), 1.8f * s, Offset(cx - 3.5f * s, cy - 40f * s))
    drawCircle(Color(0xFF2D221C), 1.8f * s, Offset(cx + 3.5f * s, cy - 40f * s))
    drawRect(Color(0xFF2B1313), Offset(cx - 9f * s, cy - 34f * s), Size(18f * s, 11f * s))
    drawOval(Color(0xFFE06C75), Offset(cx - 5f * s, cy - 28f * s), Size(10f * s, 5f * s))
}
