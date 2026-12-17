package com.vladislav.carcontrol.ui.home

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader

/**
 * Свет аварийки: точка в долях кадра (0…1) и относительный размер свечения.
 */
data class HazardLight(val x: Float, val y: Float, val size: Float = 1f)

/**
 * Рендеры машины. Положите в app/src/main/res/drawable-nodpi/ четыре PNG одного размера и ракурса
 * (прозрачный фон, ≈1100×620, как в iOS-версии):
 *  - car_front.png             — обычный вид;
 *  - car_front_open.png        — двери/багажник открыты;
 *  - car_front_hazard.png      — кадр с горящими поворотниками (накладывается поверх car_front);
 *  - car_front_open_hazard.png — то же для открытых дверей.
 * Достаточно одного car_front.png — остальное подставится: нет «open» — берётся обычный кадр,
 * нет «hazard» — рисуется янтарное свечение в точках [renderLights].
 */
object CarRenders {
    /** Какой кадр показать: всё закрыто, двери+багажник, только двери, только багажник, капот. */
    enum class Frame { CLOSED, OPEN, DOORS, TRUNK, HOOD }

    /**
     * Выбор кадра по раздельным датчикам. Капот важнее всего; потом двери+багажник, двери, багажник.
     */
    fun frame(doors: Boolean, trunk: Boolean, hood: Boolean): Frame = when {
        hood -> Frame.HOOD
        doors && trunk -> Frame.OPEN
        doors -> Frame.DOORS
        trunk -> Frame.TRUNK
        else -> Frame.CLOSED
    }

    data class Ids(
        val front: Int, val open: Int, val frontHazard: Int, val openHazard: Int,
        val doors: Int = 0, val doorsHazard: Int = 0,
        val trunk: Int = 0, val trunkHazard: Int = 0,
        val hood: Int = 0, val hoodHazard: Int = 0,
    ) {
        val hasRenders get() = front != 0

        /** Кадр для состояния; нет своего PNG — ближайший похожий (двери/багажник → «открыто»), иначе закрытый. */
        fun base(f: Frame): Int = when (f) {
            Frame.CLOSED -> front
            Frame.OPEN -> open.takeIf { it != 0 } ?: front
            Frame.DOORS -> doors.takeIf { it != 0 } ?: open.takeIf { it != 0 } ?: front
            Frame.TRUNK -> trunk.takeIf { it != 0 } ?: open.takeIf { it != 0 } ?: front
            Frame.HOOD -> hood.takeIf { it != 0 } ?: front
        }

        /**
         * Кадр аварийки к показанному [base]: свой *_hazard; если файла нет — для закрытого кадра
         * старый car_front_hazard, для остальных 0 (тогда рисуется янтарное свечение в фарах).
         */
        fun hazardFor(base: Int): Int = when (base) {
            0 -> 0
            front -> frontHazard
            open -> openHazard
            doors -> doorsHazard
            trunk -> trunkHazard
            hood -> hoodHazard
            else -> 0
        }
    }

    /**
     * Где на ВАШИХ рендерах поворотники (доли ширины/высоты кадра) — для свечения аварийки,
     * если нет кадров *_hazard. Значения по умолчанию — для ракурса «три четверти спереди слева».
     */
    val renderLights = listOf(HazardLight(0.075f, 0.56f, 0.8f), HazardLight(0.36f, 0.55f, 1f))

    @SuppressLint("DiscouragedApi")
    fun resolve(ctx: Context): Ids {
        fun id(n: String) = ctx.resources.getIdentifier(n, "drawable", ctx.packageName)
        return Ids(id("car_front"), id("car_front_open"), id("car_front_hazard"), id("car_front_open_hazard"),
            id("car_front_doors"), id("car_front_doors_hazard"), id("car_front_trunk"), id("car_front_trunk_hazard"),
            id("car_front_hood"), id("car_front_hood_hazard"))
    }
}

/**
 * Нейтральная векторная машина (вид спереди) — заглушка, пока нет рендеров.
 * Рисуется в виртуальном кадре 1000×560 (пропорции как у рендеров), поэтому одна и та же
 * функция рисует и главный экран (Compose), и картинку для виджета (Bitmap).
 */
object CarArt {
    const val W = 1000f
    const val H = 560f
    const val ASPECT = W / H

    /** Поворотники в фарах и повторители на зеркалах — тут горит аварийка. */
    val lights = listOf(
        HazardLight(0.168f, 0.545f, 1f), HazardLight(0.832f, 0.545f, 1f),
        HazardLight(0.236f, 0.405f, 0.45f), HazardLight(0.764f, 0.405f, 0.45f),
    )

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    fun bitmap(w: Int, h: Int, open: Boolean): Bitmap =
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { draw(Canvas(it), w.toFloat(), h.toFloat(), open) }

