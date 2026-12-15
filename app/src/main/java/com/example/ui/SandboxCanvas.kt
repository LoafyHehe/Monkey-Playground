package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import com.example.model.ItemShape
import com.example.model.MonkeyVariant
import com.example.model.WorldEntry
import com.example.model.WorldThemeType
import com.example.physics.BodyRole
import com.example.physics.JointKind
import com.example.physics.MonkeyExpression
import com.example.physics.OrganType
import com.example.physics.PhysicsBody
import com.example.physics.PhysicsWorld
import com.example.physics.SandboxTool
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.AccentYellow
import com.example.ui.theme.MonkeyGreen
import com.example.viewmodel.SandboxUiState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun SandboxCanvas(
    physicsWorld: PhysicsWorld,
    uiState: SandboxUiState,
    onTapWorld: (Float, Float) -> Unit,
    onLongPressWorld: (Float, Float) -> Unit,
    onPanCamera: (Float, Float) -> Unit,
    onZoomCamera: (Float) -> Unit,
    onUpdateFocus: (Float, Float) -> Unit,
    onSyncMeta: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestUi by rememberUpdatedState(uiState)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startScreen = down.position
                    val startTime = System.currentTimeMillis()
                    val viewW = size.width.toFloat()
                    val viewH = size.height.toFloat()

                    fun toWorld(screen: Offset): Pair<Float, Float> {
                        val st = latestUi
                        val wx = st.cameraX + (screen.x - viewW * 0.5f) / st.cameraZoom
                        val wy = st.cameraY + (screen.y - viewH * 0.5f) / st.cameraZoom
                        return wx to wy
                    }

                    val (startWX, startWY) = toWorld(startScreen)
                    onUpdateFocus(startWX, startWY)

                    val tool = latestUi.activeTool
                    val hitBody = if (tool == SandboxTool.GRAB || tool == SandboxTool.SELECT) {
                        physicsWorld.hitTest(startWX, startWY)
                    } else null

                    var isDraggingBody = false
                    var isDraggingFrozenSelection = false
                    var isSlashingKnife = tool == SandboxTool.KNIFE
                    var lastSlashX = startWX
                    var lastSlashY = startWY
                    var totalMoveDist = 0f
                    var longPressTriggered = false
                    var prevScreen = startScreen

                    if (hitBody != null && tool == SandboxTool.GRAB) {
                        val extracted = physicsWorld.tryExtractOrgan(hitBody.id, startWX, startWY)
                        if (extracted != null) {
                            physicsWorld.startGrab(extracted.id, startWX, startWY)
                            isDraggingBody = true
                        } else {
                            physicsWorld.saveUndoSnapshot()
                            if (hitBody.isFrozen) {
                                isDraggingFrozenSelection = true
                            } else {
                                physicsWorld.startGrab(hitBody.id, startWX, startWY)
                                isDraggingBody = true
                            }
                        }
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (pressed.size >= 2) {
                            if (isDraggingBody) {
                                physicsWorld.endGrab()
                                isDraggingBody = false
                            }
                            isDraggingFrozenSelection = false
                            isSlashingKnife = false
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (abs(zoom - 1f) > 0.002f) {
                                onZoomCamera(zoom)
                            }
                            if (pan != Offset.Zero) {
                                val z = latestUi.cameraZoom
                                onPanCamera(-pan.x / z, -pan.y / z)
                            }
                            pressed.forEach { it.consume() }
                            continue
                        }

                        val change = pressed.first()
                        val delta = change.position - prevScreen
                        prevScreen = change.position
                        totalMoveDist += hypot(delta.x, delta.y)

                        val (wx, wy) = toWorld(change.position)
                        onUpdateFocus(wx, wy)

                        if (!longPressTriggered && totalMoveDist < 16f && (System.currentTimeMillis() - startTime) > 450L) {
                            longPressTriggered = true
                            if (isDraggingBody) {
                                physicsWorld.endGrab()
                                isDraggingBody = false
                            }
                            onLongPressWorld(wx, wy)
                        }

                        if (totalMoveDist > 8f) {
                            when {
                                isSlashingKnife -> {
                                    if (hypot(wx - lastSlashX, wy - lastSlashY) > 26f) {
                                        physicsWorld.slashAt(wx, wy)
                                        lastSlashX = wx
                                        lastSlashY = wy
                                    }
                                }
                                isDraggingBody -> {
                                    physicsWorld.moveGrab(wx, wy)
                                }
                                isDraggingFrozenSelection && hitBody != null -> {
                                    val z = latestUi.cameraZoom
                                    val targetIds = if (hitBody.id in latestUi.selectedBodyIds) {
                                        latestUi.selectedBodyIds
                                    } else {
                                        setOf(hitBody.id)
                                    }
                                    physicsWorld.moveFrozenBodies(targetIds, delta.x / z, delta.y / z)
                                }
                                else -> {
                                    val z = latestUi.cameraZoom
                                    onPanCamera(-delta.x / z, -delta.y / z)
                                }
                            }
                        }
                        change.consume()
                    }

                    if (isDraggingBody) {
                        physicsWorld.endGrab()
                        onSyncMeta()
                    } else if (isDraggingFrozenSelection) {
                        onSyncMeta()
                    } else if (!longPressTriggered && totalMoveDist <= 14f) {
                        onTapWorld(startWX, startWY)
                    }
                }
            }
    ) {
        // Trigger redraw each physics tick
        @Suppress("UNUSED_VARIABLE")
        val tick = uiState.physicsTickVersion

        val world = uiState.activeWorld
        val camX = uiState.cameraX
        val camY = uiState.cameraY
        val zoom = uiState.cameraZoom

        // Background fill
        drawRect(Color(world.bgColor))

        withTransform({
            translate(left = size.width * 0.5f, top = size.height * 0.5f)
            scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
            translate(left = -camX, top = -camY)
        }) {
            drawWorldEnvironment(world, uiState.showGrid)

            // Draw persistent floor/wall stains
            for (st in physicsWorld.worldStains) {
                drawOval(
                    color = Color(st.color).copy(alpha = st.alpha),
                    topLeft = Offset(st.x - st.width * 0.5f, st.y - st.height * 0.5f),
                    size = Size(st.width, st.height)
                )
            }

            // Draw joints (ropes, chains, welds, and optional skeletal debug)
            val bodyMap = HashMap<Int, PhysicsBody>(physicsWorld.bodies.size * 2)
            for (b in physicsWorld.bodies) bodyMap[b.id] = b

            for (j in physicsWorld.joints) {
                val a = bodyMap[j.bodyAId] ?: continue
                val b = bodyMap[j.bodyBId] ?: continue
                val cosA = cos(a.angle)
                val sinA = sin(a.angle)
                val cosB = cos(b.angle)
                val sinB = sin(b.angle)
                val ax = a.x + j.localAx * cosA - j.localAy * sinA
                val ay = a.y + j.localAx * sinA + j.localAy * cosA
                val bx = b.x + j.localBx * cosB - j.localBy * sinB
                val by = b.y + j.localBx * sinB + j.localBy * cosB

                when (j.kind) {
                    JointKind.ROPE -> {
                        drawLine(Color(0xFFC8A675), Offset(ax, ay), Offset(bx, by), strokeWidth = 4f, cap = StrokeCap.Round)
                    }
                    JointKind.CHAIN -> {
                        drawLine(
                            color = Color(0xFF3E444A),
                            start = Offset(ax, ay),
                            end = Offset(bx, by),
                            strokeWidth = 5.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                        )
                    }
                    JointKind.WELD -> {
                        drawLine(AccentOrange, Offset(ax, ay), Offset(bx, by), strokeWidth = 3f)
                        drawCircle(AccentYellow, 5f, Offset((ax + bx) * 0.5f, (ay + by) * 0.5f))
                    }
                    JointKind.SKELETAL -> {
                        if (j.stressRatio > 0.38f) {
                            val tensionCol = if (j.stressRatio > 0.78f) Color(0xFFE63946) else AccentOrange
                            drawLine(tensionCol, Offset(ax, ay), Offset(bx, by), strokeWidth = 3f + j.stressRatio * 2.5f)
                        } else if (uiState.showJointsOverlay) {
                            drawLine(MonkeyGreen, Offset(ax, ay), Offset(bx, by), strokeWidth = 2f)
                            drawCircle(AccentYellow, 3.5f, Offset(ax, ay))
                        }
                    }
                }
            }

            // Draw bodies
            for (b in physicsWorld.bodies) {
                val isSelected = b.id in uiState.selectedBodyIds
                val isPendingConnect = b.id == uiState.pendingConnectBodyId
                drawPhysicsBody(b, isSelected, isPendingConnect, uiState.showXrayAnatomy, uiState.physicsTickVersion)
            }

            // Draw stretchy cheese-pull connective tissue strands
            for (st in physicsWorld.tissueStrands) {
                val a = bodyMap[st.bodyAId] ?: continue
                val b = bodyMap[st.bodyBId] ?: continue
                val cosA = cos(a.angle)
                val sinA = sin(a.angle)
                val cosB = cos(b.angle)
                val sinB = sin(b.angle)
                val ax = a.x + st.localAx * cosA - st.localAy * sinA
                val ay = a.y + st.localAx * sinA + st.localAy * cosA
                val bx = b.x + st.localBx * cosB - st.localBy * sinB
                val by = b.y + st.localBx * sinB + st.localBy * cosB

                val dist = hypot(bx - ax, by - ay)
                val stretchRatio = ((dist - st.restLength) / (st.maxLength - st.restLength).coerceAtLeast(1f)).coerceIn(0f, 1f)
                val thickness = (st.baseThickness * (1f - stretchRatio * 0.78f)).coerceAtLeast(0.85f)

                val strandPath = Path().apply {
                    moveTo(ax, ay)
                    quadraticTo(st.midX, st.midY, bx, by)
                }
                drawPath(
                    path = strandPath,
                    color = Color(st.color).copy(alpha = 0.92f),
                    style = Stroke(width = thickness, cap = StrokeCap.Round)
                )
            }

            // Draw snap burst particles
            for (p in physicsWorld.snapParticles) {
                val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                drawCircle(Color(p.color).copy(alpha = alpha), p.radius, Offset(p.x, p.y))
            }

            // Draw dynamic blood particles
            for (bp in physicsWorld.bloodParticles) {
                val alpha = (bp.life / bp.maxLife).coerceIn(0.25f, 0.95f)
                drawCircle(Color(bp.color).copy(alpha = alpha), bp.radius, Offset(bp.x, bp.y))
            }

            // Draw active laser beams
            for (beam in physicsWorld.laserBeams) {
                val col = Color(beam.color)
                drawLine(col.copy(alpha = 0.35f), Offset(beam.startX, beam.startY), Offset(beam.endX, beam.endY), strokeWidth = 10f, cap = StrokeCap.Round)
                drawLine(col, Offset(beam.startX, beam.startY), Offset(beam.endX, beam.endY), strokeWidth = 3.5f, cap = StrokeCap.Round)
                drawCircle(Color.White, 4.5f, Offset(beam.endX, beam.endY))
            }

            // Draw flying firearm projectiles with tracer streaks
            for (proj in physicsWorld.projectiles) {
                val col = Color(proj.color)
                drawLine(col.copy(alpha = 0.55f), Offset(proj.prevX, proj.prevY), Offset(proj.x, proj.y), strokeWidth = 3f, cap = StrokeCap.Round)
                drawCircle(Color.White, 2.8f, Offset(proj.x, proj.y))
            }

            // Draw translucent water volume & animated surface wave
            if (physicsWorld.waterEnabled) {
                val waterTop = physicsWorld.waterSurfaceY
                val waterHeight = (PhysicsWorld.FLOOR_Y - waterTop).coerceAtLeast(0f)
                val isElec = physicsWorld.electrifiedWaterTimer > 0f
                val waterCol = if (isElec) Color(0xFF42C5E8) else Color(0xFF1D7FB8)
                val phase = (uiState.physicsTickVersion % 360L) * 0.14f
                val wavePath = Path().apply {
                    moveTo(PhysicsWorld.LEFT_WALL_X, waterTop)
                    var wx = PhysicsWorld.LEFT_WALL_X
                    while (wx <= PhysicsWorld.RIGHT_WALL_X) {
                        val wy = waterTop + sin(wx * 0.025f + phase) * 4.5f
                        lineTo(wx, wy)
                        wx += 60f
                    }
                    lineTo(PhysicsWorld.RIGHT_WALL_X, PhysicsWorld.FLOOR_Y)
                    lineTo(PhysicsWorld.LEFT_WALL_X, PhysicsWorld.FLOOR_Y)
                    close()
                }
                drawPath(wavePath, waterCol.copy(alpha = 0.36f))
                drawLine(
                    color = if (isElec) Color(0xFFFFEA61) else Color(0xFF7AE7FF),
                    start = Offset(PhysicsWorld.LEFT_WALL_X, waterTop),
                    end = Offset(PhysicsWorld.RIGHT_WALL_X, waterTop),
                    strokeWidth = 3.5f
                )
                if (isElec && waterHeight > 12f) {
                    val arcY = waterTop + waterHeight * 0.45f
                    drawLine(
                        color = Color(0xFF7AE7FF).copy(alpha = 0.7f),
                        start = Offset(PhysicsWorld.LEFT_WALL_X + 40f, arcY),
                        end = Offset(PhysicsWorld.RIGHT_WALL_X - 40f, arcY + sin(phase) * 14f),
                        strokeWidth = 2.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(28f, 18f), phase * 10f)
                    )
                }
            }

            // Draw jagged electric lightning arcs
            for (arc in physicsWorld.electricArcs) {
                val dx = arc.endX - arc.startX
                val dy = arc.endY - arc.startY
                val perpX = -dy * 0.12f
                val perpY = dx * 0.12f
                val p1 = Offset(arc.startX + dx * 0.33f + perpX, arc.startY + dy * 0.33f + perpY)
                val p2 = Offset(arc.startX + dx * 0.67f - perpX, arc.startY + dy * 0.67f - perpY)
                val path = Path().apply {
                    moveTo(arc.startX, arc.startY)
                    lineTo(p1.x, p1.y)
                    lineTo(p2.x, p2.y)
                    lineTo(arc.endX, arc.endY)
                }
                drawPath(path, Color(0xFF4CC9F0).copy(alpha = 0.65f), style = Stroke(7f, cap = StrokeCap.Round))
                drawPath(path, Color.White, style = Stroke(2.4f, cap = StrokeCap.Round))
            }

            // Draw explosion shockwaves and fireballs
            for (fl in physicsWorld.explosionFlashes) {
                val progress = 1f - (fl.life / fl.maxLife).coerceIn(0f, 1f)
                val alpha = (1f - progress).coerceIn(0f, 1f)
                val r = fl.maxRadius * (0.25f + 0.75f * progress)
                drawCircle(Color(0xFFFF6B35).copy(alpha = alpha * 0.45f), r * 0.72f, Offset(fl.x, fl.y))
                drawCircle(Color(0xFFFFD166).copy(alpha = alpha * 0.75f), r * 0.42f, Offset(fl.x, fl.y))
                drawCircle(Color(0xFFFFD166).copy(alpha = alpha), r, Offset(fl.x, fl.y), style = Stroke(6f * alpha))
            }

            // Draw active grab spring line
            val grabId = physicsWorld.grabbedBodyId
            if (grabId != null) {
                val gb = bodyMap[grabId]
                if (gb != null) {
                    drawLine(
                        color = AccentOrange,
                        start = Offset(gb.x, gb.y),
                        end = Offset(physicsWorld.grabTargetX, physicsWorld.grabTargetY),
                        strokeWidth = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                    drawCircle(AccentYellow, 10f, Offset(physicsWorld.grabTargetX, physicsWorld.grabTargetY), style = Stroke(3f))
                }
            }
        }
    }
}

