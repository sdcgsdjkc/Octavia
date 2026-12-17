package com.vladislav.carcontrol.ui.settings

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.BuildConfig
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.core.Feedback
import com.vladislav.carcontrol.data.CarPhotoStore
import com.vladislav.carcontrol.data.CarState
import com.vladislav.carcontrol.data.Credentials
import com.vladislav.carcontrol.ui.components.AppTextField
import com.vladislav.carcontrol.ui.components.Group
import com.vladislav.carcontrol.ui.components.PrimaryButton
import com.vladislav.carcontrol.ui.components.RowDivider
import com.vladislav.carcontrol.ui.components.ScrollScreen
import com.vladislav.carcontrol.ui.components.SecondaryButton
import com.vladislav.carcontrol.ui.components.SwitchRow
import com.vladislav.carcontrol.ui.components.ValueRow
import com.vladislav.carcontrol.ui.home.CarArt
import com.vladislav.carcontrol.ui.theme.Palette
import com.vladislav.carcontrol.ui.theme.Theme
import com.vladislav.carcontrol.ui.theme.ThemePreset
import com.vladislav.carcontrol.ui.theme.ThemeStore
import com.vladislav.carcontrol.ui.Route
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Image
import com.vladislav.carcontrol.ui.theme.ThemeMode
import com.vladislav.carcontrol.ui.theme.ensureContrast
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Корень «Настройки»: короткий список групп, каждая открывает свой экран. */
@Composable
fun SettingsScreen(store: CarStore, photo: Bitmap?, onBack: () -> Unit, open: (Route) -> Unit = {},
                   listenerOn: Boolean? = null) {
    val ctx = LocalContext.current
    val d = ThemeStore.design
    val mode = when { d.singleMode -> if (d.supportsLight) "светлая" else "тёмная"; else -> ThemeStore.mode.title.lowercase() }
    val buttons = com.vladislav.carcontrol.ui.home.HomeLayout.visible(store.state).size
    val access = listenerOn ?: remember { com.vladislav.carcontrol.notify.Notifier.listenerEnabled(ctx) }
    val notifSub = when {
        !access -> "Нет доступа"
        !com.vladislav.carcontrol.notify.NotifSettings.enabled -> "Выключены"
        else -> "Включены · ${com.vladislav.carcontrol.notify.NotifSettings.kinds.count { it.value }} ${plural(com.vladislav.carcontrol.notify.NotifSettings.kinds.count { it.value }, "тип", "типа", "типов")}"
    }
    ScrollScreen("Настройки", onBack) {
        Spacer(Modifier.height(4.dp))
        Group {
            SettingsLink(Icons.Rounded.Palette, Color(0xFF8E7CFF), "Оформление", "${d.title} · $mode") { open(Route.S_APPEARANCE) }
            RowDivider(64.dp)
            SettingsLink(Icons.Rounded.Tune, Color(0xFFFF9A3C), "Кнопки на главном", "$buttons ${plural(buttons, "кнопка", "кнопки", "кнопок")}") { open(Route.ACTIONS) }
            RowDivider(64.dp)
            SettingsLink(Icons.Rounded.Notifications, Color(0xFFFF5C54), "Уведомления", notifSub) { open(Route.S_NOTIF) }
            RowDivider(64.dp)
            SettingsLink(Icons.Rounded.VolumeUp, Color(0xFFFF5C9A), "Звук и вибрация",
                "Звук ${if (Feedback.soundsOn) "вкл" else "выкл"} · вибрация ${if (Feedback.hapticsOn) "вкл" else "выкл"}") { open(Route.S_SOUND) }
        }
        Spacer(Modifier.height(10.dp))
        Group {
            SettingsLink(Icons.Rounded.DirectionsCar, Color(0xFF3D8BFF), "Машина", store.state.name) { open(Route.S_CAR) }
            RowDivider(64.dp)
            SettingsLink(Icons.Rounded.Fingerprint, Color(0xFF34C759), "Безопасность",
                com.vladislav.carcontrol.data.AuthPrefs.askedCount.let { n -> if (n == 0) "Без отпечатка" else "Отпечаток: $n ${plural(n, "команда", "команды", "команд")}" }) { open(Route.S_SECURITY) }
            RowDivider(64.dp)
            SettingsLink(Icons.Rounded.AccountCircle, Color(0xFF2DD4BF), "Аккаунт StarLine",
                if (store.demo) "Демо-режим" else maskLogin(store.credentials.login)) { open(Route.S_ACCOUNT) }
            RowDivider(64.dp)
            SettingsLink(Icons.Rounded.Info, Color(0xFF8E8E93), "О приложении", "Версия ${BuildConfig.VERSION_NAME}") { open(Route.S_ABOUT) }
        }
    }
}

