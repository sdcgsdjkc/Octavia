package com.vladislav.carcontrol.render

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.vladislav.carcontrol.Services
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.CarState
import com.vladislav.carcontrol.data.WidgetSnapshot
import com.vladislav.carcontrol.ui.theme.ThemeMode
import com.vladislav.carcontrol.ui.theme.ThemeStore
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Рендер виджета (WidgetPainter) — без Compose, сразу в PNG. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w393dp-h852dp-port-xhdpi")
class WidgetRender {
    @Before fun setUp() { Services.init(ApplicationProvider.getApplicationContext()) }
    private fun <T> light(block: () -> T): T { ThemeStore.chooseMode(ThemeMode.LIGHT); try { return block() } finally { ThemeStore.chooseMode(ThemeMode.DARK) } }

    /** Виджет рисуется WidgetPainter — им и рендерим, на «обоях» с отступом, при плотности 2.75 как у телефона. */
    private fun widget(name: String, w: Int, h: Int, s: WidgetSnapshot, light: Boolean = ThemeStore.mode == ThemeMode.LIGHT) {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val d = 2.75f
        val kind = if (w >= 220) com.vladislav.carcontrol.widget.WidgetPainter.Kind.MEDIUM else com.vladislav.carcontrol.widget.WidgetPainter.Kind.SMALL
        val colors = if (light) com.vladislav.carcontrol.widget.WidgetColors.light() else com.vladislav.carcontrol.widget.WidgetColors.dark()
        val bmp = com.vladislav.carcontrol.widget.WidgetPainter.render(ctx, s, colors, w.toFloat(), h.toFloat(), d, kind,
            now = s.updatedAt + 2 * 60_000)
        val pad = (20 * d).toInt()
        val out = Bitmap.createBitmap(bmp.width + 2 * pad, bmp.height + 2 * pad, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        // «обои»: тёмные или светлые
        c.drawColor(if (light) 0xFFB9C3D6.toInt() else 0xFF2B2A36.toInt())
        c.drawBitmap(bmp, pad.toFloat(), pad.toFloat(), null)
        File(out_dir).mkdirs()
        File("$out_dir/$name.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private val out_dir = "build/render"

    private val snap = WidgetSnapshot.from(CarStore.demoState().copy(name = CarState.DEFAULT_NAME))

    @Test fun lightWidgetMedium() = light { widget("light_widget_medium", 340, 160, snap) }
    @Test fun lightWidgetSmall() = light { widget("light_widget_small", 160, 160, snap.copy(armed = false, doorsOpen = true)) }
    @Test fun lowWidget() = widget("low_widget_medium", 340, 160, snap.copy(batteryVoltage = 11.8, engineRunning = false))
    @Test fun widgetSmall() = widget("widget_small", 160, 160, snap)
    // Проверка раскладки по настоящим размерам (dp): низкий, две колонки, высокий
    @Test fun sizes() {
        for ((w, h) in listOf(250 to 110, 300 to 180, 300 to 250, 350 to 300)) for (light in listOf(false, true)) {
            widget("wsize_${w}x${h}_${if (light) "light" else "dark"}", w, h, snap, light)
        }
        widget("wsize_300x250_alarm_light", 300, 250, snap.copy(alarm = true, alarmReason = "Сработал датчик удара"), true)
        widget("wsize_350x300_open_dark", 350, 300, snap.copy(armed = false, doorsOpen = true, batteryVoltage = 12.1), false)
    }

    // Pixel-лаунчер на эмуляторе: 4×2 ≈ 255×215 dp («высокий» средний)
    @Test fun wTallLight() = widget("w_tall_light", 255, 215, snap, true)
    @Test fun wTallDark() = widget("w_tall_dark", 255, 215, snap, false)
    @Test fun wTallAlarmLight() = widget("w_tall_alarm_light", 255, 215, snap.copy(alarm = true, alarmReason = "Сработал датчик удара"), true)
    @Test fun wTallOpenDark() = widget("w_tall_open_dark", 255, 215, snap.copy(armed = false, doorsOpen = true), false)
    @Test fun wHoodLight() = widget("w_hood_light", 300, 180, snap.copy(armed = true, hoodOpen = true), true)
    @Test fun wTrunkSmallDark() = widget("w_trunk_small_dark", 170, 170, snap.copy(armed = false, trunkOpen = true), false)
    @Test fun wMediumDark() = widget("w_medium_dark", 350, 170, snap, false)
    @Test fun wMediumLight() = widget("w_medium_light", 350, 170, snap, true)
    @Test fun wSmallDark() = widget("w_small_dark", 170, 170, snap, false)
    @Test fun wSmallLight() = widget("w_small_light", 170, 170, snap, true)
    @Test fun wMediumAlarmDark() = widget("w_medium_alarm_dark", 350, 170, snap.copy(alarm = true, alarmReason = "Сработал датчик удара"), false)
    @Test fun wMediumAlarmLight() = widget("w_medium_alarm_light", 350, 170, snap.copy(alarm = true, alarmReason = "Сработал датчик удара"), true)
    @Test fun wMediumOpenLight() = widget("w_medium_open_light", 350, 170, snap.copy(armed = false, doorsOpen = true), true)
    @Test fun wMediumOpenArmedDark() = widget("w_medium_open_armed_dark", 350, 170, snap.copy(armed = true, doorsOpen = true), false)
    @Test fun wSmallAlarmLight() = widget("w_small_alarm_light", 170, 170, snap.copy(alarm = true, alarmReason = "Сработал датчик удара"), true)
    @Test fun wSmallEngineDark() = widget("w_small_engine_dark", 170, 170, snap.copy(engineRunning = true, engineTemp = 71), false)
    @Test fun wMediumLowDark() = widget("w_medium_low_dark", 350, 170, snap.copy(batteryVoltage = 11.8), false)
    @Test fun widgetSmallOpen() = widget("widget_small_open", 160, 160, snap.copy(armed = false, doorsOpen = true, cabinTemp = 9))
    @Test fun widgetMedium() = widget("widget_medium", 340, 160, snap)
    @Test fun widgetMediumAlarm() = widget("widget_medium_alarm", 340, 160, snap.copy(alarm = true, alarmReason = "Сработал датчик удара"))
    @Test fun widgetSmallDisarmedOpen() = widget("widget_small_disarmed_open", 160, 160, snap.copy(armed = false, doorsOpen = true))
    @Test fun widgetSmallArmedOpen() = widget("widget_small_armed_open", 160, 160, snap.copy(armed = true, doorsOpen = true))
}
