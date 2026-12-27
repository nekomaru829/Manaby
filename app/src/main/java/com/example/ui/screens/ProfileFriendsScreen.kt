package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ProfileCatalog
import com.example.data.ShopCategory
import com.example.data.UiState
import com.example.ui.components.CustomizedProfileCard
import com.example.ui.components.SimpleManabyAvatar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.DateKeyUtil
import com.example.viewmodel.ManabyViewModel

@Composable
fun ProfileFriendsScreen(
    viewModel: ManabyViewModel,
    initialShowFriends: Boolean = false,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val profileUi by viewModel.profileState.collectAsStateWithLifecycle()
    val sessionsUi by viewModel.sessionsState.collectAsStateWithLifecycle()
    val followingUi by viewModel.followingState.collectAsStateWithLifecycle()
    val followersUi by viewModel.followersState.collectAsStateWithLifecycle()

    val profile = (profileUi as? UiState.Success)?.data
    val sessions = (sessionsUi as? UiState.Success)?.data.orEmpty()
    val following = (followingUi as? UiState.Success)?.data.orEmpty()
    val followers = (followersUi as? UiState.Success)?.data.orEmpty()

    val todayKey = DateKeyUtil.todayKey()
    val todayMinutes = remember(sessions, todayKey) {
        sessions.filter { it.dateKey == todayKey }.sumOf { it.durationMinutes }
    }

    var showFriendsTab by remember { mutableStateOf(initialShowFriends) }
    var selectedCategory by remember { mutableStateOf(ShopCategory.SKIN) }
    var bioInput by remember(profile?.bio) { mutableStateOf(profile?.bio.orEmpty()) }
    var nameInput by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }

    LaunchedEffect(profile?.userId) {
        if (profile != null) {
            viewModel.syncPublicProfileNow()
            viewModel.refreshDiscoverProfiles()
        }
    }

    LaunchedEffect(following) {
        viewModel.refreshFollowedProfiles(following.map { it.targetUid })
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar with Back + Points badge
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("profile_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "戻る")
                        }
                        Text(
                            text = "マイプロフィール",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // Live Customized Profile Preview Card
            item {
                CustomizedProfileCard(
                    displayName = profile?.displayName ?: "まなび生",
                    bio = profile?.bio.orEmpty(),
                    friendCode = profile?.friendCode.orEmpty(),
                    skinId = profile?.equippedSkin ?: ProfileCatalog.DEFAULT_SKIN,
                    bgId = profile?.equippedBg ?: ProfileCatalog.DEFAULT_BG,
                    emoteId = profile?.equippedEmote ?: ProfileCatalog.DEFAULT_EMOTE,
                    animId = profile?.equippedAnim ?: ProfileCatalog.DEFAULT_ANIM,
                    todayMinutes = todayMinutes,
                    streakDays = profile?.streakDays ?: 0L
                )
            }

            // Follow counts + Friend code quick actions
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showFriendsTab = true }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    "${following.size}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text("フォロー", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showFriendsTab = true }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    "${followers.size}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text("フォロワー", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        if (!profile?.friendCode.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(profile!!.friendCode))
                                        viewModel.showToast("フレンドコード「${profile.friendCode}」をコピーしました")
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "コードをコピー", modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "マナビィで一緒に勉強しよう！\nフレンドコード: ${profile!!.friendCode}"
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(share, "フレンドコードを共有"))
                                    }
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = "コードを共有", modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Segmented switcher: Customize/Shop vs Friends/Follow
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !showFriendsTab,
                        onClick = { showFriendsTab = false },
                        leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("着せ替え＆ショップ") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tab_profile_shop")
                    )
                    FilterChip(
                        selected = showFriendsTab,
                        onClick = {
                            showFriendsTab = true
                            viewModel.refreshDiscoverProfiles()
                        },
                        leadingIcon = { Icon(Icons.Rounded.People, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("フレンド (${following.size})") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tab_profile_friends")
                    )
                }
            }

            if (!showFriendsTab) {
                // Bio & Display Name quick edit
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("プロフィール編集", style = MaterialTheme.typography.titleMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = nameInput,
                                    onValueChange = { nameInput = it.take(40) },
                                    label = { Text("ニックネーム") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = { viewModel.updateDisplayName(nameInput) },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("保存") }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = bioInput,
                                    onValueChange = { bioInput = it.take(80) },
                                    label = { Text("ひとこと（例：定期テスト目標 90点！）") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = { viewModel.updateBio(bioInput) },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("保存") }
                            }
                        }
                    }
                }

                // Category tabs for Shop
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ShopCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.label) },
                                modifier = Modifier.testTag("shop_cat_${cat.name.lowercase()}")
                            )
                        }
                    }
                }

                // Catalog items
                val ownedItems = profile?.ownedItems.orEmpty()
                val equippedSkin = profile?.equippedSkin ?: ProfileCatalog.DEFAULT_SKIN
                val equippedBg = profile?.equippedBg ?: ProfileCatalog.DEFAULT_BG
                val equippedEmote = profile?.equippedEmote ?: ProfileCatalog.DEFAULT_EMOTE
                val equippedAnim = profile?.equippedAnim ?: ProfileCatalog.DEFAULT_ANIM
                val currentPts = profile?.points ?: 0L

                when (selectedCategory) {
                    ShopCategory.SKIN -> {
                        items(ProfileCatalog.skins.size) { idx ->
                            val item = ProfileCatalog.skins[idx]
                            val owned = ProfileCatalog.isOwned(item.id, item.costPoints, ownedItems)
                            val equipped = equippedSkin == item.id
                            ShopItemRow(
                                name = item.name,
                                description = item.description,
                                costPoints = item.costPoints,
                                owned = owned,
                                equipped = equipped,
                                canAfford = currentPts >= item.costPoints,
                                preview = {
                                    SimpleManabyAvatar(
                                        skinId = item.id,
                                        animId = equippedAnim,
                                        size = 48.dp
                                    )
                                },
                                onClick = {
                                    viewModel.purchaseOrEquipItem(ShopCategory.SKIN, item.id, item.name, item.costPoints)
                                }
                            )
                        }
                    }
                    ShopCategory.BACKGROUND -> {
                        items(ProfileCatalog.backgrounds.size) { idx ->
                            val item = ProfileCatalog.backgrounds[idx]
                            val owned = ProfileCatalog.isOwned(item.id, item.costPoints, ownedItems)
                            val equipped = equippedBg == item.id
                            ShopItemRow(
                                name = item.name,
                                description = item.description,
                                costPoints = item.costPoints,
                                owned = owned,
                                equipped = equipped,
                                canAfford = currentPts >= item.costPoints,
                                preview = {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Brush.linearGradient(listOf(item.startColor, item.endColor)))
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                                    )
                                },
                                onClick = {
                                    viewModel.purchaseOrEquipItem(ShopCategory.BACKGROUND, item.id, item.name, item.costPoints)
                                }
                            )
                        }
                    }
                    ShopCategory.EMOTE -> {
                        items(ProfileCatalog.emotes.size) { idx ->
                            val item = ProfileCatalog.emotes[idx]
                            val owned = ProfileCatalog.isOwned(item.id, item.costPoints, ownedItems)
                            val equipped = equippedEmote == item.id
                            ShopItemRow(
                                name = item.name,
                                description = item.tagline,
                                costPoints = item.costPoints,
                                owned = owned,
                                equipped = equipped,
                                canAfford = currentPts >= item.costPoints,
                                preview = {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(item.symbol, fontSize = 24.sp)
                                    }
                                },
                                onClick = {
                                    viewModel.purchaseOrEquipItem(ShopCategory.EMOTE, item.id, item.name, item.costPoints)
                                }
                            )
                        }
                    }
                    ShopCategory.ANIMATION -> {
                        items(ProfileCatalog.animations.size) { idx ->
                            val item = ProfileCatalog.animations[idx]
                            val owned = ProfileCatalog.isOwned(item.id, item.costPoints, ownedItems)
                            val equipped = equippedAnim == item.id
                            ShopItemRow(
                                name = item.name,
                                description = item.description,
                                costPoints = item.costPoints,
                                owned = owned,
                                equipped = equipped,
                                canAfford = currentPts >= item.costPoints,
                                preview = {
                                    SimpleManabyAvatar(
                                        skinId = equippedSkin,
                                        animId = item.id,
                                        size = 48.dp
                                    )
                                },
                                onClick = {
                                    viewModel.purchaseOrEquipItem(ShopCategory.ANIMATION, item.id, item.name, item.costPoints)
                                }
                            )
                        }
                    }
                }
            } else {
                friendsSectionItems(
                    viewModel = viewModel,
                    following = following,
                    followers = followers
                )
            }
        }
    }
}

@Composable
private fun ShopItemRow(
    name: String,
    description: String,
    costPoints: Long,
    owned: Boolean,
    equipped: Boolean,
    canAfford: Boolean,
    preview: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (equipped) {
                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                } else Modifier
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            preview()
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onClick,
                enabled = !equipped && (owned || canAfford),
                shape = RoundedCornerShape(12.dp),
                colors = when {
                    equipped -> ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        disabledContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        disabledContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    owned -> ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                    else -> ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD97706),
                        contentColor = Color.White
                    )
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                when {
                    equipped -> {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("装備中", style = MaterialTheme.typography.labelMedium)
                    }
                    owned -> Text("装備する", style = MaterialTheme.typography.labelMedium)
                    else -> Text("${costPoints}pt", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily))
                }
            }
        }
    }
}
