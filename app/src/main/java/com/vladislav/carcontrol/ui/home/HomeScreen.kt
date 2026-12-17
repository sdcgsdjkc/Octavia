package com.vladislav.carcontrol.ui.home

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.vladislav.carcontrol.core.CommandNote
import com.vladislav.carcontrol.notify.NotifSettings
import com.vladislav.carcontrol.notify.Notifier
import com.vladislav.carcontrol.ui.theme.ensureContrast
import kotlinx.coroutines.delay
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.CarCommand
import com.vladislav.carcontrol.data.CarEvent
import com.vladislav.carcontrol.ui.Fmt
import com.vladislav.carcontrol.ui.Route
import com.vladislav.carcontrol.ui.components.BottomSheetOverlay
import com.vladislav.carcontrol.ui.components.NumberStyle
import com.vladislav.carcontrol.ui.components.PrimaryButton
import com.vladislav.carcontrol.ui.components.SecondaryButton
import com.vladislav.carcontrol.ui.design.HomeDesign
import com.vladislav.carcontrol.ui.design.HomeModel
import com.vladislav.carcontrol.ui.theme.Theme

/**
 * Главный экран. Данные и действия общие (HomeModel), внешний вид — от выбранного дизайна (HomeDesign).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(store: CarStore, photo: Bitmap?, nav: (Route) -> Unit, send: (CarCommand) -> Unit,
               initialConfirm: CarCommand? = null, showMap: Boolean = true, listenerOn: Boolean? = null) {
    var confirm by remember { mutableStateOf(initialConfirm) }
    // где палец коснулся экрана в последний раз — окно подтверждения не должно оказаться кнопкой под ним
    var lastTouch by remember { mutableStateOf<Offset?>(null) }
    val pull = rememberPullToRefreshState()
    if (pull.isRefreshing) LaunchedEffect(Unit) { store.loadEvents(); store.refresh(manual = true); pull.endRefresh() }
    LaunchedEffect(store.state.deviceId) { store.loadEventsOnce() }
    val ctx = LocalContext.current
    // доступ к уведомлениям перечитываем при возвращении в приложение
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o) }
    }
    val access = listenerOn ?: remember(tick) { Notifier.listenerEnabled(ctx) }
    val notifMissing = !store.demo && NotifSettings.enabled && !access
    val model = HomeModel(store, photo, nav, { confirm = it }, ctx, Theme.tokens, preview = false, showMap = showMap, notifMissing = notifMissing)
    val design = HomeDesign.of(Theme.design)

    design.Background {
        Box(Modifier.fillMaxSize().nestedScroll(pull.nestedScrollConnection).pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                    e.changes.firstOrNull { it.pressed && !it.previousPressed }?.let { lastTouch = it.position }
                }
            }
        }) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
                    .padding(horizontal = design.horizontalPadding).padding(bottom = 96.dp),
            ) {
                design.Body(model)
                // демо: показать тревогу датчика удара при закрытых дверях
                if (store.demo) Column(Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Демо-сценарии", fontSize = 14.sp, color = Theme.textTertiary)
                    Row {
                        listOf("дверь" to { store.demoToggle("doors") }, "багажник" to { store.demoToggle("trunk") },
                            "капот" to { store.demoToggle("hood") }).forEach { (t, f) ->
                            Text(t, fontSize = 14.sp, color = Theme.accentText, modifier = Modifier.clickable { f() }.padding(12.dp))
                        }
                    }
                    Row {
                        Text("тревога: удар", fontSize = 14.sp, color = Theme.textSecondary, modifier = Modifier.clickable { store.demoShockAlarm() }.padding(12.dp))
                        Text("тревога: багажник", fontSize = 14.sp, color = Theme.textSecondary, modifier = Modifier.clickable { store.demoTrunkAlarm() }.padding(12.dp))
                    }
                }
            }
            PullToRefreshContainer(pull, Modifier.align(Alignment.TopCenter).statusBarsPadding(),
                containerColor = Theme.cardRaised, contentColor = Theme.accent)
            if (confirm == null) CommandNoteBar(store, Modifier.align(Alignment.BottomCenter))
        }
        ConfirmSheet(confirm, true, onDismiss = { confirm = null }, offline = !store.state.online && !store.demo,
            carName = store.state.name, touch = lastTouch) { c -> confirm = null; send(c) }
    }
}

/** Плашка хода и итога команды над нижним краем (не под жестовой панелью). Итог исчезает сам, ошибка — по нажатию. */
@Composable
fun CommandNoteBar(store: CarStore, modifier: Modifier = Modifier) {
    val n = store.commandNote ?: return
    LaunchedEffect(n.id) {
        when (n.kind) {
            CommandNote.Kind.OK, CommandNote.Kind.INFO -> { delay(6000); if (store.commandNote?.id == n.id) store.dismissNote() }
            CommandNote.Kind.ERROR -> { delay(15000); if (store.commandNote?.id == n.id) store.dismissNote() }
            CommandNote.Kind.PROGRESS -> Unit
        }
    }
    val (fg, icon) = when (n.kind) {
        CommandNote.Kind.ERROR -> Theme.danger to Icons.Rounded.ErrorOutline
        CommandNote.Kind.OK -> Theme.textPrimary to Icons.Rounded.CheckCircle
        else -> Theme.textPrimary to Icons.Rounded.Info
    }
    Row(modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp).fillMaxWidth()
        .clip(RoundedCornerShape(18.dp)).background(Theme.cardRaised).border(1.dp, if (n.kind == CommandNote.Kind.ERROR) Theme.danger else Theme.fieldBorder, RoundedCornerShape(18.dp))
        .clickable(onClickLabel = "Скрыть") { store.dismissNote() }
        .semantics { liveRegion = LiveRegionMode.Polite }
        .padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (n.kind == CommandNote.Kind.PROGRESS) CircularProgressIndicator(Modifier.size(22.dp), color = Theme.accent, strokeWidth = 2.dp)
        else Icon(icon, null, tint = if (n.kind == CommandNote.Kind.ERROR) Theme.danger else Theme.accentText, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Text(n.text, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = fg, modifier = Modifier.weight(1f), lineHeight = 22.sp)
    }
}

