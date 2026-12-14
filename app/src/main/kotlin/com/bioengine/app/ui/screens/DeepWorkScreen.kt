package com.bioengine.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bioengine.app.ui.BioEngineUiState
import com.bioengine.app.ui.components.BioCard
import com.bioengine.app.ui.components.BioSegmentedPill
import com.bioengine.app.ui.components.BioStatusPill
import com.bioengine.app.ui.theme.BioPalette
import com.bioengine.core.math.CircularTime
import com.bioengine.core.math.ScheduleAndExerciseEngine
import com.bioengine.core.model.DeepWorkType
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun DeepWorkScreen(
    state: BioEngineUiState,
    onStartTimer: (DeepWorkType, Int) -> Unit,
    onTickTimer: () -> Unit,
    onRecordDistraction: (Boolean, Double) -> Unit,
    onFinishTimer: (Double?) -> Unit,
    onCancelTimer: () -> Unit,
    onSaveManualSession: (Int, Double, DeepWorkType, Int, Int, Double) -> Unit
) {
    val active = state.activeDeepWork
    val suggestedLDw = (state.todayOutput?.lDwMin
        ?: ScheduleAndExerciseEngine.deepWorkBlockMinutes(state.userState.debtEff)).roundToInt()
    val suggestedBDw = (state.todayOutput?.bDwMin
        ?: ScheduleAndExerciseEngine.deepWorkBreakMinutes(state.userState.debtEff)).roundToInt()

    var selectedTypeIdx by rememberSaveable { mutableStateOf(0) }
    val effectiveTypeIdx = if (active.isRunning) {
        if (active.dwType == DeepWorkType.ANALYTICAL) 0 else 1
    } else {
        selectedTypeIdx
    }
    val selectedType = if (effectiveTypeIdx == 0) DeepWorkType.ANALYTICAL else DeepWorkType.CREATIVE
    var manualDurText by rememberSaveable { mutableStateOf(suggestedLDw.toString()) }
    var manualUnlockText by rememberSaveable { mutableStateOf("0") }
    var manualSwitchText by rememberSaveable { mutableStateOf("0") }

    LaunchedEffect(active.isRunning, active.startEpochMs) {
        if (active.isRunning) {
            onTickTimer()
        }
        while (active.isRunning) {
            delay(1000L)
            onTickTimer()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BioPalette.Canvas)
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("deep_work_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Tập trung", style = MaterialTheme.typography.headlineSmall, color = BioPalette.InkPrimary)
            BioStatusPill(
                text = "Khối ${suggestedLDw}p · Nghỉ ${suggestedBDw}p",
                backgroundColor = BioPalette.TealSoft,
                contentColor = BioPalette.Teal
            )
        }

        // Mode Switcher
        BioSegmentedPill(
            options = listOf(
                "Phân tích" to "chip_dw_analytical",
                "Sáng tạo" to "chip_dw_creative"
            ),
            selectedIndex = effectiveTypeIdx,
            onSelect = { if (!active.isRunning) selectedTypeIdx = it },
            modifier = Modifier.fillMaxWidth()
        )

        // Hero Circular Timer Card
        BioCard(contentPadding = 20.dp) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val totalSec = (if (active.isRunning) active.targetMinutes else suggestedLDw) * 60L
                val progress = if (active.isRunning && totalSec > 0) {
                    (active.elapsedSeconds.toFloat() / totalSec.toFloat()).coerceIn(0.05f, 1f)
                } else {
                    1f
                }

                Box(
                    modifier = Modifier.size(204.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val ringColors = BioPalette.current
                    Canvas(modifier = Modifier.size(196.dp)) {
                        drawArc(
                            color = ringColors.tealSoft,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = ringColors.teal,
                            startAngle = -90f,
                            sweepAngle = progress * 360f,
                            useCenter = false,
                            style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val mins = active.elapsedSeconds / 60
                        val secs = active.elapsedSeconds % 60
                        Text(
                            text = if (active.isRunning) "%02d:%02d".format(mins, secs) else "%02d:00".format(suggestedLDw),
                            style = MaterialTheme.typography.displaySmall,
                            color = BioPalette.InkPrimary,
                            modifier = Modifier.testTag("dw_timer_display")
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (active.isRunning) "Đang tập trung" else "Sẵn sàng",
                            style = MaterialTheme.typography.bodySmall,
                            color = BioPalette.InkSecondary
                        )
                        if (active.isRunning) {
                            Spacer(Modifier.height(6.dp))
                            BioStatusPill(
                                text = "Tạm tắt nhắc nhở",
                                backgroundColor = BioPalette.SoftTrack,
                                contentColor = BioPalette.InkSecondary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                if (active.isRunning) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onRecordDistraction(true, 2.0) }
                                .testTag("btn_dw_add_unlock"),
                            shape = RoundedCornerShape(14.dp),
                            color = BioPalette.AmberSoft,
                            border = BorderStroke(1.dp, BioPalette.AmberBorder)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+1 Mở khóa (${active.unlockCnt})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = BioPalette.Amber
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onRecordDistraction(false, 2.0) }
                                .testTag("btn_dw_add_switch"),
                            shape = RoundedCornerShape(14.dp),
                            color = BioPalette.CoralSoft,
                            border = BorderStroke(1.dp, BioPalette.CoralBorder)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+1 Chuyển app (${active.switchCnt})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = BioPalette.Coral
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = onCancelTimer,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, BioPalette.Hairline),
                            modifier = Modifier
                                .weight(0.42f)
                                .height(48.dp)
                                .testTag("btn_dw_cancel")
                        ) {
                            Text("Hủy", color = BioPalette.InkSecondary, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { onFinishTimer(null) },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BioPalette.Teal,
                                contentColor = BioPalette.OnAccent
                            ),
                            modifier = Modifier
                                .weight(0.58f)
                                .height(48.dp)
                                .testTag("btn_dw_finish")
                        ) {
                            Text("Hoàn tất phiên", fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Button(
                        onClick = { onStartTimer(selectedType, suggestedLDw) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BioPalette.Teal,
                            contentColor = BioPalette.OnAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("btn_dw_start")
                    ) {
                        Text("Bắt đầu ${suggestedLDw} phút", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Compact Manual Quick Log Card (no edge overflow)
        BioCard(contentPadding = 14.dp) {
            Text("Ghi nhanh phiên đã xong", style = MaterialTheme.typography.titleSmall, color = BioPalette.InkPrimary)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactNumberPill(
                    value = manualDurText,
                    suffix = "phút",
                    onChange = { manualDurText = it.filter(Char::isDigit).take(3) },
                    tag = "input_dw_manual_dur",
                    modifier = Modifier.weight(1f)
                )
                CompactNumberPill(
                    value = manualUnlockText,
                    suffix = "mở",
                    onChange = { manualUnlockText = it.filter(Char::isDigit).take(2) },
                    tag = "input_dw_unlock",
                    modifier = Modifier.weight(1f)
                )
                CompactNumberPill(
                    value = manualSwitchText,
                    suffix = "app",
                    onChange = { manualSwitchText = it.filter(Char::isDigit).take(2) },
                    tag = "input_dw_switch",
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val dur = manualDurText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: suggestedLDw.toDouble()
                        val unlocks = manualUnlockText.toIntOrNull() ?: 0
                        val switches = manualSwitchText.toIntOrNull() ?: 0
                        onSaveManualSession(9 * 60 + 30, dur, selectedType, unlocks, switches, 0.0)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BioPalette.TealSoft,
                        contentColor = BioPalette.Teal
                    ),
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("btn_dw_save_manual")
                ) {
                    Text("Lưu", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Today's Sessions
        Text(
            text = "Hôm nay · ${state.todayDeepWorkSessions.size} phiên",
            style = MaterialTheme.typography.titleMedium,
            color = BioPalette.InkPrimary
        )

        if (state.todayDeepWorkSessions.isEmpty()) {
            BioCard(contentPadding = 14.dp) {
                Text(
                    "Chưa có phiên nào hôm nay.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BioPalette.InkSecondary
                )
            }
        } else {
            state.todayDeepWorkSessions.forEach { s ->
                val isAnalytical = s.dwType == DeepWorkType.ANALYTICAL
                BioCard(
                    modifier = Modifier.testTag("dw_session_item"),
                    contentPadding = 14.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (isAnalytical) BioPalette.Teal else BioPalette.AmberAccent)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${if (isAnalytical) "Phân tích" else "Sáng tạo"} · ${s.durationMin.roundToInt()}p",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BioPalette.InkPrimary
                                )
                                Text(
                                    text = "${CircularTime.formatMinutesAsHm(s.startTimeMin)}–${CircularTime.formatMinutesAsHm(s.endTimeMin)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BioPalette.InkSecondary
                                )
                            }
                        }
                        BioStatusPill(
                            text = "Hiệu quả ${s.effectiveDwMin.roundToInt()}p",
                            backgroundColor = if (isAnalytical) BioPalette.TealSoft else BioPalette.AmberSoft,
                            contentColor = if (isAnalytical) BioPalette.Teal else BioPalette.Amber
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(72.dp))
    }
}

@Composable
private fun CompactNumberPill(
    value: String,
    suffix: String,
    onChange: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(42.dp),
        shape = RoundedCornerShape(14.dp),
        color = BioPalette.SoftTrack,
        border = BorderStroke(1.dp, BioPalette.Hairline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.titleSmall.copy(color = BioPalette.InkPrimary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag(tag)
            )
            Text(suffix, style = MaterialTheme.typography.labelSmall, color = BioPalette.InkSecondary)
        }
    }
}
