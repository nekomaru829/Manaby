package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.DailyGoalInputControl
import com.example.ui.components.SubjectManagerSection
import com.example.util.AppAccentColor
import com.example.util.AppThemeMode
import com.example.util.ManabyNotificationHelper
import com.example.util.PrepReminderScheduler
import com.example.viewmodel.SimpleManabyViewModel
import com.example.widget.StudyStatsWidgetProvider
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SettingsSheet(
    viewModel: SimpleManabyViewModel,
    themeMode: AppThemeMode,
    accentColor: AppAccentColor,
    focusSubjects: Boolean = false,
    onChangeThemeMode: (AppThemeMode) -> Unit,
    onChangeAccentColor: (AppAccentColor) -> Unit,
    onOpenTransferCode: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val todayKey by viewModel.todayKey.collectAsStateWithLifecycle()
    val isGoalSetToday = state.goalSetDateKey == todayKey

    var name by remember(state.displayName) { mutableStateOf(state.displayName) }
    var goal by remember(state.dailyGoalMinutes) {
        mutableIntStateOf(state.dailyGoalMinutes.coerceIn(1, 600))
    }
    var showTimePicker by remember { mutableStateOf(false) }

    val subjectRequester = remember { BringIntoViewRequester() }
    LaunchedEffect(focusSubjects) {
        if (focusSubjects) {
            delay(200)
            subjectRequester.bringIntoView()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.updatePrepReminder(true, state.prepReminderHour, state.prepReminderMinute)
            PrepReminderScheduler.scheduleOrCancel(
                context = context,
                enabled = true,
                hour = state.prepReminderHour,
                minute = state.prepReminderMinute
            )
            viewModel.showToast(
                "毎日 %02d:%02d に通知します".format(state.prepReminderHour, state.prepReminderMinute)
            )
        } else {
            viewModel.updatePrepReminder(false, state.prepReminderHour, state.prepReminderMinute)
            viewModel.showToast("通知を受け取るには権限を許可してください")
        }
    }

    val formattedTime = remember(state.prepReminderHour, state.prepReminderMinute) {
        "%02d:%02d".format(state.prepReminderHour, state.prepReminderMinute)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "設定",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("ニックネーム（みんなで表示）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { viewModel.updateDisplayName(name) },
                    enabled = name.isNotBlank()
                ) {
                    Text("保存", fontWeight = FontWeight.Bold)
                }
            }

            if (isGoalSetToday) {
                DailyGoalInputControl(
                    minutes = goal,
                    onMinutesChange = { goal = it },
                    onSliderFinished = { viewModel.updateDailyGoal(goal) },
                    label = "1日の目標"
                )
            } else {
                Text(
                    text = "今日の目標は最初の画面（タイマー）で設定できます（毎日0時に表示されます）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Theme Mode & Accent Color Palette
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "テーマ",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val active = mode == themeMode
                        Surface(
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onChangeThemeMode(mode) }
                                .testTag("theme_${mode.wireValue.lowercase()}")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "配色カラー",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AppAccentColor.entries) { colorOption ->
                        val active = colorOption == accentColor
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onChangeAccentColor(colorOption) }
                                .testTag("accent_${colorOption.wireValue.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colorOption.lightPrimary)
                                    .then(
                                        if (active) Modifier.border(
                                            width = 2.5.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape
                                        ) else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (active) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "${colorOption.label}選択中",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Tomorrow Prep Reminder
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "明日の準備リマインダー",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "「明日の準備はできた？」と毎日通知します",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.prepReminderEnabled,
                        onCheckedChange = { wantEnable ->
                            if (wantEnable) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !ManabyNotificationHelper.hasNotificationPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.updatePrepReminder(true, state.prepReminderHour, state.prepReminderMinute)
                                    PrepReminderScheduler.scheduleOrCancel(
                                        context = context,
                                        enabled = true,
                                        hour = state.prepReminderHour,
                                        minute = state.prepReminderMinute
                                    )
                                    viewModel.showToast("毎日 $formattedTime に通知します")
                                }
                            } else {
                                viewModel.updatePrepReminder(false, state.prepReminderHour, state.prepReminderMinute)
                                PrepReminderScheduler.scheduleOrCancel(
                                    context = context,
                                    enabled = false,
                                    hour = state.prepReminderHour,
                                    minute = state.prepReminderMinute
                                )
                            }
                        },
                        modifier = Modifier.testTag("prep_reminder_switch")
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showTimePicker = true }
                        .testTag("prep_reminder_time_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "通知時刻",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Customizable Subjects & Color Coding
            SubjectManagerSection(
                subjects = state.subjects,
                onAddSubject = { sName, colorHex -> viewModel.addSubject(sName, colorHex) },
                onUpdateSubject = { id, sName, colorHex -> viewModel.updateSubject(id, sName, colorHex) },
                onDeleteSubject = { id -> viewModel.deleteSubject(id) },
                modifier = Modifier.bringIntoViewRequester(subjectRequester)
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Transfer Code entry (replaces Google Login)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        onDismiss()
                        onOpenTransferCode()
                    }
                    .testTag("open_transfer_code_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SyncAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "引き継ぎコード（発行・入力）",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "別端末へデータを移す・復元する",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            TextButton(
                onClick = {
                    val requested = StudyStatsWidgetProvider.requestPinWidget(context)
                    if (!requested) {
                        viewModel.showToast("ホーム画面長押し → ウィジェットから追加できます")
                    }
                },
                modifier = Modifier.align(Alignment.Start)
            ) {
                Text("ホーム画面にウィジェットを追加")
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = state.prepReminderHour,
            initialMinute = state.prepReminderMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("通知時刻を選択") },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updatePrepReminder(
                            enabled = state.prepReminderEnabled,
                            hour = pickerState.hour,
                            minute = pickerState.minute
                        )
                        PrepReminderScheduler.scheduleOrCancel(
                            context = context,
                            enabled = state.prepReminderEnabled,
                            hour = pickerState.hour,
                            minute = pickerState.minute
                        )
                        viewModel.showToast(
                            "通知時刻を %02d:%02d に設定しました".format(pickerState.hour, pickerState.minute)
                        )
                        showTimePicker = false
                    },
                    modifier = Modifier.testTag("confirm_reminder_time_button")
                ) {
                    Text("決定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("キャンセル")
                }
            }
        )
    }
}
