@file:Suppress("DEPRECATION")

package com.astrix.badge.ui.components

import android.annotation.SuppressLint
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CardColors
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.astrix.badge.ui.components.liquid.AnimationStore
import com.astrix.badge.ui.theme.Holo
import com.astrix.badge.ui.theme.LocalNeu
import com.astrix.badge.ui.theme.NeuCorner
import com.astrix.badge.ui.theme.holoBorder
import com.astrix.badge.ui.theme.holoFill
import com.astrix.badge.ui.theme.neuField
import com.astrix.badge.ui.theme.neuInset
import com.astrix.badge.ui.theme.neuRaised

// Height of the status bar when a page has to draw its own top edge under it
val LocalTopInset = compositionLocalOf { 0.dp }

// Everything here is the shared look: raised cards, wells, holographic buttons

// The page background: dark base with a holographic glow in the top-right corner
@Composable
fun ScreenBackground(
    modifier: Modifier = Modifier,
    padTop: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val neu = LocalNeu.current
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val corner = Offset(w, 0f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Holo.iridescent[1].copy(alpha = if (neu.isDark) 0.28f else 0.22f),
                        Holo.iridescent[4].copy(alpha = if (neu.isDark) 0.12f else 0.08f),
                        Color.Transparent
                    ),
                    center = corner,
                    radius = w * 0.9f
                ),
                radius = w * 0.9f,
                center = corner
            )
            val stroke = Stroke(width = 1.5.dp.toPx())
            listOf(0.55f to 0.45f, 0.72f to 0.25f).forEach { (r, a) ->
                val radius = w * r
                drawArc(
                    brush = Holo.diagonal(a),
                    startAngle = 90f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(w - radius, -radius),
                    size = Size(radius * 2, radius * 2),
                    style = stroke
                )
            }
        }
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            Box(Modifier.fillMaxSize().padding(top = if (padTop) LocalTopInset.current else 0.dp)) {
                content()
            }
        }
    }
}

@Composable
fun NeuCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(NeuCorner),
    depth: Dp = 8.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val base = (if (onClick != null) modifier.pressScale(source, 0.985f) else modifier)
        .neuRaised(shape, depth)
        .clip(shape)
    Column(
        modifier = if (onClick != null) {
            base.clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
        } else base,
        content = content
    )
}

@Composable
fun Modifier.pressScale(source: MutableInteractionSource, amount: Float = 0.95f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && AnimationStore.enabled) amount else 1f,
        label = "press-scale"
    )
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
fun HoloButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 44.dp,
    icon: ImageVector? = null
) {
    val shape = RoundedCornerShape(height / 2)
    val source = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.4f)
            .pressScale(source, 0.97f)
            .height(height)
            .holoFill(shape)
            .clip(shape)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1
        )
    }
}

