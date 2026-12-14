package com.bioengine.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bioengine.app.ui.theme.BioPalette
import com.bioengine.core.model.SafetyFlag

@Composable
fun SafetyBannerCard(
    flags: Set<SafetyFlag>,
    onOpenScreening: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (flags.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (SafetyFlag.BIFURCATION in flags) {
            BioCard(
                modifier = Modifier.testTag("banner_bifurcation"),
                containerColor = BioPalette.CoralSoft,
                borderColor = BioPalette.CoralBorder,
                contentPadding = 14.dp
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BioIconBadge(Icons.Outlined.WarningAmber, BioPalette.Coral, BioPalette.BadgeSurface, 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Thiếu ngủ sâu",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BioPalette.Coral
                        )
                        Text(
                            text = "Ưu tiên nghỉ ngơi, hạn chế lái xe hoặc quyết định quan trọng.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BioPalette.InkPrimary
                        )
                    }
                }
            }
        }

        if (SafetyFlag.DATA_DETOX in flags) {
            BioCard(
                modifier = Modifier.testTag("banner_data_detox"),
                containerColor = BioPalette.IndigoSoft,
                borderColor = BioPalette.IndigoBorder,
                contentPadding = 14.dp
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BioIconBadge(Icons.Outlined.SelfImprovement, BioPalette.Indigo, BioPalette.BadgeSurface, 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Thư giãn dữ liệu",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BioPalette.Indigo
                        )
                        Text(
                            text = "Tạm ẩn điểm số để giảm áp lực theo dõi giấc ngủ.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BioPalette.InkPrimary
                        )
                    }
                }
            }
        }

        if (SafetyFlag.CLINICAL_HINT in flags) {
            BioCard(
                modifier = Modifier.testTag("banner_clinical_hint"),
                containerColor = BioPalette.AmberSoft,
                borderColor = BioPalette.AmberBorder,
                contentPadding = 14.dp
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BioIconBadge(Icons.Outlined.HealthAndSafety, BioPalette.Amber, BioPalette.BadgeSurface, 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gợi ý tự kiểm tra",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BioPalette.Amber
                        )
                        Text(
                            text = "Tham khảo nhanh ISI · ESS · STOP-Bang (không phải chẩn đoán).",
                            style = MaterialTheme.typography.bodySmall,
                            color = BioPalette.InkPrimary
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onOpenScreening,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BioPalette.Amber,
                        contentColor = BioPalette.OnAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_open_screening_banner")
                ) {
                    Text("Mở bảng tự kiểm tra")
                }
            }
        }
    }
}
