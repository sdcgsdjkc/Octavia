package com.vladislav.carcontrol.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.ui.Route
import com.vladislav.carcontrol.ui.components.ActionButton
import com.vladislav.carcontrol.ui.components.FitText
import androidx.compose.foundation.layout.heightIn
import com.vladislav.carcontrol.ui.components.AppBackground
import com.vladislav.carcontrol.ui.components.AppCard
import com.vladislav.carcontrol.ui.components.RowDivider
import com.vladislav.carcontrol.ui.components.cardBackground
import com.vladislav.carcontrol.ui.components.pressable
import com.vladislav.carcontrol.ui.home.CarHero
import com.vladislav.carcontrol.ui.home.EventRow
import com.vladislav.carcontrol.data.CarState
import com.vladislav.carcontrol.ui.Fmt
import com.vladislav.carcontrol.ui.RU
import com.vladislav.carcontrol.ui.components.NumberStyle
import androidx.compose.ui.graphics.Color
import com.vladislav.carcontrol.ui.map.MiniMapCard
import com.vladislav.carcontrol.ui.theme.Theme
import com.vladislav.carcontrol.ui.theme.ensureContrast

/** «Графит»: стеклянные карточки, янтарь, тонкие крупные цифры. Тёмный и светлый. */
object GraphiteDesign : HomeDesign() {
    @Composable override fun Background(content: @Composable BoxScope.() -> Unit) = AppBackground(content = content)

    @Composable override fun Header(m: HomeModel) {
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(m.s.name, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Theme.textPrimary, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, lineHeight = 38.sp)
                    m.s.plate?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Theme.textTertiary, letterSpacing = 1.sp) }
                }
                SettingsButton(m) { Modifier.cardBackground(24.dp) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val dot by animateColorAsState(m.stateColor, label = "dot")
                Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
                Spacer(Modifier.width(8.dp))
                Text(m.statusText, fontSize = 18.sp, fontWeight = FontWeight.Medium, color = if (m.s.alarm) Theme.danger else Theme.textPrimary)
                Text(" · ", fontSize = 16.sp, color = Theme.textTertiary)
                Text(m.freshness, fontSize = 15.sp, color = if (!m.s.online && !m.store.demo) Theme.warning else Theme.textSecondary, maxLines = 1)
            }
            ErrorLine(m)
        }
    }

    @Composable override fun Hero(m: HomeModel) = CarHero(m.s, m.hazard, m.photo, cause = m.store.alarmCause, shakeKey = m.store.shakeKey)
    @Composable override fun Sensors(m: HomeModel) = SensorStrip(m.s)

    @Composable override fun Primary(m: HomeModel) {
        BigButtons(m.big, 12.dp) { a, mod -> BigCard(a, mod, m) }
    }

    @Composable private fun BigCard(a: ActionSpec, modifier: Modifier, m: HomeModel) {
        val on = a.active && a.enabled
        val tint by animateColorAsState(when { !a.enabled -> Theme.textTertiary; on -> a.activeColor; else -> Theme.textPrimary }, label = "big")
        val textTint = if (on) ensureContrast(a.activeColor, Theme.background) else tint
        val shape = RoundedCornerShape(Theme.cornerRadius)
        Column(
            modifier.heightIn(min = 118.dp).pressable(enabled = a.enabled && !a.busy, onClick = a.onClick)
                .then(if (on) Modifier.clip(shape).background(a.activeColor.copy(alpha = if (Theme.isLight) 0.18f else 0.15f))
                    .border(1.dp, a.activeColor.copy(alpha = 0.6f), shape) else Modifier.cardBackground())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
        ) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                if (a.busy) CircularProgressIndicator(Modifier.size(20.dp), color = textTint, strokeWidth = 2.dp)
                else Icon(a.icon, null, tint = textTint, modifier = Modifier.size(24.dp))
            }
            Column {
                Text(a.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = if (a.enabled) Theme.textPrimary else Theme.textTertiary,
                    lineHeight = 21.sp)
                a.caption?.let { Text(it, fontSize = 14.sp, color = if (on) textTint else Theme.textSecondary, lineHeight = 18.sp) }
            }
        }
    }

    @Composable override fun Secondary(m: HomeModel) {
        val small = m.small
        val per = smallPerRow()
        if (small.isNotEmpty()) BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cell = maxWidth / per
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                small.chunked(per).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        row.forEach { a ->
                            Box(Modifier.width(cell)) {
                                ActionButton(a.icon, a.title, a.active, activeColor = a.activeColor, busy = a.busy, disabled = !a.enabled,
                                    caution = a.caution, onClick = a.onClick)
                            }
                        }
                    }
                }
            }
        }
        EditChip(m) { Modifier.cardBackground(18.dp) }
    }

    @Composable override fun MiniMap(m: HomeModel) = MiniMapCard(m.store, { m.open(Route.MAP) })

    @Composable override fun Events(m: HomeModel) {
        AppCard(padding = 0.dp) {
            EventsList(m, titleSize = 19)
        }
    }
}

