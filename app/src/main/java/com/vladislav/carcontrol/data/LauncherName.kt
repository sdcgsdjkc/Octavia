package com.vladislav.carcontrol.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Название на рабочем столе. Android не даёт менять подпись значка на лету, поэтому в манифесте
 * несколько <activity-alias> на MainActivity — у каждого своя подпись; включён ровно один.
 */
enum class LauncherAlias(val label: String, val component: String, val manifestDefault: Boolean = false) {
    OCTAVIA("Octavia", "LauncherOctavia", true),
    SKODA("Skoda", "LauncherSkoda"),
    SKODA_OCTAVIA("Skoda Octavia", "LauncherSkodaOctavia"),
    MY_CAR("Моя машина", "LauncherMyCar"),
    CAR("Машина", "LauncherCar"),
    STARLINE("StarLine", "LauncherStarline"),
    GUARD("Охрана", "LauncherGuard");

    fun componentName(ctx: Context) = ComponentName(ctx.packageName, "com.vladislav.carcontrol.$component")
}

object LauncherName {
    /** Compose-состояние для экранов (обновляется при выборе). */
    var selected by mutableStateOf(LauncherAlias.OCTAVIA); private set

    fun init(ctx: Context) { selected = current(ctx) }

    private fun enabled(ctx: Context, a: LauncherAlias): Boolean =
        when (ctx.packageManager.getComponentEnabledSetting(a.componentName(ctx))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
            else -> a.manifestDefault
        }

    fun current(ctx: Context): LauncherAlias = LauncherAlias.entries.firstOrNull { enabled(ctx, it) } ?: LauncherAlias.OCTAVIA

    /** Включить выбранный псевдоним, остальные выключить. Сначала включаем новый — чтобы значок не пропал совсем. */
    fun select(ctx: Context, a: LauncherAlias) {
        val pm = ctx.packageManager
        pm.setComponentEnabledSetting(a.componentName(ctx), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        LauncherAlias.entries.filter { it != a }.forEach {
            pm.setComponentEnabledSetting(it.componentName(ctx), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
        selected = a
    }
}
