package com.example.data

import androidx.compose.ui.graphics.Color

enum class ShopCategory(val label: String) {
    SKIN("スキン"),
    BACKGROUND("背景"),
    EMOTE("エモート"),
    ANIMATION("アニメ")
}

data class AvatarSkinItem(
    val id: String,
    val name: String,
    val description: String,
    val costPoints: Long,
    val primaryColor: Color,
    val accentColor: Color,
    val accessory: String // "none", "leaf", "star", "ribbon", "crown", "halo"
)

data class BgSkinItem(
    val id: String,
    val name: String,
    val description: String,
    val costPoints: Long,
    val startColor: Color,
    val endColor: Color,
    val isDarkSurface: Boolean = false
)

data class EmoteItem(
    val id: String,
    val name: String,
    val symbol: String,
    val tagline: String,
    val costPoints: Long
)

data class AnimItem(
    val id: String,
    val name: String,
    val description: String,
    val costPoints: Long
)

object ProfileCatalog {
    const val DEFAULT_SKIN = "skin_cobalt"
    const val DEFAULT_BG = "bg_desk"
    const val DEFAULT_EMOTE = "emote_hi"
    const val DEFAULT_ANIM = "anim_none"

    val defaultOwnedItems = listOf(DEFAULT_SKIN, DEFAULT_BG, DEFAULT_EMOTE, DEFAULT_ANIM)

    val skins = listOf(
        AvatarSkinItem(
            id = "skin_cobalt",
            name = "クラシックブルー",
            description = "マナビィの基本カラー",
            costPoints = 0L,
            primaryColor = Color(0xFF2D5BE3),
            accentColor = Color(0xFF91AEFF),
            accessory = "none"
        ),
        AvatarSkinItem(
            id = "skin_mint",
            name = "ミントリーフ",
            description = "集中力アップの爽やかグリーン",
            costPoints = 30L,
            primaryColor = Color(0xFF16A34A),
            accentColor = Color(0xFF86EFAC),
            accessory = "leaf"
        ),
        AvatarSkinItem(
            id = "skin_amber",
            name = "スターアンバー",
            description = "ひらめきの星付きイエロー",
            costPoints = 50L,
            primaryColor = Color(0xFFD97706),
            accentColor = Color(0xFFFDE047),
            accessory = "star"
        ),
        AvatarSkinItem(
            id = "skin_sakura",
            name = "サクラリボン",
            description = "やさしいピンクのシンプルスキン",
            costPoints = 60L,
            primaryColor = Color(0xFFEC4899),
            accentColor = Color(0xFFF9A8D4),
            accessory = "ribbon"
        ),
        AvatarSkinItem(
            id = "skin_crown",
            name = "ミッドナイトクラウン",
            description = "努力家の王冠スタイル",
            costPoints = 100L,
            primaryColor = Color(0xFF334155),
            accentColor = Color(0xFFFBBF24),
            accessory = "crown"
        ),
        AvatarSkinItem(
            id = "skin_aurora",
            name = "オーロラプロ",
            description = "きらめくヘイロー付き限定色",
            costPoints = 150L,
            primaryColor = Color(0xFF6366F1),
            accentColor = Color(0xFF22D3EE),
            accessory = "halo"
        )
    )

    val backgrounds = listOf(
        BgSkinItem(
            id = "bg_desk",
            name = "クリーンブルー",
            description = "落ち着いた基本のグラデーション",
            costPoints = 0L,
            startColor = Color(0xFFDAE6FF),
            endColor = Color(0xFFF4F7FF),
            isDarkSurface = false
        ),
        BgSkinItem(
            id = "bg_sunset",
            name = "サンセットピーチ",
            description = "放課後の夕焼けみたいな暖かさ",
            costPoints = 40L,
            startColor = Color(0xFFFFD8C2),
            endColor = Color(0xFFFFF1E6),
            isDarkSurface = false
        ),
        BgSkinItem(
            id = "bg_sky",
            name = "スカイブリーズ",
            description = "すっきり爽快な空色",
            costPoints = 40L,
            startColor = Color(0xFFBAE6FD),
            endColor = Color(0xFFE0F2FE),
            isDarkSurface = false
        ),
        BgSkinItem(
            id = "bg_forest",
            name = "フォレストミスト",
            description = "目にやさしい森の背景",
            costPoints = 60L,
            startColor = Color(0xFFBBF7D0),
            endColor = Color(0xFFECFDF5),
            isDarkSurface = false
        ),
        BgSkinItem(
            id = "bg_galaxy",
            name = "ギャラクシーナイト",
            description = "夜勉に映えるダーク宇宙背景",
            costPoints = 100L,
            startColor = Color(0xFF1E1B4B),
            endColor = Color(0xFF0F172A),
            isDarkSurface = true
        ),
        BgSkinItem(
            id = "bg_gold",
            name = "ゴールデングロウ",
            description = "達成感たっぷりのゴールド調",
            costPoints = 140L,
            startColor = Color(0xFFFDE68A),
            endColor = Color(0xFFFEF3C7),
            isDarkSurface = false
        )
    )

    val emotes = listOf(
        EmoteItem(id = "emote_hi", name = "やっほー", symbol = "👋", tagline = "今日もコツコツ！", costPoints = 0L),
        EmoteItem(id = "emote_fire", name = "メラメラ", symbol = "🔥", tagline = "連続記録チャレンジ中", costPoints = 25L),
        EmoteItem(id = "emote_spark", name = "ひらめき", symbol = "✨", tagline = "わかった！最高！", costPoints = 35L),
        EmoteItem(id = "emote_heart", name = "ファイト", symbol = "💙", tagline = "みんな一緒に頑張ろう", costPoints = 40L),
        EmoteItem(id = "emote_rocket", name = "ブースト", symbol = "🚀", tagline = "テスト前スパート！", costPoints = 60L),
        EmoteItem(id = "emote_trophy", name = "王者", symbol = "🏆", tagline = "目標達成目指すぞ！", costPoints = 90L)
    )

    val animations = listOf(
        AnimItem(id = "anim_none", name = "シンプル", description = "動きなしの落ち着いた表示", costPoints = 0L),
        AnimItem(id = "anim_float", name = "ふわふわ", description = "アバターがやさしく上下に浮かぶ", costPoints = 50L),
        AnimItem(id = "anim_pulse", name = "オーラ脈動", description = "背景リングがふんわり光って広がる", costPoints = 70L),
        AnimItem(id = "anim_swing", name = "るんるん", description = "アバターが小さく楽しそうに揺れる", costPoints = 80L),
        AnimItem(id = "anim_shimmer", name = "キラリ光沢", description = "カード全体に光のラインが流れる", costPoints = 120L)
    )

    fun skinById(id: String?): AvatarSkinItem =
        skins.firstOrNull { it.id == id } ?: skins.first()

    fun bgById(id: String?): BgSkinItem =
        backgrounds.firstOrNull { it.id == id } ?: backgrounds.first()

    fun emoteById(id: String?): EmoteItem =
        emotes.firstOrNull { it.id == id } ?: emotes.first()

    fun animById(id: String?): AnimItem =
        animations.firstOrNull { it.id == id } ?: animations.first()

    fun isOwned(itemId: String, cost: Long, ownedItems: List<String>): Boolean =
        cost == 0L || itemId in defaultOwnedItems || itemId in ownedItems
}
