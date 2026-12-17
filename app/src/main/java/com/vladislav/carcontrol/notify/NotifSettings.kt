package com.vladislav.carcontrol.notify

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** Одно уведомление StarLine, как его увидел слушатель. */
data class StarlineNotif(val key: String, val pkg: String, val title: String?, val text: String?, val time: Long)

/** Настройки уведомлений. Compose-состояние — экран настроек обновляется сам. */
object NotifSettings {
    private var prefs: SharedPreferences? = null

    var enabled by mutableStateOf(true); private set
    var hideStarline by mutableStateOf(true); private set
    var kinds by mutableStateOf(NotifKind.entries.associateWith { it.defaultOn }); private set

    fun init(p: SharedPreferences) {
        prefs = p
        enabled = p.getBoolean("notif.enabled", true)
        hideStarline = p.getBoolean("notif.hideStarline", true)
        kinds = NotifKind.entries.associateWith { p.getBoolean("notif.kind.${it.name}", it.defaultOn) }
    }

    fun isOn(k: NotifKind) = enabled && kinds[k] == true

    fun changeEnabled(v: Boolean) { enabled = v; prefs?.edit()?.putBoolean("notif.enabled", v)?.apply() }
    fun changeHideStarline(v: Boolean) { hideStarline = v; prefs?.edit()?.putBoolean("notif.hideStarline", v)?.apply() }
    fun setKind(k: NotifKind, v: Boolean) { kinds = kinds + (k to v); prefs?.edit()?.putBoolean("notif.kind.${k.name}", v)?.apply() }
}

/** Журнал последних 20 уведомлений StarLine — только на телефоне, чтобы узнать их настоящие тексты. */
object NotifLog {
    const val MAX = 20
    private var prefs: SharedPreferences? = null
    var entries by mutableStateOf(listOf<StarlineNotif>()); private set

    fun init(p: SharedPreferences) {
        prefs = p
        entries = runCatching {
            val a = JSONArray(p.getString(KEY, "[]"))
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                StarlineNotif(o.optString("key"), o.optString("pkg"), o.optString("title").ifEmpty { null },
                    o.optString("text").ifEmpty { null }, o.optLong("time"))
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized fun add(n: StarlineNotif) {
        entries = (listOf(n) + entries).take(MAX)
        save()
    }

    fun clear() { entries = emptyList(); save() }

    private fun save() {
        val a = JSONArray()
        entries.forEach { a.put(JSONObject().put("key", it.key).put("pkg", it.pkg).put("title", it.title ?: "").put("text", it.text ?: "").put("time", it.time)) }
        prefs?.edit()?.putString(KEY, a.toString())?.apply()
    }

    private const val KEY = "notif.log"
}
