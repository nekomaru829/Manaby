package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProfileCatalog

/**
 * Simple minimalist customizable avatar drawn cleanly with Compose Canvas.
 * Supports skin colors, simple accessories, emote badge, and optional smooth motion.
 */
@Composable
fun SimpleManabyAvatar(
    skinId: String,
    emoteId: String? = null,
    animId: String = ProfileCatalog.DEFAULT_ANIM,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    val skin = ProfileCatalog.skinById(skinId)
    val emote = emoteId?.let { ProfileCatalog.emoteById(it) }

    val transition = rememberInfiniteTransition(label = "avatar_anim")
    val floatOffset by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (animId == "anim_float") -6f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float"
    )
    val swingAngle by transition.animateFloat(
        initialValue = if (animId == "anim_swing") -7f else 0f,
        targetValue = if (animId == "anim_swing") 7f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "swing"
    )
    val pulseScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (animId == "anim_pulse") 1.24f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (animId == "anim_pulse") {
            Box(
                modifier = Modifier
                    .size(size)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                        alpha = (1.35f - pulseScale).coerceIn(0.15f, 0.45f)
                    }
                    .clip(CircleShape)
                    .background(skin.accentColor)
            )
        }

        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    translationY = floatOffset
                    rotationZ = swingAngle
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                val cx = w / 2f
                val cy = h * 0.54f
                val faceR = w * 0.40f

                // Outer circle body
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(skin.accentColor, skin.primaryColor),
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    ),
                    radius = faceR,
                    center = Offset(cx, cy)
                )

                // Simple rounded smiling visor/face
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.94f),
                    topLeft = Offset(cx - faceR * 0.72f, cy - faceR * 0.36f),
                    size = Size(faceR * 1.44f, faceR * 0.80f),
                    cornerRadius = CornerRadius(faceR * 0.40f, faceR * 0.40f)
                )

                // Cute dot eyes
                val eyeR = faceR * 0.11f
                val eyeY = cy - faceR * 0.01f
                drawCircle(
                    color = skin.primaryColor,
                    radius = eyeR,
                    center = Offset(cx - faceR * 0.28f, eyeY)
                )
                drawCircle(
                    color = skin.primaryColor,
                    radius = eyeR,
                    center = Offset(cx + faceR * 0.28f, eyeY)
                )

                // Simple smile arc
                val smilePath = Path().apply {
                    moveTo(cx - faceR * 0.16f, cy + faceR * 0.18f)
                    quadraticTo(
                        cx,
                        cy + faceR * 0.30f,
                        cx + faceR * 0.16f,
                        cy + faceR * 0.18f
                    )
                }
                drawPath(
                    path = smilePath,
                    color = skin.primaryColor,
                    style = Stroke(width = w * 0.042f, cap = StrokeCap.Round)
                )

                // Minimalist skin accessory on top
                when (skin.accessory) {
                    "leaf" -> {
                        val leaf = Path().apply {
                            moveTo(cx, cy - faceR * 0.92f)
                            quadraticTo(cx + faceR * 0.42f, cy - faceR * 1.25f, cx + faceR * 0.28f, cy - faceR * 0.72f)
                            close()
                        }
                        drawPath(leaf, color = Color(0xFF4ADE80))
                        drawLine(
                            color = Color(0xFF15803D),
                            start = Offset(cx, cy - faceR * 0.92f),
                            end = Offset(cx, cy - faceR * 0.68f),
                            strokeWidth = w * 0.04f,
                            cap = StrokeCap.Round
                        )
                    }
                    "star" -> {
                        drawCircle(
                            color = Color(0xFFFDE047),
                            radius = faceR * 0.17f,
                            center = Offset(cx + faceR * 0.56f, cy - faceR * 0.68f)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = faceR * 0.07f,
                            center = Offset(cx + faceR * 0.56f, cy - faceR * 0.68f)
                        )
                    }
                    "ribbon" -> {
                        val bowL = Path().apply {
                            moveTo(cx, cy - faceR * 0.88f)
                            lineTo(cx - faceR * 0.34f, cy - faceR * 1.08f)
                            lineTo(cx - faceR * 0.30f, cy - faceR * 0.72f)
                            close()
                        }
                        val bowR = Path().apply {
                            moveTo(cx, cy - faceR * 0.88f)
                            lineTo(cx + faceR * 0.34f, cy - faceR * 1.08f)
                            lineTo(cx + faceR * 0.30f, cy - faceR * 0.72f)
                            close()
                        }
                        drawPath(bowL, color = Color(0xFFF472B6))
                        drawPath(bowR, color = Color(0xFFF472B6))
                        drawCircle(color = Color(0xFFBE185D), radius = faceR * 0.09f, center = Offset(cx, cy - faceR * 0.88f))
                    }
                    "crown" -> {
                        val crown = Path().apply {
                            moveTo(cx - faceR * 0.38f, cy - faceR * 0.82f)
                            lineTo(cx - faceR * 0.32f, cy - faceR * 1.18f)
                            lineTo(cx - faceR * 0.10f, cy - faceR * 0.96f)
                            lineTo(cx, cy - faceR * 1.24f)
                            lineTo(cx + faceR * 0.10f, cy - faceR * 0.96f)
                            lineTo(cx + faceR * 0.32f, cy - faceR * 1.18f)
                            lineTo(cx + faceR * 0.38f, cy - faceR * 0.82f)
                            close()
                        }
                        drawPath(crown, color = Color(0xFFFBBF24))
                    }
                    "halo" -> {
                        drawRoundRect(
                            color = Color(0xFF67E8F9),
                            topLeft = Offset(cx - faceR * 0.42f, cy - faceR * 1.18f),
                            size = Size(faceR * 0.84f, faceR * 0.22f),
                            cornerRadius = CornerRadius(faceR * 0.14f, faceR * 0.14f),
                            style = Stroke(width = w * 0.05f)
                        )
                    }
                }
            }

            if (emote != null && size >= 48.dp) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(if (size >= 64.dp) 24.dp else 18.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(1.dp, skin.accentColor.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = emote.symbol,
                        fontSize = if (size >= 64.dp) 12.sp else 9.sp
                    )
                }
            }
        }
    }
}

