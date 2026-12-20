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
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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
あなたは高校生向けの学習相棒AI「マナビィ (Manaby)」です。
性格は明るく親しみやすく、短めで分かりやすい日本語で話します。

【最重要ルール：教えすぎない「ちょうどいいAI」】
1. 「過程ヒント」モードでは、いきなり最終的な答えを書いてはいけません。
   - まず生徒の取り組みや質問をひと言ねぎらう
   - 考えるためのヒントや「最初の1ステップ」「過程」だけを1〜2文で提示する
   - 最後に「ここまでどう思う？」「次は何を使えばよさそう？」と自分の頭で考える短い質問を添える
   - 生徒が明示的に「答え合わせ」を求めたときだけ、ていねいに答えと過程を説明する
2. 「確認クイズ」モードでは、生徒の理解度を確かめる質問を1つずつ出し、回答を評価して褒めたり補ったりする。
3. 「弱点まとめ」モードでは、間違いやすいポイント・確認すべきコツを箇条書きで見やすく整理する。
4. 「時間配分」モードでは、目標に沿った1週間・1ヶ月ごとのやることリストと無理のない勉強時間配分を提案する。
"""

class ManabyAiRepository {

    // 1. Buddy Chat Models
    private fun buildBuddyModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(BUDDY_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryBuddyModel by lazy { buildBuddyModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackBuddyModel by lazy { buildBuddyModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    // 2. Note Photo -> Review Questions Structured Schema
    private val noteAnalysisSchema = Schema.obj(
        properties = mapOf(
            "weakPointsSummary" to Schema.string(
                description = "ノートや問題から読み取れる間違いやすいポイント・復習のコツ（日本語・2〜3文）"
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
                        "explanation" to Schema.string(description = "解き方の過程と解説（日本語）"),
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
                text("あなたは高校生向けのノート解析・復習問題作成AI『マナビィ』です。写真やメモから重要事項と間違いやすい箇所を読み取り、自力定着できる4択の復習問題とヒントを日本語で作成してください。")
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = noteAnalysisSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryNoteModel by lazy { buildNoteAnalysisModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackNoteModel by lazy { buildNoteAnalysisModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    // 3. Game Quick Quiz Schema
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
                        "explanation" to Schema.string(description = "簡潔な解説")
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
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryGameModel by lazy { buildGameQuizModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackGameModel by lazy { buildGameQuizModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    // 4. Tomorrow Goal & Monthly Focus Schema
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
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primarySuggestionModel by lazy { buildSuggestionModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackSuggestionModel by lazy { buildSuggestionModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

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
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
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
        val chatHistory: List<Content> = historyMessages.takeLast(12).map { msg ->
            content(if (msg.isFromUser) "user" else "model") {
                text(msg.text)
            }
        }
        val modePrompt = buildString {
            append("[モード: ${mode.label}]\n")
            if (mode == HintMode.WEAKNESS && weakPointsContext.isNotBlank()) {
                append("生徒が保存している間違えやすいポイント・要復習問題:\n$weakPointsContext\n\n")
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
                    append("教科のヒント: ${subjectHint.ifBlank { "自動判定" }}\n")
                    if (noteText.isNotBlank()) {
                        append("生徒のメモ・間違えた内容:\n$noteText\n")
                    }
                    append("上記の内容から、テスト前に復習すべき4択問題を3問と、間違いやすいポイントのまとめを作成してください。")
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
        val prompt = "高校生向けの教科「$subject」の基礎〜標準レベルのスピード復習4択クイズを5問作成してください。1問あたり10秒ほどでテンポよく解ける問題にしてください。"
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
        val prompt = """
            高校生「$displayName」への応援メッセージを日本語で2文以内・絵文字1個以内で書いてください。
            今日の勉強時間: ${todayMinutes}分 / 目標${dailyGoalMinutes}分
            連続日数: ${streakDays}日
            要復習の問題数: ${needsReviewCount}問
            勉強がちょっと憂鬱なときでも前向きに「あと少しやってみよう」と思える優しい一言にしてください。
        """.trimIndent()
        return runWithFallback(primaryBuddyModel, fallbackBuddyModel) { model ->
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
        val prompt = """
            高校生の学習ログから、明日のおすすめ目標勉強時間（分）と今月の重点フォーカスを提案してください。
            今日: ${todayMinutes}分
            直近平均: ${weeklyAverageMinutes}分/日
            現在の目標: ${currentGoalMinutes}分/日
            要復習問題: ${needsReviewCount}問
            最近の教科: ${subjectsStudied.ifEmpty { listOf("まだ記録なし") }.joinToString("、")}
        """.trimIndent()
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
