package com.vladislav.carcontrol

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.vladislav.carcontrol.core.Biometrics
import com.vladislav.carcontrol.ui.AppRoot
import com.vladislav.carcontrol.ui.theme.AppTheme
import com.vladislav.carcontrol.ui.theme.Theme
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat

class MainActivity : FragmentActivity() {
    private val store get() = Services.store

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        Services.init(this)
        setContent {
            AppTheme {
                // значки статус-бара и навигации — тёмные на светлой теме
                val light = Theme.isLight
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = light
                        isAppearanceLightNavigationBars = light
                    }
                }
                AppRoot(store) { reason -> Biometrics.authenticate(this, reason) }
            }
        }
    }

    // Опрос только пока приложение на экране — бережём суточный лимит StarLine
    override fun onStart() {
        super.onStart()
        AppVisibility.foreground = true
        store.startPolling()
        store.resumeAlarmIfNeeded()
    }

    override fun onStop() {
        super.onStop()
        AppVisibility.foreground = false
        store.stopPolling()
        store.publishWidget()
    }
}