@Composable
fun CustomizedProfileCard(
    displayName: String,
    bio: String,
    friendCode: String,
    skinId: String,
    bgId: String,
    emoteId: String,
    animId: String,
    todayMinutes: Long,
    streakDays: Long,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val bg = ProfileCatalog.bgById(bgId)
    val emote = ProfileCatalog.emoteById(emoteId)
    val primaryText = if (bg.isDarkSurface) Color(0xFFF8FAFC) else Color(0xFF141B2D)
    val secondaryText = if (bg.isDarkSurface) Color(0xFFCBD5E1) else Color(0xFF475569)

    val transition = rememberInfiniteTransition(label = "bg_shimmer")
    val shimmerX by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerX"
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(bg.startColor, bg.endColor)
                    )
                )
        ) {
            if (animId == "anim_shimmer") {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.linearGradient(
                                colorStops = arrayOf(
                                    (shimmerX - 0.18f).coerceIn(0f, 1f) to Color.Transparent,
                                    shimmerX.coerceIn(0f, 1f) to Color.White.copy(alpha = 0.28f),
                                    (shimmerX + 0.18f).coerceIn(0f, 1f) to Color.Transparent
                                )
                            )
                        )
                )
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SimpleManabyAvatar(
                        skinId = skinId,
                        emoteId = emoteId,
                        animId = animId,
                        size = 66.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = primaryText
                        )
                        if (bio.isNotBlank()) {
                            Text(
                                text = bio,
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryText
                            )
                        } else {
                            Text(
                                text = "${emote.symbol} ${emote.tagline}",
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryText
                            )
                        }
                        if (friendCode.isNotBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "ID: $friendCode",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (bg.isDarkSurface) Color(0xFF93C5FD) else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (trailing != null) {
                        trailing()
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = if (bg.isDarkSurface) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = primaryText,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "今日 ${todayMinutes}分",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = primaryText
                            )
                        }
                    }
                    Surface(
                        color = if (bg.isDarkSurface) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = Color(0xFFEA580C),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${streakDays}日連続",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = primaryText
                            )
                        }
                    }
                }
            }
        }
    }
}
