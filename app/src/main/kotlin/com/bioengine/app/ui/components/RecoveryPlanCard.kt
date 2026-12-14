package com.bioengine.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bioengine.app.ui.theme.BioPalette
import com.bioengine.core.math.CircularTime
import com.bioengine.core.model.RecoveryNight
import kotlin.math.roundToInt

@Composable
fun RecoveryPlanCard(
    recoveryPlan: List<RecoveryNight>,
    currentDebtHours: Double,
    modifier: Modifier = Modifier
) {
    if (recoveryPlan.isEmpty()) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    val tonight = recoveryPlan.first()
    val advMin = (tonight.advanceBedHours * 60.0).roundToInt()

    BioCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ngủ bù tối nay",
                style = MaterialTheme.typography.titleMedium,
                color = BioPalette.InkPrimary
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = BioPalette.IndigoSoft
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (expanded) "Thu gọn" else "7 ngày",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = BioPalette.Indigo
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = BioPalette.Indigo,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Highlight Tonight Pill Strip
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = BioPalette.SoftTrack
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Bedtime, null, tint = BioPalette.Indigo, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = CircularTime.formatHoursAsHm(tonight.targetBedHour),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BioPalette.InkPrimary
                    )
                    if (advMin > 0) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "(-${advMin}p)",
                            style = MaterialTheme.typography.labelMedium,
                            color = BioPalette.Indigo
                        )
                    }
                }

                Icon(
                    Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = null,
                    tint = BioPalette.InkSecondary,
                    modifier = Modifier.size(16.dp)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.WbSunny, null, tint = BioPalette.AmberAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = CircularTime.formatHoursAsHm(tonight.targetWakeHour),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BioPalette.InkPrimary
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 7-night visual dot progress strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            recoveryPlan.forEachIndexed { idx, night ->
                val dotColor = when {
                    idx == 0 -> BioPalette.Indigo
                    night.projectedDebtHours <= 0.1 -> BioPalette.Teal
                    night.projectedDebtHours <= 1.5 -> BioPalette.AmberAccent
                    else -> BioPalette.Coral
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(if (idx == 0) 10.dp else 8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Đ${night.nightIndex}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal,
                        color = if (idx == 0) BioPalette.InkPrimary else BioPalette.InkSecondary
                    )
                }
            }
        }

        if (expanded) {
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = BioPalette.Hairline)
            Spacer(Modifier.height(8.dp))
            recoveryPlan.forEach { night ->
                val aMin = (night.advanceBedHours * 60.0).roundToInt()
                val wMin = (night.delayWakeHours * 60.0).roundToInt()
                val bedLabel = if (aMin > 0) {
                    "${CircularTime.formatHoursAsHm(night.targetBedHour)} (-${aMin}p)"
                } else {
                    CircularTime.formatHoursAsHm(night.targetBedHour)
                }
                val wakeLabel = if (wMin > 0) {
                    "${CircularTime.formatHoursAsHm(night.targetWakeHour)} (+${wMin}p)"
                } else {
                    CircularTime.formatHoursAsHm(night.targetWakeHour)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Đêm ${night.nightIndex}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = BioPalette.InkPrimary,
                        modifier = Modifier.weight(0.20f)
                    )
                    Text(
                        text = bedLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = BioPalette.Indigo,
                        modifier = Modifier.weight(0.34f)
                    )
                    Text(
                        text = wakeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = BioPalette.Amber,
                        modifier = Modifier.weight(0.32f)
                    )
                    Text(
                        text = "%.1fh".format(night.projectedDebtHours),
                        style = MaterialTheme.typography.bodySmall,
                        color = BioPalette.InkSecondary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.14f)
                    )
                }
            }
        }
    }
}
