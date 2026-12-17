package com.vladislav.carcontrol.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.ui.Fmt
import com.vladislav.carcontrol.ui.Route
import com.vladislav.carcontrol.ui.components.NumberStyle
import com.vladislav.carcontrol.ui.components.pressable
import com.vladislav.carcontrol.ui.components.FitText
import androidx.compose.foundation.layout.heightIn
import com.vladislav.carcontrol.ui.home.CarHero
import com.vladislav.carcontrol.ui.home.EventRow
import com.vladislav.carcontrol.ui.map.MiniMapCard
import com.vladislav.carcontrol.ui.theme.Theme
import com.vladislav.carcontrol.ui.theme.ensureContrast

/**
 * «Бенто»: экран — сетка плиток разного размера (2×2, 2×1, 1×1) со скруглением 28 dp, у каждой свой мягкий оттенок.
 * Сетка в 4 колонки: 1×1 маленькие кнопки = четверть ширины, остальные плитки — половина или вся ширина.
 */
object BentoDesign : HomeDesign() {
    override val horizontalPadding = 14.dp
    private val gap = 10.dp
    private val shape = RoundedCornerShape(28.dp)

    // мягкие оттенки плиток
    private val violet = Color(0xFF7C6AFF)
    private val teal = Color(0xFF30C8A0)
    private val warm = Color(0xFFFF9A3C)
    private val green = Color(0xFF5CD18F)

    @Composable private fun tint(c: Color): Color =
        c.copy(alpha = if (Theme.isLight) 0.10f else 0.13f).compositeOver(Theme.card)

    @Composable private fun Tile(modifier: Modifier, color: Color, onClick: (() -> Unit)? = null, onLong: (() -> Unit)? = null,
                                 alarm: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
        Column(modifier.clip(shape)
            .then(if (onClick != null) Modifier.pressable(onLongClick = onLong, onClick = onClick) else Modifier)
            .background(tint(color))
            .border(if (alarm) 2.dp else 0.8.dp, if (alarm) Theme.danger else Theme.separator, shape),
            content = content)
    }

    @Composable override fun Background(content: @Composable BoxScope.() -> Unit) {
        Box(Modifier.fillMaxSize().background(Theme.background), content = content)
    }

    @Composable override fun Header(m: HomeModel) {
        Row(Modifier.padding(top = 10.dp, start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(m.s.name, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Theme.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                ErrorLine(m)
            }
            SettingsButton(m) { Modifier.background(tint(Theme.accent)) }
        }
    }

    /** Плитка машины 2×2 (во всю ширину) со статусом внутри. */
    @Composable override fun Hero(m: HomeModel) {
        Tile(Modifier.fillMaxWidth(), if (m.s.alarm) Theme.danger else Theme.accent, alarm = m.s.alarm) {
            Row(Modifier.padding(start = 18.dp, top = 16.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(m.stateColor))
                Spacer(Modifier.width(8.dp))
                Text(m.statusText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = if (m.s.alarm) Theme.danger else Theme.textPrimary)
                Spacer(Modifier.weight(1f))
                Text(m.freshness, fontSize = 13.sp, color = if (!m.s.online && !m.store.demo) Theme.warning else Theme.textSecondary)
            }
            CarHero(m.s, m.hazard, m.photo, cause = m.store.alarmCause, shakeKey = m.store.shakeKey, height = 210)
        }
    }

    /** Температуры 2×1, затем АКБ 1×1 + топливо 1×1. */
    @Composable override fun Sensors(m: HomeModel) {
        val s = m.s
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            Tile(Modifier.fillMaxWidth().heightIn(min = 110.dp), warm) {
                TileTitle(Icons.Rounded.Thermostat, "Температура", warm)
                Row(Modifier.padding(horizontal = 18.dp)) {
                    Big(tempText(s.cabinTemp), "Салон", Modifier.weight(1f))
                    Big(tempText(s.engineTemp), "Двигатель", Modifier.weight(1f), if (s.engineRunning) Theme.info else Theme.textPrimary)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                Tile(Modifier.weight(1f).heightIn(min = 118.dp), green) {
                    TileTitle(Icons.Rounded.BatteryChargingFull, "Аккумулятор", green)
                    Big(voltText(s.batteryVoltage) + if (s.batteryVoltage != null) " В" else "", s.gsmLevel?.let { signalText(it) } ?: "",
                        Modifier.padding(horizontal = 18.dp), levelColor(com.vladislav.carcontrol.data.Levels.battery(s), Theme.textPrimary))
                }
                Tile(Modifier.weight(1f).heightIn(min = 118.dp), violet) {
                    TileTitle(Icons.Rounded.LocalGasStation, "Топливо", violet)
                    val fuel = s.fuelPercent?.let { "$it%" } ?: s.fuelLitres?.let { "${it.toInt()} л" } ?: "—"
                    val fl = com.vladislav.carcontrol.data.Levels.fuel(s)
                    Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (fl != com.vladislav.carcontrol.data.Level.OK) { Icon(Icons.Rounded.Warning, "Мало топлива", tint = Theme.danger, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(4.dp)) }
                        Big(fuel, s.mileageKm?.let { "${Fmt.thousands(it)} км" } ?: "", Modifier, levelColor(fl, Theme.textPrimary))
                    }
                }
            }
        }
    }

