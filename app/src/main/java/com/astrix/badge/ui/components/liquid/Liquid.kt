package com.astrix.badge.ui.components.liquid

import android.content.Context
import android.content.ContextWrapper
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.provider.Settings
import android.view.Surface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.astrix.badge.ui.theme.Holo
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

private const val TWO_PI = 6.2831855f
private const val MAX_TILT = 0.5f
// Over budget, the surface stays just below the top so the waves can still be seen
private const val FULL_LEVEL = 0.78f
// About to burst: filled right past the top of the card
private const val BURST_LEVEL = 1.2f
private const val BUBBLES = 9
// Over budget: a sunset run of coral, rose and pink instead of one flat red
private val DangerColors = listOf(Color(0xFFFF9F5A), Color(0xFFFF6B6B), Color(0xFFF43F5E), Color(0xFFEC4899))

// The Animations on/off setting

object AnimationStore {
    var enabled by mutableStateOf(true)
        private set

    fun load(context: Context) {
        val prefs = context.getSharedPreferences("badge_prefs", Context.MODE_PRIVATE)
        enabled = if (prefs.contains("animations")) {
            prefs.getBoolean("animations", true)
        } else {
            // Not chosen yet: start off if the device's own animations are turned off
            Settings.Global.getFloat(
                context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
            ) != 0f
        }
    }

    fun set(context: Context, value: Boolean) {
        context.getSharedPreferences("badge_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("animations", value) }
        enabled = value
    }
}

// Tilt: the angle of the device in the screen plane
private fun Context.findLifecycleOwner(): LifecycleOwner? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is LifecycleOwner) return c
        c = c.baseContext
    }
    return null
}

@Composable
private fun rememberTilt(enabled: Boolean, listening: Boolean): State<Float> {
    val context = LocalContext.current
    val view = LocalView.current
    val tilt = remember { mutableFloatStateOf(0f) }
    val owner = remember(context) { context.findLifecycleOwner() }

    DisposableEffect(enabled, listening, owner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (!enabled || owner == null || sensorManager == null || sensor == null) {
            tilt.floatValue = 0f
            onDispose { }
        } else if (!listening) {
            onDispose { }
        } else {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val ax = event.values[0]
                    val ay = event.values[1]
                    val sx: Float
                    val sy: Float
                    when (view.display?.rotation) {
                        Surface.ROTATION_90 -> { sx = -ay; sy = ax }
                        Surface.ROTATION_180 -> { sx = -ax; sy = -ay }
                        Surface.ROTATION_270 -> { sx = ay; sy = -ax }
                        else -> { sx = ax; sy = ay }
                    }
                    // Lying flat on a table: there's no clear "down", so stay level
                    tilt.floatValue = if (hypot(sx, sy) < 2.5f) 0f else atan2(-sx, sy)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }

            var registered = false
            fun start() {
                if (!registered) {
                    sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
                    registered = true
                }
            }
            fun stop() {
                if (registered) {
                    sensorManager.unregisterListener(listener)
                    registered = false
                }
            }

            // Listen only while the app is on screen
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> start()
                    Lifecycle.Event.ON_PAUSE -> stop()
                    else -> Unit
                }
            }
            owner.lifecycle.addObserver(observer)

            onDispose {
                owner.lifecycle.removeObserver(observer)
                stop()
            }
        }
    }
    return tilt
}

// The liquid
val LocalPageActive = compositionLocalOf { true }