/** Строка корня настроек: значок в цветном квадрате, название, текущее значение, шеврон. */
@Composable
private fun SettingsLink(icon: ImageVector, hue: Color, title: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { Feedback.tap(); onClick() }.padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically) {
        val bg = hue.copy(alpha = if (Theme.isLight) 0.16f else 0.22f)
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(bg), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = ensureContrast(hue, Theme.card, 3f), modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Theme.textPrimary, maxLines = 1)
            Text(value, fontSize = 14.sp, color = Theme.textSecondary, lineHeight = 18.sp)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = Theme.iconMuted)
    }
}

/** «Обновление: каждые 10 с» / «каждые 5 мин» / «только вручную». */
fun pollText(ms: Long?): String = when {
    ms == null -> "Обновление: только вручную — потяните экран вниз"
    ms % 60_000 == 0L -> "Обновление: каждые ${ms / 60_000} мин"
    else -> "Обновление: каждые ${ms / 1000} с"
}

fun plural(n: Int, one: String, few: String, many: String): String {
    val m10 = n % 10; val m100 = n % 100
    return when { m10 == 1 && m100 != 11 -> one; m10 in 2..4 && m100 !in 12..14 -> few; else -> many }
}

/** «+7 777 *** 36 66» для телефона, «ab***@mail.ru» для почты. */
fun maskLogin(login: String): String {
    if (login.isBlank()) return "не задан"
    if ('@' in login) {
        val (u, dom) = login.split('@', limit = 2)
        return u.take(2) + "***@" + dom
    }
    val digits = login.filter { it.isDigit() }
    if (digits.length >= 10) {
        val cc = digits.dropLast(10).ifEmpty { "7" }
        val n = digits.takeLast(10)
        return "+$cc ${n.substring(0, 3)} *** ${n.substring(6, 8)} ${n.substring(8, 10)}"
    }
    return login.take(2) + "***"
}

// ── Оформление ──

