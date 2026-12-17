package com.vladislav.carcontrol.ui

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

val RU: Locale = Locale("ru", "RU")

object Fmt {
    fun time(ms: Long): String = SimpleDateFormat("HH:mm", RU).format(Date(ms))
    fun dayMonthTime(ms: Long): String = SimpleDateFormat("d MMM, HH:mm", RU).format(Date(ms))

    /** «только что», «5 мин назад», «3 ч назад», «12 дек., 14:05». */
    fun relative(ms: Long?, now: Long = System.currentTimeMillis()): String {
        if (ms == null) return "нет данных"
        val d = (now - ms).coerceAtLeast(0) / 1000
        return when {
            d < 60 -> "только что"
            d < 3600 -> "${d / 60} мин назад"
            d < 86_400 -> "${d / 3600} ч назад"
            else -> dayMonthTime(ms)
        }
    }

    /** Заголовок дня в журнале: «Сегодня», «Вчера», «12 декабря, суббота». */
    fun dayTitle(ms: Long, now: Long = System.currentTimeMillis()): String {
        val c = Calendar.getInstance().apply { timeInMillis = ms }
        val n = Calendar.getInstance().apply { timeInMillis = now }
        fun same(a: Calendar, b: Calendar) = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
        if (same(c, n)) return "Сегодня"
        n.add(Calendar.DAY_OF_YEAR, -1)
        if (same(c, n)) return "Вчера"
        return SimpleDateFormat("d MMMM, EEEE", RU).format(Date(ms))
    }

    fun dayKey(ms: Long): Long = Calendar.getInstance().apply {
        timeInMillis = ms; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun temp(t: Int?) = t?.let { "$it °C" } ?: "—"
    fun volt(v: Double?) = v?.let { String.format(RU, "%.1f В", it) } ?: "—"
    fun km(m: Double) = String.format(RU, "%.1f км", m / 1000)
    fun thousands(n: Int): String = String.format(RU, "%,d", n).replace(',', ' ').replace(' ', ' ')
}
