package com.example.util

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val wireValue: String, val label: String) {
    SYSTEM("SYSTEM", "システム"),
    LIGHT("LIGHT", "ライト"),
    DARK("DARK", "ダーク");

    companion object {
        fun fromRaw(raw: String?): AppThemeMode =
            entries.firstOrNull { it.wireValue == raw } ?: SYSTEM
    }
}

enum class AppAccentColor(
    val wireValue: String,
    val label: String,
    val lightPrimary: Color,
    val lightContainer: Color,
    val lightOnContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkContainer: Color,
    val darkOnContainer: Color
) {
    BLUE(
        wireValue = "BLUE",
        label = "ブルー",
        lightPrimary = Color(0xFF2D5BE3),
        lightContainer = Color(0xFFE0E8FF),
        lightOnContainer = Color(0xFF0F266A),
        darkPrimary = Color(0xFF91AEFF),
        darkOnPrimary = Color(0xFF0A1B4F),
        darkContainer = Color(0xFF1F3478),
        darkOnContainer = Color(0xFFDCE6FF)
    ),
    GREEN(
        wireValue = "GREEN",
        label = "グリーン",
        lightPrimary = Color(0xFF16A34A),
        lightContainer = Color(0xFFDCFCE7),
        lightOnContainer = Color(0xFF0A4722),
        darkPrimary = Color(0xFF6EE7A0),
        darkOnPrimary = Color(0xFF052E16),
        darkContainer = Color(0xFF144528),
        darkOnContainer = Color(0xFFCCFBE0)
    ),
    PURPLE(
        wireValue = "PURPLE",
        label = "パープル",
        lightPrimary = Color(0xFF7C3AED),
        lightContainer = Color(0xFFEDE9FE),
        lightOnContainer = Color(0xFF3B0764),
        darkPrimary = Color(0xFFC4B5FD),
        darkOnPrimary = Color(0xFF2E1065),
        darkContainer = Color(0xFF43217A),
        darkOnContainer = Color(0xFFEDE9FE)
    ),
    ORANGE(
        wireValue = "ORANGE",
        label = "オレンジ",
        lightPrimary = Color(0xFFEA580C),
        lightContainer = Color(0xFFFFEDD5),
        lightOnContainer = Color(0xFF6A2304),
        darkPrimary = Color(0xFFFDBA74),
        darkOnPrimary = Color(0xFF431407),
        darkContainer = Color(0xFF6E2D0A),
        darkOnContainer = Color(0xFFFFEDD5)
    ),
    ROSE(
        wireValue = "ROSE",
        label = "ローズ",
        lightPrimary = Color(0xFFE11D48),
        lightContainer = Color(0xFFFFE4E6),
        lightOnContainer = Color(0xFF6B0A1F),
        darkPrimary = Color(0xFFFDA4AF),
        darkOnPrimary = Color(0xFF4C0519),
        darkContainer = Color(0xFF701A31),
        darkOnContainer = Color(0xFFFFE4E6)
    ),
    TEAL(
        wireValue = "TEAL",
        label = "ティール",
        lightPrimary = Color(0xFF0D9488),
        lightContainer = Color(0xFFCCFBF1),
        lightOnContainer = Color(0xFF064E47),
        darkPrimary = Color(0xFF5EEAD4),
        darkOnPrimary = Color(0xFF042F2E),
        darkContainer = Color(0xFF11504A),
        darkOnContainer = Color(0xFFCCFBF1)
    );

    companion object {
        fun fromRaw(raw: String?): AppAccentColor =
            entries.firstOrNull { it.wireValue == raw } ?: BLUE
    }
}

object ThemePreferences {
    private const val PREFS_NAME = "manaby_theme_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_ACCENT_COLOR = "accent_color"

    fun loadThemeMode(context: Context): AppThemeMode {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppThemeMode.fromRaw(prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.wireValue))
    }

    fun saveThemeMode(context: Context, mode: AppThemeMode) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode.wireValue)
            .apply()
    }

    fun loadAccentColor(context: Context): AppAccentColor {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppAccentColor.fromRaw(prefs.getString(KEY_ACCENT_COLOR, AppAccentColor.BLUE.wireValue))
    }

    fun saveAccentColor(context: Context, accent: AppAccentColor) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACCENT_COLOR, accent.wireValue)
            .apply()
    }
}

@Composable
fun resolveDarkTheme(mode: AppThemeMode): Boolean = when (mode) {
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    AppThemeMode.LIGHT -> false
    AppThemeMode.DARK -> true
}
