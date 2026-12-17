package com.vladislav.carcontrol.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.ui.Route
import com.vladislav.carcontrol.ui.components.pressable
import com.vladislav.carcontrol.ui.components.FitText
import androidx.compose.foundation.layout.heightIn
import com.vladislav.carcontrol.ui.home.CarHero
import com.vladislav.carcontrol.ui.map.MiniMapCard
import com.vladislav.carcontrol.ui.theme.Theme

/** «OLED Неон / HUD»: чистый чёрный, светящиеся контуры 1 dp, уголки-скобки, моноширинные цифры. Только тёмный. */
object HudDesign : HomeDesign() {
    private val mono = FontFamily.Monospace
    private val shape = RoundedCornerShape(4.dp)

    @Composable private fun glow(c: Color = Theme.accent) = TextStyle(fontFamily = mono, shadow = Shadow(c.copy(alpha = 0.8f), Offset.Zero, 14f))

    /** Тонкий светящийся контур. */
    @Composable private fun outline(c: Color = Theme.accent): Modifier =
        Modifier.border(3.dp, c.copy(alpha = 0.12f), shape).padding(1.dp).border(1.dp, c.copy(alpha = 0.85f), shape)

    @Composable private fun brackets(c: Color = Theme.accent): Modifier = Modifier.drawBehind { hudBrackets(c) }

    @Composable override fun Background(content: @Composable BoxScope.() -> Unit) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            // едва заметные строки развёртки — статично
            StaticLayer {
                var y = 0f
                val step = 3.dp.toPx()
                while (y < size.height) { drawLine(Color.White.copy(alpha = 0.035f), Offset(0f, y), Offset(size.width, y), 1f); y += step }
            }
            content()
        }
    }

    @Composable override fun Header(m: HomeModel) {
        val c = if (m.s.alarm) Theme.danger else Theme.accentText
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(m.s.name.uppercase(), style = glow(Theme.textPrimary), fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp,
                    color = Theme.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("[ ${m.statusText.uppercase()} ]", style = glow(c), fontSize = 16.sp, color = c)
                Text("> ${m.freshness}", fontFamily = mono, fontSize = 13.sp, color = Theme.textSecondary)
                ErrorLine(m)
            }
            SettingsButton(m, shape) { outline() }
        }
    }

    @Composable override fun Hero(m: HomeModel) {
        Box(Modifier.fillMaxWidth().then(brackets(if (m.s.alarm) Theme.danger else Theme.accent)).padding(10.dp)) {
            CarHero(m.s, m.hazard, m.photo, cause = m.store.alarmCause, shakeKey = m.store.shakeKey, height = 210)
        }
    }

    @Composable override fun Sensors(m: HomeModel) {
        val s = m.s
        Column(Modifier.fillMaxWidth().then(brackets()).padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Reading("САЛОН", tempText(s.cabinTemp) + "C", Modifier.weight(1f))
                Reading("ДВИГАТЕЛЬ", tempText(s.engineTemp) + "C", Modifier.weight(1f), if (s.engineRunning) Theme.info else Theme.accentText)
                Reading("АККУМУЛЯТОР", voltText(s.batteryVoltage) + " В", Modifier.weight(1f),
                    levelColor(com.vladislav.carcontrol.data.Levels.battery(s), Theme.accentText))
            }
            ExtrasRow(s, mono = true, upper = true, fontSize = 14, separator = "|", modifier = Modifier.padding(top = 10.dp))
        }
    }

    @Composable private fun Reading(label: String, value: String, modifier: Modifier, c: Color = Theme.accentText) {
        Column(modifier) {
            FitText(label, 12.sp, fontFamily = mono, color = Theme.textSecondary, letterSpacing = 1.sp)
            FitText(value, 26.sp, style = glow(c), color = c)
        }
    }

    @Composable override fun Primary(m: HomeModel) {
        BigButtons(m.big, 12.dp) { a, mod ->
            val c = when { !a.enabled -> Theme.textTertiary; a.active -> a.activeColor; else -> Theme.accent }
            Column(mod.heightIn(min = 96.dp).pressable(enabled = a.enabled && !a.busy, onClick = a.onClick)
                .then(outline(c)).background(if (a.active) c.copy(alpha = 0.12f) else Color.Transparent).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom)) {
                if (a.busy) CircularProgressIndicator(Modifier.size(22.dp), color = c, strokeWidth = 1.5.dp)
                else Icon(a.icon, null, tint = c, modifier = Modifier.size(24.dp))
                Column {
                    Text(a.title.uppercase(), style = glow(c), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Theme.textPrimary, lineHeight = 18.sp)
                    a.caption?.let { Text(it, fontFamily = mono, fontSize = 13.sp, color = Theme.textSecondary, lineHeight = 16.sp) }
                }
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
                            val c = when { !a.enabled -> Theme.textTertiary; a.active -> a.activeColor; a.caution -> Theme.warning; else -> Theme.accent }
                            Column(Modifier.width(cell).pressable(enabled = a.enabled && !a.busy, onClick = a.onClick),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(56.dp).then(outline(c)), contentAlignment = Alignment.Center) {
                                    if (a.busy) CircularProgressIndicator(Modifier.size(20.dp), color = c, strokeWidth = 1.5.dp)
                                    else Icon(a.icon, null, tint = c, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.height(6.dp))
                                FitText(a.title.uppercase(), 13.sp, fontFamily = mono, color = if (a.enabled) Theme.textPrimary else Theme.textTertiary,
                                    textAlign = TextAlign.Center, maxLines = 2, lineHeight = 15.sp)
                            }
                        }
                    }
                }
            }
        }
        EditChip(m, shape) { outline(Theme.textSecondary) }
    }

    @Composable override fun MiniMap(m: HomeModel) =
        MiniMapCard(m.store, { m.open(Route.MAP) }, container = outline(), mapShape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))

    @Composable override fun Events(m: HomeModel) {
        Column(Modifier.fillMaxWidth().then(outline())) {
            EventsList(m, title = "СОБЫТИЯ", titleStyle = glow(Theme.textPrimary))
        }
    }
}
