package com.bioengine.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.PhonelinkErase
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bioengine.app.ui.BioEngineUiState
import com.bioengine.app.ui.components.AlertnessChart
import com.bioengine.app.ui.components.BioBrandTopBar
import com.bioengine.app.ui.components.BioCard
import com.bioengine.app.ui.components.BioIconBadge
import com.bioengine.app.ui.components.BioStatusPill
import com.bioengine.app.ui.components.RecoveryPlanCard
import com.bioengine.app.ui.components.SafetyBannerCard
import com.bioengine.app.ui.components.formatVietnameseShortDate
import com.bioengine.app.ui.theme.BioPalette
import com.bioengine.core.math.CircularTime
import com.bioengine.core.math.ScheduleAndExerciseEngine
import com.bioengine.core.model.SafetyFlag
import com.bioengine.core.model.ScheduleBlockType
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    state: BioEngineUiState,
    onNavigateCheckIn: () -> Unit,
    onNavigateDeepWork: () -> Unit,
    onNavigateScreening: () -> Unit,
    onDashboardViewed: () -> Unit
) {
    LaunchedEffect(state.todayLog?.dateIso) {
        if (state.todayLog != null) {
            onDashboardViewed()
        }
    }

    val output = state.todayOutput
    val isDetox = output != null && SafetyFlag.DATA_DETOX in output.safetyFlags
    val isLearning = output?.isLearningCircadian ?: (state.recentLogs.size < 14)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BioPalette.Canvas)
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Minimal Brand Header
        item {
            BioBrandTopBar(
                subtitle = formatVietnameseShortDate(state.todayIso),
                badgeText = if (isLearning) "Đang học" else "Ổn định",
                badgeBg = if (isLearning) BioPalette.AmberSoft else BioPalette.TealSoft,
                badgeFg = if (isLearning) BioPalette.Amber else BioPalette.Teal,
                badgeDot = if (isLearning) BioPalette.AmberAccent else BioPalette.Teal,
                badgeTag = if (isLearning) "chip_learning_circadian" else "chip_stable_circadian"
            )
        }

        // 2. Safety Banners (only when active)
        if (output != null && output.safetyFlags.isNotEmpty()) {
            item {
                SafetyBannerCard(
                    flags = output.safetyFlags,
                    onOpenScreening = onNavigateScreening
                )
            }
        }

        // 3. Hero Readiness Card (or Clean Morning Check-in CTA)
        item {
            if (output == null) {
                val anchors = ScheduleAndExerciseEngine.anchorTimes(
                    state.userState.msfSc,
                    state.userState.sBaseClamped
                )
                BioCard(
                    containerColor = BioPalette.TealTint,
                    borderColor = BioPalette.TealSoft
                ) {
                    Text(
                        text = "Chào buổi sáng",
                        style = MaterialTheme.typography.headlineSmall,
                        color = BioPalette.InkPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BioStatusPill(
                            text = "Ngủ ${CircularTime.formatHoursAsHm(anchors.tBedHour)}",
                            backgroundColor = BioPalette.IndigoSoft,
                            contentColor = BioPalette.Indigo
                        )
                        BioStatusPill(
                            text = "Dậy ${CircularTime.formatHoursAsHm(anchors.tWakeHour)}",
                            backgroundColor = BioPalette.AmberSoft,
                            contentColor = BioPalette.Amber
                        )
                        BioStatusPill(
                            text = "Nền ${"%.1f".format(state.userState.sBaseClamped)}h",
                            backgroundColor = BioPalette.Card,
                            contentColor = BioPalette.Teal
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onNavigateCheckIn,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BioPalette.Teal,
                            contentColor = BioPalette.OnAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("btn_start_checkin")
                    ) {
                        Text("Check-in buổi sáng")
                    }
                }
            } else {
                BioCard {
                    if (isDetox) {
                        Column(
                            modifier = Modifier.testTag("drs_hidden_detox"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Nhịp sinh học hôm nay",
                                style = MaterialTheme.typography.titleLarge,
                                color = BioPalette.InkPrimary
                            )
                            Text(
                                text = "Khối Deep Work gợi ý: ${output.lDwMin.roundToInt()}p • Nghỉ ${output.bDwMin.roundToInt()}p",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BioPalette.InkSecondary
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Circular Readiness Ring
                            Box(
                                modifier = Modifier.size(116.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val sweep = (output.drsScore / 100.0).toFloat().coerceIn(0f, 1f) * 360f
                                val ringColors = BioPalette.current
                                Canvas(modifier = Modifier.size(110.dp)) {
                                    drawArc(
                                        color = ringColors.tealSoft,
                                        startAngle = -90f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                    drawArc(
                                        color = ringColors.teal,
                                        startAngle = -90f,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${output.drsScore.roundToInt()}",
                                        style = MaterialTheme.typography.headlineLarge,
                                        color = BioPalette.InkPrimary,
                                        modifier = Modifier.testTag("drs_score_value")
                                    )
                                    Text(
                                        text = "Sẵn sàng",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BioPalette.InkSecondary
                                    )
                                }
                            }

                            Spacer(Modifier.width(18.dp))

                            // Right side 3 crisp stat rows
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics(mergeDescendants = true) {}
                                    .testTag("dashboard_sleep_summary"),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HeroMetricRow(
                                    dotColor = BioPalette.Indigo,
                                    label = "Ngủ",
                                    value = "%.2fh".format(state.todayLog?.tstHours ?: 0.0)
                                )
                                HeroMetricRow(
                                    dotColor = BioPalette.AmberAccent,
                                    label = "Nợ ngủ",
                                    value = "%.1fh".format(output.debtEff)
                                )
                                HeroMetricRow(
                                    dotColor = BioPalette.Teal,
                                    label = "Mục tiêu",
                                    value = "%.1fh".format(state.userState.sBaseClamped)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onNavigateCheckIn,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BioPalette.Hairline),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(Icons.Outlined.EditNote, null, modifier = Modifier.size(18.dp), tint = BioPalette.InkPrimary)
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Sửa Check-in",
                                color = BioPalette.InkPrimary,
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Button(
                            onClick = onNavigateDeepWork,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BioPalette.Teal,
                                contentColor = BioPalette.OnAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(Icons.Outlined.Bolt, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Deep Work ${output.lDwMin.roundToInt()}p",
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        // 4. 2x2 Color-Coded Pillar Bento Grid
        if (output != null && !isDetox) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PillarBentoCard(
                            title = "Giấc ngủ",
                            score = output.pillarScores.xSleep.roundToInt(),
                            tagText = "${output.pillarScores.xSleep.roundToInt()}/100",
                            icon = Icons.Outlined.Bedtime,
                            accent = BioPalette.Indigo,
                            bgTint = BioPalette.IndigoSoft,
                            borderColor = BioPalette.IndigoBorder,
                            modifier = Modifier.weight(1f)
                        )
                        PillarBentoCard(
                            title = "Nhịp sinh học",
                            score = output.pillarScores.cAlign.roundToInt(),
                            tagText = "SRI ${output.sri.roundToInt()}",
                            icon = Icons.Outlined.WbSunny,
                            accent = BioPalette.Amber,
                            bgTint = BioPalette.AmberSoft,
                            borderColor = BioPalette.AmberBorder,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PillarBentoCard(
                            title = "Vận động",
                            score = output.pillarScores.xExer.roundToInt(),
                            tagText = "RPE ≤ ${"%.1f".format(output.rpeMax)}",
                            icon = Icons.AutoMirrored.Outlined.DirectionsRun,
                            accent = BioPalette.Sage,
                            bgTint = BioPalette.SageSoft,
                            borderColor = BioPalette.SageBorder,
                            modifier = Modifier.weight(1f)
                        )
                        val hygScore = output.pillarScores.dHyg.roundToInt()
                        val hygOptimal = hygScore >= 85
                        PillarBentoCard(
                            title = "Vệ sinh số",
                            score = hygScore,
                            tagText = if (hygOptimal) "Tối ưu" else "Cần chú ý",
                            icon = Icons.Outlined.PhonelinkErase,
                            accent = if (hygOptimal) BioPalette.Teal else BioPalette.Coral,
                            bgTint = if (hygOptimal) BioPalette.TealTint else BioPalette.CoralSoft,
                            borderColor = if (hygOptimal) BioPalette.TealSoft else BioPalette.CoralBorder,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 5. Strategic Nap Plan Card (when triggered)
        if (output?.napPlan != null) {
            item {
                val nap = output.napPlan!!
                BioCard(
                    containerColor = BioPalette.IndigoSoft,
                    borderColor = BioPalette.IndigoBorder,
                    contentPadding = 14.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BioIconBadge(Icons.Outlined.Bedtime, BioPalette.Indigo, BioPalette.BadgeSurface, 34.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Ngủ trưa ${nap.durationMin} phút", style = MaterialTheme.typography.titleSmall, color = BioPalette.Indigo)
                                Text(
                                    "${CircularTime.formatHoursAsHm(nap.startHour)} – ${CircularTime.formatHoursAsHm(nap.endHour)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BioPalette.InkSecondary
                                )
                            }
                        }
                        BioStatusPill("Khuyến nghị", BioPalette.BadgeSurface, BioPalette.Indigo)
                    }
                }
            }
        }

        // 6. 24h Alertness Curve
        if (output != null && output.alertnessCurve.isNotEmpty()) {
            item {
                AlertnessChart(curve = output.alertnessCurve)
            }
        }

        // 7. Compact 1-Line 24h Schedule Card ("Lịch hôm nay")
        if (output != null && output.scheduleBlocks.isNotEmpty()) {
            item {
                BioCard {
                    Text(
                        text = "Lịch hôm nay",
                        style = MaterialTheme.typography.titleMedium,
                        color = BioPalette.InkPrimary
                    )
                    Spacer(Modifier.height(10.dp))
                    output.scheduleBlocks.forEachIndexed { idx, block ->
                        val (shortLabel, dotColor) = when (block.type) {
                            ScheduleBlockType.MORNING_LIGHT -> "Ánh sáng sớm" to BioPalette.AmberAccent
                            ScheduleBlockType.PEAK_1_ANALYTICAL -> "Deep Work" to BioPalette.Teal
                            ScheduleBlockType.CIRCADIAN_DIP -> "Nghỉ trưa" to BioPalette.Indigo
                            ScheduleBlockType.PHYSICAL_PEAK -> "Vận động" to BioPalette.Sage
                            ScheduleBlockType.OFF_PEAK_CREATIVE -> "Sáng tạo" to BioPalette.Coral
                            ScheduleBlockType.WIND_DOWN -> "Hạ nhiệt" to BioPalette.Indigo
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = shortLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = BioPalette.InkPrimary
                                )
                            }
                            Text(
                                text = "${CircularTime.formatHoursAsHm(block.startHour)} – ${CircularTime.formatHoursAsHm(block.endHour)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BioPalette.InkSecondary
                            )
                        }
                        if (idx < output.scheduleBlocks.lastIndex) {
                            HorizontalDivider(color = BioPalette.SoftTrack, thickness = 1.dp)
                        }
                    }
                }
            }
        }

        // 8. Compact 7-Night Recovery Card
        if (output != null && output.recoveryPlan.isNotEmpty()) {
            item {
                RecoveryPlanCard(
                    recoveryPlan = output.recoveryPlan,
                    currentDebtHours = output.debtEff
                )
            }
        }
    }
}

@Composable
private fun HeroMetricRow(
    dotColor: Color,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = BioPalette.InkSecondary)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = BioPalette.InkPrimary
        )
    }
}

@Composable
private fun PillarBentoCard(
    title: String,
    score: Int,
    tagText: String,
    icon: ImageVector,
    accent: Color,
    bgTint: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    BioCard(
        modifier = modifier,
        containerColor = bgTint,
        borderColor = borderColor,
        cornerRadius = 20.dp,
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BioIconBadge(icon = icon, tint = accent, backgroundColor = BioPalette.BadgeSurface, size = 32.dp)
            Text(
                text = tagText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = BioPalette.InkSecondary
        )
        Text(
            text = "$score",
            style = MaterialTheme.typography.headlineSmall,
            color = BioPalette.InkPrimary
        )
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(BioPalette.BadgeSurface.copy(alpha = 0.75f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((score / 100f).coerceIn(0f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accent)
            )
        }
    }
}