private fun DrawScope.drawWorldEnvironment(world: WorldEntry, showGrid: Boolean) {
    val left = PhysicsWorld.LEFT_WALL_X
    val right = PhysicsWorld.RIGHT_WALL_X
    val top = PhysicsWorld.CEILING_Y
    val floor = PhysicsWorld.FLOOR_Y

    // Ambient themed background architecture
    when (world.theme) {
        WorldThemeType.CITY -> {
            val skylineColor = Color(0xFF4B5765)
            for (i in 0..11) {
                val bx = left + 120f + i * 210f
                val bh = 220f + ((i * 97) % 240)
                drawRect(skylineColor, Offset(bx, floor - bh), Size(140f, bh))
            }
        }
        WorldThemeType.FOREST -> {
            val treeColor = Color(0xFF3E5242)
            for (i in 0..10) {
                val tx = left + 160f + i * 230f
                drawRect(Color(0xFF42362B), Offset(tx - 16f, floor - 280f), Size(32f, 280f))
                drawCircle(treeColor, 95f, Offset(tx, floor - 310f))
            }
        }
        WorldThemeType.INDUSTRIAL_LAB, WorldThemeType.TEST_CHAMBER -> {
            val pillarColor = Color(world.gridColor).copy(alpha = 0.65f)
            for (i in 1..6) {
                val px = left + i * 380f
                drawRect(pillarColor, Offset(px, top), Size(42f, floor - top))
            }
        }
        else -> Unit
    }

    // Crisp sandbox grid
    if (showGrid) {
        val gridColor = Color(world.gridColor)
        val step = 100f
        var x = left
        while (x <= right) {
            drawLine(gridColor, Offset(x, top), Offset(x, floor), strokeWidth = 1.5f)
            x += step
        }
        var y = top
        while (y <= floor) {
            drawLine(gridColor, Offset(left, y), Offset(right, y), strokeWidth = 1.5f)
            y += step
        }
    }

    // Solid walls, ceiling, and floor
    val floorCol = Color(world.floorColor)
    val wallCol = Color(world.wallColor)
    val accentCol = Color(world.accentColor)

    drawRect(wallCol, Offset(left - 600f, top - 600f), Size(600f, floor - top + 1200f))
    drawRect(wallCol, Offset(right, top - 600f), Size(600f, floor - top + 1200f))
    drawRect(wallCol, Offset(left, top - 600f), Size(right - left, 600f))
    drawRect(floorCol, Offset(left - 600f, floor), Size(right - left + 1200f, 600f))

    // Accent trim along floor boundary
    drawLine(accentCol, Offset(left, floor), Offset(right, floor), strokeWidth = 4f)
    drawLine(Color(0xFF202225), Offset(left, top), Offset(right, top), strokeWidth = 4f)
    drawLine(Color(0xFF202225), Offset(left, top), Offset(left, floor), strokeWidth = 4f)
    drawLine(Color(0xFF202225), Offset(right, top), Offset(right, floor), strokeWidth = 4f)
}

