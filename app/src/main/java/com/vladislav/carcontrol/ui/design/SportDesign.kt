package com.vladislav.carcontrol.ui.design

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.ui.Route
import com.vladislav.carcontrol.ui.components.pressable
import com.vladislav.carcontrol.ui.components.FitText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.TextStyle
import com.vladislav.carcontrol.ui.home.CarHero
import com.vladislav.carcontrol.ui.map.MiniMapCard
import com.vladislav.carcontrol.ui.theme.Theme
import com.vladislav.carcontrol.ui.theme.onColor

/** «Спорт / контраст»: карбон, рубленые углы, жирный узкий шрифт, красный или жёлтый акцент. Только тёмный. */
object SportDesign : HomeDesign() {
    private val cut = CutCornerShape(topStart = 18.dp, bottomEnd = 18.dp)
    private val cutSmall = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp)

    @Composable private fun panel(shape: androidx.compose.ui.graphics.Shape = cut): Modifier =
        Modifier.clip(shape).background(Brush.verticalGradient(listOf(Color(0xF0202022), Color(0xF0141415))))
            .border(1.dp, Color(0x26FFFFFF), shape)

    @Composable override fun Background(content: @Composable BoxScope.() -> Unit) {
        val carbon = remember { Textures.tiled(Textures.carbon) }
        Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0C))) {
            StaticLayer { drawRect(carbon) }
            StaticLayer { drawRect(Brush.verticalGradient(listOf(Color(0x66000000), Color(0x00000000), Color(0x99000000)))) }
            content()
        }
    }

    @Composable private fun Stripes(modifier: Modifier = Modifier) {
        val c = Theme.accent
        Canvas(modifier.size(width = 64.dp, height = 18.dp)) { sportStripes(c, count = 3, w = 12.dp.toPx(), gap = 6.dp.toPx()) }
    }

    @Composable override fun Header(m: HomeModel) {
        Column(Modifier.padding(top = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(m.s.name.uppercase(), fontSize = 34.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, letterSpacing = (-1).sp,
                    color = Theme.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                SettingsButton(m, cutSmall) { panel(cutSmall) }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // красная плашка — только тревога; под охраной — тёмная с цветом охраны и замком
                val bg = if (m.s.alarm) Theme.danger else Color(0xFF2A2A2D)
                val fg = if (m.s.alarm) Theme.onDanger else if (m.s.armed) secureColor(Theme.tokens) else Theme.textPrimary
                Row(Modifier.clip(cutSmall).background(bg).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (m.s.alarm) Icons.Rounded.Warning else if (m.s.armed) Icons.Rounded.Lock
                        else Icons.Rounded.LockOpen, null, tint = fg, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(m.statusText.uppercase(), fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp, color = fg)
                }
                Spacer(Modifier.width(10.dp))
                Text(m.freshness.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Theme.textSecondary, letterSpacing = 0.5.sp)
                Spacer(Modifier.weight(1f))
                Stripes()
            }
            ErrorLine(m)
        }
    }

    @Composable override fun Hero(m: HomeModel) {
        Box(Modifier.fillMaxWidth().then(panel()).border(if (m.s.alarm) 2.dp else 0.dp, if (m.s.alarm) Theme.danger else Color.Transparent, cut)
            .padding(8.dp)) {
            CarHero(m.s, m.hazard, m.photo, cause = m.store.alarmCause, shakeKey = m.store.shakeKey, height = 210)
            Stripes(Modifier.align(Alignment.BottomEnd).padding(4.dp))
        }
    }

    @Composable override fun Sensors(m: HomeModel) {
        val s = m.s
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Block("САЛОН", tempText(s.cabinTemp), Modifier.weight(1f))
                Block("ДВИГАТЕЛЬ", tempText(s.engineTemp), Modifier.weight(1f), if (s.engineRunning) Theme.info else Theme.textPrimary)
                Block("АККУМУЛЯТОР", voltText(s.batteryVoltage) + if (s.batteryVoltage != null) " В" else "", Modifier.weight(1f), levelColor(com.vladislav.carcontrol.data.Levels.battery(s), Theme.textPrimary))
            }
            ExtrasRow(s, upper = true, bold = true, fontSize = 14, separator = "/", modifier = Modifier.padding(top = 8.dp, start = 4.dp))
        }
    }

    @Composable private fun Block(label: String, value: String, modifier: Modifier, c: Color = Theme.textPrimary) {
        Column(modifier.then(panel(cutSmall)).padding(horizontal = 12.dp, vertical = 10.dp)) {
            FitText(label, 12.sp, fontWeight = FontWeight.Bold, color = Theme.accentText, letterSpacing = 1.sp)
            FitText(value, 30.sp, fontWeight = FontWeight.Black, style = TextStyle(fontStyle = FontStyle.Italic), color = c, letterSpacing = (-1).sp)
        }
    }

    @Composable override fun Primary(m: HomeModel) {
        BigButtons(m.big, 10.dp) { a, mod ->
            val on = a.active && a.enabled
            val bg = if (on) a.activeColor else Color(0xFF1C1C1E)
            val fg = when { !a.enabled -> Theme.textTertiary; on -> a.activeColor.onColor(); else -> Theme.textPrimary }
            Row(mod.heightIn(min = 84.dp).pressable(enabled = a.enabled && !a.busy, onClick = a.onClick)
                .clip(cut).background(bg).border(1.dp, if (on) Color.Transparent else Color(0x33FFFFFF), cut).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (a.busy) CircularProgressIndicator(Modifier.size(24.dp), color = fg, strokeWidth = 2.5.dp)
                else Icon(a.icon, null, tint = fg, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(a.title.uppercase(), fontSize = 16.sp, fontWeight = FontWeight.Black, color = fg, letterSpacing = (-0.3).sp, lineHeight = 18.sp)
                    a.caption?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fg.copy(alpha = 0.85f), lineHeight = 16.sp) }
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
                            val c = when { !a.enabled -> Theme.textTertiary; a.active -> a.activeColor; a.caution -> Theme.warning; else -> Theme.textPrimary }
                            Column(Modifier.width(cell).pressable(enabled = a.enabled && !a.busy, onClick = a.onClick),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(58.dp).then(panel(cutSmall)), contentAlignment = Alignment.Center) {
                                    if (a.busy) CircularProgressIndicator(Modifier.size(20.dp), color = c, strokeWidth = 2.dp)
                                    else Icon(a.icon, null, tint = c, modifier = Modifier.size(26.dp))
                                }
                                Spacer(Modifier.height(6.dp))
                                FitText(a.title.uppercase(), 13.sp, fontWeight = FontWeight.Black, color = if (a.enabled) Theme.textPrimary else Theme.textTertiary,
                                    textAlign = TextAlign.Center, maxLines = 2, lineHeight = 15.sp)
                            }
                        }
                    }
                }
            }
        }
        EditChip(m, cutSmall) { panel(cutSmall) }
    }

    @Composable override fun MiniMap(m: HomeModel) = MiniMapCard(m.store, { m.open(Route.MAP) }, container = panel(),
        mapShape = CutCornerShape(topStart = 18.dp))

    @Composable override fun Events(m: HomeModel) {
        Column(Modifier.fillMaxWidth().then(panel())) {
            Box(Modifier.fillMaxWidth().height(4.dp).background(Theme.accent))
            EventsList(m)
        }
    }
}
