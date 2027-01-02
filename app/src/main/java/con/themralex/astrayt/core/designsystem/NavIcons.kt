package con.themralex.astrayt.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

object NavIcons {
    private fun line(name: String, path: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(path), stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        .build()

    val all: List<ImageVector> = listOf(
        line("capture", "M9 15l6-6M11 6l1-1a5 5 0 017 7l-1 1M13 18l-1 1a5 5 0 01-7-7l1-1"),
        line("orbit", "M12 9a3 3 0 100 6 3 3 0 000-6zM3 15c-2-3 2-8 9-9s11 2 9 5-8 7-13 7-4-1-5-3"),
        line("library", "M4 5h16v14H4zM10 9l5 3-5 3z"),
        line("settings", "M4 7h10M18 7h2M4 17h4M12 17h8M16 5v4M10 15v4"),
    )
}