private fun DrawScope.drawPhysicsBody(
    b: PhysicsBody,
    isSelected: Boolean,
    isPendingConnect: Boolean,
    showXrayAnatomy: Boolean,
    physicsTick: Long
) {
    val hw = b.scaledHalfW
    val hh = b.scaledHalfH
    val primary = Color(b.primaryColor)
    val accent = Color(b.accentColor)
    val flameFlicker = 0.85f + 0.25f * sin(physicsTick * 0.45f + b.id * 1.7f)

    withTransform({
        translate(left = b.x, top = b.y)
        rotate(degrees = b.angle * (180f / PI.toFloat()), pivot = Offset.Zero)
    }) {
        if (b.role == BodyRole.ORGAN && b.organType != null) {
            drawOrganGraphic(b.organType, Offset.Zero, hw)
        } else {
            when (b.shape) {
                ItemShape.MONKEY_RAGDOLL -> drawMonkeyPart(b, hw, hh, primary, accent, showXrayAnatomy)
                ItemShape.DUMMY_RAGDOLL -> drawDummyPart(b, hw, hh, primary, accent)
                ItemShape.WOOD_CRATE -> {
                    drawRect(primary, Offset(-hw, -hh), Size(hw * 2, hh * 2))
                    drawRect(accent, Offset(-hw, -hh), Size(hw * 2, hh * 2), style = Stroke(5f))
                    drawLine(accent, Offset(-hw + 4f, -hh + 4f), Offset(hw - 4f, hh - 4f), 4f)
                    drawLine(accent, Offset(hw - 4f, -hh + 4f), Offset(-hw + 4f, hh - 4f), 4f)
                }
            ItemShape.METAL_CRATE -> {
                drawRect(primary, Offset(-hw, -hh), Size(hw * 2, hh * 2))
                drawRect(accent, Offset(-hw, -hh), Size(hw * 2, hh * 2), style = Stroke(5f))
                drawRect(accent, Offset(-hw * 0.65f, -hh * 0.65f), Size(hw * 1.3f, hh * 1.3f), style = Stroke(2.5f))
            }
            ItemShape.OIL_BARREL, ItemShape.EXPLOSIVE_BARREL -> {
                drawRoundRect(primary, Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(6f, 6f))
                drawRect(accent, Offset(-hw, -hh * 0.25f), Size(hw * 2, hh * 0.5f))
                drawLine(Color(0xFF1A1C1E), Offset(-hw, -hh * 0.55f), Offset(hw, -hh * 0.55f), 3f)
                drawLine(Color(0xFF1A1C1E), Offset(-hw, hh * 0.55f), Offset(hw, hh * 0.55f), 3f)
                drawRect(Color(0xFF1A1C1E), Offset(-hw, -hh), Size(hw * 2, hh * 2), style = Stroke(2.5f))
            }
            ItemShape.CONCRETE_BLOCK -> {
                drawRect(primary, Offset(-hw, -hh), Size(hw * 2, hh * 2))
                drawRect(accent, Offset(-hw, -hh), Size(hw * 2, hh * 2), style = Stroke(3.5f))
                drawCircle(accent, 3f, Offset(-hw * 0.7f, 0f))
                drawCircle(accent, 3f, Offset(hw * 0.7f, 0f))
            }
            ItemShape.TIRE -> {
                drawCircle(primary, hw, Offset.Zero)
                drawCircle(accent, hw * 0.48f, Offset.Zero)
                drawCircle(Color(0xFF202224), hw * 0.22f, Offset.Zero)
                drawLine(Color(0xFF3A3E42), Offset(-hw * 0.45f, 0f), Offset(hw * 0.45f, 0f), 2.5f)
                drawLine(Color(0xFF3A3E42), Offset(0f, -hw * 0.45f), Offset(0f, hw * 0.45f), 2.5f)
            }
            ItemShape.CHAIR -> {
                drawRect(primary, Offset(-hw, hh * 0.05f), Size(hw * 2, hh * 0.24f))
                drawRect(primary, Offset(-hw, -hh), Size(hw * 0.35f, hh * 1.15f))
                drawRect(accent, Offset(-hw * 0.15f, hh * 0.28f), Size(hw * 0.3f, hh * 0.7f))
                drawRect(accent, Offset(-hw * 0.8f, hh * 0.85f), Size(hw * 1.6f, hh * 0.15f))
            }
            ItemShape.TABLE -> {
                drawRect(primary, Offset(-hw, -hh), Size(hw * 2, hh * 0.36f))
                drawRect(accent, Offset(-hw * 0.85f, -hh * 0.64f), Size(hw * 0.16f, hh * 1.64f))
                drawRect(accent, Offset(hw * 0.69f, -hh * 0.64f), Size(hw * 0.16f, hh * 1.64f))
            }
            ItemShape.PISTOL -> {
                drawRect(primary, Offset(-hw, -hh), Size(hw * 2, hh * 0.55f))
                drawRect(accent, Offset(-hw * 0.85f, -hh * 0.45f), Size(hw * 0.5f, hh * 1.45f))
                if (b.muzzleFlashTimer > 0f) {
                    drawCircle(Color(0xFFFFD166), 11f, Offset(hw + 8f, -hh * 0.7f))
                }
            }
            ItemShape.RIFLE -> {
                drawRect(primary, Offset(-hw, -hh * 0.45f), Size(hw * 2, hh * 0.6f))
                drawRect(accent, Offset(-hw * 0.95f, -hh * 0.2f), Size(hw * 0.45f, hh * 0.95f))
                drawRect(primary, Offset(0f, hh * 0.15f), Size(hw * 0.22f, hh * 0.85f))
                if (b.muzzleFlashTimer > 0f) {
                    drawCircle(Color(0xFFFFD166), 13f, Offset(hw + 9f, -hh * 0.15f))
                }
            }
            ItemShape.SHOTGUN -> {
                drawRect(primary, Offset(-hw * 0.35f, -hh * 0.45f), Size(hw * 1.35f, hh * 0.5f))
                drawRect(accent, Offset(-hw, -hh * 0.25f), Size(hw * 0.72f, hh * 0.75f))
                drawRect(accent, Offset(0f, hh * 0.05f), Size(hw * 0.45f, hh * 0.35f))
                if (b.muzzleFlashTimer > 0f) {
                    drawCircle(Color(0xFFFF8833), 15f, Offset(hw + 10f, -hh * 0.2f))
                }
            }
            ItemShape.SNIPER -> {
                drawRect(primary, Offset(-hw, -hh * 0.35f), Size(hw * 2, hh * 0.42f))
                drawRect(accent, Offset(-hw * 0.95f, -hh * 0.1f), Size(hw * 0.45f, hh * 0.8f))
                drawRect(accent, Offset(-hw * 0.25f, -hh * 0.85f), Size(hw * 0.55f, hh * 0.42f))
                if (b.muzzleFlashTimer > 0f) {
                    drawCircle(Color(0xFFFF8833), 16f, Offset(hw + 12f, -hh * 0.15f))
                }
            }
            ItemShape.BAT -> {
                drawRoundRect(primary, Offset(-hw, -hh * 0.8f), Size(hw * 2, hh * 1.6f), CornerRadius(6f, 6f))
                drawRect(accent, Offset(-hw, -hh * 0.7f), Size(hw * 0.65f, hh * 1.4f))
            }
            ItemShape.HAMMER -> {
                drawRect(accent, Offset(-hw, -hh * 0.2f), Size(hw * 1.6f, hh * 0.4f))
                drawRect(primary, Offset(hw * 0.42f, -hh), Size(hw * 0.58f, hh * 2))
            }
            ItemShape.SWORD -> {
                drawRect(primary, Offset(-hw * 0.35f, -hh * 0.38f), Size(hw * 1.35f, hh * 0.76f))
                drawRect(accent, Offset(-hw * 0.5f, -hh), Size(hw * 0.18f, hh * 2))
                drawRect(Color(0xFF4A3320), Offset(-hw, -hh * 0.35f), Size(hw * 0.5f, hh * 0.7f))
            }
            ItemShape.AXE -> {
                drawRect(accent, Offset(-hw, -hh * 0.18f), Size(hw * 1.85f, hh * 0.36f))
                drawRoundRect(primary, Offset(hw * 0.25f, -hh), Size(hw * 0.75f, hh * 1.35f), CornerRadius(8f, 8f))
            }
            ItemShape.SPEAR -> {
                drawRect(primary, Offset(-hw, -hh * 0.22f), Size(hw * 1.6f, hh * 0.44f))
                val tip = Path().apply {
                    moveTo(hw * 0.6f, -hh * 0.85f)
                    lineTo(hw, 0f)
                    lineTo(hw * 0.6f, hh * 0.85f)
                    close()
                }
                drawPath(tip, accent)
            }
            ItemShape.TNT_BOX -> {
                drawRect(primary, Offset(-hw, -hh), Size(hw * 2, hh * 2))
                drawRect(accent, Offset(-hw, -hh * 0.35f), Size(hw * 2, hh * 0.7f))
                drawRect(Color(0xFF201818), Offset(-hw, -hh), Size(hw * 2, hh * 2), style = Stroke(3f))
            }
            ItemShape.GRENADE -> {
                drawCircle(primary, hw, Offset.Zero)
                drawRect(accent, Offset(-hw * 0.3f, -hw * 1.25f), Size(hw * 0.6f, hw * 0.4f))
                drawCircle(accent, hw * 0.3f, Offset(hw * 0.55f, -hw * 1.0f), style = Stroke(2.5f))
                if (b.fuseTimer >= 0f) {
                    drawCircle(Color(0xFFE63946), 4.5f, Offset(0f, -hw * 0.4f))
                }
            }
            ItemShape.C4 -> {
                drawRoundRect(primary, Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(4f, 4f))
                drawRect(Color(0xFF22252A), Offset(-hw * 0.45f, -hh * 0.65f), Size(hw * 0.9f, hh * 1.3f))
                drawCircle(accent, 4f, Offset(0f, 0f))
            }
            ItemShape.LANDMINE -> {
                drawRoundRect(primary, Offset(-hw, -hh * 0.5f), Size(hw * 2, hh * 1.5f), CornerRadius(4f, 4f))
                drawRect(Color(0xFF2B3035), Offset(-hw * 0.4f, -hh), Size(hw * 0.8f, hh * 0.55f))
                if (b.isActivated) {
                    drawCircle(accent, 3.5f, Offset(0f, -hh * 0.72f))
                }
            }
            ItemShape.BATTERY -> {
                drawRect(primary, Offset(-hw, -hh * 0.8f), Size(hw * 2, hh * 1.8f))
                drawRect(accent, Offset(-hw * 0.65f, -hh), Size(hw * 0.35f, hh * 0.22f))
                drawRect(accent, Offset(hw * 0.3f, -hh), Size(hw * 0.35f, hh * 0.22f))
                val boltCol = if (b.isActivated) Color(0xFF7ED321) else accent
                drawLine(boltCol, Offset(0f, -hh * 0.2f), Offset(-hw * 0.2f, hh * 0.15f), 3f)
                drawLine(boltCol, Offset(-hw * 0.2f, hh * 0.15f), Offset(hw * 0.2f, hh * 0.15f), 3f)
                drawLine(boltCol, Offset(hw * 0.2f, hh * 0.15f), Offset(0f, hh * 0.5f), 3f)
            }
            ItemShape.MONITOR -> {
                drawRect(primary, Offset(-hw, -hh), Size(hw * 2, hh * 1.55f))
                val screenCol = when {
                    b.isBroken -> Color(0xFF1A1D20)
                    b.isActivated -> Color(0xFF69F0AE)
                    else -> accent
                }
                drawRect(screenCol, Offset(-hw * 0.82f, -hh * 0.8f), Size(hw * 1.64f, hh * 1.15f))
                if (b.isBroken) {
                    drawLine(Color(0xFF8A929A), Offset(-hw * 0.5f, -hh * 0.5f), Offset(hw * 0.4f, hh * 0.2f), 2f)
                    drawLine(Color(0xFF8A929A), Offset(hw * 0.3f, -hh * 0.6f), Offset(-hw * 0.2f, hh * 0.1f), 2f)
                }
                drawRect(primary, Offset(-hw * 0.25f, hh * 0.55f), Size(hw * 0.5f, hh * 0.45f))
            }
            ItemShape.THRUSTER -> {
                drawRoundRect(primary, Offset(-hw, -hh), Size(hw * 1.75f, hh * 2), CornerRadius(5f, 5f))
                drawRect(accent, Offset(-hw * 1.05f, -hh * 0.7f), Size(hw * 0.28f, hh * 1.4f))
                drawCircle(if (b.isActivated) Color(0xFF7ED321) else Color(0xFF202224), 4f, Offset(0f, 0f))
            }
            ItemShape.LASER -> {
                drawRect(primary, Offset(-hw, -hh * 0.8f), Size(hw * 1.75f, hh * 1.6f))
                drawRect(accent, Offset(hw * 0.65f, -hh * 0.5f), Size(hw * 0.35f, hh))
                drawCircle(if (b.isActivated) accent else Color(0xFF202224), 4f, Offset(-hw * 0.2f, 0f))
            }
            ItemShape.TORCH -> {
                drawRoundRect(primary, Offset(-hw, -hh * 0.55f), Size(hw * 1.65f, hh * 1.1f), CornerRadius(4f, 4f))
                drawRect(Color(0xFF3A3E42), Offset(hw * 0.45f, -hh * 0.7f), Size(hw * 0.25f, hh * 1.4f))
                if (b.isActivated || b.isBurning) {
                    drawCircle(accent.copy(alpha = 0.88f), hh * 0.95f * flameFlicker, Offset(hw * 0.9f, 0f))
                    drawCircle(Color(0xFFFFD166), hh * 0.54f * flameFlicker, Offset(hw * 0.95f, 0f))
                } else {
                    drawCircle(Color(0xFF26292C), hh * 0.65f, Offset(hw * 0.8f, 0f))
                }
            }
            ItemShape.TESLA_COIL -> {
                drawRect(primary, Offset(-hw * 0.85f, hh * 0.45f), Size(hw * 1.7f, hh * 0.55f))
                drawRect(Color(0xFFB87333), Offset(-hw * 0.36f, -hh * 0.45f), Size(hw * 0.72f, hh * 0.9f))
                for (r in -1..1) {
                    drawLine(Color(0xFFE5B822), Offset(-hw * 0.42f, r * hh * 0.22f), Offset(hw * 0.42f, r * hh * 0.22f), 2.5f)
                }
                drawOval(primary, Offset(-hw * 0.72f, -hh), Size(hw * 1.44f, hh * 0.52f))
                drawCircle(if (b.isActivated) accent else Color(0xFF262A2E), hw * 0.26f, Offset(0f, -hh * 0.74f))
            }
            ItemShape.UTILITY_CART -> {
                drawRect(primary, Offset(-hw, -hh), Size(hw * 2, hh * 2))
                drawRect(accent, Offset(-hw, -hh), Size(hw * 2, hh * 2), style = Stroke(3.5f))
                drawRect(accent, Offset(-hw * 0.95f, -hh * 2.1f), Size(hw * 0.16f, hh * 1.2f))
            }
            ItemShape.MOTOR_BUGGY -> {
                drawRoundRect(primary, Offset(-hw, -hh * 0.5f), Size(hw * 2, hh * 1.5f), CornerRadius(6f, 6f))
                drawRect(accent, Offset(-hw * 0.5f, -hh * 1.2f), Size(hw * 0.85f, hh * 0.75f), style = Stroke(4f))
                drawCircle(if (b.isActivated) Color(0xFFFFD166) else Color(0xFF454B52), 5f, Offset(hw * 0.85f, -hh * 0.15f))
            }
            ItemShape.SPRING_BLOCK -> {
                drawRect(Color(0xFF474A4E), Offset(-hw, -hh), Size(hw * 2, hh * 0.25f))
                drawRect(Color(0xFF474A4E), Offset(-hw, hh * 0.75f), Size(hw * 2, hh * 0.25f))
                val p = Path().apply {
                    moveTo(-hw * 0.7f, -hh * 0.75f)
                    lineTo(hw * 0.7f, -hh * 0.25f)
                    lineTo(-hw * 0.7f, hh * 0.25f)
                    lineTo(hw * 0.7f, hh * 0.75f)
                }
                drawPath(p, primary, style = Stroke(5f, cap = StrokeCap.Round))
            }
            }
        }

        // Charring & burning glow overlays
        if (b.charAmount > 0.04f) {
            drawRect(
                color = Color(0xFF141110).copy(alpha = (b.charAmount * 0.75f).coerceIn(0f, 0.78f)),
                topLeft = Offset(-hw, -hh),
                size = Size(hw * 2, hh * 2)
            )
        }
        if (b.isBurning && b.shape != ItemShape.TORCH) {
            drawRect(
                color = Color(0xFFFF6B35).copy(alpha = (0.42f * flameFlicker).coerceIn(0.2f, 0.7f)),
                topLeft = Offset(-hw - 2f, -hh - 2f),
                size = Size(hw * 2 + 4f, hh * 2 + 4f),
                style = Stroke(3.5f)
            )
            drawCircle(
                color = Color(0xFFFFB703).copy(alpha = 0.6f),
                radius = (hw.coerceAtMost(hh) * 0.42f * flameFlicker).coerceIn(4f, 16f),
                center = Offset(0f, -hh - 4f)
            )
        }
        if (b.shockTimer > 0f) {
            drawRect(
                color = Color(0xFF7AE7FF),
                topLeft = Offset(-hw - 3f, -hh - 3f),
                size = Size(hw * 2 + 6f, hh * 2 + 6f),
                style = Stroke(3f)
            )
        }

        // Persistent surface blood stains on props, weapons, and body parts
        for (st in b.surfaceStains) {
            drawCircle(Color(st.color).copy(alpha = st.alpha), st.radius, Offset(st.localX, st.localY))
        }

        // Selection or Frozen Border Indicator
        if (b.isFrozen) {
            drawRect(
                color = Color(0xFF4CC9F0),
                topLeft = Offset(-hw - 3f, -hh - 3f),
                size = Size(hw * 2 + 6f, hh * 2 + 6f),
                style = Stroke(2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f))
            )
        }
        if (isSelected || isPendingConnect) {
            val selColor = if (isPendingConnect) MonkeyGreen else AccentYellow
            drawRect(
                color = selColor,
                topLeft = Offset(-hw - 5f, -hh - 5f),
                size = Size(hw * 2 + 10f, hh * 2 + 10f),
                style = Stroke(3f)
            )
        }
    }
}

