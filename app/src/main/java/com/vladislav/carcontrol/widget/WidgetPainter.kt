package com.vladislav.carcontrol.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import com.vladislav.carcontrol.R
import com.vladislav.carcontrol.data.CarPhotoStore
import com.vladislav.carcontrol.data.Level
import com.vladislav.carcontrol.data.Levels
import com.vladislav.carcontrol.data.WidgetSnapshot
import com.vladislav.carcontrol.ui.Fmt
import com.vladislav.carcontrol.ui.RU
import com.vladislav.carcontrol.ui.home.CarArt
import com.vladislav.carcontrol.ui.home.CarRenders
import com.vladislav.carcontrol.ui.theme.ensureContrast

/** Тема виджета: как в приложении, всегда тёмная, всегда светлая. */
/** Тема виджета. По умолчанию — как в системе (тёмная/светлая тема телефона). */
enum class WidgetTheme(val title: String) { SYSTEM("Как в системе"), DARK("Всегда тёмный"), LIGHT("Всегда светлый") }

/** Цвета виджета (свои — виджет не зависит от выбранного дизайна приложения). */
data class WidgetColors(
    val light: Boolean,
    val bgTop: Int, val bgBottom: Int, val border: Int,
    val glow: Int, val shadow: Int,
    val text: Int, val text2: Int, val text3: Int,
    val amber: Int, val grey: Int, val red: Int, val blue: Int, val warn: Int,
) {
    companion object {
        fun dark() = WidgetColors(false,
            0xFF1E1F23.toInt(), 0xFF121315.toInt(), 0x14FFFFFF,
            0xFFFFAA50.toInt(), 0x99000000.toInt(),
            0xFFFFFFFF.toInt(), 0xA6FFFFFF.toInt(), 0x80FFFFFF.toInt(),
            0xFFFFB450.toInt(), 0xFFB8BAC0.toInt(), 0xFFFF5C54.toInt(), 0xFF6AAEFF.toInt(), 0xFFE6C78C.toInt())

        fun light(): WidgetColors {
            val bg = Color(0xFFEEEEF1)
            fun c(v: Long) = ensureContrast(Color(v), bg, 4.5f).toArgb()
            return WidgetColors(true,
                0xFFF4F4F6.toInt(), 0xFFE9E9EC.toInt(), 0x1A000000,
                0xFFFFA040.toInt(), 0x40000000,
                0xFF16171A.toInt(), c(0xFF55575C), c(0xFF6E7076),
                c(0xFFB86A00), c(0xFF5F6268), c(0xFFC8261B), c(0xFF1F5FCC), c(0xFF8A5A00))
        }
    }
}

/**
 * Виджет рисуется целиком в картинку: скруглённый фон (на всех версиях Android), свечение,
 * крупная машина, плашка статуса, тонкие крупные цифры. Glance лишь показывает её и ловит нажатия.
 */
object WidgetPainter {
    enum class Kind { SMALL, MEDIUM }
    private enum class Mode { SMALL, COMPACT, COLUMNS, TALL }

    /** Вписать картинку с пропорцией [aspect] в [area] по центру (как ContentScale.Fit). */
    private fun fit(aspect: Float, area: RectF): RectF {
        val wFit = minOf(area.width(), area.height() * aspect)
        val hFit = wFit / aspect
        val l = area.centerX() - wFit / 2; val t = area.centerY() - hFit / 2
        return RectF(l, t, l + wFit, t + hFit)
    }

