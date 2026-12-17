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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.ui.Fmt
import com.vladislav.carcontrol.ui.Route
import com.vladislav.carcontrol.ui.components.pressable
import com.vladislav.carcontrol.ui.components.FitText
import androidx.compose.foundation.layout.heightIn
import com.vladislav.carcontrol.ui.map.MiniMapCard
import com.vladislav.carcontrol.ui.theme.Theme

/**
 * «Ретро-брелок LCD»: зелёный ЖК-экран брелока с сегментами — пиктограмма машины (двери, багажник, капот),
 * поворотники мигают при аварийке, замок, температура. Вокруг — «пластик» и резиновые кнопки. Один режим.
 */
object LcdDesign : HomeDesign() {
    private val lcd = Color(0xFFB8C4A0)
    private val lcdDark = Color(0xFFA5B28A)
    private val ink = Color(0xFF1E2A16)
    private val ghost = ink.copy(alpha = 0.09f)
    private val mono = FontFamily.Monospace
    private val plastic = listOf(Color(0xFF2E312C), Color(0xFF1F211D))

    @Composable private fun plasticPanel(): Modifier {
        val shape = RoundedCornerShape(20.dp)
        return Modifier.clip(shape).background(Brush.verticalGradient(plastic))
            .border(1.dp, Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x08FFFFFF))), shape)
    }

    @Composable override fun Background(content: @Composable BoxScope.() -> Unit) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF262824), Color(0xFF181A16)))), content = content)
    }

    @Composable override fun Header(m: HomeModel) {
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(m.s.name.uppercase(), fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = 2.sp,
                    color = Theme.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (m.s.alarm) Text("ТРЕВОГА!", fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Theme.danger)
                Text("обновлено ${m.freshness}", fontSize = 14.sp, color = Theme.textSecondary)
                ErrorLine(m)
            }
            SettingsButton(m) { rubber() }
        }
    }

    /** ЖК-экран брелока. */
    @Composable override fun Hero(m: HomeModel) {
        val s = m.s
        val blink = m.hazard
        Box(Modifier.fillMaxWidth().then(plasticPanel())
            .then(if (s.alarm) Modifier.border(3.dp, Theme.danger, RoundedCornerShape(20.dp)) else Modifier).padding(12.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(Brush.verticalGradient(listOf(lcdDark, lcd, lcd, lcdDark)))
                .border(2.dp, Color(0xFF11130F), RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 10.dp)) {
                // верхняя строка сегментов: замок, связь, АКБ, время
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(22.dp)) { lockGlyph(s.armed) }
                    Spacer(Modifier.width(8.dp))
                    Canvas(Modifier.size(width = 26.dp, height = 16.dp)) { gsmBars(s.gsmLevel) }
                    Spacer(Modifier.weight(1f))
                    val bl = com.vladislav.carcontrol.data.Levels.battery(s)
                    Text("${voltText(s.batteryVoltage)} В", fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        color = if (bl != com.vladislav.carcontrol.data.Level.OK) lcd else ink,
                        modifier = if (bl != com.vladislav.carcontrol.data.Level.OK) Modifier.clip(RoundedCornerShape(3.dp)).background(ink).padding(horizontal = 3.dp) else Modifier)
                    Spacer(Modifier.width(12.dp))
                    Text(s.updatedAt?.let { Fmt.time(it) } ?: "--:--", fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ink)
                }
                // сегменты причины тревоги: горит сработавший датчик
                val cause = m.store.alarmCause
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(com.vladislav.carcontrol.data.AlarmCause.SHOCK, com.vladislav.carcontrol.data.AlarmCause.TILT,
                        com.vladislav.carcontrol.data.AlarmCause.MOVE).forEach { c ->
                        val on = s.alarm && cause == c
                        Text(c.lcd, fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (on) lcd else ghost,
                            modifier = if (on) Modifier.clip(RoundedCornerShape(3.dp)).background(ink).padding(horizontal = 4.dp) else Modifier.padding(horizontal = 4.dp))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.weight(1.35f).height(130.dp)) { carPictogram(s.doorsOpen, s.trunkOpen, s.hoodOpen, blink, s.engineRunning) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text(tempText(s.cabinTemp), fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 44.sp, color = ink, lineHeight = 46.sp)
                        FitText("ДВИГАТЕЛЬ ${tempText(s.engineTemp)}", 15.sp, fontFamily = mono, fontWeight = FontWeight.Bold, color = ink)
                    }
                }
                // нижняя строка — режим (тревога мигает вместе с аварийкой)
                val mode = when {
                    s.alarm -> if (blink) "!! ТРЕВОГА !!" else "   ТРЕВОГА   "
                    s.engineRunning -> "ДВИГАТЕЛЬ РАБОТАЕТ"
                    s.valetMode -> "РЕЖИМ СТО"
                    s.armed -> "ПОД ОХРАНОЙ"
                    else -> "ОХРАНА СНЯТА"
                }
                Text(mode, fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 2.sp,
                    color = if (s.alarm && !blink) ink.copy(alpha = 0.35f) else ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                val open = listOfNotNull("ДВЕРЬ".takeIf { s.doorsOpen }, "БАГАЖНИК".takeIf { s.trunkOpen }, "КАПОТ".takeIf { s.hoodOpen })
                // под охраной / тревога — инверсная плашка (серьёзно), без охраны — обычный текст
                val serious = s.armed || s.alarm
                if (open.isNotEmpty()) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("ОТКРЫТ: " + open.joinToString(" "), fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        color = if (serious) lcd else ink,
                        modifier = if (serious) Modifier.clip(RoundedCornerShape(3.dp)).background(ink).padding(horizontal = 6.dp) else Modifier)
                }
            }
        }
    }

    // ── сегменты ЖК ──

    private fun DrawScope.seg(on: Boolean) = if (on) ink else ghost

    private fun DrawScope.lockGlyph(armed: Boolean) {
        val w = size.width; val h = size.height
        drawRoundRect(ink, Offset(w * 0.15f, h * 0.45f), Size(w * 0.7f, h * 0.5f), CornerRadius(3f))
        val shackle = Path().apply {
            moveTo(w * 0.3f, h * 0.45f); lineTo(w * 0.3f, h * 0.25f)
            cubicTo(w * 0.3f, 0f, w * 0.7f, 0f, w * 0.7f, h * 0.25f)
            if (armed) lineTo(w * 0.7f, h * 0.45f) else lineTo(w * 0.7f, h * 0.3f)
        }
        drawPath(shackle, ink, style = Stroke(w * 0.1f))
    }

    private fun DrawScope.gsmBars(level: Int?) {
        val bars = ((level ?: 0) * 5 / 31).coerceIn(0, 5)
        val bw = size.width / 6
        for (i in 0 until 5) {
            val bh = size.height * (i + 1) / 5
            drawRect(if (i < bars) ink else ghost, Offset(i * (bw + bw / 4), size.height - bh), Size(bw, bh))
        }
    }

    /** Пиктограмма машины сверху (нос вправо): кузов, двери, багажник, капот, поворотники, выхлоп. */
    private fun DrawScope.carPictogram(doors: Boolean, trunk: Boolean, hood: Boolean, hazard: Boolean, engine: Boolean) {
        val w = size.width; val h = size.height
        fun x(f: Float) = w * f
        fun y(f: Float) = h * f
        val line = Stroke(w * 0.012f + 1.5f, cap = StrokeCap.Round)
        // колёса
        for ((cx, cy) in listOf(0.32f to 0.2f, 0.7f to 0.2f, 0.32f to 0.8f, 0.7f to 0.8f))
            drawRoundRect(ink, Offset(x(cx - 0.05f), y(cy - 0.06f)), Size(x(0.1f), y(0.12f)), CornerRadius(3f))
        // кузов
        drawRoundRect(lcd, Offset(x(0.2f), y(0.24f)), Size(x(0.62f), y(0.52f)), CornerRadius(x(0.06f)))
        drawRoundRect(ink, Offset(x(0.2f), y(0.24f)), Size(x(0.62f), y(0.52f)), CornerRadius(x(0.06f)), style = line)
        // крыша и стёкла
        drawRoundRect(ink, Offset(x(0.4f), y(0.33f)), Size(x(0.2f), y(0.34f)), CornerRadius(4f), style = line)
        drawLine(ink, Offset(x(0.6f), y(0.33f)), Offset(x(0.66f), y(0.3f)), line.width)
        drawLine(ink, Offset(x(0.6f), y(0.67f)), Offset(x(0.66f), y(0.7f)), line.width)
        // капот (сегмент спереди) и багажник (сзади)
        drawRoundRect(seg(hood), Offset(x(0.69f), y(0.32f)), Size(x(0.1f), y(0.36f)), CornerRadius(4f))
        drawRoundRect(seg(trunk), Offset(x(0.23f), y(0.32f)), Size(x(0.08f), y(0.36f)), CornerRadius(4f))
        // двери: закрыты — ровно по борту (бледно), открыты — отведены наружу и горят
        for (top in listOf(true, false)) for ((x0, x1) in listOf(0.4f to 0.5f, 0.5f to 0.6f)) {
            val yb = if (top) 0.24f else 0.76f
            if (doors) {
                val dy = if (top) -0.17f else 0.17f
                drawLine(ink, Offset(x(x1), y(yb)), Offset(x(x0 + 0.02f), y(yb + dy)), line.width * 1.6f)
            } else drawLine(ghost.copy(alpha = 0.3f), Offset(x(x0 + 0.01f), y(yb)), Offset(x(x1 - 0.01f), y(yb)), line.width * 1.6f)
        }
        // поворотники по углам — горят при аварийке
        for ((cx, cy, dir) in listOf(Triple(0.13f, 0.18f, -1f), Triple(0.13f, 0.82f, -1f), Triple(0.89f, 0.18f, 1f), Triple(0.89f, 0.82f, 1f))) {
            val p = Path().apply {
                moveTo(x(cx + dir * 0.05f), y(cy)); lineTo(x(cx - dir * 0.02f), y(cy - 0.09f)); lineTo(x(cx - dir * 0.02f), y(cy + 0.09f)); close()
            }
            drawPath(p, seg(hazard))
        }
        // выхлоп — двигатель работает
        for (i in 0..2) {
            val yy = y(0.42f + i * 0.08f)
            drawLine(seg(engine), Offset(x(0.04f), yy), Offset(x(0.16f), yy), line.width)
        }
    }

    // ── резиновые кнопки брелока ──

    @Composable private fun rubber(shape: androidx.compose.ui.graphics.Shape = CircleShape): Modifier =
        Modifier.clip(shape).background(Brush.verticalGradient(listOf(Color(0xFF494C45), Color(0xFF2A2C27))))
            .border(1.dp, Brush.verticalGradient(listOf(Color(0x40FFFFFF), Color(0x10000000))), shape)

    /** Датчики: вторая маленькая ЖК-строка (АКБ, топливо, пробег, баланс). */
    @Composable override fun Sensors(m: HomeModel) {
        if (readings(m.s).isEmpty()) return
        // «мало» на ЖК — инверсная плашка (без мигания)
        Box(Modifier.fillMaxWidth().then(plasticPanel()).padding(10.dp)) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(lcd).padding(horizontal = 10.dp, vertical = 8.dp)) {
                ExtrasRow(m.s, normal = ink, mono = true, upper = true, bold = true, separator = " ", center = true, invert = ink to lcd)
            }
        }
    }

    @Composable override fun Primary(m: HomeModel) {
        BigButtons(m.big, 14.dp) { a, mod ->
            val shape = RoundedCornerShape(32.dp)
            Row(mod.heightIn(min = 72.dp).pressable(enabled = a.enabled && !a.busy, onClick = a.onClick)
                .then(rubber(shape)).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                // «светодиод» кнопки
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (a.active) a.activeColor else Color(0xFF151614)))
                Spacer(Modifier.width(10.dp))
                if (a.busy) CircularProgressIndicator(Modifier.size(22.dp), color = Theme.textPrimary, strokeWidth = 2.dp)
                else Icon(a.icon, null, tint = if (a.enabled) Theme.textPrimary else Theme.textTertiary, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(a.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (a.enabled) Theme.textPrimary else Theme.textTertiary,
                        lineHeight = 18.sp)
                    a.caption?.let { Text(it, fontSize = 13.sp, color = Theme.textSecondary, lineHeight = 16.sp) }
                }
            }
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
                        row.forEach { a ->
                            Column(Modifier.width(cell).pressable(enabled = a.enabled && !a.busy, onClick = a.onClick),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(56.dp).then(rubber()), contentAlignment = Alignment.Center) {
                                    if (a.busy) CircularProgressIndicator(Modifier.size(20.dp), color = Theme.textPrimary, strokeWidth = 2.dp)
                                    else Icon(a.icon, null, tint = if (a.active) a.activeColor else if (!a.enabled) Theme.textTertiary
                                        else if (a.caution) Theme.warning else Theme.textPrimary, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.height(6.dp))
                                FitText(a.title, 14.sp, color = Theme.textSecondary, textAlign = TextAlign.Center, maxLines = 2, lineHeight = 17.sp)
                            }
                        }
                    }
                }
            }
        }
        EditChip(m) { rubber(RoundedCornerShape(50)) }
    }

    @Composable override fun MiniMap(m: HomeModel) = MiniMapCard(m.store, { m.open(Route.MAP) }, container = plasticPanel())

    @Composable override fun Events(m: HomeModel) {
        Column(Modifier.fillMaxWidth().then(plasticPanel())) { EventsList(m) }
    }
}
