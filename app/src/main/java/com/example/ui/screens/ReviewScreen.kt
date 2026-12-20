package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AiTaskState
import com.example.data.ReviewItem
import com.example.data.ReviewStatus
import com.example.data.StudySubjects
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InlineErrorBanner
import com.example.util.MediaHelper
import com.example.viewmodel.ManabyViewModel

@Composable
fun ReviewScreen(viewModel: ManabyViewModel) {
    val context = LocalContext.current
    val reviewUi by viewModel.reviewItemsState.collectAsStateWithLifecycle()
    val analysisState by viewModel.noteAnalysisState.collectAsStateWithLifecycle()

    var scanSubject by remember { mutableStateOf("数学") }
    var noteText by remember { mutableStateOf("") }
    var noteBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var showMastered by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) noteBitmap = MediaHelper.loadScaledBitmap(context, uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingUri
        if (ok && uri != null) noteBitmap = MediaHelper.loadScaledBitmap(context, uri)
    }

    val allItems = (reviewUi as? UiState.Success)?.data.orEmpty()
    val retryItems = remember(allItems) {
        allItems.filter { it.parsedStatus == ReviewStatus.NEEDS_REVIEW }
    }
    val masteredItems = remember(allItems) {
        allItems.filter { it.parsedStatus == ReviewStatus.MASTERED }
    }
    val visibleItems = if (showMastered) masteredItems else retryItems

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
            // Note Capture -> Review Generation Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "ノート撮影 → 復習問題＆弱点まとめ",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "ノートや間違えた問題を撮影・メモすると、AIが4択の復習問題と間違いやすいポイントを自動作成します。",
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
                                    selected = scanSubject == s,
                                    onClick = { scanSubject = s },
                                    label = { Text(s) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        if (noteBitmap != null) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Image(
                                    bitmap = noteBitmap!!.asImageBitmap(),
                                    contentDescription = "選択したノート画像",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                )
                                TextButton(
                                    onClick = { noteBitmap = null },
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            "外す",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val uri = MediaHelper.createTempCameraUri(context)
                                    pendingUri = uri
                                    cameraLauncher.launch(uri)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("review_camera_button")
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ノートを撮影")
                            }
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("review_gallery_button")
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("写真から選ぶ")
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it.take(500) },
                            label = { Text("間違えた箇所・範囲のメモ（任意）") },
                            placeholder = { Text("例：二次関数の最大値・最小値の場合分け") },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("review_note_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = {
                                viewModel.analyzeNoteForReview(scanSubject, noteText, noteBitmap)
                            },
                            enabled = analysisState !is AiTaskState.Loading,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("generate_review_button")
                        ) {
                            if (analysisState is AiTaskState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("AIがノートを解析中…")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("復習問題を作成する")
                            }
                        }
                    }
                }
            }

            // Generated Preview Card
            when (val st = analysisState) {
                is AiTaskState.Success -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "間違いやすいポイントのまとめ",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(st.data.weakPointsSummary, style = MaterialTheme.typography.bodyMedium)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "作成された復習問題（${st.data.questions.size}問）",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                st.data.questions.forEachIndexed { i, q ->
                                    Text(
                                        text = "${i + 1}. [${q.subject}] ${q.question}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            viewModel.saveGeneratedReviews(st.data)
                                            noteText = ""
                                            noteBitmap = null
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("save_generated_reviews_button")
                                    ) {
                                        Text("復習リストに追加")
                                    }
                                    TextButton(onClick = { viewModel.clearNoteAnalysis() }) {
                                        Text("閉じる")
                                    }
                                }
                            }
                        }
                    }
                }
                is AiTaskState.Error -> {
                    item { InlineErrorBanner(st.message) }
                }
                else -> Unit
            }

            // Queue Header + Share Printable Sheet
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showMastered,
                            onClick = { showMastered = false },
                            label = { Text("要復習 (${retryItems.size})") }
                        )
                        FilterChip(
                            selected = showMastered,
                            onClick = { showMastered = true },
                            label = { Text("クリア (${masteredItems.size})") }
                        )
                    }
                    if (retryItems.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                val sheet = buildString {
                                    append("【マナビィ 復習プリント】\n\n")
                                    retryItems.forEachIndexed { i, item ->
                                        append("Q${i + 1}. [${item.subject}] ${item.question}\n")
                                        item.choices.forEachIndexed { idx, c ->
                                            append("  ${idx + 1}) $c\n")
                                        }
                                        if (item.hint.isNotBlank()) append("  ヒント: ${item.hint}\n")
                                        append("\n")
                                    }
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    putExtra(Intent.EXTRA_TEXT, sheet)
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "復習プリントを共有・印刷"))
                            },
                            modifier = Modifier.testTag("share_review_sheet_button")
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("プリント出力")
                        }
                    }
                }
            }

            if (reviewUi is UiState.Error) {
                item { InlineErrorBanner((reviewUi as UiState.Error).message) }
            }

            if (visibleItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.MenuBook,
                        title = if (showMastered) "まだクリアした問題がありません" else "要復習の問題はありません",
                        message = if (showMastered) {
                            "要復習のカードに正解すると、ここにコレクションされていくよ！"
                        } else {
                            "上の「ノートを撮影」またはメモから、あなた専用の復習問題を作ってみよう！"
                        }
                    )
                }
            } else {
                items(visibleItems, key = { it.id }) { item ->
                    ReviewItemCard(
                        item = item,
                        onAnswer = { isCorrect -> viewModel.answerReviewItem(item, isCorrect) },
                        onDelete = { viewModel.deleteReviewItem(item.id) }
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun ReviewItemCard(
    item: ReviewItem,
    onAnswer: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    var showHint by remember(item.id) { mutableStateOf(false) }
    var selectedChoice by remember(item.id) { mutableStateOf<Int?>(null) }
    var revealed by remember(item.id) { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = item.subject,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (item.wrongCount > 0L) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "ミス ${item.wrongCount}回",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "復習問題を削除",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(text = item.question, style = MaterialTheme.typography.titleMedium)

            if (item.hint.isNotBlank()) {
                TextButton(onClick = { showHint = !showHint }) {
                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (showHint) "ヒントを隠す" else "ちょうどいいヒントを見る")
                }
                if (showHint) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "💡 ${item.hint}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            if (item.choices.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item.choices.forEachIndexed { idx, choiceText ->
                        val isPicked = selectedChoice == idx
                        val isCorrect = idx.toLong() == item.answerIndex
                        val bg = when {
                            revealed && isCorrect -> MaterialTheme.colorScheme.tertiaryContainer
                            revealed && isPicked && !isCorrect -> MaterialTheme.colorScheme.errorContainer
                            isPicked -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        }
                        Surface(
                            onClick = {
                                if (!revealed) {
                                    selectedChoice = idx
                                    revealed = true
                                    onAnswer(isCorrect)
                                }
                            },
                            color = bg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${idx + 1}. $choiceText",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (revealed && isCorrect) FontWeight.Bold else FontWeight.Normal
                                ),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            revealed = true
                            onAnswer(true)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("解けた！")
                    }
                    OutlinedButton(
                        onClick = {
                            revealed = true
                            onAnswer(false)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("まだ不安")
                    }
                }
            }

            if (revealed) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("解説", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(item.explanation, style = MaterialTheme.typography.bodyMedium)
                        if (item.mistakePoint.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "注意ポイント: ${item.mistakePoint}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}
