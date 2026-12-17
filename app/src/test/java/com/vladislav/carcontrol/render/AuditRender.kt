package com.vladislav.carcontrol.render

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.printToString
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.vladislav.carcontrol.Services
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.CarCommand
import com.vladislav.carcontrol.ui.home.HomeScreen
import com.vladislav.carcontrol.ui.settings.SettingsScreen
import com.vladislav.carcontrol.ui.theme.AppTheme
import com.vladislav.carcontrol.ui.theme.DesignStyle
import com.vladislav.carcontrol.ui.theme.ThemeMode
import com.vladislav.carcontrol.ui.theme.ThemeStore
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Аудит: крупный шрифт (1.3 / 1.5), дамп семантики для TalkBack, координаты кнопок команд. Без сети, без команд. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w393dp-h852dp-port-xhdpi")
class AuditRender {
    @get:Rule val rule = createComposeRule()
    private val out = "build/render/audit"
    private lateinit var store: CarStore

    @Before fun setUp() {
        Services.init(ApplicationProvider.getApplicationContext())
        store = Services.store
        File("$out/after").mkdirs()
        ThemeStore.chooseMode(ThemeMode.DARK)
        store.state = CarStore.demoState().copy(deviceId = "864", updatedAt = System.currentTimeMillis() - 120_000)
        store.events = CarStore.demoEvents()
        store.trips = CarStore.demoTrips()
        store.eventsLoadedOnce = true
    }

    // одна setContent на тест: дальше меняем содержимое и масштаб шрифта через состояние
    private var current by androidx.compose.runtime.mutableStateOf<(@Composable () -> Unit)?>(null)
    private var curScale by androidx.compose.runtime.mutableFloatStateOf(1f)
    private var gen by androidx.compose.runtime.mutableIntStateOf(0)
    private var started = false

