package com.astrix.badge.ui.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.unit.dp

val DarkColors = darkColorScheme(
    primary = BadgeTeal,
    onPrimary = Color(0xFF06221D),
    primaryContainer = Color(0xFF12453D),
    onPrimaryContainer = Color(0xFFBFF2E9),
    secondary = Color(0xFF7FCDC4),
    onSecondary = Color(0xFF0B2B27),
    secondaryContainer = Color(0xFF1F3A37),
    onSecondaryContainer = Color(0xFFD3EEEA),
    tertiary = Color(0xFFA8DDD6),
    background = Color(0xFF14181F),
    onBackground = Color(0xFFE8EEF4),
    surface = Color(0xFF14181F),
    onSurface = Color(0xFFE8EEF4),
    surfaceVariant = Color(0xFF1E232C),
    onSurfaceVariant = Color(0xFF9AA5B4),
    surfaceContainerLowest = Color(0xFF11141A),
    surfaceContainerLow = Color(0xFF161A21),
    surfaceContainer = Color(0xFF1A1E26),
    surfaceContainerHigh = Color(0xFF1E232C),
    surfaceContainerHighest = Color(0xFF222731),
    outline = Color(0xFF5E6A7A),
    outlineVariant = Color(0xFF2B323D)
)

val LightColors = lightColorScheme(
    primary = Color(0xFF0F8F7B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2F4EE),
    onPrimaryContainer = Color(0xFF00201B),
    secondary = Color(0xFF4A6561),
    onSecondary = Color.White,
    secondaryContainer = BadgeMint,
    onSecondaryContainer = Color(0xFF05201C),
    background = Color(0xFFE4E9EF),
    onBackground = Color(0xFF141D1C),
    surface = Color(0xFFE4E9EF),
    onSurface = Color(0xFF141D1C),
    surfaceVariant = Color(0xFFDDE5EC),
    onSurfaceVariant = Color(0xFF47525E),
    surfaceContainerLowest = Color(0xFFF6F9FB),
    surfaceContainerLow = Color(0xFFEFF3F7),
    surfaceContainer = Color(0xFFE4E9EF),
    surfaceContainerHigh = Color(0xFFE3E9EF),
    surfaceContainerHighest = Color(0xFFDDE5EC),
    outline = Color(0xFF6F7977),
    outlineVariant = Color(0xFFBFC9C6)
)

private val BadgeShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun BadgeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalNeu provides (if (darkTheme) DarkNeu else LightNeu)) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = Typography,
            shapes = BadgeShapes
        ) {
            // No ripple or highlight on press anywhere; buttons give their own feedback instead
            CompositionLocalProvider(LocalIndication provides NoIndication, content = content)
        }
    }
}

// An indication that draws nothing
object NoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = object : Modifier.Node() {}
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = -1
}
