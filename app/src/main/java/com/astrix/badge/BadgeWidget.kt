package com.astrix.badge

import android.content.Context
import android.content.Intent
import android.os.Build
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
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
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
import com.astrix.badge.ui.theme.ThemeStore
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

val ButtonIdKey = ActionParameters.Key<Long>("buttonId")

val SelectedKey = longPreferencesKey("selected_button")
val MessageKey = stringPreferencesKey("message")
val MessageStampKey = longPreferencesKey("message_stamp")

val BadgeWidgetColors = ColorProviders(light = LightColors, dark = DarkColors)
private val LightWidgetColors = ColorProviders(light = LightColors, dark = LightColors)
private val DarkWidgetColors = ColorProviders(light = DarkColors, dark = DarkColors)

// The colours for the appearance chosen in Settings. System keeps following the phone.
fun widgetColors() = when (ThemeStore.mode) {
    ThemeStore.LIGHT -> LightWidgetColors
    ThemeStore.DARK -> DarkWidgetColors
    else -> BadgeWidgetColors
}

// The matching background picture: forced light, forced dark, or the one that follows the phone
fun themed(auto: Int, light: Int, dark: Int): Int = when (ThemeStore.mode) {
    ThemeStore.LIGHT -> light
    ThemeStore.DARK -> dark
    else -> auto
}

fun cardBg() = themed(
    R.drawable.widget_bg_card, R.drawable.widget_bg_card_light, R.drawable.widget_bg_card_dark
)
fun glowSqBg() = themed(
    R.drawable.widget_bg_glow_sq, R.drawable.widget_bg_glow_sq_light, R.drawable.widget_bg_glow_sq_dark
)
fun glowBg() = themed(
    R.drawable.widget_bg_glow, R.drawable.widget_bg_glow_light, R.drawable.widget_bg_glow_dark
)
fun pillBg() = themed(
    R.drawable.widget_bg_pill, R.drawable.widget_bg_pill_light, R.drawable.widget_bg_pill_dark
)
fun circleBg() = themed(
    R.drawable.widget_bg_circle, R.drawable.widget_bg_circle_light, R.drawable.widget_bg_circle_dark
)
fun tileBg() = themed(
    R.drawable.widget_bg_tile, R.drawable.widget_bg_tile_light, R.drawable.widget_bg_tile_dark
)
fun tileHoloBg() = themed(
    R.drawable.widget_bg_tile_holo, R.drawable.widget_bg_tile_holo_light, R.drawable.widget_bg_tile_holo_dark
)
fun tilePressedBg() = themed(
    R.drawable.widget_bg_tile_pressed, R.drawable.widget_bg_tile_pressed_light, R.drawable.widget_bg_tile_pressed_dark
)

// The background images carry their soft shadows inside their own bounds, so these sizes include them
private val CardPad = 12.dp       // card shadow room (6dp) plus breathing room
private val ShadowRoom = 8.dp     // around every tile and button
private val HeaderHeight = 58.dp
private val CustomHeight = 62.dp
private val MaxTileHeight = 96.dp
private val MessageHeight = 20.dp
private val MinFourColumnCell = 74.dp
private const val CHAR_WIDTH_DP = 6.8f

class BadgeWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        CurrencyStore.load(context)
        ThemeStore.load(context)
        val dao = BadgeDatabase.get(context).dao()
        provideContent {
            val prefs = currentState<Preferences>()
            val selectedId = prefs[SelectedKey]
            val message = prefs[MessageKey]
            val allButtons by dao.observeQuickButtons().collectAsState(initial = emptyList())
            val categories by dao.observeCategories().collectAsState(initial = emptyList())
            val today by dao.observeTotalSince(Periods.startOf("DAY")).collectAsState(initial = 0.0)
            GlanceTheme(colors = widgetColors()) {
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
    val size = LocalSize.current
    val shown = buttons.take(MAX_QUICK_BUTTONS)
    val openCustom = actionStartActivity(Intent(context, QuickAddActivity::class.java))

    // Same layout as Home: up to 3 buttons share a row with a Custom tile,
    // more make a 4-column grid with a wide "Custom amount" button underneath
    val inRow = shown.size in 1..3
    val columns = if ((size.width - CardPad * 2) / 4 >= MinFourColumnCell) 4 else 2
    val cells = shown.size + if (inRow) 1 else 0
    val rows = (cells + columns - 1) / columns
    val showMessage = message != null || size.height >= 220.dp
    val room = size.height - CardPad * 2 - HeaderHeight - (if (showMessage) MessageHeight else 0.dp)
    val wideCustom = shown.size > 3 && room - CustomHeight >= MaxTileHeight * 0.85f * rows.toFloat()
    val gridRoom = if (wideCustom) room - CustomHeight else room
    val tileHeight = if (rows == 0) MaxTileHeight else minOf(MaxTileHeight, gridRoom / rows)
    val cellWidth = (size.width - CardPad * 2) / columns

    // The glow is a square image of its own in the top-right corner, so resizing never distorts it
    val glowSize = minOf(minOf(size.width, size.height) - 12.dp, 300.dp)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(cardBg())),
        contentAlignment = Alignment.TopEnd
    ) {
    Box(modifier = GlanceModifier.padding(6.dp)) {
        // From Android 12 the widget rounds the glow itself, so it fills the card's corner exactly
        val canRound = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        Image(
            provider = ImageProvider(if (canRound) glowSqBg() else glowBg()),
            contentDescription = null,
            modifier = if (canRound) GlanceModifier.size(glowSize).cornerRadius(24.dp)
            else GlanceModifier.size(glowSize)
        )
    }
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .padding(CardPad)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().height(HeaderHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight().padding(start = ShadowRoom)) {
                Text(
                    "TODAY",
                    style = TextStyle(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = GlanceTheme.colors.primary
                    )
                )
                Text(
                    money(today),
                    maxLines = 1,
                    style = TextStyle(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = GlanceTheme.colors.onSurface
                    )
                )
            }

            if (selectedId != null) {
                Box(
                    modifier = GlanceModifier
                        .height(HeaderHeight)
                        .background(ImageProvider(pillBg()))
                        .padding(horizontal = 22.dp)
                        .tap(actionRunCallback<ConfirmAction>()),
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
            }

            // The round + is only needed when the wide button is not shown
            if (!wideCustom && !inRow) {
                Box(
                    modifier = GlanceModifier
                        .size(HeaderHeight)
                        .background(ImageProvider(circleBg()))
                        .tap(openCustom),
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

        if (showMessage) {
            Text(
                message ?: if (buttons.isEmpty()) "Use + to add an expense" else "Tap an item, then confirm",
                maxLines = 1,
                modifier = GlanceModifier.height(MessageHeight).padding(start = ShadowRoom),
                style = TextStyle(
                    fontSize = 12.sp,
                    color = if (message != null) GlanceTheme.colors.primary
                    else GlanceTheme.colors.onSurfaceVariant
                )
            )
        }

        if (shown.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .tap(actionStartActivity(Intent(context, MainActivity::class.java))),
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

        (0 until cells).chunked(columns).forEach { rowCells ->
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                rowCells.forEach { i ->
                    if (i < shown.size) {
                        val button = shown[i]
                        val icon = categories.firstOrNull { it.id == button.categoryId }?.icon.orEmpty()
                        QuickTile(
                            button, icon, button.id == selectedId, tileHeight, cellWidth,
                            GlanceModifier.defaultWeight()
                        )
                    } else {
                        CustomTile(tileHeight, GlanceModifier.defaultWeight().tap(openCustom))
                    }
                }
                repeat(columns - rowCells.size) { Spacer(GlanceModifier.defaultWeight()) }
            }
        }

        if (wideCustom) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(CustomHeight)
                    .background(ImageProvider(pillBg()))
                    .tap(openCustom),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_add),
                    contentDescription = null,
                    modifier = GlanceModifier.size(20.dp),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary)
                )
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    "Custom amount",
                    style = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = GlanceTheme.colors.primary
                    )
                )
            }
        }
    }
    }
}

// Like the Home tile: emoji, name, amount. Short tiles put the emoji beside the name.
@Composable
fun QuickTile(
    b: QuickButton,
    icon: String,
    selected: Boolean,
    height: Dp,
    width: Dp,
    modifier: GlanceModifier
) {
    val bg = if (selected) tilePressedBg() else tileBg()
    val stacked = height >= 80.dp
    val maxChars = ((width - ShadowRoom * 2 - 6.dp).value / CHAR_WIDTH_DP).toInt().coerceAtLeast(4)
    val emoji = icon.ifBlank { "\uD83D\uDCB8" }
    val name = b.label.ifBlank { "Quick" }

    Column(
        modifier = modifier
            .height(height)
            .background(ImageProvider(bg))
            .tap(actionRunCallback<SelectAction>(actionParametersOf(ButtonIdKey to b.id))),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (stacked) Text(emoji, maxLines = 1, style = TextStyle(fontSize = 20.sp))
        Text(
            if (stacked) name.ellipsize(maxChars) else emoji + " " + name.ellipsize((maxChars - 3).coerceAtLeast(3)),
            maxLines = 1,
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = GlanceTheme.colors.onSurface
            )
        )
        Text(
            money(b.amount),
            maxLines = 1,
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = GlanceTheme.colors.primary
            )
        )
    }
}

@Composable
fun CustomTile(height: Dp, modifier: GlanceModifier) {
    Column(
        modifier = modifier
            .height(height)
            .background(ImageProvider(tileHoloBg())),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_add),
            contentDescription = "Add expense",
            modifier = GlanceModifier.size(if (height >= 80.dp) 30.dp else 20.dp),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.primary)
        )
        Text(
            "Custom",
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = GlanceTheme.colors.primary
            )
        )
    }
}

// A tap without the grey press highlight
fun GlanceModifier.tap(action: Action): GlanceModifier =
    clickable(action, rippleOverride = R.drawable.widget_no_ripple)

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
