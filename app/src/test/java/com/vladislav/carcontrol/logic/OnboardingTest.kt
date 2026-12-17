package com.vladislav.carcontrol.logic

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.vladislav.carcontrol.Services
import com.vladislav.carcontrol.ui.AppRoot
import com.vladislav.carcontrol.ui.Onboarding
import com.vladislav.carcontrol.ui.theme.AppTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w393dp-h852dp-port-xhdpi")
class OnboardingTest {
    @get:Rule val rule = createComposeRule()

    @Test fun shownOnceThenNeverAgain() {
        Services.init(ApplicationProvider.getApplicationContext())
        val store = Services.store
        store.startDemo()                                   // вошли (демо — без сети)
        assertFalse("свежая установка — настройка не пройдена", Onboarding.done)
        rule.setContent { AppTheme { AppRoot(store) { true } } }
        rule.onNodeWithText("Оформление").assertIsDisplayed()
        rule.onNodeWithText("Далее").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Уведомления о тревоге").assertIsDisplayed()
        rule.onNodeWithText("Далее").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Виджет на рабочий стол").assertIsDisplayed()
        rule.onNodeWithText("Далее").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Подтверждение команд").assertIsDisplayed()
        rule.onNodeWithText("Готово").performClick(); rule.waitForIdle()
        assertTrue(Onboarding.done)
        rule.onNodeWithText("Изменить кнопки").assertExists()
        // перезапуск: флаг читается из настроек — второй раз не показываем
        Onboarding.init(Services.prefs)
        assertTrue(Onboarding.done)
        assertTrue(Services.prefs.getBoolean(Onboarding.KEY, false))
        // «Пройти настройку заново» из настроек
        Onboarding.restart(); rule.waitForIdle()
        rule.onNodeWithText("Оформление").assertIsDisplayed()
    }

    /** «Пропустить» не сбрасывает уже выбранные дизайн и тему (раньше ставил «Графит»). */
    @Test fun skipKeepsChosenDesign() {
        Services.init(ApplicationProvider.getApplicationContext())
        val store = Services.store
        store.startDemo()
        com.vladislav.carcontrol.ui.theme.ThemeStore.chooseDesign(com.vladislav.carcontrol.ui.theme.DesignStyle.BENTO)
        com.vladislav.carcontrol.ui.theme.ThemeStore.chooseMode(com.vladislav.carcontrol.ui.theme.ThemeMode.LIGHT)
        com.vladislav.carcontrol.ui.theme.ThemeStore.chooseGlass(false)
        rule.setContent { AppTheme { AppRoot(store) { true } } }
        rule.onNodeWithText("Далее").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Пропустить").performClick(); rule.waitForIdle()
        assertTrue(Onboarding.done)
        assertEquals(com.vladislav.carcontrol.ui.theme.DesignStyle.BENTO, com.vladislav.carcontrol.ui.theme.ThemeStore.design)
        assertEquals(com.vladislav.carcontrol.ui.theme.ThemeMode.LIGHT, com.vladislav.carcontrol.ui.theme.ThemeStore.mode)
        assertFalse(com.vladislav.carcontrol.ui.theme.ThemeStore.glassCards)
    }
}