/** Живое уменьшенное превью дизайна (онбординг, настройки): настоящие компоненты, без нажатий и карты. */
@Composable
fun HomePreview(store: CarStore, photo: Bitmap?) {
    val ctx = LocalContext.current
    val model = HomeModel(store, photo, {}, {}, ctx, Theme.tokens, preview = true, showMap = false)
    val design = HomeDesign.of(Theme.design)
    design.Background {
        Column(Modifier.fillMaxSize().padding(horizontal = design.horizontalPadding).padding(top = 8.dp)) { design.Body(model) }
    }
}

/** Задержка после появления окна подтверждения, когда нажатия ещё не принимаются (защита от двойного нажатия). */
const val CONFIRM_GUARD_MS = 600L

// ── Подтверждение команды ──

/**
 * Окно подтверждения. Кнопка «да» — над кнопкой «нет». Если «да» оказалась бы под пальцем, которым открыли окно,
 * окно встаёт наверх экрана. Первые [CONFIRM_GUARD_MS] нажатия на «да» не принимаются.
 */
@Composable
fun ConfirmSheet(cmd: CarCommand?, requireAuth: Boolean, onDismiss: () -> Unit, offline: Boolean = false,
                 carName: String = com.vladislav.carcontrol.data.CarState.DEFAULT_NAME, touch: Offset? = null,
                 onConfirm: (CarCommand) -> Unit) {
    var top by remember(cmd) { mutableStateOf(false) }
    var placed by remember(cmd) { mutableStateOf(touch == null) }
    var ready by remember(cmd) { mutableStateOf(false) }
    LaunchedEffect(cmd) { if (cmd != null) { delay(CONFIRM_GUARD_MS); ready = true } }
    val margin = with(LocalDensity.current) { 32.dp.toPx() }
    BottomSheetOverlay(cmd != null, onDismiss, alignTop = top, hidden = !placed) {
        val c = cmd ?: return@BottomSheetOverlay
        Text(c.question(carName), fontSize = 21.sp, fontWeight = FontWeight.SemiBold, color = Theme.textPrimary, lineHeight = 26.sp,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).semantics { heading() })
        Text(commandHint(c, requireAuth), fontSize = 16.sp, color = Theme.textSecondary, lineHeight = 21.sp)
        if (offline) Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Warning, null, tint = ensureContrast(Theme.warning, Theme.card), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(CarStore.OFFLINE_TEXT, fontSize = 15.sp, color = ensureContrast(Theme.warning, Theme.card), lineHeight = 20.sp)
        }
        Spacer(Modifier.height(4.dp))
        PrimaryButton(c.title, color = if (c.destructive) Theme.danger else Theme.accent, acceptInput = ready,
            modifier = Modifier.testTag(CONFIRM_TAG).onGloballyPositioned { lc ->
                if (placed || touch == null) return@onGloballyPositioned
                val r = lc.boundsInRoot()
                if (!top && touch.y >= r.top - margin && touch.y <= r.bottom + margin) top = true else placed = true
            }) { onConfirm(c) }
        SecondaryButton(c.cancelTitle, modifier = Modifier.testTag(CANCEL_TAG), onClick = onDismiss)
    }
}

