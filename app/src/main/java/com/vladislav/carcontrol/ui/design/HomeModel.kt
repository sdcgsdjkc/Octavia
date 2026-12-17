package com.vladislav.carcontrol.ui.design

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.NotificationsOff
import com.vladislav.carcontrol.ui.components.pressable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.CarCommand
import com.vladislav.carcontrol.data.CarEvent
import com.vladislav.carcontrol.data.CarState
import com.vladislav.carcontrol.ui.Fmt
import com.vladislav.carcontrol.ui.Route
import com.vladislav.carcontrol.ui.home.CarAction
import com.vladislav.carcontrol.ui.home.HomeLayout
import com.vladislav.carcontrol.ui.map.openNavigation
import com.vladislav.carcontrol.ui.theme.DesignStyle
import com.vladislav.carcontrol.ui.theme.Theme
import com.vladislav.carcontrol.ui.theme.Tokens

/** Всё, что нужно любому дизайну главного экрана: данные, действия, навигация. */
class HomeModel(
    val store: CarStore,
    val photo: Bitmap?,
    val nav: (Route) -> Unit,
    val confirm: (CarCommand) -> Unit,
    val ctx: Context,
    /** Цвета дизайна (в превью — свои). */
    val t: Tokens,
    /** Мини-превью (онбординг): без карты и без нажатий. */
    val preview: Boolean = false,
    val showMap: Boolean = true,
    /** Уведомления включены, но доступа к уведомлениям StarLine 2 нет — тревоги не придут. */
    val notifMissing: Boolean = false,
) {
    val s: CarState get() = store.state
    val hazard: Boolean get() = store.hazardOn
    val visible get() = HomeLayout.visible(s)
    val big: List<ActionSpec> get() = visible.filter { it.isBig }.map(::spec)
    val small: List<ActionSpec> get() = visible.filter { !it.isBig }.map(::spec)
    val events: List<CarEvent> get() = store.events.sortedByDescending { it.date }.take(5)
    val statusText get() = statusTitle(s)
    val freshness: String get() = when {
        store.isLoading -> "обновление…"
        store.demo -> "демо"
        !s.online -> "не на связи · ${Fmt.relative(s.updatedAt)}"
        else -> Fmt.relative(s.updatedAt)
    }
    /** Цвет состояния: тревога — красный, заведена — синий, охрана — «спокойный» цвет (никогда не красный). */
    val stateColor: Color get() = when {
        s.alarm -> t.danger
        s.engineRunning -> t.info
        !s.online && !store.demo -> t.warning
        s.armed -> secureColor(t)
        else -> t.textSecondary
    }

    fun edit() { if (!preview) nav(Route.ACTIONS) }
    fun open(r: Route) { if (!preview) nav(r) }

    fun spec(a: CarAction): ActionSpec {
        val p = store.pending
        fun busy(vararg c: CarCommand) = p != null && p in c
        fun cmd(c: CarCommand): () -> Unit = { if (!preview) confirm(c) }
        return when (a) {
            CarAction.SECURITY -> ActionSpec(a, if (s.armed) "Снять с охраны" else "Поставить на охрану",
                if (s.armed) "Сейчас: под охраной" else "Сейчас: охрана снята",
                if (s.armed) Icons.Rounded.Lock else Icons.Rounded.LockOpen, s.armed, secureColor(t),
                busy(CarCommand.ARM, CarCommand.DISARM), true, onClick = cmd(if (s.armed) CarCommand.DISARM else CarCommand.ARM))
            CarAction.ENGINE -> ActionSpec(a, if (s.engineRunning) "Заглушить двигатель" else "Запустить двигатель",
                if (s.engineRunning) "Сейчас: двигатель работает" else "Сейчас: двигатель заглушен", a.icon, s.engineRunning, t.info,
                busy(CarCommand.START_ENGINE, CarCommand.STOP_ENGINE), s.remoteStartAvailable,
                onClick = cmd(if (s.engineRunning) CarCommand.STOP_ENGINE else CarCommand.START_ENGINE))
            CarAction.FIND -> ActionSpec(a, a.title, null, a.icon, false, t.accent, busy(CarCommand.FIND_CAR), true, onClick = cmd(CarCommand.FIND_CAR))
            CarAction.VALET -> ActionSpec(a, a.title, if (s.valetMode) "Сейчас: включён" else null, a.icon, s.valetMode, t.warning,
                busy(CarCommand.VALET_ON, CarCommand.VALET_OFF), true, caution = true,
                onClick = cmd(if (s.valetMode) CarCommand.VALET_OFF else CarCommand.VALET_ON))
            CarAction.HEATER -> ActionSpec(a, a.title, if (s.webasto == true) "Сейчас: работает" else null, a.icon, s.webasto == true, t.warning,
                busy(CarCommand.WEBASTO_ON, CarCommand.WEBASTO_OFF), true, onClick = cmd(if (s.webasto == true) CarCommand.WEBASTO_OFF else CarCommand.WEBASTO_ON))
            CarAction.MAP -> ActionSpec(a, a.title, null, a.icon, false, t.accent, false, s.location != null) { open(Route.MAP) }
            CarAction.ROUTE -> ActionSpec(a, a.title, null, a.icon, false, t.accent, false, s.location != null) {
                if (!preview) s.location?.let { openNavigation(ctx, it, s.name) }
            }
            CarAction.EVENTS -> ActionSpec(a, a.title, null, a.icon, false, t.accent, false, true) { open(Route.EVENTS) }
            CarAction.REFRESH -> ActionSpec(a, a.title, null, a.icon, false, t.accent, store.isLoading, true) { if (!preview) store.refreshAsync() }
            CarAction.CALL -> ActionSpec(a, a.title, null, a.icon, false, t.accent, false, s.phone != null) {
                if (!preview) s.phone?.let { dial(ctx, it) }
            }
        }
    }
}

