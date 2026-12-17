package com.vladislav.carcontrol.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.vladislav.carcontrol.Services
import com.vladislav.carcontrol.core.CaptchaRequest
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.CarCommand
import com.vladislav.carcontrol.data.CarState
import com.vladislav.carcontrol.data.WidgetSnapshot
import com.vladislav.carcontrol.ui.details.EventsScreen
import com.vladislav.carcontrol.ui.home.HomeScreen
import com.vladislav.carcontrol.ui.home.ActionsEditorScreen
import com.vladislav.carcontrol.ui.theme.ThemeMode
import com.vladislav.carcontrol.ui.login.CaptchaOverlay
import com.vladislav.carcontrol.ui.login.LoginScreen
import com.vladislav.carcontrol.ui.map.MapScreen
import com.vladislav.carcontrol.ui.settings.SettingsScreen
import com.vladislav.carcontrol.ui.theme.AppTheme
import com.vladislav.carcontrol.ui.theme.ThemeStore
import com.vladislav.carcontrol.widget.CarWidget
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Рендер экранов в PNG (build/render). Никаких запросов: под Robolectric сеть отключена в UrlConnectionHttp. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w393dp-h852dp-port-xhdpi")
class ScreensRender {
    @get:Rule val rule = createComposeRule()
    private val out = "build/render"
    private lateinit var store: CarStore

    @Before fun setUp() {
        Services.init(ApplicationProvider.getApplicationContext())
        store = Services.store
    }