@Composable
fun LiquidBackground(level: Float, full: Boolean, modifier: Modifier = Modifier, warn: Float = 0f, burst: Boolean = false, bubbles: Boolean = true) {
    val animated = AnimationStore.enabled
    val active = LocalPageActive.current
    val tilt = rememberTilt(animated, active)
    // Holographic waves; they warm toward the sunset colours as a budget fills up
    val frontBrush = remember(warn) {
        Brush.horizontalGradient(
            Holo.colors.mapIndexed { i, c -> lerp(c, DangerColors[i % DangerColors.size], warn) }
        )
    }
    val backBrush = remember(warn) {
        Brush.horizontalGradient(
            Holo.iridescent.reversed().mapIndexed { i, c ->
                lerp(c, DangerColors[DangerColors.lastIndex - i % DangerColors.size], warn)
            }
        )
    }

    val targetLevel = if (full && burst) BURST_LEVEL else if (full) FULL_LEVEL
    else if (level <= 0f) 0f else 0.05f + 0.85f * level.coerceIn(0f, 1f)
    val shownLevel = animateFloatAsState(
        targetValue = targetLevel,
        animationSpec = if (animated) {
            spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessVeryLow)
        } else {
            snap()
        },
        label = "liquid-level"
    )

    val shownTilt = remember { Animatable(0f) }
    LaunchedEffect(animated) {
        if (!animated) {
            shownTilt.snapTo(0f)
        } else {
            snapshotFlow { tilt.value }.collectLatest { raw ->
                shownTilt.animateTo(
                    raw.coerceIn(-MAX_TILT, MAX_TILT),
                    spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow)
                )
            }
        }
    }

    val phaseFront = remember { mutableFloatStateOf(0f) }
    val phaseBack = remember { mutableFloatStateOf(TWO_PI) }
    // Seconds of animation, which drives the bubbles
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animated, active) {
        if (animated && active) {
            var last = withFrameNanos { it }
            while (true) {
                withFrameNanos { now ->
                    val dt = (now - last) / 1_000_000_000f
                    last = now
                    clock.floatValue = (clock.floatValue + dt) % 600f
                    phaseFront.floatValue =
                        (phaseFront.floatValue + dt * TWO_PI / 4.2f) % TWO_PI
                    phaseBack.floatValue =
                        ((phaseBack.floatValue - dt * TWO_PI / 6.3f) % TWO_PI + TWO_PI) % TWO_PI
                }
            }
        }
    }

    val path = remember { Path() }

    // Its own layer, so redrawing the waves doesn't redraw the card's text
    Canvas(modifier.graphicsLayer { }) {
        val fill = shownLevel.value.coerceIn(0f, BURST_LEVEL + 0.15f)
        // Nothing spent: draw no liquid at all
        if (fill < 0.005f) return@Canvas
        val angle = shownTilt.value
        // Waves are gentler when the glass is nearly empty; none at all with animations off
        val amplitude = if (animated) {
            5.dp.toPx() * (fill / 0.2f).coerceIn(0.3f, 1f)
        } else {
            0f
        }
        // Brim-full, the back wave stays inside the card so there is still a surface to watch
        val brim = full && burst
        val backFill = if (brim) 0.7f else fill + 0.02f
        drawWave(path, backBrush, 0.38f, backFill, angle, phaseBack.floatValue, amplitude * 1.3f, 1.6f)
        drawWave(path, frontBrush, if (brim) 0.48f else 0.62f, fill, angle, phaseFront.floatValue, amplitude, 1.1f)
        // A glassy highlight along the surface appears as the budget runs out
        if (brim) {
            drawCrest(path, 0.45f, backFill, angle, phaseBack.floatValue, amplitude * 1.3f, 1.6f)
            if (bubbles) drawBubbles(clock.floatValue)
        } else if (warn > 0f) {
            drawCrest(path, 0.75f * warn, fill, angle, phaseFront.floatValue, amplitude, 1.1f)
        }
    }
}

// A few bubbles drift up and fade out with a small pop near the top
private fun DrawScope.drawBubbles(time: Float) {
    val w = size.width
    val h = size.height

    for (i in 0 until BUBBLES) {
        val seed = (i * 0.618034f) % 1f
        val speed = 0.10f + 0.08f * ((i * 0.381966f) % 1f)
        val rise = (time * speed + seed) % 1f
        val radius = (2.5f + 3.5f * ((i * 0.754877f) % 1f)).dp.toPx()
        // Spread evenly across the card, with a gentle sway
        val x = w * (i + 0.3f + 0.4f * seed) / BUBBLES + sin(time * 1.6f + i) * 3.dp.toPx()
        val y = h + radius - (h - 6.dp.toPx()) * rise

        if (rise < 0.9f) {
            drawBubble(Offset(x, y), radius, 0.45f)
        } else {
            val pop = (rise - 0.9f) / 0.1f
            drawCircle(
                Color.White,
                radius = radius * (1f + pop),
                center = Offset(x, y),
                alpha = 0.45f * (1f - pop),
                style = Stroke(1.dp.toPx())
            )
        }
    }
}

private fun DrawScope.drawBubble(center: Offset, radius: Float, alpha: Float) {
    drawCircle(Color.White, radius, center, alpha = alpha * 0.25f)
    drawCircle(Color.White, radius, center, alpha = alpha, style = Stroke(1.dp.toPx()))
    // The little glint that makes it read as a bubble
    drawCircle(Color.White, radius * 0.22f, center - Offset(radius * 0.35f, radius * 0.35f), alpha = alpha)
}

private fun DrawScope.drawWave(
    path: Path,
    brush: Brush,
    alpha: Float,
    fill: Float,
    tilt: Float,
    phase: Float,
    amplitude: Float,
    cycles: Float
) {
    val w = size.width
    val h = size.height
    val baseY = h * (1f - fill)
    val slope = tan(tilt)
    val step = 8.dp.toPx()

    path.rewind()
    path.moveTo(0f, h)
    var x = 0f
    while (x < w) {
        val y = baseY - slope * (x - w / 2f) + sin(x / w * cycles * TWO_PI + phase) * amplitude
        path.lineTo(x, y)
        x += step
    }
    val endY = baseY - slope * (w / 2f) + sin(cycles * TWO_PI + phase) * amplitude
    path.lineTo(w, endY)
    path.lineTo(w, h)
    path.close()
    drawPath(path, brush, alpha = alpha)
}

private fun DrawScope.drawCrest(
    path: Path,
    alpha: Float,
    fill: Float,
    tilt: Float,
    phase: Float,
    amplitude: Float,
    cycles: Float
) {
    val w = size.width
    val baseY = size.height * (1f - fill)
    val slope = tan(tilt)
    fun y(x: Float) = baseY - slope * (x - w / 2f) + sin(x / w * cycles * TWO_PI + phase) * amplitude

    path.rewind()
    path.moveTo(0f, y(0f))
    var x = 8.dp.toPx()
    while (x < w) {
        path.lineTo(x, y(x))
        x += 8.dp.toPx()
    }
    path.lineTo(w, y(w))
    drawPath(path, Color.White, alpha = alpha, style = Stroke(1.5.dp.toPx()))
}