const val CONFIRM_TAG = "confirm.yes"
const val CANCEL_TAG = "confirm.no"

private fun commandHint(c: CarCommand, auth: Boolean): String {
    val base = when (c) {
        CarCommand.ARM -> "Машина закроется и встанет под охрану."
        CarCommand.DISARM -> "Двери откроются, машина будет без охраны."
        CarCommand.START_ENGINE -> "Двигатель запустится дистанционно. Машина останется под охраной."
        CarCommand.STOP_ENGINE -> "Двигатель будет заглушен."
        CarCommand.FIND_CAR -> "Машина посигналит и помигает аварийкой примерно 10 секунд."
        CarCommand.WEBASTO_ON -> "Включится предпусковой подогреватель."
        CarCommand.WEBASTO_OFF -> "Подогреватель выключится."
        CarCommand.VALET_ON -> "Сигнализация НЕ будет охранять машину. Включайте только перед автосервисом и не забудьте выключить."
        CarCommand.VALET_OFF -> "Сигнализация снова будет охранять машину."
    }
    return if (auth && com.vladislav.carcontrol.data.AuthPrefs.requires(c)) "$base Потребуется отпечаток пальца или PIN-код." else base
}

// ── События ──

/** Строка журнала: цветная иконка по виду события, текст, время. */
@Composable
fun EventRow(e: CarEvent, compact: Boolean = false) {
    val (icon, color) = when (e.kind) {
        CarEvent.Kind.SECURITY -> Icons.Rounded.Lock to Theme.accent
        CarEvent.Kind.ALARM -> Icons.Rounded.Warning to Theme.danger
        CarEvent.Kind.ENGINE -> Icons.Rounded.PowerSettingsNew to Theme.info
        CarEvent.Kind.SERVICE -> Icons.Rounded.Handyman to Theme.warning
        CarEvent.Kind.BATTERY -> Icons.Rounded.BatteryAlert to Theme.warning
        CarEvent.Kind.INFO -> Icons.Rounded.Info to Theme.textSecondary
    }
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = if (compact) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(14.dp))
        com.vladislav.carcontrol.ui.components.FitText(e.title, 16.sp, Modifier.weight(1f), color = Theme.textPrimary, maxLines = 3, lineHeight = 20.sp)
        Spacer(Modifier.width(8.dp))
        val now = System.currentTimeMillis()
        Text(if (Fmt.dayKey(e.date) == Fmt.dayKey(now)) Fmt.time(e.date) else Fmt.dayMonthTime(e.date),
            style = NumberStyle, fontWeight = FontWeight.Normal, fontSize = 14.sp, color = Theme.textSecondary)
    }
}