    /**
     * Блок значений снизу слева: в ряд, если влезает в [maxW]; иначе 2+1; иначе столбиком.
     * [singleLine] — компактный вид (без подписей под числами при нехватке места не обрезаем: уменьшаем шрифт).
     */
    private fun valuesBlock(cv: Canvas, vals: List<Triple<String, String, Int>>, x: Float, bottom: Float, maxW: Float,
                            valueSp: Float, c: WidgetColors, d: Float, singleLine: Boolean = false, capScale: Float = 1f) {
        val thin = Typeface.create("sans-serif-light", Typeface.NORMAL)
        val vp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = thin }
        val cp = Paint(Paint.ANTI_ALIAS_FLAG)
        val gap = (if (singleLine) 8 else 10) * d
        var size = valueSp * d
        var capSize = 11 * d * capScale
        fun colW(v: String, cap: String): Float { vp.textSize = size; cp.textSize = capSize; return maxOf(vp.measureText(v), cp.measureText(cap)) }
        fun rowW(items: List<Triple<String, String, Int>>) = items.sumOf { colW(it.first, it.second).toDouble() }.toFloat() + gap * (items.size - 1)
        // компактный вид — строго одна строка: уменьшаем числа и подписи, но не обрезаем
        if (singleLine) while (rowW(vals) > maxW && size > 11 * d) { size -= d; capSize = maxOf(9 * d, size * 0.6f) }
        // не влезает даже столбиком — уменьшаем подписи и числа, но не обрезаем
        while (vals.maxOf { colW(it.first, it.second) } > maxW && size > 11 * d) { size -= d; capSize = maxOf(9 * d, capSize - 0.5f * d) }
        val rowH = size * 1.05f + capSize + 3 * d
        val rows: List<List<Triple<String, String, Int>>> = when {
            singleLine || rowW(vals) <= maxW -> listOf(vals)
            rowW(vals.take(2)) <= maxW -> listOf(vals.take(2), vals.drop(2))
            else -> vals.map { listOf(it) }
        }
        var y = bottom - rowH * rows.size
        for (row in rows) {
            var cx = x
            for ((v, cap, col) in row) {
                val cw = colW(v, cap)
                text(cv, v, cx, y + size * 0.95f, size, col, thin)
                text(cv, cap, cx, y + size * 0.95f + capSize + 3 * d, capSize, c.text3, Typeface.DEFAULT)
                cx += cw + gap
            }
            y += rowH
        }
    }

    /** «обн. 16:18» сегодня, «обн. 14 дек 16:18» — раньше; старше часа — «устарело». */
    fun updatedLabel(t: Long?, now: Long): Pair<String, Boolean> {
        if (t == null) return "нет данных" to true
        val today = Fmt.dayKey(t) == Fmt.dayKey(now)
        val stamp = if (today) Fmt.time(t) else java.text.SimpleDateFormat("d MMM HH:mm", RU).format(java.util.Date(t)).replace(".", "")
        val stale = now - t > 3_600_000L
        return (if (stale) "$stamp · устарело" else "обн. $stamp") to stale
    }

    /**
     * [fontScale] — крупный шрифт телефона: подписи растут (до 1,3×), но так, чтобы всё влезало.
     * [flash] — короткая подсказка на кнопке «Обновить» («Данные свежие», «Не удалось обновить»).
     */
    fun render(ctx: Context, s: WidgetSnapshot, c: WidgetColors, wDp: Float, hDp: Float, density: Float, kind: Kind,
               refreshing: Boolean = false, now: Long = System.currentTimeMillis(), fontScale: Float = 1f, flash: String? = null): Bitmap {
        val d = density
        val fs = fontScale.coerceIn(1f, 1.3f)
        val w = (wDp * d).toInt().coerceAtLeast(1); val h = (hDp * d).toInt().coerceAtLeast(1)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = 24 * d
        val box = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val clip = Path().apply { addRoundRect(box, r, r, Path.Direction.CW) }

        val pad = 16 * d
        val (statusText, statusColor, icon) = status(s, c)
        val car = carBitmap(ctx, s)
        val aspect = car.width.toFloat() / car.height

        // Раскладка среднего по НАСТОЯЩЕМУ размеру: низкий (< 150 dp) — компактный, высокий (> 260 dp) — машина сверху
        // во всю ширину, иначе две колонки: слева текст, справа машина по центру своей колонки. Машина текст не перекрывает.
        val mode = when {
            kind == Kind.SMALL -> Mode.SMALL
            hDp < 150 -> Mode.COMPACT
            hDp > 260 -> Mode.TALL
            else -> Mode.COLUMNS
        }
        val topRow = pad + 48 * d * fs                  // ниже кнопки «Обновить» и строки «обн. …»
        val carArea = when (mode) {
            Mode.SMALL -> RectF(4 * d, h * 0.26f + (fs - 1f) * 60 * d, w - 4 * d, h - 30 * d)
            Mode.COMPACT -> RectF(w * 0.54f, topRow - 4 * d, w - 6 * d, h - 6 * d)
            Mode.COLUMNS -> RectF(w * 0.46f, topRow, w - 8 * d, h - 10 * d)
            Mode.TALL -> RectF(pad, pad + 24 * d, w - pad, h * 0.58f)
        }
        val carRect = fit(aspect, carArea)

        // фон: градиент + свечение за машиной
        cv.save(); cv.clipPath(clip)
        p.shader = LinearGradient(0f, 0f, w * 0.6f, h.toFloat(), c.bgTop, c.bgBottom, Shader.TileMode.CLAMP)
        cv.drawRect(box, p)
        val glowColor = if (s.alarm) c.red else c.glow
        val ga = if (c.light) 0x2E else 0x52
        p.shader = RadialGradient(carRect.centerX(), carRect.centerY() + carRect.height() * 0.15f, maxOf(carRect.width() * 0.75f, 1f),
            intArrayOf((ga shl 24) or (glowColor and 0xFFFFFF), 0x00000000), null, Shader.TileMode.CLAMP)
        cv.drawRect(box, p)
        p.shader = null
        // тень на земле и машина
        val gy = carRect.bottom - carRect.height() * 0.07f
        p.shader = RadialGradient(carRect.centerX(), gy, carRect.width() * 0.45f, intArrayOf(c.shadow, 0x00000000), null, Shader.TileMode.CLAMP)
        cv.save(); cv.scale(1f, 0.16f, carRect.centerX(), gy)
        cv.drawCircle(carRect.centerX(), gy, carRect.width() * 0.45f, p)
        cv.restore(); p.shader = null
        cv.drawBitmap(car, null, carRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        cv.restore()

        // кромка 1 dp
        p.style = Paint.Style.STROKE; p.strokeWidth = d; p.color = c.border
        cv.drawRoundRect(RectF(d / 2, d / 2, w - d / 2, h - d / 2), r, r, p)
        p.style = Paint.Style.FILL

        when (kind) {
            Kind.MEDIUM -> {
                val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                val leftW = when (mode) { Mode.COMPACT -> w * 0.54f; Mode.COLUMNS -> w * 0.46f; else -> w.toFloat() } - pad
                // кнопка «Обновить» с подписью — справа сверху (по ней нажимают; зона нажатия — в CarWidget)
                val btnLabel = when { refreshing -> "Обновляю…"; flash != null -> flash; else -> "Обновить" }
                val btnW = refreshPill(ctx, cv, w - pad, pad - 4 * d, btnLabel, c, d, fs)
                val (upd, stale) = updatedLabel(s.updatedAt, now)
                val nameMaxW = minOf(leftW, w - 2 * pad - btnW - 8 * d)
                // «обн. …» — под кнопкой, справа, над машиной (не мешает цифрам слева)
                val rightColW = if (mode == Mode.TALL) w - 2 * pad - 4 * d else w - pad - (leftW + pad) - 4 * d
                textRightFit(cv, upd, w - pad, pad - 4 * d + 28 * d * fs + 14 * d * fs, 11.5f * d * fs, if (stale) c.warn else c.text3, rightColW)
                val note = when {
                    s.alarm && s.alarmReason != null -> s.alarmReason to c.red
                    s.doorsOrTrunkOpen || s.hoodOpen -> com.vladislav.carcontrol.ui.home.openText(s.doorsOpen, s.trunkOpen, s.hoodOpen) to
                        (if (s.armed || s.alarm) c.red else c.text2)
                    !s.online -> "Машина не на связи" to c.warn
                    else -> null
                }
                val values = listOf(
                    Triple(s.cabinTemp?.let { "$it°" } ?: "—", "Салон", c.text),
                    Triple(s.engineTemp?.let { "$it°" } ?: "—", "Двигатель", if (s.engineRunning) c.blue else c.text),
                    Triple(s.batteryVoltage?.let { String.format(RU, "%.1f В", it) } ?: "—", "Аккумулятор", levelColor(Levels.battery(s.batteryVoltage, s.engineRunning), c)),
                )
                when (mode) {
                    Mode.TALL -> {
                        text(cv, s.name, pad, pad + 14 * d, 15 * d * fs, c.text, medium, maxW = nameMaxW)
                        val py = carArea.bottom + 10 * d
                        val pw = pill(ctx, cv, pad, py, statusText, statusColor, icon, c, d, fs)
                        note?.let { (t, col) -> text(cv, t, pad + pw + 10 * d, py + 16 * d, 12f * d * fs, col, Typeface.DEFAULT_BOLD, maxW = w - 2 * pad - pw - 10 * d) }
                        valuesBlock(cv, values, pad, h - pad, w - 2 * pad, 24f, c, d, capScale = fs)
                    }
                    Mode.COMPACT -> {
                        text(cv, s.name, pad, pad + 14 * d, 15 * d * fs, c.text, medium, maxW = nameMaxW)
                        pill(ctx, cv, pad, pad + 22 * d, statusText, statusColor, icon, c, d, fs)
                        valuesBlock(cv, values, pad, h - 12 * d, leftW - 4 * d, 17f, c, d, singleLine = true, capScale = fs)
                    }
                    else -> {
                        text(cv, s.name, pad, pad + 14 * d, 15 * d * fs, c.text, medium, maxW = nameMaxW)
                        pill(ctx, cv, pad, pad + 24 * d, statusText, statusColor, icon, c, d, fs)
                        note?.let { (t, col) -> wrap(cv, t, pad, pad + 24 * d + 24 * d * fs + 16 * d * fs, 12f * d * fs, col, leftW, d) }
                        // повыше виджет — крупнее цифры (22…28 sp)
                        valuesBlock(cv, values, pad, h - pad, leftW, (22f + (hDp - 180f) / 10f).coerceIn(22f, 28f), c, d, capScale = fs)
                    }
                }
            }
            Kind.SMALL -> {
                // замок + слово статуса
                val iconSize = 16 * d
                ContextCompat.getDrawable(ctx, icon)?.let { dr ->
                    dr.setTint(statusColor); dr.setBounds(pad.toInt(), (pad).toInt(), (pad + iconSize).toInt(), (pad + iconSize).toInt()); dr.draw(cv)
                }
                // температура салона — крупно и тонко; статус слева не заходит под неё
                val tempStr = s.cabinTemp?.let { "$it°" } ?: "—"
                val thinTf = Typeface.create("sans-serif-light", Typeface.NORMAL)
                val tempW = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 32 * d; typeface = thinTf }.measureText(tempStr)
                wrap(cv, statusText, pad, pad + 33 * d, 13 * d * fs, statusColor, w - 2 * pad - tempW - 6 * d, d)
                textRight(cv, tempStr, w - pad + 2 * d, pad + 26 * d, 32 * d, c.text, thinTf)
                // нижняя строка «12,4 В · 2 мин»
                val by = h - pad + 2 * d
                var x = pad
                val bs = 12f * d * fs
                x += text(cv, s.batteryVoltage?.let { String.format(RU, "%.1f В", it) } ?: "—", x, by, bs,
                    levelColor(Levels.battery(s.batteryVoltage, s.engineRunning), c).let { if (it == c.text) c.text2 else it }, Typeface.DEFAULT_BOLD)
                val ago = when {
                    s.alarm && s.alarmReason != null -> null
                    s.doorsOrTrunkOpen || s.hoodOpen -> listOfNotNull("дверь".takeIf { s.doorsOpen }, "багажник".takeIf { s.trunkOpen }, "капот".takeIf { s.hoodOpen }).joinToString(", ")
                    else -> ago(s.updatedAt, now)
                }
                if (s.alarm && s.alarmReason != null) text(cv, "  ·  удар".takeIf { s.alarmReason.contains("удар") } ?: "  ·  тревога", x, by, bs, c.red, Typeface.DEFAULT_BOLD)
                else ago?.let {
                    val openNow = s.doorsOrTrunkOpen || s.hoodOpen
                    val stale = now - s.updatedAt > 3_600_000L && !openNow
                    text(cv, "  ·  $it" + if (stale) " назад" else "", x, by, bs,
                        if (openNow && (s.armed || s.alarm)) c.red else if (stale) c.warn else c.text3, Typeface.DEFAULT, maxW = w - x - pad)
                }
            }
        }
        return b
    }

    private fun ago(t: Long, now: Long): String {
        val m = ((now - t) / 60_000).coerceAtLeast(0)
        return when { m < 1 -> "сейчас"; m < 60 -> "$m мин"; m < 1440 -> "${m / 60} ч"; else -> "${m / 1440} д" }
    }

    private fun levelColor(l: Level, c: WidgetColors) = when (l) { Level.LOW -> c.red; Level.WARN -> c.warn; Level.OK -> c.text }

    private fun status(s: WidgetSnapshot, c: WidgetColors): Triple<String, Int, Int> = when {
        s.alarm -> Triple("Тревога!", c.red, R.drawable.ic_warning)
        s.engineRunning -> Triple("Двигатель работает", c.blue, R.drawable.ic_power)
        s.armed -> Triple("Под охраной", c.amber, R.drawable.ic_lock)
        else -> Triple("Охрана снята", c.grey, R.drawable.ic_lock_open)
    }

    /** Машина: своё фото → рендер (открытый при открытых дверях, кадр аварийки при тревоге) → заглушка. */
    private fun carBitmap(ctx: Context, s: WidgetSnapshot): Bitmap {
        CarPhotoStore.load(ctx, maxSide = 900)?.let { return it }
        val r = CarRenders.resolve(ctx)
        if (!r.hasRenders) return CarArt.bitmap(900, 504, s.doorsOrTrunkOpen)
        // кадр по раздельным датчикам; при тревоге — кадр аварийки к нему
        val base = r.base(CarRenders.frame(s.doorsOpen, s.trunkOpen, s.hoodOpen))
        val id = if (s.alarm) r.hazardFor(base).takeIf { it != 0 } ?: base else base
        val opts = BitmapFactory.Options().apply { inScaled = false }
        return BitmapFactory.decodeResource(ctx.resources, id, opts) ?: CarArt.bitmap(900, 504, s.doorsOrTrunkOpen)
    }

    /** Кнопка «⟳ Обновить» с подписью, прижата правым краем к [right]. Возвращает ширину. */
    private fun refreshPill(ctx: Context, cv: Canvas, right: Float, y: Float, label: String, c: WidgetColors, d: Float, fs: Float): Float {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12.5f * d * fs; typeface = Typeface.DEFAULT_BOLD }
        val iconSize = 14 * d * fs
        val hgt = 28 * d * fs
        val wdt = 10 * d + iconSize + 5 * d + p.measureText(label) + 11 * d
        val x = right - wdt
        val a = if (c.light) 0x1C else 0x26
        p.color = (a shl 24) or (c.text and 0xFFFFFF)
        cv.drawRoundRect(RectF(x, y, right, y + hgt), hgt / 2, hgt / 2, p)
        ContextCompat.getDrawable(ctx, R.drawable.ic_refresh)?.let { dr ->
            dr.setTint(c.text2); val top = (y + (hgt - iconSize) / 2).toInt()
            dr.setBounds((x + 10 * d).toInt(), top, (x + 10 * d + iconSize).toInt(), (top + iconSize).toInt()); dr.draw(cv)
        }
        p.color = c.text2
        cv.drawText(label, x + 10 * d + iconSize + 5 * d, y + hgt / 2 + p.textSize * 0.36f, p)
        return wdt
    }

    private fun pill(ctx: Context, cv: Canvas, x: Float, y: Float, label: String, color: Int, icon: Int, c: WidgetColors, d: Float, fs: Float = 1f): Float {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12.5f * d * fs; typeface = Typeface.DEFAULT_BOLD }
        val iconSize = 13 * d * fs
        val hgt = 24 * d * fs
        val wdt = 10 * d + iconSize + 5 * d + p.measureText(label) + 11 * d
        val a = if (c.light) 0x24 else 0x2E
        p.color = (a shl 24) or (color and 0xFFFFFF)
        cv.drawRoundRect(RectF(x, y, x + wdt, y + hgt), hgt / 2, hgt / 2, p)
        ContextCompat.getDrawable(ctx, icon)?.let { dr ->
            dr.setTint(color); val top = (y + (hgt - iconSize) / 2).toInt()
            dr.setBounds((x + 10 * d).toInt(), top, (x + 10 * d + iconSize).toInt(), (top + iconSize).toInt()); dr.draw(cv)
        }
        p.color = color
        cv.drawText(label, x + 10 * d + iconSize + 5 * d, y + hgt / 2 + p.textSize * 0.36f, p)
        return wdt
    }

    /** Короткий текст в две строки по словам, если не влезает в одну. */
    private fun wrap(cv: Canvas, t: String, x: Float, baseline: Float, size: Float, color: Int, maxW: Float, d: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = Typeface.DEFAULT_BOLD }
        if (p.measureText(t) <= maxW) { text(cv, t, x, baseline, size, color, Typeface.DEFAULT_BOLD); return }
        val words = t.split(' ')
        var first = ""
        for (wd in words) { val cand = if (first.isEmpty()) wd else "$first $wd"; if (p.measureText(cand) <= maxW) first = cand else break }
        if (first.isEmpty()) first = words.first()
        text(cv, first, x, baseline, size, color, Typeface.DEFAULT_BOLD, maxW)
        text(cv, t.removePrefix(first).trim(), x, baseline + size * 1.25f, size, color, Typeface.DEFAULT_BOLD, maxW)
    }

    /** Текст слева; возвращает ширину. Длинный — с многоточием в пределах maxW. */
    private fun text(cv: Canvas, t: String, x: Float, baseline: Float, size: Float, color: Int, tf: Typeface, maxW: Float = Float.MAX_VALUE): Float {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = tf }
        var s = t
        if (p.measureText(s) > maxW) { while (s.length > 1 && p.measureText("$s…") > maxW) s = s.dropLast(1); s = "$s…" }
        cv.drawText(s, x, baseline, p)
        return p.measureText(s)
    }

    /** Текст справа; не влезает в [maxW] — шрифт уменьшается (не меньше 8 dp), без обрезки. */
    private fun textRightFit(cv: Canvas, t: String, right: Float, baseline: Float, size: Float, color: Int, maxW: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; textAlign = Paint.Align.RIGHT }
        val min = size * 0.6f
        while (p.measureText(t) > maxW && p.textSize > min) p.textSize -= 0.5f
        cv.drawText(t, right, baseline, p)
    }

    private fun textRight(cv: Canvas, t: String, right: Float, baseline: Float, size: Float, color: Int, tf: Typeface = Typeface.DEFAULT) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = tf; textAlign = Paint.Align.RIGHT }
        cv.drawText(t, right, baseline, p)
    }
}
