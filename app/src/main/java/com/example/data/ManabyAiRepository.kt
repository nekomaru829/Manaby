package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ManabyAiRepo"
// Latency-first configuration: gemini-3.5-flash-lite with ThinkingLevel.MINIMAL responds fastest
private const val FAST_PRIMARY_MODEL = "gemini-3.5-flash-lite"
private const val FALLBACK_MODEL = "gemini-4-hydrogen"
private const val PRIMARY_TIMEOUT_MS = 18_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val BUDDY_SYSTEM_PROMPT = """
あなたは高校生向けのシンプルな学習相棒AI「Manaby AI」です。短く親しみやすい日本語でテンポよく返答します。
- いきなり最終的な答えを書かず、まずひと言ねぎらい、最初の1ステップやヒントを1〜2文だけ出し、最後に考えるための短い質問を添える。「答え合わせ」を明示的に頼まれたときだけ答えと解説を示す。
"""

class ManabyAiRepository {

    // 1. Buddy Chat Models (ultra-fast primary)
    private fun buildBuddyModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(BUDDY_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryBuddyModel by lazy { buildBuddyModel(FAST_PRIMARY_MODEL, ThinkingLevel.MINIMAL) }
    private val fallbackBuddyModel by lazy { buildBuddyModel(FALLBACK_MODEL, ThinkingLevel.LOW) }

    // 2. Cheering Message Models (tiny token budget for instant reply)
    private fun buildCheerModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 256
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryCheerModel by lazy { buildCheerModel(FAST_PRIMARY_MODEL, ThinkingLevel.MINIMAL) }
    private val fallbackCheerModel by lazy { buildCheerModel(FALLBACK_MODEL, ThinkingLevel.LOW) }

    // 3. Note Photo -> Review Questions Structured Schema
    private val noteAnalysisSchema = Schema.obj(
        properties = mapOf(
            "weakPointsSummary" to Schema.string(
                description = "ノートや問題から読み取れる間違いやすいポイント・復習のコツ（日本語・2文以内）"
            ),
            "questions" to Schema.array(
                description = "生成する復習問題（3問）",
                items = Schema.obj(
                    properties = mapOf(
                        "subject" to Schema.string(description = "教科名（数学/英語/国語/理科/社会/情報のいずれか）"),
                        "question" to Schema.string(description = "復習問題の本文（日本語）"),
                        "choices" to Schema.array(
                            items = Schema.string(),
                            description = "4択の選択肢（必ず4つ）"
                        ),
                        "answerIndex" to Schema.integer(description = "正解の選択肢インデックス（0〜3）"),
                        "explanation" to Schema.string(description = "簡潔な解説（日本語）"),
                        "mistakePoint" to Schema.string(description = "つまずきやすい注意点（1文）"),
                        "hint" to Schema.string(description = "答えを言わないちょうどいいヒント（1文）")
                    )
                )
            )
        )
    )

    private fun buildNoteAnalysisModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text("高校生向けのノート解析・復習問題作成AI『マナビィ』として、写真やメモから4択の復習問題3問とヒントを簡潔な日本語で作成してください。")
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = noteAnalysisSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryNoteModel by lazy { buildNoteAnalysisModel(FAST_PRIMARY_MODEL, ThinkingLevel.MINIMAL) }
    private val fallbackNoteModel by lazy { buildNoteAnalysisModel(FALLBACK_MODEL, ThinkingLevel.LOW) }

    // 4. Game Quick Quiz Schema
    private val gameQuizSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                description = "60秒スピード学習ゲーム用の4択クイズ（5問）",
                items = Schema.obj(
                    properties = mapOf(
                        "subject" to Schema.string(description = "教科名"),
                        "question" to Schema.string(description = "短くてテンポよく解ける問題文"),
                        "choices" to Schema.array(
                            items = Schema.string(),
                            description = "4つの選択肢"
                        ),
                        "answerIndex" to Schema.integer(description = "正解インデックス（0〜3）"),
                        "explanation" to Schema.string(description = "簡潔な解説（1文）")
                    )
                )
            )
        )
    )

    private fun buildGameQuizModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = gameQuizSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryGameModel by lazy { buildGameQuizModel(FAST_PRIMARY_MODEL, ThinkingLevel.MINIMAL) }
    private val fallbackGameModel by lazy { buildGameQuizModel(FALLBACK_MODEL, ThinkingLevel.LOW) }

    // 5. Tomorrow Goal & Monthly Focus Schema
    private val suggestionSchema = Schema.obj(
        properties = mapOf(
            "goalMinutes" to Schema.integer(description = "明日のおすすめ勉強時間（分、15〜180）"),
            "reason" to Schema.string(description = "理由と応援メッセージ（1〜2文）"),
            "monthlyFocus" to Schema.string(description = "今月やるべき重点ポイント（1〜2文）")
        )
    )

    private fun buildSuggestionModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = suggestionSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primarySuggestionModel by lazy { buildSuggestionModel(FAST_PRIMARY_MODEL, ThinkingLevel.MINIMAL) }
    private val fallbackSuggestionModel by lazy { buildSuggestionModel(FALLBACK_MODEL, ThinkingLevel.LOW) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Fast primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Fast primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamBuddyReply(
        historyMessages: List<ChatMessage>,
        userMessage: String,
        mode: HintMode,
        attachedImage: Bitmap?,
        weakPointsContext: String,
        onPartial: (String) -> Unit
    ): String {
        val chatHistory: List<Content> = historyMessages.takeLast(6).map { msg ->
            content(if (msg.isFromUser) "user" else "model") {
                text(msg.text)
            }
        }
        val modePrompt = buildString {
            append("[モード: ${mode.label}]\n")
            if (mode == HintMode.WEAKNESS && weakPointsContext.isNotBlank()) {
                append("要復習メモ:\n$weakPointsContext\n\n")
            }
            append(userMessage.ifBlank { "この写真の問題についてヒントをください。" })
        }
        val promptContent = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(modePrompt)
        }

        return runWithFallback(primaryBuddyModel, fallbackBuddyModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun generateReviewFromNote(
        subjectHint: String,
        noteText: String,
        noteImage: Bitmap?
    ): NoteAnalysisResult {
        val promptContent = content("user") {
            if (noteImage != null) {
                image(noteImage)
            }
            text(
                buildString {
                    append("教科: ${subjectHint.ifBlank { "自動判定" }}\n")
                    if (noteText.isNotBlank()) {
                        append("メモ:\n$noteText\n")
                    }
                    append("4択の復習問題3問と間違いやすいポイントを作成してください。")
                }
            )
        }

        val jsonString = runWithFallback(primaryNoteModel, fallbackNoteModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val root = JSONObject(jsonString)
        val summary = root.optString("weakPointsSummary", "重要な公式や条件の見落としに注意して復習しよう。")
        val qArr = root.optJSONArray("questions")
        val drafts = mutableListOf<GeneratedReviewDraft>()
        if (qArr != null) {
            for (i in 0 until qArr.length()) {
                val obj = qArr.getJSONObject(i)
                val cArr = obj.optJSONArray("choices")
                val choices = mutableListOf<String>()
                if (cArr != null) {
                    for (j in 0 until cArr.length()) {
                        choices.add(cArr.optString(j))
                    }
                }
                drafts.add(
                    GeneratedReviewDraft(
                        subject = obj.optString("subject", subjectHint.ifBlank { "数学" }),
                        question = obj.optString("question", ""),
                        choices = choices,
                        answerIndex = obj.optInt("answerIndex", 0).coerceIn(0, (choices.size - 1).coerceAtLeast(0)),
                        explanation = obj.optString("explanation", ""),
                        mistakePoint = obj.optString("mistakePoint", ""),
                        hint = obj.optString("hint", "")
                    )
                )
            }
        }
        return NoteAnalysisResult(summary, drafts.filter { it.question.isNotBlank() })
    }

    suspend fun generateQuickGameQuestions(subject: String): List<GameQuestion> {
        val prompt = "高校生向け「$subject」のスピード復習4択クイズを5問作成してください。短くテンポよく解ける問題にしてください。"
        val jsonString = runWithFallback(primaryGameModel, fallbackGameModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val root = JSONObject(jsonString)
        val arr = root.optJSONArray("questions") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.getJSONObject(i)
            val cArr = obj.optJSONArray("choices") ?: return@mapNotNull null
            val choices = (0 until cArr.length()).map { cArr.optString(it) }.filter { it.isNotBlank() }
            if (choices.size < 2) return@mapNotNull null
            GameQuestion(
                subject = obj.optString("subject", subject),
                question = obj.optString("question", ""),
                choices = choices,
                answerIndex = obj.optInt("answerIndex", 0).coerceIn(0, choices.lastIndex),
                explanation = obj.optString("explanation", "")
            )
        }.filter { it.question.isNotBlank() }
    }

    suspend fun generateCheeringMessage(
        displayName: String,
        todayMinutes: Long,
        dailyGoalMinutes: Long,
        streakDays: Long,
        needsReviewCount: Int
    ): String {
        val prompt = "高校生「$displayName」へ短い応援メッセージ（1〜2文・絵文字1個以内）。今日${todayMinutes}/${dailyGoalMinutes}分、連続${streakDays}日、要復習${needsReviewCount}問。"
        return runWithFallback(primaryCheerModel, fallbackCheerModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().trim()
        }
    }

    suspend fun generateTomorrowSuggestion(
        todayMinutes: Long,
        weeklyAverageMinutes: Long,
        currentGoalMinutes: Long,
        needsReviewCount: Int,
        subjectsStudied: List<String>
    ): TomorrowSuggestion {
        val prompt = "今日${todayMinutes}分、平均${weeklyAverageMinutes}分/日、目標${currentGoalMinutes}分、要復習${needsReviewCount}問、教科:${subjectsStudied.ifEmpty { listOf("なし") }.joinToString("、")}。明日のおすすめ勉強時間と今月の重点を簡潔に提案。"
        val jsonString = runWithFallback(primarySuggestionModel, fallbackSuggestionModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val root = JSONObject(jsonString)
        return TomorrowSuggestion(
            goalMinutes = root.optInt("goalMinutes", currentGoalMinutes.toInt().coerceIn(15, 180)).coerceIn(15, 180),
            reason = root.optString("reason", "無理のないペースで毎日続けてみよう！"),
            monthlyFocus = root.optString("monthlyFocus", "間違えた問題を週末にまとめて再挑戦しよう。")
        )
    }
}
