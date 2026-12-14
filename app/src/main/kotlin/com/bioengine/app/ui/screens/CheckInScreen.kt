package com.bioengine.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bioengine.app.ui.BioEngineUiState
import com.bioengine.app.ui.components.BioBrandTopBar
import com.bioengine.app.ui.components.BioCard
import com.bioengine.app.ui.components.BioSegmentedPill
import com.bioengine.app.ui.components.BioStatusPill
import com.bioengine.app.ui.components.bioSwitchColors
import com.bioengine.app.ui.components.formatDayMonth
import com.bioengine.app.ui.theme.BioPalette
import com.bioengine.core.math.CircularTime
import com.bioengine.core.math.SleepPreprocessingEngine
import com.bioengine.core.ports.AmbientLightReading
import java.time.LocalDate

@Composable
fun LoggingHostScreen(
    state: BioEngineUiState,
    onSelectCheckInDate: (String) -> Unit,
    onSubmitCheckIn: (Int, Int, Int, Int, Boolean, Double?, String) -> Unit,
    onLogExercise: (Int, Int, Int) -> Unit,
    onDeleteExercise: (Long) -> Unit,
    onLogCaffeine: (Double, Int) -> Unit,
    onDeleteCaffeine: (Long) -> Unit,
    onReadLightSensorAsync: ((AmbientLightReading?) -> Unit) -> Unit,
    onRecordEveningHygiene: (Double, Double, Boolean, Boolean, Int?, Int) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val isLearning = state.todayOutput?.isLearningCircadian ?: (state.recentLogs.size < 14)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BioPalette.Canvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BioBrandTopBar(
                badgeText = if (isLearning) "Đang học" else "Ổn định",
                badgeBg = if (isLearning) BioPalette.AmberSoft else BioPalette.TealSoft,
                badgeFg = if (isLearning) BioPalette.Amber else BioPalette.Teal,
                badgeDot = if (isLearning) BioPalette.AmberAccent else BioPalette.Teal
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BioSegmentedPill(
                    options = listOf(
                        "Giấc ngủ" to "tab_sleep_checkin",
                        "Hoạt động" to "tab_activity_log"
                    ),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = formatDayMonth(
                        if (selectedTab == 0 && state.selectedCheckInDateIso.isNotBlank()) {
                            state.selectedCheckInDateIso
                        } else {
                            state.todayIso
                        }
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = BioPalette.InkSecondary
                )
            }
        }

        if (selectedTab == 0) {
            CheckInScreen(
                state = state,
                onSelectCheckInDate = onSelectCheckInDate,
                onSubmitCheckIn = onSubmitCheckIn
            )
        } else {
            ActivityLogScreen(
                state = state,
                onLogExercise = onLogExercise,
                onDeleteExercise = onDeleteExercise,
                onLogCaffeine = onLogCaffeine,
                onDeleteCaffeine = onDeleteCaffeine,
                onReadLightSensorAsync = onReadLightSensorAsync,
                onRecordEveningHygiene = onRecordEveningHygiene
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckInScreen(
    state: BioEngineUiState,
    onSelectCheckInDate: (String) -> Unit,
    onSubmitCheckIn: (Int, Int, Int, Int, Boolean, Double?, String) -> Unit
) {
    val todayIso = state.todayIso
    val yesterdayIso = remember(todayIso) {
        runCatching { LocalDate.parse(todayIso).minusDays(1).toString() }.getOrDefault(todayIso)
    }
    val activeDateIso = state.selectedCheckInDateIso.takeIf { it.isNotBlank() } ?: todayIso
    val isYesterday = activeDateIso == yesterdayIso && yesterdayIso != todayIso

    val prefill = if (activeDateIso == todayIso) {
        state.selectedCheckInPrefill ?: state.morningPrefill
    } else {
        state.selectedCheckInPrefill
    }
    val existing = if (activeDateIso == todayIso) {
        state.selectedCheckInLog ?: state.todayLog
    } else {
        state.selectedCheckInLog
    }

    val initialBed = existing?.tBedRawMin ?: prefill?.suggestedBedRawMin ?: (23 * 60 + 30)
    val initialWake = existing?.tWakeMin ?: prefill?.suggestedWakeMin ?: (7 * 60 + 30)
    val initialSol = existing?.solMin ?: 10
    val initialKss = existing?.kssMorning ?: 3
    val initialFree = existing?.isFreeDay ?: (prefill?.suggestedIsFreeDay ?: false)
    val initialAllNighter = (existing?.continuousWakeHours ?: 0.0) > 20.2

    var bedMin by rememberSaveable(activeDateIso, existing?.updatedAtMs) { mutableIntStateOf(initialBed) }
    var wakeMin by rememberSaveable(activeDateIso, existing?.updatedAtMs) { mutableIntStateOf(initialWake) }
    var solMin by rememberSaveable(activeDateIso, existing?.updatedAtMs) { mutableIntStateOf(initialSol) }
    var customSolText by rememberSaveable(activeDateIso, existing?.updatedAtMs) { mutableStateOf("") }
    var kssMorning by rememberSaveable(activeDateIso, existing?.updatedAtMs) { mutableIntStateOf(initialKss) }
    var isFreeDay by rememberSaveable(activeDateIso, existing?.updatedAtMs) { mutableStateOf(initialFree) }
    var isAllNighter by rememberSaveable(activeDateIso, existing?.updatedAtMs) { mutableStateOf(initialAllNighter) }

    // Optional TimePicker Dialog when user taps clock digits directly
    var pickerTarget by remember { mutableStateOf<String?>(null) }

    if (pickerTarget != null) {
        val editingBed = pickerTarget == "bed"
        val curMin = if (editingBed) bedMin else wakeMin
        val tpState = rememberTimePickerState(
            initialHour = (curMin / 60).coerceIn(0, 23),
            initialMinute = (curMin % 60).coerceIn(0, 59),
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { pickerTarget = null },
            containerColor = BioPalette.Card,
            title = {
                Text(
                    text = if (editingBed) "Chọn giờ đi ngủ" else "Chọn giờ thức dậy",
                    style = MaterialTheme.typography.titleMedium,
                    color = BioPalette.InkPrimary
                )
            },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = tpState)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = CircularTime.mod1440(tpState.hour * 60 + tpState.minute)
                    if (editingBed) bedMin = chosen else wakeMin = chosen
                    pickerTarget = null
                }) {
                    Text("Chọn", color = BioPalette.Teal, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickerTarget = null }) {
                    Text("Hủy", color = BioPalette.InkSecondary)
                }
            }
        )
    }

    val preview = remember(bedMin, solMin, wakeMin) {
        SleepPreprocessingEngine.preprocess(bedMin, solMin, wakeMin)
    }

    val kssLabel = when (kssMorning) {
        in 1..3 -> "Tỉnh táo"
        in 4..6 -> "Bình thường"
        else -> "Buồn ngủ"
    }
    val (kssPillBg, kssPillFg) = when (kssMorning) {
        in 1..3 -> BioPalette.TealSoft to BioPalette.Teal
        in 4..6 -> BioPalette.AmberSoft to BioPalette.Amber
        else -> BioPalette.CoralSoft to BioPalette.Coral
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("checkin_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Compact Today / Yesterday Backfill Selector
        if (todayIso.isNotBlank() && yesterdayIso != todayIso) {
            BioSegmentedPill(
                options = listOf(
                    "Hôm nay (${formatDayMonth(todayIso)})" to "chip_date_today",
                    "Hôm qua (${formatDayMonth(yesterdayIso)})" to "chip_date_yesterday"
                ),
                selectedIndex = if (isYesterday) 1 else 0,
                onSelect = { idx ->
                    onSelectCheckInDate(if (idx == 0) todayIso else yesterdayIso)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 1. Tactile Sleep Window Card (tap clock to open TimePicker, or +/- steppers)
        BioCard(contentPadding = 14.dp) {
            SleepTimePanel(
                label = "Đi ngủ",
                icon = Icons.Outlined.Bedtime,
                minutes = bedMin,
                accentColor = BioPalette.Indigo,
                bgColor = BioPalette.IndigoSoft,
                borderColor = BioPalette.IndigoBorder,
                tagPrefix = "bed",
                onOpenPicker = { pickerTarget = "bed" },
                onChange = { bedMin = CircularTime.mod1440(it) }
            )

            Spacer(Modifier.height(10.dp))

            SleepTimePanel(
                label = "Thức dậy",
                icon = Icons.Outlined.WbSunny,
                minutes = wakeMin,
                accentColor = BioPalette.Amber,
                bgColor = BioPalette.AmberSoft,
                borderColor = BioPalette.AmberBorder,
                tagPrefix = "wake",
                onOpenPicker = { pickerTarget = "wake" },
                onChange = { wakeMin = CircularTime.mod1440(it) }
            )

            Spacer(Modifier.height(12.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
                color = BioPalette.TealSoft
            ) {
                Text(
                    text = "Vào giấc ${CircularTime.formatHoursAsHm(preview.tSleepHour)}  •  ${"%.2f".format(preview.tstHours)} giờ ngủ",
                    style = MaterialTheme.typography.titleSmall,
                    color = BioPalette.InkPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                        .testTag("checkin_preview_tst")
                )
            }
        }

        // 2. Sleep Onset Latency (Vào giấc)
        BioCard(contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Vào giấc", style = MaterialTheme.typography.titleMedium, color = BioPalette.InkPrimary)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = BioPalette.SoftTrack,
                    border = BorderStroke(1.dp, BioPalette.Hairline),
                    modifier = Modifier.width(120.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (customSolText.isEmpty()) {
                            Text(
                                "Khác (phút)",
                                style = MaterialTheme.typography.labelMedium,
                                color = BioPalette.InkSecondary
                            )
                        }
                        BasicTextField(
                            value = customSolText,
                            onValueChange = { txt ->
                                customSolText = txt.filter(Char::isDigit).take(3)
                                customSolText.toIntOrNull()?.let { solMin = it.coerceIn(0, 360) }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.labelMedium.copy(color = BioPalette.InkPrimary),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_sol_custom")
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    Triple(10, "10p", "Nhanh"),
                    Triple(25, "25p", "Chậm"),
                    Triple(45, "45p", "Khó")
                ).forEach { (value, title, sub) ->
                    val selected = solMin == value
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                solMin = value
                                customSolText = ""
                            }
                            .testTag("chip_sol_$value"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) BioPalette.IndigoSoft else BioPalette.SoftTrack,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) BioPalette.Indigo else BioPalette.Hairline
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) BioPalette.Indigo else BioPalette.InkPrimary
                            )
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) BioPalette.Indigo else BioPalette.InkSecondary
                            )
                        }
                    }
                }
            }
        }

        // 3. Morning Alertness 1..9 (Tỉnh táo lúc dậy)
        BioCard(contentPadding = 14.dp) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Tỉnh táo lúc dậy", style = MaterialTheme.typography.titleMedium, color = BioPalette.InkPrimary)
                BioStatusPill(text = kssLabel, backgroundColor = kssPillBg, contentColor = kssPillFg)
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                (1..9).forEach { level ->
                    val selected = kssMorning == level
                    val (bg, fg) = when {
                        selected -> BioPalette.Teal to BioPalette.OnAccent
                        level <= 3 -> BioPalette.TealTint to BioPalette.Teal
                        level <= 6 -> BioPalette.AmberSoft to BioPalette.Amber
                        else -> BioPalette.CoralSoft to BioPalette.Coral
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .clickable { kssMorning = level }
                            .testTag("chip_kss_$level"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$level",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = fg
                        )
                    }
                }
            }
        }

        // 4. Clean Toggles (Free Day + Continuous Wake > 20h)
        BioCard(contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = BioPalette.Teal,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Ngày nghỉ không báo thức",
                        style = MaterialTheme.typography.titleSmall,
                        color = BioPalette.InkPrimary
                    )
                }
                Switch(
                    checked = isFreeDay,
                    onCheckedChange = { isFreeDay = it },
                    colors = bioSwitchColors(BioPalette.Teal),
                    modifier = Modifier.testTag("switch_free_day")
                )
            }

            HorizontalDivider(color = BioPalette.SoftTrack, modifier = Modifier.padding(vertical = 8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = BioPalette.Coral,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Thức > 20h liên tục",
                        style = MaterialTheme.typography.titleSmall,
                        color = BioPalette.InkPrimary
                    )
                }
                Switch(
                    checked = isAllNighter,
                    onCheckedChange = { isAllNighter = it },
                    colors = bioSwitchColors(BioPalette.Coral),
                    modifier = Modifier.testTag("switch_all_nighter")
                )
            }
        }

        // 5. Primary CTA
        Button(
            onClick = {
                onSubmitCheckIn(
                    bedMin,
                    wakeMin,
                    solMin,
                    kssMorning,
                    isFreeDay,
                    if (isAllNighter) 21.0 else null,
                    activeDateIso
                )
            },
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = BioPalette.Teal,
                contentColor = BioPalette.OnAccent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("btn_save_checkin")
        ) {
            Text(
                text = if (isYesterday) "Lưu bổ sung hôm qua" else "Lưu Check-in",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(72.dp))
    }
}

@Composable
private fun SleepTimePanel(
    label: String,
    icon: ImageVector,
    minutes: Int,
    accentColor: Color,
    bgColor: Color,
    borderColor: Color,
    tagPrefix: String,
    onOpenPicker: () -> Unit,
    onChange: (Int) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = accentColor, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = accentColor
                    )
                }
                Text(
                    text = CircularTime.formatMinutesAsHm(minutes),
                    style = MaterialTheme.typography.headlineLarge,
                    color = accentColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenPicker)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("time_${tagPrefix}_value")
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple(-30, "-30p", "minus30"),
                    Triple(-5, "-5p", "minus5"),
                    Triple(5, "+5p", "plus5"),
                    Triple(30, "+30p", "plus30")
                ).forEach { (delta, text, suffix) ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .clickable { onChange(minutes + delta) }
                            .testTag("btn_${tagPrefix}_$suffix"),
                        shape = RoundedCornerShape(50),
                        color = BioPalette.BadgeSurface,
                        border = BorderStroke(1.dp, BioPalette.Hairline)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = text,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = BioPalette.InkPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
