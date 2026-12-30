package com.astrix.badge.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.astrix.badge.ui.components.HoloButton
import com.astrix.badge.ui.components.NeuButton
import com.astrix.badge.ui.theme.Holo
import com.astrix.badge.ui.theme.neuRaised

// Targets: parts of the app the tour can spotlight
enum class TourTarget {
    NOTIFICATIONS, SUMMARY, QUICK_ADD, CUSTOM_AMOUNT, INSIGHTS, STATISTICS, RECURRING, NAV_HISTORY, SEARCH, NEW_BUDGET, SETTINGS_CATEGORIES
}

// Screens report where their targets are; the tour reads them
class TourTargets {
    val bounds = mutableStateMapOf<TourTarget, Rect>()
    var active by mutableStateOf<TourTarget?>(null)   // which target is being shown right now
}

val LocalTourTargets = compositionLocalOf { TourTargets() }

// Put this on any element the tour should be able to spotlight
fun Modifier.tourTarget(targets: TourTargets, target: TourTarget): Modifier =
    this.onGloballyPositioned { coordinates ->
        val rect = coordinates.boundsInRoot()
        if (targets.bounds[target] != rect) targets.bounds[target] = rect
    }

// ---------------------------------------------------------------------------
// The steps (edit the wording here)
// ---------------------------------------------------------------------------

data class TourStep(val target: TourTarget?, val tab: Int, val title: String, val text: String)

private val TOUR_STEPS = listOf(
    TourStep(
        null, 0, "Welcome to Badge",
        "Badge logs your spending in seconds, even from your home screen. Here's a quick tour."
    ),
    TourStep(
        TourTarget.NOTIFICATIONS, 0, "Notifications",
        "Tap the bell to see your budget alerts and reminders for recurring expenses: the same ones that arrive as phone notifications."
    ),
    TourStep(
        TourTarget.SUMMARY, 0, "Your spending at a glance",
        "Swipe the card to switch between today, this week, and this month. The liquid rises as you get closer to your budget, and turns red near the limit."
    ),
    TourStep(
        TourTarget.QUICK_ADD, 0, "Quick add",
        "Tap a tile to log a common expense in one tap, like your commute fare. All your quick buttons show here, up to 8. Change them in Settings under Quick Add Presets."
    ),
    TourStep(
        TourTarget.CUSTOM_AMOUNT, 0, "Custom amount",
        "For anything else, tap Custom. A panel slides down where you type the amount, pick a category and account, and tap Add. The widget's + button opens the same panel."
    ),
    TourStep(
        TourTarget.INSIGHTS, 1, "Insights",
        "See where your money goes. Switch between week, month, last month, and year, and tap a category to see its expenses."
    ),
    TourStep(
        TourTarget.STATISTICS, 1, "All statistics",
        "Open this for charts and totals by week, month, and year, with your highest and lowest periods."
    ),
    TourStep(
        TourTarget.NAV_HISTORY, 2, "History",
        "Every expense, grouped by day with a daily total. Tap one to edit it, or press and hold to select several and see their total."
    ),
    TourStep(
        TourTarget.SEARCH, 2, "Search, filter, and sort",
        "Find an expense by name, category, account, or amount. The chips filter by date, category, or account, and the sort button reorders the list. The filters tuck away as you scroll and come back when you scroll up."
    ),
    TourStep(
        TourTarget.NEW_BUDGET, 3, "Plan: budgets",
        "Tap + New to set a spending limit for a day, week, month, or year, for everything or just one category. Each budget card fills with liquid as you spend."
    ),
    TourStep(
        TourTarget.RECURRING, 3, "Recurring expenses",
        "Switch to Recurring for bills that repeat, like rent or subscriptions. You get a heads-up before each one is due and a notice when it's time to add it. Choose how early in Settings."
    ),
    TourStep(
        TourTarget.SETTINGS_CATEGORIES, 4, "Make it yours",
        "Edit your categories, payment accounts, and Quick Add Presets here. Drag the grip to reorder them."
    ),
    TourStep(
        null, 0, "Add the widget",
        "The fastest way to use Badge is from your home screen. Long-press an empty spot, tap Widgets, and find Badge. The large widget has quick buttons: tap an item, then press Confirm. The small one shows today's total, and its + button opens the Custom panel."
    )
)

// The overlay

