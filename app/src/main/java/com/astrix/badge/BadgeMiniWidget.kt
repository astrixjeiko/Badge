package com.astrix.badge

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.astrix.badge.data.local.BadgeDatabase
import com.astrix.badge.data.util.CurrencyStore
import com.astrix.badge.data.util.Periods
import com.astrix.badge.data.util.money
import com.astrix.badge.ui.theme.ThemeStore

// Redraws both widgets; call this whenever an expense changes
suspend fun refreshAllWidgets(context: Context) {
    BadgeWidget().updateAll(context)
    BadgeMiniWidget().updateAll(context)
}

// The small one-row widget (3 cells wide by default): today's total and a button for custom amounts
class BadgeMiniWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        CurrencyStore.load(context)
        ThemeStore.load(context)
        val dao = BadgeDatabase.get(context).dao()
        provideContent {
            val today by dao.observeTotalSince(Periods.startOf("DAY")).collectAsState(initial = 0.0)
            GlanceTheme(colors = widgetColors()) {
                MiniWidgetContent(today)
            }
        }
    }
}

class BadgeMiniWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BadgeMiniWidget()
}

@Composable
fun MiniWidgetContent(today: Double) {
    val context = LocalContext.current
    val height = LocalSize.current.height

    // Bigger totals get a smaller font, so they never get cut off
    val totalText = money(today)
    val totalSize = when {
        totalText.length <= 10 -> 22.sp
        totalText.length <= 13 -> 18.sp
        else -> 15.sp
    }
    val buttonSize = minOf(height - 10.dp, 60.dp)

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(cardBg()))
            .padding(start = 22.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                "TODAY",
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = GlanceTheme.colors.primary
                )
            )
            Text(
                totalText,
                maxLines = 1,
                style = TextStyle(
                    fontSize = totalSize,
                    fontWeight = FontWeight.Bold,
                    color = GlanceTheme.colors.onSurface
                )
            )
        }

        Spacer(GlanceModifier.width(6.dp))

        Box(
            modifier = GlanceModifier
                .size(buttonSize)
                .background(ImageProvider(circleBg()))
                .clickable(actionStartActivity(Intent(context, QuickAddActivity::class.java))),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_add),
                contentDescription = "Add expense",
                modifier = GlanceModifier.size(22.dp),
                colorFilter = ColorFilter.tint(GlanceTheme.colors.primary)
            )
        }
    }
}
