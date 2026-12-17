package com.vladislav.carcontrol.data

import org.json.JSONArray
import org.json.JSONObject

/** Состояние машины в терминах приложения (не зависит от формата StarLine). */
data class CarState(
    val deviceId: String = "",
    val name: String = DEFAULT_NAME,
    val online: Boolean = false,
    val updatedAt: Long? = null,

    // Охрана и двигатель
    val armed: Boolean = false,
    val engineRunning: Boolean = false,
    val ignition: Boolean = false,
    val alarm: Boolean = false,
    val valetMode: Boolean = false,
    val hijack: Boolean = false,
    val webasto: Boolean? = null,
    val remoteStartAvailable: Boolean = false,

    // Кузов
    val doorsOpen: Boolean = false,
    val trunkOpen: Boolean = false,
    val hoodOpen: Boolean = false,
    val handbrake: Boolean? = null,

    // Датчики
    val cabinTemp: Int? = null,
    val engineTemp: Int? = null,
    val outdoorTemp: Int? = null,
    val batteryVoltage: Double? = null,
    val fuelLitres: Double? = null,
    val fuelPercent: Int? = null,
    val mileageKm: Int? = null,

    // Связь
    val gsmLevel: Int? = null,          // 0…30
    val gpsSatellites: Int? = null,
    val simBalance: String? = null,
    val location: CarLocation? = null,
    val plate: String? = null,

    // Возможности устройства (null — функции нет: кнопку не показываем)
    /** Датчик удара отключён (обход). */
    val shockBypass: Boolean? = null,
    /** Датчик наклона отключён (обход). */
    val tiltBypass: Boolean? = null,
    /** Дополнительный канал (выход) включён. */
    val outOn: Boolean? = null,
    val valetAvailable: Boolean = true,
    val pokeAvailable: Boolean = true,
    /** Номер SIM-карты сигнализации — для звонка на неё. */
    val phone: String? = null,
    /** Баланс SIM числом (для порога), признак «мало» от StarLine и ссылка на оплату. */
    val simBalanceValue: Double? = null,
    val simBalanceLow: Boolean = false,
    val paymentUrl: String? = null,
    /** Причина тревоги из данных устройства (alarm_state), если StarLine её даёт. */
    val alarmCause: AlarmCause? = null,
) {
    val allClosed get() = !doorsOpen && !trunkOpen && !hoodOpen
    val doorsOrTrunkOpen get() = doorsOpen || trunkOpen

    fun toJson(): JSONObject = JSONObject().apply {
        put("deviceId", deviceId); put("name", name); put("online", online); putOpt("updatedAt", updatedAt)
        put("armed", armed); put("engineRunning", engineRunning); put("ignition", ignition); put("alarm", alarm)
        put("valetMode", valetMode); put("hijack", hijack); putOpt("webasto", webasto)
        put("remoteStartAvailable", remoteStartAvailable)
        put("doorsOpen", doorsOpen); put("trunkOpen", trunkOpen); put("hoodOpen", hoodOpen); putOpt("handbrake", handbrake)
        putOpt("cabinTemp", cabinTemp); putOpt("engineTemp", engineTemp); putOpt("outdoorTemp", outdoorTemp)
        putOpt("batteryVoltage", batteryVoltage); putOpt("fuelLitres", fuelLitres); putOpt("fuelPercent", fuelPercent)
        putOpt("mileageKm", mileageKm); putOpt("gsmLevel", gsmLevel); putOpt("gpsSatellites", gpsSatellites)
        putOpt("simBalance", simBalance); putOpt("plate", plate)
        putOpt("shockBypass", shockBypass); putOpt("tiltBypass", tiltBypass); putOpt("outOn", outOn)
        put("valetAvailable", valetAvailable); put("pokeAvailable", pokeAvailable); putOpt("phone", phone)
        putOpt("simBalanceValue", simBalanceValue); put("simBalanceLow", simBalanceLow); putOpt("paymentUrl", paymentUrl)
        putOpt("alarmCause", alarmCause?.name)
        location?.let { put("location", it.toJson()) }
    }

    companion object {
        const val DEFAULT_NAME = "Skoda Octavia"
        val placeholder = CarState()

        fun fromJson(j: JSONObject): CarState = CarState(
            deviceId = j.optString("deviceId"), name = j.optString("name", DEFAULT_NAME),
            online = j.optBoolean("online"), updatedAt = j.value("updatedAt").asDouble()?.toLong(),
            armed = j.optBoolean("armed"), engineRunning = j.optBoolean("engineRunning"),
            ignition = j.optBoolean("ignition"), alarm = j.optBoolean("alarm"), valetMode = j.optBoolean("valetMode"),
            hijack = j.optBoolean("hijack"), webasto = if (j.has("webasto")) j.optBoolean("webasto") else null,
            remoteStartAvailable = j.optBoolean("remoteStartAvailable"),
            doorsOpen = j.optBoolean("doorsOpen"), trunkOpen = j.optBoolean("trunkOpen"), hoodOpen = j.optBoolean("hoodOpen"),
            handbrake = if (j.has("handbrake")) j.optBoolean("handbrake") else null,
            cabinTemp = j.value("cabinTemp").asInt(), engineTemp = j.value("engineTemp").asInt(),
            outdoorTemp = j.value("outdoorTemp").asInt(), batteryVoltage = j.value("batteryVoltage").asDouble(),
            fuelLitres = j.value("fuelLitres").asDouble(), fuelPercent = j.value("fuelPercent").asInt(),
            mileageKm = j.value("mileageKm").asInt(), gsmLevel = j.value("gsmLevel").asInt(),
            gpsSatellites = j.value("gpsSatellites").asInt(), simBalance = j.value("simBalance").asStr(),
            location = j.obj("location")?.let(CarLocation::fromJson), plate = j.value("plate").asStr(),
            shockBypass = if (j.has("shockBypass")) j.optBoolean("shockBypass") else null,
            tiltBypass = if (j.has("tiltBypass")) j.optBoolean("tiltBypass") else null,
            outOn = if (j.has("outOn")) j.optBoolean("outOn") else null,
            valetAvailable = j.optBoolean("valetAvailable", true), pokeAvailable = j.optBoolean("pokeAvailable", true),
            phone = j.value("phone").asStr(),
            simBalanceValue = j.value("simBalanceValue").asDouble(), simBalanceLow = j.optBoolean("simBalanceLow"),
            paymentUrl = j.value("paymentUrl").asStr(),
            alarmCause = j.value("alarmCause").asStr()?.let { n -> AlarmCause.entries.firstOrNull { it.name == n } },
        )
    }
}

