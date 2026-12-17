package com.vladislav.carcontrol.core

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vladislav.carcontrol.data.CarCommand
import com.vladislav.carcontrol.data.CarEvent
import com.vladislav.carcontrol.data.CarLocation
import com.vladislav.carcontrol.data.CarState
import com.vladislav.carcontrol.data.Credentials
import com.vladislav.carcontrol.data.CredentialsStore
import com.vladislav.carcontrol.data.RequestBudget
import com.vladislav.carcontrol.data.SnapshotStore
import com.vladislav.carcontrol.data.StarlineApi
import com.vladislav.carcontrol.data.StarlineException
import com.vladislav.carcontrol.data.TripsSummary
import com.vladislav.carcontrol.data.UrlConnectionHttp
import com.vladislav.carcontrol.data.WidgetSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

/** Капча StarLine: sid для ответа и картинка. */
/** Плашка хода/итога команды на главном экране. */
data class CommandNote(val text: String, val kind: Kind, val id: Int) {
    enum class Kind { PROGRESS, OK, ERROR, INFO }
}

data class CaptchaRequest(val sid: String, val imageUrl: String, val image: Bitmap? = null)

/**
 * Состояние приложения: данные машины, опрос в пределах суточного бюджета, команды, аварийка и звуки.
 * Поля — Compose-состояние: экраны перерисовываются сами.
 */
