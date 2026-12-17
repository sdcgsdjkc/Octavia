package com.vladislav.carcontrol.logic

import androidx.compose.ui.graphics.Color
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.CarCommand
import com.vladislav.carcontrol.data.StarlineApi
import com.vladislav.carcontrol.ui.home.CarAction
import com.vladislav.carcontrol.ui.theme.DesignStyle
import com.vladislav.carcontrol.ui.theme.buildTokens
import com.vladislav.carcontrol.ui.theme.contrast
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ThemeContrastTest {
    /** Обычный текст ≥ 4.5:1 на фоне и на карточках — во всех темах, светлой и тёмной, и со своими акцентами. */
    @Test fun textContrastAtLeast4_5() {
        val accents = listOf(null, Color(0xFFFFB450), Color(0xFFFDE047), Color(0xFF38BDF8), Color(0xFFEBEBF0), Color(0xFF5CD18F))
        for (p in DesignStyle.entries) for (light in listOf(false, true)) for (acc in accents + p.accents) {
            val t = buildTokens(p, acc, light)
            val surfaces = listOf("фон" to t.background, "карточка" to t.card, "карточка+" to t.cardRaised)
            val texts = listOf("основной" to t.textPrimary, "вторичный" to t.textSecondary, "третичный" to t.textTertiary,
                "акцент" to t.accentText, "тревога" to t.danger, "инфо" to t.info, "предупр." to t.warning)
            for ((sn, sc) in surfaces) for ((tn, tc) in texts) {
                val c = contrast(tc, sc)
                assertTrue("$p ${if (light) "светлая" else "тёмная"} акцент=$acc: $tn на $sn = $c", c >= 4.5f)
            }
            assertTrue("$p текст на акцентной кнопке", contrast(t.onAccent, t.accent) >= 4.5f)
            assertTrue("$p текст на красном", contrast(t.onDanger, t.danger) >= 4.5f)
        }
    }
}

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [33])
class ActionsCatalogTest {
    @Test fun octaviaShape() {
        // как у настоящей машины: functions с controls/rstart, без webasto, номер SIM в балансе
        val d = JSONObject("""{"device_id":"1","state":{"arm":1,"webasto":0,"valet":0,"shock_bpass":0},
            "functions":["controls","rstart_cfg","shock_cfg","state"],
            "balance":[{"key":"active","value":7,"currency":"₸","number":"+70000000001"}]}""")
        val s = StarlineApi.parseDevice(d)
        val shown = CarAction.entries.filter { it.supported(s) }.toSet()
        assertFalse(CarAction.HEATER in shown)
        assertTrue(CarAction.CALL in shown); assertEquals("+70000000001", s.phone)
        assertTrue(CarAction.ENGINE in shown); assertTrue(CarAction.FIND in shown); assertTrue(CarAction.VALET in shown)
    }

    @Test fun unverifiedCommandsAreGone() {
        // датчики удара/наклона и доп. канал убраны: в каталоге и командах их нет
        val names = CarAction.entries.map { it.name } + CarCommand.entries.map { it.name }
        listOf("SHOCK", "TILT", "OUT").forEach { n -> assertTrue(n, names.none { it.startsWith(n) }) }
        assertEquals(setOf("arm", "ign", "poke", "webasto", "valet"), CarCommand.entries.map { it.type }.toSet())
    }

    @Test fun savedLayoutDropsUnknownIds() {
        val prefs = org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("t", 0)
        prefs.edit().putString("actions.onScreen", "SECURITY,SHOCK,FIND,TILT,OUT,CALL,GARBAGE").commit()
        com.vladislav.carcontrol.ui.home.HomeLayout.init(prefs)
        assertEquals(listOf(CarAction.SECURITY, CarAction.FIND, CarAction.CALL), com.vladislav.carcontrol.ui.home.HomeLayout.onScreen)
    }

    @Test fun dangerousCommandsNeedAuth() {
        listOf(CarCommand.DISARM, CarCommand.START_ENGINE, CarCommand.VALET_ON).forEach { assertTrue(it.name, it.needsAuth) }
        listOf(CarCommand.ARM, CarCommand.FIND_CAR, CarCommand.WEBASTO_ON).forEach { assertFalse(it.name, it.needsAuth) }
    }

    @Test fun demoRoundTripKeepsCapabilities() {
        val s = CarStore.demoState()
        assertEquals(s, com.vladislav.carcontrol.data.CarState.fromJson(JSONObject(s.toJson().toString())))
    }
}