data class CarLocation(val latitude: Double, val longitude: Double, val speed: Double? = null, val timestamp: Long? = null) {
    fun toJson(): JSONObject = JSONObject().put("lat", latitude).put("lon", longitude).putOpt("speed", speed).putOpt("ts", timestamp)
    companion object {
        fun fromJson(j: JSONObject) = CarLocation(j.optDouble("lat"), j.optDouble("lon"),
            j.value("speed").asDouble(), j.value("ts").asDouble()?.toLong())
    }
}

/** Событие из журнала (поставлен на охрану, тревога, запуск…). */
data class CarEvent(val id: String, val date: Long, val title: String, val kind: Kind) {
    enum class Kind { SECURITY, ALARM, ENGINE, INFO, SERVICE, BATTERY }

    companion object {
        /** Вид по коду, но аккумулятор узнаём по тексту — у него свой значок. */
        fun kind(code: Int, title: String): Kind {
            val t = title.lowercase()
            return if (kind(code) != Kind.ALARM && (t.contains("акб") || t.contains("аккумулятор") || t.contains("напряжени"))) Kind.BATTERY
            else kind(code)
        }

        /** Тексты журнала StarLine — к словам приложения. */
        fun humanize(title: String): String = title
            .replace("Постановка в охрану", "Постановка на охрану").replace("постановка в охрану", "постановка на охрану")
            .replace("АКБ", "аккумулятора").replace("Сервисный режим", "Режим СТО")

        fun kind(code: Int): Kind = when (code) {
            in 300 until 400, 425, 669 -> Kind.ALARM
            501, 502, 401, 402 -> Kind.SECURITY
            in 600 until 640 -> Kind.ENGINE
            403, 404, 406, 408, 409, 410, 437, 660 -> Kind.SERVICE
            else -> Kind.INFO
        }
    }
}

/** Команды машине. */
enum class CarCommand(val title: String, val type: String, val value: Int) {
    ARM("Поставить на охрану", "arm", 1),
    DISARM("Снять с охраны", "arm", 0),
    START_ENGINE("Запустить двигатель", "ign", 1),
    STOP_ENGINE("Заглушить двигатель", "ign", 0),
    FIND_CAR("Посигналить", "poke", 1),
    WEBASTO_ON("Включить подогреватель", "webasto", 1),
    WEBASTO_OFF("Выключить подогреватель", "webasto", 0),
    VALET_ON("Включить режим СТО", "valet", 1),
    VALET_OFF("Выключить режим СТО", "valet", 0);
    // Датчик удара (shock_bpass), датчик наклона (tilt_bpass) и доп. канал (out) УБРАНЫ:
    // эти типы set_param не проверены на настоящей машине. Оставлены только команды, которые уже
    // использует iOS-версия: arm, ign, poke, valet, webasto.

