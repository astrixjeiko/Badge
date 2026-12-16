package com.astrix.badge.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.astrix.badge.data.alerts.Notice
import com.astrix.badge.data.alerts.NoticeType
import com.astrix.badge.data.alerts.NotificationLog
import com.astrix.badge.ui.components.NeuChip
import com.astrix.badge.ui.components.NeuIconButton
import com.astrix.badge.ui.components.liquid.AnimationStore
import com.astrix.badge.ui.theme.neuInset
import com.astrix.badge.ui.theme.neuRaised
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// "5m", "2h", "Yesterday", "Dec 9"
private fun timeAgo(time: Long): String {
    val diff = System.currentTimeMillis() - time
    val minute = 60_000L
    val hour = 60 * minute
    return when {
        diff < minute -> "Just now"
        diff < hour -> (diff / minute).toString() + "m ago"
        diff < 24 * hour -> (diff / hour).toString() + "h ago"
        diff < 48 * hour -> "Yesterday"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(time))
    }
}

// The popup under the bell on Home: budget alerts and recurring reminders, the same things
// that arrive as device notifications
@Composable
fun NotificationPopup(
    visible: Boolean,
    onDismiss: () -> Unit,
    onOpen: (Notice) -> Unit
) {
    val notices by NotificationLog.items.collectAsState()
    val animate = AnimationStore.enabled
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    BackHandler(enabled = visible, onBack = onDismiss)

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = if (animate) fadeIn(tween(220)) else EnterTransition.None,
            exit = if (animate) fadeOut(tween(180)) else ExitTransition.None
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        // The panel grows out of the bell in the top-right corner
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = if (animate) {
                scaleIn(
                    animationSpec = tween(300, easing = FastOutSlowInEasing),
                    initialScale = 0.5f,
                    transformOrigin = TransformOrigin(0.94f, 0f)
                ) + fadeIn(tween(200))
            } else EnterTransition.None,
            exit = if (animate) {
                scaleOut(
                    animationSpec = tween(220, easing = FastOutLinearInEasing),
                    targetScale = 0.5f,
                    transformOrigin = TransformOrigin(0.94f, 0f)
                ) + fadeOut(tween(160))
            } else ExitTransition.None
        ) {
            val shape = RoundedCornerShape(28.dp)
            Column(
                Modifier
                    .padding(top = statusTop + 64.dp, start = 16.dp, end = 16.dp)
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .neuRaised(shape, 16.dp)
                    .clip(shape)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Notifications",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (notices.isNotEmpty()) {
                        NeuChip("Clear all", false, { NotificationLog.clear() })
                    }
                }

                if (notices.isEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.size(56.dp).neuInset(CircleShape), contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("You're all caught up", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Budget alerts and recurring reminders will show up here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(notices, key = { it.id }) { notice ->
                            NoticeRow(
                                notice = notice,
                                onClick = { onOpen(notice) },
                                onRemove = { NotificationLog.remove(notice.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticeRow(notice: Notice, onClick: () -> Unit, onRemove: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val (icon, tint) = when (notice.type) {
        NoticeType.BUDGET -> Icons.Default.Warning to scheme.error
        NoticeType.RECURRING_DUE -> Icons.Default.Repeat to scheme.primary
        NoticeType.RECURRING_REMINDER -> Icons.Default.Schedule to scheme.primary
    }
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .neuInset(shape)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(Modifier.size(40.dp).neuRaised(CircleShape, 4.dp), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    notice.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!notice.read) {
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(8.dp).clip(CircleShape).background(scheme.primary))
                }
            }
            Text(
                notice.text,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                timeAgo(notice.time),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
        NeuIconButton(
            Icons.Default.Close,
            "Remove",
            onRemove,
            size = 30.dp,
            tint = scheme.onSurfaceVariant
        )
    }
}
