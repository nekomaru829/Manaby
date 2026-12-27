package com.example.data

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.util.DateKeyUtil
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class ManabyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("ログインが必要です。")
    }

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, operationType, path)
        }
        throw error
    }

    // --- Profile ---
    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .logFirestoreErrors(userId, OperationType.GET, path)
        )
    }

    suspend fun ensureProfileExists(defaultDisplayName: String): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = defaultDisplayName.trim().take(40).ifEmpty { "まなび生" }
                val friendCode = generateRoomCode()
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "dailyGoalMinutes" to 60L,
                    "totalStudyMinutes" to 0L,
                    "points" to 0L,
                    "streakDays" to 0L,
                    "highScore" to 0L,
                    "alertSoundEnabled" to true,
                    "alertVibrateEnabled" to true,
                    "reminderHour" to 21L,
                    "reminderMinute" to 30L,
                    "lastStudyDate" to "",
                    "friendCode" to friendCode,
                    "bio" to "",
                    "equippedSkin" to ProfileCatalog.DEFAULT_SKIN,
                    "equippedBg" to ProfileCatalog.DEFAULT_BG,
                    "equippedEmote" to ProfileCatalog.DEFAULT_EMOTE,
                    "equippedAnim" to ProfileCatalog.DEFAULT_ANIM,
                    "ownedItems" to ProfileCatalog.defaultOwnedItems,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                // Backfill friendCode & default ownedItems for pre-existing accounts
                val existingCode = snap.getString("friendCode").orEmpty()
                if (existingCode.isBlank()) {
                    ref.update(
                        mapOf(
                            "friendCode" to generateRoomCode(),
                            "ownedItems" to ProfileCatalog.defaultOwnedItems,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileFields(fields: Map<String, Any>): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val updateMap = fields.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Study Sessions ---
    fun observeSessions(userId: String): Flow<List<StudySession>> = flow {
        val path = "users/$userId/sessions"
        emitAll(
            db.collection("users").document(userId).collection("sessions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(120)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudySession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun logStudySession(
        subject: String,
        durationMinutes: Int,
        note: String,
        currentProfile: UserProfile?,
        todaySessionsMinutes: Long,
        weeklySessionsMinutes: Long,
        joinedRooms: List<StudyRoom>
    ): Result<Long> {
        var docPath = "users/unknown/sessions"
        return try {
            val uid = requireUserId()
            val safeDuration = durationMinutes.coerceIn(1, 720)
            val safeSubject = subject.trim().take(20).ifEmpty { "数学" }
            val safeNote = note.trim().take(300)
            val earnedPoints = safeDuration.toLong().coerceIn(1L, 1000L)
            val todayKey = DateKeyUtil.todayKey()
            val yesterdayKey = DateKeyUtil.daysAgoKey(1)

            val sessionRef = db.collection("users").document(uid).collection("sessions").document()
            docPath = sessionRef.path
            val sessionPayload = buildMap<String, Any> {
                put("subject", safeSubject)
                put("durationMinutes", safeDuration.toLong())
                put("earnedPoints", earnedPoints)
                if (safeNote.isNotEmpty()) put("note", safeNote)
                put("dateKey", todayKey)
                put("createdAt", FieldValue.serverTimestamp())
            }
            sessionRef.set(sessionPayload).await()

            val prevTotal = currentProfile?.totalStudyMinutes ?: 0L
            val prevPoints = currentProfile?.points ?: 0L
            val prevStreak = currentProfile?.streakDays ?: 0L
            val prevDate = currentProfile?.lastStudyDate.orEmpty()
            val newStreak = when (prevDate) {
                todayKey -> prevStreak.coerceAtLeast(1L)
                yesterdayKey -> (prevStreak + 1L).coerceAtMost(3650L)
                else -> 1L
            }
            val newTotal = (prevTotal + safeDuration).coerceAtMost(1_000_000L)
            val newPoints = (prevPoints + earnedPoints).coerceAtMost(1_000_000L)

            val profileRef = db.collection("users").document(uid)
            docPath = profileRef.path
            profileRef.update(
                mapOf(
                    "totalStudyMinutes" to newTotal,
                    "points" to newPoints,
                    "streakDays" to newStreak,
                    "lastStudyDate" to todayKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Sync self score to all joined study battle rooms
            val displayName = currentProfile?.displayName?.take(40)?.ifEmpty { "まなび生" } ?: "まなび生"
            val newTodayMinutes = (todaySessionsMinutes + safeDuration).coerceAtMost(1440L)
            val newWeeklyMinutes = (weeklySessionsMinutes + safeDuration).coerceAtMost(10080L)
            val scoreEntry = mapOf(
                "displayName" to displayName,
                "todayMinutes" to newTodayMinutes,
                "weeklyMinutes" to newWeeklyMinutes,
                "totalMinutes" to newTotal,
                "points" to newPoints,
                "lastDateKey" to todayKey
            )
            joinedRooms.forEach { room ->
                if (room.roomCode.isNotBlank() && uid in room.memberUids) {
                    val roomRef = db.collection("studyRooms").document(room.roomCode)
                    docPath = roomRef.path
                    roomRef.update(
                        mapOf(
                            "memberScores.$uid" to scoreEntry,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            Result.success(earnedPoints)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Review Items ---
    fun observeReviewItems(userId: String): Flow<List<ReviewItem>> = flow {
        val path = "users/$userId/reviewItems"
        emitAll(
            db.collection("users").document(userId).collection("reviewItems")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ReviewItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun addReviewItem(draft: GeneratedReviewDraft): Result<Unit> {
        var docPath = "users/unknown/reviewItems"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("reviewItems").document()
            docPath = ref.path
            val sanitizedChoices = draft.choices.take(6).map { it.trim().take(120) }.filter { it.isNotEmpty() }
            val safeIndex = if (sanitizedChoices.isEmpty()) -1 else draft.answerIndex.coerceIn(0, sanitizedChoices.lastIndex)
            val payload = mapOf(
                "subject" to draft.subject.trim().take(20).ifEmpty { "数学" },
                "question" to draft.question.trim().take(500).ifEmpty { "復習問題" },
                "choices" to sanitizedChoices,
                "answerIndex" to safeIndex.toLong(),
                "explanation" to draft.explanation.trim().take(800).ifEmpty { "解説を確認しよう。" },
                "mistakePoint" to draft.mistakePoint.trim().take(400),
                "hint" to draft.hint.trim().take(400),
                "status" to ReviewStatus.NEEDS_REVIEW.wireValue,
                "wrongCount" to 0L,
                "correctCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordReviewAnswer(item: ReviewItem, isCorrect: Boolean): Result<Unit> {
        var docPath = "users/unknown/reviewItems/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank()) { "Review item ID is blank" }
            val ref = db.collection("users").document(uid).collection("reviewItems").document(item.id)
            docPath = ref.path
            val newStatus = if (isCorrect) ReviewStatus.MASTERED.wireValue else ReviewStatus.NEEDS_REVIEW.wireValue
            val newCorrect = if (isCorrect) (item.correctCount + 1L).coerceAtMost(1000L) else item.correctCount
            val newWrong = if (!isCorrect) (item.wrongCount + 1L).coerceAtMost(1000L) else item.wrongCount
            ref.update(
                mapOf(
                    "status" to newStatus,
                    "correctCount" to newCorrect,
                    "wrongCount" to newWrong,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteReviewItem(itemId: String): Result<Unit> {
        var docPath = "users/unknown/reviewItems/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank())
            val ref = db.collection("users").document(uid).collection("reviewItems").document(itemId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Checklist ---
    fun observeChecklist(userId: String): Flow<List<ChecklistItem>> = flow {
        val path = "users/$userId/checklistItems"
        emitAll(
            db.collection("users").document(userId).collection("checklistItems")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ChecklistItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun addChecklistItem(title: String, category: String): Result<Unit> {
        var docPath = "users/unknown/checklistItems"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().take(80)
            require(safeTitle.isNotEmpty()) { "持ち物名を入力してください。" }
            val safeCategory = category.trim().take(20).ifEmpty { "その他" }
            val ref = db.collection("users").document(uid).collection("checklistItems").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "title" to safeTitle,
                    "category" to safeCategory,
                    "checked" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleChecklistItem(itemId: String, checked: Boolean): Result<Unit> {
        var docPath = "users/unknown/checklistItems/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank())
            val ref = db.collection("users").document(uid).collection("checklistItems").document(itemId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "checked" to checked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resetAllChecklistChecks(items: List<ChecklistItem>): Result<Unit> {
        var docPath = "users/unknown/checklistItems"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            items.filter { it.checked && it.id.isNotBlank() }.forEach { item ->
                val ref = db.collection("users").document(uid).collection("checklistItems").document(item.id)
                docPath = ref.path
                batch.update(ref, mapOf("checked" to false, "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteChecklistItem(itemId: String): Result<Unit> {
        var docPath = "users/unknown/checklistItems/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank())
            val ref = db.collection("users").document(uid).collection("checklistItems").document(itemId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Diaries ---
    fun observeDiaries(userId: String): Flow<List<DiaryEntry>> = flow {
        val path = "users/$userId/diaries"
        emitAll(
            db.collection("users").document(userId).collection("diaries")
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        DiaryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun saveDiary(
        dateKey: String,
        content: String,
        tomorrowGoalMinutes: Int,
        mood: DiaryMood
    ): Result<Unit> {
        var docPath = "users/unknown/diaries/$dateKey"
        return try {
            val uid = requireUserId()
            val safeDate = dateKey.trim().take(12).ifEmpty { DateKeyUtil.todayKey() }
            val safeContent = content.trim().take(1000)
            require(safeContent.isNotEmpty()) { "振り返り日記を入力してください。" }
            val safeGoal = tomorrowGoalMinutes.coerceIn(10, 600).toLong()
            val ref = db.collection("users").document(uid).collection("diaries").document(safeDate)
            docPath = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "content" to safeContent,
                        "tomorrowGoalMinutes" to safeGoal,
                        "mood" to mood.wireValue,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "dateKey" to safeDate,
                        "content" to safeContent,
                        "tomorrowGoalMinutes" to safeGoal,
                        "mood" to mood.wireValue,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            // Also update daily goal in user profile so tomorrow starts aligned
            db.collection("users").document(uid).update(
                mapOf(
                    "dailyGoalMinutes" to safeGoal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Study Battle Rooms ---
    fun observeStudyRooms(userId: String): Flow<List<StudyRoom>> = flow {
        val path = "studyRooms"
        emitAll(
            db.collection("studyRooms")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudyRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun createStudyRoom(
        roomName: String,
        profile: UserProfile?,
        todayMinutes: Long,
        weeklyMinutes: Long
    ): Result<String> {
        var docPath = "studyRooms/new"
        return try {
            val uid = requireUserId()
            val safeName = roomName.trim().take(40).ifEmpty { "放課後バトル部屋" }
            val code = generateRoomCode()
            val ref = db.collection("studyRooms").document(code)
            docPath = ref.path
            val displayName = profile?.displayName?.take(40)?.ifEmpty { "まなび生" } ?: "まなび生"
            val scoreEntry = mapOf(
                "displayName" to displayName,
                "todayMinutes" to todayMinutes.coerceIn(0L, 1440L),
                "weeklyMinutes" to weeklyMinutes.coerceIn(0L, 10080L),
                "totalMinutes" to (profile?.totalStudyMinutes ?: 0L).coerceIn(0L, 1_000_000L),
                "points" to (profile?.points ?: 0L).coerceIn(0L, 1_000_000L),
                "lastDateKey" to DateKeyUtil.todayKey()
            )
            ref.set(
                mapOf(
                    "roomCode" to code,
                    "roomName" to safeName,
                    "hostUid" to uid,
                    "memberUids" to listOf(uid),
                    "memberScores" to mapOf(uid to scoreEntry),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinStudyRoom(
        rawCode: String,
        profile: UserProfile?,
        todayMinutes: Long,
        weeklyMinutes: Long
    ): Result<String> {
        val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }
        var docPath = "studyRooms/$code"
        return try {
            val uid = requireUserId()
            require(code.length in 4..12) { "4〜12桁の招待コードを入力してください。" }
            val ref = db.collection("studyRooms").document(code)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("コード「$code」の部屋が見つかりませんでした。"))
            }
            val room = snap.toObject(StudyRoom::class.java)
                ?: return Result.failure(IllegalStateException("部屋データの読み込みに失敗しました。"))
            val displayName = profile?.displayName?.take(40)?.ifEmpty { "まなび生" } ?: "まなび生"
            val scoreEntry = mapOf(
                "displayName" to displayName,
                "todayMinutes" to todayMinutes.coerceIn(0L, 1440L),
                "weeklyMinutes" to weeklyMinutes.coerceIn(0L, 10080L),
                "totalMinutes" to (profile?.totalStudyMinutes ?: 0L).coerceIn(0L, 1_000_000L),
                "points" to (profile?.points ?: 0L).coerceIn(0L, 1_000_000L),
                "lastDateKey" to DateKeyUtil.todayKey()
            )
            if (uid in room.memberUids) {
                ref.update(
                    mapOf(
                        "memberScores.$uid" to scoreEntry,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                if (room.memberUids.size >= 20) {
                    return Result.failure(IllegalStateException("この部屋は満員（20名）です。"))
                }
                val newMembers = (room.memberUids + uid).distinct()
                ref.update(
                    mapOf(
                        "memberUids" to newMembers,
                        "memberScores.$uid" to scoreEntry,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStudyRoom(roomCode: String): Result<Unit> {
        var docPath = "studyRooms/$roomCode"
        return try {
            requireUserId()
            require(roomCode.isNotBlank())
            val ref = db.collection("studyRooms").document(roomCode)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Public Profiles & Follow System ---
    suspend fun syncPublicProfile(
        profile: UserProfile,
        todayMinutes: Long
    ): Result<Unit> {
        var docPath = "publicProfiles/unknown"
        return try {
            val uid = requireUserId()
            val code = profile.friendCode.trim().uppercase().take(12).ifBlank { generateRoomCode() }
            if (profile.friendCode.isBlank()) {
                db.collection("users").document(uid).update(
                    mapOf("friendCode" to code, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
            val ref = db.collection("publicProfiles").document(uid)
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "friendCode" to code,
                "displayName" to profile.displayName.trim().take(40).ifEmpty { "まなび生" },
                "bio" to profile.bio.trim().take(80),
                "equippedSkin" to profile.equippedSkin.ifBlank { ProfileCatalog.DEFAULT_SKIN }.take(40),
                "equippedBg" to profile.equippedBg.ifBlank { ProfileCatalog.DEFAULT_BG }.take(40),
                "equippedEmote" to profile.equippedEmote.ifBlank { ProfileCatalog.DEFAULT_EMOTE }.take(40),
                "equippedAnim" to profile.equippedAnim.ifBlank { ProfileCatalog.DEFAULT_ANIM }.take(40),
                "todayMinutes" to todayMinutes.coerceIn(0L, 1440L),
                "totalMinutes" to profile.totalStudyMinutes.coerceIn(0L, 1_000_000L),
                "streakDays" to profile.streakDays.coerceIn(0L, 3650L),
                "highScore" to profile.highScore.coerceIn(0L, 100_000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeFollowing(userId: String): Flow<List<FollowingRecord>> = flow {
        val path = "users/$userId/following"
        emitAll(
            db.collection("users").document(userId).collection("following")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FollowingRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeFollowers(userId: String): Flow<List<FollowerRecord>> = flow {
        val path = "users/$userId/followers"
        emitAll(
            db.collection("users").document(userId).collection("followers")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FollowerRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun fetchDiscoverProfiles(excludeUid: String): Result<List<PublicProfile>> {
        val path = "publicProfiles"
        return try {
            requireUserId()
            val snap = db.collection("publicProfiles")
                .limit(18)
                .get()
                .await()
            val list = snap.toObjects(
                PublicProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).filter { it.userId != excludeUid }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun findPublicProfileByCode(rawCode: String): Result<PublicProfile?> {
        val path = "publicProfiles"
        return try {
            requireUserId()
            val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }
            require(code.length in 4..12) { "フレンドコードは4〜12文字で入力してください。" }
            val snap = db.collection("publicProfiles")
                .whereEqualTo("friendCode", code)
                .limit(5)
                .get()
                .await()
            val match = snap.documents.firstOrNull()?.toObject(
                PublicProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(match)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchPublicProfilesByIds(uids: List<String>): List<PublicProfile> {
        if (uids.isEmpty()) return emptyList()
        return try {
            requireUserId()
            uids.distinct().take(20).mapNotNull { id ->
                try {
                    val snap = db.collection("publicProfiles").document(id).get().await()
                    if (snap.exists()) {
                        snap.toObject(
                            PublicProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun followUser(target: PublicProfile, myDisplayName: String): Result<Unit> {
        var docPath = "users/unknown/following"
        return try {
            val uid = requireUserId()
            require(target.userId.isNotBlank() && target.userId != uid) { "自分自身はフォローできません。" }
            val safeMyName = myDisplayName.trim().take(40).ifEmpty { "まなび生" }
            val safeTargetName = target.displayName.trim().take(40).ifEmpty { "まなび生" }
            val safeTargetCode = target.friendCode.trim().uppercase().take(12)

            val myFollowingRef = db.collection("users").document(uid)
                .collection("following").document(target.userId)
            val theirFollowerRef = db.collection("users").document(target.userId)
                .collection("followers").document(uid)
            docPath = myFollowingRef.path

            val batch = db.batch()
            batch.set(
                myFollowingRef,
                mapOf(
                    "targetUid" to target.userId,
                    "displayName" to safeTargetName,
                    "friendCode" to safeTargetCode,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                theirFollowerRef,
                mapOf(
                    "followerUid" to uid,
                    "displayName" to safeMyName,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unfollowUser(targetUid: String): Result<Unit> {
        var docPath = "users/unknown/following/$targetUid"
        return try {
            val uid = requireUserId()
            require(targetUid.isNotBlank() && targetUid != uid)
            val myFollowingRef = db.collection("users").document(uid)
                .collection("following").document(targetUid)
            val theirFollowerRef = db.collection("users").document(targetUid)
                .collection("followers").document(uid)
            docPath = myFollowingRef.path

            val batch = db.batch()
            batch.delete(myFollowingRef)
            batch.delete(theirFollowerRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) {
                append(chars[Random.nextInt(chars.length)])
            }
        }
    }
}
