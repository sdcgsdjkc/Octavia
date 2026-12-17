package com.vladislav.carcontrol.data

import android.content.SharedPreferences
import org.json.JSONObject

/** Снимок состояния машины для виджета. Пишет приложение (или фоновое обновление виджета). */
data class WidgetSnapshot(
    val name: String,
    val online: Boolean,
    val armed: Boolean,
    val alarm: Boolean,
    val engineRunning: Boolean,
    /** Двери (без багажника — он отдельно). */
    val doorsOpen: Boolean,
    val hoodOpen: Boolean,
    val cabinTemp: Int?,
    val engineTemp: Int?,
    val batteryVoltage: Double?,
    val updatedAt: Long,
    /** Когда данные получены из StarLine (приложением или виджетом). */
    val fetchedAt: Long?,
    val deviceId: String?,
    /** Текст причины тревоги («Сработал датчик удара»), если известна. */
    val alarmReason: String? = null,
    val trunkOpen: Boolean = false,
) {
    val doorsOrTrunkOpen get() = doorsOpen || trunkOpen

    fun toJson(): JSONObject = JSONObject().put("name", name).put("online", online).put("armed", armed).put("alarm", alarm)
        .put("engine", engineRunning).put("doors", doorsOpen).put("trunk", trunkOpen).put("hood", hoodOpen).putOpt("ctemp", cabinTemp)
        .putOpt("etemp", engineTemp).putOpt("batt", batteryVoltage).put("updatedAt", updatedAt)
        .putOpt("fetchedAt", fetchedAt).putOpt("deviceId", deviceId).putOpt("alarmReason", alarmReason)

    companion object {
        val placeholder = WidgetSnapshot(CarState.DEFAULT_NAME, true, true, false, false, false, false,
            18, 34, 12.6, System.currentTimeMillis(), null, null)

        fun from(s: CarState, name: String? = null, fetchedAt: Long? = System.currentTimeMillis()) = WidgetSnapshot(
            name ?: s.name, s.online, s.armed, s.alarm, s.engineRunning, s.doorsOpen, s.hoodOpen,
            s.cabinTemp, s.engineTemp, s.batteryVoltage, s.updatedAt ?: System.currentTimeMillis(), fetchedAt,
            s.deviceId.ifEmpty { null }, if (s.alarm) (s.alarmCause ?: AlarmHints.recent())?.badge else null, s.trunkOpen)

        fun fromJson(j: JSONObject) = WidgetSnapshot(j.optString("name", CarState.DEFAULT_NAME), j.optBoolean("online"),
            j.optBoolean("armed"), j.optBoolean("alarm"), j.optBoolean("engine"), j.optBoolean("doors", j.optBoolean("open")), j.optBoolean("hood"),
            j.value("ctemp").asInt(), j.value("etemp").asInt(), j.value("batt").asDouble(),
            j.optLong("updatedAt"), j.value("fetchedAt").asDouble()?.toLong(), j.value("deviceId").asStr(), j.value("alarmReason").asStr(),
            j.optBoolean("trunk"))
    }
}

class SnapshotStore(private val prefs: SharedPreferences) {
    fun load(): WidgetSnapshot? = prefs.getString(KEY, null)?.let {
        runCatching { WidgetSnapshot.fromJson(JSONObject(it)) }.getOrNull()
    }
    fun save(s: WidgetSnapshot) { prefs.edit().putString(KEY, s.toJson().toString()).apply() }
    fun clear() { prefs.edit().remove(KEY).apply() }
    private companion object { const val KEY = "widget.snapshot" }
}
