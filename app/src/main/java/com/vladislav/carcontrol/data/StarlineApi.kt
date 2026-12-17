package com.vladislav.carcontrol.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpCookie
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.TimeZone

/** Ошибки StarLine с готовым текстом для пользователя. */
sealed class StarlineException(message: String) : Exception(message) {
    class NotConfigured : StarlineException("Не заданы данные входа StarLine — откройте Настройки → Аккаунт StarLine")
    class Auth(msg: String) : StarlineException(msg)
    class Offline : StarlineException("Нет интернета. Проверьте связь и потяните экран вниз")
    class Http(val code: Int) : StarlineException("Сервер StarLine временно не отвечает. Повторите позже")
    class Server(msg: String) : StarlineException(msg)
    class Decode : StarlineException("StarLine ответил с ошибкой. Попробуйте ещё раз через минуту")
    class Captcha(val sid: String, val imageUrl: String) : StarlineException("StarLine просит ввести код с картинки")
    class SmsRequired : StarlineException(
        "StarLine просит код из СМС — приложение пока так не умеет. Попросите помочь того, кто настраивал телефон.")
    /** Виджет не входит по паролю (чтобы не вызвать капчу) — ждёт, пока откроют приложение. */
    class NeedsLogin : StarlineException("Нужно войти заново — откройте приложение")
    class BudgetExhausted : StarlineException("Запросы на сегодня закончились — завтра обновление снова заработает")
}

/**
 * Клиент StarLine Open API (developer.starline.ru).
 *
 * Вход: getCode → getToken → user/login (SHA-1 пароль) → auth.slid → кука `slnet` (~24 ч) + user_id.
 * `slid_token` сохраняем: продление сессии — один запрос auth.slid без пароля (и без капчи).
 * Каждый HTTP-запрос учитывается в [RequestBudget].
 */
