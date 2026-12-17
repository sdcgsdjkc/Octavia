package com.vladislav.carcontrol.ui.design

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.data.CarState
import com.vladislav.carcontrol.data.Level
import com.vladislav.carcontrol.data.Levels
import com.vladislav.carcontrol.ui.Fmt
import com.vladislav.carcontrol.ui.theme.Theme

/** Одно доп. показание (топливо, пробег, GSM, баланс) с уровнем и действием по нажатию. */
data class Reading(val text: String, val level: Level, val url: String? = null)

/** Уровень связи сигнализации словами (GSM 0…30). */
fun signalText(level: Int): String {
    val pct = ((level - 1) * 100 / 29).coerceIn(0, 100)
    return "Связь: " + when { pct >= 60 -> "хорошая"; pct >= 30 -> "средняя"; else -> "слабая" }
}

/** Топливо, пробег, связь, баланс — простыми словами; «мало» — с подсказкой, что делать. */
fun readings(s: CarState): List<Reading> = buildList {
    val fuelLevel = Levels.fuel(s)
    val fuel = s.fuelPercent?.let { "≈ $it%" } ?: s.fuelLitres?.let { "${it.toInt()} л" }
    if (fuel != null) add(Reading(if (fuelLevel == Level.OK) "Топливо $fuel" else "Мало топлива: $fuel", fuelLevel))
    val bat = Levels.battery(s)
    if (bat != Level.OK && s.batteryVoltage != null) {
        val v = String.format(com.vladislav.carcontrol.ui.RU, "%.1f", s.batteryVoltage)
        add(Reading(if (s.engineRunning) "Аккумулятор плохо заряжается: $v В — покажите машину мастеру"
            else "Аккумулятор садится: $v В — заведите двигатель или зарядите", bat))
    }
    s.mileageKm?.let { add(Reading("${Fmt.thousands(it)} км", Level.OK)) }
    s.gsmLevel?.let { add(Reading(signalText(it), Level.OK)) }
    s.simBalance?.let {
        val low = Levels.balance(s)
        add(Reading(if (low == Level.OK) "Баланс сигнализации: $it" else "Баланс сигнализации: $it — пополните", low, s.paymentUrl))
    }
}

/** Цвет показания: мало — красный (danger), внимание — янтарь (warning), иначе — обычный. */
@Composable
fun levelColor(l: Level, normal: Color): Color = when (l) {
    Level.LOW -> Theme.danger
    Level.WARN -> Theme.warning
    Level.OK -> normal
}

/** Открыть оплату SIM в браузере. */
fun openUrl(ctx: Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/**
 * Строка доп. показаний для любого дизайна. «Мало» — красным и со значком ⚠;
 * [invert] — вместо цвета инверсная плашка (для ЖК). Баланс с ссылкой оплаты нажимается.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ExtrasRow(s: CarState, normal: Color = Theme.textSecondary, fontSize: Int = 14, upper: Boolean = false, mono: Boolean = false,
              bold: Boolean = false, separator: String = "·", center: Boolean = false, invert: Pair<Color, Color>? = null,
              prefix: List<Reading> = emptyList(), modifier: Modifier = Modifier) {
    val items = prefix + readings(s)
    if (items.isEmpty()) return
    val ctx = LocalContext.current
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = if (center) Arrangement.Center else Arrangement.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEachIndexed { i, r ->
            val low = r.level != Level.OK
            val fg = if (invert != null && low) invert.second else levelColor(r.level, normal)
            Row(Modifier
                .then(if (invert != null && low) Modifier.clip(RoundedCornerShape(3.dp)).background(invert.first).padding(horizontal = 4.dp) else Modifier)
                .then(if (r.url != null) Modifier.clickable { openUrl(ctx, r.url) } else Modifier),
                verticalAlignment = Alignment.CenterVertically) {
                if (low) {
                    Icon(Icons.Rounded.Warning, null, tint = fg, modifier = Modifier.size((fontSize + 1).dp))
                    Spacer(Modifier.width(3.dp))
                }
                Text(if (upper) r.text.uppercase() else r.text, fontSize = fontSize.sp, color = fg,
                    fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
                    fontWeight = if (low || bold) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f, fill = false))
                // разделитель держится за своим показанием — не начинает новую строку
                if (i < items.lastIndex) Text("  $separator  ", fontSize = fontSize.sp, color = normal.copy(alpha = 0.6f),
                    fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default)
            }
        }
    }
}