@Composable
fun NeuIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .pressScale(source, 0.92f)
            .neuRaised(CircleShape, 6.dp)
            .clip(CircleShape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

// A pill: glowing when selected, raised when not
@Composable
fun NeuChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(50)
    val source = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .pressScale(source, 0.96f)
            .height(34.dp)
            .then(if (selected) Modifier.neuInset(shape) else Modifier.neuRaised(shape, 4.dp))
            .clip(shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        leading?.invoke()
        if (leading != null) Spacer(Modifier.width(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (trailing != null) {
            Spacer(Modifier.width(4.dp))
            trailing()
        }
    }
}

// The tab switch: a sunken well with one raised pill that slides to the chosen option
@SuppressLint("UseOfNonLambdaOffsetOverload")
@Composable
fun NeuSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<Pair<ImageVector, Color>>? = null
) {
    val outer = RoundedCornerShape(50)
    Box(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .neuInset(outer)
            .padding(4.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val segment = maxWidth / options.size
            val offset by animateDpAsState(
                targetValue = segment * selected.coerceAtLeast(0),
                animationSpec = if (AnimationStore.enabled) spring(dampingRatio = 0.8f, stiffness = 380f) else snap(),
                label = "segment-offset"
            )
            if (selected >= 0) {
                Box(
                    Modifier
                        .offset(x = offset)
                        .width(segment)
                        .fillMaxHeight()
                        .neuRaised(outer, 5.dp)
                        .holoBorder(outer, 1.dp, 0.6f)
                )
            }
            Row(Modifier.fillMaxSize()) {
                options.forEachIndexed { i, label ->
                    val on = i == selected
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(outer)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab
                            ) { onSelect(i) },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            icons?.getOrNull(i)?.let { (icon, accent) ->
                                SegmentIcon(icon, accent, on)
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

// Grey until chosen, then it takes its colour and glows
@Composable
private fun SegmentIcon(icon: ImageVector, accent: Color, active: Boolean) {
    val time = if (AnimationStore.enabled) 300 else 0
    val glow by animateFloatAsState(if (active) 1f else 0f, tween(time), label = "icon-glow")
    val tint = lerp(MaterialTheme.colorScheme.onSurfaceVariant, accent, glow)
    Icon(
        icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier
            .size(18.dp)
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.22f * glow), Color.Transparent),
                        center = center,
                        radius = size.width * 0.7f
                    ),
                    radius = size.width * 0.7f
                )
            }
    )
}

// An inset pill of small text (budget status, ranges, counts)
@Composable
fun InsetPill(text: String, modifier: Modifier = Modifier, dot: Color? = null) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier.neuInset(shape).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dot != null) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
            .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        trailing?.invoke()
    }
}

// The bottom navigation: a sunken bar, the open tab is a raised pill that slides between tabs
@SuppressLint("UseOfNonLambdaOffsetOverload")
@Composable
fun BadgeNavBar(
    items: List<Pair<String, ImageVector>>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    itemModifier: (String) -> Modifier = { Modifier }
) {
    val bar = RoundedCornerShape(32.dp)
    val pill = RoundedCornerShape(26.dp)
    Box(
        modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .neuInset(bar)
            .padding(6.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(52.dp)) {
            val cell = maxWidth / items.size
            val offset by animateDpAsState(
                targetValue = cell * selected,
                animationSpec = if (AnimationStore.enabled) spring(dampingRatio = 0.75f, stiffness = 380f) else snap(),
                label = "nav-offset"
            )
            Box(
                Modifier
                    .offset(x = offset)
                    .width(cell)
                    .fillMaxHeight()
                    .neuRaised(pill, 7.dp)
                    .holoBorder(pill, 1.dp, 0.55f)
            )
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, (label, icon) ->
                    val on = i == selected
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .then(itemModifier(label))
                                .width(cell)
                                .fillMaxHeight()
                                .clip(pill)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab
                                ) { onSelect(i) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                icon,
                                contentDescription = label,
                                tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// A search box set into the surface
@Composable
fun NeuSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(50)
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.height(48.dp).onFocusChanged { focused = it.isFocused },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxSize().neuField(shape, focused).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                    inner()
                }
                if (value.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp).clip(CircleShape).clickable { onValueChange("") }
                    )
                }
            }
        }
    )
}

// A raised button with teal text (replaces outlined buttons)
@Composable
fun NeuButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(50)
    val source = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .pressScale(source, 0.98f)
            .heightIn(min = 48.dp)
            .neuRaised(shape, 6.dp)
            .clip(shape)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)) {
                content()
            }
        }
    }
}

// A group of settings: one raised card
@Composable
fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    NeuCard(modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), content = content)
    }
}

@Composable
fun neuSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = Color(0xFFD9FFF5),
    checkedTrackColor = MaterialTheme.colorScheme.primary,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
    uncheckedTrackColor = LocalNeu.current.insetTop,
    uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant
)

// Every Card in the app is a raised neumorphic card (colors are ignored on purpose)
@Composable
fun Card(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    colors: CardColors? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    NeuCard(modifier, onClick = onClick, content = content)
}


