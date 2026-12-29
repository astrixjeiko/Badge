package com.astrix.badge.ui.theme

import android.annotation.SuppressLint
import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import android.graphics.Color as AndroidColor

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

// The System / Light / Dark choice from Settings (the home-screen widgets follow the phone's theme)
object ThemeStore {
    const val SYSTEM = 0
    const val LIGHT = 1
    const val DARK = 2

    var mode by mutableIntStateOf(SYSTEM)
        private set

    fun load(context: Context) {
        mode = context.getSharedPreferences("badge_prefs", Context.MODE_PRIVATE)
            .getInt("theme_mode", SYSTEM)
    }

    fun set(context: Context, value: Int) {
        context.getSharedPreferences("badge_prefs", Context.MODE_PRIVATE)
            .edit { putInt("theme_mode", value) }
        mode = value
        applyToSystem(context)
    }

    // Android draws its own first splash before the app runs, so it has to be told the choice.
    // Possible from Android 12; older versions follow the phone for that first instant.
    fun applyToSystem(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        context.getSystemService(UiModeManager::class.java)?.setApplicationNightMode(
            when (mode) {
                LIGHT -> UiModeManager.MODE_NIGHT_NO
                DARK -> UiModeManager.MODE_NIGHT_YES
                else -> UiModeManager.MODE_NIGHT_AUTO
            }
        )
    }
}

@SuppressLint("RememberReturnType")
@Composable
fun BadgeTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    remember { ThemeStore.load(context) }
    // Also covers a choice saved before the system was told about it
    LaunchedEffect(Unit) { ThemeStore.applyToSystem(context) }
    val darkTheme = when (ThemeStore.mode) {
        ThemeStore.LIGHT -> false
        ThemeStore.DARK -> true
        else -> isSystemInDarkTheme()
    }

    // Fully transparent system bars, so the app's own background runs behind them. The explicit
    // light/dark styles also stop Android adding its tinted strip behind the navigation buttons.
    val view = LocalView.current
    DisposableEffect(darkTheme) {
        val style = if (darkTheme) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        (view.context as? ComponentActivity)?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose { }
    }

    CompositionLocalProvider(LocalNeu provides (if (darkTheme) DarkNeu else LightNeu)) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = Typography,
            shapes = BadgeShapes
        ) {
            // No ripple or highlight on press anywhere; buttons give their own feedback instead
            CompositionLocalProvider(
                LocalIndication provides NoIndication,
                LocalContentColor provides MaterialTheme.colorScheme.onSurface,
                content = content
            )
        }
    }
}

// An indication that draws nothing
object NoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = object : Modifier.Node() {}
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = -1
}
