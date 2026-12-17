package com.vladislav.carcontrol.logic

import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.CarState
import com.vladislav.carcontrol.notify.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.*
import org.junit.Test

/** Разбор настоящих текстов StarLine 2 (присланы пользователем). */
class StarlineTextTest {
    private fun p(t: String) = StarlineText.parse("StarLine 2", t)

    @Test fun realTexts() {
        data class Case(val text: String, val kind: NotifKind, val source: String?, val body: String)
        val cases = listOf(
            Case("Сигнализация StarLine: Двигатель запущен", NotifKind.ENGINE_STARTED, null, "Двигатель запущен"),
            Case("Сигнализация StarLine: Двигатель запущен (Запрос с сервера)", NotifKind.ENGINE_STARTED, "по запросу", "Двигатель запущен · по запросу"),
            Case("Сигнализация StarLine: Двигатель запущен (Сработал будильник)", NotifKind.ENGINE_STARTED, "по будильнику", "Двигатель запущен · по будильнику"),
            Case("Сигнализация StarLine: Двигатель: начал заводиться (Запрос с сервера)", NotifKind.ENGINE_STARTING, "по запросу", "Двигатель заводится · по запросу"),
            Case("Сигнализация StarLine: Двигатель: начал заводиться (Сработал будильник)", NotifKind.ENGINE_STARTING, "по будильнику", "Двигатель заводится · по будильнику"),
            Case("Сигнализация StarLine: Двигатель: до остановки 1 минута (Запрос с сервера)", NotifKind.ENGINE_STOP_SOON, "по запросу", "Двигатель заглушится через 1 мин · по запросу"),
            Case("Сигнализация StarLine: Двигатель: до остановки 1 минута (Сработал будильник)", NotifKind.ENGINE_STOP_SOON, "по будильнику", "Двигатель заглушится через 1 мин · по будильнику"),
            Case("Сигнализация StarLine: Зажигание включено", NotifKind.IGNITION_ON, null, "Зажигание включено"),
            Case("Сигнализация StarLine: Охрана отключена (BLE-метка)", NotifKind.DISARMED, "меткой", "Снята с охраны · меткой"),
            Case("Сигнализация StarLine: Баланс SIM-карты ниже порога", NotifKind.LOW_BALANCE, null, "Баланс сигнализации ниже порога"),
        )
        for (c in cases) {
            val r = p(c.text)
            assertEquals(c.text, c.kind, r.kind)
            assertEquals(c.text, c.source, r.source)
            assertEquals(c.text, c.body, r.body)
        }
    }

    @Test fun minutesExtracted() {
        assertEquals(5, p("Сигнализация StarLine: Двигатель: до остановки 5 минут (Запрос с сервера)").minutes)
        assertEquals(2, p("Сигнализация StarLine: Двигатель: до остановки 2 минуты").minutes)
    }

    @Test fun expectedButUnseenTexts() {
        assertEquals(NotifKind.ARMED, p("Сигнализация StarLine: Охрана включена (Брелок)").kind)
        assertEquals(NotifKind.ARMED, p("Сигнализация StarLine: Постановка на охрану").kind)
        assertEquals(NotifKind.DISARMED, p("Сигнализация StarLine: Снятие с охраны").kind)
        assertEquals(NotifKind.ALARM, p("Сигнализация StarLine: Тревога! Сработал датчик удара").kind)
        assertEquals(NotifKind.ALARM, p("Сигнализация StarLine: Нарушение зоны: дверь").kind)
        assertEquals(NotifKind.ENGINE_STOPPED, p("Сигнализация StarLine: Двигатель остановлен").kind)
        assertEquals(NotifKind.IGNITION_OFF, p("Сигнализация StarLine: Зажигание выключено").kind)
        assertEquals(NotifKind.TRUNK, p("Сигнализация StarLine: Багажник открыт").kind)
        assertEquals(NotifKind.HOOD, p("Сигнализация StarLine: Открыт капот").kind)
        assertEquals(NotifKind.LOW_BATTERY, p("Сигнализация StarLine: Низкое напряжение АКБ").kind)
        assertEquals(NotifKind.OFFLINE, p("Сигнализация StarLine: Потеря связи с устройством").kind)
        val other = p("Сигнализация StarLine: Что-то новое (Запрос с сервера)")
        assertEquals(NotifKind.OTHER, other.kind)
        assertEquals("Что-то новое · по запросу", other.body)
    }

    @Test fun textWithoutDevicePrefixAndTitleOnly() {
        assertEquals(NotifKind.ENGINE_STOP_SOON, StarlineText.parse(null, "Двигатель: до остановки 3 минуты").kind)
        assertEquals("Двигатель: до остановки 3 минуты", StarlineText.parse(null, "Двигатель: до остановки 3 минуты").event)
        assertEquals(NotifKind.ENGINE_STARTED, StarlineText.parse("Сигнализация StarLine: Двигатель запущен", null).kind)
    }
}

class EventClassifierTest {
    private val base = CarStore.demoState()

