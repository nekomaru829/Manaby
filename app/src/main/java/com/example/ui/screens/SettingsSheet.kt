package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.DailyGoalInputControl
import com.example.ui.components.SubjectManagerSection
import com.example.ui.theme.AmazonOrange
import com.example.ui.theme.AmazonSlate
import com.example.ui.theme.DiscordBlurple
import com.example.ui.theme.KakuGothicFontFamily
import com.example.util.AppAccentColor
import com.example.util.AppThemeMode
import com.example.viewmodel.SimpleManabyViewModel
import com.example.widget.StudyStatsWidgetProvider

private const val DISCORD_INVITE_URL = "https://discord.gg/HZvK9C4yd8"
private const val AMAZON_WISHLIST_URL = "https://www.amazon.jp/hz/wishlist/ls/2JPVWJXM3ZUM8?ref_=wl_share"

private enum class SettingsPage {
    MAIN,
    SUBJECTS,
    TRANSFER
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    viewModel: SimpleManabyViewModel,
    themeMode: AppThemeMode,
    accentColor: AppAccentColor,
    onChangeThemeMode: (AppThemeMode) -> Unit,
    onChangeAccentColor: (AppAccentColor) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val todayKey by viewModel.todayKey.collectAsStateWithLifecycle()
    val isGoalSetToday = state.goalSetDateKey == todayKey

    var currentPage by rememberSaveable { mutableStateOf(SettingsPage.MAIN) }
    var goal by remember(state.dailyGoalMinutes) {
        mutableIntStateOf(state.dailyGoalMinutes.coerceIn(1, 600))
    }

    // Keep independent scroll states per page so switching to a shorter page never clamps MAIN's scroll position.
    val mainScrollState = rememberScrollState()
    val subjectsScrollState = rememberScrollState()
    val transferScrollState = rememberScrollState()
    val accentRowScrollState = rememberScrollState()
    val navigateBackToMain = remember { { currentPage = SettingsPage.MAIN } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        BackHandler(enabled = currentPage != SettingsPage.MAIN, onBack = navigateBackToMain)

        // Lock the sheet body height across all pages so ModalBottomSheet never recalculates
        // anchors or jumps vertically when navigating between MAIN, SUBJECTS, and TRANSFER.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
        ) {
            AnimatedContent(
                targetState = currentPage,
                transitionSpec = {
                    val isOpeningSubPage =
                        initialState == SettingsPage.MAIN && targetState != SettingsPage.MAIN
                    val enter = if (isOpeningSubPage) {
                        fadeIn(animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)) +
                            slideInVertically(
                                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                            ) { fullHeight -> fullHeight / 28 }
                    } else {
                        fadeIn(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing))
                    }
                    val exit = fadeOut(animationSpec = tween(durationMillis = 150))
                    (enter togetherWith exit).using(
                        SizeTransform(clip = false) { _, _ -> snap() }
                    )
                },
                label = "settings_page_transition",
                modifier = Modifier.fillMaxSize()
            ) { page ->
            when (page) {
                SettingsPage.MAIN -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(mainScrollState)
                            .padding(horizontal = 24.dp)
                            .padding(bottom = 36.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                            Text(
                                text = "設定",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )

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
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(accentRowScrollState),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AppAccentColor.entries.forEach { colorOption ->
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

                            // Subjects & Workbooks (opens directly inside this sheet)
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { currentPage = SettingsPage.SUBJECTS }
                                    .testTag("open_subject_settings_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "教科・ワークのカスタマイズ",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "名前の変更・追加・色分け",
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

                            // Transfer Code entry (opens directly inside this sheet)
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { currentPage = SettingsPage.TRANSFER }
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

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            // Community & Developer Credit
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DISCORD_INVITE_URL))
                                            context.startActivity(intent)
                                        } catch (_: ActivityNotFoundException) {
                                            viewModel.showToast("ブラウザまたはDiscordアプリが見つかりませんでした")
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = DiscordBlurple,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("discord_invite_button")
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_discord),
                                        contentDescription = "Discord",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Manaby公式Discordサーバー",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Button(
                                    onClick = {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(AMAZON_WISHLIST_URL))
                                            context.startActivity(intent)
                                        } catch (_: ActivityNotFoundException) {
                                            viewModel.showToast("ブラウザまたはAmazonアプリが見つかりませんでした")
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AmazonSlate,
                                        contentColor = Color.White
                                    ),
                                    border = BorderStroke(1.dp, AmazonOrange.copy(alpha = 0.45f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("amazon_wishlist_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_amazon_logo_light),
                                            contentDescription = "Amazon",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .height(17.dp)
                                                .offset(y = 1.5.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = buildAnnotatedString {
                                                withStyle(
                                                    SpanStyle(
                                                        fontFamily = FontFamily.SansSerif,
                                                        fontWeight = FontWeight.Normal,
                                                        fontSize = 11.5.sp
                                                    )
                                                ) {
                                                    append("ほしい物リスト")
                                                }
                                                withStyle(
                                                    SpanStyle(
                                                        fontFamily = KakuGothicFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp
                                                    )
                                                ) {
                                                    append("で開発者を応援する")
                                                }
                                            },
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = TextStyle(
                                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                                            )
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "開発者:Nekomaru・Kaisei",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                    }
                }

                SettingsPage.SUBJECTS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(subjectsScrollState)
                            .padding(horizontal = 24.dp)
                            .padding(bottom = 36.dp)
                    ) {
                        SubjectsPageContent(
                            viewModel = viewModel,
                            onBack = navigateBackToMain
                        )
                    }
                }

                SettingsPage.TRANSFER -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(transferScrollState)
                            .padding(horizontal = 24.dp)
                            .padding(bottom = 36.dp)
                    ) {
                        TransferCodeContent(
                            viewModel = viewModel,
                            onBack = navigateBackToMain,
                            cardColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun SubjectsPageContent(
    viewModel: SimpleManabyViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("subjects_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "設定へ戻る"
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "教科・ワークの管理",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        SubjectManagerSection(
            subjects = state.subjects,
            onAddSubject = { name, colorHex -> viewModel.addSubject(name, colorHex) },
            onUpdateSubject = { id, name, colorHex -> viewModel.updateSubject(id, name, colorHex) },
            onDeleteSubject = { id -> viewModel.deleteSubject(id) }
        )
    }
}