    @Composable private fun BalanceTile(m: HomeModel) {
        val s = m.s
        val bal = s.simBalance ?: return
        val l = com.vladislav.carcontrol.data.Levels.balance(s)
        val ctx = androidx.compose.ui.platform.LocalContext.current
        Tile(Modifier.fillMaxWidth(), if (l == com.vladislav.carcontrol.data.Level.LOW) Theme.danger else teal,
            onClick = s.paymentUrl?.let { u -> { if (!m.preview) openUrl(ctx, u) } }) {
            Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (l != com.vladislav.carcontrol.data.Level.OK) { Icon(Icons.Rounded.Warning, "Мало денег", tint = Theme.danger, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(6.dp)) }
                FitText("Баланс сигнализации", 15.sp, color = Theme.textSecondary, modifier = Modifier.weight(1f), maxLines = 2)
                Text(bal, style = NumberStyle, fontSize = 24.sp, color = levelColor(l, Theme.textPrimary))
                if (s.paymentUrl != null) { Spacer(Modifier.width(8.dp)); Text("Пополнить", fontSize = 14.sp, color = Theme.accentText) }
            }
        }
    }

    @Composable private fun TileTitle(icon: ImageVector, title: String, c: Color) {
        Row(Modifier.padding(start = 18.dp, top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = ensureContrast(c, tint(c), 3f), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            FitText(title, 14.sp, color = Theme.textSecondary, fontWeight = FontWeight.Medium)
        }
    }

    @Composable private fun Big(value: String, caption: String, modifier: Modifier, c: Color = Theme.textPrimary) {
        Column(modifier) {
            FitText(value, 32.sp, style = NumberStyle, color = c)
            if (caption.isNotEmpty()) FitText(caption, 14.sp, color = Theme.textSecondary)
        }
    }

    /** Охрана и Запуск: крупно — действие, мелко — «Сейчас: …» (как во всех дизайнах). */
    @Composable override fun Primary(m: HomeModel) {
        BigButtons(m.big, gap) { a, mod ->
            val on = a.active && a.enabled
            val tc = if (on) ensureContrast(a.activeColor, tint(a.activeColor)) else if (a.enabled) Theme.textPrimary else Theme.textTertiary
            Tile(mod.heightIn(min = 132.dp), if (on) a.activeColor else Theme.textSecondary,
                onClick = if (a.enabled && !a.busy) a.onClick else null) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (a.busy) CircularProgressIndicator(Modifier.size(28.dp), color = tc, strokeWidth = 2.dp)
                    else Icon(a.icon, null, tint = tc, modifier = Modifier.size(32.dp))
                    Column {
                        Text(a.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (a.enabled) Theme.textPrimary else Theme.textTertiary, lineHeight = 22.sp)
                        a.caption?.let { Text(it, fontSize = 14.sp, color = if (on) tc else Theme.textSecondary, lineHeight = 18.sp) }
                    }
                }
            }
        }
    }

    /** Маленькие действия — плитки 1×1, по 4 в ряд. */
    @Composable override fun Secondary(m: HomeModel) {
        val per = smallPerRow()
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            m.small.chunked(per).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { a ->
                        val c = when { !a.enabled -> Theme.textTertiary; a.active -> ensureContrast(a.activeColor, tint(a.activeColor))
                            a.caution -> ensureContrast(Theme.warning, tint(Theme.warning)); else -> Theme.textPrimary }
                        Tile(Modifier.weight(1f).heightIn(min = 96.dp), if (a.active) a.activeColor else if (a.caution) Theme.warning else teal,
                            onClick = if (a.enabled && !a.busy) a.onClick else null) {
                            Column(Modifier.fillMaxSize().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center) {
                                if (a.busy) CircularProgressIndicator(Modifier.size(22.dp), color = c, strokeWidth = 2.dp)
                                else Icon(a.icon, null, tint = c, modifier = Modifier.size(26.dp))
                                Spacer(Modifier.height(6.dp))
                                FitText(a.title, 14.sp, color = if (a.enabled) Theme.textPrimary else Theme.textTertiary, textAlign = TextAlign.Center,
                                    maxLines = 2, lineHeight = 17.sp)
                            }
                        }
                    }
                    repeat(per - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            EditChip(m) { Modifier.background(tint(Theme.textSecondary)) }
        }
    }

    /** Карта 2×2. */
    @Composable override fun MiniMap(m: HomeModel) =
        MiniMapCard(m.store, { m.open(Route.MAP) }, container = Modifier.clip(shape).background(tint(teal)).border(0.8.dp, Theme.separator, shape),
            mapShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), mapHeight = 170.dp)

    /** События 2×1: последние три. */
    @Composable override fun Events(m: HomeModel) {
        Tile(Modifier.fillMaxWidth(), Theme.info, onClick = { m.open(Route.EVENTS) }) {
            Row(Modifier.padding(start = 18.dp, top = 14.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("События", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Theme.textPrimary, modifier = Modifier.weight(1f))
                Text("Все", fontSize = 15.sp, color = Theme.accentText)
                Icon(Icons.Rounded.ChevronRight, null, tint = Theme.accentText)
            }
            val ev = m.events.take(3)
            if (ev.isEmpty()) Text(if (m.store.eventsLoading) "Загружаю журнал…" else "Событий за 2 дня нет", fontSize = 15.sp,
                color = Theme.textSecondary, modifier = Modifier.padding(18.dp))
            ev.forEach { EventRow(it, compact = true) }
            Spacer(Modifier.height(6.dp))
        }
    }

    @Composable override fun Body(m: HomeModel) {
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            Header(m)
            NotifBanner(m)
            Hero(m)
            Primary(m)
            Sensors(m)
            BalanceTile(m)
            Secondary(m)
            StatusMessage(m)
            if (!m.preview && m.showMap) MiniMap(m)
            Events(m)
        }
    }

    @Suppress("unused") private val unusedDp: Dp = 0.dp
}
