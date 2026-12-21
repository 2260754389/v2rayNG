package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Color as AndroidColor
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Transparent Compose port of the supplied HTML5 Canvas coiling-dragon animation.
 * It intentionally draws no page background, so the NightGlow UI remains visible
 * and touch input continues to reach the controls underneath.
 */
@Composable
fun GoldenDragonOverlay(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "canvas-giant-dragon")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 36000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dragon-flight"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val bai = min(w, h) / 200f
        if (bai <= 0f) return@Canvas
        val tim = progress * 4500f
        var t = sin(tim / 43f) * 3f - 0.5f
        t = t.coerceIn(0f, 1f)
        val hue = (221f + t * 140f) % 360f

        drawIntoCanvas { composeCanvas ->
            val canvas = composeCanvas.nativeCanvas
            val checkpoint = canvas.save()
            // Clear only this overlay; never paint the source demo's opaque black page.
            canvas.drawColor(AndroidColor.TRANSPARENT, PorterDuff.Mode.CLEAR)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }

            fun color(h: Float, saturation: Float, value: Float, alpha: Int = 255): Int {
                return AndroidColor.HSVToColor(alpha, floatArrayOf((h % 360f + 360f) % 360f, saturation.coerceIn(0f, 1f), value.coerceIn(0f, 1f)))
            }
            fun glow(x: Float, y: Float, radius: Float, layers: Int, baseHue: Float = hue) {
                if (radius <= 0f) return
                paint.style = Paint.Style.FILL
                for (i in 0 until layers.coerceAtMost(24)) {
                    val rr = radius + i * 1.25f
                    paint.color = color(baseHue, .72f, .95f, (18 - i.coerceAtMost(14)).coerceAtLeast(3) * 5)
                    canvas.drawCircle(x, y, rr, paint)
                }
            }
            fun segment(sx: Float, sy: Float, px: Float, py: Float, thickness: Float) {
                val pieces = (thickness * 4f + 1f).toInt().coerceIn(1, 12)
                val path = Path()
                for (i in 0 until pieces) {
                    val b = 1f - (i + 1f) / pieces * .4f
                    val c = .1f * b
                    val d = (i + 1f) / pieces
                    paint.color = color(hue, .78f, (d * 50f * thickness / bai + t * 20f).coerceIn(18f, 100f) / 100f)
                    path.reset()
                    path.moveTo(sx, sy)
                    path.lineTo(sx + px * .3f - py * c, sy + py * .3f + px * c)
                    path.lineTo(sx + px * b, sy + py * b)
                    path.lineTo(sx + px * .3f + py * c, sy + py * .3f - px * c)
                    path.close()
                    canvas.drawPath(path, paint)
                }
            }
            fun lightning(tx: Float, ty: Float, scale: Float) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(1f, scale / 2f)
                paint.color = color(244f, .5f, .8f, 150)
                repeat(2) {
                    var angle = ((tim * .013f + it * 2.4f) % (2f * PI.toFloat()))
                    var x = tx
                    var y = ty
                    val path = Path()
                    path.moveTo(x, y)
                    repeat(50) { index ->
                        x += cos(angle) * scale
                        y += sin(angle) * scale
                        path.lineTo(x, y)
                        angle += sin(tim * .07f + index * 1.7f + it) * .45f
                    }
                    canvas.drawPath(path, paint)
                }
                paint.style = Paint.Style.FILL
            }

            val maxNodes = 50
            val len = 7
            val step = (2f + t * 2f) / maxNodes
            var r = tim / 33f - step * maxNodes
            val points = ArrayList<Pair<Float, Float>>(maxNodes)
            val orbit = (130f + t * 400f) * bai
            repeat(maxNodes) { a ->
                val b = 1f + sin(tim / 17f + a / 17f) * .3f
                val c = (a + 1f) / maxNodes * .7f + .3f
                val x = cos(r * 3f) * orbit * b * c + w / 2f
                val y = sin(r * 5f) * orbit * b * c + h / 2f
                points.add(x to y)
                r += step
            }

            for (a in 1 until maxNodes) {
                val b = points[a]
                val c = points[a - 1]
                val px = c.first - b.first
                val py = c.second - b.second
                val wid = (a.toFloat() / maxNodes * .7f + .3f) * bai
                var rp = .4f + t * .1f
                if (a == maxNodes - 1) rp = .1f
                else if (a == maxNodes - 2) rp = .3f
                var d = if (a > maxNodes - 10) (maxNodes - a) / 10f else 1f
                r = atan2(py, px) + sin(a / 7f - tim / 7f) * d
                val nx = cos(r) * 5f * bai
                val ny = sin(r) * 5f * bai

                if (a == maxNodes - 1) {
                    lightning(b.first, b.second, max(1f, bai))
                    glow(b.first, b.second, 20f * bai, 20, 150f)
                    paint.color = color(150f, .6f, .7f, 190)
                    canvas.drawCircle(b.first, b.second, 7f * bai, paint)
                }

                if (a % 13 == 3 && a < maxNodes - 10) {
                    d = 1f + sin(tim / 5f)
                    glow(b.first, b.second, d * 5f * wid * bai, 10)
                    if (t == 0f) lightning(b.first, b.second, max(1f, wid * 2f * d * bai))
                }

                for (wing in 0 until len - 1) {
                    val cAngle = rp * (len - 1 - wing)
                    val wx = cos(r - cAngle)
                    val wy = sin(r - cAngle)
                    val e = (wing - len + 1f) / len * wid
                    val x1 = b.first - ny * e
                    val y1 = b.second + nx * e
                    val scale = (wing + 1f) / len * .6f + .4f
                    segment(x1, y1, wx * 120f * scale * wid, wy * 120f * scale * wid, scale * wid)
                }
                for (wing in 0 until len) {
                    val cAngle = rp * (len - 1 - wing)
                    val wx = cos(r + cAngle)
                    val wy = sin(r + cAngle)
                    val e = (wing - len + 1f) / len * wid
                    val x1 = b.first + ny * e
                    val y1 = b.second - nx * e
                    val scale = (wing + 1f) / len * .6f + .4f
                    segment(x1, y1, wx * 120f * scale * wid, wy * 120f * scale * wid, scale * wid)
                }
                if (a == maxNodes - 1) glow(b.first, b.second, 3f * bai, 12)
            }

            if (t > 0f) {
                for (a in 0 until 120) {
                    val x = a / 119f * w
                    val c = 1f + sin(a / 3f) / 3f + sin(a / 7f) / 3f
                    val b = tim / 23f * c
                    var y = (b % 3f) - 1f
                    y = (1f - y) * h
                    glow(x, y, 3f * c * bai, (7f * t).toInt().coerceAtLeast(1), 22f)
                }
            }
            canvas.restoreToCount(checkpoint)
        }
    }
}
