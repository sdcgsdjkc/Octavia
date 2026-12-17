package com.vladislav.carcontrol.logic

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.test.core.app.ApplicationProvider
import com.vladislav.carcontrol.Services
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.CarCommand
import com.vladislav.carcontrol.ui.home.CANCEL_TAG
import com.vladislav.carcontrol.ui.home.CONFIRM_GUARD_MS
import com.vladislav.carcontrol.ui.home.CONFIRM_TAG
import com.vladislav.carcontrol.ui.home.CarAction
import com.vladislav.carcontrol.ui.home.ConfirmSheet
import com.vladislav.carcontrol.ui.home.HomeLayout
import com.vladislav.carcontrol.ui.home.HomeScreen
import com.vladislav.carcontrol.ui.theme.AppTheme
import com.vladislav.carcontrol.ui.theme.DesignStyle
import com.vladislav.carcontrol.ui.theme.ThemeStore
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Защита от неверной команды: пауза перед «да», порядок кнопок, «да» не под пальцем, предупреждение «не на связи». */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w393dp-h873dp-port-xhdpi")
class CommandSafetyTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var store: CarStore

    @Before fun setUp() {
        Services.init(ApplicationProvider.getApplicationContext())
        store = Services.store
        store.state = CarStore.demoState().copy(deviceId = "864", updatedAt = System.currentTimeMillis())
        store.eventsLoadedOnce = true
        HomeLayout.reset()
    }

    @Test fun confirmIgnoresTapsDuringGuard() {
        val sent = mutableListOf<CarCommand>()
        rule.mainClock.autoAdvance = false
        rule.setContent { AppTheme { ConfirmSheet(CarCommand.DISARM, true, {}) { sent += it } } }
        rule.mainClock.advanceTimeBy(100)
        rule.onNodeWithTag(CONFIRM_TAG).performClick()
        rule.mainClock.advanceTimeBy(CONFIRM_GUARD_MS - 200)
        rule.onNodeWithTag(CONFIRM_TAG).performClick()
        assertTrue("до ${CONFIRM_GUARD_MS} мс нажатие не принимается", sent.isEmpty())
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag(CONFIRM_TAG).performClick()
        assertEquals(listOf(CarCommand.DISARM), sent)
    }

    @Test fun confirmIsAboveCancelAndNamesTheCar() {
        rule.setContent { AppTheme { ConfirmSheet(CarCommand.START_ENGINE, true, {}, carName = "Skoda Octavia") {} } }
        rule.waitForIdle()
        val yes = rule.onNodeWithTag(CONFIRM_TAG).getBoundsInRoot()
        val no = rule.onNodeWithTag(CANCEL_TAG).getBoundsInRoot()
        assertTrue("«да» выше «нет»", yes.bottom <= no.top)
        rule.onNodeWithText("Запустить двигатель Skoda Octavia?").assertExists()
        rule.onNodeWithText("Не запускать").assertExists()
    }

    @Test fun offlineWarningInsideSheet() {
        rule.setContent { AppTheme { ConfirmSheet(CarCommand.ARM, true, {}, offline = true) {} } }
        rule.waitForIdle()
        rule.onNodeWithText(CarStore.OFFLINE_TEXT).assertExists()
        assertFalse("ничего не обещаем про «выполнится позже»", CarStore.OFFLINE_TEXT.contains("выполнятся"))
    }

    /** На всех масштабах шрифта и во всех дизайнах «да» не оказывается под пальцем, открывшим окно. */
    @Test fun confirmNeverUnderTheFinger() {
        for (scale in listOf(1.0f, 1.3f, 1.5f)) for (d in DesignStyle.entries) {
            ThemeStore.chooseDesign(d)
            val label = rule.run {
                setContentOnce(scale)
                // нижняя часть кнопки охраны — самое опасное место
                val node = onNodeWithText("Снять с охраны", substring = true, ignoreCase = true)
                val b = node.getBoundsInRoot()
                node.performTouchInput { click(Offset(centerX, height - 4f)) }
                waitForIdle(); mainClock.advanceTimeBy(50); waitForIdle()
                val yes = onNodeWithTag(CONFIRM_TAG).getBoundsInRoot()
                val fingerY = b.bottom - 2.dp
                assertFalse("$d ×$scale: «да» (${yes.top}..${yes.bottom}) под пальцем ($fingerY)", fingerY in yes.top..yes.bottom)
                "$d"
            }
            assertNotNull(label)
        }
    }

    private var composed = false
    private var scaleState = androidx.compose.runtime.mutableFloatStateOf(1f)
    private var key = androidx.compose.runtime.mutableIntStateOf(0)
    private fun setContentOnce(scale: Float) {
        scaleState.floatValue = scale; key.intValue++
        if (composed) { rule.waitForIdle(); return }
        composed = true
        rule.setContent {
            val dens = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(dens.density, scaleState.floatValue)) {
                AppTheme {
                    androidx.compose.runtime.key(key.intValue) { HomeScreen(store, null, {}, {}, showMap = false, listenerOn = true) }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test fun valetNotOnScreenByDefaultAndOldLayoutsMigrate() {
        assertFalse(CarAction.VALET in HomeLayout.defaultOnScreen)
        val prefs = org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("valet", 0)
        prefs.edit().clear().putString("actions.onScreen", "SECURITY,ENGINE,FIND,HEATER,VALET,CALL").commit()
        HomeLayout.init(prefs)
        assertFalse("старая раскладка: «Сервис» убран", CarAction.VALET in HomeLayout.onScreen)
        HomeLayout.add(CarAction.VALET)
        HomeLayout.init(prefs)
        assertTrue("добавленный после переезда — остаётся", CarAction.VALET in HomeLayout.onScreen)
        // команда режима СТО — с отпечатком по умолчанию в обе стороны
        assertTrue(com.vladislav.carcontrol.data.AuthKind.VALET.defaultOn)
        assertTrue(CarCommand.VALET_OFF in com.vladislav.carcontrol.data.AuthKind.VALET.commands)
    }

    @Test fun offlineSendFailureSaysSo() {
        store.state = store.state.copy(online = false)
        store.send(CarCommand.ARM) { true }
        repeat(20) { org.robolectric.shadows.ShadowLooper.idleMainLooper(100, java.util.concurrent.TimeUnit.MILLISECONDS); Thread.sleep(20) }
        assertEquals("Не удалось — машина не на связи", store.commandNote?.text)
        assertEquals(null, store.pending)
    }
}
