package com.vladislav.carcontrol.logic

import com.vladislav.carcontrol.data.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** Логика клиента StarLine на поддельном транспорте — ни одного настоящего запроса. */
class StarlineApiTest {
    private val creds = Credentials("123", "secret", "user", "pass")

    /** Поддельный сервер: отвечает по URL, записывает запросы. */
    private class FakeHttp(val handler: (HttpRequest) -> HttpResponse) : Http {
        val calls = mutableListOf<HttpRequest>()
        override fun execute(req: HttpRequest): HttpResponse { calls += req; return handler(req) }
    }

    private val deviceJson = """{"user_data":{"devices":[{"device_id":"864","alias":"","status":1,"activity_ts":1700000000,
        "state":{"arm":1,"ign":0,"door":1,"trunk":0,"hood":0,"alarm":0,"webasto":0},
        "common":{"ctemp":"-3","etemp":5,"battery":12.4,"gsm_lvl":20},
        "position":{"x":82.588113,"y":49.972486,"sat_qty":9,"ts":1700000000},
        "registration_plate":"123abc16"}]}}"""

    private fun server(login: String = """{"state":1,"desc":{"user_token":"UT"}}""") = FakeHttp { r ->
        when {
            "getCode" in r.url -> HttpResponse(200, """{"state":1,"desc":{"code":"C"}}""")
            "getToken" in r.url -> HttpResponse(200, """{"state":1,"desc":{"token":"T"}}""")
            "user/login" in r.url -> HttpResponse(200, login)
            "auth.slid" in r.url -> HttpResponse(200, """{"code":200,"user_id":"42"}""",
                listOf("slnet=SL123; Max-Age=86400; Path=/; HttpOnly"))
            "/user/42/data" in r.url -> {
                assertEquals("slnet=SL123", r.headers["Cookie"])
                HttpResponse(200, deviceJson)
            }
            else -> HttpResponse(404, "{}")
        }
    }

    private fun api(http: Http, sessions: SessionStore = MemorySessionStore(), budget: RequestBudget = RequestBudget(null)) =
        StarlineApi(http, budget, sessions, { creds })

    @Test fun positionXIsLongitudeYIsLatitude() {
        val d = JSONObject("""{"device_id":"1","position":{"x":82.588113,"y":49.972486}}""")
        val loc = StarlineApi.parseDevice(d).location!!
        assertEquals(49.97, loc.latitude, 0.01)
        assertEquals(82.59, loc.longitude, 0.01)
    }

    /** Форма настоящего ответа (значения подставные). */
    @Test fun realDeviceShape() {
        val d = JSONObject("""{"device_id":"1","alias":"Octavia","typename":"Сигнализация","registration_plate":"","status":1,
            "state":{"arm":true,"ign":false,"run":false,"door":false,"hood":false,"trunk":false,"alarm":false,"webasto":false,
                     "valet":false,"hbrake":false,"r_start":false},
            "functions":["achievements","adv_controls","adv_guard","adv_state","battery_start","controls","eng_sensor","events",
                "geofences","gsm","gsm_control","info","int_sensor","mon_cfg","motorhours_reset","obd_params","offless_hijack",
                "position","prolong_rstart","push","reminders","rstart_cfg","shock_cfg","state","superuser","tracking","wakeups"],
            "common":{"etemp":38,"ctemp":55,"battery":13.27,"gsm_lvl":24,"gps_lvl":8},
            "position":{"x":82.616493,"y":49.888034,"s":0},
            "obd":{"fuel_litres":22,"fuel_percent":null,"mileage":377108},
            "balance":[{"key":"active","value":7,"currency":"₸","operator":"Beeline, Казахстан","number":"+70000000000","state":1}],
            "r_start":{"temp":{"has":true,"value":-12},"battery":{"has":true,"value":1170}}}""")
        val s = StarlineApi.parseDevice(d)
        assertEquals("Octavia", s.name)
        assertNull("пустой номер не показываем", s.plate)
        assertTrue(s.online); assertTrue(s.armed); assertFalse(s.engineRunning); assertFalse(s.doorsOpen)
        assertNull("webasto=false, но подогрева нет в functions — кнопку прячем", s.webasto)
        assertTrue("запуск есть (controls/rstart_cfg)", s.remoteStartAvailable)
        assertEquals(38, s.engineTemp); assertEquals(55, s.cabinTemp); assertEquals(13.27, s.batteryVoltage!!, 0.001)
        assertEquals(22.0, s.fuelLitres!!, 0.01); assertNull(s.fuelPercent); assertEquals(377108, s.mileageKm)
        assertEquals("7 ₸", s.simBalance)
        assertEquals(49.888, s.location!!.latitude, 0.001); assertEquals(82.616, s.location!!.longitude, 0.001)
    }