// A neumorphic switch: a sunken track and a raised thumb that slides across
@SuppressLint("UseOfNonLambdaOffsetOverload")
@Composable
fun NeuSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val track = RoundedCornerShape(50)
    val travel = 24.dp
    val offset by animateDpAsState(
        targetValue = if (checked) travel else 0.dp,
        animationSpec = if (AnimationStore.enabled) spring(dampingRatio = 0.75f, stiffness = 500f) else snap(),
        label = "switch-thumb"
    )
    val accent = MaterialTheme.colorScheme.primary
    val fill by animateFloatAsState(
        targetValue = if (checked) 0.65f else 0f,
        animationSpec = if (AnimationStore.enabled) tween(220) else snap(),
        label = "switch-fill"
    )
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .width(56.dp)
            .height(32.dp)
            .neuInset(track)
            .clip(track)
            // On: the sunken track fills with colour
            .background(accent.copy(alpha = fill))
            .then(
                if (onCheckedChange != null) Modifier.clickable(
                    enabled = enabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Switch
                ) { onCheckedChange(!checked) } else Modifier
            )
            .padding(4.dp)
    ) {
        Box(
            Modifier
                .offset(x = offset)
                .size(24.dp)
                // Light mode: a plain soft shadow, because the raised style's white edge looks like a glow
                .then(
                    if (LocalNeu.current.isDark) Modifier.neuRaised(CircleShape, 5.dp)
                    else Modifier.shadow(2.dp, CircleShape).background(LocalNeu.current.sheen, CircleShape)
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(if (checked) 12.dp else 8.dp)
                    .clip(CircleShape)
                    .background(if (checked) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
            )
        }
    }
}

// A neumorphic checkbox: raised when empty, pressed in with a teal check when ticked
@Composable
fun NeuCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .size(26.dp)
            .then(if (checked) Modifier.neuInset(shape) else Modifier.neuRaised(shape, 4.dp))
            .clip(shape)
            .then(
                if (onCheckedChange != null) Modifier.clickable(
                    enabled = enabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Checkbox
                ) { onCheckedChange(!checked) } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

// A neumorphic radio button: raised when off, pressed in with a teal dot when chosen
@Composable
fun NeuRadio(selected: Boolean, enabled: Boolean = true, @SuppressLint("ModifierParameter") modifier: Modifier = Modifier) {
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .size(26.dp)
            .then(if (selected) Modifier.neuInset(CircleShape) else Modifier.neuRaised(CircleShape, 4.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        }
    }
}


// Every text field in the app shares this soft outlined style. The label shows as a hint when the
// field is empty and moves above the text once something is typed.
@Composable
fun OutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    singleLine: Boolean = false
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var focused by remember { mutableStateOf(false) }
    Column(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .neuField(RoundedCornerShape(18.dp), focused)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                if (value.isNotEmpty() && label != null) {
                    CompositionLocalProvider(LocalContentColor provides muted) {
                        ProvideTextStyle(MaterialTheme.typography.labelSmall) { label() }
                    }
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = keyboardOptions,
                    modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (value.isEmpty()) {
                                CompositionLocalProvider(LocalContentColor provides muted.copy(alpha = 0.75f)) {
                                    ProvideTextStyle(MaterialTheme.typography.bodyLarge) {
                                        (placeholder ?: label)?.invoke()
                                    }
                                }
                            }
                            inner()
                        }
                    }
                )
            }
            if (trailingIcon != null) {
                Spacer(Modifier.width(10.dp))
                trailingIcon()
            }
        }
        if (supportingText != null) {
            Box(Modifier.padding(start = 16.dp, top = 4.dp)) {
                CompositionLocalProvider(LocalContentColor provides muted) {
                    ProvideTextStyle(MaterialTheme.typography.bodySmall) { supportingText() }
                }
            }
        }
    }
}

// The grip, edit and delete buttons used in the Customize lists
@Composable
fun RowActionButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    NeuIconButton(
        icon,
        description,
        onClick,
        size = 36.dp,
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
