package com.astrix.badge.ui.theme

import android.annotation.SuppressLint
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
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
    val base: Color,
    val light: Color,
    val dark: Color,
    val glowA: Float
) {
    // Kept for the few places that draw their own wells (charts, switch tracks)
    val insetTop: Color get() = dark.copy(alpha = 1f).let { base.mix(it, 0.35f) }
    val insetBottom: Color get() = base
}

private fun Color.mix(other: Color, amount: Float): Color = Color(
    red = red + (other.red - red) * amount,
    green = green + (other.green - green) * amount,
    blue = blue + (other.blue - blue) * amount,
    alpha = 1f
)

val DarkNeu = NeuPalette(
    isDark = true,
    base = Color(0xFF1A1E26),
    light = Color(0xFF2A303B),
    dark = Color(0xFF0B0D11),
    glowA = 0.35f
)

val LightNeu = NeuPalette(
    isDark = false,
    base = Color(0xFFE4E9EF),
    light = Color(0xFFFFFFFF),
    dark = Color(0xFFA7B2C2),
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
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        onDrawBehind {
            drawIntoCanvas { canvas ->
                val c = canvas.nativeCanvas
                paint.style = Paint.Style.FILL
                paint.color = n.base.toArgb()
                if (SoftShadowsSupported) {
                    paint.setShadowLayer(blur, offset, offset, n.dark.toArgb())
                    c.drawPath(path, paint)
                    paint.setShadowLayer(blur, -offset, -offset, n.light.toArgb())
                    c.drawPath(path, paint)
                    paint.clearShadowLayer()
                }
                c.drawPath(path, paint)
            }
        }
    }
}

// A well pressed into the page: the same two shadows, drawn on the inside edges
@SuppressLint("UnnecessaryComposedModifier")
fun Modifier.neuInset(
    shape: Shape = RoundedCornerShape(NeuCorner - 4.dp),
    overContent: Boolean = false
): Modifier = composed {
    val n = LocalNeu.current
    drawWithCache {
        val path = shape.createOutline(size, layoutDirection, this).toAndroidPath()
        val depth = 6.dp.toPx()
        val offset = depth * 0.8f
        val blur = depth * 1.4f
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
        fill.color = n.base.toArgb()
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

// A raised neumorphic surface with a faint holographic tint (primary buttons, the Custom tile).
// There is no outer glow: the tint stays soft and the depth comes from the shadows.
@SuppressLint("UnnecessaryComposedModifier")
fun Modifier.holoFill(shape: Shape, glow: Dp = 12.dp): Modifier =
    this
        .neuRaised(shape, (glow.value * 0.5f).dp)
        .background(Holo.diagonal(0.17f), shape)