class StarlineApi(
    private val http: Http,
    private val budget: RequestBudget,
    private val sessions: SessionStore,
    private val credentials: () -> Credentials,
    private val cacheDir: File? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()
    private var session: Session = sessions.load()
    private var captchaAnswer: Pair<String, String>? = null

    /** Ответ на капчу — уйдёт со следующей попыткой входа по паролю. */
    fun setCaptcha(sid: String, code: String) { captchaAnswer = sid to code }

    val hasSession get() = session.slnet != null || session.slidToken != null

    fun logout() { session = Session(); sessions.save(session) }

    // ── Публичные методы ──

    /** Все устройства пользователя одним запросом (v3 user data). */
    suspend fun fetchDevices(allowPasswordLogin: Boolean = true): List<CarState> {
        val json = authed(allowPasswordLogin) { uid -> get("$DEV/json/v3/user/$uid/data") }
        val ud = json.obj("user_data") ?: json
        val list = ud.arr("devices").objects() + ud.arr("shared_devices").objects()
        if (list.isEmpty()) throw StarlineException.Server("В аккаунте StarLine нет устройств")
        return list.map(::parseDevice)
    }

    /** Полный вход с новыми данными (экран входа / смена аккаунта): сессию начинаем заново. */
    suspend fun signIn(creds: Credentials): List<CarState> {
        mutex.withLock { session = Session(); sessions.save(session) }
        return authed(true, creds) { uid -> get("$DEV/json/v3/user/$uid/data") }.let { json ->
            val ud = json.obj("user_data") ?: json
            val list = ud.arr("devices").objects() + ud.arr("shared_devices").objects()
            if (list.isEmpty()) throw StarlineException.Server("В аккаунте StarLine нет устройств")
            list.map(::parseDevice)
        }
    }

    /** Команда машине. Один запрос, ответ — когда машина выполнит (до 2 мин). */
    suspend fun send(cmd: CarCommand, deviceId: String) {
        val body = JSONObject().put("type", cmd.type).put(cmd.type, cmd.value)
        val json = authed(true) { post("$DEV/json/v1/device/$deviceId/set_param", body, timeoutMs = 125_000) }
        val code = json.value("code").asInt()
        if (code != null && code != 200) throw StarlineException.Server(commandError(code, json.value("codestring").asStr()))
    }

    /** Журнал событий за период (мс). */
    suspend fun fetchEvents(deviceId: String, fromMs: Long, toMs: Long = clock()): List<Pair<Int, Long>> {
        val body = JSONObject().put("period_start", fromMs / 1000).put("period_end", toMs / 1000)
        val json = authed(true) { post("$DEV/json/v2/device/$deviceId/events", body) }
        return json.arr("events").objects().mapNotNull { e ->
            val code = e.value("type").asInt() ?: return@mapNotNull null
            val ts = e.value("timestamp").asDouble() ?: return@mapNotNull null
            code to (ts * 1000).toLong()
        }.sortedByDescending { it.second }
    }

    /** Справочник кодов событий (без авторизации, кэшируется на диск — запрашиваем один раз). */
    suspend fun eventLibrary(): Map<Int, String> {
        val file = cacheDir?.let { File(it, "events_lib.json") }
        file?.takeIf { it.exists() }?.let { f ->
            runCatching {
                val j = JSONObject(f.readText())
                return j.keys().asSequence().associate { it.toInt() to j.getString(it) }
            }
        }
        val json = runCatching { get("$DEV/json/v3/library/events", cookie = false) }.getOrNull() ?: return emptyMap()
        val map = json.arr("eventDescriptions").objects().mapNotNull { e ->
            val c = e.value("code").asInt() ?: return@mapNotNull null
            val d = e.value("desc").asStr() ?: return@mapNotNull null
            c to d
        }.toMap()
        if (map.isNotEmpty()) file?.let { f ->
            runCatching { f.writeText(JSONObject(map.mapKeys { it.key.toString() }).toString()) }
        }
        return map
    }

    /** Поездки за период (≤ 24 ч на запрос — ограничение StarLine). */
    suspend fun fetchTrips(deviceId: String, fromMs: Long, toMs: Long): TripsSummary {
        val body = JSONObject().put("begin", fromMs / 1000).put("end", toMs / 1000)
            .put("split_way", true).put("filtering", true)
            .put("time_shift", TimeZone.getDefault().getOffset(clock()) / 60_000)
        return TripsSummary.parse(authed(true) { post("$DEV/json/v1/device/$deviceId/ways", body) })
    }

    // ── Авторизация ──

    private suspend fun authed(allowPassword: Boolean, creds: Credentials? = null,
                               op: suspend (String) -> JSONObject): JSONObject {
        mutex.withLock { ensureSession(allowPassword, creds) }
        val uid = session.userId ?: throw StarlineException.Auth("Нет user_id")
        try {
            val json = op(uid)
            val code = json.value("code").asInt()
            if (code == 403 || (code == 500 && json.value("codestring").asStr()?.contains("user not found") == true)) {
                throw StarlineException.Http(403)
            }
            return json
        } catch (e: StarlineException.Http) {
            if (e.code != 401 && e.code != 403) throw e
            // сессия протухла раньше срока — один повтор с новой сессией
            mutex.withLock {
                session = session.copy(slnet = null, expiresAt = 0)
                ensureSession(allowPassword, creds)
            }
            return op(session.userId ?: uid)
        }
    }

    private suspend fun ensureSession(allowPassword: Boolean, override: Credentials?) {
        if (session.isValid(clock())) return
        // 1) продлить по сохранённому slid_token (1 запрос, без пароля)
        session.slidToken?.let { st ->
            try { slid(st); return } catch (e: StarlineException.Offline) { throw e } catch (_: StarlineException) {}
        }
        if (!allowPassword) throw StarlineException.NeedsLogin()
        // 2) полный вход по паролю (4 запроса)
        val c = (override ?: credentials()).trimmed()
        if (!c.isComplete) throw StarlineException.NotConfigured()
        val code = get("$ID/application/getCode?appId=${enc(c.appId)}&secret=${md5(c.appSecret)}", cookie = false)
            .obj("desc")?.value("code").asStr()?.takeIf { it.isNotEmpty() }
            ?: throw StarlineException.Auth("StarLine: неверный App ID или Secret")
        val appToken = get("$ID/application/getToken?appId=${enc(c.appId)}&secret=${md5(c.appSecret + code)}", cookie = false)
            .obj("desc")?.value("token").asStr()?.takeIf { it.isNotEmpty() }
            ?: throw StarlineException.Auth("StarLine: нет токена приложения")
        var form = "login=${enc(c.login)}&pass=${sha1(c.password)}"
        captchaAnswer?.let { (sid, answer) -> form += "&captchaSid=${enc(sid)}&captchaCode=${enc(answer)}"; captchaAnswer = null }
        val login = postForm("$ID/user/login", form, mapOf("Token" to appToken))
        val desc = login.obj("desc")
        val userToken = desc?.value("user_token").asStr()
        if (userToken.isNullOrEmpty()) {
            val sid = desc?.value("captchaSid").asStr()
            val img = desc?.value("captchaImg").asStr()
            if (!sid.isNullOrEmpty() && !img.isNullOrEmpty()) throw StarlineException.Captcha(sid, img)
            if (login.value("state").asInt() == 2) throw StarlineException.SmsRequired()
            throw StarlineException.Auth("Неверный логин или пароль StarLine")
        }
        session = session.copy(slidToken = userToken)
        sessions.save(session)
        slid(userToken)
    }

    private fun slid(token: String) {
        val r = perform(HttpRequest("$DEV/json/v2/auth.slid", "POST",
            mapOf("Content-Type" to "application/json"), JSONObject().put("slid_token", token).toString()))
        if (r.code != 200) {
            if (r.code == 401 || r.code == 403) { session = session.copy(slidToken = null); sessions.save(session) }
            throw StarlineException.Auth("Сессия StarLine не создана")
        }
        val cookie = r.setCookies.flatMap { runCatching { HttpCookie.parse(it) }.getOrDefault(emptyList()) }
            .firstOrNull { it.name == "slnet" } ?: throw StarlineException.Auth("Сессия StarLine не создана")
        val uid = runCatching { JSONObject(r.body).value("user_id").asStr() }.getOrNull()
            ?.takeIf { it.isNotEmpty() } ?: throw StarlineException.Auth("Сессия StarLine не создана")
        val life = if (cookie.maxAge > 0) cookie.maxAge * 1000 else 4 * 3600_000L
        session = Session(cookie.value, uid, token, clock() + life.coerceAtMost(24 * 3600_000L))
        sessions.save(session)
    }

    // ── HTTP ──

    private fun perform(req: HttpRequest): HttpResponse {
        if (budget.hardExhausted) throw StarlineException.BudgetExhausted()
        budget.record()
        return http.execute(req)
    }

    private fun get(url: String, cookie: Boolean = true): JSONObject {
        val h = if (cookie && session.slnet != null) mapOf("Cookie" to "slnet=${session.slnet}") else emptyMap()
        return decode(perform(HttpRequest(url, "GET", h)))
    }

    private fun post(url: String, json: JSONObject, timeoutMs: Int = 20_000): JSONObject {
        val h = mutableMapOf("Content-Type" to "application/json")
        session.slnet?.let { h["Cookie"] = "slnet=$it" }
        return decode(perform(HttpRequest(url, "POST", h, json.toString(), timeoutMs)))
    }

    private fun postForm(url: String, form: String, headers: Map<String, String>): JSONObject =
        decode(perform(HttpRequest(url, "POST", headers + ("Content-Type" to "application/x-www-form-urlencoded"), form)))

    private fun decode(r: HttpResponse): JSONObject {
        if (r.code !in 200..299) {
            if (r.code == 429) throw StarlineException.Server("Превышен лимит запросов StarLine")
            throw StarlineException.Http(r.code)
        }
        return runCatching { JSONObject(r.body) }.getOrNull() ?: throw StarlineException.Decode()
    }

    // ── Разбор ──

    private fun commandError(code: Int, text: String?) = when (code) {
        1005 -> "Машина не на связи"
        405 -> "Команда недоступна для этого пользователя"
        403 -> "Сессия истекла — повторите"
        else -> text ?: "Команда не выполнена ($code)"
    }

    companion object {
        private const val DEV = "https://developer.starline.ru"
        private const val ID = "https://id.starline.ru/apiV3"

        fun md5(s: String) = hash(s, "MD5")
        fun sha1(s: String) = hash(s, "SHA-1")
        private fun hash(s: String, algo: String) =
            MessageDigest.getInstance(algo).digest(s.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

        fun parseDevice(d: JSONObject): CarState {
            val state = d.obj("state") ?: d.obj("car_state") ?: JSONObject()
            val common = d.obj("common") ?: d
            val pos = d.obj("position")
            val obd = d.obj("obd")
            fun b(k: String) = state.value(k).asBool()

            var balance: String? = null
            var balanceValue: Double? = null
            var balanceLow = false
            var payUrl: String? = null
            fun readBalance(o: JSONObject?) {
                o ?: return
                o.value("value").asDouble()?.let { balanceValue = it; balance = "%.0f %s".format(it, o.value("currency").asStr() ?: "₽") }
                // StarLine сам помечает малый остаток
                balanceLow = o.value("extra_low_balance").asBool() || o.value("low_balance").asBool()
                payUrl = o.value("url_payment").asStr()?.takeIf { it.startsWith("http") }
            }
            d.optJSONArray("balance")?.let { arr ->
                val list = arr.objects()
                readBalance(list.firstOrNull { it.optString("key") == "active" } ?: list.firstOrNull())
            } ?: readBalance(d.optJSONObject("balance")?.obj("active"))

            val loc = pos?.let { p ->
                val x = p.value("x").asDouble(); val y = p.value("y").asDouble()
                // ВНИМАНИЕ: у StarLine x — ДОЛГОТА, y — ШИРОТА (в iOS-версии было перепутано).
                if (x != null && y != null && (x != 0.0 || y != 0.0))
                    CarLocation(latitude = y, longitude = x, speed = p.value("s").asDouble(), timestamp = p.value("ts").asDouble()?.let { (it * 1000).toLong() })
                else null
            }
            val activity = (d.value("activity_ts") ?: d.value("ts_activity")).asDouble()
            val battery = common.value("battery").asDouble()
            val batteryIsVolt = common.value("battery_type").asStr()?.let { it == "volt" } ?: true
            // Список возможностей устройства. state.webasto приходит (false) даже без подогревателя —
            // кнопку «Подогрев» показываем, только если в functions есть подогрев.
            val functions = d.optJSONArray("functions")?.let { a -> (0 until a.length()).map { a.optString(it) } }
            val hasHeater = functions?.any { it.contains("webasto", true) || it.contains("heater", true) || it.contains("preheat", true) }
                ?: state.has("webasto")
            val canRemoteStart = functions?.any { it == "rstart_cfg" || it == "prolong_rstart" || it == "controls" } ?: true
            fun has(f: String) = functions?.contains(f) == true
            // датчики и доп. канал: есть флаг в state или настройка в functions
            val shock = state.has("shock_bpass") || has("shock_cfg") || has("shock_bpass")
            val tilt = state.has("tilt_bpass") || has("tilt_cfg") || has("tilt_bpass")
            val out = state.has("out") || has("out")
            val phone = (d.value("phone") ?: d.value("telephone")).asStr()?.takeIf { it.isNotBlank() }
                ?: d.optJSONArray("balance")?.objects()?.let { l -> (l.firstOrNull { it.optString("key") == "active" } ?: l.firstOrNull()) }
                    ?.value("number").asStr()?.takeIf { it.isNotBlank() }

            return CarState(
                deviceId = d.value("device_id").asStr() ?: "",
                name = d.value("alias").asStr()?.takeIf { it.isNotEmpty() && !it.startsWith("Сигнализация") }
                    ?: CarState.DEFAULT_NAME,
                online = d.value("status").asInt() == 1,
                updatedAt = activity?.let { (it * 1000).toLong() },
                armed = b("arm"),
                engineRunning = b("ign") || b("r_start"),
                ignition = b("run"),
                alarm = b("alarm"),
                valetMode = b("valet"),
                hijack = b("hijack"),
                webasto = if (hasHeater) b("webasto") else null,
                remoteStartAvailable = canRemoteStart,
                doorsOpen = b("door"),
                trunkOpen = b("trunk"),
                hoodOpen = b("hood"),
                handbrake = if (state.has("hbrake")) b("hbrake") else null,
                cabinTemp = (common.value("ctemp") ?: common.value("mayak_temp")).asInt(),
                engineTemp = common.value("etemp").asInt(),
                batteryVoltage = if (batteryIsVolt) battery else null,
                fuelLitres = obd?.value("fuel_litres").asDouble(),
                fuelPercent = obd?.value("fuel_percent").asInt(),
                mileageKm = obd?.value("mileage").asInt(),
                gsmLevel = common.value("gsm_lvl").asInt(),
                gpsSatellites = pos?.value("sat_qty").asInt(),
                simBalance = balance,
                location = loc,
                plate = d.value("registration_plate").asStr()?.takeIf { it.isNotEmpty() }?.uppercase(),
                shockBypass = if (shock) b("shock_bpass") else null,
                tiltBypass = if (tilt) b("tilt_bpass") else null,
                outOn = if (out) b("out") else null,
                valetAvailable = functions == null || state.has("valet"),
                pokeAvailable = functions == null || has("controls") || has("poke"),
                phone = phone,
                simBalanceValue = balanceValue, simBalanceLow = balanceLow, paymentUrl = payUrl,
                alarmCause = if (b("alarm")) AlarmCause.fromDevice(d) else null,
            )
        }
    }
}