    @Test fun heaterShownWhenFunctionsHaveIt() {
        val d = JSONObject("""{"device_id":"1","state":{"webasto":1},"functions":["controls","webasto"]}""")
        assertEquals(true, StarlineApi.parseDevice(d).webasto)
    }

    @Test fun tripPointsAlsoSwapXY() {
        val t = TripsSummary.parse(JSONObject("""{"mileage":1000,"way":[{"type":"TRACK","mileage":1000,
            "nodes":[{"x":82.58,"y":49.97,"t":1700000000},{"x":82.60,"y":49.98,"t":1700000600}]}]}"""))
        assertEquals(1, t.trips.size)
        assertEquals(49.97, t.trips[0].points[0].latitude, 0.001)
        assertEquals(82.58, t.trips[0].points[0].longitude, 0.001)
    }

    @Test fun parseDeviceFields() {
        val s = StarlineApi.parseDevice(JSONObject(deviceJson).getJSONObject("user_data").getJSONArray("devices").getJSONObject(0))
        assertTrue(s.armed); assertTrue(s.doorsOpen); assertFalse(s.engineRunning); assertTrue(s.online)
        assertEquals(-3, s.cabinTemp); assertEquals(5, s.engineTemp); assertEquals(12.4, s.batteryVoltage!!, 0.001)
        assertEquals(false, s.webasto); assertTrue(s.remoteStartAvailable); assertEquals("123ABC16", s.plate); assertEquals(CarState.DEFAULT_NAME, s.name)
        assertEquals(1700000000_000L, s.updatedAt)
    }

    @Test fun fullLoginThenSessionReused() = runBlocking {
        val http = server()
        val sessions = MemorySessionStore()
        val budget = RequestBudget(null)
        val a = api(http, sessions, budget)
        assertEquals("864", a.fetchDevices().single().deviceId)
        assertEquals(5, http.calls.size)                    // getCode, getToken, login, auth.slid, data
        assertEquals(StarlineApi.sha1("pass"), Regex("pass=([0-9a-f]+)").find(http.calls[2].body!!)!!.groupValues[1])
        assertEquals("UT", sessions.session.slidToken)
        assertEquals("SL123", sessions.session.slnet)
        a.fetchDevices()
        assertEquals("повторный опрос — без входа, 1 запрос", 6, http.calls.size)
        assertEquals(6, budget.last24h)
        // перезапуск приложения: сессия из хранилища, без входа
        val b = api(http, sessions)
        b.fetchDevices()
        assertEquals(7, http.calls.size)
    }

    @Test fun expiredSessionRenewedBySlidTokenWithoutPassword() = runBlocking {
        val http = server()
        val sessions = MemorySessionStore(Session("OLD", "42", "UT", expiresAt = 0))
        api(http, sessions).fetchDevices()
        assertEquals(listOf(false, false), listOf(http.calls.any { "getCode" in it.url }, http.calls.any { "user/login" in it.url }))
        assertEquals(2, http.calls.size)
    }

    @Test fun captchaIsReported() = runBlocking {
        val http = server("""{"state":0,"desc":{"captchaSid":"S1","captchaImg":"https://id.starline.ru/captcha/S1.png"}}""")
        val a = api(http)
        val e = runCatching { a.fetchDevices() }.exceptionOrNull()
        assertTrue(e is StarlineException.Captcha)
        assertEquals("S1", (e as StarlineException.Captcha).sid)
        a.setCaptcha("S1", "ab12")
        runCatching { a.fetchDevices() }
        assertTrue(http.calls.last { "user/login" in it.url }.body!!.contains("captchaSid=S1&captchaCode=ab12"))
    }

    @Test fun smsTwoFactorHasClearMessage() = runBlocking {
        val e = runCatching { api(server("""{"state":2,"desc":{}}""")).fetchDevices() }.exceptionOrNull()
        assertTrue(e is StarlineException.SmsRequired)
        assertTrue(e!!.message!!.contains("СМС"))
    }

    @Test fun wrongPassword() = runBlocking {
        val e = runCatching { api(server("""{"state":0,"desc":{"message":"bad"}}""")).fetchDevices() }.exceptionOrNull()
        assertTrue(e is StarlineException.Auth)
    }

