package com.bioengine.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

        if (hasCaffeineEffect) {
            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(BioPalette.Teal)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text("Tự nhiên", style = MaterialTheme.typography.labelSmall, color = BioPalette.InkSecondary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(BioPalette.AmberAccent)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text("Có caffeine", style = MaterialTheme.typography.labelSmall, color = BioPalette.InkSecondary)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        val colors = BioPalette.current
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
                    color = colors.hairline,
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
                    colors = listOf(colors.teal.copy(alpha = 0.22f), Color.Transparent),
                    startY = padTop,
                    endY = padTop + plotH
                )
            )
            drawPath(
                path = rawPath,
                color = colors.teal,
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )

            if (hasCaffeineEffect) {
                val effPath = buildSmoothPath(effPts)
                drawPath(
                    path = effPath,
                    color = colors.amberAccent,
                    style = Stroke(
                        width = 4f,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )
                )
            }

            // Peak ring indicator
            val pk = effPts[peakIndex]
            drawCircle(color = colors.card, radius = 9f, center = pk)
            drawCircle(
                color = if (hasCaffeineEffect) colors.amberAccent else colors.teal,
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
            // 5 evenly spaced ticks (+0h, +6h, +12h, +18h, +24h) matching x = idx / (n - 1)
            val ticks = listOf(0, 24, 48, 72, curve.lastIndex)
                .distinct()
                .filter { it in curve.indices }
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
