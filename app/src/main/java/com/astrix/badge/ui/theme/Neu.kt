package com.astrix.badge.ui.theme

import android.annotation.SuppressLint
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.withClip

// The holographic colors (blue, cyan, green, sky, violet), used for liquid, borders and glows
object Holo {
    val colors = listOf(
        Color(0xFF0284C7), Color(0xFF06B6D4), Color(0xFF10B981), Color(0xFF38BDF8), Color(0xFF8B5CF6)
    )
    val iridescent = listOf(
        Color(0xFF00D2FF), Color(0xFF2DD4BF), Color(0xFF34D399),
        Color(0xFF60A5FA), Color(0xFFC084FC), Color(0xFFF472B6)
    )
    val glow = Color(0xFF2DD4BF)

    fun diagonal(alpha: Float = 1f): Brush =
        Brush.linearGradient(iridescent.map { it.copy(alpha = alpha) })

    fun horizontal(alpha: Float = 1f): Brush =
        Brush.horizontalGradient(colors.map { it.copy(alpha = alpha) })
}

// Neumorphism: every surface is the same color as the page. Depth comes only from two soft,
// blurred shadows: a light one from the top-left and a dark one to the bottom-right.
@Immutable
class NeuPalette(
    val isDark: Boolean,
    val base: Color,      // the page
    val surface: Color,   // the middle tone of raised surfaces (a little lighter than the page)
    val sheen: Color,     // the faint shine at the top-left of raised surfaces
    val shade: Color,     // the darker bottom-right of raised surfaces
    val well: Color,      // the floor of sunken areas
    val light: Color,     // soft light shadow (top-left)
    val dark: Color,      // soft dark shadow (bottom-right)
    val glowA: Float
) {
    // Kept for the few places that draw their own wells (charts, switch tracks)
    val insetTop: Color get() = well
    val insetBottom: Color get() = base
}

val DarkNeu = NeuPalette(
    isDark = true,
    base = Color(0xFF14181F),
    surface = Color(0xFF1E232C),
    sheen = Color(0xFF262C37),
    shade = Color(0xFF171B22),
    well = Color(0xFF0F1217),
    light = Color(0x57363F4F),
    dark = Color(0xE006080B),
    glowA = 0.35f
)

val LightNeu = NeuPalette(
    isDark = false,
    base = Color(0xFFE4E9EF),
    surface = Color(0xFFEDF1F6),
    sheen = Color(0xFFF8FAFD),
    shade = Color(0xFFDCE3EB),
    well = Color(0xFFD6DDE6),
    light = Color(0xCCFFFFFF),
    dark = Color(0xD9A7B2C2),
    glowA = 0.2f
)

val LocalNeu = staticCompositionLocalOf { DarkNeu }

val NeuCorner = 22.dp

private fun Outline.toComposePath(): androidx.compose.ui.graphics.Path {
    val path = androidx.compose.ui.graphics.Path()
    when (this) {
        is Outline.Rounded -> path.addRoundRect(roundRect)
        is Outline.Rectangle -> path.addRect(rect)
        is Outline.Generic -> path.addPath(this.path)
    }
    return path
}

private fun Outline.toAndroidPath(): android.graphics.Path = toComposePath().asAndroidPath()

// Soft shadows need API 28+ on the hardware canvas; older phones get a flat surface
private val SoftShadowsSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

// A surface that stands out of the page
@SuppressLint("UnnecessaryComposedModifier")
fun Modifier.neuRaised(
    shape: Shape = RoundedCornerShape(NeuCorner),
    depth: Dp = 8.dp
): Modifier = composed {
    val n = LocalNeu.current
    drawWithCache {
        val path = shape.createOutline(size, layoutDirection, this).toAndroidPath()
        val offset = depth.toPx() * 0.45f
        val blur = depth.toPx() * 1.3f
        val composePath = shape.createOutline(size, layoutDirection, this).toComposePath()
        val sheen = Brush.linearGradient(
            colors = listOf(n.sheen, n.surface, n.shade),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )
        val rim = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = if (n.isDark) 0.10f else 0.7f), Color.Transparent, Color.Black.copy(alpha = if (n.isDark) 0.22f else 0.10f)),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )
        val rimStroke = Stroke(width = 1.dp.toPx())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        onDrawBehind {
            drawIntoCanvas { canvas ->
                val c = canvas.nativeCanvas
                paint.style = Paint.Style.FILL
                paint.color = n.surface.toArgb()
                if (SoftShadowsSupported) {
                    paint.setShadowLayer(blur, offset, offset, n.dark.toArgb())
                    c.drawPath(path, paint)
                    paint.setShadowLayer(blur, -offset, -offset, n.light.toArgb())
                    c.drawPath(path, paint)
                    paint.clearShadowLayer()
                }
                c.drawPath(path, paint)
            }
            // The faint shine across the surface, and a thin lit edge
            drawPath(composePath, sheen)
            drawPath(composePath, rim, style = rimStroke)
        }
    }
}

