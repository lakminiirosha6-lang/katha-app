package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.LocalKathaColors
import kotlin.math.abs

private val AvatarColors = listOf(
    Color(0xFF0E7C66),
    Color(0xFF1B6CA8),
    Color(0xFF7B4397),
    Color(0xFFD96459),
    Color(0xFF2B8A3E),
    Color(0xFFB36B00),
    Color(0xFF3B5BDB)
)

@Composable
fun KathaAvatar(
    name: String,
    photoUrl: String = "",
    size: Dp = 48.dp,
    isGroup: Boolean = false,
    isSelf: Boolean = false,
    online: Boolean = false,
    modifier: Modifier = Modifier
) {
    val kathaColors = LocalKathaColors.current
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "K"
    val colorIndex = abs(name.hashCode()) % AvatarColors.size
    val fallbackBg = when {
        isSelf -> MaterialTheme.colorScheme.primary
        isGroup -> MaterialTheme.colorScheme.secondaryContainer
        else -> AvatarColors[colorIndex]
    }
    val fallbackContent = when {
        isSelf -> MaterialTheme.colorScheme.onPrimary
        isGroup -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> Color.White
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(fallbackBg),
            contentAlignment = Alignment.Center
        ) {
            when {
                isSelf -> Icon(
                    imageVector = Icons.Filled.Bookmark,
                    contentDescription = stringResource(R.string.cd_avatar),
                    tint = fallbackContent,
                    modifier = Modifier.size(size * 0.48f)
                )
                isGroup -> Icon(
                    imageVector = Icons.Filled.Groups,
                    contentDescription = stringResource(R.string.cd_avatar),
                    tint = fallbackContent,
                    modifier = Modifier.size(size * 0.52f)
                )
                photoUrl.isNotBlank() -> AsyncImage(
                    model = photoUrl,
                    contentDescription = stringResource(R.string.cd_avatar),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                else -> Text(
                    text = initial,
                    color = fallbackContent,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.4f).sp
                )
            }
        }
        if (online && !isGroup && !isSelf) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(size * 0.28f)
                    .clip(CircleShape)
                    .background(kathaColors.onlineDot)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

@Composable
fun MessageStatusTick(
    isSeen: Boolean,
    isDelivered: Boolean,
    modifier: Modifier = Modifier
) {
    val kathaColors = LocalKathaColors.current
    val tint = if (isSeen) kathaColors.readTick else kathaColors.metaText
    val icon = if (isSeen || isDelivered) Icons.Filled.DoneAll else Icons.Filled.Done
    Icon(
        imageVector = icon,
        contentDescription = stringResource(R.string.cd_read_receipt),
        tint = tint,
        modifier = modifier.size(16.dp)
    )
}

@Composable
fun TypingDots(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "typing")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dots"
    )
    Row(
        modifier = modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { index ->
            val distance = kotlin.math.abs(phase - (index + 0.5f))
            val alpha = (1f - distance * 0.5f).coerceIn(0.3f, 1f)
            val dy = if (distance < 0.6f) (-2).dp else 0.dp
            Box(
                modifier = Modifier
                    .offset(y = dy)
                    .size(5.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF076C5A)): Color =
    try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
