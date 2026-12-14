package com.bioengine.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bioengine.app.ui.BioEngineUiState
import com.bioengine.app.ui.components.BioCard
import com.bioengine.app.ui.components.BioIconBadge
import com.bioengine.app.ui.components.BioStatusPill
import com.bioengine.app.ui.components.bioSwitchColors
import com.bioengine.app.ui.theme.BioPalette
import com.bioengine.core.math.CircularTime
import com.bioengine.core.math.ScheduleAndExerciseEngine
import com.bioengine.core.ports.AmbientLightReading
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityLogScreen(
    state: BioEngineUiState,
    onLogExercise: (Int, Int, Int) -> Unit,
    onDeleteExercise: (Long) -> Unit,
    onLogCaffeine: (Double, Int) -> Unit,
    onDeleteCaffeine: (Long) -> Unit,
    onReadLightSensorAsync: ((AmbientLightReading?) -> Unit) -> Unit,
    onRecordEveningHygiene: (Double, Double, Boolean, Boolean, Int?, Int) -> Unit
) {
    // Exercise state
    var exDurMin by rememberSaveable { mutableIntStateOf(45) }
    var exEndMin by rememberSaveable { mutableIntStateOf(17 * 60 + 30) }
    var exRpe by rememberSaveable { mutableIntStateOf(6) }

    // Caffeine state
    var cafMg by rememberSaveable { mutableIntStateOf(100) }
    var cafTimeMin by rememberSaveable { mutableIntStateOf(9 * 60) }

    // Evening state
    var ambientLux by rememberSaveable { mutableIntStateOf(30) }
    var scrBrightness by rememberSaveable { mutableFloatStateOf(0.4f) }
    var nightFilter by rememberSaveable { mutableStateOf(true) }
    var hasLateLeisure by rememberSaveable { mutableStateOf(false) }
    var lastLeisureMin by rememberSaveable { mutableIntStateOf(23 * 60 + 45) }
    var reopenCnt by rememberSaveable { mutableIntStateOf(0) }

    val rpeCap = state.todayOutput?.rpeMax ?: ScheduleAndExerciseEngine.rpeMax(state.userState.debtEff)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("activity_log_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Exercise Card (Sage accent)
        BioCard(contentPadding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BioIconBadge(Icons.AutoMirrored.Outlined.DirectionsRun, BioPalette.Sage, BioPalette.SageSoft, 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Vận động", style = MaterialTheme.typography.titleMedium, color = BioPalette.InkPrimary)
                }
                BioStatusPill(
                    text = "Trần RPE ${"%.1f".format(rpeCap)}",
                    backgroundColor = BioPalette.TealSoft,
                    contentColor = BioPalette.Teal
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InlineStepperPill(
                    text = "$exDurMin phút",
                    onMinus = { exDurMin = (exDurMin - 5).coerceAtLeast(5) },
                    onPlus = { exDurMin = (exDurMin + 5).coerceAtMost(240) },
                    modifier = Modifier.weight(1f)
                )
                InlineStepperPill(
                    text = CircularTime.formatMinutesAsHm(exEndMin),
                    onMinus = { exEndMin = CircularTime.mod1440(exEndMin - 15) },
                    onPlus = { exEndMin = CircularTime.mod1440(exEndMin + 15) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))

            // 2 clean rows of 5 RPE pills
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1..5, 6..10).forEach { range ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        range.forEach { level ->
                            val selected = exRpe == level
                            val (bg, fg) = when {
                                selected -> BioPalette.Teal to BioPalette.OnAccent
                                level >= 9 -> BioPalette.CoralSoft to BioPalette.Coral
                                else -> BioPalette.SoftTrack to BioPalette.InkPrimary
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(bg)
                                    .clickable { exRpe = level }
                                    .testTag("chip_rpe_$level"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$level",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fg
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = { onLogExercise(exDurMin, exEndMin, exRpe) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BioPalette.Teal,
                    contentColor = BioPalette.OnAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("btn_save_exercise")
            ) {
                Text("Thêm buổi tập", fontWeight = FontWeight.SemiBold)
            }

            if (state.todayExercises.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.todayExercises.forEach { ex ->
                        LoggedChip(
                            label = "${ex.durationMin}p · RPE ${ex.rpe} · ${CircularTime.formatMinutesAsHm(ex.endTimeMin)}",
                            onDelete = { onDeleteExercise(ex.id) }
                        )
                    }
                }
            }
        }

        // 2. Caffeine Card (Amber accent)
        BioCard(contentPadding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BioIconBadge(Icons.Outlined.LocalCafe, BioPalette.Amber, BioPalette.AmberSoft, 36.dp)
                Spacer(Modifier.width(10.dp))
                Text("Caffeine", style = MaterialTheme.typography.titleMedium, color = BioPalette.InkPrimary)
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    60 to "Trà · 60mg",
                    100 to "Cà phê · 100mg",
                    200 to "Double · 200mg"
                ).forEach { (mg, label) ->
                    val selected = cafMg == mg
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { cafMg = mg }
                            .testTag("chip_caf_$mg"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) BioPalette.AmberSoft else BioPalette.SoftTrack,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) BioPalette.AmberAccent else BioPalette.Hairline
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) BioPalette.Amber else BioPalette.InkPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InlineStepperPill(
                    text = CircularTime.formatMinutesAsHm(cafTimeMin),
                    onMinus = { cafTimeMin = CircularTime.mod1440(cafTimeMin - 30) },
                    onPlus = { cafTimeMin = CircularTime.mod1440(cafTimeMin + 30) },
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onLogCaffeine(cafMg.toDouble(), cafTimeMin) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BioPalette.Amber,
                        contentColor = BioPalette.OnAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("btn_save_caffeine")
                ) {
                    Text("Thêm", fontWeight = FontWeight.SemiBold)
                }
            }

            if (state.todayCaffeine.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.todayCaffeine.forEach { c ->
                        LoggedChip(
                            label = "${c.amountMg.roundToInt()}mg · ${CircularTime.formatMinutesAsHm(c.intakeTimeMin)}",
                            onDelete = { onDeleteCaffeine(c.id) }
                        )
                    }
                }
            }
        }

        // 3. Evening Light & Phone Hygiene Card (Indigo accent)
        BioCard(contentPadding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    BioIconBadge(Icons.Outlined.Bedtime, BioPalette.Indigo, BioPalette.IndigoSoft, 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Ánh sáng & Buổi tối", style = MaterialTheme.typography.titleMedium, color = BioPalette.InkPrimary)
                        Text(
                            text = "Hiện tại: $ambientLux lx",
                            style = MaterialTheme.typography.labelSmall,
                            color = BioPalette.Indigo,
                            modifier = Modifier.testTag("text_current_lux")
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = !state.isSamplingLight) {
                            onReadLightSensorAsync { reading ->
                                if (reading != null) {
                                    ambientLux = reading.ambientLux.roundToInt()
                                    scrBrightness = reading.screenBrightness.toFloat()
                                    nightFilter = reading.nightFilterEnabled
                                }
                            }
                        }
                        .testTag("btn_read_light_sensor"),
                    shape = RoundedCornerShape(50),
                    color = BioPalette.SoftTrack,
                    border = BorderStroke(1.dp, BioPalette.Hairline)
                ) {
                    Text(
                        text = if (state.isSamplingLight) "Đang đo..." else "Đo cảm biến",
                        style = MaterialTheme.typography.labelSmall,
                        color = BioPalette.InkPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5 to "Tối 5lx", 30 to "Ấm 30lx", 150 to "Sáng 150lx").forEach { (lx, label) ->
                    val selected = ambientLux == lx
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .clickable { ambientLux = lx },
                        shape = RoundedCornerShape(50),
                        color = if (selected) BioPalette.IndigoSoft else BioPalette.SoftTrack,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) BioPalette.Indigo else BioPalette.Hairline
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) BioPalette.Indigo else BioPalette.InkPrimary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Độ sáng màn hình", style = MaterialTheme.typography.bodyMedium, color = BioPalette.InkPrimary)
                Text(
                    "${(scrBrightness * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = BioPalette.Teal
                )
            }
            Slider(
                value = scrBrightness,
                onValueChange = { scrBrightness = it },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = BioPalette.Teal,
                    activeTrackColor = BioPalette.Teal,
                    inactiveTrackColor = BioPalette.SoftTrack
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Lọc ánh sáng xanh", style = MaterialTheme.typography.bodyMedium, color = BioPalette.InkPrimary)
                Switch(
                    checked = nightFilter,
                    onCheckedChange = { nightFilter = it },
                    colors = bioSwitchColors(BioPalette.Teal)
                )
            }

            HorizontalDivider(color = BioPalette.SoftTrack, modifier = Modifier.padding(vertical = 4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Giải trí sau giờ ngủ", style = MaterialTheme.typography.bodyMedium, color = BioPalette.InkPrimary)
                Switch(
                    checked = hasLateLeisure,
                    onCheckedChange = { hasLateLeisure = it },
                    colors = bioSwitchColors(BioPalette.Coral)
                )
            }

            if (hasLateLeisure) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InlineStepperPill(
                        text = CircularTime.formatMinutesAsHm(lastLeisureMin),
                        onMinus = { lastLeisureMin = CircularTime.mod1440(lastLeisureMin - 15) },
                        onPlus = { lastLeisureMin = CircularTime.mod1440(lastLeisureMin + 15) },
                        modifier = Modifier.weight(1f)
                    )
                    InlineStepperPill(
                        text = "Mở lại: $reopenCnt",
                        onMinus = { reopenCnt = (reopenCnt - 1).coerceAtLeast(0) },
                        onPlus = { reopenCnt = (reopenCnt + 1).coerceAtMost(20) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = {
                    onRecordEveningHygiene(
                        ambientLux.toDouble(),
                        scrBrightness.toDouble(),
                        nightFilter,
                        true,
                        if (hasLateLeisure) lastLeisureMin else null,
                        if (hasLateLeisure) reopenCnt else 0
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BioPalette.Teal,
                    contentColor = BioPalette.OnAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("btn_save_evening_hygiene")
            ) {
                Text("Lưu buổi tối", fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(72.dp))
    }
}

@Composable
private fun InlineStepperPill(
    text: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(16.dp),
        color = BioPalette.SoftTrack,
        border = BorderStroke(1.dp, BioPalette.Hairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text, style = MaterialTheme.typography.titleSmall, color = BioPalette.InkPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallCircleStep("−", onMinus)
                SmallCircleStep("+", onPlus)
            }
        }
    }
}

@Composable
private fun SmallCircleStep(symbol: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = BioPalette.BadgeSurface,
        border = BorderStroke(1.dp, BioPalette.Hairline)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, style = MaterialTheme.typography.labelLarge, color = BioPalette.InkPrimary)
        }
    }
}

@Composable
private fun LoggedChip(label: String, onDelete: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = BioPalette.SoftTrack,
        border = BorderStroke(1.dp, BioPalette.Hairline)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = BioPalette.InkPrimary)
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Xóa",
                tint = BioPalette.InkSecondary,
                modifier = Modifier
                    .size(16.dp)
                    .clickable(onClick = onDelete)
            )
        }
    }
}
