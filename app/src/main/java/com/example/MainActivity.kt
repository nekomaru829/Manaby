package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backpack
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ManabyAiRepository
import com.example.data.ManabyRepository
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BattleScreen
import com.example.ui.screens.BuddyScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PackScreen
import com.example.ui.screens.ReviewScreen
import com.example.ui.theme.ManabyTheme
import com.example.util.ManabyNotificationHelper
import com.example.viewmodel.ManabyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

enum class ManabyTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    BUDDY(R.string.nav_buddy, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_buddy"),
    REVIEW(R.string.nav_review, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook, "nav_review"),
    BATTLE(R.string.nav_battle, Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_battle"),
    PACK(R.string.nav_pack, Icons.Rounded.Backpack, Icons.Outlined.Backpack, "nav_pack")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Create notification channel for post-study belongings reminders
        ManabyNotificationHelper.ensureChannel(this)

        enableEdgeToEdge()
        setContent {
            ManabyTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            ManabyMainScaffold(
                currentUserId = user.uid,
                defaultDisplayName = user.displayName.orEmpty().ifBlank { "まなび生" }
            )
        }
    }
}

@Composable
private fun ManabyMainScaffold(
    currentUserId: String,
    defaultDisplayName: String
) {
    val viewModel: ManabyViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ManabyViewModel(
                    repository = ManabyRepository(db),
                    aiRepository = ManabyAiRepository(),
                    currentUserId = currentUserId,
                    defaultDisplayName = defaultDisplayName
                )
            }
        }
    )

    var selectedTab by rememberSaveable { mutableStateOf(ManabyTab.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeToast()
        }
    }

    if (selectedTab != ManabyTab.HOME) {
        BackHandler { selectedTab = ManabyTab.HOME }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail {
                        ManabyTab.entries.forEach { tab ->
                            val isSelected = tab == selectedTab
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { selectedTab = tab },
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
                        ManabyTabContent(
                            selectedTab = selectedTab,
                            viewModel = viewModel,
                            onSelectTab = { selectedTab = it }
                        )
                    }
                }
            }
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        ManabyTab.entries.forEach { tab ->
                            val isSelected = tab == selectedTab
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { selectedTab = tab },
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
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    ManabyTabContent(
                        selectedTab = selectedTab,
                        viewModel = viewModel,
                        onSelectTab = { selectedTab = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun ManabyTabContent(
    selectedTab: ManabyTab,
    viewModel: ManabyViewModel,
    onSelectTab: (ManabyTab) -> Unit
) {
    when (selectedTab) {
        ManabyTab.HOME -> HomeScreen(
            viewModel = viewModel,
            onNavigateToBuddy = { onSelectTab(ManabyTab.BUDDY) },
            onNavigateToReview = { onSelectTab(ManabyTab.REVIEW) },
            onNavigateToPack = { onSelectTab(ManabyTab.PACK) }
        )
        ManabyTab.BUDDY -> BuddyScreen(viewModel = viewModel)
        ManabyTab.REVIEW -> ReviewScreen(viewModel = viewModel)
        ManabyTab.BATTLE -> BattleScreen(viewModel = viewModel)
        ManabyTab.PACK -> PackScreen(viewModel = viewModel)
    }
}
