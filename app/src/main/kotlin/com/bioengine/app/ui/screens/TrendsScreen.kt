package com.bioengine.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bioengine.app.ui.BioEngineUiState
import com.bioengine.app.ui.components.BioBrandTopBar
import com.bioengine.app.ui.components.BioCard
import com.bioengine.app.ui.components.BioStatusPill
import com.bioengine.app.ui.components.buildSmoothPath
import com.bioengine.app.ui.components.formatDayMonth
import com.bioengine.app.ui.theme.BioPalette
import com.bioengine.core.math.CircularTime
import com.bioengine.core.model.SafetyFlag
import kotlin.math.roundToInt

@Composable
fun TrendsScreen(state: BioEngineUiState) {
    val isDetox = state.todayOutput?.safetyFlags?.contains(SafetyFlag.DATA_DETOX) == true
    val isLearning = state.todayOutput?.isLearningCircadian ?: (state.recentLogs.size < 14)
    val latestOut = state.recentOutputs.lastOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BioPalette.Canvas)
            .testTag("trends_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            BioBrandTopBar(
                badgeText = if (isLearning) "Đang học" else "Ổn định",
                badgeBg = if (isLearning) BioPalette.AmberSoft else BioPalette.TealSoft,
                badgeFg = if (isLearning) BioPalette.Amber else BioPalette.Teal,
                badgeDot = if (isLearning) BioPalette.AmberAccent else BioPalette.Teal
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Xu hướng", style = MaterialTheme.typography.headlineSmall, color = BioPalette.InkPrimary)
                BioStatusPill("14 ngày", BioPalette.SoftTrack, BioPalette.InkSecondary)
            }
        }

        // 2x2 Color-Tinted KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TrendKpiTile(
                        label = "Ngủ nền",
                        value = "%.1fh".format(state.userState.sBaseClamped),
                        bg = BioPalette.TealTint,
                        border = BioPalette.TealSoft,
                        accent = BioPalette.Teal,
                        modifier = Modifier.weight(1f)
                    )
                    TrendKpiTile(
                        label = "Đỉnh ngủ",
                        value = CircularTime.formatHoursAsHm(state.userState.msfSc),
                        bg = BioPalette.IndigoSoft,
                        border = BioPalette.IndigoBorder,
                        accent = BioPalette.Indigo,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TrendKpiTile(
                        label = "Đều đặn",
                        value = "${latestOut?.sri?.roundToInt() ?: 85}",
                        bg = BioPalette.AmberSoft,
                        border = BioPalette.AmberBorder,
                        accent = BioPalette.Amber,
                        modifier = Modifier.weight(1f)
                    )
                    TrendKpiTile(
                        label = "Lệch cuối tuần",
                        value = "%.1fh".format(latestOut?.sjl ?: 0.0),
                        bg = BioPalette.SageSoft,
                        border = BioPalette.SageBorder,
                        accent = BioPalette.Sage,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (state.recentOutputs.isEmpty()) {
            item {
                BioCard {
                    Text("Chưa có lịch sử", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Hoàn tất Check-in buổi sáng để bắt đầu vẽ biểu đồ 14 ngày.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BioPalette.InkSecondary
                    )
                }
            }
        } else {
            // 1. Readiness Smooth Area Chart
            if (!isDetox) {
                item {
                    val avgDrs = state.recentOutputs.map { it.drsScore }.average().roundToInt()
                    SmoothAreaChartCard(
                        title = "Sẵn sàng",
                        badgeText = "TB $avgDrs",
                        badgeBg = BioPalette.TealSoft,
                        badgeFg = BioPalette.Teal,
                        values = state.recentOutputs.map { it.drsScore },
                        labels = state.recentOutputs.map { formatDayMonth(it.dateIso) },
                        maxVal = 100.0,
                        lineColor = BioPalette.Teal
                    )
                }
            }

            // 2. Sleep Duration Rounded Bar Chart with S_base reference line
            item {
                val avgTst = state.recentLogs.map { it.tstHours }.average()
                SleepBarChartCard(
                    title = "Giờ ngủ thực",
                    badgeText = "TB %.1fh".format(avgTst),
                    values = state.recentLogs.map { it.tstHours },
                    labels = state.recentLogs.map { formatDayMonth(it.dateIso) },
                    targetHours = state.userState.sBaseClamped
                )
            }

            // 3. Sleep Debt Trend Chart
            item {
                val latestDebt = state.recentOutputs.last().debtEff
                SmoothAreaChartCard(
                    title = "Nợ ngủ tích lũy",
                    badgeText = "%.1fh".format(latestDebt),
                    badgeBg = BioPalette.AmberSoft,
                    badgeFg = BioPalette.Amber,
                    values = state.recentOutputs.map { it.debtEff },
                    labels = state.recentOutputs.map { formatDayMonth(it.dateIso) },
                    maxVal = maxOf(4.0, (state.recentOutputs.maxOfOrNull { it.debtEff } ?: 3.0) * 1.2),
                    lineColor = BioPalette.AmberAccent
                )
            }

            // 4. Compact Recent Nights List
            item {
                Text("Gần đây", style = MaterialTheme.typography.titleMedium, color = BioPalette.InkPrimary)
                Spacer(Modifier.height(8.dp))
                BioCard(contentPadding = 14.dp) {
                    val reversedLogs = state.recentLogs.reversed().take(7)
                    reversedLogs.forEachIndexed { idx, log ->
                        val out = state.recentOutputs.firstOrNull { it.dateIso == log.dateIso }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    formatDayMonth(log.dateIso),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BioPalette.InkPrimary
                                )
                                Text(
                                    "${CircularTime.formatHoursAsHm(log.tSleepHour)} – ${CircularTime.formatMinutesAsHm(log.tWakeMin)} (${"%.1f".format(log.tstHours)}h)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BioPalette.InkSecondary
                                )
                            }
                            if (out != null && !isDetox) {
                                val score = out.drsScore.roundToInt()
                                val (bg, fg) = when {
                                    score >= 80 -> BioPalette.TealSoft to BioPalette.Teal
                                    score >= 60 -> BioPalette.AmberSoft to BioPalette.Amber
                                    else -> BioPalette.CoralSoft to BioPalette.Coral
                                }
                                BioStatusPill("DRS $score", bg, fg)
                            }
                        }
                        if (idx < reversedLogs.lastIndex) {
                            HorizontalDivider(color = BioPalette.SoftTrack)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendKpiTile(
    label: String,
    value: String,
    bg: Color,
    border: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    BioCard(
        modifier = modifier,
        containerColor = bg,
        borderColor = border,
        cornerRadius = 18.dp,
        contentPadding = 14.dp
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = accent)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.headlineSmall, color = accent)
    }
}

@Composable
private fun SmoothAreaChartCard(
    title: String,
    badgeText: String,
    badgeBg: Color,
    badgeFg: Color,
    values: List<Double>,
    labels: List<String>,
    maxVal: Double,
    lineColor: Color
) {
    if (values.isEmpty()) return
    BioCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = BioPalette.InkPrimary)
            BioStatusPill(badgeText, badgeBg, badgeFg)
        }
        Spacer(Modifier.height(14.dp))
        val colors = BioPalette.current
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
        ) {
            val w = size.width
            val h = size.height
            val padTop = 10f
            val padBottom = 10f
            val plotH = h - padTop - padBottom

            drawLine(colors.hairline, Offset(0f, padTop + plotH), Offset(w, padTop + plotH), strokeWidth = 1.5f)
            drawLine(colors.softTrack, Offset(0f, padTop + plotH / 2f), Offset(w, padTop + plotH / 2f), strokeWidth = 1f)

            if (values.size == 1) {
                val y = padTop + plotH * (1f - (values[0] / maxVal).toFloat().coerceIn(0f, 1f))
                drawCircle(lineColor, radius = 8f, center = Offset(w / 2f, y))
            } else {
                val pts = values.mapIndexed { idx, v ->
                    val x = w * (idx.toFloat() / (values.size - 1).toFloat())
                    val y = padTop + plotH * (1f - (v / maxVal).toFloat().coerceIn(0f, 1f))
                    Offset(x, y)
                }
                val linePath = buildSmoothPath(pts)
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(w, padTop + plotH)
                    lineTo(0f, padTop + plotH)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.20f), Color.Transparent),
                        startY = padTop,
                        endY = padTop + plotH
                    )
                )
                drawPath(linePath, lineColor, style = Stroke(width = 4.5f, cap = StrokeCap.Round))
                pts.forEach { p ->
                    drawCircle(colors.card, radius = 5.5f, center = p)
                    drawCircle(lineColor, radius = 4f, center = p)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(labels.firstOrNull() ?: "", style = MaterialTheme.typography.labelSmall, color = BioPalette.InkSecondary)
            if (labels.size > 1) {
                Text(labels.last(), style = MaterialTheme.typography.labelSmall, color = BioPalette.InkSecondary)
            }
        }
    }
}

