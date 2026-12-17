package com.vladislav.carcontrol.ui.settings

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.vladislav.carcontrol.notify.Notifier
import com.vladislav.carcontrol.notify.StarlineNotificationListener
import com.vladislav.carcontrol.ui.components.Group
import com.vladislav.carcontrol.ui.components.RowDivider
import com.vladislav.carcontrol.ui.components.SecondaryButton
import com.vladislav.carcontrol.ui.theme.Theme
import com.vladislav.carcontrol.ui.theme.ensureContrast
import com.vladislav.carcontrol.widget.CarWidgetMediumReceiver

/** Счётчик «вернулись в приложение» — чтобы перечитать разрешения после системных настроек. */
@Composable
fun rememberResumeTick(): Int {
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o) }
    }
    return tick
}

/** Системные экраны, нужные для настройки (с запасными вариантами — на разных прошивках есть не всё). */
object SystemScreens {
    private fun tryStart(ctx: Context, vararg intents: Intent): Boolean {
        for (i in intents) if (runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return true
        return false
    }

    fun appDetails(ctx: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    /** Переключатель доступа к уведомлениям именно для этого приложения (Android 11+), иначе общий список. */
    fun openListenerAccess(ctx: Context): Boolean {
        val list = mutableListOf<Intent>()
        if (Build.VERSION.SDK_INT >= 30) list += Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(ctx, StarlineNotificationListener::class.java).flattenToString())
        list += Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        list += appDetails(ctx)
        return tryStart(ctx, *list.toTypedArray())
    }

    /** «О приложении» — там «⋮ → Разрешить ограниченные настройки», автозапуск и контроль активности. */
    fun openAppInfo(ctx: Context) = tryStart(ctx, appDetails(ctx))

    /** Автозапуск в HyperOS/MIUI; если такого экрана нет — «О приложении». */
    fun openAutostart(ctx: Context) = tryStart(ctx,
        Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
        appDetails(ctx))

    /** Настройки уведомлений приложения (когда системный запрос больше не показывается). */
    fun openAppNotifications(ctx: Context) = tryStart(ctx,
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName),
        appDetails(ctx))
}

@Composable
private fun Step(n: Int, title: String, done: Boolean, text: String? = null, action: String? = null, onAction: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (done) Icon(Icons.Rounded.CheckCircle, "Готово", tint = ensureContrast(Theme.accent, Theme.card, 3f), modifier = Modifier.size(28.dp))
            else Box(Modifier.size(28.dp).clip(CircleShape).background(Theme.accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Text(if (n > 0) "$n" else "!", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Theme.accentText)
            }
            Spacer(Modifier.width(12.dp))
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Theme.textPrimary, lineHeight = 22.sp,
                modifier = Modifier.weight(1f).semantics { heading() })
        }
        if (text != null) Text(text, fontSize = 15.sp, color = Theme.textSecondary, lineHeight = 20.sp, modifier = Modifier.padding(start = 40.dp))
        if (action != null && onAction != null && !done) Box(Modifier.padding(start = 40.dp)) {
            SecondaryButton(action, color = Theme.accentText, onClick = onAction)
        }
    }
}

/**
 * Пошаговая настройка уведомлений: доступ к уведомлениям StarLine 2 (с подсказкой про «ограниченные настройки» HyperOS),
 * разрешение показывать уведомления, автозапуск. [listenerOn]/[canPostOverride] — для тестов.
 */
@Composable
fun NotificationSetupGuide(listenerOn: Boolean? = null, canPostOverride: Boolean? = null, starlinePkg: String? = "") {
    val ctx = LocalContext.current
    val tick = rememberResumeTick()
    val access = listenerOn ?: remember(tick) { Notifier.listenerEnabled(ctx) }
    var canPost by remember(tick) { mutableStateOf(canPostOverride ?: Notifier.canPost(ctx)) }
    var asked by remember { mutableIntStateOf(0) }
    val starline = if (starlinePkg == "") remember(tick) { Notifier.installedStarline(ctx) } else starlinePkg
    val askPost = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        canPost = ok
        // Android больше не показывает запрос после двух отказов — тогда сразу открываем настройки
        if (!ok && asked >= 1) SystemScreens.openAppNotifications(ctx)
        asked++
    }

    Group("Настройка уведомлений",
        "Так телефон сообщит о тревоге, даже когда приложение закрыто.") {
        if (starline == null) {
            Step(0, "Установите StarLine 2", false,
                "Уведомления о событиях приходят от приложения StarLine 2. Установите его из магазина и войдите в тот же аккаунт.")
            RowDivider()
        }
        Step(1, "Разрешите читать уведомления StarLine 2", access,
            if (access) null else "Нажмите кнопку и включите переключатель «Octavia».",
            "Открыть настройку") { SystemScreens.openListenerAccess(ctx) }
        if (!access) {
            RowDivider()
            Step(2, "Если переключатель серый", false,
                "Так бывает на Xiaomi: «Ограниченная настройка». Откройте «О приложении», нажмите ⋮ (три точки вверху справа) " +
                    "→ «Разрешить ограниченные настройки», подтвердите и вернитесь к шагу 1.",
                "Открыть «О приложении»") { SystemScreens.openAppInfo(ctx) }
        }
        RowDivider()
        Step(3, "Разрешите показывать уведомления", canPost, if (canPost) null else "Без этого тревоги не будет видно на экране.",
            "Разрешить") {
            if (Build.VERSION.SDK_INT >= 33 && asked < 2) askPost.launch(Manifest.permission.POST_NOTIFICATIONS)
            else SystemScreens.openAppNotifications(ctx)
        }
        RowDivider()
        Step(4, "Не давайте телефону усыплять приложение", false,
            "В «О приложении» включите «Автозапуск», а в «Контроль активности» выберите «Нет ограничений».",
            "Открыть автозапуск") { SystemScreens.openAutostart(ctx) }
    }
}

/** Добавить виджет на рабочий стол: запрос системы, если она умеет, иначе — как сделать руками. */
@Composable
fun WidgetAddCard(supportedOverride: Boolean? = null) {
    val ctx = LocalContext.current
    val supported = supportedOverride ?: remember {
        Build.VERSION.SDK_INT >= 26 && runCatching { AppWidgetManager.getInstance(ctx).isRequestPinAppWidgetSupported }.getOrDefault(false)
    }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (supported) "Виджет покажет охрану, температуру и аккумулятор прямо на рабочем столе."
            else "Долго нажмите на пустое место рабочего стола → «Виджеты» → найдите «Octavia» и перетащите на экран.",
            fontSize = 15.sp, color = Theme.textSecondary, lineHeight = 20.sp)
        if (supported) SecondaryButton("Добавить виджет на экран", color = Theme.accentText) {
            runCatching {
                if (Build.VERSION.SDK_INT >= 26) AppWidgetManager.getInstance(ctx)
                    .requestPinAppWidget(ComponentName(ctx, CarWidgetMediumReceiver::class.java), null, null)
            }
        }
    }
}
