package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AiTaskState
import com.example.data.StudyRoom
import com.example.data.StudySubjects
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InlineErrorBanner
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.GAME_ENTRY_COST_POINTS
import com.example.viewmodel.GameSessionState
import com.example.viewmodel.ManabyViewModel

@Composable
fun BattleScreen(
    viewModel: ManabyViewModel,
    onOpenFriends: () -> Unit
) {
    val context = LocalContext.current
    val profileUi by viewModel.profileState.collectAsStateWithLifecycle()
    val roomsUi by viewModel.studyRoomsState.collectAsStateWithLifecycle()
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val gameLoadState by viewModel.gameLoadState.collectAsStateWithLifecycle()

    val profile = (profileUi as? UiState.Success)?.data
    val rooms = (roomsUi as? UiState.Success)?.data.orEmpty()

    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var gameSubject by remember { mutableStateOf("数学") }

    if (gameState.active) {
        SpeedGameOverlay(
            state = gameState,
            onSelectChoice = { viewModel.selectGameAnswer(it) },
            onNext = { viewModel.advanceGameQuestion() },
            onExit = { viewModel.exitGame() }
        )
        return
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
            // Point-Powered Learning Mini-Game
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
                                    Icons.Rounded.SportsEsports,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("ポイント学習ゲーム", style = MaterialTheme.typography.titleLarge)
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.Stars,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${profile?.points ?: 0L}pt",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "勉強で貯めた ${GAME_ENTRY_COST_POINTS}pt を使って60秒スピードクイズに挑戦！ベストスコア: ${profile?.highScore ?: 0L}点",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StudySubjects.all.forEach { s ->
                                FilterChip(
                                    selected = gameSubject == s,
                                    onClick = { gameSubject = s },
                                    label = { Text(s) }
                                )
                            }
                        }

                        if (gameLoadState is AiTaskState.Error) {
                            Spacer(modifier = Modifier.height(8.dp))
                            InlineErrorBanner((gameLoadState as AiTaskState.Error).message)
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.startAiQuickGame(gameSubject) },
                                enabled = gameLoadState !is AiTaskState.Loading,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("start_ai_game_button")
                            ) {
                                if (gameLoadState is AiTaskState.Loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("AIクイズ (${GAME_ENTRY_COST_POINTS}pt)")
                                }
                            }
                            OutlinedButton(
                                onClick = { viewModel.startGameFromReviewItems() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("start_review_game_button")
                            ) {
                                Text("復習問題で遊ぶ")
                            }
                        }
                    }
                }
            }

            // Friend Study-Time Battle Header
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("友達との勉強時間バトル", style = MaterialTheme.typography.titleLarge)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "招待コードで友達と同じ部屋に入り、今日・今週の勉強時間をリアルタイムで競い合おう！",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showCreateDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("create_room_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("部屋をつくる")
                            }
                            OutlinedButton(
                                onClick = { showJoinDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("join_room_button")
                            ) {
                                Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("コードで参加")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onOpenFriends,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("battle_open_friends_button")
                        ) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("フレンド（フォロー）を探す・管理")
                        }
                    }
                }
            }

            if (roomsUi is UiState.Error) {
                item { InlineErrorBanner((roomsUi as UiState.Error).message) }
            }

            if (rooms.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Groups,
                        title = "まだバトル部屋がありません",
                        message = "「部屋をつくる」で招待コードを発行し、クラスメイトや友達に送って勉強時間を比べよう！"
                    )
                }
            } else {
                items(rooms, key = { it.roomCode }) { room ->
                    StudyRoomCard(
                        room = room,
                        currentUserId = viewModel.currentUserId,
                        onShareCode = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "マナビィの勉強時間バトル部屋「${room.roomName}」に入ろう！\n招待コード: ${room.roomCode}"
                                )
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "招待コードを共有"))
                        },
                        onDelete = { viewModel.deleteBattleRoom(room.roomCode) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showCreateDialog) {
        var roomName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("勉強バトル部屋をつくる") },
            text = {
                OutlinedTextField(
                    value = roomName,
                    onValueChange = { roomName = it.take(40) },
                    label = { Text("部屋名（例：テスト前 放課後組）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createBattleRoom(roomName)
                        showCreateDialog = false
                    },
                    modifier = Modifier.testTag("confirm_create_room_button")
                ) { Text("作成") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("キャンセル") }
            }
        )
    }

    if (showJoinDialog) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text("招待コードで参加") },
            text = {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12) },
                    label = { Text("6桁の招待コード") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.joinBattleRoom(code)
                        showJoinDialog = false
                    },
                    enabled = code.length >= 4,
                    modifier = Modifier.testTag("confirm_join_room_button")
                ) { Text("参加") }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) { Text("キャンセル") }
            }
        )
    }
}

@Composable
private fun StudyRoomCard(
    room: StudyRoom,
    currentUserId: String,
    onShareCode: () -> Unit,
    onDelete: () -> Unit
) {
    val entries = remember(room.memberScores) {
        room.memberScores.entries.sortedByDescending { it.value.weeklyMinutes }
    }
    val maxMinutes = (entries.maxOfOrNull { it.value.weeklyMinutes } ?: 0L).coerceAtLeast(30L)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(room.roomName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "招待コード: ${room.roomCode}（${room.memberUids.size}人）",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onShareCode) {
                    Icon(Icons.Rounded.Share, contentDescription = "コードを共有", tint = MaterialTheme.colorScheme.primary)
                }
                if (room.hostUid == currentUserId) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "部屋を削除",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            entries.forEachIndexed { index, (uid, score) ->
                val isMe = uid == currentUserId
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${index + 1}位 ${score.displayName}${if (isMe) "（あなた）" else ""}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isMe) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "今日 ${score.todayMinutes}分 / 週 ${score.weeklyMinutes}分",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (score.weeklyMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f) },
                        color = when (index) {
                            0 -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.primary
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedGameOverlay(
    state: GameSessionState,
    onSelectChoice: (Int) -> Unit,
    onNext: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "残り ${state.remainingSeconds}秒",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Text(
                    text = "${state.score}点  (${state.combo}連続)",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = onExit) { Text("終了") }
            }

            if (state.finished) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("ゲーム終了！", style = MaterialTheme.typography.headlineMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${state.score}点",
                            style = MaterialTheme.typography.displayLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = onExit, shape = RoundedCornerShape(14.dp)) {
                            Text("バトル画面に戻る")
                        }
                    }
                }
            } else {
                val q = state.questions.getOrNull(state.currentIndex)
                if (q != null) {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "Q${state.currentIndex + 1} / ${state.questions.size}  [${q.subject}]",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(q.question, style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.height(14.dp))
                            q.choices.forEachIndexed { idx, choice ->
                                val answered = state.selectedChoice != null
                                val isCorrect = idx == q.answerIndex
                                val isPicked = state.selectedChoice == idx
                                val bg = when {
                                    answered && isCorrect -> MaterialTheme.colorScheme.tertiaryContainer
                                    answered && isPicked && !isCorrect -> MaterialTheme.colorScheme.errorContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                }
                                Surface(
                                    onClick = { onSelectChoice(idx) },
                                    color = bg,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}. $choice",
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                            if (state.selectedChoice != null) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = q.explanation,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = onNext,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (state.currentIndex + 1 >= state.questions.size) "結果を見る" else "次の問題へ")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
