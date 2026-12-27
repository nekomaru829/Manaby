package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DiaryMood
import com.example.data.StudySubjects
import com.example.data.UiState
import com.example.firebase.signOutFromManaby
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InlineErrorBanner
import com.example.util.AppThemeMode
import com.example.util.DateKeyUtil
import com.example.util.ManabyNotificationHelper
import com.example.viewmodel.ManabyViewModel
import com.example.widget.StudyStatsWidgetProvider

@Composable
fun PackScreen(
    viewModel: ManabyViewModel,
    themeMode: AppThemeMode,
    onChangeThemeMode: (AppThemeMode) -> Unit,
    onOpenProfile: (openFriends: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val profileUi by viewModel.profileState.collectAsStateWithLifecycle()
    val checklistUi by viewModel.checklistState.collectAsStateWithLifecycle()
    val diariesUi by viewModel.diariesState.collectAsStateWithLifecycle()

    val profile = (profileUi as? UiState.Success)?.data
    val items = (checklistUi as? UiState.Success)?.data.orEmpty()
    val diaries = (diariesUi as? UiState.Success)?.data.orEmpty()

    var newItemTitle by remember { mutableStateOf("") }
    var newItemCategory by remember { mutableStateOf(StudySubjects.checklistCategories.first()) }

    val todayKey = DateKeyUtil.todayKey()
    val todayDiary = remember(diaries, todayKey) { diaries.firstOrNull { it.dateKey == todayKey } }
    var diaryText by remember(todayDiary?.content) { mutableStateOf(todayDiary?.content.orEmpty()) }
    var tomorrowGoalText by remember(todayDiary?.tomorrowGoalMinutes, profile?.dailyGoalMinutes) {
        mutableStateOf((todayDiary?.tomorrowGoalMinutes ?: profile?.dailyGoalMinutes ?: 60L).toString())
    }
    var diaryMood by remember(todayDiary?.mood) { mutableStateOf(todayDiary?.parsedMood ?: DiaryMood.GOOD) }
    var nicknameInput by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }

    val soundEnabled = profile?.alertSoundEnabled ?: true
    val vibrateEnabled = profile?.alertVibrateEnabled ?: true
    val uncheckedCount = items.count { !it.checked }
    val checkedCount = items.count { it.checked }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            ManabyNotificationHelper.sendChecklistReminder(context, uncheckedCount, soundEnabled, vibrateEnabled)
            viewModel.showToast("通知を送信しました！")
        } else {
            viewModel.showToast("通知の許可がオフのため、アプリ内アラートとバイブでお知らせします。")
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Belongings Checklist Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Backpack,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("明日の持ち物チェック", style = MaterialTheme.typography.titleLarge)
                            }
                            if (checkedCount > 0) {
                                TextButton(onClick = { viewModel.resetChecklistChecks(items) }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text("リセット")
                                }
                            }
                        }

                        if (items.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { checkedCount.toFloat() / items.size.toFloat() },
                                color = MaterialTheme.colorScheme.tertiary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$checkedCount / ${items.size} 確認済み",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newItemTitle,
                                onValueChange = { newItemTitle = it.take(80) },
                                placeholder = { Text("持ち物を追加…") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("checklist_input")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (newItemTitle.isNotBlank()) {
                                        viewModel.addChecklistItem(newItemTitle, newItemCategory)
                                        newItemTitle = ""
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("checklist_add_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "追加")
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StudySubjects.checklistCategories.forEach { cat ->
                                FilterChip(
                                    selected = newItemCategory == cat,
                                    onClick = { newItemCategory = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StudySubjects.checklistPresets.forEach { (preset, cat) ->
                                SuggestionChip(
                                    onClick = { viewModel.addChecklistItem(preset, cat) },
                                    label = { Text("+ $preset") }
                                )
                            }
                        }
                    }
                }
            }

            if (checklistUi is UiState.Error) {
                item { InlineErrorBanner((checklistUi as UiState.Error).message) }
            }

            if (items.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Backpack,
                        title = "持ち物リストは空です",
                        message = "上のボタンやクイック追加チップから、明日学校へ持っていくものを登録しよう！"
                    )
                }
            } else {
                items(items, key = { it.id }) { item ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.checked,
                                onCheckedChange = { viewModel.toggleChecklistItem(item) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (item.checked) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = item.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { viewModel.deleteChecklistItem(item.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "持ち物を削除",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Notification, Sound & Vibration Alert Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("通知・音・バイブ設定", style = MaterialTheme.typography.titleLarge)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("通知音で知らせる", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = soundEnabled,
                                onCheckedChange = { checked ->
                                    viewModel.updateAlertSettings(
                                        checked,
                                        vibrateEnabled,
                                        (profile?.reminderHour ?: 21L).toInt(),
                                        (profile?.reminderMinute ?: 30L).toInt()
                                    )
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("バイブ（振動）で知らせる", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = vibrateEnabled,
                                onCheckedChange = { checked ->
                                    viewModel.updateAlertSettings(
                                        soundEnabled,
                                        checked,
                                        (profile?.reminderHour ?: 21L).toInt(),
                                        (profile?.reminderMinute ?: 30L).toInt()
                                    )
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                ManabyNotificationHelper.triggerStudyFinishFeedback(
                                    context,
                                    soundEnabled = soundEnabled,
                                    vibrateEnabled = vibrateEnabled
                                )
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !ManabyNotificationHelper.hasNotificationPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    val sent = ManabyNotificationHelper.sendChecklistReminder(
                                        context,
                                        uncheckedCount,
                                        soundEnabled,
                                        vibrateEnabled
                                    )
                                    viewModel.showToast(if (sent) "持ち物チェック通知を送信しました！" else "バイブ・音でリマインドしました")
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_notification_button")
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("今すぐ持ち物確認通知をテスト")
                        }
                    }
                }
            }

            // Daily Diary & Tomorrow Goal Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Book, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("今日の振り返り日記 & 明日の目標", style = MaterialTheme.typography.titleLarge)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DiaryMood.entries.forEach { m ->
                                FilterChip(
                                    selected = diaryMood == m,
                                    onClick = { diaryMood = m },
                                    label = { Text(m.label) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = tomorrowGoalText,
                            onValueChange = { tomorrowGoalText = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("明日の目標勉強時間（分）") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = diaryText,
                            onValueChange = { diaryText = it.take(1000) },
                            label = { Text("今日のひとこと日記") },
                            placeholder = { Text("今日わかったこと・明日気をつけることを書こう！") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("diary_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                val goal = tomorrowGoalText.toIntOrNull()?.coerceIn(10, 600) ?: 60
                                viewModel.saveDiary(diaryText, goal, diaryMood)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_diary_button")
                        ) {
                            Text("日記と明日の目標を保存")
                        }
                    }
                }
            }

            // Recent diaries
            if (diaries.isNotEmpty()) {
                item {
                    Text("過去の日記", style = MaterialTheme.typography.titleMedium)
                }
                items(diaries.take(5), key = { it.dateKey }) { d ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(d.dateKey, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "${d.parsedMood.label} • 目標${d.tomorrowGoalMinutes}分",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(d.content, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // Appearance (Dark Mode) & Widget Settings
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("表示テーマ・ウィジェット", style = MaterialTheme.typography.titleLarge)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = { onChangeThemeMode(mode) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_mode_${mode.name.lowercase()}")
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val pinned = StudyStatsWidgetProvider.requestPinWidget(context)
                                if (pinned) {
                                    viewModel.showToast("ホーム画面へのウィジェット追加を開きました！")
                                } else {
                                    viewModel.showToast("ホーム画面を長押し →「ウィジェット」から「マナビィ」を追加できます。")
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pin_widget_button")
                        ) {
                            Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("勉強時間＆連続記録ウィジェットを追加")
                        }
                    }
                }
            }

            // Profile Customize & Friends Quick Entry + Sign Out
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("アカウント・カスタマイズ", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onOpenProfile(false) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_profile_shop_button")
                            ) {
                                Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("着せ替え")
                            }
                            OutlinedButton(
                                onClick = { onOpenProfile(true) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_friends_button")
                            ) {
                                Icon(Icons.Rounded.People, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("フレンド")
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = nicknameInput,
                                onValueChange = { nicknameInput = it.take(40) },
                                label = { Text("ニックネーム（バトル部屋で表示）") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { viewModel.updateDisplayName(nicknameInput) },
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("保存") }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { signOutFromManaby(credentialManager, scope) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ログアウト", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
