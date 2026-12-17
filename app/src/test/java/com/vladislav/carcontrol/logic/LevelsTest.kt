package com.vladislav.carcontrol.logic

import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.Level
import com.vladislav.carcontrol.data.Levels
import com.vladislav.carcontrol.data.StarlineApi
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class LevelsTest {
    private val base = CarStore.demoState().copy(simBalanceLow = false, simBalanceValue = 1000.0)

    @Test fun fuel() {
        assertEquals(Level.LOW, Levels.fuel(base.copy(fuelLitres = 5.0, fuelPercent = null), 8))
        assertEquals(Level.OK, Levels.fuel(base.copy(fuelLitres = 8.0, fuelPercent = null), 8))
        assertEquals(Level.LOW, Levels.fuel(base.copy(fuelLitres = 30.0, fuelPercent = 10), 8))
        assertEquals(Level.OK, Levels.fuel(base.copy(fuelLitres = null, fuelPercent = 15), 8))
        assertEquals(Level.OK, Levels.fuel(base.copy(fuelLitres = null, fuelPercent = null), 8))
    }

    @Test fun balance() {
        assertEquals("7 ₸ — красный", Level.LOW, Levels.balance(base.copy(simBalanceValue = 7.0), 300))
        assertEquals(Level.OK, Levels.balance(base.copy(simBalanceValue = 300.0), 300))
        assertEquals("StarLine пометил малым", Level.LOW, Levels.balance(base.copy(simBalanceValue = 900.0, simBalanceLow = true), 300))
    }

    @Test fun battery() {
        assertEquals(Level.LOW, Levels.battery(11.8, false))
        assertEquals(Level.WARN, Levels.battery(12.0, false))
        assertEquals(Level.WARN, Levels.battery(12.29, false))
        assertEquals(Level.OK, Levels.battery(12.3, false))
        assertEquals("заведён: < 13 В — янтарь, не красный", Level.WARN, Levels.battery(11.5, true))
        assertEquals(Level.OK, Levels.battery(13.9, true))
        assertEquals(Level.OK, Levels.battery(null, false))
    }

    @Test fun balanceParsed() {
        val s = StarlineApi.parseDevice(JSONObject("""{"device_id":"1","balance":[{"key":"active","value":7,"currency":"₸",
            "extra_low_balance":true,"url_payment":"https://pay.example/kz","state":1}]}"""))
        assertEquals(7.0, s.simBalanceValue!!, 0.01)
        assertEquals(true, s.simBalanceLow)
        assertEquals("https://pay.example/kz", s.paymentUrl)
        assertEquals("7 ₸", s.simBalance)
        assertEquals(Level.LOW, Levels.balance(s, 300))
    }
}

class PollTextTest {
    @Test fun texts() {
        assertEquals("Обновление: каждые 10 с", com.vladislav.carcontrol.ui.settings.pollText(10_000))
        assertEquals("Обновление: каждые 1 мин", com.vladislav.carcontrol.ui.settings.pollText(60_000))
        assertEquals("Обновление: каждые 5 мин", com.vladislav.carcontrol.ui.settings.pollText(300_000))
        assertEquals("Обновление: только вручную — потяните экран вниз", com.vladislav.carcontrol.ui.settings.pollText(null))
    }
}