    @Synchronized
    fun draw(c: Canvas, w: Float, h: Float, open: Boolean) {
        val s = minOf(w / W, h / H)
        c.save()
        c.translate((w - W * s) / 2f, (h - H * s) / 2f)
        c.scale(s, s)

        // тень на земле
        fill(c, Path().apply { addOval(RectF(90f, 468f, 910f, 548f), Path.Direction.CW) },
            RadialGradient(500f, 508f, 420f, intArrayOf(0x99000000.toInt(), 0x00000000), null, Shader.TileMode.CLAMP), scaleY = 0.1f)

        // колёса
        for (x in floatArrayOf(165f, 730f)) {
            fill(c, Path().apply { addRoundRect(RectF(x, 380f, x + 105f, 512f), 24f, 24f, Path.Direction.CW) }, color = 0xFF0B0C0E.toInt())
            stroke(c, Path().apply { addRoundRect(RectF(x + 10f, 392f, x + 95f, 500f), 16f, 16f, Path.Direction.CW) }, 0x22FFFFFF, 3f)
        }

        if (open) { door(c, left = true); door(c, left = false) }

        // кузов
        val body = Path().apply {
            moveTo(200f, 250f)
            cubicTo(400f, 236f, 600f, 236f, 800f, 250f)
            cubicTo(850f, 258f, 884f, 300f, 888f, 345f)
            lineTo(890f, 430f)
            quadTo(888f, 466f, 852f, 470f)
            lineTo(148f, 470f)
            quadTo(112f, 466f, 110f, 430f)
            lineTo(112f, 345f)
            cubicTo(116f, 300f, 150f, 258f, 200f, 250f)
            close()
        }
        fill(c, body, LinearGradient(0f, 240f, 0f, 470f, intArrayOf(0xFFB9BFC8.toInt(), 0xFF8D939C.toInt(), 0xFF575C64.toInt()),
            floatArrayOf(0f, 0.38f, 1f), Shader.TileMode.CLAMP))
        // блик на капоте
        fill(c, Path().apply {
            moveTo(230f, 256f); cubicTo(420f, 244f, 580f, 244f, 770f, 256f); lineTo(740f, 282f)
            cubicTo(580f, 272f, 420f, 272f, 260f, 282f); close()
        }, LinearGradient(0f, 248f, 0f, 282f, intArrayOf(0x40FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP))
        // рёбра капота
        stroke(c, Path().apply { moveTo(352f, 252f); lineTo(392f, 296f); moveTo(648f, 252f); lineTo(608f, 296f) }, 0x26FFFFFF, 3f)
        // линия бампера
        stroke(c, Path().apply { moveTo(122f, 392f); quadTo(500f, 414f, 878f, 392f) }, 0x1FFFFFFF, 3f)

        // кабина и лобовое стекло
        val cabin = Path().apply {
            moveTo(232f, 252f); lineTo(330f, 104f); quadTo(342f, 88f, 365f, 88f); lineTo(635f, 88f)
            quadTo(658f, 88f, 670f, 104f); lineTo(768f, 252f); close()
        }
        fill(c, cabin, LinearGradient(0f, 88f, 0f, 252f, intArrayOf(0xFFA3A9B2.toInt(), 0xFF7A8088.toInt()), null, Shader.TileMode.CLAMP))
        val glass = Path().apply { moveTo(268f, 246f); lineTo(352f, 116f); lineTo(648f, 116f); lineTo(732f, 246f); close() }
        fill(c, glass, LinearGradient(0f, 116f, 0f, 246f, intArrayOf(0xFF323B47.toInt(), 0xFF14181E.toInt()), null, Shader.TileMode.CLAMP))
        fill(c, Path().apply { moveTo(392f, 116f); lineTo(468f, 116f); lineTo(380f, 246f); lineTo(304f, 246f); close() }, color = 0x12FFFFFF)
        fill(c, Path().apply { moveTo(488f, 116f); lineTo(512f, 116f); lineTo(424f, 246f); lineTo(400f, 246f); close() }, color = 0x0CFFFFFF)
        stroke(c, Path().apply { moveTo(365f, 90f); lineTo(635f, 90f) }, 0x55FFFFFF, 2.5f)
        // дворники
        stroke(c, Path().apply { moveTo(300f, 240f); lineTo(470f, 226f); moveTo(520f, 240f); lineTo(690f, 226f) }, 0x66000000, 4f)

        // зеркала
        for (left in booleanArrayOf(true, false)) mirrorX(c, left) {
            fill(c, Path().apply {
                moveTo(214f, 214f); quadTo(240f, 204f, 266f, 210f); lineTo(272f, 238f); quadTo(244f, 248f, 218f, 242f); close()
            }, LinearGradient(0f, 206f, 0f, 246f, intArrayOf(0xFF8F959E.toInt(), 0xFF5C6168.toInt()), null, Shader.TileMode.CLAMP))
            fill(c, Path().apply { addRoundRect(RectF(226f, 222f, 248f, 232f), 4f, 4f, Path.Direction.CW) }, color = 0x55D9A35A)
        }

        // фары
        for (left in booleanArrayOf(true, false)) mirrorX(c, left) {
            val lamp = Path().apply {
                moveTo(146f, 288f); lineTo(330f, 300f); cubicTo(336f, 312f, 330f, 326f, 320f, 330f)
                lineTo(170f, 328f); quadTo(140f, 318f, 146f, 288f); close()
            }
            fill(c, lamp, LinearGradient(0f, 288f, 0f, 330f, intArrayOf(0xFF2A3038.toInt(), 0xFF41484F.toInt()), null, Shader.TileMode.CLAMP))
            stroke(c, lamp, 0x40FFFFFF, 2f)
            // поворотник (выключен — тусклый янтарь)
            fill(c, Path().apply { moveTo(150f, 292f); lineTo(186f, 294f); lineTo(186f, 326f); lineTo(166f, 326f); quadTo(146f, 316f, 150f, 292f); close() },
                color = 0x66B07A34)
            circle(c, 222f, 312f, 14f, 0xDDD5DCE6.toInt())
            circle(c, 278f, 314f, 11f, 0xB3D5DCE6.toInt())
            stroke(c, Path().apply { moveTo(190f, 299f); quadTo(260f, 302f, 324f, 306f) }, 0xE6EAF2FF.toInt(), 4f)
        }

        // решётка радиатора
        val grille = Path().apply { moveTo(362f, 300f); lineTo(638f, 300f); lineTo(612f, 362f); lineTo(388f, 362f); close() }
        fill(c, grille, color = 0xFF111317.toInt())
        for (y in floatArrayOf(316f, 331f, 346f)) {
            val t = (y - 300f) / 62f
            stroke(c, Path().apply { moveTo(362f + 26f * t + 10f, y); lineTo(638f - 26f * t - 10f, y) }, 0xFF2A2E35.toInt(), 3f)
        }
        stroke(c, grille, 0x80CDD2D9.toInt(), 3f)
        fill(c, Path().apply { moveTo(500f, 318f); lineTo(512f, 331f); lineTo(500f, 344f); lineTo(488f, 331f); close() }, color = 0xFFD7DCE3.toInt())

        // номер
        fill(c, Path().apply { addRoundRect(RectF(438f, 372f, 562f, 400f), 5f, 5f, Path.Direction.CW) }, color = 0xFFE4E7EB.toInt())
        stroke(c, Path().apply { addRoundRect(RectF(442f, 376f, 558f, 396f), 3f, 3f, Path.Direction.CW) }, 0x40000000, 1.5f)

        // нижний воздухозаборник и противотуманки
        fill(c, Path().apply { moveTo(330f, 412f); lineTo(670f, 412f); lineTo(648f, 452f); lineTo(352f, 452f); close() }, color = 0xFF0F1114.toInt())
        stroke(c, Path().apply { moveTo(345f, 432f); lineTo(655f, 432f) }, 0xFF22262C.toInt(), 2.5f)
        for (x in floatArrayOf(200f, 800f)) {
            circle(c, x, 426f, 16f, 0xFF262A31.toInt())
            circle(c, x, 426f, 7f, 0x99D5DBE3.toInt())
        }
        c.restore()
    }

    /** Открытая дверь: панель и рамка стекла, отведённые наружу. */
    private fun door(c: Canvas, left: Boolean) = mirrorX(c, left) {
        val panel = Path().apply { moveTo(176f, 258f); lineTo(64f, 232f); lineTo(58f, 392f); lineTo(162f, 428f); close() }
        fill(c, panel, LinearGradient(58f, 0f, 176f, 0f, intArrayOf(0xFF7E848D.toInt(), 0xFF4A4F56.toInt()), null, Shader.TileMode.CLAMP))
        stroke(c, Path().apply { moveTo(64f, 232f); lineTo(58f, 392f) }, 0x80C9CED6.toInt(), 4f)
        val frame = Path().apply { moveTo(176f, 254f); lineTo(66f, 228f); lineTo(104f, 138f); lineTo(214f, 132f); close() }
        fill(c, frame, color = 0xCC1A1F26.toInt())
        stroke(c, frame, 0xFF6E747C.toInt(), 6f)
        stroke(c, Path().apply { moveTo(96f, 300f); lineTo(126f, 306f) }, 0x99D0D5DC.toInt(), 5f)   // ручка
    }

    private inline fun mirrorX(c: Canvas, left: Boolean, block: () -> Unit) {
        c.save()
        if (!left) { c.translate(W, 0f); c.scale(-1f, 1f) }
        block()
        c.restore()
    }

    private fun fill(c: Canvas, path: Path, shader: Shader? = null, color: Int = 0xFFFFFFFF.toInt(), scaleY: Float = 1f) {
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL
        if (shader != null) {
            if (scaleY != 1f) {
                // эллиптическая тень: градиент сжат по вертикали вокруг своего центра
                val m = android.graphics.Matrix(); m.setScale(1f, scaleY * 10f / 5f, 500f, 508f); shader.setLocalMatrix(m)
            }
            p.shader = shader
        } else p.color = color
        c.drawPath(path, p)
        p.shader = null
    }

    private fun stroke(c: Canvas, path: Path, color: Int, width: Float) {
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = width
        p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.color = color
        c.drawPath(path, p)
    }

    private fun circle(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = color
        c.drawCircle(x, y, r, p)
    }
}