    /** Состояние как у настоящей машины (не демо), без загрузок. */
    private fun car(mod: (CarState) -> CarState = { it }) {
        store.state = mod(CarStore.demoState().copy(deviceId = "864", updatedAt = System.currentTimeMillis() - 120_000))
        store.events = CarStore.demoEvents()
        store.trips = CarStore.demoTrips()
        store.eventsLoadedOnce = true
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.setContent { AppTheme { Box(Modifier.fillMaxSize()) { content() } } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("$out/$name.png")
    }

    private fun home(name: String, confirm: CarCommand? = null) =
        shot(name) { HomeScreen(store, null, {}, {}, initialConfirm = confirm) }

    @Test fun login() = shot("login") { LoginScreen(store) }

    @Test fun loginError() {
        store.signInError = "Неверный логин или пароль StarLine"
        shot("login_error") { LoginScreen(store) }
    }

    @Test fun loginSms() {
        store.signInError = com.vladislav.carcontrol.data.StarlineException.SmsRequired().message
        shot("login_sms") { LoginScreen(store) }
    }

    @Test fun captcha() {
        val img = Bitmap.createBitmap(240, 80, Bitmap.Config.ARGB_8888).apply {
            val c = Canvas(this); c.drawColor(android.graphics.Color.WHITE)
            val p = android.graphics.Paint().apply { textSize = 48f; color = android.graphics.Color.DKGRAY; isAntiAlias = true }
            c.drawText("7 k 4 2 x", 20f, 58f, p)
        }
        shot("captcha") { Box { LoginScreen(store); CaptchaOverlay(CaptchaRequest("S", "u", img), {}, {}) } }
    }

    @Test fun homeNormal() { car(); home("home_normal") }

    @Config(qualifiers = "w393dp-h1640dp-port-xhdpi")
    @Test fun homeFull() { car(); home("home_full") }

    @Test fun homeDoorsOpen() { car { it.copy(armed = false, doorsOpen = true) }; home("home_doors_open") }

    @Test fun homeHood() { car { it.copy(armed = false, hoodOpen = true, doorsOpen = true) }; home("home_doors_hood") }

    @Test fun homeHazard() { car(); store.hazardOn = true; home("home_hazard") }

    // тревога ≠ открытые двери: удар при закрытых дверях
    @Test fun homeAlarm() { car { it.copy(alarm = true, alarmCause = com.vladislav.carcontrol.data.AlarmCause.SHOCK) }; store.hazardOn = true; store.shakeKey = 1; home("home_alarm_shock") }
    @Test fun homeAlarmDoor() { car { it.copy(alarm = true, doorsOpen = true, alarmCause = com.vladislav.carcontrol.data.AlarmCause.DOOR) }; store.hazardOn = true; home("home_alarm_door") }
    @Test fun homeAlarmUnknown() { car { it.copy(alarm = true) }; home("home_alarm_unknown") }
    @Test fun homeTrunkOnly() { car { it.copy(armed = false, trunkOpen = true) }; home("home_trunk_only") }
    @Test fun homeHoodOnly() { car { it.copy(armed = true, hoodOpen = true) }; home("home_hood_only") }
    @Test fun homeAlarmTrunk() { car { it.copy(alarm = true, trunkOpen = false, alarmCause = com.vladislav.carcontrol.data.AlarmCause.TRUNK) }
        store.hazardOn = true; home("home_alarm_trunk") }
    @Test fun homeAllOpen() { car { it.copy(armed = false, doorsOpen = true, trunkOpen = true, hoodOpen = true) }; home("home_all_open") }
    @Test fun homeDisarmedDoors() { car { it.copy(armed = false, doorsOpen = true) }; home("home_disarmed_doors_neutral") }
    @Test fun homeArmedDoors() { car { it.copy(armed = true, doorsOpen = true) }; home("home_armed_doors_red") }
    @Test fun lightDisarmedDoors() = light { car { it.copy(armed = false, doorsOpen = true) }; home("light_disarmed_doors_neutral") }
    @Config(qualifiers = "w393dp-h1100dp-port-xhdpi")
    @Test fun lcdShock() { ThemeStore.chooseDesign(com.vladislav.carcontrol.ui.theme.DesignStyle.LCD)
        car { it.copy(alarm = true, alarmCause = com.vladislav.carcontrol.data.AlarmCause.SHOCK) }; store.hazardOn = true; home("lcd_alarm_shock") }
    @Config(qualifiers = "w393dp-h1100dp-port-xhdpi")
    @Test fun lcdDisarmedDoors() { ThemeStore.chooseDesign(com.vladislav.carcontrol.ui.theme.DesignStyle.LCD)
        car { it.copy(armed = false, doorsOpen = true) }; home("lcd_disarmed_doors") }

    @Test fun homeEngine() { car { it.copy(engineRunning = true, engineTemp = 64) }; home("home_engine") }

    @Test fun homeWithHeaterAndPlate() { car { it.copy(webasto = true, plate = "123ABC16", fuelPercent = 41) }; home("home_heater_plate") }

    @Test fun homeOffline() {
        car { it.copy(online = false, updatedAt = System.currentTimeMillis() - 5 * 3600_000) }
        store.statusMessage = "Автомобиль вне сети. Команды выполнятся, когда он появится на связи."
        home("home_offline")
    }

    @Test fun homeConfirm() { car(); home("home_confirm_disarm", CarCommand.DISARM) }

    @Config(qualifiers = "w393dp-h1100dp-port-xhdpi")
    @Test fun editor() { car(); shot("editor") { ActionsEditorScreen(store) {} } }

    // ── Светлая тема ──
    private fun light(block: () -> Unit) { ThemeStore.chooseMode(ThemeMode.LIGHT); try { block() } finally { ThemeStore.chooseMode(ThemeMode.DARK) } }

    @Test fun lightHome() = light { car(); home("light_home") }

    @Config(qualifiers = "w393dp-h1640dp-port-xhdpi")
    @Test fun lightHomeFull() = light { car { it.copy(armed = false, doorsOpen = true) }; home("light_home_full_doors") }

    @Test fun lightHazard() = light { car(); store.hazardOn = true; home("light_home_hazard") }

    @Config(qualifiers = "w393dp-h1100dp-port-xhdpi")
    @Test fun lightEditor() = light { car(); shot("light_editor") { ActionsEditorScreen(store) {} } }

    @Config(qualifiers = "w393dp-h1900dp-port-xhdpi")
    @Test fun lightSettings() = light { car(); shot("light_settings") { SettingsScreen(store, null, {}, listenerOn = true) } }

    @Test fun lightConfirm() = light { car(); home("light_confirm_disarm", CarCommand.DISARM) }

    @Test fun lightMap() = light { car(); shot("light_map") { MapScreen(store) {} } }



    // ── Семь дизайнов: обычное состояние и тревога с аварийкой, во всех поддерживаемых темах ──
    private fun design(d: com.vladislav.carcontrol.ui.theme.DesignStyle, light: Boolean, alarm: Boolean) {
        ThemeStore.chooseDesign(d)
        ThemeStore.chooseMode(if (light) ThemeMode.LIGHT else ThemeMode.DARK)
        if (alarm) { car { it.copy(alarm = true, alarmCause = com.vladislav.carcontrol.data.AlarmCause.SHOCK) }; store.hazardOn = true; store.shakeKey = 1 } else car()
        home("design_${d.name.lowercase()}_${if (ThemeStore.isLight) "light" else "dark"}_${if (alarm) "alarm" else "normal"}")
    }
    @Config(qualifiers = "w393dp-h1700dp-port-xhdpi") @Test fun dGraphiteDark() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.GRAPHITE, false, false)
    @Config(qualifiers = "w393dp-h1700dp-port-xhdpi") @Test fun dGraphiteLight() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.GRAPHITE, true, false)
    @Test fun dGraphiteAlarm() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.GRAPHITE, false, true)
    @Config(qualifiers = "w393dp-h1700dp-port-xhdpi") @Test fun dDashboard() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.DASHBOARD, false, false)
    @Test fun dDashboardAlarm() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.DASHBOARD, false, true)
    @Config(qualifiers = "w393dp-h1700dp-port-xhdpi") @Test fun dMinimalLight() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.MINIMAL, true, false)
    @Config(qualifiers = "w393dp-h1700dp-port-xhdpi") @Test fun dMinimalDark() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.MINIMAL, false, false)
    @Test fun dMinimalAlarm() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.MINIMAL, true, true)
    @Config(qualifiers = "w393dp-h1700dp-port-xhdpi") @Test fun dHud() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.HUD, false, false)
    @Test fun dHudAlarm() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.HUD, false, true)
    @Config(qualifiers = "w393dp-h1900dp-port-xhdpi") @Test fun dBentoDark() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.BENTO, false, false)
    @Config(qualifiers = "w393dp-h1900dp-port-xhdpi") @Test fun dBentoLight() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.BENTO, true, false)
    @Test fun dBentoAlarm() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.BENTO, false, true)
    @Config(qualifiers = "w393dp-h1700dp-port-xhdpi") @Test fun dLcd() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.LCD, false, false)
    @Test fun dLcdAlarm() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.LCD, false, true)
    @Config(qualifiers = "w393dp-h1700dp-port-xhdpi") @Test fun dSport() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.SPORT, false, false)
    @Test fun dSportAlarm() = design(com.vladislav.carcontrol.ui.theme.DesignStyle.SPORT, false, true)
    @Test fun dSportYellow() { ThemeStore.chooseDesign(com.vladislav.carcontrol.ui.theme.DesignStyle.SPORT)
        ThemeStore.chooseAccent(androidx.compose.ui.graphics.Color(0xFFFFD400)); car { it.copy(engineRunning = true) }; home("design_sport_yellow_engine") }

    // ── Низкие значения: топливо 5 л, баланс 7 ₸, АКБ 11,8 В ──
    private fun low(d: com.vladislav.carcontrol.ui.theme.DesignStyle, light: Boolean = false) {
        ThemeStore.chooseDesign(d); ThemeStore.chooseMode(if (light) ThemeMode.LIGHT else ThemeMode.DARK)
        car { it.copy(fuelLitres = 5.0, fuelPercent = null, simBalance = "7 ₸", simBalanceValue = 7.0, simBalanceLow = true, batteryVoltage = 11.8) }
        home("low_${d.name.lowercase()}_${if (ThemeStore.isLight) "light" else "dark"}")
    }
    @Config(qualifiers = "w393dp-h1200dp-port-xhdpi") @Test fun lowGraphite() = low(com.vladislav.carcontrol.ui.theme.DesignStyle.GRAPHITE)
    @Config(qualifiers = "w393dp-h1200dp-port-xhdpi") @Test fun lowGraphiteLight() = low(com.vladislav.carcontrol.ui.theme.DesignStyle.GRAPHITE, true)
    @Config(qualifiers = "w393dp-h1200dp-port-xhdpi") @Test fun lowDashboard() = low(com.vladislav.carcontrol.ui.theme.DesignStyle.DASHBOARD)
    @Config(qualifiers = "w393dp-h1200dp-port-xhdpi") @Test fun lowMinimal() = low(com.vladislav.carcontrol.ui.theme.DesignStyle.MINIMAL, true)
    @Config(qualifiers = "w393dp-h1200dp-port-xhdpi") @Test fun lowHud() = low(com.vladislav.carcontrol.ui.theme.DesignStyle.HUD)
    @Config(qualifiers = "w393dp-h1300dp-port-xhdpi") @Test fun lowBento() = low(com.vladislav.carcontrol.ui.theme.DesignStyle.BENTO)
    @Config(qualifiers = "w393dp-h1200dp-port-xhdpi") @Test fun lowLcd() = low(com.vladislav.carcontrol.ui.theme.DesignStyle.LCD)
    @Config(qualifiers = "w393dp-h1200dp-port-xhdpi") @Test fun lowSport() = low(com.vladislav.carcontrol.ui.theme.DesignStyle.SPORT)

    // ── Первая настройка ──
    @Config(qualifiers = "w393dp-h852dp-port-xhdpi")
    @Test fun onboarding0() { car(); shot("onboarding_1_mode") { com.vladislav.carcontrol.ui.OnboardingScreen(store, null, 0) } }
    @Test fun onboarding1() { car(); shot("onboarding_2_design") { com.vladislav.carcontrol.ui.OnboardingScreen(store, null, 1) } }
    @Test fun onboarding2() { car(); shot("onboarding_3_buttons") { com.vladislav.carcontrol.ui.OnboardingScreen(store, null, 2) } }
    @Config(qualifiers = "w393dp-h1000dp-port-xhdpi")
    @Test fun onboarding3() { car(); com.vladislav.carcontrol.ui.authAvailableOverride = true
        shot("onboarding_4_auth") { com.vladislav.carcontrol.ui.OnboardingScreen(store, null, 3) } }
    @Config(qualifiers = "w393dp-h1000dp-port-xhdpi")
    @Test fun lightOnboarding3() = light { car(); com.vladislav.carcontrol.ui.authAvailableOverride = true
        shot("light_onboarding_4_auth") { com.vladislav.carcontrol.ui.OnboardingScreen(store, null, 3) } }
    @Test fun lightOnboarding0() = light { car(); shot("light_onboarding_1_mode") { com.vladislav.carcontrol.ui.OnboardingScreen(store, null, 0) } }
    @Test fun lightOnboarding1() = light { car(); shot("light_onboarding_2_design") { com.vladislav.carcontrol.ui.OnboardingScreen(store, null, 1) } }
    @Test fun lightOnboarding2() = light { car(); shot("light_onboarding_3_buttons") { com.vladislav.carcontrol.ui.OnboardingScreen(store, null, 2) } }

    // ── Настройки → Уведомления ──
    private fun notifSection() {
        com.vladislav.carcontrol.notify.NotifLog.add(com.vladislav.carcontrol.notify.StarlineNotif("k", "ru.starlinex.app", "StarLine 2",
            "Сигнализация StarLine: Двигатель: до остановки 1 минута (Сработал будильник)", System.currentTimeMillis() - 60_000))
        com.vladislav.carcontrol.notify.NotifLog.add(com.vladislav.carcontrol.notify.StarlineNotif("k2", "ru.starlinex.app", "StarLine 2",
            "Сигнализация StarLine: Охрана отключена (BLE-метка)", System.currentTimeMillis()))
        shot(if (ThemeStore.isLight) "light_settings_notifications" else "settings_notifications") {
            com.vladislav.carcontrol.ui.components.ScrollScreen("Настройки", {}) {
                com.vladislav.carcontrol.ui.settings.NotificationsSection("Octavia", listenerOn = false, starlinePkg = null, expandLog = true)
            }
        }
    }
    @Config(qualifiers = "w393dp-h2300dp-port-xhdpi")
    @Test fun settingsNotifications() { car(); notifSection() }
    @Config(qualifiers = "w393dp-h2300dp-port-xhdpi")
    @Test fun lightSettingsNotifications() = light { car(); notifSection() }

    /** Все кнопки, которые умеет сигнализация, на экране — проверка переноса по 4 в ряд. */
    @Config(qualifiers = "w393dp-h1300dp-port-xhdpi")
    @Test fun homeAllActions() {
        car { it.copy(webasto = false) }
        com.vladislav.carcontrol.ui.home.CarAction.entries.forEach { com.vladislav.carcontrol.ui.home.HomeLayout.add(it) }
        home("home_all_actions")
    }

    @Test fun homeOnlySecurity() {
        car()
        com.vladislav.carcontrol.ui.home.HomeLayout.remove(com.vladislav.carcontrol.ui.home.CarAction.ENGINE)
        home("home_one_big")
    }

    @Config(qualifiers = "w393dp-h1900dp-port-xhdpi")
    @Test fun settings() { car(); shot("settings") { SettingsScreen(store, null, {}, listenerOn = true) } }
    @Test fun settingsNoAccess() { car(); shot("settings_no_access") { SettingsScreen(store, null, {}, listenerOn = false) } }
    @Config(qualifiers = "w393dp-h1300dp-port-xhdpi")
    @Test fun sAppearance() { car(); shot("settings_appearance") { com.vladislav.carcontrol.ui.settings.AppearanceSettings(store, null, {}, {}, expandColor = true) } }
    @Config(qualifiers = "w393dp-h1300dp-port-xhdpi")
    @Test fun sAppearanceSingle() { car(); ThemeStore.chooseDesign(com.vladislav.carcontrol.ui.theme.DesignStyle.HUD)
        shot("settings_appearance_hud") { com.vladislav.carcontrol.ui.settings.AppearanceSettings(store, null, {}, {}) } }
    @Config(qualifiers = "w393dp-h1700dp-port-xhdpi")
    @Test fun sNotif() { car(); shot("settings_notif") { com.vladislav.carcontrol.ui.settings.NotificationSettings(store, {}, {}, listenerOn = true, starlinePkg = "ru.starlinex.app") } }
    @Test fun sNotifLog() { car()
        com.vladislav.carcontrol.notify.NotifLog.add(com.vladislav.carcontrol.notify.StarlineNotif("k", "ru.starlinex.app", "StarLine 2",
            "Сигнализация StarLine: Двигатель запущен (Сработал будильник)", System.currentTimeMillis()))
        shot("settings_notif_log") { com.vladislav.carcontrol.ui.settings.NotifLogScreen {} } }
    @Config(qualifiers = "w393dp-h900dp-port-xhdpi")
    @Test fun sLauncherName() { car(); com.vladislav.carcontrol.data.LauncherName.select(
        androidx.test.core.app.ApplicationProvider.getApplicationContext(), com.vladislav.carcontrol.data.LauncherAlias.SKODA_OCTAVIA)
        shot("settings_launcher_name") { com.vladislav.carcontrol.ui.components.ScrollScreen("Оформление", {}) { com.vladislav.carcontrol.ui.settings.LauncherNameGroup() } } }
    @Config(qualifiers = "w393dp-h900dp-port-xhdpi")
    @Test fun sLauncherNameLight() = light { car()
        shot("light_settings_launcher_name") { com.vladislav.carcontrol.ui.components.ScrollScreen("Оформление", {}) { com.vladislav.carcontrol.ui.settings.LauncherNameGroup() } } }
    @Test fun sSound() { car(); shot("settings_sound") { com.vladislav.carcontrol.ui.settings.SoundSettings {} } }
    @Test fun sCar() { car(); shot("settings_car") { com.vladislav.carcontrol.ui.settings.CarSettings(store, null) {} } }
    @Config(qualifiers = "w393dp-h1100dp-port-xhdpi")
    @Test fun sSecurity() { car(); shot("settings_security") { com.vladislav.carcontrol.ui.settings.SecuritySettings(store, {}, available = true) } }
    @Config(qualifiers = "w393dp-h1100dp-port-xhdpi")
    @Test fun sSecurityLight() = light { car(); shot("light_settings_security") { com.vladislav.carcontrol.ui.settings.SecuritySettings(store, {}, available = true) } }
    @Config(qualifiers = "w393dp-h1100dp-port-xhdpi")
    @Test fun sSecurityNoLock() { car(); shot("settings_security_no_lock") { com.vladislav.carcontrol.ui.settings.SecuritySettings(store, {}, available = false) } }
    @Config(qualifiers = "w393dp-h1100dp-port-xhdpi")
    @Test fun sSecurityNever() { car(); com.vladislav.carcontrol.data.AuthPrefs.changeNever(true)
        shot("settings_security_never") { com.vladislav.carcontrol.ui.settings.SecuritySettings(store, {}, available = true) } }
    @Test fun sAccount() { car(); shot("settings_account") { com.vladislav.carcontrol.ui.settings.AccountSettings(store, {}, expand = true) } }
    @Test fun sAbout() { car(); shot("settings_about") { com.vladislav.carcontrol.ui.settings.AboutSettings {} } }

    @Test fun events() { car(); shot("events") { EventsScreen(store) {} } }

    @Test fun map() { car(); shot("map") { MapScreen(store) {} } }

    // ── Виджет: Glance → RemoteViews → View → PNG ──

    private val snap = WidgetSnapshot.from(CarStore.demoState().copy(name = CarState.DEFAULT_NAME))

    // размеры как у Pixel: 2×2 ≈ 170×170 dp, 4×2 ≈ 350×170 dp
}
