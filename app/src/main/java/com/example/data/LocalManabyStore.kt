package com.example.data

import android.content.Context
import android.util.Base64
import com.example.util.DateKeyUtil
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream
import kotlin.random.Random

data class LocalSessionRecord(
    val id: String = UUID.randomUUID().toString(),
    val subject: String,
    val durationMinutes: Int,
    val note: String = "",
    val dateKey: String
)

data class LocalTaskRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val checked: Boolean = false
)

data class CustomSubject(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val colorHex: Long
)

data class SavedFriend(
    val code: String,
    val nickname: String,
    val todayMinutes: Int,
    val weeklyMinutes: Int,
    val totalMinutes: Int,
    val streakDays: Int,
    val updatedDateKey: String
)

object SubjectColorDefaults {
    const val ORANGE = 0xFFEA580CL
    const val GREEN = 0xFF16A34AL
    const val BROWN = 0xFF8B5A2BL

    val palette: List<Long> = listOf(
        0xFFE11D48L, // Rose / Red
        ORANGE,      // Orange
        0xFFD97706L, // Amber
        GREEN,       // Green
        0xFF0D9488L, // Teal
        0xFF2D5BE3L, // Blue
        0xFF7C3AEDL, // Purple
        BROWN,       // Brown
        0xFF64748BL  // Slate
    )

    val defaultSubjects: List<CustomSubject> = listOf(
        CustomSubject(id = "sub_math", name = "数学", colorHex = 0xFF2D5BE3L),
        CustomSubject(id = "sub_english", name = "英語", colorHex = ORANGE),
        CustomSubject(id = "sub_japanese", name = "国語", colorHex = 0xFFE11D48L),
        CustomSubject(id = "sub_science", name = "理科", colorHex = GREEN),
        CustomSubject(id = "sub_social", name = "社会", colorHex = BROWN),
        CustomSubject(id = "sub_other", name = "その他", colorHex = 0xFF64748BL)
    )
}

data class ManabyLocalState(
    val displayName: String = "ユーザー",
    val myFriendCode: String = "",
    val friends: List<SavedFriend> = emptyList(),
    val dailyGoalMinutes: Int = 60,
    val goalSetDateKey: String = "",
    val streakDays: Int = 0,
    val lastStudyDate: String = "",
    val totalStudyMinutes: Int = 0,
    val sessions: List<LocalSessionRecord> = emptyList(),
    val tasks: List<LocalTaskRecord> = emptyList(),
    val subjects: List<CustomSubject> = SubjectColorDefaults.defaultSubjects,
    val prepReminderEnabled: Boolean = false,
    val prepReminderHour: Int = 21,
    val prepReminderMinute: Int = 0
)

/**
 * Local on-device store for Manaby (no Google sign-in required, zero point system).
 * Supports:
 * - Transfer Codes (MANABY1:...) for moving all data between devices.
 * - Friend Comparison Codes (MBF1:...) for sharing nickname & study minutes without login.
 */
class LocalManabyStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ManabyLocalState {
        val raw = prefs.getString(KEY_STATE, null)
        var loaded = if (raw == null) {
            ManabyLocalState()
        } else {
            runCatching { decodeJson(raw) }.getOrDefault(ManabyLocalState())
        }
        var dirty = false
        if (loaded.myFriendCode.isBlank()) {
            loaded = loaded.copy(myFriendCode = generateShortCode())
            dirty = true
        }
        if (!prefs.getBoolean(KEY_SUBJECT_COLORS_V2, false)) {
            val migrated = loaded.subjects.map { subject ->
                when {
                    subject.id == "sub_english" && subject.colorHex == 0xFF0D9488L ->
                        subject.copy(colorHex = SubjectColorDefaults.ORANGE)
                    subject.id == "sub_science" && subject.colorHex == 0xFF7C3AEDL ->
                        subject.copy(colorHex = SubjectColorDefaults.GREEN)
                    subject.id == "sub_social" && subject.colorHex == 0xFFD97706L ->
                        subject.copy(colorHex = SubjectColorDefaults.BROWN)
                    else -> subject
                }
            }
            if (migrated != loaded.subjects) {
                loaded = loaded.copy(subjects = migrated)
                dirty = true
            }
            prefs.edit().putBoolean(KEY_SUBJECT_COLORS_V2, true).apply()
        }
        if (dirty) {
            save(loaded)
        }
        return loaded
    }

    fun save(state: ManabyLocalState) {
        prefs.edit().putString(KEY_STATE, encodeJson(state)).apply()
    }

    fun generateTransferCode(state: ManabyLocalState): String {
        val jsonBytes = encodeJson(state).toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        DeflaterOutputStream(out, Deflater(Deflater.BEST_COMPRESSION)).use { it.write(jsonBytes) }
        val encoded = Base64.encodeToString(out.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return "$CODE_PREFIX$encoded"
    }

    fun importTransferCode(rawCode: String): Result<ManabyLocalState> = runCatching {
        val cleaned = rawCode.trim().replace("\\s+".toRegex(), "")
        require(cleaned.startsWith(CODE_PREFIX)) {
            "正しい引き継ぎコードではありません（「MANABY1:」で始まるコードを入力してください）"
        }
        val payload = cleaned.removePrefix(CODE_PREFIX)
        val jsonString = inflateBase64(payload, MAX_IMPORT_BYTES)
        val restored = decodeJson(jsonString).let {
            if (it.myFriendCode.isBlank()) it.copy(myFriendCode = generateShortCode()) else it
        }
        save(restored)
        restored
    }

    fun generateFriendShareCode(
        state: ManabyLocalState,
        todayMinutes: Int,
        weeklyMinutes: Int,
        todayKey: String
    ): String {
        val myCode = state.myFriendCode.ifBlank { generateShortCode() }
        val obj = JSONObject()
            .put("c", myCode.take(10))
            .put("n", state.displayName.trim().take(24).ifEmpty { "ユーザー" })
            .put("t", todayMinutes.coerceIn(0, 1440))
            .put("w", weeklyMinutes.coerceIn(0, 10080))
            .put("a", state.totalStudyMinutes.coerceIn(0, 1_000_000))
            .put("s", state.streakDays.coerceIn(0, 3650))
            .put("d", todayKey.take(12))
        val out = ByteArrayOutputStream()
        DeflaterOutputStream(out, Deflater(Deflater.BEST_COMPRESSION)).use {
            it.write(obj.toString().toByteArray(Charsets.UTF_8))
        }
        val encoded = Base64.encodeToString(out.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return "$FRIEND_CODE_PREFIX$encoded"
    }

    fun decodeFriendShareCode(rawInput: String, myFriendCode: String): Result<SavedFriend> = runCatching {
        val cleaned = rawInput.trim().replace("\\s+".toRegex(), "")
        val idx = cleaned.indexOf(FRIEND_CODE_PREFIX)
        require(idx >= 0) {
            "「MBF1:」で始まる友達のコードを貼り付けてください"
        }
        val payload = cleaned.substring(idx + FRIEND_CODE_PREFIX.length)
        val json = inflateBase64(payload, 4096)
        val obj = JSONObject(json)
        val code = obj.optString("c", "").trim().uppercase().take(10)
        require(code.length >= 4) { "コードの内容を読み取れませんでした" }
        require(code != myFriendCode.uppercase()) { "自分自身のコードは追加できません" }
        val nickname = obj.optString("n", "友達").trim().take(24).ifEmpty { "友達" }
        SavedFriend(
            code = code,
            nickname = nickname,
            todayMinutes = obj.optInt("t", 0).coerceIn(0, 1440),
            weeklyMinutes = obj.optInt("w", 0).coerceIn(0, 10080),
            totalMinutes = obj.optInt("a", 0).coerceIn(0, 1_000_000),
            streakDays = obj.optInt("s", 0).coerceIn(0, 3650),
            updatedDateKey = obj.optString("d", DateKeyUtil.todayKey()).take(12)
        )
    }

    private fun inflateBase64(payload: String, maxBytes: Int): String {
        val compressed = Base64.decode(payload, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return InflaterInputStream(ByteArrayInputStream(compressed)).use { stream ->
            val buf = ByteArrayOutputStream()
            val chunk = ByteArray(1024)
            var total = 0
            while (true) {
                val n = stream.read(chunk)
                if (n <= 0) break
                total += n
                require(total <= maxBytes) { "コードのデータサイズが大きすぎます" }
                buf.write(chunk, 0, n)
            }
            buf.toString(Charsets.UTF_8.name())
        }
    }

    fun recordSession(
        current: ManabyLocalState,
        subject: String,
        durationMinutes: Int,
        note: String
    ): ManabyLocalState {
        val safeMins = durationMinutes.coerceIn(1, 720)
        val today = DateKeyUtil.todayKey()
        val yesterday = DateKeyUtil.daysAgoKey(1)
        val newStreak = when (current.lastStudyDate) {
            today -> current.streakDays.coerceAtLeast(1)
            yesterday -> (current.streakDays + 1).coerceAtMost(3650)
            else -> 1
        }
        val fallbackSubject = current.subjects.firstOrNull()?.name ?: "数学"
        val record = LocalSessionRecord(
            subject = subject.trim().take(24).ifEmpty { fallbackSubject },
            durationMinutes = safeMins,
            note = note.trim().take(120),
            dateKey = today
        )
        val updated = current.copy(
            streakDays = newStreak,
            lastStudyDate = today,
            totalStudyMinutes = (current.totalStudyMinutes + safeMins).coerceAtMost(1_000_000),
            sessions = (listOf(record) + current.sessions).take(500)
        )
        save(updated)
        return updated
    }

    private fun encodeJson(state: ManabyLocalState): String {
        val root = JSONObject()
        root.put("displayName", state.displayName.take(40))
        root.put("myFriendCode", state.myFriendCode.take(10))
        root.put("dailyGoalMinutes", state.dailyGoalMinutes.coerceIn(1, 600))
        root.put("goalSetDateKey", state.goalSetDateKey.take(12))
        root.put("streakDays", state.streakDays.coerceIn(0, 3650))
        root.put("lastStudyDate", state.lastStudyDate.take(12))
        root.put("totalStudyMinutes", state.totalStudyMinutes.coerceIn(0, 1_000_000))
        root.put("prepReminderEnabled", state.prepReminderEnabled)
        root.put("prepReminderHour", state.prepReminderHour.coerceIn(0, 23))
        root.put("prepReminderMinute", state.prepReminderMinute.coerceIn(0, 59))

        val sArr = JSONArray()
        state.sessions.take(500).forEach { s ->
            sArr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("subject", s.subject)
                    .put("durationMinutes", s.durationMinutes)
                    .put("note", s.note)
                    .put("dateKey", s.dateKey)
            )
        }
        root.put("sessions", sArr)

        val tArr = JSONArray()
        state.tasks.take(200).forEach { t ->
            tArr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("checked", t.checked)
            )
        }
        root.put("tasks", tArr)

        val subArr = JSONArray()
        state.subjects.take(30).forEach { sub ->
            subArr.put(
                JSONObject()
                    .put("id", sub.id)
                    .put("name", sub.name.take(24))
                    .put("colorHex", sub.colorHex)
            )
        }
        root.put("subjects", subArr)

        val fArr = JSONArray()
        state.friends.take(50).forEach { f ->
            fArr.put(
                JSONObject()
                    .put("code", f.code.take(10))
                    .put("nickname", f.nickname.take(24))
                    .put("todayMinutes", f.todayMinutes)
                    .put("weeklyMinutes", f.weeklyMinutes)
                    .put("totalMinutes", f.totalMinutes)
                    .put("streakDays", f.streakDays)
                    .put("updatedDateKey", f.updatedDateKey.take(12))
            )
        }
        root.put("friends", fArr)
        return root.toString()
    }

    private fun decodeJson(raw: String): ManabyLocalState {
        val root = JSONObject(raw)
        val sessions = mutableListOf<LocalSessionRecord>()
        val sArr = root.optJSONArray("sessions")
        if (sArr != null) {
            for (i in 0 until sArr.length().coerceAtMost(500)) {
                val obj = sArr.optJSONObject(i) ?: continue
                val mins = obj.optInt("durationMinutes", 0).coerceIn(1, 720)
                sessions.add(
                    LocalSessionRecord(
                        id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                        subject = obj.optString("subject", "数学").take(24),
                        durationMinutes = mins,
                        note = obj.optString("note", "").take(120),
                        dateKey = obj.optString("dateKey", DateKeyUtil.todayKey()).take(12)
                    )
                )
            }
        }
        val tasks = mutableListOf<LocalTaskRecord>()
        val tArr = root.optJSONArray("tasks")
        if (tArr != null) {
            for (i in 0 until tArr.length().coerceAtMost(200)) {
                val obj = tArr.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim().take(80)
                if (title.isNotEmpty()) {
                    tasks.add(
                        LocalTaskRecord(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = title,
                            checked = obj.optBoolean("checked", false)
                        )
                    )
                }
            }
        }
        val subjects = mutableListOf<CustomSubject>()
        val subArr = root.optJSONArray("subjects")
        if (subArr != null) {
            for (i in 0 until subArr.length().coerceAtMost(30)) {
                val obj = subArr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim().take(24)
                if (name.isNotEmpty()) {
                    val colorHex = obj.optLong("colorHex", SubjectColorDefaults.palette.first())
                    subjects.add(
                        CustomSubject(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            name = name,
                            colorHex = colorHex
                        )
                    )
                }
            }
        }
        val friends = mutableListOf<SavedFriend>()
        val fArr = root.optJSONArray("friends")
        if (fArr != null) {
            for (i in 0 until fArr.length().coerceAtMost(50)) {
                val obj = fArr.optJSONObject(i) ?: continue
                val code = obj.optString("code", "").trim().uppercase().take(10)
                val nickname = obj.optString("nickname", "友達").trim().take(24)
                if (code.length >= 4 && nickname.isNotEmpty()) {
                    friends.add(
                        SavedFriend(
                            code = code,
                            nickname = nickname,
                            todayMinutes = obj.optInt("todayMinutes", 0).coerceIn(0, 1440),
                            weeklyMinutes = obj.optInt("weeklyMinutes", 0).coerceIn(0, 10080),
                            totalMinutes = obj.optInt("totalMinutes", 0).coerceIn(0, 1_000_000),
                            streakDays = obj.optInt("streakDays", 0).coerceIn(0, 3650),
                            updatedDateKey = obj.optString("updatedDateKey", "").take(12)
                        )
                    )
                }
            }
        }
        return ManabyLocalState(
            displayName = root.optString("displayName", "ユーザー").trim().take(40).ifEmpty { "ユーザー" },
            myFriendCode = root.optString("myFriendCode", "").trim().uppercase().take(10),
            friends = friends,
            dailyGoalMinutes = root.optInt("dailyGoalMinutes", 60).coerceIn(1, 600),
            goalSetDateKey = root.optString("goalSetDateKey", "").take(12),
            streakDays = root.optInt("streakDays", 0).coerceIn(0, 3650),
            lastStudyDate = root.optString("lastStudyDate", "").take(12),
            totalStudyMinutes = root.optInt("totalStudyMinutes", 0).coerceIn(0, 1_000_000),
            sessions = sessions,
            tasks = tasks,
            subjects = if (subjects.isNotEmpty()) subjects else SubjectColorDefaults.defaultSubjects,
            prepReminderEnabled = root.optBoolean("prepReminderEnabled", false),
            prepReminderHour = root.optInt("prepReminderHour", 21).coerceIn(0, 23),
            prepReminderMinute = root.optInt("prepReminderMinute", 0).coerceIn(0, 59)
        )
    }

    private fun generateShortCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) {
                append(chars[Random.nextInt(chars.length)])
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "manaby_local_data_v2"
        private const val KEY_STATE = "state_json"
        private const val KEY_SUBJECT_COLORS_V2 = "subject_colors_v2_applied"
        private const val CODE_PREFIX = "MANABY1:"
        private const val FRIEND_CODE_PREFIX = "MBF1:"
        private const val MAX_IMPORT_BYTES = 256 * 1024
    }
}
