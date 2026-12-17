package com.vladislav.carcontrol.logic

import androidx.test.core.app.ApplicationProvider
import com.vladislav.carcontrol.data.AuthKind
import com.vladislav.carcontrol.data.AuthPrefs
import com.vladislav.carcontrol.data.CarCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AuthPrefsTest {
    private val prefs = ApplicationProvider.getApplicationContext<android.content.Context>().getSharedPreferences("auth_t", 0)

    @Test fun defaultsAndMapping() {
        prefs.edit().clear().commit(); AuthPrefs.init(prefs)
        val ask = CarCommand.entries.filter { AuthPrefs.requires(it) }.toSet()
        assertEquals(setOf(CarCommand.DISARM, CarCommand.START_ENGINE, CarCommand.VALET_ON, CarCommand.VALET_OFF), ask)
        assertFalse("подогрев не спрашивает", AuthPrefs.requires(CarCommand.WEBASTO_ON))
        assertEquals(AuthKind.FIND, AuthKind.of(CarCommand.FIND_CAR))
    }

    @Test fun perCommandPersisted() {
        prefs.edit().clear().commit(); AuthPrefs.init(prefs)
        AuthPrefs.changeKind(AuthKind.ARM, true); AuthPrefs.changeKind(AuthKind.DISARM, false)
        AuthPrefs.init(prefs)
        assertTrue(AuthPrefs.requires(CarCommand.ARM)); assertFalse(AuthPrefs.requires(CarCommand.DISARM))
    }

    @Test fun neverDisablesAll() {
        prefs.edit().clear().commit(); AuthPrefs.init(prefs)
        AuthPrefs.changeNever(true)
        assertTrue(CarCommand.entries.none { AuthPrefs.requires(it) })
        assertEquals(0, AuthPrefs.askedCount)
    }

    @Test fun migratesOldSwitchOff() {
        prefs.edit().clear().putBoolean("auth.biometric", false).commit(); AuthPrefs.init(prefs)
        assertTrue("старый «без отпечатка» → «не спрашивать никогда»", AuthPrefs.never)
    }
}
