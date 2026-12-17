package com.vladislav.carcontrol.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.vladislav.carcontrol.core.Feedback
import com.vladislav.carcontrol.notify.NotifKind
import com.vladislav.carcontrol.notify.NotifLog
import com.vladislav.carcontrol.notify.NotifSettings
import com.vladislav.carcontrol.notify.Notifier
import com.vladislav.carcontrol.ui.Fmt
import com.vladislav.carcontrol.ui.components.Group
import com.vladislav.carcontrol.ui.components.RowDivider
import com.vladislav.carcontrol.ui.components.SecondaryButton
import com.vladislav.carcontrol.ui.components.SwitchRow
import com.vladislav.carcontrol.ui.components.ValueRow
import com.vladislav.carcontrol.ui.theme.Theme

/**
 * Настройки → «Уведомления»: доступ к уведомлениям, StarLine 2, виды событий, скрытие дублей, проверка, журнал.
 * [listenerOn]/[starlinePkg] можно подставить в тестах.
 */
@Composable
fun NotificationsSection(carName: String, listenerOn: Boolean? = null, starlinePkg: String? = "", expandLog: Boolean = false,
                         onOpenLog: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    // перечитываем доступ при возврате из системных настроек
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o) }
    }
    val access = listenerOn ?: remember(tick) { Notifier.listenerEnabled(ctx) }
    val starline = if (starlinePkg == "") remember(tick) { Notifier.installedStarline(ctx) } else starlinePkg
    var canPost by remember(tick) { mutableStateOf(Notifier.canPost(ctx)) }
    var showLog by remember { mutableStateOf(expandLog) }
    val askPost = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canPost = it }

    NotificationSetupGuide(listenerOn, canPostOverride = if (listenerOn != null) canPost else null, starlinePkg = starlinePkg)

    Group("Уведомления", "Уведомления приходят, даже когда приложение закрыто.") {
        SwitchRow("Уведомления о событиях", NotifSettings.enabled, Icons.Rounded.NotificationsActive) { on ->
            NotifSettings.changeEnabled(on)
            if (on && Build.VERSION.SDK_INT >= 33 && !canPost) askPost.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        RowDivider()
        SwitchRow("Убирать двойные уведомления", NotifSettings.hideStarline, Icons.Rounded.VisibilityOff,
            subtitle = "Если Octavia уже показала событие, уведомление StarLine 2 скрывается") { NotifSettings.changeHideStarline(it) }
        Column(Modifier.padding(16.dp)) {
            SecondaryButton("Проверить уведомление", color = Theme.accentText) {
                // только локальное уведомление, без запросов к StarLine
                val ok = Notifier.post(ctx, NotifKind.ARMED, carName, "Проверка: так будет выглядеть уведомление")
                if (!ok) { if (Build.VERSION.SDK_INT >= 33) askPost.launch(Manifest.permission.POST_NOTIFICATIONS) else SystemScreens.openAppNotifications(ctx) }
            }
        }
    }

    Group("О каких событиях сообщать") {
        NotifKind.entries.forEachIndexed { i, k ->
            if (i > 0) RowDivider()
            SwitchRow(k.title, NotifSettings.kinds[k] == true) { NotifSettings.setKind(k, it) }
        }
    }

    if (onOpenLog != null) {
        Group {
            Row(Modifier.fillMaxWidth().clickable { Feedback.tap(); onOpenLog() }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Журнал уведомлений StarLine", fontSize = 16.sp, color = Theme.textPrimary)
                    Text(if (NotifLog.entries.isEmpty()) "Пока пусто" else "Записей: ${NotifLog.entries.size}", fontSize = 14.sp, color = Theme.textTertiary)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = Theme.iconMuted)
            }
        }
    } else NotifLogGroup(showLog) { showLog = it }
}

/** Журнал последних уведомлений StarLine. */
@Composable
fun NotifLogGroup(expanded: Boolean, setExpanded: (Boolean) -> Unit) {
    val showLog = expanded
    Group("Журнал уведомлений StarLine", "Последние ${NotifLog.MAX} уведомлений StarLine — хранятся только на этом телефоне, " +
        "чтобы научить приложение новым текстам.") {
        Row(Modifier.fillMaxWidth().clickable { setExpanded(!showLog) }.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(if (NotifLog.entries.isEmpty()) "Пока пусто" else "Записей: ${NotifLog.entries.size}", fontSize = 16.sp,
                color = Theme.textPrimary, modifier = Modifier.weight(1f))
            Icon(if (showLog) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = Theme.iconMuted)
        }
        AnimatedVisibility(showLog && NotifLog.entries.isNotEmpty()) {
            Column {
                NotifLog.entries.forEach { e ->
                    RowDivider()
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text("${Fmt.dayMonthTime(e.time)} · ${e.pkg}", fontSize = 14.sp, color = Theme.textTertiary)
                        e.title?.let { Text(it, fontSize = 14.sp, color = Theme.textPrimary, fontWeight = FontWeight.Medium) }
                        e.text?.let { Text(it, fontSize = 14.sp, color = Theme.textSecondary, lineHeight = 18.sp) }
                    }
                }
                RowDivider()
                ValueRow("Очистить журнал", "", onClick = { NotifLog.clear() })
            }
        }
    }
}
