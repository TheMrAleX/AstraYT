package con.themralex.astrayt.feature

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import con.themralex.astrayt.R
import con.themralex.astrayt.core.designsystem.*
import con.themralex.astrayt.core.util.*
import con.themralex.astrayt.data.db.DownloadEntity
import kotlin.math.*

/** The active download. Matter orbits as fast as the network; on pause, time freezes and the disk cools. */
@Composable fun QueueHero(
    row: DownloadEntity, done: Long, total: Long, speed: Long, eta: String?, cancelling: Boolean, history: List<Long>,
    onToggle: () -> Unit, onCancel: () -> Unit, onOptions: () -> Unit,
) {
    val c = SingularityTheme.colors
    val motion = SingularityTheme.motion
    val paused = row.state == "PAUSED"
    val moving = row.state in setOf("DOWNLOADING", "MUXING", "SUBTITLES", "FETCHING")
    val raw = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
    val fraction by animateFloatAsState(raw, tween(if (motion.enabled) 450 else 0, easing = LinearEasing), label = "fill")
    val warmth by animateFloatAsState(if (moving) 1f else 0f, tween(if (motion.enabled) 900 else 0), label = "warmth")
    val full = ImageBitmap.imageResource(R.drawable.hole_full)
    val dim = ImageBitmap.imageResource(R.drawable.hole_dim)

    val rate by rememberUpdatedState(.35f + (speed / 2_000_000f).coerceIn(0f, 1.4f))
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(moving, motion.progressEnabled) {
        if (!moving || !motion.progressEnabled) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now -> time += (now - last) / 1e9f * rate; last = now }
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.widthIn(max = 460.dp).fillMaxWidth().aspectRatio(1050f / 620f)) {
            val w = size.width
            val h = w * 690f / 1050f
            val top = (size.height - h) / 2
            val r = w * 132f / 1050f
            val filter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.08f + .92f * warmth) })
            // Soft light front: dim and lit renders crossfade across a wide gradient.
            val soft = r * 1.5f
            val edge = center.x - r * 3.7f - soft + (r * 7.4f + soft * 2) * fraction
            val bounds = Rect(0f, top, w, top + h)
            fun layer(image: ImageBitmap, lit: Boolean) {
                drawContext.canvas.saveLayer(bounds, Paint().apply { if (lit) blendMode = BlendMode.Plus })
                drawImage(image, dstOffset = IntOffset(0, top.toInt()), dstSize = IntSize(w.toInt(), h.toInt()), colorFilter = filter)
                val mask = if (lit) listOf(Color.Black, Color.Transparent) else listOf(Color.Transparent, Color.Black)
                drawRect(Brush.horizontalGradient(mask, startX = edge - soft, endX = edge + soft),
                    topLeft = bounds.topLeft, size = bounds.size, blendMode = BlendMode.DstIn)
                drawContext.canvas.restore()
            }
            drawContext.canvas.saveLayer(bounds, Paint())
            layer(dim, false)
            layer(full, true)
            drawContext.canvas.restore()
            rotate(-7f, center) {
                for (i in 0 until 70) {
                    val orbit = 1.35f + (i * 37 % 70) / 70f * 2.3f
                    val angle = i * 2.39996f + time * 5f / orbit.pow(1.5f)
                    fun at(a: Float) = Offset(center.x + cos(a) * r * orbit, center.y + sin(a) * r * orbit * .2f)
                    val head = at(angle)
                    if (sin(angle) < 0 && abs(head.x - center.x) < r * 1.15f) continue
                    val glow = ((edge + soft - head.x) / (soft * 2)).coerceIn(0f, 1f)
                    val color = lerp(Color(0xFF9AA6C8), if (i % 5 == 0) Color.White else c.corona, warmth)
                    drawLine(color.copy(alpha = .22f + .63f * glow), at(angle - .1f), head,
                        strokeWidth = (if (i % 7 == 0) 2.2f else 1.2f).dp.toPx(), cap = StrokeCap.Round)
                }
            }
        }

        if (moving && total <= 0 || row.state == "MUXING" || row.state == "SUBTITLES") {
            Text(stringResource(stateResource(row.state)), color = c.text, style = SingularityTheme.type.headline)
        } else Row {
            Text("${(raw * 100).toInt()}", color = c.text, fontSize = 52.sp, style = SingularityTheme.type.display.copy(fontSize = 52.sp, lineHeight = 56.sp, fontFeatureSettings = "tnum"), modifier = Modifier.alignByBaseline())
            Text("%", color = if (paused) c.mid else c.accent, style = SingularityTheme.type.title, modifier = Modifier.alignByBaseline())
        }
        val status = when {
            paused -> stringResource(R.string.hero_frozen)
            row.state == "DOWNLOADING" && speed > 0 -> "${Formatters.bytes(speed)}/s" + (eta?.let { " · " + stringResource(R.string.hero_left, it) } ?: "")
            else -> stringResource(stateResource(row.state))
        }
        Text(status, color = c.mid, style = SingularityTheme.type.label)
        Spacer(Modifier.height(14.dp))
        DetailCard(row, done, total, history, cancelling, paused, onToggle, onCancel, onOptions)
    }
}

