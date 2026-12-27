package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AiTaskState
import com.example.data.ReviewStatus
import com.example.data.StudySubjects
import com.example.data.UiState
import com.example.data.ProfileCatalog
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.MiniStatPill
import com.example.ui.components.SimpleManabyAvatar
import com.example.ui.components.StudyProgressRing
import com.example.ui.components.WeeklyStudyBarChart
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.DateKeyUtil
import com.example.util.ManabyNotificationHelper
import com.example.viewmodel.ManabyViewModel

@Composable
fun HomeScreen(
    viewModel: ManabyViewModel,
    onNavigateToBuddy: () -> Unit,
    onNavigateToReview: () -> Unit,
    onNavigateToPack: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val context = LocalContext.current
    val profileUi by viewModel.profileState.collectAsStateWithLifecycle()
    val sessionsUi by viewModel.sessionsState.collectAsStateWithLifecycle()
    val reviewUi by viewModel.reviewItemsState.collectAsStateWithLifecycle()
    val checklistUi by viewModel.checklistState.collectAsStateWithLifecycle()
    val selectedSubject by viewModel.selectedSubject.collectAsStateWithLifecycle()
    val timerRunning by viewModel.timerRunning.collectAsStateWithLifecycle()
    val elapsedSeconds by viewModel.elapsedSeconds.collectAsStateWithLifecycle()
    val cheeringState by viewModel.cheeringState.collectAsStateWithLifecycle()
    val suggestionState by viewModel.suggestionState.collectAsStateWithLifecycle()
    val showPostStudyDialog by viewModel.showPostStudyDialog.collectAsStateWithLifecycle()
    val lastEarnedPoints by viewModel.lastEarnedPoints.collectAsStateWithLifecycle()

    var showManualLogDialog by remember { mutableStateOf(false) }

    val profile = (profileUi as? UiState.Success)?.data
    val sessions = (sessionsUi as? UiState.Success)?.data.orEmpty()
    val reviews = (reviewUi as? UiState.Success)?.data.orEmpty()
    val checklist = (checklistUi as? UiState.Success)?.data.orEmpty()

    val todayKey = DateKeyUtil.todayKey()
    val todayMinutes = remember(sessions, todayKey) {
        sessions.filter { it.dateKey == todayKey }.sumOf { it.durationMinutes }
    }
    val sevenDayBars = remember(sessions) { viewModel.buildSevenDayBars(sessions) }
    val needsReviewCount = remember(reviews) {
        reviews.count { it.parsedStatus == ReviewStatus.NEEDS_REVIEW }
    }
    val uncheckedItems = remember(checklist) { checklist.count { !it.checked } }
    val goalMinutes = profile?.dailyGoalMinutes ?: 60L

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
            // Greeting + Mascot AI Cheer Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        MaterialTheme.colorScheme.surface
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_manaby_foreground),
                                contentDescription = "マナビィ",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${profile?.displayName ?: "まなび生"}さん、おつかれさま！",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "今日も自分のペースで一歩ずつ",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onOpenProfile,
                                modifier = Modifier.testTag("home_open_profile_button")
                            ) {
                                SimpleManabyAvatar(
                                    skinId = profile?.equippedSkin ?: ProfileCatalog.DEFAULT_SKIN,
                                    emoteId = profile?.equippedEmote ?: ProfileCatalog.DEFAULT_EMOTE,
                                    animId = profile?.equippedAnim ?: ProfileCatalog.DEFAULT_ANIM,
                                    size = 38.dp
                                )
                            }
                            IconButton(
                                onClick = { viewModel.refreshCheeringMessage() },
                                modifier = Modifier.testTag("refresh_cheer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "応援メッセージを更新",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                when (val st = cheeringState) {
                                    AiTaskState.Loading -> {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            "マナビィが応援メッセージを考えてるよ…",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    is AiTaskState.Success -> Text(
                                        text = st.data,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    is AiTaskState.Error -> Text(
                                        text = st.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    else -> Text(
                                        text = "右上の更新ボタンで、今日の勉強時間に合わせた応援メッセージを受け取れるよ！",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MiniStatPill(
                                label = "ポイント",
                                value = "${profile?.points ?: 0L}pt",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                icon = Icons.Rounded.Stars,
                                modifier = Modifier.weight(1f)
                            )
                            MiniStatPill(
                                label = "連続日数",
                                value = "${profile?.streakDays ?: 0L}日",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                icon = Icons.Rounded.LocalFireDepartment,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Live Study Timer Card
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
                            Text(
                                text = "勉強タイマー（1分 = 1pt）",
                                style = MaterialTheme.typography.titleLarge
                            )
                            TextButton(
                                onClick = { showManualLogDialog = true },
                                modifier = Modifier.testTag("manual_log_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("手入力")
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StudySubjects.all.forEach { subj ->
                                FilterChip(
                                    selected = selectedSubject == subj,
                                    onClick = { viewModel.selectSubject(subj) },
                                    label = { Text(subj) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val hh = elapsedSeconds / 3600
                            val mm = (elapsedSeconds % 3600) / 60
                            val ss = elapsedSeconds % 60
                            Text(
                                text = String.format("%02d:%02d:%02d", hh, mm, ss),
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = if (timerRunning) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.toggleTimer() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("timer_toggle_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = if (timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (timerRunning) "一時停止" else "スタート")
                            }

                            if (elapsedSeconds > 0L) {
                                Button(
                                    onClick = {
                                        viewModel.finishTimerAndSave {
                                            ManabyNotificationHelper.triggerStudyFinishFeedback(
                                                context,
                                                soundEnabled = profile?.alertSoundEnabled ?: true,
                                                vibrateEnabled = profile?.alertVibrateEnabled ?: true
                                            )
                                            ManabyNotificationHelper.sendChecklistReminder(
                                                context,
                                                uncheckedCount = uncheckedItems,
                                                soundEnabled = profile?.alertSoundEnabled ?: true,
                                                vibrateEnabled = profile?.alertVibrateEnabled ?: true
                                            )
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("timer_finish_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("記録して終了")
                                }
                                IconButton(
                                    onClick = { viewModel.resetTimer() },
                                    modifier = Modifier.testTag("timer_reset_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.RestartAlt,
                                        contentDescription = "タイマーをリセット"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Progress Ring + Weekly Visual Bar Chart
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "今日の達成度 & 7日間の記録",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StudyProgressRing(
                                progressMinutes = todayMinutes,
                                goalMinutes = goalMinutes,
                                ringSize = 116.dp
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "累計: ${profile?.totalStudyMinutes ?: 0L}分",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "要復習の問題: ${needsReviewCount}問",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (needsReviewCount > 0) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.tertiary
                                    }
                                )
                                Text(
                                    text = "明日の持ち物未確認: ${uncheckedItems}個",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        WeeklyStudyBarChart(bars = sevenDayBars, goalMinutes = goalMinutes)
                    }
                }
            }

            // AI Tomorrow Goal & Monthly To-Do Suggestion
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "明日の目標 & 今月のフォーカス (AI)",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        when (val st = suggestionState) {
                            AiTaskState.Loading -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("学習ログから目標を計算中…", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            is AiTaskState.Success -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "明日のおすすめ目標: ${st.data.goalMinutes}分",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(st.data.reason, style = MaterialTheme.typography.bodyMedium)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "今月の重点: ${st.data.monthlyFocus}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Button(
                                            onClick = { viewModel.updateDailyGoal(st.data.goalMinutes) },
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("この目標を適用する")
                                        }
                                    }
                                }
                            }
                            is AiTaskState.Error -> InlineErrorBanner(st.message)
                            else -> {
                                Text(
                                    text = "あなたの勉強記録と要復習数から、明日の目標時間と今月やるべきポイントをAIが提案します。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.requestTomorrowSuggestion() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_goal_suggest_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("AIに決めてもらう")
                            }
                            OutlinedButton(
                                onClick = onNavigateToBuddy,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("ヒントAIを開く")
                            }
                        }
                    }
                }
            }

            // Quick Actions Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickNavTile(
                        title = "復習キュー",
                        subtitle = if (needsReviewCount > 0) "残り ${needsReviewCount}問" else "ぜんぶクリア！",
                        icon = Icons.Rounded.CheckCircle,
                        onClick = onNavigateToReview,
                        modifier = Modifier.weight(1f)
                    )
                    QuickNavTile(
                        title = "持ち物確認",
                        subtitle = if (uncheckedItems > 0) "未確認 ${uncheckedItems}個" else "準備OK",
                        icon = Icons.Rounded.NotificationsActive,
                        onClick = onNavigateToPack,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (sessionsUi is UiState.Error) {
                item {
                    InlineErrorBanner((sessionsUi as UiState.Error).message)
                }
            }

            // Recent Sessions
            if (sessions.isNotEmpty()) {
                item {
                    Text(
                        text = "最近の勉強ログ",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(count = minOf(sessions.size, 5)) { idx ->
                    val s = sessions[idx]
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = s.subject,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = s.note.ifBlank { "${s.subject}の学習" },
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = s.dateKey,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${s.durationMinutes}分",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showManualLogDialog) {
        ManualStudyLogDialog(
            initialSubject = selectedSubject,
            onDismiss = { showManualLogDialog = false },
            onSave = { subj, mins, note ->
                showManualLogDialog = false
                viewModel.saveStudySession(subj, mins, note) {
                    ManabyNotificationHelper.triggerStudyFinishFeedback(
                        context,
                        soundEnabled = profile?.alertSoundEnabled ?: true,
                        vibrateEnabled = profile?.alertVibrateEnabled ?: true
                    )
                    ManabyNotificationHelper.sendChecklistReminder(
                        context,
                        uncheckedCount = uncheckedItems,
                        soundEnabled = profile?.alertSoundEnabled ?: true,
                        vibrateEnabled = profile?.alertVibrateEnabled ?: true
                    )
                }
            }
        )
    }

    if (showPostStudyDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissPostStudyDialog() },
            icon = {
                Icon(
                    Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
            },
            title = { Text("勉強おつかれさま！ +${lastEarnedPoints}pt") },
            text = {
                Text(
                    if (uncheckedItems > 0) {
                        "明日の持ち物がまだ ${uncheckedItems}個 未確認だよ。\n忘れ物を防ぐために、今すぐ確認して日記を書こう！"
                    } else {
                        "今日の記録を保存したよ！明日の目標とひとこと日記も書いておこう。"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissPostStudyDialog()
                        onNavigateToPack()
                    },
                    modifier = Modifier.testTag("post_study_check_pack_button")
                ) {
                    Text("持ち物・日記へ")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPostStudyDialog() }) {
                    Text("あとで")
                }
            }
        )
    }
}

@Composable
private fun QuickNavTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ManualStudyLogDialog(
    initialSubject: String,
    onDismiss: () -> Unit,
    onSave: (String, Int, String) -> Unit
) {
    var subject by remember { mutableStateOf(initialSubject) }
    var minutesText by remember { mutableStateOf("25") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("勉強時間を記録") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudySubjects.all.forEach { s ->
                        FilterChip(
                            selected = subject == s,
                            onClick = { subject = s },
                            label = { Text(s) }
                        )
                    }
                }
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { minutesText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("勉強時間（分）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = { Text("メモ（任意）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mins = minutesText.toIntOrNull()?.coerceIn(1, 720) ?: 25
                    onSave(subject, mins, note)
                },
                modifier = Modifier.testTag("save_manual_log_button")
            ) {
                Text("保存する")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("キャンセル") }
        }
    )
}
