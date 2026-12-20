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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Elegant eastern golden dragon: flowing coiled body, plated belly, swept mane,
 * antler-like horns and fine whiskers. Decorative only; it never handles input.
 */
@Composable
fun GoldenDragonOverlay(modifier: Modifier = Modifier) {
    val motion = rememberInfiniteTransition(label = "eastern-dragon")
    val phase by motion.animateFloat(
        0f, (2f * PI).toFloat(),
        infiniteRepeatable(tween(14500, easing = LinearEasing), RepeatMode.Restart),
        label = "flight"
    )
    val shimmer by motion.animateFloat(
        0.55f, 1f,
        infiniteRepeatable(tween(950), RepeatMode.Reverse),
        label = "gold-shimmer"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val u = minOf(w, h)
        val gold = Color(0xFFFFC247)
        val pale = Color(0xFFFFF0B8)
        val deep = Color(0xFF9B570F)
        val p = phase.toDouble()

        // The dragon glides in broad S-curves; its tail follows the head.
        fun spine(t: Float): Offset {
            val a = p - t * 5.25
            val x = w * (0.53f + 0.34f * sin(p * 0.78).toFloat() - 0.58f * t)
            val y = h * (0.46f + 0.27f * sin(p * 1.23 + 0.55).toFloat()
                + 0.20f * sin(a * 1.12).toFloat() * t + 0.08f * sin(a * 2.0).toFloat())
            return Offset(x.coerceIn(-u * .15f, w + u * .15f), y.coerceIn(-u * .12f, h + u * .12f))
        }

        val body = Path()
        for (i in 0..100) {
            val q = spine(i / 100f)
            if (i == 0) body.moveTo(q.x, q.y) else body.lineTo(q.x, q.y)
        }

        // Deep outline, molten-gold body and a fine luminous highlight.
        drawPath(body, Color(0x66552B08), style = Stroke(u * .078f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(body, Brush.linearGradient(listOf(pale, gold, Color(0xFFE99A24), deep, gold, pale)),
            style = Stroke(u * .050f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(body, pale.copy(alpha = .72f * shimmer),
            style = Stroke(u * .008f, cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Belly plates and small scale glints, aligned to the curve.
        for (i in 5..91 step 3) {
            val t = i / 100f
            val c = spine(t)
            val before = spine((t - .009f).coerceAtLeast(0f))
            val after = spine((t + .009f).coerceAtMost(1f))
            val dx = after.x - before.x
            val dy = after.y - before.y
            val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
            val nx = -dy / len
            val ny = dx / len
            drawLine(pale.copy(alpha = .72f), Offset(c.x - nx * u * .014f, c.y - ny * u * .014f),
                Offset(c.x + nx * u * .014f, c.y + ny * u * .014f), u * .0032f, StrokeCap.Round)
            drawCircle(Color(0xFFFFF6D8).copy(alpha = .55f * shimmer), u * .0023f,
                Offset(c.x + nx * u * .020f, c.y + ny * u * .020f))
        }

        // Mane ribbons stream from the neck, giving the silhouette a more regal profile.
        val head = spine(0f)
        val neck = spine(.045f)
        val angle = kotlin.math.atan2((head.y - neck.y).toDouble(), (head.x - neck.x).toDouble()).toFloat() * 57.29578f
        rotate(angle, head) {
            drawCircle(Color(0x553A1C08), u * .060f, Offset(head.x + u * .005f, head.y + u * .006f))
            drawCircle(Brush.radialGradient(listOf(pale, gold, deep), head, u * .058f), u * .050f, head)
            drawOval(gold, Offset(head.x + u * .018f, head.y - u * .020f), Size(u * .075f, u * .040f))
            drawOval(deep, Offset(head.x + u * .055f, head.y - u * .006f), Size(u * .045f, u * .018f))
            drawCircle(Color(0xFFB92312), u * .0065f, Offset(head.x + u * .040f, head.y - u * .014f))
            drawCircle(Color.White, u * .0025f, Offset(head.x + u * .042f, head.y - u * .016f))

            // Twin swept antlers.
            for (side in listOf(-1f, 1f)) {
                val root = Offset(head.x - u * .010f, head.y + side * u * .022f)
                val tip = Offset(head.x - u * .040f, head.y + side * u * .092f)
                drawLine(deep, root, tip, u * .012f, StrokeCap.Round)
                drawLine(pale, root, tip, u * .005f, StrokeCap.Round)
                drawLine(gold, Offset(tip.x, tip.y - side * u * .025f),
                    Offset(tip.x - u * .035f, tip.y - side * u * .055f), u * .008f, StrokeCap.Round)
                // Long, fine whiskers.
                drawLine(pale, Offset(head.x + u * .055f, head.y + side * u * .008f),
                    Offset(head.x + u * .145f, head.y + side * u * .045f), u * .0035f, StrokeCap.Round)
            }
            // Flowing mane spikes along the back of the head.
            for (i in 0..7) {
                val f = i / 7f
                drawLine(gold, Offset(head.x - u * (.018f + f * .045f), head.y - u * .018f),
                    Offset(head.x - u * (.050f + f * .060f), head.y - u * (.060f + f * .025f)),
                    u * .008f, StrokeCap.Round)
            }
        }

        // Four pairs of small articulated legs with curved-looking golden claws.
        for (i in 0..3) {
            val t = .19f + i * .19f
            val c = spine(t)
            val side = if (i % 2 == 0) 1f else -1f
            val elbow = Offset(c.x + u * .018f, c.y + side * u * .060f)
            val paw = Offset(c.x + u * .045f, c.y + side * u * .083f)
            drawLine(deep, c, elbow, u * .014f, StrokeCap.Round)
            drawLine(gold, c, elbow, u * .008f, StrokeCap.Round)
            drawLine(gold, elbow, paw, u * .010f, StrokeCap.Round)
            for (claw in -1..1) {
                drawLine(pale, paw, Offset(paw.x + u * (.020f + claw * .010f), paw.y + side * u * .025f),
                    u * .004f, StrokeCap.Round)
            }
        }

        // Tail fireflies and a soft wake of sparks.
        for (i in 0..30) {
            val t = i / 30f
            val c = spine(.70f + t * .30f)
            val drift = sin(p * 2.1 + i * 1.6).toFloat()
            val alpha = (.20f + .65f * shimmer) * (1f - t * .35f)
            drawCircle(pale.copy(alpha = alpha), u * (.002f + (1f - t) * .0035f),
                Offset(c.x + drift * u * .040f, c.y + cos(p + i).toFloat() * u * .030f))
        }
    }
}
