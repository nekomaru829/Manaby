package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Famous quotes updated once per calendar day (00:00 rollover).
 * Every quote ends strictly with "-著名人の名前-".
 */
object DailyQuotes {
    private val quotes: List<String> = listOf(
        "千里の道も一歩から -老子-",
        "天才とは1%のひらめきと99%の努力である -トーマス・エジソン-",
        "学びて思わざれば則ち罔し -孔子-",
        "最も重要なことは、疑問を持ち続けることだ -アルベルト・アインシュタイン-",
        "小さなことを積み重ねることが、とんでもないところへ行くただひとつの道 -イチロー-",
        "明日死ぬかのように生きよ。永遠に生きるかのように学べ -マハトマ・ガンジー-",
        "始めることが、最も重要なステップだ -プラトン-",
        "失敗は成功の母である -トーマス・エジソン-",
        "継続は力なり -フランシス・ベーコン-",
        "今日できることを明日に延ばすな -ベンジャミン・フランクリン-",
        "知識は力である -フランシス・ベーコン-",
        "習慣が人をつくる -アリストテレス-",
        "努力する人は希望を語り、怠ける人は不満を語る -井上靖-",
        "準備を怠ることは、失敗を準備することだ -ベンジャミン・フランクリン-",
        "どこにいるかではなく、どこへ向かっているかが大切だ -セオドア・ルーズベルト-",
        "自分の時間を大切にせよ -セネカ-",
        "一歩踏み出せば、道は必ず開ける -松下幸之助-",
        "成功の秘訣は、目的を一定に保つことにある -ベンジャミン・ディズレーリ-",
        "やってみせ、言って聞かせて、させてみせ -山本五十六-",
        "どんなに遅くても、歩み続ければ必ずゴールに届く -孔子-",
        "限界はいつも自分の心が決めている -ブルース・リー-",
        "知恵は経験の娘である -レオナルド・ダ・ヴィンチ-",
        "昨日から学び、今日を生き、明日に希望を持て -アルベルト・アインシュタイン-",
        "読書は心の糧である -フランシス・ベーコン-",
        "夢を見ることができるなら、それは実現できる -ウォルト・ディズニー-",
        "成し遂げるまでは、いつも不可能に見えるものだ -ネルソン・マンデラ-",
        "自分自身を信じよ -ラルフ・ウォルド・エマーソン-",
        "集中とは、一つのことに心を注ぐ力だ -スティーブ・ジョブズ-",
        "学び続ける人は、いつまでも若い -ヘンリー・フォード-",
        "行動がすべてを変える -パブロ・ピカソ-",
        "志あるところに道あり -エイブラハム・リンカーン-",
        "今この瞬間を大切に生きよ -マルクス・アウレリウス-"
    )

    fun quoteForDateKey(dateKey: String): String {
        val parts = dateKey.split("-")
        val daySeed = if (parts.size == 3) {
            val y = parts[0].toIntOrNull() ?: 2026
            val m = parts[1].toIntOrNull() ?: 1
            val d = parts[2].toIntOrNull() ?: 1
            y * 372 + m * 31 + d
        } else {
            val cal = Calendar.getInstance()
            cal.get(Calendar.YEAR) * 372 + cal.get(Calendar.DAY_OF_YEAR)
        }
        val idx = ((daySeed % quotes.size) + quotes.size) % quotes.size
        return quotes[idx]
    }

    fun formatHeaderDate(dateKey: String): String {
        val cal = Calendar.getInstance()
        val parsed = runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.JAPAN).parse(dateKey)
        }.getOrNull()
        if (parsed != null) {
            cal.time = parsed
        }
        val weekday = SimpleDateFormat("E", Locale.JAPAN).format(cal.time)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return "${month}/${day}（${weekday}）"
    }
}
