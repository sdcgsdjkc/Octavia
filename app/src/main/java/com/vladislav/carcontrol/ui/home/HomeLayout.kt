package com.vladislav.carcontrol.ui.home

import android.content.SharedPreferences
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.vladislav.carcontrol.data.CarState

/**
 * Каталог действий главного экрана. Команды машине (с подтверждением) и ярлыки (без команд).
 * Показывается только то, что поддерживает сигнализация (по `functions` и флагам состояния).
 */
// Датчик удара / наклона и доп. канал убраны из каталога (типы set_param не проверены).
// Старые сохранённые раскладки с ними читаются: неизвестные имена молча пропускаются.
enum class CarAction(val title: String, val subtitle: String, val icon: ImageVector, val isCommand: Boolean) {
    SECURITY("Охрана", "Поставить или снять с охраны", Icons.Rounded.Lock, true),
    ENGINE("Запуск", "Дистанционный запуск двигателя", Icons.Rounded.PowerSettingsNew, true),
    FIND("Найти", "Сигнал и аварийка", Icons.Rounded.Campaign, true),
    VALET("Режим СТО", "Сигнализация не охраняет машину — только для автосервиса", Icons.Rounded.Handyman, true),
    HEATER("Подогрев", "Предпусковой подогреватель", Icons.Rounded.LocalFireDepartment, true),
    MAP("Карта", "Где машина и поездки за сегодня", Icons.Rounded.Map, false),
    ROUTE("Маршрут", "Проложить путь к машине в картах", Icons.Rounded.Directions, false),
    EVENTS("События", "Журнал за 2 дня", Icons.Rounded.History, false),
    REFRESH("Обновить", "Запросить состояние сейчас", Icons.Rounded.Refresh, false),
    CALL("Позвонить", "Позвонить на номер сигнализации", Icons.Rounded.Call, false);

    /** Охрана и Запуск — большие кнопки, остальное — маленькие по 4 в ряд. */
    val isBig get() = this == SECURITY || this == ENGINE

    fun supported(s: CarState): Boolean = when (this) {
        SECURITY, MAP, ROUTE, EVENTS, REFRESH -> true
        ENGINE -> s.remoteStartAvailable
        FIND -> s.pokeAvailable
        VALET -> s.valetAvailable
        HEATER -> s.webasto != null
        CALL -> s.phone != null
    }
}

/** Какие действия на экране и в каком порядке. Хранится в настройках. */
object HomeLayout {
    /** Режима СТО по умолчанию на экране нет: он снимает охрану, его включают редко и осознанно. */
    val defaultOnScreen = listOf(
        CarAction.SECURITY, CarAction.ENGINE, CarAction.FIND, CarAction.HEATER, CarAction.CALL,
    )

    private var prefs: SharedPreferences? = null

    /** Порядок на экране; неподдерживаемые машиной пункты хранятся, но не показываются. */
    var onScreen by mutableStateOf(defaultOnScreen); private set

    fun visible(s: CarState) = onScreen.filter { it.supported(s) }
    fun available(s: CarState) = CarAction.entries.filter { it !in onScreen && it.supported(s) }

    fun init(p: SharedPreferences) {
        prefs = p
        onScreen = p.getString(KEY, null)?.let { csv ->
            csv.split(',').mapNotNull { n -> CarAction.entries.firstOrNull { it.name == n } }.distinct()
        } ?: defaultOnScreen
        // Переезд: раньше «Сервис» стоял на экране по умолчанию. Отличить «добавил сам» от «досталось по умолчанию»
        // по сохранённой раскладке нельзя, поэтому убираем один раз; добавленный после этого — остаётся.
        if (!p.getBoolean(VALET_MIGRATED, false)) {
            if (CarAction.VALET in onScreen) { onScreen = onScreen - CarAction.VALET; save() }
            p.edit().putBoolean(VALET_MIGRATED, true).apply()
        }
    }

    fun add(a: CarAction) { if (a !in onScreen) { onScreen = onScreen + a; save() } }
    fun remove(a: CarAction) { onScreen = onScreen - a; save() }

    /** Поменять местами два пункта (перетаскивание в редакторе). */
    fun swap(a: CarAction, b: CarAction) {
        val i = onScreen.indexOf(a); val j = onScreen.indexOf(b)
        if (i < 0 || j < 0 || i == j) return
        onScreen = onScreen.toMutableList().apply { this[i] = b; this[j] = a }
        save()
    }

    fun reset() { onScreen = defaultOnScreen; save() }

    private fun save() { prefs?.edit()?.putString(KEY, onScreen.joinToString(",") { it.name })?.apply() }

    private const val KEY = "actions.onScreen"
    const val VALET_MIGRATED = "actions.valetDefaultRemoved"
}
