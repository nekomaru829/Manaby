package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.LocalManabyStore
import com.example.data.ManabyAiRepository
import com.example.firebase.configureAppCheck
import com.example.ui.components.FloatingPillNavBar
import com.example.ui.components.PostStudyComparisonDialog
import com.example.ui.components.SimpleNavDestination
import com.example.ui.screens.FocusTimerScreen
import com.example.ui.screens.ManabyAiScreen
import com.example.ui.screens.RecordsScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.screens.SubjectsSheet
import com.example.ui.screens.TogetherScreen
import com.example.ui.screens.TransferCodeScreen
import com.example.ui.theme.ManabyTheme
import com.example.util.AdMobManager
import com.example.util.AppAccentColor
import com.example.util.AppThemeMode
import com.example.util.ManabyNotificationHelper
import com.example.util.PrepReminderScheduler
import com.example.util.ThemePreferences
import com.example.util.resolveDarkTheme
import com.example.viewmodel.SimpleManabyViewModel
import com.example.widget.StudyWidgetStore

enum class ManabyTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    TIMER(R.string.nav_timer, Icons.Rounded.Timer, Icons.Outlined.Timer, "nav_timer"),
    AI(R.string.nav_ai, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai"),
    TOGETHER(R.string.nav_together, Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_together"),
    RECORDS(R.string.nav_records, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_records")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // App Check is needed for Firebase AI Logic (no Google Sign-In required)
        configureAppCheck(this, intent)
        ManabyNotificationHelper.ensureChannel(this)
        AdMobManager.initializeAsync(this)

        enableEdgeToEdge()
        setContent {
            var themeMode by remember {
                mutableStateOf(ThemePreferences.loadThemeMode(this@MainActivity))
            }
            var accentColor by remember {
                mutableStateOf(ThemePreferences.loadAccentColor(this@MainActivity))
            }
            val darkTheme = resolveDarkTheme(themeMode)

            ManabyTheme(darkTheme = darkTheme, accentColor = accentColor) {
                ManabyMainApp(
                    themeMode = themeMode,
                    accentColor = accentColor,
                    onChangeThemeMode = { newMode ->
                        themeMode = newMode
                        ThemePreferences.saveThemeMode(this@MainActivity, newMode)
                    },
                    onChangeAccentColor = { newAccent ->
                        accentColor = newAccent
                        ThemePreferences.saveAccentColor(this@MainActivity, newAccent)
                    }
                )
            }
        }
    }
}

@Composable
private fun ManabyMainApp(
    themeMode: AppThemeMode,
    accentColor: AppAccentColor,
    onChangeThemeMode: (AppThemeMode) -> Unit,
    onChangeAccentColor: (AppAccentColor) -> Unit
) {
    val context = LocalContext.current
    val viewModel: SimpleManabyViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                SimpleManabyViewModel(
                    store = LocalManabyStore(app),
                    aiRepository = ManabyAiRepository()
                )
            }
        }
    )

    var selectedTab by rememberSaveable { mutableStateOf(ManabyTab.TIMER) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showSubjectsSheet by rememberSaveable { mutableStateOf(false) }
    var showTransferCode by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()

    val todayKey by viewModel.todayKey.collectAsStateWithLifecycle()
    val todayMinutes = remember(state.sessions, todayKey) {
        state.sessions.filter { it.dateKey == todayKey }.sumOf { it.durationMinutes }.toLong()
    }

    LaunchedEffect(
        state.prepReminderEnabled,
        state.prepReminderHour,
        state.prepReminderMinute
    ) {
        PrepReminderScheduler.scheduleOrCancel(
            context = context,
            enabled = state.prepReminderEnabled,
            hour = state.prepReminderHour,
            minute = state.prepReminderMinute
        )
    }

    LaunchedEffect(
        state.displayName,
        state.dailyGoalMinutes,
        state.streakDays,
        state.totalStudyMinutes,
        todayMinutes
    ) {
        StudyWidgetStore.saveAndRefresh(
            context = context,
            todayMinutes = todayMinutes,
            goalMinutes = state.dailyGoalMinutes.toLong(),
            streakDays = state.streakDays.toLong(),
            totalMinutes = state.totalStudyMinutes.toLong(),
            displayName = state.displayName
        )
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeToast()
        }
    }

    if (!showTransferCode && selectedTab != ManabyTab.TIMER) {
        BackHandler { selectedTab = ManabyTab.TIMER }
    }

    val navLabels = ManabyTab.entries.map { stringResource(it.labelRes) }
    val navDestinations = ManabyTab.entries.mapIndexed { idx, tab ->
        SimpleNavDestination(
            label = navLabels[idx],
            selectedIcon = tab.selectedIcon,
            unselectedIcon = tab.unselectedIcon,
            testTag = tab.testTag
        )
    }

    val density = LocalDensity.current
    val navBarBottomPx = WindowInsets.navigationBars.getBottom(density)
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    val nonImeInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime)

    val openNormalSettings = {
        showSettings = true
    }
    val openSubjectSettings = {
        showSubjectsSheet = true
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = nonImeInsets
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail {
                        ManabyTab.entries.forEach { tab ->
                            val isSelected = !showTransferCode && tab == selectedTab
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = {
                                    showTransferCode = false
                                    selectedTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        ManabyBodyContent(
                            showTransferCode = showTransferCode,
                            selectedTab = selectedTab,
                            viewModel = viewModel,
                            reservedBottomPx = navBarBottomPx,
                            onOpenSettings = openNormalSettings,
                            onOpenSubjectSettings = openSubjectSettings,
                            onCloseTransferCode = { showTransferCode = false }
                        )
                    }
                }
            }
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = nonImeInsets,
                bottomBar = {
                    if (!showTransferCode) {
                        FloatingPillNavBar(
                            items = navDestinations,
                            selectedIndex = selectedTab.ordinal,
                            onSelect = { idx -> selectedTab = ManabyTab.entries[idx] },
                            modifier = Modifier.onSizeChanged { bottomBarHeightPx = it.height }
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    ManabyBodyContent(
                        showTransferCode = showTransferCode,
                        selectedTab = selectedTab,
                        viewModel = viewModel,
                        reservedBottomPx = if (bottomBarHeightPx > 0) bottomBarHeightPx else navBarBottomPx,
                        onOpenSettings = openNormalSettings,
                        onOpenSubjectSettings = openSubjectSettings,
                        onCloseTransferCode = { showTransferCode = false }
                    )
                }
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            viewModel = viewModel,
            themeMode = themeMode,
            accentColor = accentColor,
            onChangeThemeMode = onChangeThemeMode,
            onChangeAccentColor = onChangeAccentColor,
            onOpenTransferCode = { showTransferCode = true },
            onDismiss = { showSettings = false }
        )
    }

    if (showSubjectsSheet) {
        SubjectsSheet(
            viewModel = viewModel,
            onDismiss = { showSubjectsSheet = false }
        )
    }

    val postStudyMinutes by viewModel.postStudyMinutes.collectAsStateWithLifecycle()
    val finishedMins = postStudyMinutes
    if (finishedMins != null) {
        PostStudyComparisonDialog(
            recordedMinutes = finishedMins,
            myNickname = state.displayName,
            myTodayMinutes = viewModel.todayMinutes(todayKey),
            myWeeklyMinutes = viewModel.weeklyMinutes(todayKey),
            friends = state.friends,
            shareCode = viewModel.myFriendShareCode(),
            onDismiss = { viewModel.dismissPostStudyComparison() }
        )
    }
}

