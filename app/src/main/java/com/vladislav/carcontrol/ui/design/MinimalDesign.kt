package com.vladislav.carcontrol.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.ui.Route
import com.vladislav.carcontrol.ui.components.pressable
import com.vladislav.carcontrol.ui.components.FitText
import androidx.compose.foundation.layout.fillMaxWidth
import com.vladislav.carcontrol.ui.home.CarHero
import com.vladislav.carcontrol.ui.map.MiniMapCard
import com.vladislav.carcontrol.ui.theme.Theme
import com.vladislav.carcontrol.ui.theme.ensureContrast

/** «Минимал»: без карточек, огромная машина, крупный простой текст, контурные значки. Светлый — главный. */
object MinimalDesign : HomeDesign() {
    override val horizontalPadding = 24.dp
    override val spacing = 22.dp

    @Composable override fun Background(content: @Composable BoxScope.() -> Unit) {
        Box(Modifier.fillMaxSize().background(Theme.background), content = content)
    }

    @Composable private fun Hairline() = Box(Modifier.fillMaxWidth().height(1.dp).background(Theme.separator))

    @Composable override fun Header(m: HomeModel) {
        Column(Modifier.padding(top = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(m.s.name, fontSize = 22.sp, fontWeight = FontWeight.Medium, color = Theme.textPrimary, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                SettingsButton(m) { Modifier }
            }
            Spacer(Modifier.height(10.dp))
            Text(m.statusText, fontSize = 40.sp, fontWeight = FontWeight.Light, lineHeight = 44.sp,
                color = if (m.s.alarm) Theme.danger else Theme.textPrimary)
            Text(m.freshness, fontSize = 15.sp, color = if (!m.s.online && !m.store.demo) Theme.warning else Theme.textSecondary)
            ErrorLine(m)
        }
    }

    @Composable override fun Hero(m: HomeModel) = CarHero(m.s, m.hazard, m.photo, cause = m.store.alarmCause, shakeKey = m.store.shakeKey, height = 260)

    @Composable override fun Sensors(m: HomeModel) {
        val s = m.s
        val pre = listOf(Reading("Салон ${tempText(s.cabinTemp)}", com.vladislav.carcontrol.data.Level.OK),
            Reading("Двигатель ${tempText(s.engineTemp)}", com.vladislav.carcontrol.data.Level.OK),
            Reading("Аккумулятор ${voltText(s.batteryVoltage)} В", com.vladislav.carcontrol.data.Levels.battery(s)))
        ExtrasRow(s, fontSize = 15, center = true, prefix = pre)
    }

    /** Большие и маленькие кнопки — один ряд контурных значков с подписями, без фона. */
    @Composable override fun Primary(m: HomeModel) {
        val all = m.big + m.small
        if (all.isEmpty()) return
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val perRow = if (largeFont()) 3 else when { all.size <= 5 -> all.size.coerceAtLeast(1); all.size == 6 -> 3; else -> 4 }
            val cell = maxWidth / perRow
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                all.chunked(perRow).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        row.forEach { a -> Box(Modifier.width(cell), contentAlignment = Alignment.TopCenter) { OutlineAction(a, m) } }
                    }
                }
            }
        }
    }

    @Composable private fun OutlineAction(a: ActionSpec, m: HomeModel) {
        val tint = when { !a.enabled -> Theme.textTertiary; a.active -> ensureContrast(a.activeColor, Theme.background)
            a.caution -> ensureContrast(Theme.warning, Theme.background); else -> Theme.textPrimary }
        Column(Modifier.fillMaxWidth().pressable(enabled = a.enabled && !a.busy, onClick = a.onClick).padding(vertical = 4.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (a.busy) CircularProgressIndicator(Modifier.size(22.dp), color = tint, strokeWidth = 1.5.dp)
                else Icon(a.icon, null, tint = tint, modifier = Modifier.size(30.dp))
            }
            FitText(a.title, 14.sp, color = if (a.enabled) Theme.textPrimary else Theme.textTertiary, textAlign = TextAlign.Center,
                maxLines = 2, lineHeight = 17.sp)
        }
    }

    @Composable override fun Secondary(m: HomeModel) {
        Text("Изменить кнопки", fontSize = 14.sp, color = Theme.accentText, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().pressable(onClick = m::edit).padding(14.dp))
    }

    @Composable override fun MiniMap(m: HomeModel) {
        Column {
            Hairline()
            Spacer(Modifier.height(16.dp))
            MiniMapCard(m.store, { m.open(Route.MAP) }, container = Modifier, mapShape = RoundedCornerShape(14.dp), mapHeight = 160.dp)
        }
    }

    @Composable override fun Events(m: HomeModel) {
        Column {
            Hairline()
            EventsList(m, titleSize = 20, hairline = true)
        }
    }
}
