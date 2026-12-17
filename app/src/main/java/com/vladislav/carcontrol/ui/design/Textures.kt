package com.vladislav.carcontrol.ui.design

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** Статичные текстуры (рисуются один раз, без анимации кадров). */
object Textures {
    /** Мелкий шум для «шлифованного металла». */
    val noise: Bitmap by lazy {
        val n = 96
        val r = Random(7)
        Bitmap.createBitmap(IntArray(n * n) { (r.nextInt(0, 18) shl 24) or 0xFFFFFF }, n, n, Bitmap.Config.ARGB_8888)
    }

    /** Карбон: плетение 2×2 клеток с градиентом. */
    val carbon: Bitmap by lazy {
        val s = 12
        val b = Bitmap.createBitmap(s * 2, s * 2, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        fun cell(x: Int, y: Int, vertical: Boolean) {
            p.shader = if (vertical) android.graphics.LinearGradient(x.toFloat(), 0f, (x + s).toFloat(), 0f,
                intArrayOf(0xFF151517.toInt(), 0xFF26262A.toInt(), 0xFF151517.toInt()), null, Shader.TileMode.CLAMP)
            else android.graphics.LinearGradient(0f, y.toFloat(), 0f, (y + s).toFloat(),
                intArrayOf(0xFF111113.toInt(), 0xFF202024.toInt(), 0xFF111113.toInt()), null, Shader.TileMode.CLAMP)
            c.drawRect(x.toFloat(), y.toFloat(), (x + s).toFloat(), (y + s).toFloat(), p)
        }
        cell(0, 0, true); cell(s, 0, false); cell(0, s, false); cell(s, s, true)
        b
    }

    fun tiled(b: Bitmap): ShaderBrush = ShaderBrush(BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT))
}

/** Фон из кисти + статичный слой поверх (рисуется один раз на размер). */
@Composable
fun StaticLayer(draw: DrawScope.() -> Unit) {
    Canvas(Modifier.fillMaxSize()) { draw() }
}

/** Уголки рамки HUD: 4 «скобки» со свечением. */
fun DrawScope.hudBrackets(color: Color, len: Dp = 18.dp, width: Dp = 1.5.dp) {
    val l = len.toPx(); val w = width.toPx()
    val pts = listOf(
        Offset(0f, 0f) to (Offset(l, 0f) to Offset(0f, l)),
        Offset(size.width, 0f) to (Offset(size.width - l, 0f) to Offset(size.width, l)),
        Offset(0f, size.height) to (Offset(l, size.height) to Offset(0f, size.height - l)),
        Offset(size.width, size.height) to (Offset(size.width - l, size.height) to Offset(size.width, size.height - l)),
    )
    for ((corner, ends) in pts) for (glow in listOf(6f to 0.18f, 3f to 0.35f, 1f to 1f)) {
        drawLine(color.copy(alpha = glow.second), corner, ends.first, w * glow.first)
        drawLine(color.copy(alpha = glow.second), corner, ends.second, w * glow.first)
    }
}

/** Наклонные полосы «Спорт». */
fun DrawScope.sportStripes(color: Color, count: Int = 3, w: Float = 10f, gap: Float = 8f) {
    for (i in 0 until count) {
        val x = i * (w + gap)
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(x + size.height * 0.6f, 0f); lineTo(x + size.height * 0.6f + w, 0f); lineTo(x + w, size.height); lineTo(x, size.height); close()
        }
        drawPath(path, color.copy(alpha = 1f - i * 0.25f))
    }
}

@Suppress("unused") private fun unused(b: Brush, s: Stroke) = Unit
