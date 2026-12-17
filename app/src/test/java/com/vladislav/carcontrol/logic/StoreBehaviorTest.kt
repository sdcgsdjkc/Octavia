package com.vladislav.carcontrol.logic

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.vladislav.carcontrol.Services
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.*
import com.vladislav.carcontrol.widget.WidgetRefresher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class StoreBehaviorTest {
    private lateinit var store: CarStore
    private fun idle(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    @Before fun setUp() {
        Services.init(ApplicationProvider.getApplicationContext())
        store = Services.store
    }

    @Test fun loginScreenOnlyWhenNeeded() {
        // данные из сборки полные → сразу главный экран (автовход); неудачный вход → экран входа
        assertEquals(!Credentials.buildDefaults.isComplete, store.needsLogin)
        store.loginFailed = true
        assertTrue(store.needsLogin)
        // предохранитель: под Robolectric настоящий HTTP не уходит
        assertFalse(UrlConnectionHttp().runCatching { execute(HttpRequest("https://developer.starline.ru")) }.isSuccess)
    }

    @Test fun fobArmFlashesOnceDisarmTwice() {
        store.demo = true
        val a = CarStore.demoState().copy(armed = false)
        store.state = a.copy(armed = true)
        store.reactToChanges(a, a.copy(armed = true))
        idle(30); assertTrue(store.hazardOn)
        idle(450); assertFalse(store.hazardOn)       // вспышка 0,42 с — в такт чирпу chirp1
        idle(400); assertFalse("одна вспышка", store.hazardOn)

        store.reactToChanges(a.copy(armed = true), a)
        var flashes = 0; var prev = false
        repeat(60) { idle(20); if (store.hazardOn && !prev) flashes++; prev = store.hazardOn }
        assertEquals("снятие — 2 вспышки", 2, flashes)
    }

    @Test fun ownCommandIsNotReplayedFromPoll() {
        store.startDemo()
        val before = store.state
        store.send(CarCommand.DISARM) { true }
        idle(1300)
        assertFalse(store.state.armed)
        idle(2000)
        assertFalse(store.hazardOn)
        // через 2 с пришло то же изменение с сервера — 20-секундная защита: не мигаем повторно
        store.reactToChanges(before, before.copy(armed = false))
        idle(10); assertFalse(store.hazardOn)
    }

    @Test fun alarmOnsetShakesOnceAndDemoShockKeepsDoorsClosed() {
        val s = CarStore.demoState()
        store.state = s.copy(alarm = true)
        val k = store.shakeKey
        store.reactToChanges(s, s.copy(alarm = true))
        assertEquals(k + 1, store.shakeKey)
        store.state = s; idle(800)
        store.startDemo()
        store.demoShockAlarm()
        assertTrue(store.state.alarm); assertFalse(store.state.doorsOrTrunkOpen)
        assertEquals(com.vladislav.carcontrol.data.AlarmCause.SHOCK, store.alarmCause)
        idle(8500)
        assertFalse("демо-тревога сама сбрасывается", store.state.alarm)
    }

    @Test fun alarmBlinksUntilCleared() {
        val s = CarStore.demoState()
        store.state = s.copy(alarm = true)
        store.reactToChanges(s, s.copy(alarm = true))
        var toggles = 0; var prev = store.hazardOn
        repeat(20) { idle(180); if (store.hazardOn != prev) toggles++; prev = store.hazardOn }
        assertTrue("мигает, пока тревога", toggles >= 6)
        store.state = s
        idle(800)
        assertFalse(store.hazardOn)
    }

    @Test fun widgetRefreshRules() = runBlocking {
        val calls = mutableListOf<String>()
        val http = Http { r -> calls += r.url
            HttpResponse(200, """{"user_data":{"devices":[{"device_id":"7","alias":"Октавия","status":1,"state":{"arm":1},"common":{"ctemp":4}}]}}""")
        }
        val prefs = Services.prefs
        val snaps = SnapshotStore(prefs)
        val budget = RequestBudget(null)
        val now = System.currentTimeMillis()

        // нет сессии — по паролю не входим, запросов нет
        val noSession = StarlineApi(http, budget, MemorySessionStore(), { Credentials("1", "2", "3", "4") })
        assertFalse(WidgetRefresher.refreshIfStale(noSession, budget, snaps, prefs, now))
        assertEquals(0, calls.size)

        val api = StarlineApi(http, budget, MemorySessionStore(Session("SL", "42", "UT", Long.MAX_VALUE)), { Credentials() })
        assertTrue(WidgetRefresher.refreshIfStale(api, budget, snaps, prefs, now))
        assertEquals(1, calls.size)
        assertEquals(4, snaps.load()!!.cabinTemp)
        // свежие (< 10 мин) — не трогаем
        assertFalse(WidgetRefresher.refreshIfStale(api, budget, snaps, prefs, now + 5 * 60_000))
        // устарели, но в доле осталось ≤ 80 — бережём для приложения
        repeat(RequestBudget.DAILY_LIMIT - 80) { budget.record() }
        assertFalse(WidgetRefresher.refreshIfStale(api, budget, snaps, prefs, now + 11 * 60_000))
        assertEquals(1, calls.size)
    }
}