// A well pressed into the page: the same two shadows, drawn on the inside edges
@SuppressLint("UnnecessaryComposedModifier")
fun Modifier.neuInset(
    shape: Shape = RoundedCornerShape(NeuCorner - 4.dp),
    overContent: Boolean = false,
    depth: Dp = 6.dp
): Modifier = composed {
    val n = LocalNeu.current
    drawWithCache {
        val path = shape.createOutline(size, layoutDirection, this).toAndroidPath()
        val d = depth.toPx()
        val offset = d * 0.8f
        val blur = d * 1.4f
        val margin = (offset + blur) * 2f
        val darkFrame = android.graphics.Path().apply {
            fillType = android.graphics.Path.FillType.EVEN_ODD
            addRect(-margin, -margin, size.width + margin, size.height + margin, android.graphics.Path.Direction.CW)
            addPath(android.graphics.Path(path).also { it.offset(offset, offset) })
        }
        val lightFrame = android.graphics.Path().apply {
            fillType = android.graphics.Path.FillType.EVEN_ODD
            addRect(-margin, -margin, size.width + margin, size.height + margin, android.graphics.Path.Direction.CW)
            addPath(android.graphics.Path(path).also { it.offset(-offset, -offset) })
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val lightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (SoftShadowsSupported) {
            darkPaint.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
            lightPaint.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        }
        darkPaint.color = n.dark.toArgb()
        lightPaint.color = n.light.toArgb()
        fill.color = n.well.toArgb()
        val paintShadows: (android.graphics.Canvas) -> Unit = { c ->
            if (SoftShadowsSupported) {
                c.drawPath(darkFrame, darkPaint)
                c.drawPath(lightFrame, lightPaint)
            }
        }
        onDrawWithContent {
            // The surface, then (optionally) the content, then the inner shadows
            drawIntoCanvas { canvas ->
                val c = canvas.nativeCanvas
                c.withClip(path) {
                    drawPath(path, fill)
                    if (!overContent) paintShadows.invoke(this)
                }
            }
            drawContent()
            if (overContent) {
                drawIntoCanvas { canvas ->
                    val c = canvas.nativeCanvas
                    c.withClip(path) {
                        paintShadows.invoke(this)
                    }
                }
            }
        }
    }
}

// The thin holographic outline used on the selected item
fun Modifier.holoBorder(shape: Shape, width: Dp = 1.dp, alpha: Float = 0.9f): Modifier =
    this.border(width, Holo.diagonal(alpha), shape)

// Text fields: a shallow raised surface with a fine edge, which turns holographic while typing
@SuppressLint("UnnecessaryComposedModifier")
fun Modifier.neuField(shape: Shape, focused: Boolean): Modifier = composed {
    val n = LocalNeu.current
    val line = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    // Light mode uses a plain soft shadow, since the raised style's white edge reads as a glow
    val surface = if (n.isDark) Modifier.neuRaised(shape, 3.dp)
    else Modifier.shadow(2.dp, shape).background(n.sheen, shape)
    surface.then(if (focused) Modifier.holoBorder(shape, 1.5.dp) else Modifier.border(1.dp, line, shape))
}

// Primary buttons: a dark raised surface with a thin holographic outline, like the active tab
@SuppressLint("UnnecessaryComposedModifier")
fun Modifier.holoFill(shape: Shape, glow: Dp = 12.dp): Modifier =
    this
        .neuRaised(shape, (glow.value * 0.5f).dp)
        .holoBorder(shape, 1.dp, 0.9f)