    private fun shot(name: String, scale: Float, content: @Composable () -> Unit) {
        current = content; curScale = scale; gen++
        if (!started) {
            started = true
            rule.setContent {
                val d = LocalDensity.current
                androidx.compose.runtime.key(gen) {
                    CompositionLocalProvider(LocalDensity provides Density(d.density, curScale)) {
                        AppTheme { Box(Modifier.fillMaxSize()) { current?.invoke() } }
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("$out/$name.png")
        File("$out/$name.semantics.txt").writeText(rule.onRoot(useUnmergedTree = false).printToString(Int.MAX_VALUE))
        // координаты текстов (dp) — для поиска пересечений кнопок
        val dens = 2f
        val sb = StringBuilder()
        fun walk(n: SemanticsNode) {
            val t = n.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }
            val cd = n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
            if (t != null || cd != null) {
                val b = n.boundsInRoot
                sb.append("${t ?: ""} | cd=${cd ?: ""} | x=${(b.left / dens).toInt()}..${(b.right / dens).toInt()} y=${(b.top / dens).toInt()}..${(b.bottom / dens).toInt()} (h=${(b.height / dens).toInt()})\n")
            }
            n.children.forEach { walk(it) }
        }
        walk(rule.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        File("$out/$name.bounds.txt").writeText(sb.toString())
    }

    private fun home(name: String, d: DesignStyle, scale: Float, confirm: CarCommand? = null) {
        ThemeStore.chooseDesign(d)
        shot(name, scale) { HomeScreen(store, null, {}, {}, initialConfirm = confirm) }
    }

    // ── После правок: все дизайны × шрифт 1.0/1.3/1.5 × тёмная/светлая (где есть) ──
    private val scales = listOf(1.0f, 1.3f, 1.5f)

    private fun forDesigns(block: (DesignStyle, Boolean) -> Unit) {
        for (d in DesignStyle.entries) for (light in listOf(false, true)) {
            if (light && !d.supportsLight) continue
            if (!light && !d.supportsDark) continue
            block(d, light)
        }
    }

    private fun theme(light: Boolean) = ThemeStore.chooseMode(if (light) ThemeMode.LIGHT else ThemeMode.DARK)

    @Config(qualifiers = "w393dp-h1400dp-port-xhdpi")
    @Test fun afterHome() = forDesigns { d, light -> theme(light); for (sc in scales) {
        ThemeStore.chooseDesign(d)
        shot("after/home_${d.name.lowercase()}_${if (light) "light" else "dark"}_$sc", sc) { HomeScreen(store, null, {}, {}, showMap = false) }
    } }

    @Config(qualifiers = "w393dp-h873dp-port-xhdpi")
    @Test fun afterConfirm() = forDesigns { d, light -> theme(light); for (sc in scales) {
        ThemeStore.chooseDesign(d)
        store.state = store.state.copy(online = d != DesignStyle.SPORT)   // в «Спорт» — заодно предупреждение «не на связи»
        shot("after/confirm_${d.name.lowercase()}_${if (light) "light" else "dark"}_$sc", sc) {
            HomeScreen(store, null, {}, {}, initialConfirm = CarCommand.DISARM, showMap = false, listenerOn = true) }
        store.state = store.state.copy(online = true)
    } }

    /** Настоящее нажатие на низ кнопки «Снять с охраны» при шрифте 1.5 — окно встаёт так, чтобы «да» не было под пальцем. */
    @Config(qualifiers = "w393dp-h873dp-port-xhdpi")
    @Test fun afterTapConfirm() {
        ThemeStore.chooseDesign(DesignStyle.GRAPHITE)
        shot("after/tap_before_1.5", 1.5f) { HomeScreen(store, null, {}, {}, showMap = false, listenerOn = true) }
        val node = rule.onNode(androidx.compose.ui.test.hasText("Снять с охраны", substring = true))
        node.performTouchInput { click(androidx.compose.ui.geometry.Offset(centerX, height - 4f)) }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("$out/after/tap_after_1.5.png")
    }

    @Config(qualifiers = "w393dp-h873dp-port-xhdpi")
    @Test fun afterNote() { store.commandNote = com.vladislav.carcontrol.core.CommandNote("Машина снята с охраны", com.vladislav.carcontrol.core.CommandNote.Kind.OK, 1)
        for (sc in scales) shot("after/note_$sc", sc) { HomeScreen(store, null, {}, {}, showMap = false, listenerOn = true) } }

    @Config(qualifiers = "w393dp-h1700dp-port-xhdpi")
    @Test fun afterOnboarding() { com.vladislav.carcontrol.ui.authAvailableOverride = true
        for (light in listOf(false, true)) { theme(light); ThemeStore.chooseDesign(DesignStyle.GRAPHITE)
            for (step in 0..3) for (sc in scales)
                shot("after/onboarding_${step + 1}_${if (light) "light" else "dark"}_$sc", sc) {
                    com.vladislav.carcontrol.ui.OnboardingScreen(store, null, step, listenerOn = false) } } }

    @Config(qualifiers = "w393dp-h2200dp-port-xhdpi")
    @Test fun afterNotifSettings() { for (light in listOf(false, true)) { theme(light); for (sc in scales)
        shot("after/notif_${if (light) "light" else "dark"}_$sc", sc) {
            com.vladislav.carcontrol.ui.settings.NotificationSettings(store, {}, {}, listenerOn = false, starlinePkg = "ru.starlinex.app") } } }

    @Config(qualifiers = "w393dp-h1600dp-port-xhdpi")
    @Test fun afterAppearance() { for (sc in scales) shot("after/appearance_$sc", sc) {
        com.vladislav.carcontrol.ui.settings.AppearanceSettings(store, null, {}, {}) } }

    @Config(qualifiers = "w393dp-h1100dp-port-xhdpi")
    @Test fun afterEditor() { for (sc in scales) shot("after/editor_$sc", sc) { com.vladislav.carcontrol.ui.home.ActionsEditorScreen(store) {} } }

    @Test fun afterEvents() { for (sc in scales) shot("after/events_$sc", sc) { com.vladislav.carcontrol.ui.details.EventsScreen(store) {} } }

    @Test fun afterLow() { ThemeStore.chooseDesign(DesignStyle.GRAPHITE)
        store.state = store.state.copy(fuelLitres = 5.0, fuelPercent = null, simBalance = "7 ₸", simBalanceValue = 7.0, simBalanceLow = true, batteryVoltage = 11.8)
        for (sc in scales) shot("after/low_$sc", sc) { HomeScreen(store, null, {}, {}, showMap = false, listenerOn = false) } }

    @Test fun afterLoginSms() { store.signInError = com.vladislav.carcontrol.data.StarlineException.SmsRequired().message
        shot("after/login_sms_1.0", 1f) { com.vladislav.carcontrol.ui.login.LoginScreen(store) }; store.signInError = null }

    @Config(qualifiers = "w393dp-h1000dp-port-xhdpi")
    @Test fun afterMiniMap() { ThemeStore.chooseDesign(DesignStyle.LCD)
        shot("after/minimap_lcd_1.0", 1f) { androidx.compose.foundation.layout.Column(Modifier.androidxVerticalScroll()) {
            com.vladislav.carcontrol.ui.map.MiniMapCard(store, {}) } } }

    /** Виджет: средний и маленький, тёмный и светлый, шрифт 1.0 / 1.3, сегодня и вчера. */
    @Test fun afterWidget() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val now = System.currentTimeMillis()
        val base = com.vladislav.carcontrol.data.WidgetSnapshot.from(CarStore.demoState().copy(name = "Skoda Octavia", updatedAt = now - 120_000))
        val old = com.vladislav.carcontrol.data.WidgetSnapshot.from(CarStore.demoState().copy(name = "Skoda Octavia", updatedAt = now - 26 * 3600_000L))
        for ((tag, snap) in listOf("today" to base, "yesterday" to old)) for (light in listOf(false, true)) for (sc in listOf(1.0f, 1.3f)) {
            val colors = if (light) com.vladislav.carcontrol.widget.WidgetColors.light() else com.vladislav.carcontrol.widget.WidgetColors.dark()
            for ((k, wh) in listOf(com.vladislav.carcontrol.widget.WidgetPainter.Kind.MEDIUM to (350f to 170f),
                    com.vladislav.carcontrol.widget.WidgetPainter.Kind.MEDIUM to (320f to 120f),
                    com.vladislav.carcontrol.widget.WidgetPainter.Kind.SMALL to (170f to 170f))) {
                val bmp = com.vladislav.carcontrol.widget.WidgetPainter.render(ctx, snap, colors, wh.first, wh.second, 3f, k, now = now, fontScale = sc)
                File("$out/after").mkdirs()
                java.io.FileOutputStream("$out/after/widget_${k.name.lowercase()}_${wh.second.toInt()}_${tag}_${if (light) "light" else "dark"}_$sc.png").use {
                    bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}

@Composable private fun Modifier.androidxVerticalScroll() = this
