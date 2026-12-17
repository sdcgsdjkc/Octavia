package com.vladislav.carcontrol.notify

import com.vladislav.carcontrol.data.CarState

/** Виды событий, о которых мы уведомляем. Настройка «по умолчанию» — как просил пользователь. */
enum class NotifKind(val title: String, val phrase: String, val defaultOn: Boolean, val channel: Channel) {
    ALARM("Тревога", "Тревога!", true, Channel.ALARM),
    ARMED("Постановка на охрану", "Поставлена на охрану", true, Channel.ARM),
    DISARMED("Снятие с охраны", "Снята с охраны", true, Channel.DISARM),
    ENGINE_STARTING("Двигатель заводится", "Двигатель заводится", false, Channel.ENGINE_INFO),
    ENGINE_STARTED("Двигатель запущен", "Двигатель запущен", true, Channel.ENGINE),
    ENGINE_STOP_SOON("Скоро остановка двигателя", "Двигатель скоро заглушится", true, Channel.ENGINE_INFO),
    ENGINE_STOPPED("Двигатель заглушен", "Двигатель заглушен", false, Channel.ENGINE_INFO),
    IGNITION_ON("Зажигание включено", "Зажигание включено", false, Channel.ENGINE_INFO),
    IGNITION_OFF("Зажигание выключено", "Зажигание выключено", false, Channel.ENGINE_INFO),
    DOORS("Открыта дверь", "Открыта дверь", true, Channel.DOORS),
    TRUNK("Открыт багажник", "Открыт багажник", true, Channel.DOORS),
    HOOD("Открыт капот", "Открыт капот", true, Channel.DOORS),
    LOW_BATTERY("Аккумулятор садится", "Аккумулятор садится", true, Channel.BATTERY),
    LOW_BALANCE("Баланс сигнализации", "Баланс сигнализации ниже порога", true, Channel.BATTERY),
    OFFLINE("Связь", "Машина не на связи", false, Channel.OTHER),
    OTHER("Прочие события StarLine", "Событие StarLine", true, Channel.OTHER);

    /** Каналы уведомлений Android (у каждого — свой звук). */
    enum class Channel(val id: String, val title: String) {
        ALARM("alarm_v1", "Тревога"),
        ARM("arm_v1", "Охрана: постановка"),
        DISARM("disarm_v1", "Охрана: снятие"),
        ENGINE("engine_v1", "Двигатель: запуск"),
        ENGINE_INFO("engine_info_v1", "Двигатель и зажигание"),
        DOORS("doors_v1", "Двери, багажник и капот"),
        BATTERY("battery_v1", "Аккумулятор и баланс"),
        OTHER("other_v1", "Прочее"),
    }
}

/** Разобранное уведомление StarLine 2: «<устройство>: <событие> (<источник>)». */
data class ParsedText(val kind: NotifKind, val event: String, val source: String?, val minutes: Int? = null) {
    /** Тело нашего уведомления: понятная фраза + источник («Двигатель запущен · по будильнику»). */
    val body: String get() {
        val main = when (kind) {
            NotifKind.ENGINE_STOP_SOON -> minutes?.let { "Двигатель заглушится через $it мин" } ?: kind.phrase
            NotifKind.ALARM -> if (event.isNotBlank() && !event.equals("тревога", true)) "Тревога: ${event.replaceFirstChar { it.lowercase() }}" else kind.phrase
            NotifKind.OTHER -> event.ifBlank { kind.phrase }
            else -> kind.phrase
        }
        return if (source != null) "$main · $source" else main
    }
}

/**
 * Разбор текста уведомлений StarLine 2. Решаем по тексту — мгновенно, без запроса к серверу.
 * Видели: «Сигнализация StarLine: Двигатель запущен (Сработал будильник)»,
 * «…: Двигатель: до остановки 1 минута (Запрос с сервера)», «…: Охрана отключена (BLE-метка)».
 */
object StarlineText {
    /** Слова, с которых начинается само событие (тогда префикса «устройство: » нет). */
    private val eventHeads = listOf("двигатель", "охрана", "зажигание", "тревога", "баланс", "дверь", "двери", "багажник", "капот",
        "напряжение", "акб", "постановка", "снятие", "сработал", "нет связи", "потеря связи")