private fun DrawScope.drawMonkeyPart(
    b: PhysicsBody,
    hw: Float,
    hh: Float,
    fur: Color,
    muzzle: Color,
    showXrayAnatomy: Boolean
) {
    val variant = b.monkeyVariant
    val outline = Color(0xFF1A1512)
    val isSkeleton = variant == MonkeyVariant.SKELETON
    val isRobot = variant == MonkeyVariant.ROBOT
    val isZombie = variant == MonkeyVariant.ZOMBIE

    when (b.role) {
        BodyRole.EAR -> {
            if (isSkeleton) {
                drawCircle(Color(0xFF8C867B), hw * 0.72f, Offset.Zero)
            } else {
                drawCircle(fur, hw, Offset.Zero)
                drawCircle(muzzle, hw * 0.58f, Offset.Zero)
                drawCircle(outline, hw, Offset.Zero, style = Stroke(1.8f))
            }
        }
        BodyRole.JAW -> {
            val jawColor = if (isSkeleton) fur else muzzle
            drawRoundRect(jawColor, Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(5f, 5f))
            drawRoundRect(outline, Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(5f, 5f), style = Stroke(1.8f))
            if (isSkeleton || isZombie || b.expression == MonkeyExpression.ANGRY) {
                for (t in -2..2) {
                    val tx = t * hw * 0.34f
                    drawRect(Color.White, Offset(tx - hw * 0.1f, -hh * 0.85f), Size(hw * 0.2f, hh * 0.75f))
                }
            }
        }
        BodyRole.HEAD -> {
            drawCircle(fur, hw, Offset.Zero)
            drawCircle(outline, hw, Offset.Zero, style = Stroke(2f))

            if (isSkeleton) {
                val socket = muzzle
                drawCircle(socket, hw * 0.3f, Offset(-hw * 0.36f, -hw * 0.16f))
                drawCircle(socket, hw * 0.3f, Offset(hw * 0.36f, -hw * 0.16f))
                drawOval(socket, Offset(-hw * 0.14f, hw * 0.16f), Size(hw * 0.28f, hw * 0.26f))
                if (b.expression != MonkeyExpression.DEAD) {
                    drawCircle(AccentOrange, hw * 0.09f, Offset(-hw * 0.36f, -hw * 0.16f))
                    drawCircle(AccentOrange, hw * 0.09f, Offset(hw * 0.36f, -hw * 0.16f))
                }
            } else {
                // Muzzle
                drawOval(muzzle, Offset(-hw * 0.74f, -hw * 0.04f), Size(hw * 1.48f, hw * 0.92f))

                if (isRobot) {
                    drawRect(Color(0xFF20252A), Offset(-hw * 0.72f, -hw * 0.45f), Size(hw * 1.44f, hw * 0.38f))
                    val ledColor = when (b.expression) {
                        MonkeyExpression.PAIN, MonkeyExpression.ANGRY -> Color(0xFFE63946)
                        MonkeyExpression.DEAD -> Color(0xFF454B52)
                        else -> muzzle
                    }
                    drawCircle(ledColor, hw * 0.16f, Offset(-hw * 0.34f, -hw * 0.26f))
                    drawCircle(ledColor, hw * 0.16f, Offset(hw * 0.34f, -hw * 0.26f))
                    // Speaker grille
                    for (g in -1..1) {
                        drawLine(outline, Offset(g * hw * 0.22f, hw * 0.22f), Offset(g * hw * 0.22f, hw * 0.62f), 2.2f)
                    }
                } else {
                    val eyeY = -hw * 0.24f
                    val eyeOffX = hw * 0.36f
                    val eyeR = hw * 0.33f
                    val leftEyeRemoved = b.organs.any { it.type == OrganType.EYE_L && it.removed }
                    val rightEyeRemoved = b.organs.any { it.type == OrganType.EYE_R && it.removed }

                    when (b.expression) {
                        MonkeyExpression.DEAD -> {
                            if (leftEyeRemoved) {
                                drawCircle(Color(0xFF4B0E12), eyeR * 0.85f, Offset(-eyeOffX, eyeY))
                            } else {
                                drawLine(outline, Offset(-eyeOffX - eyeR * 0.55f, eyeY - eyeR * 0.55f), Offset(-eyeOffX + eyeR * 0.55f, eyeY + eyeR * 0.55f), 3f)
                                drawLine(outline, Offset(-eyeOffX + eyeR * 0.55f, eyeY - eyeR * 0.55f), Offset(-eyeOffX - eyeR * 0.55f, eyeY + eyeR * 0.55f), 3f)
                            }
                            if (rightEyeRemoved) {
                                drawCircle(Color(0xFF4B0E12), eyeR * 0.85f, Offset(eyeOffX, eyeY))
                            } else {
                                drawLine(outline, Offset(eyeOffX - eyeR * 0.55f, eyeY - eyeR * 0.55f), Offset(eyeOffX + eyeR * 0.55f, eyeY + eyeR * 0.55f), 3f)
                                drawLine(outline, Offset(eyeOffX + eyeR * 0.55f, eyeY - eyeR * 0.55f), Offset(eyeOffX - eyeR * 0.55f, eyeY + eyeR * 0.55f), 3f)
                            }
                        }
                        MonkeyExpression.UNCONSCIOUS -> {
                            if (leftEyeRemoved) {
                                drawCircle(Color(0xFF4B0E12), eyeR * 0.85f, Offset(-eyeOffX, eyeY))
                            } else {
                                drawLine(outline, Offset(-eyeOffX - eyeR * 0.65f, eyeY), Offset(-eyeOffX + eyeR * 0.65f, eyeY), 3f, StrokeCap.Round)
                            }
                            if (rightEyeRemoved) {
                                drawCircle(Color(0xFF4B0E12), eyeR * 0.85f, Offset(eyeOffX, eyeY))
                            } else {
                                drawLine(outline, Offset(eyeOffX - eyeR * 0.65f, eyeY), Offset(eyeOffX + eyeR * 0.65f, eyeY), 3f, StrokeCap.Round)
                            }
                        }
                        else -> {
                            val sclera = if (isZombie) Color(0xFFDCE6B8) else Color.White
                            val dx = b.lookTargetX - b.x
                            val dy = b.lookTargetY - b.y
                            val localAngle = atan2(dy, dx) - b.angle
                            val pupilShift = eyeR * 0.34f
                            val px = cos(localAngle) * pupilShift
                            val py = sin(localAngle) * pupilShift

                            val pupilR = when (b.expression) {
                                MonkeyExpression.SCARED, MonkeyExpression.SURPRISED -> eyeR * 0.36f
                                else -> eyeR * 0.55f
                            }
                            val pupilCol = if (isZombie) Color(0xFF7A2828) else Color(0xFF141618)

                            if (leftEyeRemoved) {
                                drawCircle(Color(0xFF4B0E12), eyeR * 0.85f, Offset(-eyeOffX, eyeY))
                            } else {
                                drawCircle(sclera, eyeR, Offset(-eyeOffX, eyeY))
                                drawCircle(pupilCol, pupilR, Offset(-eyeOffX + px, eyeY + py))
                                drawCircle(Color.White, pupilR * 0.34f, Offset(-eyeOffX + px - 1.5f, eyeY + py - 1.5f))
                            }
                            if (rightEyeRemoved) {
                                drawCircle(Color(0xFF4B0E12), eyeR * 0.85f, Offset(eyeOffX, eyeY))
                            } else {
                                drawCircle(sclera, if (isZombie) eyeR * 0.8f else eyeR, Offset(eyeOffX, eyeY))
                                drawCircle(pupilCol, pupilR, Offset(eyeOffX + px, eyeY + py))
                                drawCircle(Color.White, pupilR * 0.34f, Offset(eyeOffX + px - 1.5f, eyeY + py - 1.5f))
                            }
                        }
                    }

                    // Eyebrows
                    val browY = eyeY - eyeR * 1.08f
                    when (b.expression) {
                        MonkeyExpression.ANGRY -> {
                            drawLine(outline, Offset(-eyeOffX - eyeR * 0.7f, browY - 3f), Offset(-eyeOffX + eyeR * 0.6f, browY + 3f), 3f)
                            drawLine(outline, Offset(eyeOffX - eyeR * 0.6f, browY + 3f), Offset(eyeOffX + eyeR * 0.7f, browY - 3f), 3f)
                        }
                        MonkeyExpression.SAD, MonkeyExpression.SCARED, MonkeyExpression.PAIN -> {
                            drawLine(outline, Offset(-eyeOffX - eyeR * 0.6f, browY + 3f), Offset(-eyeOffX + eyeR * 0.6f, browY - 3f), 2.8f)
                            drawLine(outline, Offset(eyeOffX - eyeR * 0.6f, browY - 3f), Offset(eyeOffX + eyeR * 0.6f, browY + 3f), 2.8f)
                        }
                        MonkeyExpression.SURPRISED -> {
                            drawLine(outline, Offset(-eyeOffX - eyeR * 0.6f, browY - 4f), Offset(-eyeOffX + eyeR * 0.6f, browY - 4f), 2.8f)
                            drawLine(outline, Offset(eyeOffX - eyeR * 0.6f, browY - 4f), Offset(eyeOffX + eyeR * 0.6f, browY - 4f), 2.8f)
                        }
                        else -> Unit
                    }

                    // Nostrils
                    drawCircle(Color(0xFF2B1D16), hw * 0.07f, Offset(-hw * 0.14f, hw * 0.12f))
                    drawCircle(Color(0xFF2B1D16), hw * 0.07f, Offset(hw * 0.14f, hw * 0.12f))

                    // Zombie stitch scar
                    if (isZombie) {
                        drawLine(Color(0xFF3E2424), Offset(-hw * 0.55f, -hw * 0.62f), Offset(-hw * 0.15f, -hw * 0.48f), 2f)
                    }

                    // Mouth
                    when (b.expression) {
                        MonkeyExpression.HAPPY -> {
                            drawArc(Color(0xFF2B1313), 10f, 160f, true, Offset(-hw * 0.36f, hw * 0.22f), Size(hw * 0.72f, hw * 0.42f))
                        }
                        MonkeyExpression.SURPRISED, MonkeyExpression.PAIN, MonkeyExpression.SCARED -> {
                            drawRect(Color(0xFF2B1313), Offset(-hw * 0.34f, hw * 0.26f), Size(hw * 0.68f, hw * 0.4f))
                            drawOval(Color(0xFFE06C75), Offset(-hw * 0.18f, hw * 0.46f), Size(hw * 0.36f, hw * 0.16f))
                        }
                        MonkeyExpression.SAD -> {
                            drawArc(outline, 195f, 150f, false, Offset(-hw * 0.3f, hw * 0.36f), Size(hw * 0.6f, hw * 0.3f), style = Stroke(2.8f))
                        }
                        MonkeyExpression.ANGRY -> {
                            drawRect(Color(0xFF2B1313), Offset(-hw * 0.36f, hw * 0.32f), Size(hw * 0.72f, hw * 0.22f))
                            drawLine(Color.White, Offset(-hw * 0.3f, hw * 0.42f), Offset(hw * 0.3f, hw * 0.42f), 2.5f)
                        }
                        MonkeyExpression.DEAD -> {
                            drawLine(outline, Offset(-hw * 0.28f, hw * 0.38f), Offset(hw * 0.28f, hw * 0.38f), 2.5f)
                            drawOval(Color(0xFFD96B75), Offset(hw * 0.04f, hw * 0.38f), Size(hw * 0.22f, hw * 0.34f))
                        }
                        MonkeyExpression.UNCONSCIOUS, MonkeyExpression.NEUTRAL -> {
                            drawLine(outline, Offset(-hw * 0.28f, hw * 0.42f), Offset(hw * 0.28f, hw * 0.42f), 2.8f, StrokeCap.Round)
                        }
                    }
                }
            }
        }
        BodyRole.CHEST -> {
            drawRoundRect(fur, Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(7f, 7f))
            if (isSkeleton) {
                drawLine(muzzle, Offset(0f, -hh * 0.8f), Offset(0f, hh * 0.8f), 4f)
                for (r in -1..1) {
                    drawLine(muzzle, Offset(-hw * 0.75f, r * hh * 0.45f), Offset(hw * 0.75f, r * hh * 0.45f), 3.5f)
                }
            } else if (isRobot) {
                drawRect(Color(0xFF39414A), Offset(-hw * 0.62f, -hh * 0.52f), Size(hw * 1.24f, hh * 1.04f))
                drawCircle(muzzle, hw * 0.25f, Offset.Zero)
            } else {
                drawOval(muzzle, Offset(-hw * 0.6f, -hh * 0.5f), Size(hw * 1.2f, hh * 1.2f))
            }
            drawRoundRect(outline, Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(7f, 7f), style = Stroke(2f))
        }
        BodyRole.ABDOMEN -> {
            drawRoundRect(fur, Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(6f, 6f))
            if (isSkeleton) {
                drawLine(muzzle, Offset(0f, -hh * 0.8f), Offset(0f, hh * 0.8f), 4f)
                drawRect(fur, Offset(-hw * 0.7f, hh * 0.35f), Size(hw * 1.4f, hh * 0.5f))
            } else if (!isRobot) {
                drawOval(muzzle, Offset(-hw * 0.58f, -hh * 0.6f), Size(hw * 1.16f, hh * 1.25f))
            }
            drawRoundRect(outline, Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(6f, 6f), style = Stroke(2f))
        }
        BodyRole.TAIL -> {
            drawRoundRect(fur, Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(hh, hh))
            drawRoundRect(outline, Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(hh, hh), style = Stroke(1.6f))
        }
        else -> {
            if (isSkeleton) {
                drawRect(fur, Offset(-hw * 0.42f, -hh), Size(hw * 0.84f, hh * 2))
                drawCircle(fur, hw * 0.72f, Offset(0f, -hh * 0.78f))
                drawCircle(fur, hw * 0.72f, Offset(0f, hh * 0.78f))
            } else {
                drawRoundRect(fur, Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(hw * 0.7f, hw * 0.7f))
                if (b.role == BodyRole.LOWER_ARM || b.role == BodyRole.LOWER_LEG) {
                    val tipCol = if (isRobot) Color(0xFF39414A) else muzzle
                    drawCircle(tipCol, hw * 0.92f, Offset(0f, hh * 0.72f))
                }
                drawRoundRect(outline, Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(hw * 0.7f, hw * 0.7f), style = Stroke(1.8f))
            }
        }
    }

    // Exposed wound cavity
    if (b.woundOpenness > 0.05f && !isSkeleton) {
        val cavityCol = when (variant) {
            MonkeyVariant.ROBOT -> Color(0xFF1A1E24)
            MonkeyVariant.ZOMBIE -> Color(0xFF3E4D24)
            else -> Color(0xFF5A0E14)
        }
        val rimCol = when (variant) {
            MonkeyVariant.ROBOT -> Color(0xFFE5B822)
            MonkeyVariant.ZOMBIE -> Color(0xFF6B8042)
            else -> Color(0xFF9C1B24)
        }
        val cw = hw * (0.45f + 0.85f * b.woundOpenness).coerceAtMost(1.45f)
        val ch = hh * (0.35f + 0.78f * b.woundOpenness).coerceAtMost(1.35f)
        drawOval(cavityCol, Offset(-cw * 0.5f, -ch * 0.5f), Size(cw, ch))
        drawOval(rimCol, Offset(-cw * 0.5f, -ch * 0.5f), Size(cw, ch), style = Stroke(2.2f * b.scale))
    }

    // Internal organs (visible when wound opens or X-ray anatomy toggle is enabled)
    if (b.organs.isNotEmpty()) {
        for (org in b.organs) {
            if (!org.removed && (org.exposed || showXrayAnatomy)) {
                val center = Offset(org.localX * b.scale, org.localY * b.scale)
                val isXrayOnly = showXrayAnatomy && !org.exposed
                drawOrganGraphic(org.type, center, org.radius * b.scale, isXray = isXrayOnly)
            }
        }
    }

    // Blunt bone fracture crack line
    if (b.isFractured) {
        val fracPath = Path().apply {
            moveTo(-hw * 0.55f, -hh * 0.35f)
            lineTo(-hw * 0.1f, -hh * 0.05f)
            lineTo(hw * 0.22f, -hh * 0.2f)
            lineTo(hw * 0.52f, hh * 0.32f)
        }
        drawPath(fracPath, Color(0xFFF2ECE1), style = Stroke(2.4f * b.scale, cap = StrokeCap.Round))
    }

    // Exposed detachment stump marks
    if (b.stumpMarks.isNotEmpty()) {
        val stumpCol = when (variant) {
            MonkeyVariant.ROBOT -> Color(0xFFE5B822)
            MonkeyVariant.SKELETON -> Color(0xFFB5ADA0)
            MonkeyVariant.ZOMBIE -> Color(0xFF4F5E2B)
            else -> Color(0xFFA82020)
        }
        for (stump in b.stumpMarks) {
            drawCircle(stumpCol, 4.5f * b.scale, Offset(stump.localX, stump.localY))
            drawCircle(Color(0xFFE8D8C8), 1.8f * b.scale, Offset(stump.localX, stump.localY))
        }
    }
}

