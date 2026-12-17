package com.vladislav.carcontrol.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.CarCommand
import com.vladislav.carcontrol.data.CarPhotoStore
import com.vladislav.carcontrol.ui.details.EventsScreen
import com.vladislav.carcontrol.ui.home.HomeScreen
import com.vladislav.carcontrol.ui.login.CaptchaOverlay
import com.vladislav.carcontrol.ui.login.LoginScreen
import com.vladislav.carcontrol.ui.map.MapScreen
import com.vladislav.carcontrol.ui.settings.SettingsScreen

/** Экраны: главный, карта, журнал, редактор кнопок и настройки (корень + разделы). */
enum class Route { HOME, EVENTS, SETTINGS, MAP, ACTIONS,
    S_APPEARANCE, S_NOTIF, S_NOTIF_LOG, S_SOUND, S_CAR, S_SECURITY, S_ACCOUNT, S_ABOUT }

/** Корень: экран входа или стек экранов приложения + капча поверх. */
@Composable
fun AppRoot(store: CarStore, authenticate: suspend (String) -> Boolean) {
    val ctx = LocalContext.current
    val photo: Bitmap? = remember(store.photoVersion) { CarPhotoStore.load(ctx) }
    val stack = remember { mutableStateListOf(Route.HOME) }
    val nav: (Route) -> Unit = { stack.add(it) }
    val back: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    val send: (CarCommand) -> Unit = { store.send(it, authenticate) }

    Box(Modifier.fillMaxSize()) {
        if (store.needsLogin) {
            LaunchedEffect(Unit) { stack.clear(); stack.add(Route.HOME) }
            LoginScreen(store)
        } else if (!Onboarding.done) {
            // один раз: после первого входа (или сразу, если данные зашиты в сборку)
            LaunchedEffect(Unit) { stack.clear(); stack.add(Route.HOME) }
            OnboardingScreen(store, photo)
        } else {
            BackHandler(stack.size > 1, back)
            // глубина стека задаёт направление анимации: вглубь — въезд справа, назад — уезд вправо
            val top = stack.size to stack.last()
            AnimatedContent(top, transitionSpec = {
                if (targetState.first > initialState.first)
                    (slideInHorizontally(tween(280)) { it } + fadeIn(tween(200))) togetherWith (slideOutHorizontally(tween(280)) { -it / 4 } + fadeOut(tween(200)))
                else
                    (slideInHorizontally(tween(280)) { -it / 4 } + fadeIn(tween(200))) togetherWith (slideOutHorizontally(tween(280)) { it } + fadeOut(tween(200)))
            }, label = "nav") { (_, r) ->
                when (r) {
                    Route.HOME -> HomeScreen(store, photo, nav, send)
                    Route.EVENTS -> EventsScreen(store, back)
                    Route.SETTINGS -> SettingsScreen(store, photo, back, nav)
                    Route.ACTIONS -> com.vladislav.carcontrol.ui.home.ActionsEditorScreen(store, back)
                    Route.MAP -> MapScreen(store, back)
                    Route.S_APPEARANCE -> com.vladislav.carcontrol.ui.settings.AppearanceSettings(store, photo, back, onOnboarding = { Onboarding.restart() })
                    Route.S_NOTIF -> com.vladislav.carcontrol.ui.settings.NotificationSettings(store, back, { nav(Route.S_NOTIF_LOG) })
                    Route.S_NOTIF_LOG -> com.vladislav.carcontrol.ui.settings.NotifLogScreen(back)
                    Route.S_SOUND -> com.vladislav.carcontrol.ui.settings.SoundSettings(back)
                    Route.S_CAR -> com.vladislav.carcontrol.ui.settings.CarSettings(store, photo, back)
                    Route.S_SECURITY -> com.vladislav.carcontrol.ui.settings.SecuritySettings(store, back)
                    Route.S_ACCOUNT -> com.vladislav.carcontrol.ui.settings.AccountSettings(store, back)
                    Route.S_ABOUT -> com.vladislav.carcontrol.ui.settings.AboutSettings(back)
                }
            }
        }
        store.captcha?.let { c -> CaptchaOverlay(c, store::submitCaptcha, store::dismissCaptcha) }
    }
}
