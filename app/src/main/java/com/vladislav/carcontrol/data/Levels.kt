package com.vladislav.carcontrol.data

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** Уровень показания: норма, внимание (янтарь), мало (красный). */
enum class Level { OK, WARN, LOW }

/** Пороги предупреждений (Настройки → Машина). */
object Thresholds {
    const val DEFAULT_FUEL_L = 8
    const val DEFAULT_BALANCE = 300
    const val FUEL_PERCENT = 15

    private var prefs: SharedPreferences? = null
    var fuelLitres by mutableIntStateOf(DEFAULT_FUEL_L); private set
    var balance by mutableIntStateOf(DEFAULT_BALANCE); private set

    fun init(p: SharedPreferences) {
        prefs = p
        fuelLitres = p.getInt("th.fuel", DEFAULT_FUEL_L)
        balance = p.getInt("th.balance", DEFAULT_BALANCE)
    }

    fun changeFuel(v: Int) { fuelLitres = v.coerceIn(1, 40); prefs?.edit()?.putInt("th.fuel", fuelLitres)?.apply() }
    fun changeBalance(v: Int) { balance = v.coerceIn(0, 10_000); prefs?.edit()?.putInt("th.balance", balance)?.apply() }
}

/** Где показание «мало» — общее правило для всех дизайнов и виджета. */
object Levels {
    /** Топливо: литры ниже порога или проценты < 15 %. */
    fun fuel(s: CarState, thresholdL: Int = Thresholds.fuelLitres): Level = when {
        s.fuelPercent != null && s.fuelPercent < Thresholds.FUEL_PERCENT -> Level.LOW
        s.fuelLitres != null && s.fuelLitres < thresholdL -> Level.LOW
        else -> Level.OK
    }

    /** Баланс SIM: ниже порога или StarLine сам пометил как малый. */
    fun balance(s: CarState, threshold: Int = Thresholds.balance): Level =
        if (s.simBalanceLow || (s.simBalanceValue != null && s.simBalanceValue < threshold)) Level.LOW else Level.OK

    /**
     * АКБ. Двигатель заглушен: < 12,0 В — мало, 12,0–12,3 В — внимание.
     * Двигатель работает: < 13,0 В — внимание (похоже на проблему с зарядкой), красного нет.
     */
    fun battery(v: Double?, engineRunning: Boolean): Level = when {
        v == null -> Level.OK
        engineRunning -> if (v < 13.0) Level.WARN else Level.OK
        v < 12.0 -> Level.LOW
        v < 12.3 -> Level.WARN
        else -> Level.OK
    }

    fun battery(s: CarState) = battery(s.batteryVoltage, s.engineRunning)
}
