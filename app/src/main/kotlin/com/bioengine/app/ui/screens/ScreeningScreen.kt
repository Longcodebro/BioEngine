package com.bioengine.app.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bioengine.app.ui.components.BioCard
import com.bioengine.app.ui.components.BioSegmentedPill
import com.bioengine.app.ui.components.BioStatusPill
import com.bioengine.app.ui.theme.BioPalette
import com.bioengine.core.engine.ScreeningAssessments

@Composable
fun ScreeningScreen(
    onBack: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val isiAnswers = remember { mutableStateListOf(0, 0, 0, 0, 0, 0, 0) }
    val essAnswers = remember { mutableStateListOf(0, 0, 0, 0, 0, 0, 0, 0) }
    val stopBangAnswers = remember { mutableStateListOf(false, false, false, false, false, false, false, false) }

    val result = when (selectedTab) {
        0 -> ScreeningAssessments.scoreIsi(isiAnswers.toList())
        1 -> ScreeningAssessments.scoreEss(essAnswers.toList())
        else -> ScreeningAssessments.scoreStopBang(stopBangAnswers.toList())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BioPalette.Canvas)
            .testTag("screening_screen")
    ) {
        // Minimal Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Quay lại", tint = BioPalette.InkPrimary)
            }
            Text("Tự kiểm tra", style = MaterialTheme.typography.titleLarge, color = BioPalette.InkPrimary)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BioSegmentedPill(
                options = listOf(
                    "ISI" to "tab_isi",
                    "ESS" to "tab_ess",
                    "STOP-Bang" to "tab_stopbang"
                ),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                modifier = Modifier.fillMaxWidth()
            )

            // Compact Calm Non-Diagnostic Notice
            BioCard(
                modifier = Modifier.testTag("screening_disclaimer"),
                containerColor = BioPalette.IndigoSoft,
                borderColor = BioPalette.IndigoBorder,
                cornerRadius = 16.dp,
                contentPadding = 12.dp
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, null, tint = BioPalette.Indigo, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Chỉ mang tính tham khảo tự theo dõi, không phải chẩn đoán y khoa.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BioPalette.Indigo
                    )
                }
            }

            // Live Score Summary Card
            BioCard(
                modifier = Modifier.testTag("screening_result_card"),
                containerColor = BioPalette.TealTint,
                borderColor = BioPalette.TealSoft,
                contentPadding = 16.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${result.totalScore} / ${result.maxScore}",
                        style = MaterialTheme.typography.headlineLarge,
                        color = BioPalette.Teal,
                        modifier = Modifier.testTag("screening_score_text")
                    )
                    Spacer(Modifier.width(12.dp))
                    androidx.compose.material3.Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BioPalette.BadgeSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Text(
                            text = result.referenceBand.substringBefore(" —"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = BioPalette.Teal,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                val frac = (result.totalScore.toFloat() / result.maxScore.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (0..3).forEach { seg ->
                        val active = frac > (seg * 0.25f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) BioPalette.Teal else BioPalette.BadgeSurface)
                        )
                    }
                }
            }

            if (selectedTab == 0 || selectedTab == 1) {
                Text(
                    text = if (selectedTab == 0) {
                        "Thang điểm: 0 = Không  ·  2 = Vừa  ·  4 = Rất nặng"
                    } else {
                        "Khả năng ngủ gật: 0 = Không  ·  2 = Trung bình  ·  3 = Rất cao"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = BioPalette.InkSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            when (selectedTab) {
                0 -> ScreeningAssessments.isiQuestions.forEach { q ->
                    BioCard(contentPadding = 14.dp) {
                        Text("${q.index + 1}. ${q.prompt}", style = MaterialTheme.typography.titleSmall, color = BioPalette.InkPrimary)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            (0..4).forEach { opt ->
                                val selected = isiAnswers[q.index] == opt
                                val selectedColor = if (opt >= 3) BioPalette.Amber else BioPalette.Teal
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) selectedColor else BioPalette.SoftTrack)
                                        .clickable { isiAnswers[q.index] = opt }
                                        .testTag("isi_q${q.index}_opt$opt"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "$opt",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) BioPalette.OnAccent else BioPalette.InkPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> ScreeningAssessments.essQuestions.forEach { q ->
                    BioCard(contentPadding = 14.dp) {
                        Text("${q.index + 1}. ${q.prompt}", style = MaterialTheme.typography.titleSmall, color = BioPalette.InkPrimary)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            (0..3).forEach { opt ->
                                val selected = essAnswers[q.index] == opt
                                val selectedColor = if (opt >= 2) BioPalette.Amber else BioPalette.Teal
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) selectedColor else BioPalette.SoftTrack)
                                        .clickable { essAnswers[q.index] = opt },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "$opt",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) BioPalette.OnAccent else BioPalette.InkPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                else -> ScreeningAssessments.stopBangQuestions.forEach { q ->
                    BioCard(contentPadding = 14.dp) {
                        Text("${q.index + 1}. ${q.prompt}", style = MaterialTheme.typography.titleSmall, color = BioPalette.InkPrimary)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(false to "Không", true to "Có").forEach { (ans, label) ->
                                val selected = stopBangAnswers[q.index] == ans
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            when {
                                                selected && ans -> BioPalette.Amber
                                                selected -> BioPalette.Teal
                                                else -> BioPalette.SoftTrack
                                            }
                                        )
                                        .clickable { stopBangAnswers[q.index] = ans },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) BioPalette.OnAccent else BioPalette.InkPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onBack,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BioPalette.Teal,
                    contentColor = BioPalette.OnAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Hoàn tất", fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