@Composable
fun AppearanceSettings(store: CarStore, photo: Bitmap?, onBack: () -> Unit, onOnboarding: () -> Unit, expandColor: Boolean = false) {
    var showColor by remember { mutableStateOf(expandColor) }
    ScrollScreen("Оформление", onBack) {
        val design = ThemeStore.design
        Group("Тема") {
            ModeSelector(enabled = !design.singleMode)
            if (design.singleMode) Text("Этот дизайн только ${if (design.supportsLight) "светлый" else "тёмный"}", fontSize = 14.sp,
                color = Theme.textTertiary, modifier = Modifier.padding(start = 16.dp, bottom = 12.dp))
        }
        Group("Виджет на рабочем столе") {
            Row(Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(14.dp)).background(Theme.track).padding(4.dp)) {
                com.vladislav.carcontrol.widget.WidgetTheme.entries.forEach { t ->
                    val sel = ThemeStore.widgetTheme == t
                    val wctx = LocalContext.current
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).then(if (sel) Modifier.background(Theme.card) else Modifier)
                        .clickable { Feedback.tap(); ThemeStore.chooseWidgetTheme(t)
                            kotlinx.coroutines.MainScope().launch { runCatching { com.vladislav.carcontrol.widget.updateCarWidgets(wctx) } } }
                        .padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
                        com.vladislav.carcontrol.ui.components.FitText(t.title, 14.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (sel) Theme.textPrimary else Theme.textSecondary, maxLines = 2,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
        Group { WidgetAddCard() }
        LauncherNameGroup()
        Group("Дизайн", "Листайте превью — выбор применяется сразу.") {
            Column(Modifier.padding(vertical = 14.dp)) { com.vladislav.carcontrol.ui.design.DesignPicker(store, photo) }
        }
        Group(null, "Акцент — цвет кнопок и свечения. Тревога, открытые двери и «не на связи» всегда своими цветами.") {
            if (design.accents.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().clickable { Feedback.tap(); showColor = !showColor }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, null, tint = Theme.accentText, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Цвет акцента", fontSize = 16.sp, color = Theme.textPrimary, modifier = Modifier.weight(1f))
                    Box(Modifier.size(26.dp).clip(CircleShape).background(Theme.accent).border(1.dp, Theme.textPrimary.copy(alpha = 0.25f), CircleShape))
                }
                AnimatedVisibility(showColor) {
                    AccentPicker(Theme.accent, design.accents, hue = design != com.vladislav.carcontrol.ui.theme.DesignStyle.SPORT) { ThemeStore.chooseAccent(it) }
                }
                if (ThemeStore.customAccent != null) {
                    RowDivider()
                    ValueRow("Вернуть цвет дизайна", "", onClick = { ThemeStore.chooseAccent(null) })
                }
                RowDivider()
            }
            if (design == com.vladislav.carcontrol.ui.theme.DesignStyle.GRAPHITE) {
                SwitchRow("Стеклянные карточки", ThemeStore.glassCards, Icons.Rounded.Layers) { ThemeStore.chooseGlass(it) }
                RowDivider()
            }
            ValueRow("Пройти настройку заново", "", icon = Icons.Rounded.Tune, onClick = onOnboarding)
        }
    }
}

// ── Уведомления ──

@Composable
fun NotificationSettings(store: CarStore, onBack: () -> Unit, onOpenLog: () -> Unit, listenerOn: Boolean? = null, starlinePkg: String? = "") {
    ScrollScreen("Уведомления", onBack) { NotificationsSection(store.state.name, listenerOn, starlinePkg, onOpenLog = onOpenLog) }
}

@Composable
fun NotifLogScreen(onBack: () -> Unit) {
    var open by remember { mutableStateOf(true) }
    ScrollScreen("Журнал уведомлений", onBack) { NotifLogGroup(open) { open = it } }
}

// ── Звук и вибрация ──

@Composable
fun SoundSettings(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    ScrollScreen("Звук и вибрация", onBack) {
        Group(null, "Звуки молчат в беззвучном режиме телефона и не прерывают музыку.") {
            SwitchRow("Звуки", Feedback.soundsOn, Icons.Rounded.VolumeUp) { Feedback.setSounds(it); if (it) Feedback.play(Feedback.Sound.CHIRP2) }
            RowDivider()
            SwitchRow("Вибрация", Feedback.hapticsOn, Icons.Rounded.Vibration) { Feedback.setHaptics(it); if (it) Feedback.impact() }
        }
        Group("Прослушать") {
            Spacer(Modifier.height(14.dp))
            SoundChips { s -> if (s == null) Feedback.previewAlarm() else Feedback.play(s) }
            // ушли с экрана — прослушивание сирены сразу замолкает
            DisposableEffect(Unit) { onDispose { Feedback.stopPreview() } }
        }
    }
}

// ── Машина ──

@Composable
fun CarSettings(store: CarStore, photo: Bitmap?, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(store.customName) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && CarPhotoStore.save(ctx, uri)) store.photoChanged()
    }
    ScrollScreen("Машина", { if (name.trim() != store.customName) store.updateCustomName(name); onBack() }) {
        Group("Название") {
            Column(Modifier.padding(16.dp)) {
                AppTextField(name, { name = it }, "", placeholder = com.vladislav.carcontrol.data.LauncherName.selected.label)
                if (name.trim() != store.customName) {
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton("Сохранить название") { store.updateCustomName(name) }
                }
            }
        }
        if (store.devices.size > 1) Group("Устройство") {
            store.devices.forEachIndexed { i, d ->
                if (i > 0) RowDivider()
                ValueRow(d.name, if (d.deviceId == store.state.deviceId) "✓" else "", Theme.accentText) { store.selectDevice(d.deviceId) }
            }
        }
        ThresholdsGroup(store.state.simBalance?.substringAfter(' ', "₸")?.ifBlank { "₸" } ?: "₸")
        Group("Картинка", "Своё фото заменит картинку на главном экране и в виджете. Лучше PNG с прозрачным фоном.") {
            Box(Modifier.fillMaxWidth().height(150.dp).padding(12.dp), contentAlignment = Alignment.Center) {
                val renders = remember { com.vladislav.carcontrol.ui.home.CarRenders.resolve(ctx) }
                when {
                    photo != null -> Image(photo.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    renders.hasRenders -> Image(androidx.compose.ui.res.painterResource(renders.front), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    else -> Canvas(Modifier.fillMaxSize()) { drawContext.canvas.nativeCanvas.let { CarArt.draw(it, size.width, size.height, false) } }
                }
            }
            RowDivider()
            ValueRow(if (photo == null) "Выбрать своё фото" else "Заменить фото", "", icon = Icons.Rounded.Image, onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            })
            if (photo != null) {
                RowDivider()
                ValueRow("Вернуть встроенную картинку", "", onClick = { CarPhotoStore.remove(ctx); store.photoChanged() })
            }
        }
    }
}

