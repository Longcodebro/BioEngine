package com.bioengine.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.bioengine.app.ui.theme.BioPalette
import com.bioengine.core.math.CircularTime
import com.bioengine.core.model.AlertnessPoint

@Composable
fun AlertnessChart(
    curve: List<AlertnessPoint>,
    modifier: Modifier = Modifier
) {
    if (curve.isEmpty()) return

    val hasCaffeineEffect = curve.any { it.caffeineFactor < 0.999 }
    val peakIndex = curve.indices.maxByOrNull { curve[it].alertnessEffective } ?: 0
    val peakTime = CircularTime.formatMinutesAsHm(curve[peakIndex].minuteOfDay)

    BioCard(modifier = modifier.testTag("alertness_curve_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tỉnh táo 24h",
                style = MaterialTheme.typography.titleMedium,
                color = BioPalette.InkPrimary
            )
            BioStatusPill(
                text = "Đỉnh $peakTime",
                backgroundColor = BioPalette.TealSoft,
                contentColor = BioPalette.Teal
            )
        }

        Spacer(Modifier.height(14.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            val w = size.width
            val h = size.height
            val padTop = 12f
            val padBottom = 10f
            val plotH = h - padTop - padBottom

            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                val y = padTop + plotH * (1f - frac)
                drawLine(
                    color = BioPalette.Hairline,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.5f
                )
            }

            val n = curve.size
            if (n < 2) return@Canvas

            val rawPts = curve.mapIndexed { idx, pt ->
                val x = w * (idx.toFloat() / (n - 1).toFloat())
                val y = padTop + plotH * (1f - (pt.alertnessRaw.toFloat() / 100f))
                Offset(x, y)
            }
            val effPts = curve.mapIndexed { idx, pt ->
                val x = w * (idx.toFloat() / (n - 1).toFloat())
                val y = padTop + plotH * (1f - (pt.alertnessEffective.toFloat() / 100f))
                Offset(x, y)
            }

            val rawPath = buildSmoothPath(rawPts)
            val fillPath = Path().apply {
                addPath(rawPath)
                lineTo(w, padTop + plotH)
                lineTo(0f, padTop + plotH)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(BioPalette.Teal.copy(alpha = 0.20f), Color.Transparent),
                    startY = padTop,
                    endY = padTop + plotH
                )
            )
            drawPath(
                path = rawPath,
                color = BioPalette.Teal,
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )

            if (hasCaffeineEffect) {
                val effPath = buildSmoothPath(effPts)
                drawPath(
                    path = effPath,
                    color = BioPalette.AmberAccent,
                    style = Stroke(
                        width = 4f,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )
                )
            }

            // Peak ring indicator
            val pk = effPts[peakIndex]
            drawCircle(color = BioPalette.Card, radius = 9f, center = pk)
            drawCircle(
                color = if (hasCaffeineEffect) BioPalette.AmberAccent else BioPalette.Teal,
                radius = 9f,
                center = pk,
                style = Stroke(width = 4.5f)
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val ticks = listOf(0, 24, 48, 72).filter { it < curve.size }
            ticks.forEach { idx ->
                Text(
                    text = CircularTime.formatMinutesAsHm(curve[idx].minuteOfDay),
                    style = MaterialTheme.typography.labelSmall,
                    color = BioPalette.InkSecondary
                )
            }
        }
    }
}

internal fun buildSmoothPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size) {
        val prev = points[i - 1]
        val curr = points[i]
        val midX = (prev.x + curr.x) / 2f
        path.cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
    }
    return path
}