private fun DrawScope.drawOrganGraphic(
    type: OrganType,
    center: Offset,
    r: Float,
    isXray: Boolean = false
) {
    val alpha = if (isXray) 0.78f else 0.98f
    val outlineCol = if (isXray) Color(0xFF4CC9F0).copy(alpha = 0.85f) else Color(0xFF2B0A0D)

    when (type) {
        OrganType.BRAIN -> {
            val col = Color(0xFFE89CA8).copy(alpha = alpha)
            drawOval(col, Offset(center.x - r, center.y - r * 0.8f), Size(r * 2f, r * 1.6f))
            drawLine(outlineCol, Offset(center.x, center.y - r * 0.75f), Offset(center.x, center.y + r * 0.75f), 1.6f)
            drawOval(outlineCol, Offset(center.x - r, center.y - r * 0.8f), Size(r * 2f, r * 1.6f), style = Stroke(1.6f))
        }
        OrganType.EYE_L, OrganType.EYE_R -> {
            drawCircle(Color.White.copy(alpha = alpha), r, center)
            drawCircle(Color(0xFF3A7D44).copy(alpha = alpha), r * 0.5f, center)
            drawCircle(Color(0xFF141618).copy(alpha = alpha), r * 0.28f, center)
            drawCircle(outlineCol, r, center, style = Stroke(1.4f))
        }
        OrganType.HEART -> {
            val col = Color(0xFFD92B3A).copy(alpha = alpha)
            drawCircle(col, r * 0.56f, Offset(center.x - r * 0.3f, center.y - r * 0.15f))
            drawCircle(col, r * 0.56f, Offset(center.x + r * 0.3f, center.y - r * 0.15f))
            val tri = Path().apply {
                moveTo(center.x - r * 0.82f, center.y)
                lineTo(center.x + r * 0.82f, center.y)
                lineTo(center.x, center.y + r * 0.92f)
                close()
            }
            drawPath(tri, col)
            drawCircle(outlineCol, r * 0.9f, center, style = Stroke(1.2f))
        }
        OrganType.LUNGS -> {
            val col = Color(0xFFE07A88).copy(alpha = alpha)
            drawOval(col, Offset(center.x - r * 1.02f, center.y - r * 0.72f), Size(r * 0.85f, r * 1.44f))
            drawOval(col, Offset(center.x + r * 0.17f, center.y - r * 0.72f), Size(r * 0.85f, r * 1.44f))
            drawOval(outlineCol, Offset(center.x - r * 1.02f, center.y - r * 0.72f), Size(r * 0.85f, r * 1.44f), style = Stroke(1.4f))
            drawOval(outlineCol, Offset(center.x + r * 0.17f, center.y - r * 0.72f), Size(r * 0.85f, r * 1.44f), style = Stroke(1.4f))
        }
        OrganType.STOMACH -> {
            val col = Color(0xFFD68C7C).copy(alpha = alpha)
            drawOval(col, Offset(center.x - r * 0.88f, center.y - r * 0.65f), Size(r * 1.76f, r * 1.3f))
            drawOval(outlineCol, Offset(center.x - r * 0.88f, center.y - r * 0.65f), Size(r * 1.76f, r * 1.3f), style = Stroke(1.4f))
        }
        OrganType.INTESTINES -> {
            val col = Color(0xFFDFA295).copy(alpha = alpha)
            drawRoundRect(col, Offset(center.x - r * 0.95f, center.y - r * 0.65f), Size(r * 1.9f, r * 1.3f), CornerRadius(r * 0.5f, r * 0.5f))
            drawLine(outlineCol, Offset(center.x - r * 0.7f, center.y - r * 0.2f), Offset(center.x + r * 0.7f, center.y - r * 0.2f), 1.5f)
            drawLine(outlineCol, Offset(center.x - r * 0.7f, center.y + r * 0.2f), Offset(center.x + r * 0.7f, center.y + r * 0.2f), 1.5f)
            drawRoundRect(outlineCol, Offset(center.x - r * 0.95f, center.y - r * 0.65f), Size(r * 1.9f, r * 1.3f), CornerRadius(r * 0.5f, r * 0.5f), style = Stroke(1.4f))
        }
        OrganType.LIVER -> {
            val col = Color(0xFF8C272E).copy(alpha = alpha)
            drawOval(col, Offset(center.x - r * 0.95f, center.y - r * 0.58f), Size(r * 1.9f, r * 1.16f))
            drawOval(outlineCol, Offset(center.x - r * 0.95f, center.y - r * 0.58f), Size(r * 1.9f, r * 1.16f), style = Stroke(1.4f))
        }
        OrganType.KIDNEYS -> {
            val col = Color(0xFFA6343E).copy(alpha = alpha)
            drawOval(col, Offset(center.x - r * 0.95f, center.y - r * 0.5f), Size(r * 0.72f, r * 1.0f))
            drawOval(col, Offset(center.x + r * 0.23f, center.y - r * 0.5f), Size(r * 0.72f, r * 1.0f))
            drawOval(outlineCol, Offset(center.x - r * 0.95f, center.y - r * 0.5f), Size(r * 0.72f, r * 1.0f), style = Stroke(1.3f))
            drawOval(outlineCol, Offset(center.x + r * 0.23f, center.y - r * 0.5f), Size(r * 0.72f, r * 1.0f), style = Stroke(1.3f))
        }
    }
}