// ── Общие для дизайнов мелочи ──

/** Кнопка «Настройки» (48 dp) с фоном от дизайна. */
@Composable
fun SettingsButton(m: HomeModel, shape: androidx.compose.ui.graphics.Shape = CircleShape, bg: @Composable () -> Modifier) {
    Box(Modifier.size(48.dp).clip(shape).pressable { m.open(Route.SETTINGS) }.then(bg()), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Settings, "Настройки", tint = Theme.textSecondary, modifier = Modifier.size(24.dp))
    }
}

@Composable
fun ErrorLine(m: HomeModel) {
    val err = m.store.errorText ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.ErrorOutline, null, tint = Theme.danger, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(err, fontSize = 14.sp, color = Theme.danger, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** «Изменить кнопки» — видимая кнопка открытия редактора (кроме долгого нажатия). */
@Composable
fun EditChip(m: HomeModel, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(50), bg: @Composable () -> Modifier) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Row(Modifier.clip(shape).pressable(onClick = m::edit).then(bg()).padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Tune, null, tint = Theme.textSecondary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Изменить кнопки", fontSize = 14.sp, color = Theme.textSecondary, fontWeight = FontWeight.Medium)
        }
    }
}

/** Последние 5 событий + «Все события» (каждый дизайн оборачивает в свою рамку). */
@Composable
fun EventsList(m: HomeModel, titleSize: Int = 19, title: String = "События", hairline: Boolean = true,
               titleStyle: androidx.compose.ui.text.TextStyle? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = titleSize.sp, fontWeight = FontWeight.SemiBold, color = Theme.textPrimary, modifier = Modifier.weight(1f),
            style = titleStyle ?: androidx.compose.ui.text.TextStyle.Default)
        if (m.store.eventsLoading) CircularProgressIndicator(Modifier.size(16.dp), color = Theme.textSecondary, strokeWidth = 1.5.dp)
    }
    val last = m.events
    if (last.isEmpty()) Text(if (m.store.eventsLoading) "Загружаю журнал…" else "Событий за 2 дня нет", fontSize = 15.sp,
        color = Theme.textSecondary, modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp))
    last.forEachIndexed { i, e ->
        if (i > 0 && hairline) RowDivider(64.dp)
        EventRow(e, compact = true)
    }
    if (hairline) RowDivider(0.dp)
    Row(Modifier.fillMaxWidth().pressable { m.open(Route.EVENTS) }.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Все события", fontSize = 16.sp, color = Theme.accentText, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, null, tint = Theme.accentText)
    }
}

// ── Датчики под машиной ──

@Composable
fun SensorStrip(s: CarState) {
    Column(Modifier.fillMaxWidth().cardBackground().padding(horizontal = 18.dp, vertical = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Sensor("Салон", s.cabinTemp?.let { "$it°" } ?: "—", Modifier.weight(1f))
            Sensor("Двигатель", s.engineTemp?.let { "$it°" } ?: "—", Modifier.weight(1f), if (s.engineRunning) Theme.info else Theme.textPrimary)
            Sensor("Аккумулятор", s.batteryVoltage?.let { String.format(RU, "%.1f", it) } ?: "—", Modifier.weight(1f),
                levelColor(com.vladislav.carcontrol.data.Levels.battery(s), Theme.textPrimary), unit = if (s.batteryVoltage != null) " В" else "")
        }
        val extra = readings(s)
        if (extra.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            RowDivider(0.dp)
            Spacer(Modifier.height(10.dp))
            ExtrasRow(s)
        }
    }
}

@Composable
private fun Sensor(title: String, value: String, modifier: Modifier, color: Color = Theme.textPrimary, unit: String = "") {
    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            FitText(value + unit, 34.sp, color = color, style = NumberStyle, lineHeight = 36.sp)
        }
        FitText(title, 14.sp, color = Theme.textSecondary)
    }
}

