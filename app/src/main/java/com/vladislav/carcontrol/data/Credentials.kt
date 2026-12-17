package com.vladislav.carcontrol.data

import com.vladislav.carcontrol.BuildConfig

/** Данные доступа к StarLine: App ID/Secret (developer.starline.ru) + логин/пароль владельца. */
data class Credentials(val appId: String = "", val appSecret: String = "", val login: String = "", val password: String = "") {
    val isComplete get() = listOf(appId, appSecret, login, password).none { it.isBlank() }

    fun trimmed() = Credentials(appId.trim(), appSecret.trim(), login.trim(), password)

    companion object {
        val buildDefaults get() = Credentials(BuildConfig.STARLINE_APP_ID, BuildConfig.STARLINE_SECRET,
            BuildConfig.STARLINE_LOGIN, BuildConfig.STARLINE_PASS)
    }
}

/**
 * Хранение данных входа. Значения из local.properties (BuildConfig) — только по умолчанию:
 * как только пользователь что-то сохранил (или вышел), берём сохранённое, даже пустое.
 */
class CredentialsStore(private val secure: SecureStore) {
    fun load(): Credentials {
        val d = Credentials.buildDefaults
        fun v(k: String, def: String) = if (secure.contains(k)) secure.get(k).orEmpty() else def
        return Credentials(v(K_APP, d.appId), v(K_SECRET, d.appSecret), v(K_LOGIN, d.login), v(K_PASS, d.password))
    }

    fun save(c: Credentials) {
        secure.set(K_APP, c.appId); secure.set(K_SECRET, c.appSecret)
        secure.set(K_LOGIN, c.login); secure.set(K_PASS, c.password)
    }

    /** Выход: пароль стираем, App ID/Secret и логин оставляем — чтобы войти снова было быстро. */
    fun signOut() { secure.set(K_PASS, "") }

    private companion object {
        const val K_APP = "cred.appId"; const val K_SECRET = "cred.secret"
        const val K_LOGIN = "cred.login"; const val K_PASS = "cred.pass"
    }
}

/** Сессия StarLine: кука slnet (живёт ~24 ч), user_id и slid_token для продления без пароля. */
data class Session(val slnet: String? = null, val userId: String? = null, val slidToken: String? = null, val expiresAt: Long = 0) {
    fun isValid(now: Long) = slnet != null && userId != null && expiresAt > now + 60_000
}

interface SessionStore {
    fun load(): Session
    fun save(s: Session)
}

class SecureSessionStore(private val secure: SecureStore) : SessionStore {
    override fun load() = Session(secure.get("s.slnet"), secure.get("s.userId"), secure.get("s.slid"),
        secure.get("s.exp")?.toLongOrNull() ?: 0)

    override fun save(s: Session) {
        secure.set("s.slnet", s.slnet); secure.set("s.userId", s.userId); secure.set("s.slid", s.slidToken)
        secure.set("s.exp", s.expiresAt.toString())
    }
}

class MemorySessionStore(var session: Session = Session()) : SessionStore {
    override fun load() = session
    override fun save(s: Session) { session = s }
}
