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
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

/**
 * Minimal real-time repository for the "みんなで" study-together rooms feature.
 * Matches the deployed /studyRooms/{roomId} security rules 1:1 (no points UI; points stays 0L).
 */
class StudyTogetherRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Googleログインが必要です。")
        }
        return uid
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

    fun observeRooms(userId: String): Flow<List<StudyRoom>> = flow {
        require(userId.isNotBlank()) { "User ID is blank" }
        val path = "studyRooms"
        emitAll(
            db.collection("studyRooms")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudyRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    private fun buildScoreEntry(
        displayName: String,
        todayMinutes: Long,
        weeklyMinutes: Long,
        totalMinutes: Long
    ): Map<String, Any> {
        val safeName = displayName.trim().take(40).ifEmpty { "ユーザー" }
        return mapOf(
            "displayName" to safeName,
            "todayMinutes" to todayMinutes.coerceIn(0L, 1440L),
            "weeklyMinutes" to weeklyMinutes.coerceIn(0L, 10080L),
            "totalMinutes" to totalMinutes.coerceIn(0L, 1_000_000L),
            "points" to 0L,
            "lastDateKey" to DateKeyUtil.todayKey().take(12)
        )
    }

    suspend fun createRoom(
        roomName: String,
        displayName: String,
        todayMinutes: Long,
        weeklyMinutes: Long,
        totalMinutes: Long
    ): Result<String> {
        var docPath = "studyRooms/new"
        return try {
            val uid = requireUserId()
            val safeName = roomName.trim().take(40).ifEmpty { "みんなで勉強部屋" }
            val code = generateRoomCode()
            val ref = db.collection("studyRooms").document(code)
            docPath = ref.path
            val entry = buildScoreEntry(displayName, todayMinutes, weeklyMinutes, totalMinutes)
            ref.set(
                mapOf(
                    "roomCode" to code,
                    "roomName" to safeName,
                    "hostUid" to uid,
                    "memberUids" to listOf(uid),
                    "memberScores" to mapOf(uid to entry),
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

    suspend fun joinRoom(
        rawCode: String,
        displayName: String,
        todayMinutes: Long,
        weeklyMinutes: Long,
        totalMinutes: Long
    ): Result<String> {
        val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }.take(12)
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
            val room = snap.toObject(
                StudyRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("部屋データの読み込みに失敗しました。"))

            val entry = buildScoreEntry(displayName, todayMinutes, weeklyMinutes, totalMinutes)
            if (uid in room.memberUids) {
                ref.update(
                    mapOf(
                        "memberScores.$uid" to entry,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                if (room.memberUids.size >= 20) {
                    return Result.failure(IllegalStateException("この部屋は満員（20人）です。"))
                }
                val newMembers = (room.memberUids + uid).distinct()
                ref.update(
                    mapOf(
                        "memberUids" to newMembers,
                        "memberScores.$uid" to entry,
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

    suspend fun syncMyScore(
        rooms: List<StudyRoom>,
        displayName: String,
        todayMinutes: Long,
        weeklyMinutes: Long,
        totalMinutes: Long
    ): Result<Unit> {
        var docPath = "studyRooms"
        return try {
            val uid = requireUserId()
            val entry = buildScoreEntry(displayName, todayMinutes, weeklyMinutes, totalMinutes)
            rooms.forEach { room ->
                val code = room.roomCode
                if (code.isNotBlank() && uid in room.memberUids) {
                    val ref = db.collection("studyRooms").document(code)
                    docPath = ref.path
                    ref.update(
                        mapOf(
                            "memberScores.$uid" to entry,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRoom(roomCode: String): Result<Unit> {
        var docPath = "studyRooms/$roomCode"
        return try {
            requireUserId()
            require(roomCode.isNotBlank()) { "部屋コードが無効です。" }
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

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) {
                append(chars[Random.nextInt(chars.length)])
            }
        }
    }
}