@Composable private fun DetailCard(
    row: DownloadEntity, done: Long, total: Long, history: List<Long>, cancelling: Boolean, paused: Boolean,
    onToggle: () -> Unit, onCancel: () -> Unit, onOptions: () -> Unit,
) {
    val c = SingularityTheme.colors
    val options = remember(row.optionsJson) {
        runCatching { kotlinx.serialization.json.Json.decodeFromString<con.themralex.astrayt.download.DownloadOptions>(row.optionsJson) }.getOrNull()
    }
    val quality = options?.let {
        if (it.audioOnly) stringResource(R.string.audio) else if (it.height == Int.MAX_VALUE) stringResource(R.string.max) else "${it.height}p"
    }
    val language = options?.audioLanguage?.let { java.util.Locale.forLanguageTag(it).displayName }?.takeIf { it.isNotBlank() }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.clickable(onClick = onOptions), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AsyncImage(row.thumbnailPath, null, Modifier.width(128.dp).aspectRatio(16f / 9).clip(RoundedCornerShape(12.dp)).background(c.high), contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(row.title, color = c.text, style = SingularityTheme.type.strong, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (row.channelName.isNotBlank()) Text(row.channelName, color = c.mid, style = SingularityTheme.type.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            listOfNotNull(quality, language).forEach {
                Text(it, color = c.text, style = SingularityTheme.type.caption, maxLines = 1,
                    modifier = Modifier.clip(CircleShape).background(c.high).padding(horizontal = 10.dp, vertical = 5.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(if (total > 0) "${Formatters.bytes(done)} / ${Formatters.bytes(total)}" else Formatters.bytes(done),
                color = c.mid, style = SingularityTheme.type.caption.copy(fontFeatureSettings = "tnum"), maxLines = 1)
        }
        Canvas(Modifier.fillMaxWidth().height(40.dp)) {
            val peak = (history.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
            val color = if (paused) c.low else c.accent
            if (history.size < 2) drawLine(color.copy(alpha = .35f), Offset(0f, size.height - 2.dp.toPx()), Offset(size.width, size.height - 2.dp.toPx()), 2.dp.toPx())
            else {
                val line = Path()
                history.forEachIndexed { i, v ->
                    val x = size.width * i / (history.size - 1)
                    val y = size.height - 3.dp.toPx() - v / peak * (size.height - 6.dp.toPx())
                    if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
                }
                drawPath(line, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                val area = Path().apply { addPath(line); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
                drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = .22f), Color.Transparent)))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SingularityButton(stringResource(if (paused) R.string.resume else R.string.pause), onToggle, Modifier.weight(1f), variant = if (paused) "primary" else "secondary")
            SingularityButton(stringResource(if (cancelling) R.string.undo else R.string.hero_cancel), onCancel, Modifier.weight(1f), variant = "secondary")
        }
    }
}
