package com.bioengine.app.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bioengine.app.ui.BioEngineUiState
import com.bioengine.app.ui.components.BioBrandTopBar
import com.bioengine.app.ui.components.BioCard
import com.bioengine.app.ui.components.BioIconBadge
import com.bioengine.app.ui.components.BioSegmentedPill
import com.bioengine.app.ui.components.BioStatusPill
import com.bioengine.app.ui.components.bioSwitchColors
import com.bioengine.app.ui.components.formatDayMonth
import com.bioengine.app.ui.theme.BioPalette
import com.bioengine.core.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    state: BioEngineUiState,
    onUpdateSettings: (Boolean, Boolean) -> Unit,
    onUpdateThemeMode: (ThemeMode) -> Unit,
    onRunWeeklyRecalibration: () -> Unit,
    onEvaluateJitai: (Int, Int) -> Unit,
    onExportBackup: (((String) -> Unit)?) -> Unit,
    onImportBackup: (String) -> Unit,
    onResetAllData: () -> Unit,
    onOpenScreening: () -> Unit,
    onRefreshPermissions: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var backupText by rememberSaveable { mutableStateOf("") }
    var showBackupField by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }

    val isLearning = state.todayOutput?.isLearningCircadian ?: (state.recentLogs.size < 14)

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onRefreshPermissions()
    }

    val openJsonFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val content = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                if (!content.isNullOrBlank()) {
                    onImportBackup(content)
                }
            }
        }
    }

    val saveJsonFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            onExportBackup { data ->
                scope.launch(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(data) }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = BioPalette.Card,
            title = {
                Text(
                    text = "Xóa toàn bộ dữ liệu?",
                    style = MaterialTheme.typography.titleLarge,
                    color = BioPalette.InkPrimary
                )
            },
            text = {
                Text(
                    text = "Toàn bộ nhật ký giấc ngủ, vận động, caffeine, Deep Work và nhịp sinh học trên máy sẽ được đặt lại về Ngày 0.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BioPalette.InkSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        backupText = ""
                        onResetAllData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BioPalette.Coral,
                        contentColor = BioPalette.OnAccent
                    ),
                    modifier = Modifier.testTag("btn_confirm_reset_data")
                ) {
                    Text("Xóa hết", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Hủy", color = BioPalette.InkSecondary)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BioPalette.Canvas)
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
            Text("Cài đặt", style = MaterialTheme.typography.headlineSmall, color = BioPalette.InkPrimary)
            BioStatusPill(
                text = "Offline · 100% cục bộ",
                backgroundColor = BioPalette.TealSoft,
                contentColor = BioPalette.Teal,
                dotColor = BioPalette.Teal
            )
        }

        // Group 0: Giao diện (Warm Night Dark Mode)
        SectionCaption("Giao diện")
        BioCard(contentPadding = 12.dp) {
            val themeIdx = when (state.settings.themeMode) {
                ThemeMode.SYSTEM -> 0
                ThemeMode.LIGHT -> 1
                ThemeMode.DARK -> 2
            }
            BioSegmentedPill(
                options = listOf(
                    "Hệ thống" to "theme_system",
                    "Sáng" to "theme_light",
                    "Tối" to "theme_dark"
                ),
                selectedIndex = themeIdx,
                onSelect = { idx ->
                    val mode = when (idx) {
                        0 -> ThemeMode.SYSTEM
                        1 -> ThemeMode.LIGHT
                        else -> ThemeMode.DARK
                    }
                    onUpdateThemeMode(mode)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Group 1: Quyền thiết bị
        SectionCaption("Quyền thiết bị")
        BioCard(contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    BioIconBadge(Icons.Outlined.BarChart, BioPalette.Indigo, BioPalette.IndigoSoft, 38.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Thống kê sử dụng", style = MaterialTheme.typography.titleSmall, color = BioPalette.InkPrimary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (state.hasUsageStatsPermission) BioPalette.Teal else BioPalette.AmberAccent)
                            )
                            Text(
                                text = if (state.hasUsageStatsPermission) "Đã bật" else "Chế độ nhập tay dự phòng",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.hasUsageStatsPermission) BioPalette.Teal else BioPalette.Amber,
                                modifier = Modifier.testTag("status_usage_stats")
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, BioPalette.Hairline)
                ) { Text("Mở", color = BioPalette.InkPrimary) }
            }

            HorizontalDivider(color = BioPalette.SoftTrack, modifier = Modifier.padding(vertical = 10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    BioIconBadge(Icons.Outlined.Notifications, BioPalette.Teal, BioPalette.TealSoft, 38.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Thông báo cục bộ", style = MaterialTheme.typography.titleSmall, color = BioPalette.InkPrimary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (state.hasNotificationPermission) BioPalette.Teal else BioPalette.InkSecondary)
                            )
                            Text(
                                text = if (state.hasNotificationPermission) "Đã bật" else "Trong ứng dụng",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.hasNotificationPermission) BioPalette.Teal else BioPalette.InkSecondary,
                                modifier = Modifier.testTag("status_notif_perm")
                            )
                        }
                    }
                }
                if (!state.hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    OutlinedButton(
                        onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, BioPalette.Hairline)
                    ) { Text("Cấp", color = BioPalette.InkPrimary) }
                } else {
                    Icon(Icons.Outlined.ChevronRight, null, tint = BioPalette.InkSecondary)
                }
            }
        }

        // Group 2: Nhắc nhở thông minh
        SectionCaption("Nhắc nhở thông minh")
        BioCard(contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    BioIconBadge(Icons.Outlined.Schedule, BioPalette.Amber, BioPalette.AmberSoft, 38.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("3 mốc cố định", style = MaterialTheme.typography.titleSmall, color = BioPalette.InkPrimary)
                        Text("Sáng · Chiều · Tối", style = MaterialTheme.typography.bodySmall, color = BioPalette.InkSecondary)
                    }
                }
                Switch(
                    checked = state.settings.fixedNotificationsEnabled,
                    onCheckedChange = { onUpdateSettings(it, state.settings.jitaiNotificationsEnabled) },
                    colors = bioSwitchColors(BioPalette.Teal)
                )
            }

            HorizontalDivider(color = BioPalette.SoftTrack, modifier = Modifier.padding(vertical = 10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    BioIconBadge(Icons.Outlined.AutoAwesome, BioPalette.Coral, BioPalette.CoralSoft, 38.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Nhắc nhở JITAI", style = MaterialTheme.typography.titleSmall, color = BioPalette.InkPrimary)
                        Text(
                            "Tối đa 2 lần/ngày · X %.1f".format(state.userState.notifFatigueX),
                            style = MaterialTheme.typography.bodySmall,
                            color = BioPalette.InkSecondary
                        )
                    }
                }
                Switch(
                    checked = state.settings.jitaiNotificationsEnabled,
                    onCheckedChange = { onUpdateSettings(state.settings.fixedNotificationsEnabled, it) },
                    colors = bioSwitchColors(BioPalette.Teal)
                )
            }
        }

        // Group 3: Hiệu chuẩn & Tự kiểm tra
        SectionCaption("Hiệu chuẩn & Tự kiểm tra")
        BioCard(contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    BioIconBadge(Icons.Outlined.Tune, BioPalette.Indigo, BioPalette.IndigoSoft, 38.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Hiệu chuẩn tuần", style = MaterialTheme.typography.titleSmall, color = BioPalette.InkPrimary)
                        Text(
                            state.userState.lastWeeklyRecalDate?.let { "Lần cuối: ${formatDayMonth(it)}" } ?: "Chủ nhật",
                            style = MaterialTheme.typography.bodySmall,
                            color = BioPalette.InkSecondary
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onRunWeeklyRecalibration() }
                        .testTag("btn_weekly_recal"),
                    shape = RoundedCornerShape(50),
                    color = BioPalette.TealSoft
                ) {
                    Text(
                        text = "Chạy",
                        style = MaterialTheme.typography.labelLarge,
                        color = BioPalette.Teal,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            HorizontalDivider(color = BioPalette.SoftTrack, modifier = Modifier.padding(vertical = 10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenScreening() }
                    .testTag("btn_open_screening_settings"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    BioIconBadge(Icons.AutoMirrored.Outlined.FactCheck, BioPalette.Sage, BioPalette.SageSoft, 38.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Bảng tự kiểm tra", style = MaterialTheme.typography.titleSmall, color = BioPalette.InkPrimary)
                        Text("ISI · ESS · STOP-Bang", style = MaterialTheme.typography.bodySmall, color = BioPalette.InkSecondary)
                    }
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = BioPalette.InkSecondary)
            }
        }

        // Group 4: Sao lưu cục bộ (JSON) & Đặt lại
        SectionCaption("Dữ liệu cục bộ (JSON)")
        BioCard(contentPadding = 14.dp) {
            Button(
                onClick = { openJsonFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BioPalette.Teal,
                    contentColor = BioPalette.OnAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("btn_pick_json_file")
            ) {
                Icon(Icons.Outlined.FolderOpen, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Chọn file JSON để nạp dữ liệu", fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onExportBackup { exported ->
                            backupText = exported
                            showBackupField = true
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BioPalette.Hairline),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("btn_export_json")
                ) {
                    Icon(Icons.Outlined.Download, null, modifier = Modifier.size(17.dp), tint = BioPalette.Teal)
                    Spacer(Modifier.width(6.dp))
                    Text("Xuất JSON", color = BioPalette.InkPrimary, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = {
                        if (backupText.isNotBlank()) {
                            onImportBackup(backupText)
                        } else {
                            showBackupField = true
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BioPalette.Hairline),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("btn_import_json")
                ) {
                    Icon(Icons.Outlined.Upload, null, modifier = Modifier.size(17.dp), tint = BioPalette.InkPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text("Dán JSON", color = BioPalette.InkPrimary, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedButton(
                onClick = { saveJsonFileLauncher.launch("bioengine_backup.json") },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BioPalette.Hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
            ) {
                Icon(Icons.Outlined.Download, null, modifier = Modifier.size(17.dp), tint = BioPalette.InkSecondary)
                Spacer(Modifier.width(6.dp))
                Text("Lưu file sao lưu vào máy", color = BioPalette.InkSecondary)
            }

            if (showBackupField || backupText.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = backupText,
                    onValueChange = { backupText = it },
                    placeholder = { Text("Dán JSON sao lưu tại đây") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_backup_json")
                )
            }

            HorizontalDivider(color = BioPalette.SoftTrack, modifier = Modifier.padding(vertical = 12.dp))

            OutlinedButton(
                onClick = { showResetDialog = true },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BioPalette.CoralBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = BioPalette.CoralSoft,
                    contentColor = BioPalette.Coral
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("btn_reset_all_data")
            ) {
                Icon(Icons.Outlined.DeleteOutline, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Xóa toàn bộ dữ liệu (về Ngày 0)", fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(72.dp))
    }
}

@Composable
private fun SectionCaption(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = BioPalette.InkSecondary,
        modifier = Modifier.padding(start = 4.dp)
    )
}
