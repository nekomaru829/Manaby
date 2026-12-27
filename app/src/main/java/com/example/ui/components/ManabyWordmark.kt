package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import com.example.R
import kotlin.math.roundToInt

/**
 * Renders the transparent Manaby wordmark PNG with exact typographic FirstBaseline/LastBaseline
 * aligned to the bottom of "Manab" (row 197 / 264), so the descender of "y" hangs naturally
 * below the baseline when paired with adjacent Text using Modifier.alignByBaseline().
 */
@Composable
fun ManabyWordmark(
    modifier: Modifier = Modifier,
    contentDescription: String = "Manaby"
) {
    Image(
        painter = painterResource(R.drawable.img_manaby_wordmark),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val baselineY = (placeable.height * BASELINE_FRACTION).roundToInt()
            layout(
                width = placeable.width,
                height = placeable.height,
                alignmentLines = mapOf(
                    FirstBaseline to baselineY,
                    LastBaseline to baselineY
                )
            ) {
                placeable.placeRelative(0, 0)
            }
        }
    )
}

// Measured from app/src/main/res/drawable/img_manaby_wordmark.png (897x264):
// "Mana" opaque pixels span y=10..197, descender of "y" extends to y=255.
private const val BASELINE_FRACTION = 197f / 264f