@Composable
private fun SleepBarChartCard(
    title: String,
    badgeText: String,
    values: List<Double>,
    labels: List<String>,
    targetHours: Double
) {
    if (values.isEmpty()) return
    val maxHours = maxOf(10.0, targetHours + 1.5, (values.maxOrNull() ?: 8.0) + 1.0)

    BioCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = BioPalette.InkPrimary)
            BioStatusPill(badgeText, BioPalette.IndigoSoft, BioPalette.Indigo)
        }
        Spacer(Modifier.height(14.dp))
        val colors = BioPalette.current
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp)
        ) {
            val w = size.width
            val h = size.height
            val targetY = h * (1f - (targetHours / maxHours).toFloat().coerceIn(0f, 1f))
            drawLine(
                color = colors.indigo.copy(alpha = 0.45f),
                start = Offset(0f, targetY),
                end = Offset(w, targetY),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
            )

            val slotW = w / values.size.coerceAtLeast(1)
            val barW = (slotW * 0.56f).coerceIn(10f, 36f)
            values.forEachIndexed { idx, v ->
                val barH = h * (v / maxHours).toFloat().coerceIn(0.05f, 1f)
                val x = idx * slotW + (slotW - barW) / 2f
                val color = if (idx == values.lastIndex) colors.indigo else colors.indigo.copy(alpha = 0.72f)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, h - barH),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(labels.firstOrNull() ?: "", style = MaterialTheme.typography.labelSmall, color = BioPalette.InkSecondary)
            Text("Mục tiêu %.1fh".format(targetHours), style = MaterialTheme.typography.labelSmall, color = BioPalette.Indigo)
            if (labels.size > 1) {
                Text(labels.last(), style = MaterialTheme.typography.labelSmall, color = BioPalette.InkSecondary)
            }
        }
    }
}
