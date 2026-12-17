package com.vladislav.carcontrol.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.core.Feedback
import com.vladislav.carcontrol.data.CarState
import com.vladislav.carcontrol.ui.components.AppBackground
import com.vladislav.carcontrol.ui.components.AppSwitch
import com.vladislav.carcontrol.ui.components.Group
import com.vladislav.carcontrol.ui.components.PrimaryButton
import com.vladislav.carcontrol.ui.components.RowDivider
import com.vladislav.carcontrol.ui.components.SecondaryButton
import com.vladislav.carcontrol.ui.components.SwitchRow
import com.vladislav.carcontrol.ui.components.pressable
import com.vladislav.carcontrol.ui.home.CarAction
import com.vladislav.carcontrol.ui.home.CarArt
import com.vladislav.carcontrol.ui.home.CarRenders
import com.vladislav.carcontrol.ui.home.HomeLayout
import com.vladislav.carcontrol.ui.settings.AccentPicker
import com.vladislav.carcontrol.ui.theme.Theme
import com.vladislav.carcontrol.ui.theme.ThemeMode
import com.vladislav.carcontrol.ui.design.DesignPicker
import com.vladislav.carcontrol.ui.design.DesignPreview
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.clipToBounds
import com.vladislav.carcontrol.ui.theme.ThemeStore
import com.vladislav.carcontrol.ui.theme.Tokens
import com.vladislav.carcontrol.ui.theme.buildTokens
import com.vladislav.carcontrol.ui.theme.ensureContrast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/**
 * Первая настройка: 1) тема и дизайн, 2) уведомления (пошагово, с подсказками для Xiaomi), 3) виджет, 4) отпечаток.
 * Всё применяется сразу и меняется потом в настройках. «Пропустить» сохраняет то, что уже выбрано.
 */
@Composable
fun OnboardingScreen(store: CarStore, photo: Bitmap?, initialStep: Int = 0, listenerOn: Boolean? = null) {
    var step by rememberSaveable { mutableIntStateOf(initialStep) }
    val last = 3
    BackHandler(step > 0) { step-- }
    AppBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // прогресс + «Пропустить»
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "Шаг ${step + 1} из ${last + 1}" },
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(last + 1) { i ->
                        val w by animateDpAsState(if (i == step) 26.dp else 8.dp, label = "dot")
                        Box(Modifier.size(width = w, height = 8.dp).clip(CircleShape)
                            .background(if (i <= step) Theme.accent else Theme.track))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("${step + 1} из ${last + 1}", fontSize = 14.sp, color = Theme.textSecondary)
                }
                // ничего не сбрасывает: выбранные тема и дизайн остаются
                Box(Modifier.heightIn(min = 48.dp).pressable { Onboarding.finish() }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    Text("Пропустить", fontSize = 16.sp, color = Theme.textSecondary)
                }
            }
            AnimatedContent(step, Modifier.weight(1f), transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, label = "step") { st ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    when (st) {
                        0 -> StepLook(store, photo)
                        1 -> StepNotifications(listenerOn)
                        2 -> StepWidget()
                        else -> StepAuth()
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (step > 0) SecondaryButton("Назад", Modifier.weight(1f)) { step-- }
                PrimaryButton(if (step == last) "Готово" else "Далее", Modifier.weight(1f)) {
                    if (step == last) Onboarding.finish() else step++
                }
            }
        }
    }
}

@Composable
private fun StepTitle(title: String, subtitle: String) {
    Column(Modifier.padding(top = 6.dp, bottom = 2.dp)) {
        Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Theme.textPrimary, lineHeight = 34.sp,
            modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(6.dp))
        Text(subtitle, fontSize = 16.sp, color = Theme.textSecondary, lineHeight = 21.sp)
    }
}

// ── Шаг 1: тема и дизайн ──

