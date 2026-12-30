package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val KathaLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldMintContainer,
    onPrimaryContainer = EmeraldOnMint,
    secondary = EmeraldBright,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F4DF),
    onSecondaryContainer = Color(0xFF0A3921),
    tertiary = SkyReadBlue,
    onTertiary = Color.White,
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = InkSecondary,
    outline = OutlineLight,
    outlineVariant = Color(0xFFE5ECE6),
    error = ErrorCoral,
    onError = Color.White,
    errorContainer = ErrorCoralLight,
    onErrorContainer = Color(0xFF410002),
    surfaceContainerLow = Color(0xFFF3F6F3),
    surfaceContainer = Color(0xFFEDF2EE),
    surfaceContainerHigh = Color(0xFFE4ECE6)
)

private val KathaDarkColorScheme = darkColorScheme(
    primary = NightPrimary,
    onPrimary = NightOnPrimary,
    primaryContainer = NightOutgoingBubble,
    onPrimaryContainer = Color(0xFFD1F9E3),
    secondary = EmeraldBright,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF143C2E),
    onSecondaryContainer = Color(0xFFCFF7DE),
    tertiary = SkyReadBlue,
    onTertiary = Color.Black,
    background = NightForestBg,
    onBackground = NightTextPrimary,
    surface = NightForestSurface,
    onSurface = NightTextPrimary,
    surfaceVariant = NightForestElevated,
    onSurfaceVariant = NightTextSecondary,
    outline = NightOutline,
    outlineVariant = Color(0xFF1D2C31),
    error = Color(0xFFFF897D),
    onError = Color(0xFF601410),
    surfaceContainerLow = Color(0xFF101B1E),
    surfaceContainer = Color(0xFF152226),
    surfaceContainerHigh = Color(0xFF1D2D32)
)

@Immutable
data class KathaExtendedColors(
    val outgoingBubble: Color,
    val onOutgoingBubble: Color,
    val incomingBubble: Color,
    val onIncomingBubble: Color,
    val chatCanvas: Color,
    val readTick: Color,
    val unreadBadge: Color,
    val onlineDot: Color,
    val metaText: Color,
    val replyStripe: Color,
    val quoteBackground: Color,
    val isDark: Boolean
)

val LocalKathaColors = staticCompositionLocalOf {
    KathaExtendedColors(
        outgoingBubble = EmeraldMintContainer,
        onOutgoingBubble = InkPrimary,
        incomingBubble = SurfaceWhite,
        onIncomingBubble = InkPrimary,
        chatCanvas = SandCanvasLight,
        readTick = SkyReadBlue,
        unreadBadge = EmeraldBright,
        onlineDot = EmeraldBright,
        metaText = InkMuted,
        replyStripe = EmeraldPrimary,
        quoteBackground = Color(0x14076C5A),
        isDark = false
    )
}

private val KathaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KathaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isSinhala: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) KathaDarkColorScheme else KathaLightColorScheme
    val extendedColors = if (darkTheme) {
        KathaExtendedColors(
            outgoingBubble = NightOutgoingBubble,
            onOutgoingBubble = NightTextPrimary,
            incomingBubble = NightIncomingBubble,
            onIncomingBubble = NightTextPrimary,
            chatCanvas = NightForestBg,
            readTick = SkyReadBlue,
            unreadBadge = NightPrimary,
            onlineDot = NightPrimary,
            metaText = NightTextSecondary,
            replyStripe = NightPrimary,
            quoteBackground = Color(0x282CD482),
            isDark = true
        )
    } else {
        KathaExtendedColors(
            outgoingBubble = EmeraldMintContainer,
            onOutgoingBubble = InkPrimary,
            incomingBubble = SurfaceWhite,
            onIncomingBubble = InkPrimary,
            chatCanvas = SandCanvasLight,
            readTick = SkyReadBlue,
            unreadBadge = EmeraldBright,
            onlineDot = EmeraldBright,
            metaText = InkMuted,
            replyStripe = EmeraldPrimary,
            quoteBackground = Color(0x14076C5A),
            isDark = false
        )
    }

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

    CompositionLocalProvider(LocalKathaColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = kathaTypography(isSinhala = isSinhala),
            shapes = KathaShapes,
            content = content
        )
    }
}
