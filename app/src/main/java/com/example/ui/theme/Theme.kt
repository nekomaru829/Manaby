package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.util.AppAccentColor

private fun buildLightScheme(accent: AppAccentColor) = lightColorScheme(
    primary = accent.lightPrimary,
    onPrimary = Color.White,
    primaryContainer = accent.lightContainer,
    onPrimaryContainer = accent.lightOnContainer,
    secondary = HintAmber,
    onSecondary = Color.White,
    secondaryContainer = HintAmberContainer,
    onSecondaryContainer = OnHintAmberContainer,
    tertiary = FreshMint,
    onTertiary = Color.White,
    tertiaryContainer = FreshMintContainer,
    onTertiaryContainer = OnFreshMintContainer,
    error = SoftCoral,
    onError = Color.White,
    errorContainer = SoftCoralContainer,
    onErrorContainer = OnSoftCoralContainer,
    background = DeskBackground,
    onBackground = InkPrimary,
    surface = DeskSurface,
    onSurface = InkPrimary,
    surfaceVariant = DeskSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = DeskOutline,
    outlineVariant = Color(0xFFE5EAF6)
)

private fun buildDarkScheme(accent: AppAccentColor) = darkColorScheme(
    primary = accent.darkPrimary,
    onPrimary = accent.darkOnPrimary,
    primaryContainer = accent.darkContainer,
    onPrimaryContainer = accent.darkOnContainer,
    secondary = AmberNightPrimary,
    onSecondary = Color(0xFF3E2400),
    secondaryContainer = AmberNightContainer,
    onSecondaryContainer = Color(0xFFFFE5A8),
    tertiary = MintNightPrimary,
    onTertiary = Color(0xFF052B17),
    tertiaryContainer = MintNightContainer,
    onTertiaryContainer = Color(0xFFCCFBE0),
    error = Color(0xFFFF8A9F),
    onError = Color(0xFF4D0016),
    background = NightBackground,
    onBackground = NightInkPrimary,
    surface = NightSurface,
    onSurface = NightInkPrimary,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightInkSecondary,
    outline = NightOutline,
    outlineVariant = Color(0xFF283556)
)

val ManabyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ManabyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentColor: AppAccentColor = AppAccentColor.BLUE,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) buildDarkScheme(accentColor) else buildLightScheme(accentColor)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ManabyShapes,
        content = content
    )
}
