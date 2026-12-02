package com.example.gymstart.progress.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Gráfica de línea mínima dibujada con Canvas (sin librerías externas).
 * Si más adelante necesitas ejes, zoom o tooltips, cámbiala por Vico o MPAndroidChart.
 */
@Composable
fun LineChart(
    title: String,
    values: List<Double>,
    unit: String,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant

    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        if (values.size < 2) {
            Text("Necesitas al menos 2 sesiones para ver la tendencia.", style = MaterialTheme.typography.bodySmall)
            return@Column
        }
        Text(
            "Último: %.1f %s · Máx: %.1f %s".format(values.last(), unit, values.max(), unit),
            style = MaterialTheme.typography.bodySmall,
        )
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val min = values.min()
            val max = values.max()
            val range = (max - min).takeIf { it > 0 } ?: 1.0
            val stepX = size.width / (values.size - 1)

            repeat(4) { i ->
                val y = size.height * i / 3f
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            val points = values.mapIndexed { i, v ->
                Offset(i * stepX, (size.height - ((v - min) / range) * size.height).toFloat())
            }
            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(path, color, style = Stroke(width = 4f))
            points.forEach { drawCircle(color, radius = 6f, center = it) }
        }
    }
}