@Composable
private fun StepLook(store: CarStore, photo: Bitmap?) {
    StepTitle("Оформление", "Выберите тему и вид главного экрана. Всё можно сменить в настройках.")
    val d = ThemeStore.design
    if (d.singleMode) Text("Дизайн «${d.title}» — только ${if (d.supportsLight) "светлый" else "тёмный"}.",
        fontSize = 14.sp, color = ensureContrast(Theme.warning, Theme.background))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ThemeMode.entries.forEach { m ->
            val sel = ThemeStore.mode == m
            Column(Modifier.weight(1f).selectable(sel, role = Role.RadioButton) { Feedback.tap(); ThemeStore.chooseMode(m) },
                horizontalAlignment = Alignment.CenterHorizontally) {
                val border by animateColorAsState(if (sel) Theme.accent else Theme.separator, label = "b")
                Box(Modifier.fillMaxWidth().aspectRatio(0.6f).clip(RoundedCornerShape(18.dp))
                    .border(if (sel) 2.5.dp else 1.dp, border, RoundedCornerShape(18.dp))) {
                    when (m) {
                        ThemeMode.DARK -> DesignPreview(d, store, photo, Modifier.fillMaxSize(), light = false)
                        ThemeMode.LIGHT -> DesignPreview(d, store, photo, Modifier.fillMaxSize(), light = true)
                        // «как в системе»: половина тёмная, половина светлая
                        ThemeMode.SYSTEM -> BoxWithConstraints(Modifier.fillMaxSize()) {
                            val full = maxWidth
                            Row(Modifier.fillMaxSize()) {
                                Box(Modifier.weight(1f).fillMaxSize().clipToBounds()) {
                                    DesignPreview(d, store, photo, Modifier.requiredWidth(full).fillMaxHeight().align(Alignment.CenterStart), light = false)
                                }
                                Box(Modifier.weight(1f).fillMaxSize().clipToBounds()) {
                                    DesignPreview(d, store, photo, Modifier.requiredWidth(full).fillMaxHeight().align(Alignment.CenterEnd), light = true)
                                }
                            }
                        }
                    }
                    if (sel) Icon(Icons.Rounded.CheckCircle, null, tint = Theme.accent,
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(CircleShape).background(Theme.onAccent))
                }
                Spacer(Modifier.height(8.dp))
                Text(m.title, fontSize = 15.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (sel) Theme.textPrimary else Theme.textSecondary, textAlign = TextAlign.Center)
            }
        }
    }
    Text("Вид главного экрана — листайте", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Theme.textPrimary,
        modifier = Modifier.padding(top = 6.dp))
    DesignPicker(store, photo)
    Group {
        if (d == com.vladislav.carcontrol.ui.theme.DesignStyle.GRAPHITE) {
            SwitchRow("Стеклянные карточки", ThemeStore.glassCards, Icons.Rounded.Layers) { ThemeStore.chooseGlass(it) }
            RowDivider()
        }
        if (d.accents.isNotEmpty()) {
            Text("Цвет акцента", fontSize = 16.sp, color = Theme.textPrimary, modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 12.dp))
            AccentPicker(Theme.accent, d.accents, hue = d != com.vladislav.carcontrol.ui.theme.DesignStyle.SPORT) { ThemeStore.chooseAccent(it) }
        } else Text("У этого дизайна свои фиксированные цвета.", fontSize = 14.sp, color = Theme.textSecondary, modifier = Modifier.padding(16.dp))
    }
}

// ── Шаг 2: уведомления ──

@Composable
private fun StepNotifications(listenerOn: Boolean?) {
    StepTitle("Уведомления о тревоге", "Чтобы телефон сразу сообщил, если с машиной что-то случится. Займёт пару минут.")
    com.vladislav.carcontrol.ui.settings.NotificationSetupGuide(listenerOn, canPostOverride = if (listenerOn != null) false else null,
        starlinePkg = if (listenerOn != null) "ru.starlinex.app" else "")
}

// ── Шаг 3: виджет ──

@Composable
private fun StepWidget() {
    StepTitle("Виджет на рабочий стол", "Охрана, температура и аккумулятор — без открытия приложения. Можно пропустить.")
    Image(painterResource(com.vladislav.carcontrol.R.drawable.widget_preview_car_widget_medium), null,
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)), contentScale = ContentScale.FillWidth)
    Group { com.vladislav.carcontrol.ui.settings.WidgetAddCard() }
}

// ── Шаг 4: подтверждение команд ──

@Composable
private fun StepAuth() {
    StepTitle("Подтверждение команд", "Перед какими командами спрашивать отпечаток или пароль телефона.")
    com.vladislav.carcontrol.ui.settings.AuthToggles(authAvailableOverride, header = null)
}

/** Для рендер-тестов: подставить «есть ли отпечаток» (null — спросить телефон). */
internal var authAvailableOverride: Boolean? = null
