package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.CatalogItem
import com.example.model.ItemShape

@Composable
fun CatalogItemThumbnail(
    item: CatalogItem,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val primary = Color(item.primaryColor)
        val accent = Color(item.accentColor)

        when (item.shape) {
            ItemShape.MONKEY_RAGDOLL -> {
                val variant = item.monkeyVariant
                drawCircle(primary, w * 0.12f, Offset(cx - w * 0.25f, cy - h * 0.2f))
                drawCircle(primary, w * 0.12f, Offset(cx + w * 0.25f, cy - h * 0.2f))
                drawRoundRect(primary, Offset(cx - w * 0.16f, cy + h * 0.02f), Size(w * 0.32f, h * 0.34f), CornerRadius(4f, 4f))
                drawCircle(primary, w * 0.25f, Offset(cx, cy - h * 0.18f))
                if (variant == com.example.model.MonkeyVariant.SKELETON) {
                    drawCircle(accent, w * 0.07f, Offset(cx - w * 0.09f, cy - h * 0.2f))
                    drawCircle(accent, w * 0.07f, Offset(cx + w * 0.09f, cy - h * 0.2f))
                    drawLine(accent, Offset(cx - w * 0.1f, cy + h * 0.12f), Offset(cx + w * 0.1f, cy + h * 0.12f), 2f)
                    drawLine(accent, Offset(cx - w * 0.1f, cy + h * 0.22f), Offset(cx + w * 0.1f, cy + h * 0.22f), 2f)
                } else {
                    drawOval(accent, Offset(cx - w * 0.18f, cy - h * 0.15f), Size(w * 0.36f, h * 0.22f))
                    if (variant == com.example.model.MonkeyVariant.ROBOT) {
                        drawRect(accent, Offset(cx - w * 0.17f, cy - h * 0.26f), Size(w * 0.34f, h * 0.09f))
                    } else if (variant == com.example.model.MonkeyVariant.SLEEPING) {
                        drawLine(Color.Black, Offset(cx - w * 0.14f, cy - h * 0.22f), Offset(cx - w * 0.04f, cy - h * 0.22f), 2.5f)
                        drawLine(Color.Black, Offset(cx + w * 0.04f, cy - h * 0.22f), Offset(cx + w * 0.14f, cy - h * 0.22f), 2.5f)
                    } else {
                        drawCircle(Color.White, w * 0.08f, Offset(cx - w * 0.09f, cy - h * 0.22f))
                        drawCircle(Color.White, w * 0.08f, Offset(cx + w * 0.09f, cy - h * 0.22f))
                        drawCircle(Color.Black, w * 0.045f, Offset(cx - w * 0.09f, cy - h * 0.22f))
                        drawCircle(Color.Black, w * 0.045f, Offset(cx + w * 0.09f, cy - h * 0.22f))
                    }
                }
            }
            ItemShape.DUMMY_RAGDOLL -> {
                drawCircle(primary, w * 0.18f, Offset(cx, cy - h * 0.24f))
                drawRoundRect(primary, Offset(cx - w * 0.15f, cy - h * 0.04f), Size(w * 0.30f, h * 0.36f), CornerRadius(3f, 3f))
                drawLine(primary, Offset(cx - w * 0.22f, cy), Offset(cx - w * 0.26f, cy + h * 0.28f), 4f, StrokeCap.Round)
                drawLine(primary, Offset(cx + w * 0.22f, cy), Offset(cx + w * 0.26f, cy + h * 0.28f), 4f, StrokeCap.Round)
                drawCircle(accent, w * 0.07f, Offset(cx, cy + h * 0.12f))
            }
            ItemShape.WOOD_CRATE, ItemShape.METAL_CRATE -> {
                val pad = w * 0.16f
                drawRect(primary, Offset(pad, pad), Size(w - pad * 2, h - pad * 2))
                drawRect(accent, Offset(pad, pad), Size(w - pad * 2, h - pad * 2), style = Stroke(3f))
                drawLine(accent, Offset(pad, pad), Offset(w - pad, h - pad), 2.5f)
                drawLine(accent, Offset(w - pad, pad), Offset(pad, h - pad), 2.5f)
            }
            ItemShape.OIL_BARREL, ItemShape.EXPLOSIVE_BARREL -> {
                drawRoundRect(primary, Offset(w * 0.26f, h * 0.12f), Size(w * 0.48f, h * 0.76f), CornerRadius(5f, 5f))
                drawRect(accent, Offset(w * 0.26f, h * 0.42f), Size(w * 0.48f, h * 0.16f))
            }
            ItemShape.CONCRETE_BLOCK -> {
                drawRect(primary, Offset(w * 0.12f, h * 0.3f), Size(w * 0.76f, h * 0.4f))
                drawRect(accent, Offset(w * 0.12f, h * 0.3f), Size(w * 0.76f, h * 0.4f), style = Stroke(2f))
            }
            ItemShape.TIRE -> {
                drawCircle(primary, w * 0.34f, Offset(cx, cy))
                drawCircle(accent, w * 0.16f, Offset(cx, cy))
            }
            ItemShape.CHAIR -> {
                drawLine(primary, Offset(w * 0.3f, h * 0.18f), Offset(w * 0.3f, h * 0.58f), 4f)
                drawLine(primary, Offset(w * 0.3f, h * 0.58f), Offset(w * 0.72f, h * 0.58f), 4f)
                drawLine(accent, Offset(w * 0.5f, h * 0.58f), Offset(w * 0.5f, h * 0.84f), 3f)
                drawLine(accent, Offset(w * 0.3f, h * 0.84f), Offset(w * 0.7f, h * 0.84f), 3f)
            }
            ItemShape.TABLE -> {
                drawRect(primary, Offset(w * 0.12f, h * 0.34f), Size(w * 0.76f, h * 0.14f))
                drawRect(accent, Offset(w * 0.18f, h * 0.48f), Size(w * 0.1f, h * 0.34f))
                drawRect(accent, Offset(w * 0.72f, h * 0.48f), Size(w * 0.1f, h * 0.34f))
            }
            ItemShape.PISTOL -> {
                drawRect(primary, Offset(w * 0.2f, h * 0.32f), Size(w * 0.6f, h * 0.18f))
                drawRect(accent, Offset(w * 0.24f, h * 0.48f), Size(w * 0.18f, h * 0.28f))
            }
            ItemShape.RIFLE, ItemShape.SNIPER -> {
                drawRect(primary, Offset(w * 0.1f, h * 0.4f), Size(w * 0.8f, h * 0.14f))
                drawRect(accent, Offset(w * 0.15f, h * 0.52f), Size(w * 0.2f, h * 0.18f))
                drawRect(primary, Offset(w * 0.48f, h * 0.54f), Size(w * 0.1f, h * 0.22f))
            }
            ItemShape.SHOTGUN -> {
                drawRect(primary, Offset(w * 0.25f, h * 0.38f), Size(w * 0.65f, h * 0.14f))
                drawRect(accent, Offset(w * 0.1f, h * 0.46f), Size(w * 0.34f, h * 0.2f))
            }
            ItemShape.BAT -> {
                drawLine(primary, Offset(w * 0.2f, h * 0.8f), Offset(w * 0.8f, h * 0.2f), 8f, StrokeCap.Round)
                drawLine(accent, Offset(w * 0.2f, h * 0.8f), Offset(w * 0.36f, h * 0.64f), 5f, StrokeCap.Round)
            }
            ItemShape.HAMMER -> {
                drawLine(accent, Offset(w * 0.24f, h * 0.78f), Offset(w * 0.68f, h * 0.34f), 4f)
                drawRect(primary, Offset(w * 0.52f, h * 0.16f), Size(w * 0.3f, h * 0.26f))
            }
            ItemShape.SWORD -> {
                drawLine(primary, Offset(w * 0.25f, h * 0.75f), Offset(w * 0.82f, h * 0.18f), 5f)
                drawLine(accent, Offset(w * 0.2f, h * 0.56f), Offset(w * 0.44f, h * 0.8f), 4f)
            }
            ItemShape.AXE -> {
                drawLine(accent, Offset(w * 0.22f, h * 0.8f), Offset(w * 0.74f, h * 0.28f), 4f)
                drawRoundRect(primary, Offset(w * 0.54f, h * 0.16f), Size(w * 0.28f, h * 0.3f), CornerRadius(5f, 5f))
            }
            ItemShape.SPEAR -> {
                drawLine(primary, Offset(w * 0.16f, h * 0.84f), Offset(w * 0.72f, h * 0.28f), 3.5f)
                drawCircle(accent, w * 0.1f, Offset(w * 0.76f, h * 0.24f))
            }
            ItemShape.TNT_BOX -> {
                drawRect(primary, Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.64f))
                drawRect(accent, Offset(w * 0.18f, h * 0.38f), Size(w * 0.64f, h * 0.24f))
            }
            ItemShape.GRENADE -> {
                drawOval(primary, Offset(w * 0.28f, h * 0.26f), Size(w * 0.44f, h * 0.54f))
                drawRect(accent, Offset(w * 0.42f, h * 0.14f), Size(w * 0.16f, h * 0.14f))
            }
            ItemShape.C4 -> {
                drawRoundRect(primary, Offset(w * 0.18f, h * 0.3f), Size(w * 0.64f, h * 0.4f), CornerRadius(4f, 4f))
                drawCircle(accent, w * 0.08f, Offset(cx, cy))
            }
            ItemShape.LANDMINE -> {
                drawRoundRect(primary, Offset(w * 0.14f, h * 0.5f), Size(w * 0.72f, h * 0.26f), CornerRadius(4f, 4f))
                drawCircle(accent, w * 0.08f, Offset(cx, h * 0.45f))
            }
            ItemShape.BATTERY -> {
                drawRect(primary, Offset(w * 0.24f, h * 0.26f), Size(w * 0.52f, h * 0.56f))
                drawRect(accent, Offset(w * 0.3f, h * 0.16f), Size(w * 0.12f, h * 0.1f))
                drawRect(accent, Offset(w * 0.58f, h * 0.16f), Size(w * 0.12f, h * 0.1f))
            }
            ItemShape.MONITOR -> {
                drawRect(primary, Offset(w * 0.14f, h * 0.2f), Size(w * 0.72f, h * 0.5f))
                drawRect(accent, Offset(w * 0.21f, h * 0.27f), Size(w * 0.58f, h * 0.36f))
                drawRect(primary, Offset(w * 0.42f, h * 0.7f), Size(w * 0.16f, h * 0.14f))
            }
            ItemShape.THRUSTER -> {
                drawRoundRect(primary, Offset(w * 0.26f, h * 0.32f), Size(w * 0.56f, h * 0.36f), CornerRadius(4f, 4f))
                drawRect(accent, Offset(w * 0.14f, h * 0.38f), Size(w * 0.14f, h * 0.24f))
            }
            ItemShape.LASER -> {
                drawRect(primary, Offset(w * 0.16f, h * 0.34f), Size(w * 0.54f, h * 0.32f))
                drawRect(accent, Offset(w * 0.7f, h * 0.42f), Size(w * 0.16f, h * 0.16f))
            }
            ItemShape.TORCH -> {
                drawLine(primary, Offset(w * 0.22f, h * 0.8f), Offset(w * 0.65f, h * 0.37f), 6f, StrokeCap.Round)
                drawCircle(accent, w * 0.15f, Offset(w * 0.73f, h * 0.28f))
                drawCircle(Color(0xFFFFD166), w * 0.08f, Offset(w * 0.75f, h * 0.26f))
            }
            ItemShape.TESLA_COIL -> {
                drawRect(primary, Offset(w * 0.24f, h * 0.68f), Size(w * 0.52f, h * 0.16f))
                drawRect(Color(0xFFB87333), Offset(w * 0.38f, h * 0.32f), Size(w * 0.24f, h * 0.36f))
                drawOval(primary, Offset(w * 0.26f, h * 0.16f), Size(w * 0.48f, h * 0.18f))
                drawCircle(accent, w * 0.09f, Offset(cx, h * 0.25f))
            }
            ItemShape.UTILITY_CART, ItemShape.MOTOR_BUGGY -> {
                drawRect(primary, Offset(w * 0.14f, h * 0.36f), Size(w * 0.72f, h * 0.24f))
                drawCircle(accent, w * 0.12f, Offset(w * 0.28f, h * 0.72f))
                drawCircle(accent, w * 0.12f, Offset(w * 0.72f, h * 0.72f))
            }
            ItemShape.SPRING_BLOCK -> {
                val p = Path().apply {
                    moveTo(w * 0.22f, h * 0.2f)
                    lineTo(w * 0.78f, h * 0.35f)
                    lineTo(w * 0.22f, h * 0.5f)
                    lineTo(w * 0.78f, h * 0.65f)
                    lineTo(w * 0.22f, h * 0.8f)
                }
                drawPath(p, primary, style = Stroke(4f, cap = StrokeCap.Round))
            }
        }
    }
}