@Composable
private fun ManabyBodyContent(
    showTransferCode: Boolean,
    selectedTab: ManabyTab,
    viewModel: SimpleManabyViewModel,
    reservedBottomPx: Int,
    onOpenSettings: () -> Unit,
    onOpenSubjectSettings: () -> Unit,
    onCloseTransferCode: () -> Unit
) {
    if (showTransferCode) {
        TransferCodeScreen(
            viewModel = viewModel,
            onBack = onCloseTransferCode
        )
    } else {
        Crossfade(targetState = selectedTab, label = "manaby_tab_fade") { tab ->
            when (tab) {
                ManabyTab.TIMER -> FocusTimerScreen(
                    viewModel = viewModel,
                    onOpenSettings = onOpenSettings,
                    onOpenSubjectSettings = onOpenSubjectSettings
                )
                ManabyTab.AI -> ManabyAiScreen(
                    viewModel = viewModel,
                    reservedBottomPx = reservedBottomPx
                )
                ManabyTab.TOGETHER -> TogetherScreen(
                    viewModel = viewModel,
                    onOpenSettings = onOpenSettings
                )
                ManabyTab.RECORDS -> RecordsScreen(
                    viewModel = viewModel,
                    onOpenSettings = onOpenSettings
                )
            }
        }
    }
}
