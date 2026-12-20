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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.sin

/**
 * Full-screen animated, non-interactive golden Chinese dragon overlay.
 * Drawn as a moving serpentine body with a separate head, horns, whiskers,
 * claws, mane and ember trail. It deliberately does not consume touch input.
 */
@Composable
fun GoldenDragonOverlay(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "golden-dragon")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000), RepeatMode.Restart),
        label = "dragon-flight"
    )
    val shimmer by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(850, delayMillis = 50), RepeatMode.Reverse),
        label = "dragon-shimmer"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val unit = minOf(w, h)
        val gold = Color(0xFFFFC247)
        val bright = Color(0xFFFFF0A6)
        val dark = Color(0xFF9B4D08)
        val sway = sin(phase) * h * 0.055f
        val bob = sin(phase * 2f) * h * 0.025f

        // The dragon continuously banks while traversing the full display.
        translate(left = sin(phase * 0.7f) * w * 0.035f, top = sway) {
            rotate(degrees = sin(phase) * 9f, pivot = Offset(w * 0.5f, h * 0.48f)) {
                val body = Path().apply {
                    moveTo(w * 0.10f, h * (0.62f + bob / h))
                    cubicTo(w * 0.23f, h * 0.12f, w * 0.43f, h * 0.90f, w * 0.57f, h * 0.48f)
                    cubicTo(w * 0.68f, h * 0.12f, w * 0.78f, h * 0.82f, w * 0.88f, h * 0.36f)
                }
                drawPath(
                    body,
                    Brush.linearGradient(listOf(dark, gold, bright, gold, dark)),
                    style = Stroke(width = unit * 0.052f, cap = StrokeCap.Round)
                )
                drawPath(
                    body,
                    Color(0xFFFFE7A0).copy(alpha = 0.85f * shimmer),
                    style = Stroke(width = unit * 0.010f, cap = StrokeCap.Round)
                )

                // Belly segments and scale glints along the moving body.
                for (i in 0..22) {
                    val t = i / 22f
                    val x = w * (0.13f + t * 0.72f)
                    val y = h * (0.56f - 0.18f * sin(t * 2f * PI.toFloat()) + 0.08f * sin(t * 5f * PI.toFloat() + phase))
                    drawLine(
                        bright.copy(alpha = 0.55f),
                        Offset(x - unit * 0.014f, y - unit * 0.012f),
                        Offset(x + unit * 0.014f, y + unit * 0.012f),
                        strokeWidth = unit * 0.004f,
                        cap = StrokeCap.Round
                    )
                }

                // Head, jaw and glowing eye.
                val hx = w * (0.105f + sin(phase * 0.8f) * 0.018f)
                val hy = h * (0.60f + bob / h)
                drawCircle(Brush.radialGradient(listOf(bright, gold, dark), Offset(hx, hy), unit * 0.085f), unit * 0.060f, Offset(hx, hy))
                drawLine(dark, Offset(hx - unit * 0.035f, hy + unit * 0.035f), Offset(hx + unit * 0.055f, hy + unit * 0.055f), unit * 0.018f, StrokeCap.Round)
                drawCircle(Color(0xFFFF3B16), unit * 0.009f, Offset(hx - unit * 0.012f, hy - unit * 0.012f))
                // Antlers, mane and long whiskers.
                for (side in -1..1) {
                    drawLine(gold, Offset(hx + side * unit * 0.018f, hy - unit * 0.035f), Offset(hx + side * unit * 0.050f, hy - unit * 0.105f), unit * 0.012f, StrokeCap.Round)
                    drawLine(bright, Offset(hx + unit * 0.020f, hy + side * unit * 0.010f), Offset(hx + unit * 0.125f, hy + side * unit * 0.055f), unit * 0.004f, StrokeCap.Round)
                }
                for (i in 0..7) {
                    val a = i / 7f
                    drawLine(gold, Offset(hx + unit * 0.015f, hy - unit * 0.025f), Offset(hx + unit * (0.07f + a * 0.035f), hy - unit * (0.085f + a * 0.035f)), unit * 0.007f, StrokeCap.Round)
                }

                // Four small articulated claws along the body.
                for (i in 0..3) {
                    val x = w * (0.28f + i * 0.17f)
                    val y = h * (0.49f + 0.12f * sin(i * 1.7f + phase))
                    drawLine(gold, Offset(x, y), Offset(x - unit * 0.012f, y + unit * 0.055f), unit * 0.012f, StrokeCap.Round)
                    drawLine(bright, Offset(x - unit * 0.012f, y + unit * 0.055f), Offset(x - unit * 0.040f, y + unit * 0.068f), unit * 0.008f, StrokeCap.Round)
                    drawLine(bright, Offset(x - unit * 0.012f, y + unit * 0.055f), Offset(x + unit * 0.012f, y + unit * 0.074f), unit * 0.008f, StrokeCap.Round)
                }

                // Ember trail and orbiting sparks.
                for (i in 0..28) {
                    val t = i / 28f
                    val x = w * (0.84f + t * 0.13f)
                    val y = h * (0.35f + sin(phase * 1.8f + t * 9f) * (0.018f + t * 0.05f))
                    val radius = unit * (0.0025f + (1f - t) * 0.004f)
                    drawCircle(bright.copy(alpha = (1f - t) * shimmer), radius, Offset(x, y))
                }
            }
        }
    }
}
