package com.vladislav.carcontrol.data

import org.json.JSONObject

/** Что вызвало тревогу. Датчики — «тряска» машины и волны удара; двери/капот — открытый кадр. */
enum class AlarmCause(val badge: String, val lcd: String, val sensor: Boolean) {
    SHOCK("Сработал датчик удара", "УДАР", true),
    TILT("Датчик наклона", "НАКЛОН", true),
    MOVE("Датчик движения", "ДВИЖ", true),
    DOOR("Тревога: открыта дверь", "ДВЕРЬ", false),
    TRUNK("Тревога: открыт багажник", "БАГАЖН", false),
    HOOD("Тревога: открыт капот", "КАПОТ", false),
    IGNITION("Тревога: включено зажигание", "ЗАЖИГ", false);

    companion object {
        /**
         * Причина из данных устройства: объект `alarm_state` (флаги shock_h/shock_l, tilt, move, door, trunk, hood, ign…).
         * Незнакомые ключи и другой формат — просто null («Тревога!»).
         */
        fun fromDevice(d: JSONObject): AlarmCause? {
            val a = d.optJSONObject("alarm_state") ?: return null
            fun on(vararg k: String) = k.any { a.value(it).asBool() }
            return when {
                on("shock_h", "shock_l", "shock") -> SHOCK
                on("tilt") -> TILT
                on("move", "add_h", "add_l") -> MOVE
                on("door") -> DOOR
                on("trunk") -> TRUNK
                on("hood") -> HOOD
                on("ign", "run") -> IGNITION
                else -> null
            }
        }

        /** Причина по тексту уведомления StarLine («удар», «наклон», «движени», «дверь», «багажник», «капот»). */
        fun fromText(text: String?): AlarmCause? {
            val t = text?.lowercase() ?: return null
            return when {
                "удар" in t -> SHOCK
                "наклон" in t -> TILT
                "движени" in t -> MOVE
                "двер" in t -> DOOR
                "багажник" in t -> TRUNK
                "капот" in t -> HOOD
                else -> null
            }
        }
    }
}

/** Последняя подсказка о причине из уведомления StarLine — действует 2 минуты. */
object AlarmHints {
    @Volatile private var cause: AlarmCause? = null
    @Volatile private var at = 0L
    const val TTL_MS = 120_000L

    fun put(c: AlarmCause, now: Long = System.currentTimeMillis()) { cause = c; at = now }
    fun recent(now: Long = System.currentTimeMillis()): AlarmCause? = cause?.takeIf { now - at <= TTL_MS }
    fun clear() { cause = null; at = 0 }
}
