package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FollowerRecord
import com.example.data.FollowingRecord
import com.example.data.PublicProfile
import com.example.ui.components.CustomizedProfileCard
import com.example.ui.components.EmptyStateCard
import com.example.viewmodel.ManabyViewModel

fun LazyListScope.friendsSectionItems(
    viewModel: ManabyViewModel,
    following: List<FollowingRecord>,
    followers: List<FollowerRecord>
) {
    val followingIds = following.map { it.targetUid }.toSet()
    val followerIds = followers.map { it.followerUid }.toSet()

    item(key = "friend_search_card") {
        val searchResult by viewModel.searchResult.collectAsStateWithLifecycle()
        val searchMessage by viewModel.searchMessage.collectAsStateWithLifecycle()
        val isSearching by viewModel.isSearchingFriend.collectAsStateWithLifecycle()
        var codeInput by remember { mutableStateOf("") }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("フレンドコードで探す", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = {
                            codeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12)
                            if (codeInput.isEmpty()) viewModel.clearFriendSearch()
                        },
                        placeholder = { Text("例：MNB4K2") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("friend_code_input")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { viewModel.searchFriendByCode(codeInput) },
                        enabled = !isSearching && codeInput.length >= 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("friend_search_button")
                    ) {
                        if (isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = "検索")
                        }
                    }
                }
                if (searchMessage != null) {
                    Text(
                        text = searchMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val found = searchResult
                if (found != null) {
                    val alreadyFollowing = found.userId in followingIds
                    val isMutual = alreadyFollowing && found.userId in followerIds
                    FriendProfileItemCard(
                        profile = found,
                        isFollowing = alreadyFollowing,
                        isMutual = isMutual,
                        onFollow = { viewModel.followUser(found) },
                        onUnfollow = { viewModel.unfollowUser(found.userId, found.displayName) }
                    )
                }
            }
        }
    }

    item(key = "following_header") {
        val followedProfiles by viewModel.followedProfiles.collectAsStateWithLifecycle()
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("フォロー中（${following.size}）", style = MaterialTheme.typography.titleMedium)
            if (following.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.People,
                    title = "まだフォロー中のフレンドがいません",
                    message = "フレンドコード検索や下のおすすめからフォローして、お互いの連続記録を応援しよう！"
                )
            } else {
                val mapByUid = followedProfiles.associateBy { it.userId }
                following.forEach { rec ->
                    val pub = mapByUid[rec.targetUid]
                    if (pub != null) {
                        FriendProfileItemCard(
                            profile = pub,
                            isFollowing = true,
                            isMutual = rec.targetUid in followerIds,
                            onFollow = {},
                            onUnfollow = { viewModel.unfollowUser(rec.targetUid, rec.displayName) }
                        )
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(rec.displayName.ifBlank { "まなび生" }, style = MaterialTheme.typography.titleMedium)
                                    if (rec.friendCode.isNotBlank()) {
                                        Text("ID: ${rec.friendCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { viewModel.unfollowUser(rec.targetUid, rec.displayName) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("解除")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (followers.isNotEmpty()) {
        item(key = "followers_header") {
            Text("フォロワー（${followers.size}）", style = MaterialTheme.typography.titleMedium)
        }
        items(followers, key = { "follower_${it.followerUid}" }) { f ->
            val mutual = f.followerUid in followingIds
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(f.displayName.ifBlank { "まなび生" }, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (mutual) "相互フレンド" else "あなたをフォロー中",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (mutual) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    item(key = "discover_header") {
        val discover by viewModel.discoverProfiles.collectAsStateWithLifecycle()
        val unfollowed = remember(discover, followingIds) {
            discover.filter { it.userId !in followingIds }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("みんなの学習プロフィール", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { viewModel.refreshDiscoverProfiles() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "更新")
                }
            }
            if (unfollowed.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "フレンドコードを共有すると、ここに他の学習者のプロフィールが表示されます。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                unfollowed.forEach { pub ->
                    FriendProfileItemCard(
                        profile = pub,
                        isFollowing = false,
                        isMutual = false,
                        onFollow = { viewModel.followUser(pub) },
                        onUnfollow = {}
                    )
                }
            }
        }
    }
}

@Composable
private fun FriendProfileItemCard(
    profile: PublicProfile,
    isFollowing: Boolean,
    isMutual: Boolean,
    onFollow: () -> Unit,
    onUnfollow: () -> Unit
) {
    CustomizedProfileCard(
        displayName = if (isMutual) "${profile.displayName}  🤝" else profile.displayName,
        bio = profile.bio,
        friendCode = profile.friendCode,
        skinId = profile.equippedSkin,
        bgId = profile.equippedBg,
        emoteId = profile.equippedEmote,
        animId = profile.equippedAnim,
        todayMinutes = profile.todayMinutes,
        streakDays = profile.streakDays,
        trailing = {
            if (isFollowing) {
                OutlinedButton(
                    onClick = onUnfollow,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("フォロー中", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }
            } else {
                Button(
                    onClick = onFollow,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("フォロー", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    )
}
