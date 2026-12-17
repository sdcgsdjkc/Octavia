package com.vladislav.carcontrol.ui

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Первая настройка: показывается один раз (после первого входа или сразу, если данные зашиты в сборку). */
object Onboarding {
    private var prefs: SharedPreferences? = null
    var done by mutableStateOf(true); private set

    fun init(p: SharedPreferences) { prefs = p; done = p.getBoolean(KEY, false) }
    fun finish() { done = true; prefs?.edit()?.putBoolean(KEY, true)?.apply() }
    /** «Пройти настройку заново» из настроек. */
    fun restart() { done = false; prefs?.edit()?.putBoolean(KEY, false)?.apply() }

    const val KEY = "onboarding_done"
}
