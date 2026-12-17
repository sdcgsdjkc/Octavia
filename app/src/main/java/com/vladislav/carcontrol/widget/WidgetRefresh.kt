package com.vladislav.carcontrol.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vladislav.carcontrol.Services
import com.vladislav.carcontrol.data.RequestBudget
import com.vladislav.carcontrol.data.SnapshotStore
import com.vladislav.carcontrol.data.StarlineApi
import com.vladislav.carcontrol.data.WidgetSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Обновление виджета без приложения: 1 запрос к StarLine, только если снимок старше 10 минут
 * и в суточной доле осталось больше 80 запросов для самого приложения.
 * По паролю виджет НЕ входит (чтобы не вызвать капчу) — максимум продлевает сессию по slid_token.
 */
object WidgetRefresher {
    const val FRESH_FOR_MS = 10 * 60_000L
    const val KEEP_FOR_APP = 80

    suspend fun refreshIfStale(api: StarlineApi, budget: RequestBudget, snapshots: SnapshotStore, prefs: SharedPreferences,
                               now: Long = System.currentTimeMillis()): Boolean {
        val prev = snapshots.load()
        val fetched = prev?.fetchedAt
        if (fetched != null && now - fetched < FRESH_FOR_MS) return false
        if (budget.remaining <= KEEP_FOR_APP) return false
        if (!api.hasSession) return false
        val list = runCatching { withContext(Dispatchers.IO) { api.fetchDevices(allowPasswordLogin = false) } }.getOrNull()
        if (list.isNullOrEmpty()) return false
        val selected = prefs.getString("car.deviceId", null) ?: prev?.deviceId
        val car = list.firstOrNull { it.deviceId == selected } ?: list[0]
        val custom = prefs.getString("car.name", "").orEmpty()
        snapshots.save(WidgetSnapshot.from(car, name = custom.ifEmpty { com.vladislav.carcontrol.data.LauncherName.selected.label }, fetchedAt = now))
        return true
    }
}

class WidgetRefreshWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        Services.init(applicationContext)
        WidgetRefresher.refreshIfStale(Services.api, Services.budget, Services.snapshots, Services.prefs)
        // перерисовываем в любом случае — «обн. ЧЧ:ММ» и цвета темы актуальны
        runCatching { updateCarWidgets(applicationContext) }
        return Result.success()
    }
}

/** Раз в 15 минут (минимум WorkManager), пока на экране есть хотя бы один виджет. */
object WidgetScheduler {
    private const val WORK = "widget-refresh"

    fun widgetCount(ctx: Context): Int {
        val m = AppWidgetManager.getInstance(ctx) ?: return 0
        return listOf(CarWidgetSmallReceiver::class.java, CarWidgetMediumReceiver::class.java)
            .sumOf { m.getAppWidgetIds(ComponentName(ctx, it))?.size ?: 0 }
    }

    fun ensure(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        if (widgetCount(ctx) > 0) {
            val req = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
        } else {
            wm.cancelUniqueWork(WORK)
        }
    }
}

suspend fun updateCarWidgets(ctx: Context) {
    if (WidgetScheduler.widgetCount(ctx) > 0) CarWidget().updateAll(ctx)
}
