package com.vladislav.carcontrol.notify

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.vladislav.carcontrol.AppVisibility
import com.vladislav.carcontrol.Services
import com.vladislav.carcontrol.data.CarState
import com.vladislav.carcontrol.data.UrlConnectionHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.withContext

/**
 * Слушает уведомления ТОЛЬКО StarLine 2 (ru.starlinex.app) и старого StarLine (ru.starline).
 * Остальные приложения игнорирует. Своего опроса и фоновых сервисов нет.
 */
class StarlineNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() { instance = this }
    override fun onListenerDisconnected() { if (instance === this) instance = null }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in PACKAGES) return
        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0 || sbn.isOngoing) return
        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString()
        if (title.isNullOrBlank() && text.isNullOrBlank()) return
        Services.init(applicationContext)
        NotificationHub.onPosted(StarlineNotif(sbn.key, sbn.packageName, title, text, System.currentTimeMillis()))
    }

    companion object {
        val PACKAGES = setOf("ru.starlinex.app", "ru.starline")
        @Volatile var instance: StarlineNotificationListener? = null
    }
}

/** Связывает слушатель, приложение (CarStore), виджет и наши уведомления. */
object NotificationHub {
    private val processor by lazy {
        val ctx = Services.app
        NotificationProcessor(
            scope = MainScope(),
            clock = System::currentTimeMillis,
            settings = { NotificationProcessor.NotifSettingsView(NotifSettings::isOn, NotifSettings.hideStarline) },
            carName = { Services.store.state.name },
            currentState = { Services.store.state },
            refresh = ::refreshOnce,
            post = { k, t, b -> Notifier.post(ctx, k, t, b) },
            cancelSource = { key -> runCatching { StarlineNotificationListener.instance?.cancelNotification(key) } },
            log = NotifLog::add,
            onAlarmText = { if (AppVisibility.foreground) Services.store.alarmFromNotification() },
        )
    }

    fun onPosted(n: StarlineNotif) = processor.onPosted(n)

    /** Один запрос данных (без входа по паролю — только сессия/slid_token), с учётом суточного лимита. */
    private suspend fun refreshOnce(): CarState? {
        if (UrlConnectionHttp.isTestEnvironment) return null
        val budget = Services.budget
        if (budget.remaining == 0 || !Services.api.hasSession) return null
        val list = withContext(Dispatchers.IO) { Services.api.fetchDevices(allowPasswordLogin = false) }
        return Services.store.applyExternal(list, react = AppVisibility.foreground)
    }
}
