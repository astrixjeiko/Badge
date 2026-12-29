package com.astrix.badge.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.astrix.badge.R
import com.astrix.badge.ui.theme.LocalNeu
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

// The artwork is drawn on a 1024 x 1024 grid
private const val GRID = 1024f

// Each channel minus twice the brightness, plus 249: the dark base becomes the light page colour
private val LightArtwork = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.574f, -1.430f, -0.144f, 0f, 249f,
            -0.426f, -0.430f, -0.144f, 0f, 249f,
            -0.426f, -1.430f, 0.856f, 0f, 249f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

// The animated splash: the empty wallet icon fills with liquid while the app loads.
// The system splash shows only the dark background, so there is no still icon: this takes
// over at once, the icon fades in already filling, the liquid sways, and the pearl lights up.
@Composable
fun SplashOverlay(ready: Boolean, onFinished: () -> Unit) {
    val glow = ImageBitmap.imageResource(R.drawable.splash_glow)
    val vessel = ImageBitmap.imageResource(R.drawable.splash_vessel)
    val liquid = ImageBitmap.imageResource(R.drawable.splash_liquid)
    val front = ImageBitmap.imageResource(R.drawable.splash_front)
    val pearl = ImageBitmap.imageResource(R.drawable.splash_pearl)
    val background = ImageBitmap.imageResource(R.drawable.splash_bg)

    // Starts a little filled, so the liquid is on screen from the very first frame
    val progress = remember { Animatable(0.1f) }
    val appear = remember { Animatable(0f) }
    val intro = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    var filled by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        launch { appear.animateTo(1f, tween(200)) }
        launch { intro.animateTo(1f, tween(700)) }
        progress.animateTo(1f, tween(1900, easing = FastOutSlowInEasing))
        filled = true
    }
    // Leave once it is full and the app is ready to show
    LaunchedEffect(filled, ready) {
        if (filled && ready) {
            delay(300.milliseconds)
            exit.animateTo(1f, tween(420))
            onFinished()
        }
    }

    val infinite = rememberInfiniteTransition(label = "splash-loop")
    val wave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Restart),
        label = "wave"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "pearl-pulse"
    )

    val dark = LocalNeu.current.isDark

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - exit.value }
            .background(if (dark) Color(0xFF0E1217) else Color(0xFFE4E9EF))
            // Taps must not reach the app underneath
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        // The same artwork in both themes; light mode flips its brightness and keeps its colours
        Image(
            bitmap = background,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = if (dark) null else LightArtwork,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = intro.value }
        )
        Canvas(
            Modifier
                .align(Alignment.Center)
                .size(288.dp)
                .graphicsLayer {
                    // Fades in at once and grows a little as it fills
                    val s = (0.9f + 0.1f * progress.value) * (1f + 0.07f * exit.value)
                    scaleX = s
                    scaleY = s
                    alpha = appear.value
                }
        ) {
            val k = size.width / GRID
            val full = IntSize(size.width.roundToInt(), size.width.roundToInt())

            fun DrawScope.layer(image: ImageBitmap, alpha: Float = 1f) =
                drawImage(image, dstSize = full, alpha = alpha)

            layer(glow, intro.value * if (dark) 1f else 0.45f)
            layer(vessel)

            // The liquid rises from below the vessel, swaying side to side as it goes
            val rise = (1f - progress.value) * 440f * k
            val sway = sin(wave) * 12f * k
            val bob = cos(wave) * 4f * k
            val vesselShape = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = 171f * k, top = 210f * k, right = 803f * k, bottom = 814f * k,
                        cornerRadius = CornerRadius(112f * k)
                    )
                )
            }
            clipPath(vesselShape) {
                drawImage(
                    liquid,
                    dstOffset = IntOffset(sway.roundToInt(), (rise + bob).roundToInt()),
                    dstSize = full
                )
            }

            layer(front)

            // The pearl lights up as the vessel fills, then breathes
            val lit = progress.value * progress.value
            val breathe = 0.5f + 0.5f * sin(pulse)
            withTransform({
                scale(1f + 0.16f * breathe * progress.value, 1f + 0.16f * breathe * progress.value, Offset(688f * k, 512f * k))
            }) {
                layer(pearl, lit)
            }
        }
    }
}
