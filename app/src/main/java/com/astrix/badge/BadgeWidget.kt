package com.astrix.badge

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.astrix.badge.data.alerts.notifyIfOverBudget
import com.astrix.badge.data.local.BadgeDatabase
import com.astrix.badge.data.local.Category
import com.astrix.badge.data.local.Expense
import com.astrix.badge.data.local.QuickButton
import com.astrix.badge.data.util.CurrencyStore
import com.astrix.badge.data.util.MAX_QUICK_BUTTONS
import com.astrix.badge.data.util.Periods
import com.astrix.badge.data.util.ellipsize
import com.astrix.badge.data.util.money
import com.astrix.badge.ui.theme.DarkColors
import com.astrix.badge.ui.theme.LightColors
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

val ButtonIdKey = ActionParameters.Key<Long>("buttonId")

val SelectedKey = longPreferencesKey("selected_button")
val MessageKey = stringPreferencesKey("message")
val MessageStampKey = longPreferencesKey("message_stamp")

val BadgeWidgetColors = ColorProviders(light = LightColors, dark = DarkColors)

val TileHPadding = 12.dp
val TileGap = 0.dp
// Room each drawable keeps around its body for the soft shadows
private val CardInset = 6.dp
private val TileInset = 5.dp
private val IconRoom = 20.dp
private const val NAME_CHAR_WIDTH_DP = 7.5f

class BadgeWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        CurrencyStore.load(context)
        val dao = BadgeDatabase.get(context).dao()
        provideContent {
            val prefs = currentState<Preferences>()
            val selectedId = prefs[SelectedKey]
            val message = prefs[MessageKey]
            val allButtons by dao.observeQuickButtons().collectAsState(initial = emptyList())
            val categories by dao.observeCategories().collectAsState(initial = emptyList())
            val today by dao.observeTotalSince(Periods.startOf("DAY")).collectAsState(initial = 0.0)
            GlanceTheme(colors = BadgeWidgetColors) {
                WidgetContent(allButtons, categories, today, selectedId, message)
            }
        }
    }
}

@Composable
fun WidgetContent(
    buttons: List<QuickButton>,
    categories: List<Category>,
    today: Double,
    selectedId: Long?,
    message: String?
) {
    val context = LocalContext.current
    val compact = LocalSize.current.height < 160.dp
    val shown = buttons.take(MAX_QUICK_BUTTONS)
    val pad = if (compact) 10.dp else 14.dp
    val tileWidth = (LocalSize.current.width - (pad + CardInset) * 2 - TileGap) / 2
    val buttonSize = if (compact) 48.dp else 52.dp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_neu_card))
            .padding(pad + CardInset)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    "TODAY",
                    style = TextStyle(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = GlanceTheme.colors.onSurfaceVariant
                    )
                )
                Text(
                    money(today),
                    maxLines = 1,
                    style = TextStyle(
                        fontSize = if (compact) 20.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = GlanceTheme.colors.primary
                    )
                )
            }

            if (selectedId != null) {
                Box(
                    modifier = GlanceModifier
                        .height(buttonSize)
                        .background(ImageProvider(R.drawable.widget_neu_pill))
                        .padding(horizontal = 12.dp + TileInset)
                        .clickable(actionRunCallback<ConfirmAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Confirm",
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = GlanceTheme.colors.primary
                        )
                    )
                }
                Spacer(GlanceModifier.width(2.dp))
            }

            Box(
                modifier = GlanceModifier
                    .size(buttonSize)
                    .background(ImageProvider(R.drawable.widget_neu_circle))
                    .clickable(actionStartActivity(Intent(context, QuickAddActivity::class.java))),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_add),
                    contentDescription = "Add expense",
                    modifier = GlanceModifier.size(24.dp),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary)
                )
            }
        }

        Spacer(GlanceModifier.height(2.dp))
        Text(
            message ?: if (buttons.isEmpty()) "Use + to add an expense" else "Tap an item, then confirm",
            maxLines = 1,
            style = TextStyle(
                fontSize = 12.sp,
                color = if (message != null) GlanceTheme.colors.primary
                else GlanceTheme.colors.onSurfaceVariant
            )
        )

        Spacer(GlanceModifier.height(if (compact) 6.dp else 10.dp))

        if (shown.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No quick buttons yet.\nTap here to open Badge and add one.",
                    style = TextStyle(
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        color = GlanceTheme.colors.onSurfaceVariant
                    )
                )
            }
        }

        shown.chunked(2).forEachIndexed { rowIndex, pair ->
            if (rowIndex > 0) Spacer(GlanceModifier.height(0.dp))
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                pair.forEachIndexed { i, b ->
                    if (i > 0) Spacer(GlanceModifier.width(TileGap))
                    val icon = categories.firstOrNull { it.id == b.categoryId }?.icon.orEmpty()
                    QuickTile(b, icon, b.id == selectedId, compact, tileWidth, GlanceModifier.defaultWeight())
                }
                if (pair.size == 1) {
                    Spacer(GlanceModifier.width(TileGap))
                    Spacer(GlanceModifier.defaultWeight())
                }
            }
        }
    }
}