class CarStore(
    private val app: Context,
    val api: StarlineApi,
    val budget: RequestBudget,
    private val credentialsStore: CredentialsStore,
    private val snapshots: SnapshotStore,
    private val prefs: SharedPreferences,
    private val scope: CoroutineScope = MainScope(),
    /** Обновить виджеты на рабочем столе (в тестах — пусто). */
    private val onWidgetChanged: suspend () -> Unit = {},
) {
    var state by mutableStateOf(loadCache() ?: CarState.placeholder); internal set
    var devices by mutableStateOf(listOf<CarState>()); private set
    var isLoading by mutableStateOf(false); internal set
    var errorText by mutableStateOf<String?>(null); internal set
    var statusMessage by mutableStateOf<String?>(null); internal set
    var pending by mutableStateOf<CarCommand?>(null); internal set
    /** Ход и итог последней команды — показывается плашкой внизу главного экрана (обновление её не стирает). */
    var commandNote by mutableStateOf<CommandNote?>(null); internal set
    private var noteSeq = 0
    private fun note(text: String, kind: CommandNote.Kind) { commandNote = CommandNote(text, kind, ++noteSeq) }
    fun dismissNote() { commandNote = null }
    var events by mutableStateOf(listOf<CarEvent>()); internal set
    var eventsLoading by mutableStateOf(false); private set
    var trips by mutableStateOf<TripsSummary?>(null); internal set
    var tripsLoading by mutableStateOf(false); private set
    var requests24h by mutableIntStateOf(budget.last24h); private set
    /** Кадр мигания аварийки (true — фонари горят). */
    var hazardOn by mutableStateOf(false); internal set
    var captcha by mutableStateOf<CaptchaRequest?>(null); internal set
    /** Растёт на каждое начало тревоги / новый удар — по нему герой один раз «вздрагивает». */
    var shakeKey by mutableIntStateOf(0); internal set

    /** Причина текущей тревоги: из данных устройства или из свежего (≤ 2 мин) уведомления StarLine. */
    val alarmCause: com.vladislav.carcontrol.data.AlarmCause?
        get() = if (!state.alarm) null else state.alarmCause ?: com.vladislav.carcontrol.data.AlarmHints.recent()

    var credentials by mutableStateOf(credentialsStore.load()); private set
    var signingIn by mutableStateOf(false); private set
    var signInError by mutableStateOf<String?>(null); internal set
    /** Автовход (данные из сборки или сохранённые) не удался — показываем экран входа с причиной. */
    var loginFailed by mutableStateOf(false); internal set
    /** Демо-режим: посмотреть приложение без аккаунта. Ни одного запроса к StarLine. */
    var demo by mutableStateOf(false); internal set

    var customName by mutableStateOf(prefs.getString("car.name", "").orEmpty()); private set
    /** Имя в шапке: своё, а если не задано — выбранное название на рабочем столе. */
    val displayName: String get() = customName.ifEmpty { com.vladislav.carcontrol.data.LauncherName.selected.label }
    var selectedDeviceId by mutableStateOf(prefs.getString("car.deviceId", "").orEmpty()); private set
    var requireAuth by mutableStateOf(prefs.getBoolean("auth.biometric", true)); private set
    /** Меняется при выборе/удалении своего фото — экраны перечитывают картинку. */
    var photoVersion by mutableIntStateOf(0); private set

    /** Экран входа: данных нет и не демо. */
    val needsLogin get() = !demo && (!credentials.isComplete || loginFailed)

    private var hazardJob: Job? = null
    private var pollJob: Job? = null
    private var lastFetch = 0L
    /** Время своей последней команды: обновление после неё не должно повторно мигать/чирпать. */
    private var lastCommandAt = 0L
    private var eventLib: Map<Int, String> = emptyMap()
    /** Вход с этими данными ждёт ответа на капчу. */
    private var pendingSignIn: Credentials? = null
    /** После ошибки входа (пароль, капча, СМС) автоопрос по паролю не повторяем — иначе StarLine включит капчу. */
    private var authBlocked = false

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }
    private fun now() = System.currentTimeMillis()

    init { applyName() }

    // ── Настройки ──

    fun updateCustomName(name: String) {
        customName = name.trim(); prefs.edit().putString("car.name", customName).apply(); applyName(); publishWidget()
    }

    fun selectDevice(id: String) {
        selectedDeviceId = id; prefs.edit().putString("car.deviceId", id).apply(); pickDevice(); publishWidget()
    }

    fun updateRequireAuth(on: Boolean) { requireAuth = on; prefs.edit().putBoolean("auth.biometric", on).apply() }

    fun photoChanged() { photoVersion++; publishWidget() }

    // ── Вход ──

    /** Вход с экрана входа или из настроек. Данные сохраняются только после успешного входа. */
    fun signIn(c: Credentials) {
        val creds = c.trimmed()
        if (!creds.isComplete || signingIn) return
        scope.launch {
            signingIn = true; signInError = null
            try {
                val list = io { api.signIn(creds) }
                credentialsStore.save(creds)
                credentials = creds
                pendingSignIn = null; authBlocked = false; demo = false; loginFailed = false
                applyDevices(list, react = false)
                errorText = null
                startPolling()
            } catch (e: StarlineException.Captcha) {
                pendingSignIn = creds
                showCaptcha(e)
                signInError = e.message
            } catch (e: Exception) {
                signInError = e.message ?: "Ошибка входа"
            } finally {
                signingIn = false
                requests24h = budget.last24h
            }
        }
    }

    fun submitCaptcha(code: String) {
        val c = captcha ?: return
        captcha = null
        api.setCaptcha(c.sid, code.trim())
        val creds = pendingSignIn
        if (creds != null) signIn(creds) else { authBlocked = false; scope.launch { refresh(manual = true) } }
    }

    fun dismissCaptcha() { captcha = null }

    private fun showCaptcha(e: StarlineException.Captcha) {
        authBlocked = true
        captcha = CaptchaRequest(e.sid, e.imageUrl)
        scope.launch {
            val bmp = io { loadImage(e.imageUrl) }
            if (captcha?.sid == e.sid) captcha = captcha?.copy(image = bmp)
        }
    }

    private fun loadImage(url: String): Bitmap? {
        if (UrlConnectionHttp.isTestEnvironment) return null
        return runCatching {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 15_000; c.readTimeout = 15_000
            try { c.inputStream.use { BitmapFactory.decodeStream(it) } } finally { c.disconnect() }
        }.getOrNull()
    }

    fun signOut() {
        stopPolling()
        hazardJob?.cancel(); hazardOn = false; Feedback.stopAlarm()
        api.logout()
        credentialsStore.signOut()
        credentials = credentialsStore.load()
        prefs.edit().remove("car.cache").apply()
        snapshots.clear()
        devices = emptyList(); events = emptyList(); trips = null; eventsLoadedOnce = false
        state = CarState.placeholder; applyName()
        demo = false; errorText = null; statusMessage = null; signInError = null; authBlocked = false; loginFailed = false; lastFetch = 0
        scope.launch { runCatching { onWidgetChanged() } }
    }

    // ── Опрос ──

    /** Запускать, когда приложение на экране; в фоне не опрашиваем (бережём лимит). */
    fun startPolling() {
        if (demo || needsLogin) return
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                val interval = currentPollIntervalMs
                if (interval == null) { delay(60_000); continue }           // лимит исчерпан — только вручную
                // данные свежие (своя команда, обновление по уведомлению, возврат в приложение) — ждём остаток
                val since = now() - lastFetch
                if (since < interval) { delay(interval - since); continue }
                // капча / экран входа / ошибка входа — не опрашиваем
                if (captcha != null || needsLogin || authBlocked) { delay(1_000); continue }
                refresh(manual = false)
                if (lastFetch < now() - 1_000) lastFetch = now()             // неудачная попытка тоже считается — без спама
            }
        }
    }

    /** Сетевые ошибки подряд — для отступа 10 → 20 → 40 → 60 с. */
    var netErrors by mutableIntStateOf(0); private set

    /** Текущий интервал опроса: по лимиту, но не чаще отступа после ошибок; null — только вручную. */
    val currentPollIntervalMs: Long?
        get() = budget.pollIntervalMs()?.let { maxOf(it, RequestBudget.backoffMs(netErrors)) }

    fun stopPolling() { pollJob?.cancel(); pollJob = null }

    suspend fun refresh(manual: Boolean) {
        if (demo) { lastFetch = now(); return }
        if (needsLogin && !api.hasSession) return
        if (!manual && budget.remaining == 0) {
            statusMessage = "Автообновление на сегодня закончилось. Чтобы обновить, потяните экран вниз"
            return
        }
        if (manual) authBlocked = false
        isLoading = true
        try {
            val list = io { api.fetchDevices() }
            lastFetch = now()
            errorText = null
            netErrors = 0
            applyDevices(list, react = true)
        } catch (e: StarlineException.Captcha) {
            showCaptcha(e)
            errorText = e.message
        } catch (e: StarlineException) {
            if (e is StarlineException.Offline || e is StarlineException.Http || e is StarlineException.Server) netErrors++
            if (e is StarlineException.Auth || e is StarlineException.SmsRequired || e is StarlineException.NotConfigured) {
                authBlocked = true
                // вход по паролю не прошёл (а не просто сеть) — отправляем на экран входа
                if (!api.hasSession) { loginFailed = true; signInError = e.message; stopPolling() }
            }
            errorText = e.message
        } catch (e: Exception) {
            netErrors++
            errorText = "Не удалось обновить. Проверьте интернет и потяните экран вниз"
        } finally {
            isLoading = false
            requests24h = budget.last24h
        }
    }

    fun refreshAsync() { scope.launch { refresh(manual = true) } }

    /** Свежие данные пришли не из опроса (обновление по уведомлению StarLine). Возвращает выбранную машину. */
    fun applyExternal(list: List<CarState>, react: Boolean): CarState {
        lastFetch = now(); errorText = null
        applyDevices(list, react)
        requests24h = budget.last24h
        return state
    }

    /** StarLine прислал «тревогу», приложение открыто — сирена и аварийка сразу, до обновления данных. */
    fun alarmFromNotification() {
        shakeKey++          // новый удар — ещё раз «вздрогнуть»
        if (state.alarm) return
        state = state.copy(alarm = true)
        hazardWhileAlarm()
    }

    /** Демо: открыть/закрыть двери, багажник или капот. */
    fun demoToggle(part: String) {
        if (!demo) return
        state = when (part) {
            "doors" -> state.copy(doorsOpen = !state.doorsOpen)
            "trunk" -> state.copy(trunkOpen = !state.trunkOpen)
            else -> state.copy(hoodOpen = !state.hoodOpen)
        }
    }

    /** Демо: тревога «открыт багажник» (кадр багажника сразу, по причине тревоги), через 8 с — отбой. */
    fun demoTrunkAlarm() {
        if (!demo) return
        state = state.copy(alarm = true, alarmCause = com.vladislav.carcontrol.data.AlarmCause.TRUNK)
        hazardWhileAlarm()
        scope.launch { delay(8000); if (demo) state = state.copy(alarm = false, alarmCause = null) }
    }

    /** Демо: тревога от датчика удара при закрытых дверях, через 8 с — отбой. */
    fun demoShockAlarm() {
        if (!demo) return
        state = state.copy(alarm = true, alarmCause = com.vladislav.carcontrol.data.AlarmCause.SHOCK, doorsOpen = false, trunkOpen = false)
        shakeKey++
        hazardWhileAlarm()
        scope.launch { delay(8000); if (demo) state = state.copy(alarm = false, alarmCause = null) }
    }

    private fun applyDevices(list: List<CarState>, react: Boolean) {
        val before = state
        devices = list
        if (lastFetch == 0L) lastFetch = now()
        pickDevice()
        if (react) reactToChanges(before, state)
        prefs.edit().putString("car.cache", state.toJson().toString()).apply()
        publishWidget()
    }

    private fun pickDevice() {
        if (devices.isEmpty()) return
        var s = devices.firstOrNull { it.deviceId == selectedDeviceId } ?: devices[0]
        s = s.copy(name = displayName)
        state = s
        statusMessage = if (s.online) null else OFFLINE_TEXT
    }

    /** Обновить имя в шапке (после смены своего имени или названия на рабочем столе). */
    fun applyName() { state = state.copy(name = displayName) }

    private fun loadCache(): CarState? = prefs.getString("car.cache", null)?.let {
        runCatching { CarState.fromJson(JSONObject(it)) }.getOrNull()
    }

    // ── Виджет ──

    /** Снимок для виджета на рабочем столе (виджет сам ходит в StarLine, только если снимок старше 10 минут). */
    fun publishWidget() {
        if (demo || state.deviceId.isEmpty()) return
        val prev = snapshots.load()
        snapshots.save(WidgetSnapshot.from(state, fetchedAt = if (lastFetch > 0) lastFetch else prev?.fetchedAt))
        scope.launch { runCatching { onWidgetChanged() } }
    }

    // ── Аварийка ──

    /** Мигнуть аварийкой N раз. С [chirp] — чирп сирены на каждую вспышку, как у сигнализации. */
    fun flashHazard(times: Int, onMs: Long = 380, offMs: Long = 340, chirp: Boolean = false) {
        hazardJob?.cancel()
        hazardJob = scope.launch {
            repeat(times) {
                hazardOn = true
                if (chirp) Feedback.play(Feedback.Sound.CHIRP1)
                delay(onMs)
                hazardOn = false
                delay(offMs)
            }
        }
    }

    /**
     * Охрана: 1 вспышка + 1 чирп (chirp1, 0,6 с), снятие: 2 вспышки + 2 чирпа (chirp2, 1,3 с — по ~0,67 с на чирп).
     * Звуки — записи настоящего брелока, вспышки идут в такт с ними.
     */
    fun securitySignal(armed: Boolean) {
        Feedback.play(if (armed) Feedback.Sound.CHIRP1 else Feedback.Sound.CHIRP2)
        if (armed) flashHazard(1, onMs = 420, offMs = 200) else flashHazard(2, onMs = 330, offMs = 340)
    }

    /** Мигать и выть, пока идёт тревога (проверяется по состоянию). */
    private fun hazardWhileAlarm() {
        hazardJob?.cancel()
        hazardJob = scope.launch {
            Feedback.startAlarm()
            try {
                while (isActive && state.alarm) {
                    hazardOn = !hazardOn
                    delay(360)
                }
            } finally {
                hazardOn = false
                Feedback.stopAlarm()
            }
        }
    }

    internal fun reactToChanges(old: CarState, new: CarState) {
        if (old.deviceId.isEmpty() || old.deviceId != new.deviceId) return
        if (new.alarm && !old.alarm) { shakeKey++; hazardWhileAlarm(); return }
        if (new.alarm && new.alarmCause != null && new.alarmCause != old.alarmCause) shakeKey++
        if (!new.alarm && old.alarm) Feedback.stopAlarm()
        // изменения с брелока/другого телефона; свою команду уже отыграли
        if (now() - lastCommandAt <= 20_000) return
        if (new.armed != old.armed) securitySignal(new.armed)
        if (new.engineRunning && !old.engineRunning) Feedback.play(Feedback.Sound.ENGINE)
    }

    /** При запуске приложения машина уже в тревоге (из кэша) — продолжаем мигать и выть. */
    fun resumeAlarmIfNeeded() { if (state.alarm && hazardJob?.isActive != true) hazardWhileAlarm() }

    // ── Команды ──

    /** [authenticate] — отпечаток/PIN для опасных команд (из Activity). */
    fun send(cmd: CarCommand, authenticate: suspend (String) -> Boolean) {
        pending?.let { p -> note("Подождите — ещё выполняется: ${p.progress.trimEnd('…').lowercase()}", CommandNote.Kind.INFO); return }
        if (state.deviceId.isEmpty() && !demo) return
        scope.launch {
            // отпечаток/пароль — по настройкам пользователя для каждой команды
            if (com.vladislav.carcontrol.data.AuthPrefs.requires(cmd) && !authenticate(cmd.title)) {
                note("Отменено — команда не отправлена", CommandNote.Kind.INFO); return@launch
            }
            pending = cmd
            note(cmd.progress, CommandNote.Kind.PROGRESS)
            try {
                if (demo) { delay(1200); state = applyDemo(state, cmd) } else io { api.send(cmd, state.deviceId) }
                lastCommandAt = now()
                when (cmd) {
                    // find.wav — 3 чирпа за 2,2 с; первые вспышки в такт, дальше ~10 с аварийки, пока машина сигналит
                    CarCommand.FIND_CAR -> { Feedback.play(Feedback.Sound.FIND); flashHazard(14, onMs = 400, offMs = 340) }
                    CarCommand.ARM -> securitySignal(true)
                    CarCommand.DISARM -> securitySignal(false)
                    CarCommand.START_ENGINE -> Feedback.play(Feedback.Sound.ENGINE)
                    else -> Feedback.success()
                }
                if (!demo) refresh(manual = true)
                // итог — по настоящему новому состоянию, а не «команда ушла»
                note(cmd.confirmedBy(state) ?: "Команда отправлена — ждём ответа машины", CommandNote.Kind.OK)
            } catch (e: StarlineException.Captcha) {
                showCaptcha(e); note(e.message ?: "StarLine просит ввести код с картинки", CommandNote.Kind.ERROR); Feedback.error()
            } catch (e: Exception) {
                // без повторов: повторяет только сам пользователь
                note(failureText(e), CommandNote.Kind.ERROR)
                Feedback.error()
            } finally {
                pending = null
                requests24h = budget.last24h
            }
        }
    }

    private fun failureText(e: Exception): String = when {
        !state.online && !demo -> "Не удалось — машина не на связи"
        e is StarlineException.Offline -> "Не удалось — нет интернета на телефоне"
        e is StarlineException && e.message != null -> "Не удалось: ${e.message!!.replaceFirstChar { it.lowercase() }}"
        else -> "Команда не дошла до машины. Повторите или проверьте, на связи ли машина"
    }

    // ── События и поездки (по запросу — не в фоновом опросе) ──

    internal var eventsLoadedOnce = false

    /** Журнал на главном: один раз при открытии (и при «потянуть вниз»), не в 45-секундном опросе. */
    fun loadEventsOnce() { if (!eventsLoadedOnce) loadEvents() }

    fun loadEvents(days: Int = 2) {
        if (demo || state.deviceId.isEmpty() || eventsLoading) return
        eventsLoadedOnce = true
        scope.launch {
            eventsLoading = true
            try {
                if (eventLib.isEmpty()) eventLib = io { api.eventLibrary() }
                val raw = io { api.fetchEvents(state.deviceId, now() - days * RequestBudget.DAY) }
                events = raw.mapIndexed { i, (code, date) ->
                    val title = CarEvent.humanize(eventLib[code] ?: "Событие $code")
                    CarEvent("$code-$date-$i", date, title, CarEvent.kind(code, title))
                }
            } catch (e: Exception) {
                errorText = e.message
            } finally {
                eventsLoading = false
                requests24h = budget.last24h
            }
        }
    }

    fun loadTrips() {
        if (demo || state.deviceId.isEmpty() || tripsLoading) return
        scope.launch {
            tripsLoading = true
            val start = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val end = minOf(start + RequestBudget.DAY - 1000, now())
            try { trips = io { api.fetchTrips(state.deviceId, start, end) } }
            catch (e: Exception) { errorText = e.message }
            finally { tripsLoading = false; requests24h = budget.last24h }
        }
    }

    // ── Демо ──

    fun startDemo() {
        demo = true
        signInError = null
        state = demoState().copy(name = displayName)
        devices = listOf(state)
        events = demoEvents()
        trips = demoTrips()
        statusMessage = null; errorText = null
    }

    private fun applyDemo(s: CarState, cmd: CarCommand): CarState = when (cmd) {
        CarCommand.ARM -> s.copy(armed = true)
        CarCommand.DISARM -> s.copy(armed = false, alarm = false)
        CarCommand.START_ENGINE -> s.copy(engineRunning = true, engineTemp = (s.engineTemp ?: 20) + 3)
        CarCommand.STOP_ENGINE -> s.copy(engineRunning = false)
        CarCommand.WEBASTO_ON -> s.copy(webasto = true)
        CarCommand.WEBASTO_OFF -> s.copy(webasto = false)
        CarCommand.VALET_ON -> s.copy(valetMode = true)
        CarCommand.VALET_OFF -> s.copy(valetMode = false)
        CarCommand.FIND_CAR -> s
    }.copy(updatedAt = now())

    companion object {
        /** Демо-машина в форме настоящего ответа StarLine (Octavia: без Webasto, без номера, баланс в тенге). */
        fun demoState() = CarState(
            deviceId = "demo", name = CarState.DEFAULT_NAME, online = true, updatedAt = System.currentTimeMillis() - 60_000,
            armed = true, remoteStartAvailable = true, webasto = null, handbrake = false,
            cabinTemp = 12, engineTemp = 38, batteryVoltage = 13.27, fuelLitres = 22.0, fuelPercent = null, mileageKm = 377_108,
            gsmLevel = 24, gpsSatellites = 8, simBalance = "7 ₸",
            location = CarLocation(49.888034, 82.616493, 0.0, System.currentTimeMillis() - 120_000), plate = null,
            simBalanceValue = 7.0, simBalanceLow = true, paymentUrl = "https://example.com/pay",
            phone = "+70000000000")

        /** Текст, когда машина не на связи: ничего не обещаем про «выполнится позже». */
        const val OFFLINE_TEXT = "Машина не на связи. Команда может не выполниться — повторите, когда машина появится на связи."

        fun demoEvents(): List<CarEvent> {
            val t = System.currentTimeMillis()
            return listOf(
                CarEvent("1", t - 2 * 60_000, "Постановка на охрану", CarEvent.Kind.SECURITY),
                CarEvent("2", t - 25 * 60_000, "Двигатель заглушен", CarEvent.Kind.ENGINE),
                CarEvent("3", t - 47 * 60_000, "Дистанционный запуск двигателя", CarEvent.Kind.ENGINE),
                CarEvent("4", t - 3 * 3600_000, "Снятие с охраны", CarEvent.Kind.SECURITY),
                CarEvent("5", t - 26 * 3600_000, "Тревога: открыта дверь", CarEvent.Kind.ALARM),
                CarEvent("6", t - 27 * 3600_000, "Низкий заряд аккумулятора", CarEvent.Kind.BATTERY),
            )
        }

        fun demoTrips(): TripsSummary {
            val t = System.currentTimeMillis()
            fun line(vararg p: Pair<Double, Double>) = p.map { CarLocation(it.first, it.second) }
            return TripsSummary(14_800.0, 2_100, listOf(
                TripsSummary.Trip(0, t - 90 * 60_000, t - 70 * 60_000, 9_300.0,
                    line(49.8700 to 82.6450, 49.8760 to 82.6350, 49.8820 to 82.6250, 49.888034 to 82.616493)),
                TripsSummary.Trip(1, t - 5 * 3600_000, t - 4 * 3600_000 - 40 * 60_000, 5_500.0,
                    line(49.888034 to 82.616493, 49.8950 to 82.6050, 49.9020 to 82.5950)),
            ))
        }
    }
}