    /** Требует подтверждения отпечатком/PIN (снимают защиту или управляют машиной). */
    val needsAuth get() = this in setOf(DISARM, START_ENGINE, VALET_ON)

    /** Кнопка подтверждения — «опасным» цветом, как role: .destructive в iOS. */
    val destructive get() = this in setOf(DISARM, START_ENGINE, VALET_ON)

    /** Вопрос в окне подтверждения (с названием машины). */
    fun question(car: String): String = when (this) {
        ARM -> "Поставить $car на охрану?"
        DISARM -> "Снять $car с охраны?"
        START_ENGINE -> "Запустить двигатель $car?"
        STOP_ENGINE -> "Заглушить двигатель $car?"
        FIND_CAR -> "Посигналить, чтобы найти $car?"
        WEBASTO_ON -> "Включить подогреватель?"
        WEBASTO_OFF -> "Выключить подогреватель?"
        VALET_ON -> "Включить режим СТО?"
        VALET_OFF -> "Выключить режим СТО?"
    }

    /** Кнопка «нет» в окне подтверждения. */
    val cancelTitle: String get() = when (this) {
        ARM -> "Не ставить"
        DISARM -> "Не снимать"
        START_ENGINE -> "Не запускать"
        STOP_ENGINE -> "Не глушить"
        FIND_CAR -> "Не сигналить"
        WEBASTO_ON, VALET_ON -> "Не включать"
        WEBASTO_OFF, VALET_OFF -> "Не выключать"
    }

    /** Что сейчас происходит (пока команда идёт). */
    val progress: String get() = when (this) {
        ARM -> "Ставлю на охрану…"
        DISARM -> "Снимаю с охраны…"
        START_ENGINE -> "Запускаю двигатель…"
        STOP_ENGINE -> "Глушу двигатель…"
        FIND_CAR -> "Машина сейчас посигналит…"
        WEBASTO_ON -> "Включаю подогреватель…"
        WEBASTO_OFF -> "Выключаю подогреватель…"
        VALET_ON -> "Включаю режим СТО…"
        VALET_OFF -> "Выключаю режим СТО…"
    }

    /** Итог по новому состоянию машины; null — состояние ещё не подтвердило команду. */
    fun confirmedBy(s: CarState): String? = when (this) {
        ARM -> "Машина под охраной".takeIf { s.armed }
        DISARM -> "Машина снята с охраны".takeIf { !s.armed }
        START_ENGINE -> "Двигатель работает".takeIf { s.engineRunning }
        STOP_ENGINE -> "Двигатель заглушен".takeIf { !s.engineRunning }
        FIND_CAR -> "Машина сигналит"
        WEBASTO_ON -> "Подогреватель включён".takeIf { s.webasto != false }
        WEBASTO_OFF -> "Подогреватель выключен".takeIf { s.webasto != true }
        VALET_ON -> "Режим СТО включён — машина без охраны".takeIf { s.valetMode }
        VALET_OFF -> "Режим СТО выключен".takeIf { !s.valetMode }
    }
}

/** Итог поездок за период. */
data class TripsSummary(val mileageMeters: Double = 0.0, val movingSeconds: Int = 0, val trips: List<Trip> = emptyList()) {
    data class Trip(val id: Int, val start: Long, val end: Long, val mileageMeters: Double, val points: List<CarLocation>)

    companion object {
        fun parse(json: JSONObject): TripsSummary {
            val trips = mutableListOf<Trip>()
            json.arr("way").objects().filter { it.optString("type") == "TRACK" }.forEach { seg ->
                val nodes = seg.arr("nodes").objects().mapNotNull { n ->
                    val x = n.value("x").asDouble() ?: return@mapNotNull null
                    val y = n.value("y").asDouble() ?: return@mapNotNull null
                    // у StarLine x — долгота, y — широта
                    CarLocation(latitude = y, longitude = x, speed = n.value("s").asDouble(), timestamp = n.value("t").asDouble()?.let { (it * 1000).toLong() })
                }
                val first = nodes.firstOrNull()?.timestamp ?: return@forEach
                val last = nodes.lastOrNull()?.timestamp ?: return@forEach
                trips += Trip(trips.size, first, last, seg.value("mileage").asDouble() ?: 0.0, nodes)
            }
            return TripsSummary(json.value("mileage").asDouble() ?: 0.0, json.value("moving_time").asInt() ?: 0,
                trips.sortedByDescending { it.start })
        }
    }
}

internal fun JSONArray.toStringList(): List<String> = (0 until length()).map { getString(it) }
