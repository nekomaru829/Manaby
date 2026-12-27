package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

data class SimpleNavDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

/**
 * Minimalist floating pill bottom navigation bar inspired by the clean icons-only reference design.
 * Automatically adapts smoothly between light and dark themes.
 */
@Composable
fun FloatingPillNavBar(
    items: List<SimpleNavDestination>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val barBg = if (isDark) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    } else {
        Color.White.copy(alpha = 0.96f)
    }
    val borderColor = if (isDark) {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    } else {
        Color(0xFFDCE2EE)
    }
    val activeChipBg = if (isDark) Color.White else Color(0xFF111827)
    val activeIconTint = if (isDark) Color(0xFF111827) else Color.White
    val inactiveTint = if (isDark) Color(0xFF94A3B8) else Color(0xFF9CA3AF)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = barBg,
            shape = RoundedCornerShape(percent = 50),
            shadowElevation = if (isDark) 6.dp else 10.dp,
            modifier = Modifier
                .height(60.dp)
                .border(
                    width = 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(percent = 50)
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, item ->
                    val isSelected = idx == selectedIndex
                    val chipBg by animateColorAsState(
                        targetValue = if (isSelected) activeChipBg else Color.Transparent,
                        animationSpec = spring(),
                        label = "nav_chip_bg"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) activeIconTint else inactiveTint,
                        animationSpec = spring(),
                        label = "nav_icon_tint"
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true, radius = 24.dp),
                                onClick = { onSelect(idx) }
                            )
                            .testTag(item.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isSelected) 40.dp else 36.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(chipBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = iconTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
