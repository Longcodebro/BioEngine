package com.bioengine.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bioengine.app.ui.theme.BioPalette
import java.time.LocalDate

@Composable
fun BioCard(
    modifier: Modifier = Modifier,
    containerColor: Color = BioPalette.Card,
    borderColor: Color = BioPalette.Hairline,
    cornerRadius: Dp = 22.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun BioStatusPill(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    dotColor: Color? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = backgroundColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
    }
}

@Composable
fun BioIconBadge(
    icon: ImageVector,
    tint: Color,
    backgroundColor: Color,
    size: Dp = 38.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

@Composable
fun BioBrandTopBar(
    subtitle: String? = null,
    badgeText: String? = null,
    badgeBg: Color = BioPalette.AmberSoft,
    badgeFg: Color = BioPalette.Amber,
    badgeDot: Color? = BioPalette.AmberAccent,
    badgeTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Spa,
                contentDescription = null,
                tint = BioPalette.Teal,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = "BioEngine",
                    style = MaterialTheme.typography.titleLarge,
                    color = BioPalette.InkPrimary
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = BioPalette.InkSecondary
                    )
                }
            }
        }
        if (badgeText != null) {
            BioStatusPill(
                text = badgeText,
                backgroundColor = badgeBg,
                contentColor = badgeFg,
                dotColor = badgeDot,
                modifier = if (badgeTag != null) Modifier.testTag(badgeTag) else Modifier
            )
        }
    }
}

@Composable
fun BioSegmentedPill(
    options: List<Pair<String, String>>, // label to testTag
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = BioPalette.SoftTrack,
        border = BorderStroke(1.dp, BioPalette.Hairline)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEachIndexed { idx, (label, tag) ->
                val selected = idx == selectedIndex
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .clickable { onSelect(idx) }
                        .testTag(tag),
                    shape = RoundedCornerShape(50),
                    color = if (selected) BioPalette.Card else Color.Transparent,
                    shadowElevation = if (selected) 1.dp else 0.dp
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) BioPalette.InkPrimary else BioPalette.InkSecondary
                        )
                    }
                }
            }
        }
    }
}

fun formatVietnameseShortDate(dateIso: String): String {
    return runCatching {
        val d = LocalDate.parse(dateIso)
        val dow = when (d.dayOfWeek.value) {
            1 -> "Thứ 2"
            2 -> "Thứ 3"
            3 -> "Thứ 4"
            4 -> "Thứ 5"
            5 -> "Thứ 6"
            6 -> "Thứ 7"
            else -> "CN"
        }
        "$dow, ${d.dayOfMonth} Th${d.monthValue}"
    }.getOrDefault(dateIso)
}

fun formatDayMonth(dateIso: String): String {
    return runCatching {
        val d = LocalDate.parse(dateIso)
        "%02d/%02d".format(d.dayOfMonth, d.monthValue)
    }.getOrDefault(dateIso.takeLast(5))
}

@Composable
fun bioSwitchColors(
    checkedTrackColor: Color = BioPalette.Teal
): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = BioPalette.OnAccent,
    checkedTrackColor = checkedTrackColor,
    uncheckedThumbColor = BioPalette.InkSecondary,
    uncheckedTrackColor = BioPalette.SoftTrack,
    uncheckedBorderColor = BioPalette.InkSecondary.copy(alpha = 0.55f)
)
