package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiTaskState
import com.example.data.ChatMessage
import com.example.data.ChecklistItem
import com.example.data.DayStudyBar
import com.example.data.DiaryEntry
import com.example.data.DiaryMood
import com.example.data.FollowerRecord
import com.example.data.FollowingRecord
import com.example.data.GameQuestion
import com.example.data.HintMode
import com.example.data.ManabyAiRepository
import com.example.data.ManabyRepository
import com.example.data.NoteAnalysisResult
import com.example.data.ProfileCatalog
import com.example.data.PublicProfile
import com.example.data.ReviewItem
import com.example.data.ReviewStatus
import com.example.data.ShopCategory
import com.example.data.StudyRoom
import com.example.data.StudySession
import com.example.data.TomorrowSuggestion
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.util.DateKeyUtil
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "ManabyVM"
private const val STOP_TIMEOUT_MS = 5000L
const val GAME_ENTRY_COST_POINTS = 10L

data class GameSessionState(
    val active: Boolean = false,
    val subject: String = "数学",
    val questions: List<GameQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val score: Int = 0,
    val combo: Int = 0,
    val remainingSeconds: Int = 60,
    val selectedChoice: Int? = null,
    val finished: Boolean = false
)

class ManabyViewModel(
    private val repository: ManabyRepository,
    private val aiRepository: ManabyAiRepository,
    val currentUserId: String,
    defaultDisplayName: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(root.message ?: "${label}の読み込みに失敗しました。"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).toUiState("プロフィール")

    val sessionsState: StateFlow<UiState<List<StudySession>>> =
        repository.observeSessions(currentUserId).toUiState("勉強記録")

    val reviewItemsState: StateFlow<UiState<List<ReviewItem>>> =
        repository.observeReviewItems(currentUserId).toUiState("復習問題")

    val checklistState: StateFlow<UiState<List<ChecklistItem>>> =
        repository.observeChecklist(currentUserId).toUiState("持ち物リスト")

    val diariesState: StateFlow<UiState<List<DiaryEntry>>> =
        repository.observeDiaries(currentUserId).toUiState("日記")

    val studyRoomsState: StateFlow<UiState<List<StudyRoom>>> =
        repository.observeStudyRooms(currentUserId).toUiState("バトル部屋")

    val followingState: StateFlow<UiState<List<FollowingRecord>>> =
        repository.observeFollowing(currentUserId).toUiState("フォロー中")

    val followersState: StateFlow<UiState<List<FollowerRecord>>> =
        repository.observeFollowers(currentUserId).toUiState("フォロワー")

    // Discover & Friend Profile Cards
    private val _discoverProfiles = MutableStateFlow<List<PublicProfile>>(emptyList())
    val discoverProfiles: StateFlow<List<PublicProfile>> = _discoverProfiles.asStateFlow()

    private val _followedProfiles = MutableStateFlow<List<PublicProfile>>(emptyList())
    val followedProfiles: StateFlow<List<PublicProfile>> = _followedProfiles.asStateFlow()

    private val _searchResult = MutableStateFlow<PublicProfile?>(null)
    val searchResult: StateFlow<PublicProfile?> = _searchResult.asStateFlow()

    private val _searchMessage = MutableStateFlow<String?>(null)
    val searchMessage: StateFlow<String?> = _searchMessage.asStateFlow()

    private val _isSearchingFriend = MutableStateFlow(false)
    val isSearchingFriend: StateFlow<Boolean> = _isSearchingFriend.asStateFlow()

    // Transient feedback snackbar / toast message
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    // Live Study Timer
    private val _selectedSubject = MutableStateFlow("数学")
    val selectedSubject: StateFlow<String> = _selectedSubject.asStateFlow()

    private val _timerRunning = MutableStateFlow(false)
    val timerRunning: StateFlow<Boolean> = _timerRunning.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0L)
    val elapsedSeconds: StateFlow<Long> = _elapsedSeconds.asStateFlow()

    private var timerJob: Job? = null

    // Post-study checklist dialog trigger
    private val _showPostStudyDialog = MutableStateFlow(false)
    val showPostStudyDialog: StateFlow<Boolean> = _showPostStudyDialog.asStateFlow()

    private val _lastEarnedPoints = MutableStateFlow(0L)
    val lastEarnedPoints: StateFlow<Long> = _lastEarnedPoints.asStateFlow()

    // AI States
    private val _cheeringState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val cheeringState: StateFlow<AiTaskState<String>> = _cheeringState.asStateFlow()

    private val _suggestionState = MutableStateFlow<AiTaskState<TomorrowSuggestion>>(AiTaskState.Idle)
    val suggestionState: StateFlow<AiTaskState<TomorrowSuggestion>> = _suggestionState.asStateFlow()

    // Hint Buddy Chat
    private val _hintMode = MutableStateFlow(HintMode.HINT)
    val hintMode: StateFlow<HintMode> = _hintMode.asStateFlow()

    private val _chatMessages = MutableStateFlow(
        listOf(
            ChatMessage(
                id = "welcome",
                isFromUser = false,
                text = "こんにちは！マナビィだよ。いきなり答えは言わずに、ちょうどいいヒントや過程で一緒に考えていこう！わからない問題やノート写真があったら送ってね。",
                mode = HintMode.HINT
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _buddyStreamState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val buddyStreamState: StateFlow<AiTaskState<String>> = _buddyStreamState.asStateFlow()

    // Note Photo Analysis
    private val _noteAnalysisState = MutableStateFlow<AiTaskState<NoteAnalysisResult>>(AiTaskState.Idle)
    val noteAnalysisState: StateFlow<AiTaskState<NoteAnalysisResult>> = _noteAnalysisState.asStateFlow()

    // Mini Game
    private val _gameState = MutableStateFlow(GameSessionState())
    val gameState: StateFlow<GameSessionState> = _gameState.asStateFlow()

    private val _gameLoadState = MutableStateFlow<AiTaskState<Unit>>(AiTaskState.Idle)
    val gameLoadState: StateFlow<AiTaskState<Unit>> = _gameLoadState.asStateFlow()

    private var gameTimerJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(defaultDisplayName)
        }
    }

    fun selectSubject(subject: String) {
        _selectedSubject.value = subject
    }

    fun setHintMode(mode: HintMode) {
        _hintMode.value = mode
    }

    fun dismissPostStudyDialog() {
        _showPostStudyDialog.value = false
    }

    // --- Timer ---
    fun toggleTimer() {
        if (_timerRunning.value) {
            _timerRunning.value = false
            timerJob?.cancel()
            timerJob = null
        } else {
            _timerRunning.value = true
            timerJob = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    _elapsedSeconds.value += 1L
                }
            }
        }
    }

    fun resetTimer() {
        _timerRunning.value = false
        timerJob?.cancel()
        timerJob = null
        _elapsedSeconds.value = 0L
    }

    fun finishTimerAndSave(note: String = "", onSaved: (earnedPoints: Long) -> Unit = {}) {
        val secs = _elapsedSeconds.value
        val mins = ((secs + 59L) / 60L).coerceAtLeast(1L).toInt()
        resetTimer()
        saveStudySession(_selectedSubject.value, mins, note, onSaved)
    }

    fun saveStudySession(
        subject: String,
        durationMinutes: Int,
        note: String,
        onSaved: (earnedPoints: Long) -> Unit = {}
    ) {
        val profile = (profileState.value as? UiState.Success)?.data
        val sessions = (sessionsState.value as? UiState.Success)?.data.orEmpty()
        val rooms = (studyRoomsState.value as? UiState.Success)?.data.orEmpty()
        val todayKey = DateKeyUtil.todayKey()
        val recentKeys = DateKeyUtil.recentSevenDayBuckets().map { it.first }.toSet()
        val todayMins = sessions.filter { it.dateKey == todayKey }.sumOf { it.durationMinutes }
        val weeklyMins = sessions.filter { it.dateKey in recentKeys }.sumOf { it.durationMinutes }

        viewModelScope.launch {
            val result = repository.logStudySession(
                subject = subject,
                durationMinutes = durationMinutes,
                note = note,
                currentProfile = profile,
                todaySessionsMinutes = todayMins,
                weeklySessionsMinutes = weeklyMins,
                joinedRooms = rooms
            )
            result.onSuccess { pts ->
                _lastEarnedPoints.value = pts
                _showPostStudyDialog.value = true
                _toastMessage.value = "${durationMinutes}分を記録！+${pts}ptゲット！"
                syncPublicProfileNow()
                onSaved(pts)
                refreshCheeringMessage()
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "勉強記録の保存に失敗しました。"
            }
        }
    }

    // --- AI Cheering & Tomorrow Suggestion ---
    fun refreshCheeringMessage() {
        val profile = (profileState.value as? UiState.Success)?.data
        val sessions = (sessionsState.value as? UiState.Success)?.data.orEmpty()
        val reviews = (reviewItemsState.value as? UiState.Success)?.data.orEmpty()
        val todayKey = DateKeyUtil.todayKey()
        val todayMins = sessions.filter { it.dateKey == todayKey }.sumOf { it.durationMinutes }
        val needsReview = reviews.count { it.parsedStatus == ReviewStatus.NEEDS_REVIEW }

        viewModelScope.launch {
            _cheeringState.value = AiTaskState.Loading
            try {
                val msg = aiRepository.generateCheeringMessage(
                    displayName = profile?.displayName ?: "まなび生",
                    todayMinutes = todayMins,
                    dailyGoalMinutes = profile?.dailyGoalMinutes ?: 60L,
                    streakDays = profile?.streakDays ?: 0L,
                    needsReviewCount = needsReview
                )
                if (msg.isNotBlank()) {
                    _cheeringState.value = AiTaskState.Success(msg)
                } else {
                    _cheeringState.value = AiTaskState.Error("応援メッセージが空でした。")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Cheering timed out", e)
                _cheeringState.value = AiTaskState.Error("タイムアウトしました。もう一度お試しください。")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Cheering failed", e)
                _cheeringState.value = AiTaskState.Error(e.localizedMessage ?: "AIメッセージの取得に失敗しました。")
            }
        }
    }

    fun requestTomorrowSuggestion() {
        val profile = (profileState.value as? UiState.Success)?.data
        val sessions = (sessionsState.value as? UiState.Success)?.data.orEmpty()
        val reviews = (reviewItemsState.value as? UiState.Success)?.data.orEmpty()
        val todayKey = DateKeyUtil.todayKey()
        val recentKeys = DateKeyUtil.recentSevenDayBuckets().map { it.first }.toSet()
        val todayMins = sessions.filter { it.dateKey == todayKey }.sumOf { it.durationMinutes }
        val weeklyAvg = sessions.filter { it.dateKey in recentKeys }.sumOf { it.durationMinutes } / 7L
        val needsReview = reviews.count { it.parsedStatus == ReviewStatus.NEEDS_REVIEW }
        val subjects = sessions.take(10).map { it.subject }.distinct()

        viewModelScope.launch {
            _suggestionState.value = AiTaskState.Loading
            try {
                val suggestion = aiRepository.generateTomorrowSuggestion(
                    todayMinutes = todayMins,
                    weeklyAverageMinutes = weeklyAvg,
                    currentGoalMinutes = profile?.dailyGoalMinutes ?: 60L,
                    needsReviewCount = needsReview,
                    subjectsStudied = subjects
                )
                _suggestionState.value = AiTaskState.Success(suggestion)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Suggestion timed out", e)
                _suggestionState.value = AiTaskState.Error("タイムアウトしました。もう一度お試しください。")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Suggestion failed", e)
                _suggestionState.value = AiTaskState.Error(e.localizedMessage ?: "目標提案の取得に失敗しました。")
            }
        }
    }

    // --- Hint Buddy Chat ---
    fun sendBuddyMessage(text: String, image: Bitmap? = null) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && image == null) return
        val mode = _hintMode.value
        val displayPrompt = trimmed.ifEmpty { "添付した写真の問題にヒントをください。" }
        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            isFromUser = true,
            text = displayPrompt,
            mode = mode,
            hasImage = image != null
        )
        val historySnapshot = _chatMessages.value
        _chatMessages.value = historySnapshot + userMsg

        val weakPoints = (reviewItemsState.value as? UiState.Success)?.data.orEmpty()
            .filter { it.parsedStatus == ReviewStatus.NEEDS_REVIEW || it.wrongCount > 0 }
            .take(8)
            .joinToString("\n") { "- [${it.subject}] ${it.mistakePoint.ifBlank { it.question.take(40) }}" }

        viewModelScope.launch {
            _buddyStreamState.value = AiTaskState.Loading
            try {
                val fullReply = aiRepository.streamBuddyReply(
                    historyMessages = historySnapshot,
                    userMessage = displayPrompt,
                    mode = mode,
                    attachedImage = image,
                    weakPointsContext = weakPoints,
                    onPartial = { partial ->
                        _buddyStreamState.value = AiTaskState.Streaming(partial)
                    }
                )
                if (fullReply.isNotBlank()) {
                    _chatMessages.value = _chatMessages.value + ChatMessage(
                        id = UUID.randomUUID().toString(),
                        isFromUser = false,
                        text = fullReply.trim(),
                        mode = mode
                    )
                    _buddyStreamState.value = AiTaskState.Idle
                } else {
                    _buddyStreamState.value = AiTaskState.Error("回答が空でした。もう一度お試しください。")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Buddy stream timeout", e)
                _buddyStreamState.value = AiTaskState.Error("AI応答がタイムアウトしました。")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Buddy stream error", e)
                _buddyStreamState.value = AiTaskState.Error(e.localizedMessage ?: "AIとの通信に失敗しました。")
            }
        }
    }

    fun clearBuddyError() {
        if (_buddyStreamState.value is AiTaskState.Error) {
            _buddyStreamState.value = AiTaskState.Idle
        }
    }

    fun saveChatTipAsReview(subject: String, tipText: String) {
        viewModelScope.launch {
            val draft = com.example.data.GeneratedReviewDraft(
                subject = subject,
                question = tipText.take(160),
                choices = emptyList(),
                answerIndex = -1,
                explanation = tipText.take(750),
                mistakePoint = "ヒントAIとのやり取りから保存",
                hint = "最初の1ステップを思い出してみよう！"
            )
            repository.addReviewItem(draft)
                .onSuccess { _toastMessage.value = "復習リストに保存しました！" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "保存に失敗しました。" }
        }
    }

    // --- Notebook Photo -> Review Questions ---
    fun analyzeNoteForReview(subject: String, noteText: String, image: Bitmap?) {
        if (noteText.isBlank() && image == null) {
            _toastMessage.value = "ノート写真を添付するか、間違えた内容を入力してください。"
            return
        }
        viewModelScope.launch {
            _noteAnalysisState.value = AiTaskState.Loading
            try {
                val result = aiRepository.generateReviewFromNote(subject, noteText, image)
                if (result.questions.isEmpty()) {
                    _noteAnalysisState.value = AiTaskState.Error("問題を作成できませんでした。別の角度の写真やメモをお試しください。")
                    return@launch
                }
                _noteAnalysisState.value = AiTaskState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Note analysis timeout", e)
                _noteAnalysisState.value = AiTaskState.Error("解析がタイムアウトしました。もう一度お試しください。")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Note analysis failed", e)
                _noteAnalysisState.value = AiTaskState.Error(e.localizedMessage ?: "ノート解析に失敗しました。")
            }
        }
    }

    fun saveGeneratedReviews(result: NoteAnalysisResult) {
        viewModelScope.launch {
            var successCount = 0
            result.questions.forEach { draft ->
                if (repository.addReviewItem(draft).isSuccess) successCount++
            }
            _noteAnalysisState.value = AiTaskState.Idle
            _toastMessage.value = "${successCount}問を復習リストに追加しました！"
        }
    }

    fun clearNoteAnalysis() {
        _noteAnalysisState.value = AiTaskState.Idle
    }

    fun answerReviewItem(item: ReviewItem, isCorrect: Boolean) {
        val profile = (profileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            repository.recordReviewAnswer(item, isCorrect)
                .onSuccess {
                    if (isCorrect) {
                        val nextPts = ((profile?.points ?: 0L) + 5L).coerceAtMost(1_000_000L)
                        repository.updateProfileFields(mapOf("points" to nextPts))
                        _toastMessage.value = "正解！クリア +5pt！"
                    } else {
                        _toastMessage.value = "要復習に残しました。間違いポイントをチェックしよう！"
                    }
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "記録に失敗しました。" }
        }
    }

    fun deleteReviewItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteReviewItem(itemId)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "削除に失敗しました。" }
        }
    }

    // --- Checklist ---
    fun addChecklistItem(title: String, category: String) {
        viewModelScope.launch {
            repository.addChecklistItem(title, category)
                .onSuccess { _toastMessage.value = "「${title.trim()}」を追加しました" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "追加に失敗しました。" }
        }
    }

    fun toggleChecklistItem(item: ChecklistItem) {
        viewModelScope.launch {
            repository.toggleChecklistItem(item.id, !item.checked)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "更新に失敗しました。" }
        }
    }

    fun resetChecklistChecks(items: List<ChecklistItem>) {
        viewModelScope.launch {
            repository.resetAllChecklistChecks(items)
                .onSuccess { _toastMessage.value = "明日の確認用にリセットしました" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "リセットに失敗しました。" }
        }
    }

    fun deleteChecklistItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteChecklistItem(itemId)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "削除に失敗しました。" }
        }
    }

    // --- Diary & Profile Settings ---
    fun saveDiary(content: String, tomorrowGoalMinutes: Int, mood: DiaryMood) {
        viewModelScope.launch {
            repository.saveDiary(DateKeyUtil.todayKey(), content, tomorrowGoalMinutes, mood)
                .onSuccess { _toastMessage.value = "日記と明日の目標(${tomorrowGoalMinutes}分)を保存しました！" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "保存に失敗しました。" }
        }
    }

    fun updateDisplayName(name: String) {
        val safe = name.trim().take(40)
        if (safe.isEmpty()) return
        viewModelScope.launch {
            repository.updateProfileFields(mapOf("displayName" to safe))
                .onSuccess {
                    _toastMessage.value = "ニックネームを「$safe」に更新しました"
                    syncPublicProfileNow(overrideName = safe)
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "更新に失敗しました。" }
        }
    }

    fun updateBio(bio: String) {
        val safe = bio.trim().take(80)
        viewModelScope.launch {
            repository.updateProfileFields(mapOf("bio" to safe))
                .onSuccess {
                    _toastMessage.value = "ひとことプロフィールを更新しました"
                    syncPublicProfileNow(overrideBio = safe)
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "更新に失敗しました。" }
        }
    }

    // --- Profile Customization & Point Shop ---
    fun purchaseOrEquipItem(category: ShopCategory, itemId: String, itemName: String, costPoints: Long) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val owned = ProfileCatalog.isOwned(itemId, costPoints, profile.ownedItems)
        val fieldKey = when (category) {
            ShopCategory.SKIN -> "equippedSkin"
            ShopCategory.BACKGROUND -> "equippedBg"
            ShopCategory.EMOTE -> "equippedEmote"
            ShopCategory.ANIMATION -> "equippedAnim"
        }

        if (owned) {
            viewModelScope.launch {
                repository.updateProfileFields(mapOf(fieldKey to itemId))
                    .onSuccess {
                        _toastMessage.value = "「$itemName」を装備しました！"
                        syncPublicProfileNow(overrideEquipped = fieldKey to itemId)
                    }
                    .onFailure { _toastMessage.value = it.localizedMessage ?: "装備に失敗しました。" }
            }
            return
        }

        if (profile.points < costPoints) {
            _toastMessage.value = "ポイントが足りません（必要: ${costPoints}pt / 現在: ${profile.points}pt）"
            return
        }

        viewModelScope.launch {
            val nextPoints = (profile.points - costPoints).coerceAtLeast(0L)
            val nextOwned = (profile.ownedItems + ProfileCatalog.defaultOwnedItems + itemId).distinct().take(100)
            repository.updateProfileFields(
                mapOf(
                    "points" to nextPoints,
                    "ownedItems" to nextOwned,
                    fieldKey to itemId
                )
            ).onSuccess {
                _toastMessage.value = "「$itemName」を購入して装備しました！（-${costPoints}pt）"
                syncPublicProfileNow(overrideEquipped = fieldKey to itemId)
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "購入に失敗しました。"
            }
        }
    }

    fun syncPublicProfileNow(
        overrideName: String? = null,
        overrideBio: String? = null,
        overrideEquipped: Pair<String, String>? = null
    ) {
        val base = (profileState.value as? UiState.Success)?.data ?: return
        val sessions = (sessionsState.value as? UiState.Success)?.data.orEmpty()
        val todayKey = DateKeyUtil.todayKey()
        val todayMins = sessions.filter { it.dateKey == todayKey }.sumOf { it.durationMinutes }
        val updated = base.copy(
            displayName = overrideName ?: base.displayName,
            bio = overrideBio ?: base.bio,
            equippedSkin = if (overrideEquipped?.first == "equippedSkin") overrideEquipped.second else base.equippedSkin,
            equippedBg = if (overrideEquipped?.first == "equippedBg") overrideEquipped.second else base.equippedBg,
            equippedEmote = if (overrideEquipped?.first == "equippedEmote") overrideEquipped.second else base.equippedEmote,
            equippedAnim = if (overrideEquipped?.first == "equippedAnim") overrideEquipped.second else base.equippedAnim
        )
        viewModelScope.launch {
            repository.syncPublicProfile(updated, todayMins)
        }
    }

    // --- Friends / Follow ---
    fun refreshDiscoverProfiles() {
        viewModelScope.launch {
            repository.fetchDiscoverProfiles(currentUserId)
                .onSuccess { _discoverProfiles.value = it }
        }
    }

    fun refreshFollowedProfiles(followingIds: List<String>) {
        viewModelScope.launch {
            _followedProfiles.value = repository.fetchPublicProfilesByIds(followingIds)
        }
    }

    fun searchFriendByCode(rawCode: String) {
        val trimmed = rawCode.trim()
        if (trimmed.isEmpty()) {
            _searchResult.value = null
            _searchMessage.value = "フレンドコードを入力してください。"
            return
        }
        viewModelScope.launch {
            _isSearchingFriend.value = true
            _searchMessage.value = null
            repository.findPublicProfileByCode(trimmed)
                .onSuccess { found ->
                    if (found == null) {
                        _searchResult.value = null
                        _searchMessage.value = "コード「${trimmed.uppercase()}」のユーザーが見つかりませんでした。"
                    } else if (found.userId == currentUserId) {
                        _searchResult.value = null
                        _searchMessage.value = "これはあなた自身のフレンドコードです。"
                    } else {
                        _searchResult.value = found
                    }
                }
                .onFailure {
                    _searchResult.value = null
                    _searchMessage.value = it.localizedMessage ?: "検索に失敗しました。"
                }
            _isSearchingFriend.value = false
        }
    }

    fun clearFriendSearch() {
        _searchResult.value = null
        _searchMessage.value = null
    }

    fun followUser(target: PublicProfile) {
        val myName = (profileState.value as? UiState.Success)?.data?.displayName ?: "まなび生"
        viewModelScope.launch {
            repository.followUser(target, myName)
                .onSuccess {
                    _toastMessage.value = "${target.displayName}さんをフォローしました！"
                    refreshDiscoverProfiles()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "フォローに失敗しました。" }
        }
    }

    fun unfollowUser(targetUid: String, targetName: String) {
        viewModelScope.launch {
            repository.unfollowUser(targetUid)
                .onSuccess { _toastMessage.value = "${targetName}さんのフォローを解除しました" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "フォロー解除に失敗しました。" }
        }
    }

    fun updateAlertSettings(soundEnabled: Boolean, vibrateEnabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.updateProfileFields(
                mapOf(
                    "alertSoundEnabled" to soundEnabled,
                    "alertVibrateEnabled" to vibrateEnabled,
                    "reminderHour" to hour.coerceIn(0, 23).toLong(),
                    "reminderMinute" to minute.coerceIn(0, 59).toLong()
                )
            ).onFailure { _toastMessage.value = it.localizedMessage ?: "設定の保存に失敗しました。" }
        }
    }

    fun updateDailyGoal(minutes: Int) {
        val safe = minutes.coerceIn(10, 600).toLong()
        viewModelScope.launch {
            repository.updateProfileFields(mapOf("dailyGoalMinutes" to safe))
                .onSuccess { _toastMessage.value = "目標時間を${safe}分に設定しました！" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "更新に失敗しました。" }
        }
    }

    // --- Battle Rooms ---
    fun createBattleRoom(roomName: String) {
        val profile = (profileState.value as? UiState.Success)?.data
        val sessions = (sessionsState.value as? UiState.Success)?.data.orEmpty()
        val todayKey = DateKeyUtil.todayKey()
        val recentKeys = DateKeyUtil.recentSevenDayBuckets().map { it.first }.toSet()
        val todayMins = sessions.filter { it.dateKey == todayKey }.sumOf { it.durationMinutes }
        val weeklyMins = sessions.filter { it.dateKey in recentKeys }.sumOf { it.durationMinutes }

        viewModelScope.launch {
            repository.createStudyRoom(roomName, profile, todayMins, weeklyMins)
                .onSuccess { code -> _toastMessage.value = "バトル部屋を作成！コード: $code" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "部屋の作成に失敗しました。" }
        }
    }

    fun joinBattleRoom(code: String) {
        val profile = (profileState.value as? UiState.Success)?.data
        val sessions = (sessionsState.value as? UiState.Success)?.data.orEmpty()
        val todayKey = DateKeyUtil.todayKey()
        val recentKeys = DateKeyUtil.recentSevenDayBuckets().map { it.first }.toSet()
        val todayMins = sessions.filter { it.dateKey == todayKey }.sumOf { it.durationMinutes }
        val weeklyMins = sessions.filter { it.dateKey in recentKeys }.sumOf { it.durationMinutes }

        viewModelScope.launch {
            repository.joinStudyRoom(code, profile, todayMins, weeklyMins)
                .onSuccess { joinedCode -> _toastMessage.value = "部屋「$joinedCode」に参加しました！" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "参加に失敗しました。" }
        }
    }

    fun deleteBattleRoom(roomCode: String) {
        viewModelScope.launch {
            repository.deleteStudyRoom(roomCode)
                .onSuccess { _toastMessage.value = "部屋を削除しました" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "削除に失敗しました。" }
        }
    }

    // --- Point-Powered Study Mini-Game ---
    fun startGameFromReviewItems() {
        val profile = (profileState.value as? UiState.Success)?.data
        val currentPts = profile?.points ?: 0L
        val items = (reviewItemsState.value as? UiState.Success)?.data.orEmpty()
            .filter { it.choices.size >= 2 && it.answerIndex >= 0 }
        if (items.isEmpty()) {
            _toastMessage.value = "4択の復習問題がまだありません。ノート復習タブで作成するかAIクイズで遊んでね！"
            return
        }
        if (currentPts < GAME_ENTRY_COST_POINTS) {
            _toastMessage.value = "ポイントが足りません（必要: ${GAME_ENTRY_COST_POINTS}pt）。勉強してポイントを貯めよう！"
            return
        }
        val questions = items.shuffled().take(8).map {
            GameQuestion(
                subject = it.subject,
                question = it.question,
                choices = it.choices,
                answerIndex = it.answerIndex.toInt().coerceIn(0, it.choices.lastIndex),
                explanation = it.explanation,
                mistakePoint = it.mistakePoint,
                hint = it.hint
            )
        }
        spendPointsAndLaunchGame(profile, "復習カード", questions)
    }

    fun startAiQuickGame(subject: String) {
        val profile = (profileState.value as? UiState.Success)?.data
        val currentPts = profile?.points ?: 0L
        if (currentPts < GAME_ENTRY_COST_POINTS) {
            _toastMessage.value = "ポイントが足りません（必要: ${GAME_ENTRY_COST_POINTS}pt）。勉強タイマーで貯めよう！"
            return
        }
        viewModelScope.launch {
            _gameLoadState.value = AiTaskState.Loading
            try {
                val questions = aiRepository.generateQuickGameQuestions(subject)
                if (questions.isEmpty()) {
                    _gameLoadState.value = AiTaskState.Error("問題を作成できませんでした。")
                    return@launch
                }
                _gameLoadState.value = AiTaskState.Idle
                spendPointsAndLaunchGame(profile, subject, questions)
            } catch (e: TimeoutCancellationException) {
                _gameLoadState.value = AiTaskState.Error("タイムアウトしました。")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Game quiz generation failed", e)
                _gameLoadState.value = AiTaskState.Error(e.localizedMessage ?: "ゲーム問題の生成に失敗しました。")
            }
        }
    }

    private fun spendPointsAndLaunchGame(
        profile: UserProfile?,
        subject: String,
        questions: List<GameQuestion>
    ) {
        viewModelScope.launch {
            val newPts = ((profile?.points ?: 0L) - GAME_ENTRY_COST_POINTS).coerceAtLeast(0L)
            repository.updateProfileFields(mapOf("points" to newPts))
                .onSuccess {
                    gameTimerJob?.cancel()
                    _gameState.value = GameSessionState(
                        active = true,
                        subject = subject,
                        questions = questions,
                        remainingSeconds = 60
                    )
                    gameTimerJob = viewModelScope.launch {
                        while (_gameState.value.active && !_gameState.value.finished) {
                            delay(1000L)
                            val cur = _gameState.value
                            if (cur.remainingSeconds <= 1) {
                                finishGame()
                                break
                            }
                            _gameState.value = cur.copy(remainingSeconds = cur.remainingSeconds - 1)
                        }
                    }
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "ポイント消費に失敗しました。" }
        }
    }

    fun selectGameAnswer(choiceIndex: Int) {
        val cur = _gameState.value
        if (!cur.active || cur.finished || cur.selectedChoice != null) return
        val q = cur.questions.getOrNull(cur.currentIndex) ?: return
        val isCorrect = choiceIndex == q.answerIndex
        val newCombo = if (isCorrect) cur.combo + 1 else 0
        val newScore = if (isCorrect) cur.score + 100 + (newCombo - 1) * 20 else cur.score
        _gameState.value = cur.copy(
            selectedChoice = choiceIndex,
            combo = newCombo,
            score = newScore
        )
    }

    fun advanceGameQuestion() {
        val cur = _gameState.value
        if (cur.currentIndex + 1 >= cur.questions.size) {
            finishGame()
        } else {
            _gameState.value = cur.copy(
                currentIndex = cur.currentIndex + 1,
                selectedChoice = null
            )
        }
    }

    private fun finishGame() {
        gameTimerJob?.cancel()
        gameTimerJob = null
        val cur = _gameState.value
        _gameState.value = cur.copy(finished = true)
        val profile = (profileState.value as? UiState.Success)?.data
        val prevBest = profile?.highScore ?: 0L
        if (cur.score.toLong() > prevBest) {
            viewModelScope.launch {
                repository.updateProfileFields(mapOf("highScore" to cur.score.toLong()))
                _toastMessage.value = "ハイスコア更新！${cur.score}点！"
            }
        }
    }

    fun exitGame() {
        gameTimerJob?.cancel()
        gameTimerJob = null
        _gameState.value = GameSessionState()
    }

    fun buildSevenDayBars(sessions: List<StudySession>): List<DayStudyBar> {
        val grouped = sessions.groupBy { it.dateKey }.mapValues { (_, list) ->
            list.sumOf { it.durationMinutes }
        }
        return DateKeyUtil.recentSevenDayBuckets().map { (key, label) ->
            DayStudyBar(dateKey = key, label = label, minutes = grouped[key] ?: 0L)
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        gameTimerJob?.cancel()
    }
}
