package com.vladislav.carcontrol.logic

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.vladislav.carcontrol.Services
import com.vladislav.carcontrol.data.LauncherAlias
import com.vladislav.carcontrol.data.LauncherName
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LauncherNameTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    private fun enabledAliases() = LauncherAlias.entries.filter {
        when (ctx.packageManager.getComponentEnabledSetting(it.componentName(ctx))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
            else -> it.manifestDefault
        }
    }

    @Test fun defaultIsOctavia() {
        assertEquals(listOf(LauncherAlias.OCTAVIA), enabledAliases())
        assertEquals(LauncherAlias.OCTAVIA, LauncherName.current(ctx))
    }

    @Test fun exactlyOneEnabledAfterEachSelection() {
        for (a in LauncherAlias.entries) {
            LauncherName.select(ctx, a)
            assertEquals(listOf(a), enabledAliases())
            assertEquals(a, LauncherName.current(ctx))
        }
    }

    @Test fun headerFollowsLauncherNameUnlessCustom() {
        Services.init(ctx)
        val store = Services.store
        LauncherName.select(ctx, LauncherAlias.GUARD); store.applyName()
        assertEquals("Охрана", store.state.name)
        store.updateCustomName("Моя ласточка")
        assertEquals("Моя ласточка", store.state.name)
    }
}