/** Готовая к отрисовке кнопка действия — любой дизайн рисует её по-своему. */
data class ActionSpec(
    val action: CarAction,
    val title: String,
    val caption: String?,
    val icon: ImageVector,
    val active: Boolean,
    val activeColor: Color,
    val busy: Boolean,
    val enabled: Boolean,
    /** Опасная команда (режим СТО снимает охрану): рисуется предупреждающим цветом. */
    val caution: Boolean = false,
    val onClick: () -> Unit,
)

/** Цвет «под охраной»: акцент дизайна, но не красный — красный только для тревоги. */
fun secureColor(t: Tokens): Color {
    val a = t.accent
    val reddish = a.red > 0.75f && a.green < 0.5f && a.blue < 0.55f
    return if (reddish) Color(0xFF34C759) else a
}

fun statusTitle(s: CarState) = when {
    s.alarm -> "Тревога!"
    s.engineRunning -> "Двигатель работает"
    s.valetMode -> "Сервисный режим"
    s.armed -> "Под охраной"
    else -> "Охрана снята"
}

private fun dial(ctx: Context, phone: String) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.filter { it.isDigit() || it == '+' }))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/**
 * Дизайн главного экрана: набор компонентов. По умолчанию они идут столбцом;
 * дизайн может переопределить [Body] целиком (например, «Бенто» — сеткой плиток).
 */
abstract class HomeDesign {
    open val horizontalPadding: Dp = 20.dp
    open val spacing: Dp = 16.dp

    @Composable abstract fun Background(content: @Composable BoxScope.() -> Unit)
    @Composable abstract fun Header(m: HomeModel)
    @Composable abstract fun Hero(m: HomeModel)
    @Composable abstract fun Sensors(m: HomeModel)
    @Composable abstract fun Primary(m: HomeModel)
    @Composable abstract fun Secondary(m: HomeModel)
    @Composable abstract fun MiniMap(m: HomeModel)
    @Composable abstract fun Events(m: HomeModel)

    /** Тревоги не дойдут до телефона — заметное предупреждение с переходом к настройке. */
    @Composable open fun NotifBanner(m: HomeModel) {
        if (!m.notifMissing || m.preview) return
        val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().pressable { m.open(Route.S_NOTIF) }.clip(shape)
            .background(Theme.warning.copy(alpha = 0.16f)).border(1.dp, Theme.warning.copy(alpha = 0.6f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            androidx.compose.material3.Icon(Icons.Rounded.NotificationsOff, null,
                tint = com.vladislav.carcontrol.ui.theme.ensureContrast(Theme.warning, Theme.background))
            androidx.compose.foundation.layout.Spacer(Modifier.padding(start = 10.dp))
            Text("Тревоги не придут на телефон — нажмите, чтобы настроить", fontSize = 15.sp, color = Theme.textPrimary,
                modifier = Modifier.weight(1f))
        }
    }

    @Composable open fun StatusMessage(m: HomeModel) {
        m.store.statusMessage?.let {
            Text(it, fontSize = 15.sp, color = Theme.textSecondary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp))
        }
    }

    @Composable open fun Body(m: HomeModel) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            Header(m); NotifBanner(m); Hero(m); Sensors(m); Primary(m); Secondary(m); StatusMessage(m)
            if (!m.preview && m.showMap) MiniMap(m)
            Events(m)
        }
    }

    companion object {
        fun of(style: DesignStyle): HomeDesign = when (style) {
            DesignStyle.GRAPHITE -> GraphiteDesign
            DesignStyle.DASHBOARD -> DashboardDesign
            DesignStyle.MINIMAL -> MinimalDesign
            DesignStyle.HUD -> HudDesign
            DesignStyle.BENTO -> BentoDesign
            DesignStyle.LCD -> LcdDesign
            DesignStyle.SPORT -> SportDesign
        }
    }
}

/** Ничего (для пустых слотов). */
@Composable fun Nothing(@Suppress("UNUSED_PARAMETER") m: HomeModel) { Box {} }

/** Дополнительные показания (топливо, пробег, связь, баланс) — короткими фразами. */
fun sensorExtras(s: CarState): List<String> = readings(s).map { it.text }

fun tempText(t: Int?) = t?.let { "$it°" } ?: "—"
fun voltText(v: Double?) = v?.let { String.format(com.vladislav.carcontrol.ui.RU, "%.1f", it) } ?: "—"

/** Есть ли у пользователя крупный шрифт системы — тогда кнопки идут по одной в ряд и меньше в ряду. */
@Composable
fun largeFont(): Boolean = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.2f

/** Маленьких кнопок в ряду: 4, при крупном шрифте — 3. */
@Composable
fun smallPerRow(): Int = if (largeFont()) 3 else 4

/**
 * Большие кнопки (Охрана, Запуск): в ряд одинаковой высоты, а при крупном шрифте — столбцом во всю ширину,
 * чтобы подписи не обрезались.
 */
@Composable
fun BigButtons(big: List<ActionSpec>, spacing: Dp, item: @Composable (ActionSpec, Modifier) -> Unit) {
    if (big.isEmpty()) return
    if (largeFont()) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
        big.forEach { a -> item(a, Modifier.fillMaxWidth()) }
    } else androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(spacing)) {
        big.forEach { a -> item(a, Modifier.weight(1f).fillMaxHeight()) }
    }
}

