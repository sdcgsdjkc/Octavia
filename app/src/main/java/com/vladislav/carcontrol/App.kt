package com.vladislav.carcontrol

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.core.Feedback
import com.vladislav.carcontrol.data.CredentialsStore
import com.vladislav.carcontrol.data.RequestBudget
import com.vladislav.carcontrol.data.SecureSessionStore
import com.vladislav.carcontrol.data.SecureStore
import com.vladislav.carcontrol.data.SnapshotStore
import com.vladislav.carcontrol.data.StarlineApi
import com.vladislav.carcontrol.data.UrlConnectionHttp
import com.vladislav.carcontrol.ui.home.HomeLayout
import com.vladislav.carcontrol.ui.theme.ThemeStore
import com.vladislav.carcontrol.widget.WidgetScheduler
import com.vladislav.carcontrol.widget.updateCarWidgets
import kotlinx.coroutines.launch

class App : Application() {
    /** Ночной режим мог смениться без broadcast (процесс жил) — тоже перерисовать виджеты. */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        kotlinx.coroutines.MainScope().launch { runCatching { updateCarWidgets(this@App) } }
    }

    override fun onCreate() {
        super.onCreate()
        Services.init(this)
        runCatching { WidgetScheduler.ensure(this) }
        // тема телефона сменилась (тёмная/светлая) — перерисовать виджеты в режиме «как в системе»
        var lastNight = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        registerReceiver(object : android.content.BroadcastReceiver() {
            override fun onReceive(c: android.content.Context, i: android.content.Intent) {
                val night = c.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
                if (night != lastNight) {
                    lastNight = night
                    kotlinx.coroutines.MainScope().launch { runCatching { updateCarWidgets(this@App) } }
                }
            }
        }, android.content.IntentFilter(android.content.Intent.ACTION_CONFIGURATION_CHANGED))
    }
}

/**
 * Общие объекты приложения. Виджет и его фоновое обновление живут в том же процессе,
 * поэтому делят с приложением один счётчик запросов и одну сессию StarLine.
 */
/** Приложение на экране (для звуков и сирены по уведомлениям). */
object AppVisibility { @Volatile var foreground = false }

object Services {
    lateinit var app: Context; private set
    lateinit var prefs: SharedPreferences; private set
    lateinit var secure: SecureStore; private set
    lateinit var budget: RequestBudget; private set
    lateinit var api: StarlineApi; private set
    lateinit var credentials: CredentialsStore; private set
    lateinit var snapshots: SnapshotStore; private set
    lateinit var store: CarStore; private set
    val ready get() = ::store.isInitialized
    private var appRef: Context? = null

    @Synchronized fun init(ctx: Context) {
        val app = ctx.applicationContext
        if (ready && appRef === app) return      // в тестах Application новый на каждый тест — пересоздаём
        appRef = app
        this.app = app
        prefs = app.getSharedPreferences("carcontrol", Context.MODE_PRIVATE)
        secure = SecureStore(app)
        budget = RequestBudget(prefs)
        credentials = CredentialsStore(secure)
        snapshots = SnapshotStore(prefs)
        api = StarlineApi(UrlConnectionHttp(), budget, SecureSessionStore(secure), { credentials.load() }, app.cacheDir)
        ThemeStore.init(prefs)
        HomeLayout.init(prefs)
        com.vladislav.carcontrol.data.Thresholds.init(prefs)
        com.vladislav.carcontrol.data.AuthPrefs.init(prefs)
        com.vladislav.carcontrol.data.LauncherName.init(app)
        com.vladislav.carcontrol.ui.Onboarding.init(prefs)
        Feedback.init(app, prefs)
        com.vladislav.carcontrol.notify.NotifSettings.init(prefs)
        com.vladislav.carcontrol.notify.NotifLog.init(prefs)
        store = CarStore(app, api, budget, credentials, snapshots, prefs, onWidgetChanged = { updateCarWidgets(app) })
    }
}
