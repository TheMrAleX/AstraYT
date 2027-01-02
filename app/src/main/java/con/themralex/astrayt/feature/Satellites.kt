package con.themralex.astrayt.feature

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import con.themralex.astrayt.core.designsystem.SingularityTheme
import con.themralex.astrayt.data.db.DownloadEntity
import con.themralex.astrayt.download.Progress

/** One moon per download: its ring is the progress, tapping it brings it to the black hole. */
@Composable fun Satellites(rows: List<DownloadEntity>, progress: Map<Long, Progress>, selected: Long?, onSelect: (Long) -> Unit) {
    val c = SingularityTheme.colors
    LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        contentPadding = PaddingValues(vertical = 8.dp)) {
        items(rows, key = { it.id }) { row ->
            val p = progress[row.id]
            val total = p?.total?.takeIf { it > 0 } ?: row.bytesTotal
            val fraction = if (total > 0) ((p?.done ?: row.bytesDone).toFloat() / total).coerceIn(0f, 1f) else 0f
            val focused = row.id == selected
            val paused = row.state == "PAUSED"
            Column(Modifier.width(68.dp).selectable(focused) { onSelect(row.id) }.semantics { contentDescription = row.title },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(62.dp).clip(CircleShape).background(if (focused) c.accent.copy(alpha = .18f) else Color.Transparent), contentAlignment = Alignment.Center) {
                    AsyncImage(row.thumbnailPath, null, Modifier.size(48.dp).clip(CircleShape).background(c.high), contentScale = ContentScale.Crop)
                    if (paused) Box(Modifier.size(48.dp).clip(CircleShape).background(Color.Black.copy(alpha = .55f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Pause, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Canvas(Modifier.size(57.dp)) {
                        drawCircle(c.top, style = Stroke(3.dp.toPx()))
                        drawArc(if (paused) c.low else c.accent, -90f, 360f * fraction, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
                Text("${(fraction * 100).toInt()} %", color = if (focused) c.text else c.mid, style = SingularityTheme.type.caption.copy(fontFeatureSettings = "tnum"))
            }
        }
    }
}