private fun DrawScope.drawDummyPart(
    b: PhysicsBody,
    hw: Float,
    hh: Float,
    bodyCol: Color,
    accent: Color
) {
    drawRoundRect(bodyCol, Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(5f, 5f))
    drawRoundRect(Color(0xFF202224), Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(5f, 5f), style = Stroke(2f))
    when (b.role) {
        BodyRole.HEAD -> {
            drawRect(accent, Offset(-hw * 0.65f, -hh * 0.35f), Size(hw * 1.3f, hh * 0.35f))
            drawCircle(accent, 3f, Offset(0f, hh * 0.35f))
        }
        BodyRole.TORSO -> {
            drawCircle(accent, hw * 0.5f, Offset.Zero)
            drawLine(bodyCol, Offset(-hw * 0.45f, 0f), Offset(hw * 0.45f, 0f), 2f)
            drawLine(bodyCol, Offset(0f, -hw * 0.45f), Offset(0f, hw * 0.45f), 2f)
        }
        else -> {
            drawCircle(accent, 3f, Offset(0f, -hh * 0.65f))
            drawCircle(accent, 3f, Offset(0f, hh * 0.65f))
        }
    }
    if (b.isBroken || b.health < 55f) {
        drawLine(Color(0xFF202224), Offset(-hw * 0.5f, -hh * 0.4f), Offset(hw * 0.35f, hh * 0.2f), 2f)
        drawLine(Color(0xFF202224), Offset(hw * 0.2f, -hh * 0.2f), Offset(-hw * 0.3f, hh * 0.45f), 2f)
    }
}
