package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SavedFriend

private data class ComparisonEntry(
    val id: String,
    val nickname: String,
    val todayMinutes: Int,
    val weeklyMinutes: Int,
    val isMe: Boolean
)

@Composable
fun FriendComparisonList(
    myNickname: String,
    myTodayMinutes: Int,
    myWeeklyMinutes: Int,
    friends: List<SavedFriend>,
    onRemoveFriend: ((code: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val entries = remember(myNickname, myTodayMinutes, myWeeklyMinutes, friends) {
        val me = ComparisonEntry(
            id = "__me__",
            nickname = myNickname.ifBlank { "ユーザー" },
            todayMinutes = myTodayMinutes,
            weeklyMinutes = myWeeklyMinutes,
            isMe = true
        )
        val friendEntries = friends.map { f ->
            ComparisonEntry(
                id = f.code,
                nickname = f.nickname,
                todayMinutes = f.todayMinutes,
                weeklyMinutes = f.weeklyMinutes,
                isMe = false
            )
        }
        (listOf(me) + friendEntries).sortedWith(
            compareByDescending<ComparisonEntry> { it.todayMinutes }
                .thenByDescending { it.weeklyMinutes }
        )
    }

    val maxToday = remember(entries) {
        (entries.maxOfOrNull { it.todayMinutes } ?: 0).coerceAtLeast(30)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        entries.forEachIndexed { index, entry ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${index + 1}. ${entry.nickname}${if (entry.isMe) "（あなた）" else ""}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (entry.isMe) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (entry.isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "今日 ${entry.todayMinutes}分 ・ 週 ${entry.weeklyMinutes}分",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (entry.todayMinutes.toFloat() / maxToday.toFloat()).coerceIn(0f, 1f) },
                        color = if (entry.isMe) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }

                if (!entry.isMe && onRemoveFriend != null) {
                    IconButton(onClick = { onRemoveFriend(entry.id) }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "${entry.nickname}を削除",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
