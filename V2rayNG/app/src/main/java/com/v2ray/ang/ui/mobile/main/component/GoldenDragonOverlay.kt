package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated full-screen golden Chinese dragon. The overlay is visual-only:
 * Canvas does not consume taps, so connection controls remain usable.
 */
@Composable
fun GoldenDragonOverlay(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "golden-dragon-flight")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(11500), RepeatMode.Restart),
        label = "flight"
    )
    val glow by transition.animateFloat(
        initialValue = 0.62f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "glow"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val unit = minOf(w, h)
        val gold = Color(0xFFFFB928)
        val lightGold = Color(0xFFFFE8A0)
        val shadowGold = Color(0xFF9A4C08)
        val p = phase.toDouble()

        // Head travels in a broad, looping figure-eight across the screen.
        val headX = w * (0.50f + 0.31f * sin(p * 0.83).toFloat())
        val headY = h * (0.48f + 0.29f * sin(p * 1.67 + 0.8).toFloat())
        val body = Path()
        val points = 64
        fun center(t: Float): Offset {
            val angle = p.toFloat() - t * 5.8f
            val x = headX - w * (0.42f * t) + w * 0.075f * sin(angle * 1.15f).toFloat()
            val y = headY + h * (0.10f * t) + h * 0.16f * sin(angle).toFloat()
            return Offset(x.coerceIn(-unit * 0.12f, w + unit * 0.12f), y.coerceIn(-unit * 0.12f, h + unit * 0.12f))
        }
        for (i in 0..points) {
            val point = center(i / points.toFloat())
            if (i == 0) body.moveTo(point.x, point.y) else body.lineTo(point.x, point.y)
        }

        // Soft luminous aura and the long, clearly visible serpentine body.
        drawPath(body, gold.copy(alpha = 0.13f), style = Stroke(unit * 0.105f, cap = StrokeCap.Round))
        drawPath(
            body,
            Brush.linearGradient(listOf(lightGold, gold, shadowGold, gold, lightGold)),
            style = Stroke(unit * 0.052f, cap = StrokeCap.Round)
        )
        drawPath(body, lightGold.copy(alpha = 0.82f * glow), style = Stroke(unit * 0.009f, cap = StrokeCap.Round))

        // Repeated belly plates and scale glints follow the moving body.
        for (i in 3..59 step 2) {
            val t = i / points.toFloat()
            val c = center(t)
            val before = center((t - 0.012f).coerceAtLeast(0f))
            val after = center((t + 0.012f).coerceAtMost(1f))
            val dx = after.x - before.x
            val dy = after.y - before.y
            val length = (dx * dx + dy * dy).let { kotlin.math.sqrt(it) }.coerceAtLeast(1f)
            val nx = -dy / length
            val ny = dx / length
            drawLine(
                lightGold.copy(alpha = 0.78f),
                Offset(c.x - nx * unit * 0.018f, c.y - ny * unit * 0.018f),
                Offset(c.x + nx * unit * 0.018f, c.y + ny * unit * 0.018f),
                strokeWidth = unit * 0.0045f,
                cap = StrokeCap.Round
            )
            drawCircle(lightGold.copy(alpha = 0.65f * glow), unit * 0.003f, Offset(c.x + nx * unit * 0.020f, c.y + ny * unit * 0.020f))
        }

        // Head with muzzle, jaw, eye, branching antlers, mane and whiskers.
        val head = center(0f)
        val next = center(0.035f)
        val heading = kotlin.math.atan2((head.y - next.y).toDouble(), (head.x - next.x).toDouble()).toFloat()
        drawContext.transform.rotate(degrees = heading * 57.29578f, pivot = head)
        drawCircle(Brush.radialGradient(listOf(lightGold, gold, shadowGold), head, unit * 0.078f), unit * 0.057f, head)
        drawOval(gold, androidx.compose.ui.geometry.Offset(head.x + unit * 0.025f, head.y - unit * 0.022f), androidx.compose.ui.geometry.Size(unit * 0.075f, unit * 0.045f))
        drawCircle(Color(0xFFFF3518), unit * 0.008f, Offset(head.x + unit * 0.025f, head.y - unit * 0.012f))
        for (side in listOf(-1f, 1f)) {
            drawLine(lightGold, Offset(head.x - unit * 0.008f, head.y - side * unit * 0.030f), Offset(head.x - unit * 0.050f, head.y - side * unit * 0.105f), unit * 0.012f, StrokeCap.Round)
            drawLine(gold, Offset(head.x + unit * 0.018f, head.y + side * unit * 0.012f), Offset(head.x + unit * 0.125f, head.y + side * unit * 0.060f), unit * 0.004f, StrokeCap.Round)
        }
        for (i in 0..6) {
            val t = i / 6f
            drawLine(gold, Offset(head.x - unit * 0.025f, head.y), Offset(head.x - unit * (0.070f + t * 0.050f), head.y - unit * (0.055f + t * 0.070f)), unit * 0.008f, StrokeCap.Round)
        }
        drawContext.transform.rotate(degrees = -heading * 57.29578f, pivot = head)

        // Four pairs of articulated claws hang from the undulating body.
        for (i in 0..3) {
            val c = center(0.20f + i * 0.17f)
            val direction = if (i % 2 == 0) 1f else -1f
            val joint = Offset(c.x + unit * 0.010f, c.y + direction * unit * 0.060f)
            drawLine(gold, c, joint, unit * 0.012f, StrokeCap.Round)
            drawLine(lightGold, joint, Offset(joint.x - unit * 0.025f, joint.y + direction * unit * 0.025f), unit * 0.008f, StrokeCap.Round)
            drawLine(lightGold, joint, Offset(joint.x + unit * 0.025f, joint.y + direction * 0.025f), unit * 0.008f, StrokeCap.Round)
        }

        // Sparks stream from the tail and orbit the dragon as it flies.
        for (i in 0..34) {
            val t = i / 34f
            val c = center((0.72f + t * 0.28f).coerceAtMost(1f))
            val drift = sin(p * 2.2 + i * 1.7).toFloat()
            val radius = unit * (0.0025f + (1f - t) * 0.005f)
            drawCircle(lightGold.copy(alpha = (0.25f + 0.72f * glow) * (1f - t * 0.35f)), radius, Offset(c.x + drift * unit * 0.045f, c.y + cos(p + i).toFloat() * unit * 0.035f))
        }
    }
}
