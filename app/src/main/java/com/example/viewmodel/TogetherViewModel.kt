package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.StudyRoom
import com.example.data.StudyTogetherRepository
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TogetherViewModel(
    private val userId: String,
    private val repository: StudyTogetherRepository
) : ViewModel() {

    val roomsState: StateFlow<UiState<List<StudyRoom>>> = repository.observeRooms(userId)
        .map<List<StudyRoom>, UiState<List<StudyRoom>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(firestoreError?.localizedMessage ?: error.localizedMessage ?: "部屋の読み込みに失敗しました。"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UiState.Loading
        )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private var lastSyncedSignature: String = ""

    fun clearFeedback() {
        _feedback.value = null
    }

    fun createRoom(
        roomName: String,
        displayName: String,
        todayMinutes: Long,
        weeklyMinutes: Long,
        totalMinutes: Long
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.createRoom(roomName, displayName, todayMinutes, weeklyMinutes, totalMinutes)
                .onSuccess { code -> _feedback.value = "部屋を作成しました（コード：$code）" }
                .onFailure { err -> _feedback.value = err.localizedMessage ?: "部屋の作成に失敗しました。" }
            _isBusy.value = false
        }
    }

    fun joinRoom(
        rawCode: String,
        displayName: String,
        todayMinutes: Long,
        weeklyMinutes: Long,
        totalMinutes: Long
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.joinRoom(rawCode, displayName, todayMinutes, weeklyMinutes, totalMinutes)
                .onSuccess { code -> _feedback.value = "部屋「$code」に参加しました" }
                .onFailure { err -> _feedback.value = err.localizedMessage ?: "参加に失敗しました。" }
            _isBusy.value = false
        }
    }

    fun autoSyncIfNeeded(
        displayName: String,
        todayMinutes: Long,
        weeklyMinutes: Long,
        totalMinutes: Long
    ) {
        val rooms = (roomsState.value as? UiState.Success)?.data.orEmpty()
        if (rooms.isEmpty()) return
        val signature = "${rooms.map { it.roomCode }.sorted()}|$displayName|$todayMinutes|$weeklyMinutes|$totalMinutes"
        if (signature == lastSyncedSignature) return
        lastSyncedSignature = signature
        viewModelScope.launch {
            repository.syncMyScore(rooms, displayName, todayMinutes, weeklyMinutes, totalMinutes)
        }
    }

    fun syncNow(
        displayName: String,
        todayMinutes: Long,
        weeklyMinutes: Long,
        totalMinutes: Long
    ) {
        val rooms = (roomsState.value as? UiState.Success)?.data.orEmpty()
        if (rooms.isEmpty() || _isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.syncMyScore(rooms, displayName, todayMinutes, weeklyMinutes, totalMinutes)
                .onSuccess {
                    lastSyncedSignature = "${rooms.map { it.roomCode }.sorted()}|$displayName|$todayMinutes|$weeklyMinutes|$totalMinutes"
                    _feedback.value = "今日の記録を部屋に反映しました"
                }
                .onFailure { err -> _feedback.value = err.localizedMessage ?: "同期に失敗しました。" }
            _isBusy.value = false
        }
    }

    fun deleteRoom(roomCode: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteRoom(roomCode)
                .onSuccess { _feedback.value = "部屋を削除しました" }
                .onFailure { err -> _feedback.value = err.localizedMessage ?: "削除に失敗しました。" }
            _isBusy.value = false
        }
    }
}
