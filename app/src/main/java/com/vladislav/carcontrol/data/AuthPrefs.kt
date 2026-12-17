package com.vladislav.carcontrol.data

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Перед какой командой спрашивать отпечаток/пароль телефона. Окно подтверждения есть всегда. */
enum class AuthKind(val title: String, val defaultOn: Boolean, val commands: Set<CarCommand>) {
    DISARM("Снятием с охраны", true, setOf(CarCommand.DISARM)),
    ARM("Постановкой на охрану", false, setOf(CarCommand.ARM)),
    START("Запуском двигателя", true, setOf(CarCommand.START_ENGINE)),
    STOP("Остановкой двигателя", false, setOf(CarCommand.STOP_ENGINE)),
    VALET("Режимом СТО", true, setOf(CarCommand.VALET_ON, CarCommand.VALET_OFF)),
    FIND("Поиском машины", false, setOf(CarCommand.FIND_CAR));

    companion object {
        fun of(c: CarCommand): AuthKind? = entries.firstOrNull { c in it.commands }
    }
}

object AuthPrefs {
    private var prefs: SharedPreferences? = null

    /** «Не спрашивать никогда». */
    var never by mutableStateOf(false); private set
    var kinds by mutableStateOf(AuthKind.entries.associateWith { it.defaultOn }); private set

    fun init(p: SharedPreferences) {
        prefs = p
        // переезд со старого общего переключателя «Отпечаток для опасных команд»
        never = p.getBoolean("auth.never", p.contains("auth.biometric") && !p.getBoolean("auth.biometric", true))
        kinds = AuthKind.entries.associateWith { p.getBoolean("auth.kind.${it.name}", it.defaultOn) }
    }

    /** Спрашивать ли отпечаток перед этой командой (подогрев — никогда). */
    fun requires(c: CarCommand): Boolean = !never && (AuthKind.of(c)?.let { kinds[it] } ?: false)

    val askedCount get() = if (never) 0 else kinds.count { it.value }

    fun changeNever(v: Boolean) { never = v; prefs?.edit()?.putBoolean("auth.never", v)?.apply() }
    fun changeKind(k: AuthKind, v: Boolean) { kinds = kinds + (k to v); prefs?.edit()?.putBoolean("auth.kind.${k.name}", v)?.apply() }
}
