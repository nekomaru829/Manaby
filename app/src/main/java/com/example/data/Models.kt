package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Streaming(val partialText: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

enum class ReviewStatus(val wireValue: String, val label: String) {
    NEEDS_REVIEW("NEEDS_REVIEW", "要復習"),
    MASTERED("MASTERED", "クリア");

    companion object {
        fun fromRaw(raw: String?): ReviewStatus =
            entries.firstOrNull { it.wireValue == raw } ?: NEEDS_REVIEW
    }
}

enum class DiaryMood(val wireValue: String, val label: String, val shortHint: String) {
    GREAT("GREAT", "絶好調", "バッチリ！"),
    GOOD("GOOD", "いい感じ", "順調"),
    OKAY("OKAY", "ぼちぼち", "一歩ずつ"),
    TIRED("TIRED", "つかれた", "お疲れさま");

    companion object {
        fun fromRaw(raw: String?): DiaryMood =
            entries.firstOrNull { it.wireValue == raw } ?: GOOD
    }
}

enum class HintMode(val label: String, val description: String) {
    HINT("過程ヒント", "答えを言わず一歩ずつヒント"),
    QUIZ("確認クイズ", "考えられているかAIが質問"),
    WEAKNESS("弱点まとめ", "間違いやすいポイントを整理"),
    PLAN("時間配分", "今月の目標と時間配分を相談")
}

object StudySubjects {
    val all = listOf("数学", "英語", "国語", "理科", "社会", "情報")
    val checklistCategories = listOf("教科書・ノート", "提出物", "筆記用具", "その他")
    val checklistPresets = listOf(
        "生徒手帳" to "その他",
        "体育着" to "その他",
        "充電器" to "その他",
        "関数電卓" to "筆記用具",
        "数学のワーク" to "提出物",
        "単語帳" to "教科書・ノート",
        "赤シート" to "筆記用具",
        "水筒" to "その他"
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "まなび生",
    val dailyGoalMinutes: Long = 60L,
    val totalStudyMinutes: Long = 0L,
    val points: Long = 0L,
    val streakDays: Long = 0L,
    val highScore: Long = 0L,
    val alertSoundEnabled: Boolean = true,
    val alertVibrateEnabled: Boolean = true,
    val reminderHour: Long = 21L,
    val reminderMinute: Long = 30L,
    val lastStudyDate: String = "",
    val friendCode: String = "",
    val bio: String = "",
    val equippedSkin: String = ProfileCatalog.DEFAULT_SKIN,
    val equippedBg: String = ProfileCatalog.DEFAULT_BG,
    val equippedEmote: String = ProfileCatalog.DEFAULT_EMOTE,
    val equippedAnim: String = ProfileCatalog.DEFAULT_ANIM,
    val ownedItems: List<String> = ProfileCatalog.defaultOwnedItems,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val friendCode: String = "",
    val displayName: String = "まなび生",
    val bio: String = "",
    val equippedSkin: String = ProfileCatalog.DEFAULT_SKIN,
    val equippedBg: String = ProfileCatalog.DEFAULT_BG,
    val equippedEmote: String = ProfileCatalog.DEFAULT_EMOTE,
    val equippedAnim: String = ProfileCatalog.DEFAULT_ANIM,
    val todayMinutes: Long = 0L,
    val totalMinutes: Long = 0L,
    val streakDays: Long = 0L,
    val highScore: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowingRecord(
    @DocumentId val id: String = "",
    val targetUid: String = "",
    val displayName: String = "",
    val friendCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowerRecord(
    @DocumentId val id: String = "",
    val followerUid: String = "",
    val displayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudySession(
    @DocumentId val id: String = "",
    val subject: String = "数学",
    val durationMinutes: Long = 0L,
    val earnedPoints: Long = 0L,
    val note: String = "",
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReviewItem(
    @DocumentId val id: String = "",
    val subject: String = "数学",
    val question: String = "",
    val choices: List<String> = emptyList(),
    val answerIndex: Long = -1L,
    val explanation: String = "",
    val mistakePoint: String = "",
    val hint: String = "",
    val status: String = ReviewStatus.NEEDS_REVIEW.wireValue,
    val wrongCount: Long = 0L,
    val correctCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: ReviewStatus get() = ReviewStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ChecklistItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "教科書・ノート",
    val checked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DiaryEntry(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val content: String = "",
    val tomorrowGoalMinutes: Long = 60L,
    val mood: String = DiaryMood.GOOD.wireValue,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedMood: DiaryMood get() = DiaryMood.fromRaw(mood)
}

@Keep
@IgnoreExtraProperties
data class RoomScoreEntry(
    val displayName: String = "",
    val todayMinutes: Long = 0L,
    val weeklyMinutes: Long = 0L,
    val totalMinutes: Long = 0L,
    val points: Long = 0L,
    val lastDateKey: String = ""
)

@Keep
@IgnoreExtraProperties
data class StudyRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val roomName: String = "",
    val hostUid: String = "",
    val memberUids: List<String> = emptyList(),
    val memberScores: Map<String, RoomScoreEntry> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ChatMessage(
    val id: String,
    val isFromUser: Boolean,
    val text: String,
    val mode: HintMode = HintMode.HINT,
    val hasImage: Boolean = false
)

data class GeneratedReviewDraft(
    val subject: String,
    val question: String,
    val choices: List<String>,
    val answerIndex: Int,
    val explanation: String,
    val mistakePoint: String,
    val hint: String
)

data class NoteAnalysisResult(
    val weakPointsSummary: String,
    val questions: List<GeneratedReviewDraft>
)

data class TomorrowSuggestion(
    val goalMinutes: Int,
    val reason: String,
    val monthlyFocus: String
)

data class GameQuestion(
    val subject: String,
    val question: String,
    val choices: List<String>,
    val answerIndex: Int,
    val explanation: String,
    val mistakePoint: String = "",
    val hint: String = ""
)

data class DayStudyBar(
    val dateKey: String,
    val label: String,
    val minutes: Long
)