    @Test fun widgetModeNeverLogsInWithPassword() = runBlocking {
        val http = server()
        val e = runCatching { api(http).fetchDevices(allowPasswordLogin = false) }.exceptionOrNull()
        assertTrue(e is StarlineException.NeedsLogin)
        assertEquals(0, http.calls.size)
    }

    @Test fun notConfiguredMakesNoRequests() = runBlocking {
        val http = server()
        val a = StarlineApi(http, RequestBudget(null), MemorySessionStore(), { Credentials() })
        assertTrue(runCatching { a.fetchDevices() }.exceptionOrNull() is StarlineException.NotConfigured)
        assertEquals(0, http.calls.size)
    }

    @Test fun hardLimitBlocksRequests() = runBlocking {
        val budget = RequestBudget(null)
        repeat(RequestBudget.HARD_LIMIT) { budget.record() }
        val http = server()
        assertTrue(runCatching { api(http, budget = budget).fetchDevices() }.exceptionOrNull() is StarlineException.BudgetExhausted)
        assertEquals(0, http.calls.size)
    }

    @Test fun commandBody() = runBlocking {
        val http = FakeHttp { r ->
            if ("set_param" in r.url) HttpResponse(200, """{"code":200}""") else HttpResponse(404, "")
        }
        val a = api(http, MemorySessionStore(Session("SL", "42", "UT", Long.MAX_VALUE)))
        a.send(CarCommand.START_ENGINE, "864")
        val body = JSONObject(http.calls.single().body!!)
        assertEquals("ign", body.getString("type")); assertEquals(1, body.getInt("ign"))
    }

    @Test fun commandErrorText() = runBlocking {
        val http = FakeHttp { HttpResponse(200, """{"code":1005,"codestring":"x"}""") }
        val a = api(http, MemorySessionStore(Session("SL", "42", "UT", Long.MAX_VALUE)))
        val e = runCatching { a.send(CarCommand.ARM, "864") }.exceptionOrNull()
        assertEquals("Машина не на связи", e?.message)
    }
}

class RequestBudgetTest {
    @Test fun intervalByUsage() {
        assertEquals(10_000L, RequestBudget.intervalFor(0))
        assertEquals(10_000L, RequestBudget.intervalFor(599))
        assertEquals(30_000L, RequestBudget.intervalFor(600))
        assertEquals(30_000L, RequestBudget.intervalFor(749))
        assertEquals(60_000L, RequestBudget.intervalFor(750))
        assertEquals(60_000L, RequestBudget.intervalFor(850))
        assertEquals(300_000L, RequestBudget.intervalFor(851))
        assertEquals(300_000L, RequestBudget.intervalFor(899))
        assertNull("≥ 900 — только вручную", RequestBudget.intervalFor(900))
        assertNull(RequestBudget.intervalFor(1000))
    }

    @Test fun backoff() {
        assertEquals(listOf(0L, 10_000L, 20_000L, 40_000L, 60_000L, 60_000L), (0..5).map { RequestBudget.backoffMs(it) })
    }

    @Test fun rollingWindow() {
        var now = 1_000_000_000L
        val b = RequestBudget(null) { now }
        assertEquals(900, b.dailyLimit)
        assertEquals(10_000L, b.pollIntervalMs())
        repeat(650) { b.record() }
        assertEquals(30_000L, b.pollIntervalMs())
        repeat(250) { b.record() }
        assertNull(b.pollIntervalMs())
        now += RequestBudget.DAY + 1
        assertEquals(0, b.last24h)
        assertEquals(10_000L, b.pollIntervalMs())
    }
}

class ModelsTest {
    @Test fun carStateJsonRoundTrip() {
        val s = com.vladislav.carcontrol.core.CarStore.demoState()
        assertEquals(s, CarState.fromJson(JSONObject(s.toJson().toString())))
    }
    @Test fun snapshotRoundTrip() {
        val w = WidgetSnapshot.from(com.vladislav.carcontrol.core.CarStore.demoState())
        assertEquals(w, WidgetSnapshot.fromJson(JSONObject(w.toJson().toString())))
    }
    @Test fun eventKinds() {
        assertEquals(CarEvent.Kind.ALARM, CarEvent.kind(305))
        assertEquals(CarEvent.Kind.SECURITY, CarEvent.kind(501))
        assertEquals(CarEvent.Kind.ENGINE, CarEvent.kind(601))
        assertEquals(CarEvent.Kind.SERVICE, CarEvent.kind(437))
        assertEquals(CarEvent.Kind.INFO, CarEvent.kind(1))
    }
}