@Composable
fun QuickTile(
    b: QuickButton,
    icon: String,
    selected: Boolean,
    compact: Boolean,
    tileWidth: Dp,
    modifier: GlanceModifier
) {
    // A tile is raised; the chosen one is pressed in with a holographic outline
    val bg = if (selected) R.drawable.widget_neu_tile_selected else R.drawable.widget_neu_tile
    val titleColor = if (selected) GlanceTheme.colors.primary else GlanceTheme.colors.onSurface
    val amountColor = GlanceTheme.colors.primary

    val nameRoom = tileWidth - (TileHPadding + TileInset) * 2 - (if (icon.isBlank()) 0.dp else IconRoom)
    val maxChars = (nameRoom.value / NAME_CHAR_WIDTH_DP).toInt().coerceAtLeast(4)

    Column(
        modifier = modifier
            .background(ImageProvider(bg))
            .padding(horizontal = TileHPadding + TileInset, vertical = (if (compact) 6.dp else 9.dp) + TileInset)
            .clickable(actionRunCallback<SelectAction>(actionParametersOf(ButtonIdKey to b.id)))
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon.isNotBlank()) {
                Text(icon, maxLines = 1, style = TextStyle(fontSize = 13.sp))
                Spacer(GlanceModifier.width(4.dp))
            }
            Text(
                b.label.ellipsize(maxChars),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = titleColor
                )
            )
        }
        Text(
            money(b.amount),
            maxLines = 1,
            style = TextStyle(fontSize = 12.sp, color = amountColor)
        )
    }
}

class SelectAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ButtonIdKey] ?: return
        CurrencyStore.load(context)
        val b = BadgeDatabase.get(context).dao().getQuickButtons().firstOrNull { it.id == id } ?: return
        val current = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)[SelectedKey]

        updateAppWidgetState(context, glanceId) { prefs ->
            if (current == id) {
                prefs.remove(SelectedKey)
                prefs.remove(MessageKey)
            } else {
                prefs[SelectedKey] = id
                prefs[MessageKey] = "Selected: " + b.label + " " + money(b.amount)
            }
            prefs[MessageStampKey] = System.currentTimeMillis()
        }
        BadgeWidget().update(context, glanceId)
    }
}

class ConfirmAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        CurrencyStore.load(context)
        val id = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)[SelectedKey] ?: return
        val dao = BadgeDatabase.get(context).dao()
        val b = dao.getQuickButtons().firstOrNull { it.id == id }

        if (b == null) {
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs.remove(SelectedKey)
                prefs.remove(MessageKey)
            }
            BadgeWidget().update(context, glanceId)
            return
        }

        val expense = Expense(
            amount = b.amount, categoryId = b.categoryId, note = b.label, accountId = b.accountId
        )
        dao.insertExpense(expense)
        BadgeMiniWidget().updateAll(context)
        notifyIfOverBudget(context, expense)

        val stamp = System.currentTimeMillis()
        updateAppWidgetState(context, glanceId) { prefs ->
            prefs.remove(SelectedKey)
            prefs[MessageKey] = "Added: " + b.label + " " + money(b.amount)
            prefs[MessageStampKey] = stamp
        }
        BadgeWidget().update(context, glanceId)

        delay(3.seconds)
        if (getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)[MessageStampKey] == stamp) {
            updateAppWidgetState(context, glanceId) { prefs -> prefs.remove(MessageKey) }
            BadgeWidget().update(context, glanceId)
        }
    }
}

class BadgeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BadgeWidget()
}
