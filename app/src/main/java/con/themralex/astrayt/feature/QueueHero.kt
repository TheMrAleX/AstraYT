package con.themralex.astrayt.feature

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import con.themralex.astrayt.core.designsystem.SingularityTheme

/** Active download: the accretion disk lights up from left to right with the progress. */
@Composable fun QueueHero(title: String, fraction: Float, speed: String) {
    val c = SingularityTheme.colors
    val motion = SingularityTheme.motion
    val progress by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(if (motion.enabled) 300 else 0, easing = LinearEasing), label = "hole-progress")
    val phase = if (motion.progressEnabled) {
        val spin = rememberInfiniteTransition(label = "hole-spin")
        spin.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "hole-phase")
    } else null
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.widthIn(max = 420.dp).fillMaxWidth().height(190.dp)) {
            val r = minOf(size.width / 8.4f, size.height / 3.6f)
            val edge = center.x - r * 3.7f + r * 7.4f * progress
            fun light(color: Color) = Brush.horizontalGradient(
                0f to c.accent.copy(alpha = color.alpha), progress to color,
                progress to color.copy(alpha = color.alpha * .16f), 1f to color.copy(alpha = color.alpha * .08f),
                startX = center.x - r * 3.7f, endX = center.x + r * 3.7f)
            drawCircle(Brush.radialGradient(listOf(c.accent.copy(alpha = .30f), Color.Transparent), center, r * 2.6f), r * 2.6f, center)
            rotate(-7f, center) {
                disk(r, 180f, ::light, c.corona, phase?.value ?: 0f)
                // Gravitational lensing: the far side of the disk bends over and under the shadow.
                for (i in 0..5) {
                    val ring = r * (1.08f + i * .07f)
                    val alpha = .85f - i * .14f
                    val box = Size(ring * 2, ring * 2)
                    val origin = Offset(center.x - ring, center.y - ring)
                    drawArc(c.corona.copy(alpha = alpha), 180f, 180f, false, origin, box, style = Stroke(r * .075f))
                    drawArc(c.accent.copy(alpha = alpha * .4f), 0f, 180f, false, origin, box, style = Stroke(r * .075f))
                }
                drawCircle(Color.Black, r, center)
                drawCircle(Color(0xFFFFF4E2), r * 1.03f, center, style = Stroke(1.5.dp.toPx()))
                disk(r, 0f, ::light, c.corona, phase?.value ?: 0f)
            }
            if (progress > 0f && progress < 1f) drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = .8f), Color.Transparent), Offset(edge, center.y + r * .6f), r * .45f),
                r * .45f, Offset(edge, center.y + r * .6f))
        }
        Text("${(fraction.coerceIn(0f, 1f) * 100).toInt()} %", color = c.text, style = SingularityTheme.type.display)
        if (speed.isNotEmpty()) Text(speed, color = c.accent, style = SingularityTheme.type.label)
        Text(title, color = c.mid, style = SingularityTheme.type.body, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

private fun DrawScope.disk(r: Float, start: Float, light: (Color) -> Brush, color: Color, phase: Float) {
    val dash = r * .9f
    for (i in 0..11) {
        val t = i / 11f
        val width = r * (1.3f + 2.4f * t)
        val height = r * (.26f + .48f * t)
        val origin = Offset(center.x - width, center.y - height)
        val box = Size(width * 2, height * 2)
        drawArc(light(color.copy(alpha = .9f - t * .65f)), start, 180f, false, origin, box, style = Stroke(r * .07f))
        if (i % 3 == 1) drawArc(light(Color.White.copy(alpha = .35f)), start, 180f, false, origin, box,
            style = Stroke(r * .025f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash * 2), dash * 3 * (1f - phase))))
    }
}
