package com.astrix.badge.data.alerts

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class NoticeType { BUDGET, RECURRING_DUE, RECURRING_REMINDER }

data class Notice(
    val id: Long,
    val type: NoticeType,
    val title: String,
    val text: String,
    val time: Long,
    val read: Boolean,
    val refId: Long?
)

// Everything Badge sends to the device's notifications is also kept here, so the bell on Home
// can show it. Stored as JSON in the app's preferences (no database change needed).
object NotificationLog {
    private const val PREFS = "badge_prefs"
    private const val KEY = "notification_log"
    private const val MAX = 50

    private val _items = MutableStateFlow<List<Notice>>(emptyList())
    val items: StateFlow<List<Notice>> = _items

    private var loaded = false
    private var appContext: Context? = null

    @Synchronized
    fun load(context: Context) {
        appContext = context.applicationContext
        if (loaded) return
        loaded = true
        val raw = prefs(context).getString(KEY, null) ?: return
        _items.value = runCatching { parse(raw) }.getOrDefault(emptyList())
    }

    @Synchronized
    fun add(context: Context, type: NoticeType, title: String, text: String, refId: Long? = null) {
        load(context)
        val now = System.currentTimeMillis()
        val id = maxOf(now, (_items.value.firstOrNull()?.id ?: 0L) + 1)
        val list = (listOf(Notice(id, type, title, text, now, false, refId)) + _items.value).take(MAX)
        save(context, list)
    }

    @Synchronized
    fun markAllRead() {
        val context = appContext ?: return
        if (_items.value.none { !it.read }) return
        save(context, _items.value.map { it.copy(read = true) })
    }

    @Synchronized
    fun markRead(id: Long) {
        val context = appContext ?: return
        save(context, _items.value.map { if (it.id == id) it.copy(read = true) else it })
    }

    @Synchronized
    fun remove(id: Long) {
        val context = appContext ?: return
        save(context, _items.value.filter { it.id != id })
    }

    @Synchronized
    fun clear() {
        val context = appContext ?: return
        save(context, emptyList())
    }

    private fun save(context: Context, list: List<Notice>) {
        _items.value = list
        val array = JSONArray()
        list.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("type", it.type.name)
                    .put("title", it.title)
                    .put("text", it.text)
                    .put("time", it.time)
                    .put("read", it.read)
                    .put("ref", it.refId ?: JSONObject.NULL)
            )
        }
        prefs(context).edit { putString(KEY, array.toString()) }
    }

    private fun parse(raw: String): List<Notice> {
        val array = JSONArray(raw)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Notice(
                id = o.getLong("id"),
                type = runCatching { NoticeType.valueOf(o.getString("type")) }.getOrDefault(NoticeType.BUDGET),
                title = o.getString("title"),
                text = o.getString("text"),
                time = o.getLong("time"),
                read = o.optBoolean("read", false),
                refId = if (o.isNull("ref")) null else o.getLong("ref")
            )
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

// The "remind me before a recurring expense is due" setting and what was already reminded
object ReminderPrefs {
    private const val PREFS = "badge_prefs"
    private const val DAYS = "recurring_reminder_days"
    private const val KEYS = "reminded_keys"
    private const val DAY_MS = 24L * 60 * 60 * 1000

    // 0 means reminders are off
    fun days(context: Context): Int = prefs(context).getInt(DAYS, 1)

    fun setDays(context: Context, days: Int) {
        prefs(context).edit { putInt(DAYS, days) }
    }

    fun wasReminded(context: Context, id: Long, due: Long): Boolean =
        prefs(context).getStringSet(KEYS, emptySet())?.contains("$id:$due") == true

    fun markReminded(context: Context, id: Long, due: Long, now: Long) {
        val keep = (prefs(context).getStringSet(KEYS, emptySet()) ?: emptySet())
            .filter { (it.substringAfter(':').toLongOrNull() ?: 0L) > now - 45 * DAY_MS }
            .toMutableSet()
        keep.add("$id:$due")
        prefs(context).edit { putStringSet(KEYS, keep) }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