    @Test fun diffs() {
        assertEquals(listOf(NotifKind.ALARM), EventClassifier.classify(base, base.copy(alarm = true)))
        assertEquals(listOf(NotifKind.DISARMED), EventClassifier.classify(base, base.copy(armed = false)))
        assertEquals(listOf(NotifKind.ARMED), EventClassifier.classify(base.copy(armed = false), base))
        assertEquals(listOf(NotifKind.ENGINE_STARTED), EventClassifier.classify(base, base.copy(engineRunning = true)))
        assertEquals(listOf(NotifKind.ENGINE_STOPPED), EventClassifier.classify(base.copy(engineRunning = true), base))
        assertEquals(listOf(NotifKind.TRUNK, NotifKind.HOOD), EventClassifier.classify(base, base.copy(trunkOpen = true, hoodOpen = true)))
        assertEquals(listOf(NotifKind.LOW_BATTERY), EventClassifier.classify(base, base.copy(batteryVoltage = 11.5)))
        assertEquals(emptyList<NotifKind>(), EventClassifier.classify(base.copy(batteryVoltage = 11.5), base.copy(batteryVoltage = 11.4)))
        assertEquals(listOf(NotifKind.OFFLINE), EventClassifier.classify(base, base.copy(online = false)))
        assertEquals(emptyList<NotifKind>(), EventClassifier.classify(base, base))
    }
}

/** Симуляция пришедших уведомлений StarLine — без устройства и без сети. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotificationProcessorTest {
    private val scope = TestScope(StandardTestDispatcher())
    private var state = CarStore.demoState()
    private var serverState = state
    private val posted = mutableListOf<Pair<NotifKind, String>>()
    private val cancelled = mutableListOf<String>()
    private var enabled = NotifKind.entries.associateWith { it.defaultOn }
    private var hide = true
    private var canPost = true

    private val proc = NotificationProcessor(
        scope = scope, clock = { scope.testScheduler.currentTime },
        settings = { NotificationProcessor.NotifSettingsView({ enabled[it] == true }, hide) },
        carName = { "Octavia" }, currentState = { state },
        refresh = { state = serverState; state },
        post = { k, t, b -> assertEquals("Octavia", t); if (canPost) { posted += k to b; true } else false },
        cancelSource = { cancelled += it },
    )

    private fun n(key: String, text: String) = StarlineNotif(key, "ru.starlinex.app", "StarLine 2", text, 0)

    @Test fun knownTextPostsInstantlyAndHidesOriginal() {
        proc.onPosted(n("k1", "Сигнализация StarLine: Двигатель запущен (Сработал будильник)"))
        assertEquals(listOf(NotifKind.ENGINE_STARTED to "Двигатель запущен · по будильнику"), posted)
        assertEquals(listOf("k1"), cancelled)
        scope.runCurrent()
        assertEquals("и одно обновление данных", 1, proc.refreshes)
    }

    @Test fun burstGivesOneRefreshPer15s() {
        proc.onPosted(n("a", "Сигнализация StarLine: Двигатель: начал заводиться (Запрос с сервера)"))
        scope.runCurrent()
        assertEquals(1, proc.refreshes)
        // пачка за следующие секунды — одно обновление через 15 с после прошлого
        proc.onPosted(n("b", "Сигнализация StarLine: Двигатель запущен (Запрос с сервера)"))
        scope.advanceTimeBy(1000)
        proc.onPosted(n("c", "Сигнализация StarLine: Зажигание включено"))
        scope.advanceTimeBy(5000); scope.runCurrent()
        assertEquals(1, proc.refreshes)
        scope.advanceTimeBy(10_000); scope.runCurrent()
        assertEquals(2, proc.refreshes)
        scope.advanceTimeBy(60_000); scope.runCurrent()
        assertEquals("больше запросов нет", 2, proc.refreshes)
        // «начал заводиться» и «зажигание» по умолчанию выключены — не показаны и оригиналы не скрыты
        assertEquals(listOf(NotifKind.ENGINE_STARTED), posted.map { it.first })
        assertEquals(listOf("b"), cancelled)
    }

    @Test fun unknownTextFallsBackToStateDiff() {
        serverState = state.copy(alarm = true, doorsOpen = true)
        proc.onPosted(n("x", "Сигнализация StarLine: Непонятное событие"))
        assertTrue("до обновления не показываем", posted.isEmpty())
        scope.runCurrent()
        assertEquals(listOf(NotifKind.ALARM, NotifKind.DOORS), posted.map { it.first })
        assertEquals(listOf("x", "x"), cancelled)
    }

    @Test fun unknownTextNoDiffShowsOriginalAsOther() {
        proc.onPosted(n("y", "Сигнализация StarLine: Плановое ТО через 500 км (Запрос с сервера)"))
        scope.runCurrent()
        assertEquals(listOf(NotifKind.OTHER to "Плановое ТО через 500 км · по запросу"), posted)
    }

    @Test fun textWinsOverContradictingDiff() {
        serverState = state.copy(armed = true)      // сервер ещё не обновился
        proc.onPosted(n("z", "Сигнализация StarLine: Охрана отключена (BLE-метка)"))
        scope.runCurrent()
        assertEquals(listOf(NotifKind.DISARMED to "Снята с охраны · меткой"), posted)
    }

    @Test fun noHideWhenNotPostedOrSettingOff() {
        canPost = false
        proc.onPosted(n("p", "Сигнализация StarLine: Двигатель запущен"))
        assertTrue(cancelled.isEmpty())
        canPost = true; hide = false
        proc.onPosted(n("q", "Сигнализация StarLine: Двигатель запущен"))
        assertEquals(1, posted.size)
        assertTrue(cancelled.isEmpty())
    }
}
