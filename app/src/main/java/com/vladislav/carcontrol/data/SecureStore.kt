package com.vladislav.carcontrol.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Зашифрованное хранилище (EncryptedSharedPreferences, ключ — в Android Keystore):
 * секрет приложения, пароль StarLine и сессия (slnet, slid_token).
 *
 * Если Keystore недоступен (редкие прошивки, тесты) — значения живут только в памяти:
 * пароль открытым текстом на диск не пишем никогда.
 */
class SecureStore(context: Context) {
    private val prefs: SharedPreferences? = try {
        val key = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(context, "secure", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    } catch (t: Throwable) {
        Log.w("SecureStore", "Keystore недоступен, храню в памяти: ${t.message}")
        null
    }
    private val memory = HashMap<String, String>()

    val isPersistent get() = prefs != null

    @Synchronized fun get(key: String): String? = if (prefs != null) prefs.getString(key, null) else memory[key]

    @Synchronized fun contains(key: String): Boolean = prefs?.contains(key) ?: memory.containsKey(key)

    @Synchronized fun set(key: String, value: String?) {
        if (prefs != null) {
            prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
        } else {
            if (value == null) memory.remove(key) else memory[key] = value
        }
    }
}