/** «Пороги предупреждений»: ниже — значение красное и со значком ⚠. */
@Composable
private fun ThresholdsGroup(currency: String) {
    Group("Пороги предупреждений", "Ниже порога показание становится красным. Баланс также краснеет, если StarLine сам пометил его малым. " +
        "Аккумулятор: двигатель заглушен — красный ниже 12,0 В, жёлтый до 12,3 В; работает — жёлтый ниже 13,0 В.") {
        Stepper("Топливо меньше", "${com.vladislav.carcontrol.data.Thresholds.fuelLitres} л", {
            com.vladislav.carcontrol.data.Thresholds.changeFuel(com.vladislav.carcontrol.data.Thresholds.fuelLitres - 1) }) {
            com.vladislav.carcontrol.data.Thresholds.changeFuel(com.vladislav.carcontrol.data.Thresholds.fuelLitres + 1) }
        RowDivider()
        Stepper("Баланс сигнализации меньше", "${com.vladislav.carcontrol.data.Thresholds.balance} $currency", {
            com.vladislav.carcontrol.data.Thresholds.changeBalance(com.vladislav.carcontrol.data.Thresholds.balance - 50) }) {
            com.vladislav.carcontrol.data.Thresholds.changeBalance(com.vladislav.carcontrol.data.Thresholds.balance + 50) }
    }
}

@Composable
private fun Stepper(title: String, value: String, minus: () -> Unit, plus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 16.sp, color = Theme.textPrimary, modifier = Modifier.weight(1f))
        StepBtn("−", minus)
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Theme.textPrimary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.width(84.dp))
        StepBtn("+", plus)
    }
}