@Composable
fun TourOverlay(targets: TourTargets, onTab: (Int) -> Unit, onFinish: () -> Unit) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    val step = TOUR_STEPS[index]
    val last = index == TOUR_STEPS.lastIndex

    BackHandler(onBack = onFinish)

    // Switch to the step's tab, and tell the screens which part is being shown
    LaunchedEffect(index) {
        onTab(step.tab)
        targets.active = step.target
    }
    DisposableEffect(Unit) { onDispose { targets.active = null } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        // Height of the phone's notification bar, which the spotlight must stay under
        val statusTop = WindowInsets.statusBars.getTop(density).toFloat()

        // A target that is still off screen has no size yet, so treat it as not there
        val targetRect = step.target?.let { targets.bounds[it] }?.takeIf { it.width > 0f && it.height > 0f }

        // With no target, the hole shrinks into the middle of the screen
        val rect by animateRectAsState(
            targetValue = targetRect ?: Rect(center = Offset(widthPx / 2f, heightPx / 2f), radius = 0f),
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "spotlight-rect"
        )
        val holeScale by animateFloatAsState(
            targetValue = if (targetRect != null) 1f else 0f,
            animationSpec = tween(350),
            label = "spotlight-scale"
        )
        val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = LinearOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulse-value"
        )

        // Dark overlay with a hole and a pulsing ring around the target
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .pointerInput(Unit) {
                    // Swallow every touch, so the app behind can't be used during the tour
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent().changes.forEach { it.consume() }
                        }
                    }
                }
        ) {
            drawRect(Color(0xFF06080B).copy(alpha = 0.86f))

            val pad = 10.dp.toPx() * holeScale
            val corner = 16.dp.toPx()
            // Keep the whole spotlight and its outline inside the screen
            val margin = 4.dp.toPx()
            val left = (rect.left - pad).coerceIn(margin, size.width - margin)
            val top = (rect.top - pad).coerceIn(statusTop + margin, size.height - margin)
            val right = (rect.right + pad).coerceIn(left, size.width - margin)
            val bottom = (rect.bottom + pad).coerceIn(top, size.height - margin)
            val topLeft = Offset(left, top)
            val holeSize = Size(right - left, bottom - top)

            drawRoundRect(
                color = Color.Black,
                topLeft = topLeft,
                size = holeSize,
                cornerRadius = CornerRadius(corner),
                blendMode = BlendMode.Clear
            )
            if (holeScale > 0.5f) {
                // Steady holographic outline
                drawRoundRect(
                    brush = Holo.diagonal(0.95f),
                    topLeft = topLeft,
                    size = holeSize,
                    cornerRadius = CornerRadius(corner),
                    style = Stroke(width = 2.dp.toPx())
                )
                // Pulse that grows outward and fades
                val grow = 14.dp.toPx() * pulse
                // Each side of the pulse stops at the screen edge
                val edge = 1.dp.toPx()
                val outerLeft = (left - grow).coerceAtLeast(edge)
                val outerTop = (top - grow).coerceAtLeast(statusTop + edge)
                val outerRight = (right + grow).coerceAtMost(size.width - edge)
                val outerBottom = (bottom + grow).coerceAtMost(size.height - edge)
                drawRoundRect(
                    brush = Holo.diagonal((1f - pulse) * 0.8f),
                    topLeft = Offset(outerLeft, outerTop),
                    size = Size(outerRight - outerLeft, outerBottom - outerTop),
                    cornerRadius = CornerRadius(corner + grow),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        // The card goes below targets in the top half of the screen, above the rest
        val gap = 28.dp   // room for the hole edge and the pulsing ring
        // Use whichever side of the target has more room, and never let the card leave the screen
        val showBelow = targetRect != null && heightPx - targetRect.bottom >= targetRect.top
        val room = with(density) {
            when {
                targetRect == null -> heightPx.toDp()
                showBelow -> (heightPx - targetRect.bottom).toDp() - gap - 24.dp
                else -> (targetRect.top - statusTop).toDp() - gap - 8.dp
            }
        }
        val cardModifier = when {
            targetRect == null -> Modifier.align(Alignment.Center)
            // Very little room either side: sit at the bottom, over part of the target
            room < 220.dp -> Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)
            showBelow -> Modifier
                .align(Alignment.TopCenter)
                .padding(top = with(density) { rect.bottom.coerceIn(0f, heightPx).toDp() } + gap)
                .heightIn(max = room)
            else -> Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = with(density) { (heightPx - rect.top).coerceIn(0f, heightPx).toDp() } + gap)
                .heightIn(max = room)
        }

        TourCard(
            index = index,
            last = last,
            modifier = cardModifier,
            onBack = { if (index > 0) index -= 1 },
            onNext = { if (last) onFinish() else index += 1 },
            onSkip = onFinish
        )
    }
}

@Composable
private fun TourCard(
    index: Int,
    last: Boolean,
    modifier: Modifier,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier
            .padding(horizontal = 20.dp)
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .neuRaised(shape, 14.dp)
            .clip(shape)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        run {
            // The text fades and slides in when the step changes
            AnimatedContent(
                targetState = index,
                transitionSpec = {
                    (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 6 }) togetherWith
                            fadeOut(tween(120))
                },
                label = "tour-text"
            ) { i ->
                Column {
                    Text(
                        TOUR_STEPS[i].title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        TOUR_STEPS[i].text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                TOUR_STEPS.indices.forEach { i -> TourDot(active = i == index) }
                Spacer(Modifier.weight(1f))
                Text(
                    (index + 1).toString() + " / " + TOUR_STEPS.size,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!last) {
                    Text(
                        "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onSkip)
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                if (index > 0) {
                    NeuButton(onClick = onBack) { Text("Back") }
                    Spacer(Modifier.width(10.dp))
                }
                HoloButton(text = if (last) "Get started" else "Next", onClick = onNext, height = 48.dp)
            }
        }
    }
}

// Progress dot: the current one is a longer pill
@Composable
private fun TourDot(active: Boolean) {
    val width by animateDpAsState(if (active) 18.dp else 6.dp, label = "dot-width")
    val idle = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    Box(
        Modifier
            .padding(end = 4.dp)
            .height(6.dp)
            .width(width)
            .clip(CircleShape)
            .then(if (active) Modifier.background(Holo.horizontal()) else Modifier.background(idle))
    )
}
