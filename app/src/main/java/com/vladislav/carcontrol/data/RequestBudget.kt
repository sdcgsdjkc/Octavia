package com.vladislav.carcontrol.data

import android.content.SharedPreferences

/**
 * Учёт запросов к StarLine. Ключ разработчика — свой, 1000 запросов в сутки.
 * Приложению вместе с виджетом — 900 на скользящие 24 часа (автообновление останавливается),
 * последние 100 — запас на вход и команды. После [HARD_LIMIT] не уходит ни один запрос.
 */
class RequestBudget(private val prefs: SharedPreferences?, private val clock: () -> Long = System::currentTimeMillis) {
    private val stamps = ArrayDeque<Long>()
    private var loaded = false

    val dailyLimit = DAILY_LIMIT

    @Synchronized private fun reload() {
        if (!loaded) {
            prefs?.getString(KEY, null)?.split(',')?.mapNotNullTo(stamps) { it.toLongOrNull() }
            loaded = true
        }
        val border = clock() - DAY
        while (stamps.isNotEmpty() && stamps.first() < border) stamps.removeFirst()
    }

    /** Запросов за последние 24 часа (приложение + виджет — один процесс, один счётчик). */
    val last24h: Int @Synchronized get() { reload(); return stamps.size }

    /** Осталось на автообновление. */
    val remaining: Int get() = (DAILY_LIMIT - last24h).coerceAtLeast(0)

    /** Ключ почти исчерпан — дальше StarLine заблокирует ключ до конца суток. */
    val hardExhausted: Boolean get() = last24h >= HARD_LIMIT

    @Synchronized fun record() {
        reload()
        stamps.addLast(clock())
        prefs?.edit()?.putString(KEY, stamps.joinToString(","))?.apply()
    }

    /** Интервал автообновления, мс (пока приложение на экране) — по числу запросов за скользящие 24 ч. */
    fun pollIntervalMs(): Long? = intervalFor(last24h)

    companion object {
        /**
         * Сколько ждать между опросами при [used] запросах за 24 ч (доля приложения — 900):
         * < 600 — 10 с; 600–750 — 30 с; 750–850 — 60 с; 850–900 — 5 мин; ≥ 900 — только вручную (null).
         */
        fun intervalFor(used: Int): Long? = when {
            used >= DAILY_LIMIT -> null
            used > 850 -> 300_000
            used >= 750 -> 60_000
            used >= 600 -> 30_000
            else -> 10_000
        }

        /** Отступ после сетевых ошибок подряд: 10 → 20 → 40 → 60 с; 0 — ошибок нет. */
        fun backoffMs(errors: Int): Long = when {
            errors <= 0 -> 0
            errors == 1 -> 10_000
            errors == 2 -> 20_000
            errors == 3 -> 40_000
            else -> 60_000
        }

        const val DAILY_LIMIT = 900
        const val HARD_LIMIT = 990
        const val DAY = 86_400_000L
        private const val KEY = "starline.requests"
    }
}
