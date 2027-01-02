package con.themralex.astrayt.feature

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

object SettingsIcons {
    private fun line(path: String) = ImageVector.Builder("settings", 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(path), stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        .build()

    val appearance = line("M12 3a9 9 0 100 18c2 0 1-3 3-3h3c4 0 3-15-6-15M8 10h.01M12 8h.01M16 10h.01")
    val audio = line("M4 16v-3a8 8 0 0116 0v3M4 15h3v5H4zM17 15h3v5h-3z")
    val subtitles = line("M3 6h18v12H3zM10 10H8v4h2M16 10h-2v4h2")
    val downloads = line("M12 4v11M7 11l5 5 5-5M5 20h14")
    val cuts = line("M8 8l12 10M8 16L20 6M6 4a2 2 0 100 4 2 2 0 000-4zM6 16a2 2 0 100 4 2 2 0 000-4z")
    val storage = line("M4 5h16v14H4zM10 9l5 3-5 3z")
    val update = line("M20 11a8 8 0 10-2 6M20 5v6h-6")
    val about = line("M12 3a9 9 0 100 18 9 9 0 000-18zM12 11v6M12 8h.01")
}
