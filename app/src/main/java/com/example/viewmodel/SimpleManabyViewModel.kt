package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiTaskState
import com.example.data.ChatMessage
import com.example.data.CustomSubject
import com.example.data.DayStudyBar
import com.example.data.HintMode
import com.example.data.LocalManabyStore
import com.example.data.LocalSessionRecord
import com.example.data.LocalTaskRecord
import com.example.data.ManabyAiRepository
import com.example.data.ManabyLocalState
import com.example.data.SavedFriend
import com.example.data.SubjectColorDefaults
import com.example.util.DateKeyUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

private const val SIMPLE_VM_TAG = "SimpleManabyVM"

class SimpleManabyViewModel(
    private val store: LocalManabyStore,
    private val aiRepository: ManabyAiRepository
) : ViewModel() {

    private val _state = MutableStateFlow(store.load())
    val state: StateFlow<ManabyLocalState> = _state.asStateFlow()

    private val _todayKey = MutableStateFlow(DateKeyUtil.todayKey())
    val todayKey: StateFlow<String> = _todayKey.asStateFlow()

    init {
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                val nowKey = DateKeyUtil.todayKey()
                if (nowKey != _todayKey.value) {
                    _todayKey.value = nowKey
                }
            }
        }
    }

    // Live Timer
    private val _selectedSubject = MutableStateFlow(
        recentSortedSubjects(_state.value).firstOrNull()?.name ?: "数学"
    )
    val selectedSubject: StateFlow<String> = _selectedSubject.asStateFlow()

    private val _timerRunning = MutableStateFlow(false)
    val timerRunning: StateFlow<Boolean> = _timerRunning.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0L)
    val elapsedSeconds: StateFlow<Long> = _elapsedSeconds.asStateFlow()

    private val _subjectSeconds = MutableStateFlow<Map<String, Long>>(emptyMap())
    val subjectSeconds: StateFlow<Map<String, Long>> = _subjectSeconds.asStateFlow()

    private var timerJob: Job? = null

    // Snackbar / Toast
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Post-study friend comparison popup (shown right after finishing timer)
    private val _postStudyMinutes = MutableStateFlow<Int?>(null)
    val postStudyMinutes: StateFlow<Int?> = _postStudyMinutes.asStateFlow()

    // Manaby AI simple hint chat
    private val _chatMessages = MutableStateFlow(
        listOf(
            ChatMessage(
                id = "welcome",
                isFromUser = false,
                text = "こんにちは、Manaby AIです。わからない問題やメモを送ってね。答えはすぐ言わないから、ちょうどいいヒントで一緒に考えよう！",
                mode = HintMode.HINT
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _aiStreamState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val aiStreamState: StateFlow<AiTaskState<String>> = _aiStreamState.asStateFlow()

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    // --- Timer ---
    fun selectSubject(subject: String) {
        _selectedSubject.value = subject
    }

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
                    val active = _selectedSubject.value
                    val updated = _subjectSeconds.value.toMutableMap()
                    updated[active] = (updated[active] ?: 0L) + 1L
                    _subjectSeconds.value = updated
                    _elapsedSeconds.value = updated.values.sum()
                }
            }
        }
    }

    fun resetTimer() {
        _timerRunning.value = false
        timerJob?.cancel()
        timerJob = null
        _elapsedSeconds.value = 0L
        _subjectSeconds.value = emptyMap()
    }

    fun finishTimerAndSave(note: String = "") {
        val breakdown = _subjectSeconds.value.filterValues { it > 0L }
        val fallbackSubject = _selectedSubject.value
        val fallbackSecs = _elapsedSeconds.value
        resetTimer()

        if (breakdown.isEmpty()) {
            val mins = ((fallbackSecs + 59L) / 60L).coerceAtLeast(1L).toInt()
            saveSession(fallbackSubject, mins, note)
            return
        }

        // Convert each subject's accumulated seconds to minutes (minimum 1 min if >= 1s)
        var current = _state.value
        val savedParts = mutableListOf<String>()
        breakdown.entries.forEachIndexed { idx, (subject, secs) ->
            val mins = ((secs + 59L) / 60L).coerceAtLeast(1L).toInt()
            val entryNote = if (idx == 0) note else ""
            current = store.recordSession(current, subject, mins, entryNote)
            savedParts.add("${subject}${mins}分")
        }
        _state.value = current
        _toastMessage.value = "${savedParts.joinToString("・")}を記録しました"
    }

    fun dismissPostStudyComparison() {
        _postStudyMinutes.value = null
    }

    fun saveSession(subject: String, durationMinutes: Int, note: String) {
        val updated = store.recordSession(_state.value, subject, durationMinutes, note)
        _state.value = updated
        _toastMessage.value = "${durationMinutes}分を記録しました"
    }

    // --- Friend Code Comparison (Zero Login) ---
    fun todayMinutes(todayKey: String = _todayKey.value): Int {
        return _state.value.sessions.filter { it.dateKey == todayKey }.sumOf { it.durationMinutes }
    }

    fun weeklyMinutes(todayKey: String = _todayKey.value): Int {
        val cutoff = DateKeyUtil.daysAgoKey(6)
        return _state.value.sessions.filter { it.dateKey >= cutoff && it.dateKey <= todayKey }.sumOf { it.durationMinutes }
    }

    fun myFriendShareCode(): String {
        val today = _todayKey.value
        return store.generateFriendShareCode(
            state = _state.value,
            todayMinutes = todayMinutes(today),
            weeklyMinutes = weeklyMinutes(today),
            todayKey = today
        )
    }

    fun importFriendShareCode(raw: String): Result<SavedFriend> {
        val current = _state.value
        return store.decodeFriendShareCode(raw, current.myFriendCode).map { friend ->
            val updatedList = (listOf(friend) + current.friends.filterNot { it.code == friend.code }).take(50)
            val next = current.copy(friends = updatedList)
            store.save(next)
            _state.value = next
            _toastMessage.value = "「${friend.nickname}」さんの記録を更新しました"
            friend
        }
    }

    fun removeFriend(code: String) {
        val current = _state.value
        val next = current.copy(friends = current.friends.filterNot { it.code == code })
        store.save(next)
        _state.value = next
        _toastMessage.value = "友達リストから削除しました"
    }

    // --- Tasks / Checklist ---
    fun addTask(title: String) {
        val safe = title.trim().take(80)
        if (safe.isEmpty()) return
        val next = _state.value.copy(
            tasks = (listOf(LocalTaskRecord(title = safe)) + _state.value.tasks).take(200)
        )
        store.save(next)
        _state.value = next
    }

    fun toggleTask(taskId: String) {
        val next = _state.value.copy(
            tasks = _state.value.tasks.map { if (it.id == taskId) it.copy(checked = !it.checked) else it }
        )
        store.save(next)
        _state.value = next
    }

    fun deleteTask(taskId: String) {
        val next = _state.value.copy(
            tasks = _state.value.tasks.filterNot { it.id == taskId }
        )
        store.save(next)
        _state.value = next
    }

    // --- Settings & Transfer Code ---
    fun updateDisplayName(name: String) {
        val safe = name.trim().take(40)
        if (safe.isEmpty()) return
        val next = _state.value.copy(displayName = safe)
        store.save(next)
        _state.value = next
        _toastMessage.value = "名前を保存しました"
    }

    fun refreshTodayKeyIfNeeded() {
        val nowKey = DateKeyUtil.todayKey()
        if (nowKey != _todayKey.value) {
            _todayKey.value = nowKey
        }
    }

    fun confirmTodayGoal(minutes: Int) {
        val safe = minutes.coerceIn(1, 600)
        val today = DateKeyUtil.todayKey()
        _todayKey.value = today
        val next = _state.value.copy(
            dailyGoalMinutes = safe,
            goalSetDateKey = today
        )
        store.save(next)
        _state.value = next
        _toastMessage.value = "今日の目標を${safe}分に設定しました"
    }

    fun updateDailyGoal(minutes: Int) {
        val safe = minutes.coerceIn(1, 600)
        val today = DateKeyUtil.todayKey()
        val next = _state.value.copy(
            dailyGoalMinutes = safe,
            goalSetDateKey = today
        )
        store.save(next)
        _state.value = next
    }

    // --- Custom Subjects (name + color) & recent-study ordering ---
    fun recentSortedSubjects(current: ManabyLocalState = _state.value): List<CustomSubject> {
        val list = current.subjects.ifEmpty { SubjectColorDefaults.defaultSubjects }
        val cutoffKey = DateKeyUtil.daysAgoKey(6)
        val recentMinutes = mutableMapOf<String, Int>()
        val latestIdx = mutableMapOf<String, Int>()
        current.sessions.forEachIndexed { idx, session ->
            if (!latestIdx.containsKey(session.subject)) {
                latestIdx[session.subject] = idx
            }
            if (session.dateKey >= cutoffKey) {
                recentMinutes[session.subject] = (recentMinutes[session.subject] ?: 0) + session.durationMinutes
            }
        }
        return list.withIndex().sortedWith(
            compareByDescending<IndexedValue<CustomSubject>> { recentMinutes[it.value.name] ?: 0 }
                .thenBy { latestIdx[it.value.name] ?: Int.MAX_VALUE }
                .thenBy { it.index }
        ).map { it.value }
    }

    fun addSubject(name: String, colorHex: Long) {
        val safe = name.trim().take(24)
        if (safe.isEmpty()) return
        val current = _state.value
        if (current.subjects.any { it.name == safe }) {
            _toastMessage.value = "同じ名前の教科がすでにあります"
            return
        }
        val nextSubjects = (current.subjects + CustomSubject(name = safe, colorHex = colorHex)).take(30)
        val next = current.copy(subjects = nextSubjects)
        store.save(next)
        _state.value = next
        _selectedSubject.value = safe
        _toastMessage.value = "「${safe}」を追加しました"
    }

    fun updateSubject(id: String, name: String, colorHex: Long) {
        val safe = name.trim().take(24)
        if (safe.isEmpty()) return
        val current = _state.value
        val existing = current.subjects.firstOrNull { it.id == id } ?: return
        if (current.subjects.any { it.id != id && it.name == safe }) {
            _toastMessage.value = "同じ名前の教科がすでにあります"
            return
        }
        val nextSubjects = current.subjects.map {
            if (it.id == id) it.copy(name = safe, colorHex = colorHex) else it
        }
        val nextSessions = if (existing.name != safe) {
            current.sessions.map { if (it.subject == existing.name) it.copy(subject = safe) else it }
        } else current.sessions
        val next = current.copy(subjects = nextSubjects, sessions = nextSessions)
        store.save(next)
        _state.value = next
        if (_selectedSubject.value == existing.name) {
            _selectedSubject.value = safe
        }
        _toastMessage.value = "「${safe}」を更新しました"
    }

    fun deleteSubject(id: String) {
        val current = _state.value
        if (current.subjects.size <= 1) {
            _toastMessage.value = "教科は1つ以上必要です"
            return
        }
        val target = current.subjects.firstOrNull { it.id == id } ?: return
        val nextSubjects = current.subjects.filterNot { it.id == id }
        val next = current.copy(subjects = nextSubjects)
        store.save(next)
        _state.value = next
        if (_selectedSubject.value == target.name) {
            _selectedSubject.value = nextSubjects.first().name
        }
        _toastMessage.value = "「${target.name}」を削除しました"
    }

    // --- Tomorrow Prep Reminder ---
    fun updatePrepReminder(enabled: Boolean, hour: Int, minute: Int) {
        val next = _state.value.copy(
            prepReminderEnabled = enabled,
            prepReminderHour = hour.coerceIn(0, 23),
            prepReminderMinute = minute.coerceIn(0, 59)
        )
        store.save(next)
        _state.value = next
    }

    fun currentTransferCode(): String = store.generateTransferCode(_state.value)

    fun importTransferCode(rawCode: String): Result<Unit> {
        return store.importTransferCode(rawCode).map { restored ->
            _state.value = restored
            if (restored.subjects.none { it.name == _selectedSubject.value }) {
                _selectedSubject.value = restored.subjects.firstOrNull()?.name ?: "数学"
            }
            _toastMessage.value = "データを引き継ぎました"
        }
    }

    // --- Manaby AI Chat ---
    fun sendAiMessage(text: String, image: Bitmap? = null) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && image == null) return
        val displayPrompt = trimmed.ifEmpty { "この写真の問題にヒントをください。" }
        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            isFromUser = true,
            text = displayPrompt,
            mode = HintMode.HINT,
            hasImage = image != null
        )
        val historySnapshot = _chatMessages.value
        _chatMessages.value = historySnapshot + userMsg

        viewModelScope.launch {
            _aiStreamState.value = AiTaskState.Loading
            try {
                val reply = aiRepository.streamBuddyReply(
                    historyMessages = historySnapshot,
                    userMessage = displayPrompt,
                    mode = HintMode.HINT,
                    attachedImage = image,
                    weakPointsContext = "",
                    onPartial = { partial ->
                        _aiStreamState.value = AiTaskState.Streaming(partial)
                    }
                )
                if (reply.isNotBlank()) {
                    _chatMessages.value = _chatMessages.value + ChatMessage(
                        id = UUID.randomUUID().toString(),
                        isFromUser = false,
                        text = reply.trim(),
                        mode = HintMode.HINT
                    )
                    _aiStreamState.value = AiTaskState.Idle
                } else {
                    _aiStreamState.value = AiTaskState.Error("回答が空でした。もう一度お試しください。")
                }
            } catch (e: TimeoutCancellationException) {
                Log.w(SIMPLE_VM_TAG, "AI timed out", e)
                _aiStreamState.value = AiTaskState.Error("応答がタイムアウトしました。もう一度お試しください。")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(SIMPLE_VM_TAG, "AI error", e)
                _aiStreamState.value = AiTaskState.Error(e.localizedMessage ?: "AIとの通信に失敗しました。")
            }
        }
    }

    fun clearChat() {
        _aiStreamState.value = AiTaskState.Idle
        _chatMessages.value = listOf(
            ChatMessage(
                id = "welcome_${UUID.randomUUID()}",
                isFromUser = false,
                text = "チャットをリセットしました。なんでも気軽に聞いてね！",
                mode = HintMode.HINT
            )
        )
    }

    fun buildSevenDayBars(sessions: List<LocalSessionRecord>): List<DayStudyBar> {
        val grouped = sessions.groupBy { it.dateKey }.mapValues { (_, list) ->
            list.sumOf { it.durationMinutes }.toLong()
        }
        return DateKeyUtil.recentSevenDayBuckets().map { (key, label) ->
            DayStudyBar(dateKey = key, label = label, minutes = grouped[key] ?: 0L)
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}
