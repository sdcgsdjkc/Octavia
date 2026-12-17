package com.vladislav.carcontrol.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.ui.Route
import com.vladislav.carcontrol.ui.components.pressable
import com.vladislav.carcontrol.ui.components.FitText
import com.vladislav.carcontrol.ui.home.CarHero
import com.vladislav.carcontrol.ui.map.MiniMapCard
import com.vladislav.carcontrol.ui.theme.Theme
import com.vladislav.carcontrol.ui.theme.ensureContrast
import kotlin.math.cos
import kotlin.math.sin

/** «Приборная панель»: шлифованный металл, стрелочные приборы в хромовых ободках, кнопка-брелок. Только тёмный. */
object DashboardDesign : HomeDesign() {
    private val chrome = listOf(Color(0xFF8E939B), Color(0xFFE6E9EE), Color(0xFF5E636B), Color(0xFFC9CED6), Color(0xFF8E939B))

    @Composable private fun metalPanel(radius: Dp = 22.dp): Modifier {
        val shape = RoundedCornerShape(radius)
        return Modifier.clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF26282D), Color(0xFF1A1C20))))
            .border(1.dp, Brush.linearGradient(listOf(Color(0x55FFFFFF), Color(0x11FFFFFF), Color(0x33FFFFFF))), shape)
    }

    @Composable override fun Background(content: @Composable BoxScope.() -> Unit) {
        val noise = remember { Textures.tiled(Textures.noise) }
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF202226), Color(0xFF111215), Color(0xFF1B1D21)),
            start = Offset.Zero, end = Offset.Infinite))) {
            StaticLayer { drawRect(noise) }
            // тёплый отсвет подсветки приборов
            StaticLayer { drawRect(Brush.radialGradient(listOf(Color(0x22FF9A3C), Color.Transparent), Offset(size.width / 2, size.height * 0.42f), size.width * 0.8f)) }
            content()
        }
    }

    @Composable override fun Header(m: HomeModel) {
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(m.s.name.uppercase(), fontSize = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp,
                    color = Theme.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val c by animateColorAsState(m.stateColor, label = "led")
                    Box(Modifier.size(9.dp).clip(CircleShape).background(c).border(1.dp, c.copy(alpha = 0.4f), CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(m.statusText.uppercase(), fontSize = 15.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Medium,
                        color = if (m.s.alarm) Theme.danger else Theme.accentText)
                    Text("  ${m.freshness}", fontSize = 13.sp, color = Theme.textSecondary, maxLines = 1)
                }
                ErrorLine(m)
            }
            SettingsButton(m) { Modifier.background(Brush.sweepGradient(chrome)).padding(3.dp).clip(CircleShape).background(Color(0xFF1C1E22)) }
        }
    }

    @Composable override fun Hero(m: HomeModel) {
        Box(Modifier.fillMaxWidth().then(metalPanel(28.dp)).padding(8.dp)) { CarHero(m.s, m.hazard, m.photo, cause = m.store.alarmCause, shakeKey = m.store.shakeKey, height = 210) }
    }

    @Composable override fun Sensors(m: HomeModel) {
        val s = m.s
        Column(Modifier.fillMaxWidth().then(metalPanel()).padding(vertical = 14.dp, horizontal = 8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Gauge("САЛОН", s.cabinTemp?.toFloat(), -30f, 60f, "°", tempText(s.cabinTemp), Modifier.weight(1f))
                Gauge("ДВИГАТЕЛЬ", s.engineTemp?.toFloat(), -30f, 120f, "°", tempText(s.engineTemp), Modifier.weight(1f), redFrom = 105f)
                Gauge("АККУМУЛЯТОР", s.batteryVoltage?.toFloat(), 10f, 15f, " В", voltText(s.batteryVoltage), Modifier.weight(1f), redBelow = 12f,
                    alert = com.vladislav.carcontrol.data.Levels.battery(s))
            }
            ExtrasRow(s, center = true, modifier = Modifier.padding(top = 10.dp, start = 8.dp, end = 8.dp))
        }
    }

    /** Стрелочный прибор: хромовый ободок, шкала с рисками, стрелка (анимируется только при смене значения). */
    @Composable private fun Gauge(label: String, value: Float?, min: Float, max: Float, unit: String, text: String, modifier: Modifier,
                                  redFrom: Float? = null, redBelow: Float? = null, alert: com.vladislav.carcontrol.data.Level = com.vladislav.carcontrol.data.Level.OK) {
        val frac by animateFloatAsState(((value ?: min) - min) / (max - min), tween(700), label = "needle")
        // мало — стрелка и значение красные (внимание — янтарные)
        val accent = levelColor(alert, Theme.accent)
        val valueColor = levelColor(alert, Theme.textPrimary)
        val danger = Theme.danger
        val ink = Theme.textPrimary
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth(0.92f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2
                    val c = Offset(size.width / 2, size.height / 2)
                    drawCircle(Brush.sweepGradient(chrome, c), r, c)
                    drawCircle(Brush.radialGradient(listOf(Color(0xFF26282C), Color(0xFF0E0F11)), c, r), r * 0.88f, c)
                    // шкала: 270°, от 135° по часовой
                    val start = 135f; val sweep = 270f
                    for (i in 0..20) {
                        val a = Math.toRadians((start + sweep * i / 20).toDouble())
                        val major = i % 5 == 0
                        val v = min + (max - min) * i / 20f
                        val red = (redFrom != null && v >= redFrom) || (redBelow != null && v < redBelow)
                        val r1 = r * (if (major) 0.66f else 0.72f); val r2 = r * 0.8f
                        drawLine(if (red) danger else ink.copy(alpha = if (major) 0.9f else 0.5f),
                            Offset(c.x + r1 * cos(a).toFloat(), c.y + r1 * sin(a).toFloat()),
                            Offset(c.x + r2 * cos(a).toFloat(), c.y + r2 * sin(a).toFloat()), if (major) 2.5f else 1.4f)
                    }
                    if (value != null) rotate(start + sweep * frac.coerceIn(0f, 1f), c) {
                        drawLine(accent.copy(alpha = 0.35f), c, Offset(c.x + r * 0.74f, c.y), 9f, StrokeCap.Round)
                        drawLine(accent, c, Offset(c.x + r * 0.74f, c.y), 3.5f, StrokeCap.Round)
                    }
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFDADDE2), Color(0xFF5A5E65)), c, r * 0.1f), r * 0.1f, c)
                }
                FitText(text, 15.sp, fontWeight = if (alert == com.vladislav.carcontrol.data.Level.OK) FontWeight.Medium else FontWeight.Bold, color = valueColor,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp))
            }
            Spacer(Modifier.height(4.dp))
            FitText(label, 13.sp, letterSpacing = 1.2.sp, color = Theme.textSecondary)
            @Suppress("UNUSED_EXPRESSION") unit
        }
    }

    @Composable override fun Primary(m: HomeModel) {
        val big = m.big
        if (big.isEmpty()) return
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            big.forEach { a -> FobButton(a, m, if (a.action == com.vladislav.carcontrol.ui.home.CarAction.SECURITY) 132.dp else 104.dp, Modifier.weight(1f)) }
        }
    }

    /** Круглая кнопка-брелок: хромовый ободок, резиновая середина, светодиодное кольцо статуса. */
    @Composable private fun FobButton(a: ActionSpec, m: HomeModel, size: Dp, modifier: Modifier) {
        val security = a.action == com.vladislav.carcontrol.ui.home.CarAction.SECURITY
        // красный светодиод — только тревога; под охраной — цвет охраны, снята — серый; двигатель — синий, когда работает
        val led by animateColorAsState(when {
            !a.enabled -> Color(0xFF3A3C40)
            security && m.s.alarm -> Theme.danger
            security && a.active -> a.activeColor
            security -> Color(0xFF5A5E65)
            a.active -> Theme.info
            else -> Color(0xFF3A3C40)
        }, label = "led")
        Column(modifier.pressable(enabled = a.enabled && !a.busy, onClick = a.onClick), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(size), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = this.size.minDimension / 2; val c = center
                    drawCircle(led.copy(alpha = 0.28f), r, c)
                    drawCircle(Brush.sweepGradient(chrome, c), r * 0.9f, c)
                    drawCircle(led, r * 0.8f, c, style = Stroke(r * 0.05f))
                    drawCircle(Brush.radialGradient(listOf(Color(0xFF34363B), Color(0xFF151619)), Offset(c.x - r * 0.2f, c.y - r * 0.25f), r), r * 0.74f, c)
                }
                if (a.busy) CircularProgressIndicator(Modifier.size(size * 0.3f), color = Theme.textPrimary, strokeWidth = 2.dp)
                else Icon(a.icon, null, tint = if (a.enabled) Theme.textPrimary else Theme.textTertiary, modifier = Modifier.size(size * 0.32f))
            }
            Spacer(Modifier.height(8.dp))
            FitText(a.title.uppercase(), 14.sp, letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, textAlign = TextAlign.Center,
                color = if (a.enabled) Theme.textPrimary else Theme.textTertiary)
            a.caption?.let { Text(it, fontSize = 14.sp, textAlign = TextAlign.Center, color = if (a.active) Theme.accentText else Theme.textSecondary) }
        }
    }

    @Composable override fun Secondary(m: HomeModel) {
        val small = m.small
        val per = smallPerRow()
        if (small.isNotEmpty()) BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cell = maxWidth / per
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                small.chunked(per).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        row.forEach { a -> Box(Modifier.width(cell), contentAlignment = Alignment.Center) { ChromeButton(a, m) } }
                    }
                }
            }
        }
        EditChip(m) { metalPanel(24.dp) }
    }

    @Composable private fun ChromeButton(a: ActionSpec, m: HomeModel) {
        val tint = when { !a.enabled -> Theme.textTertiary; a.active -> ensureContrast(a.activeColor, Theme.background)
            a.caution -> ensureContrast(Theme.warning, Theme.background); else -> Theme.textPrimary }
        Column(Modifier.fillMaxWidth().pressable(enabled = a.enabled && !a.busy, onClick = a.onClick), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(58.dp).clip(CircleShape).background(Brush.sweepGradient(chrome)).padding(3.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF34363B), Color(0xFF17181B)))), contentAlignment = Alignment.Center) {
                if (a.busy) CircularProgressIndicator(Modifier.size(22.dp), color = Theme.textPrimary, strokeWidth = 2.dp)
                else Icon(a.icon, null, tint = tint, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(6.dp))
            FitText(a.title, 14.sp, color = if (a.enabled) Theme.textPrimary else Theme.textTertiary, textAlign = TextAlign.Center, maxLines = 2, lineHeight = 17.sp)
        }
    }

    @Composable override fun MiniMap(m: HomeModel) = MiniMapCard(m.store, { m.open(Route.MAP) }, container = metalPanel())

    @Composable override fun Events(m: HomeModel) {
        Column(Modifier.fillMaxWidth().then(metalPanel())) { EventsList(m) }
    }

    @Suppress("unused") private val mono = FontFamily.Monospace
}