@Composable
private fun StepBtn(label: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable { Feedback.tap(); onClick() }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(Theme.track), contentAlignment = Alignment.Center) {
            Text(label, fontSize = 20.sp, color = Theme.accentText, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ── Безопасность ──

@Composable
fun SecuritySettings(store: CarStore, onBack: () -> Unit, available: Boolean? = null) {
    ScrollScreen("Безопасность", onBack) { AuthToggles(available) }
}

// ── Аккаунт ──

@Composable
fun AccountSettings(store: CarStore, onBack: () -> Unit, expand: Boolean = false) {
    var edit by remember { mutableStateOf(expand) }
    var showApp by remember { mutableStateOf(false) }
    var creds by remember { mutableStateOf(store.credentials.copy(password = "")) }
    ScrollScreen("Аккаунт StarLine", onBack) {
        Group(null, "Пароль хранится зашифрованным только на этом телефоне.") {
            ValueRow("Логин", if (store.demo) "демо-режим" else maskLogin(store.credentials.login))
            RowDivider()
            Row(Modifier.fillMaxWidth().clickable { edit = !edit }.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Изменить данные входа", fontSize = 16.sp, color = Theme.accentText, modifier = Modifier.weight(1f))
                Icon(if (edit) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = Theme.iconMuted)
            }
            AnimatedVisibility(edit) {
                Column {
                    CredentialsForm(creds, { creds = it }, store.signingIn, store.signInError, "Сохранить и войти", showAppFields = showApp) { store.signIn(creds) }
                    if (!showApp) Text("App ID и Secret · изменить", fontSize = 14.sp, color = Theme.textSecondary,
                        modifier = Modifier.clickable { showApp = true }.padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 4.dp))
                }
            }
        }
        val used = store.requests24h
        val limit = store.budget.dailyLimit
        Group("Обновление данных", "Данные обновляются, пока приложение открыто. Если запросов на сегодня осталось мало, — реже.") {
            Column(Modifier.padding(16.dp)) {
                Text("Запросов за сутки: $used из $limit", fontSize = 16.sp, color = Theme.textPrimary)
                Spacer(Modifier.height(10.dp))
                val frac = (used.toFloat() / limit).coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Theme.track)) {
                    Box(Modifier.fillMaxWidth(frac).height(6.dp).clip(CircleShape).background(if (frac > 0.85f) Theme.danger else Theme.accent))
                }
                Spacer(Modifier.height(10.dp))
                Text(pollText(store.currentPollIntervalMs), fontSize = 14.sp, color = Theme.textSecondary)
            }
        }
        Spacer(Modifier.height(6.dp))
        var askOut by remember { mutableStateOf(false) }
        SecondaryButton(if (store.demo) "Выйти из демо-режима" else "Выйти из StarLine", color = Theme.danger) {
            if (store.demo) store.signOut() else askOut = true
        }
        if (askOut) androidx.compose.material3.AlertDialog(onDismissRequest = { askOut = false },
            title = { Text("Выйти из StarLine?") },
            text = { Text("Чтобы снова управлять машиной, понадобится пароль StarLine.", fontSize = 16.sp) },
            dismissButton = { androidx.compose.material3.TextButton({ askOut = false }) { Text("Остаться", fontSize = 16.sp) } },
            confirmButton = { androidx.compose.material3.TextButton({ askOut = false; store.signOut() }) { Text("Выйти", fontSize = 16.sp, color = Theme.danger) } },
            containerColor = Theme.card, titleContentColor = Theme.textPrimary, textContentColor = Theme.textSecondary)
    }
}

// ── О приложении ──

@Composable
fun AboutSettings(onBack: () -> Unit) {
    ScrollScreen("О приложении", onBack) {
        Group {
            ValueRow("Версия", BuildConfig.VERSION_NAME)
            RowDivider()
            ValueRow("Сборка", BuildConfig.BUILD_DATE)
        }
        Text("Octavia — приложение для сигнализации StarLine. Данные идут напрямую в StarLine с вашего телефона.",
            fontSize = 14.sp, color = Theme.textTertiary, lineHeight = 19.sp, modifier = Modifier.padding(horizontal = 16.dp))
    }
}

/** Поля входа: общие для экрана входа и настроек. */
@Composable
fun CredentialsForm(c: Credentials, onChange: (Credentials) -> Unit, busy: Boolean, error: String?, button: String,
                    showAppFields: Boolean = true, onSubmit: () -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showAppFields) {
            AppTextField(c.appId, { onChange(c.copy(appId = it)) }, "App ID", placeholder = "Например, 12345",
                keyboard = androidx.compose.ui.text.input.KeyboardType.Number)
            AppTextField(c.appSecret, { onChange(c.copy(appSecret = it)) }, "App Secret", secret = true)
        }
        AppTextField(c.login, { onChange(c.copy(login = it)) }, "Логин StarLine", placeholder = "Телефон или e-mail",
            keyboard = androidx.compose.ui.text.input.KeyboardType.Email)
        AppTextField(c.password, { onChange(c.copy(password = it)) }, "Пароль", secret = true)
        if (error != null) Text(error, color = Theme.danger, fontSize = 14.sp, lineHeight = 19.sp)
        PrimaryButton(button, enabled = c.trimmed().isComplete, busy = busy, onClick = onSubmit)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoundChips(play: (Feedback.Sound?) -> Unit) {
    val items = listOf("Охрана — 1 чирп" to Feedback.Sound.CHIRP1, "Снятие — 2 чирпа" to Feedback.Sound.CHIRP2,
        "Найти машину" to Feedback.Sound.FIND, "Запуск двигателя" to Feedback.Sound.ENGINE, "Тревога (3 с)" to null)
    FlowRow(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (t, s) ->
            Text(t, fontSize = 14.sp, color = Theme.textPrimary, modifier = Modifier.clip(RoundedCornerShape(50))
                .background(Theme.cardRaised).clickable { play(s) }.padding(horizontal = 14.dp, vertical = 8.dp))
        }
    }
}