    fun parse(title: CharSequence?, text: CharSequence?, bigText: CharSequence? = null): ParsedText {
        val raw = listOf(bigText, text, title).firstOrNull { !it.isNullOrBlank() && it.contains(':') }?.toString()
            ?: listOf(bigText, text, title).firstOrNull { !it.isNullOrBlank() }?.toString().orEmpty()
        var event = raw.trim()
        // «Сигнализация StarLine: …» — отрезаем имя устройства (но не «Двигатель: …»)
        val colon = event.indexOf(": ")
        if (colon > 0 && eventHeads.none { event.substring(0, colon).trim().lowercase().startsWith(it) }) {
            event = event.substring(colon + 2).trim()
        }
        // хвост «(Запрос с сервера)» — источник
        var source: String? = null
        Regex("""\(([^()]*)\)\s*$""").find(event)?.let { m ->
            source = sourceName(m.groupValues[1]); event = event.substring(0, m.range.first).trim()
        }
        val kind = classify(event).takeIf { it != NotifKind.OTHER } ?: classify(raw)
        val minutes = Regex("""до остановки\s+(\d+)""", RegexOption.IGNORE_CASE).find(event)?.groupValues?.get(1)?.toIntOrNull()
        return ParsedText(kind, event, source, minutes)
    }

    fun sourceName(s: String): String = when {
        s.contains("запрос", true) -> "по запросу"
        s.contains("будильник", true) -> "по будильнику"
        s.contains("метк", true) -> "меткой"
        s.contains("брелок", true) -> "брелоком"
        s.contains("приложен", true) -> "из приложения"
        else -> s.trim().replaceFirstChar { it.lowercase() }
    }

    fun classify(eventText: String): NotifKind {
        val t = eventText.lowercase()
        fun has(vararg w: String) = w.any { it in t }
        return when {
            has("охрана отключена", "охрана выключена", "снятие с охраны", "снята с охраны") -> NotifKind.DISARMED
            has("охрана включена", "постановка на охрану", "поставлена на охрану") -> NotifKind.ARMED
            has("тревог", "сработал датчик", "удар", "нарушение", "взлом") -> NotifKind.ALARM
            has("начал заводиться") -> NotifKind.ENGINE_STARTING
            Regex("""до остановки\s+\d+\s+минут""").containsMatchIn(t) || has("до остановки") -> NotifKind.ENGINE_STOP_SOON
            has("двигатель запущен") -> NotifKind.ENGINE_STARTED
            Regex("""двигатель\s+(заглушен|остановлен)""").containsMatchIn(t) -> NotifKind.ENGINE_STOPPED
            has("зажигание включено") -> NotifKind.IGNITION_ON
            has("зажигание выключено") -> NotifKind.IGNITION_OFF
            has("баланс sim", "баланс сим") -> NotifKind.LOW_BALANCE
            has("капот") && has("открыт") -> NotifKind.HOOD
            has("багажник") && has("открыт") -> NotifKind.TRUNK
            has("двер") && has("открыт") -> NotifKind.DOORS
            has("напряжение", "акб", "аккумулятор") -> NotifKind.LOW_BATTERY
            has("нет связи", "потеря связи") -> NotifKind.OFFLINE
            else -> NotifKind.OTHER
        }
    }
}

/** Запасной путь: текст незнакомый — сравниваем состояние до и после обновления. */
object EventClassifier {
    fun classify(old: CarState, new: CarState): List<NotifKind> {
        if (old.deviceId.isEmpty()) return if (new.alarm) listOf(NotifKind.ALARM) else emptyList()
        val out = mutableListOf<NotifKind>()
        if (new.alarm && !old.alarm) out += NotifKind.ALARM
        if (new.armed && !old.armed) out += NotifKind.ARMED
        if (!new.armed && old.armed) out += NotifKind.DISARMED
        if (new.engineRunning && !old.engineRunning) out += NotifKind.ENGINE_STARTED
        if (!new.engineRunning && old.engineRunning) out += NotifKind.ENGINE_STOPPED
        if (new.doorsOpen && !old.doorsOpen) out += NotifKind.DOORS
        if (new.trunkOpen && !old.trunkOpen) out += NotifKind.TRUNK
        if (new.hoodOpen && !old.hoodOpen) out += NotifKind.HOOD
        val nb = new.batteryVoltage; val ob = old.batteryVoltage
        if (nb != null && nb < 11.8 && (ob == null || ob >= 11.8)) out += NotifKind.LOW_BATTERY
        if (!new.online && old.online) out += NotifKind.OFFLINE
        return out
    }
}