/** Превью темы: фон, карточка и точка акцента. */
@Composable
private fun PresetSwatch(preset: ThemePreset, selected: Boolean, onClick: () -> Unit) {
    val p: Palette = if (Theme.isLight) preset.light else preset.dark
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(Modifier.size(width = 92.dp, height = 70.dp).clip(RoundedCornerShape(14.dp)).background(p.background)
            .border(if (selected) 2.dp else 1.dp, if (selected) ensureContrast(p.accent, p.background, 3f) else Theme.textPrimary.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .padding(10.dp), contentAlignment = Alignment.BottomStart) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(6.dp)).background(p.card))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(p.accent))
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(4.dp)).background(p.cardRaised))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(preset.title, fontSize = 14.sp, color = if (selected) Theme.textPrimary else Theme.textSecondary)
    }
}

/** Простой выбор цвета: готовые оттенки + полоса тона. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccentPicker(current: Color, presets: List<Color> = defaultAccents, hue: Boolean = true, onPick: (Color) -> Unit) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            presets.forEach { c ->
                val sel = c == current
                Box(Modifier.size(48.dp).clip(CircleShape).clickable { Feedback.tap(); onPick(c) }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(c)
                        .border(if (sel) 3.dp else 0.dp, if (sel) Theme.textPrimary else Color.Transparent, CircleShape))
                }
            }
        }
        if (!hue) return@Column
        val hues = (0..360 step 30).map { Color.hsv(it.toFloat() % 360f, 0.68f, 1f) }
        @Suppress("NAME_SHADOWING") var hue by remember { mutableStateOf(hueOf(current)) }
        Box(Modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(15.dp)).background(Brush.horizontalGradient(hues))
            .pointerInput(Unit) {
                fun pick(x: Float) { hue = (x / size.width).coerceIn(0f, 1f) * 360f; onPick(Color.hsv(hue % 360f, 0.68f, 1f)) }
                detectTapGestures { pick(it.x) }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    hue = (change.position.x / size.width).coerceIn(0f, 1f) * 360f
                    onPick(Color.hsv(hue % 360f, 0.68f, 1f))
                }
            }) {
            Canvas(Modifier.fillMaxSize()) {
                val x = size.width * (hue / 360f)
                drawCircle(Color.White, 12.dp.toPx(), Offset(x.coerceIn(12.dp.toPx(), size.width - 12.dp.toPx()), size.height / 2), style = Stroke(3.dp.toPx()))
            }
        }
    }
}

private val defaultAccents = listOf(0xFFFFB450, 0xFFFF8A3D, 0xFFFF5C7A, 0xFFE879F9, 0xFFA78BFA, 0xFF3D8BFF, 0xFF38BDF8,
    0xFF2DD4BF, 0xFF5CD18F, 0xFFA3E635, 0xFFFDE047, 0xFFEBEBF0).map { Color(it) }

private fun hueOf(c: Color): Float {
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt(), hsv)
    return hsv[0]
}

/** Тёмная / Светлая / Как в системе — сегменты. */
@Composable
private fun ModeSelector(enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(14.dp)).background(Theme.track).padding(4.dp)
        .then(if (enabled) Modifier else Modifier.graphicsLayer { alpha = 0.45f })) {
        ThemeMode.entries.forEach { m ->
            val sel = ThemeStore.mode == m
            Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                .then(if (sel) Modifier.background(Theme.card) else Modifier)
                .selectable(sel, enabled = enabled, role = androidx.compose.ui.semantics.Role.RadioButton) { Feedback.tap(); ThemeStore.chooseMode(m) }
                .padding(vertical = 13.dp, horizontal = 4.dp), contentAlignment = Alignment.Center) {
                com.vladislav.carcontrol.ui.components.FitText(m.title, 14.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (sel) Theme.textPrimary else Theme.textSecondary, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}
