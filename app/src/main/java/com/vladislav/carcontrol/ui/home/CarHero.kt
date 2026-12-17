package com.vladislav.carcontrol.ui.home

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Info
import androidx.compose.foundation.border
import kotlinx.coroutines.launch
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.data.CarPhotoStore
import com.vladislav.carcontrol.data.CarState
import com.vladislav.carcontrol.ui.theme.Theme

/**
 * Крупное изображение машины: своё фото (если выбрано), рендеры из res/drawable (если положены)
 * или векторная заглушка. Аварийка — кадр *_hazard поверх или янтарное свечение в фарах.
 */
@Composable
fun CarHero(state: CarState, hazardOn: Boolean, photo: Bitmap?, modifier: Modifier = Modifier, height: Int = 230,
            cause: com.vladislav.carcontrol.data.AlarmCause? = null, shakeKey: Int = 0) {
    val ctx = LocalContext.current
    val renders = remember { CarRenders.resolve(ctx) }
    // кадр всегда по настоящим дверям/багажнику: тревога сама по себе двери не «открывает»
    // при тревоге из-за багажника/капота/двери показываем их открытыми, даже если состояние ещё не обновилось
    val doors = state.doorsOpen || (state.alarm && cause == com.vladislav.carcontrol.data.AlarmCause.DOOR)
    val trunk = state.trunkOpen || (state.alarm && cause == com.vladislav.carcontrol.data.AlarmCause.TRUNK)
    val hood = state.hoodOpen || (state.alarm && cause == com.vladislav.carcontrol.data.AlarmCause.HOOD)
    val frame = CarRenders.frame(doors, trunk, hood)
    val open = doors || trunk
    val sensorAlarm = state.alarm && cause?.sensor == true
    // «вздрагивание» при ударе: затухающее ±6 dp за ~450 мс, один раз на событие (без постоянной анимации)
    val shake = remember { androidx.compose.animation.core.Animatable(0f) }
    val ripple = remember { androidx.compose.animation.core.Animatable(1f) }
    val reduced = remember { reducedMotion(ctx) }
    androidx.compose.runtime.LaunchedEffect(shakeKey, sensorAlarm) {
        if (!sensorAlarm || shakeKey == 0) return@LaunchedEffect
        ripple.snapTo(0f)
        launch { ripple.animateTo(1f, tween(600)) }
        if (!reduced) {
            for (a in listOf(6f, -5f, 4f, -3f, 2f, -1f, 0f)) shake.animateTo(a, tween(64))
        }
    }
    // быстро вспыхивает, мягко гаснет — как лампа поворотника
    val hazard by animateFloatAsState(if (hazardOn) 1f else 0f, tween(if (hazardOn) 60 else 180), label = "hazard")
    val glowColor by animateColorAsState(when {
        state.alarm -> Theme.danger
        state.engineRunning -> Theme.info
        state.armed -> Theme.accent
        else -> Theme.glow.copy(alpha = 0.6f)
    }, label = "glow")

    Box(modifier.fillMaxWidth().height(height.dp), contentAlignment = Alignment.Center) {
        // мягкое свечение под машиной: акцент — под охраной, синее — заведена, красное — тревога.
        // На светлом фоне свечение слабее, зато есть контактная тень — машина «стоит», а не висит.
        val light = Theme.isLight
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height * 0.80f)
            scale(1f, 0.22f, pivot = c) {
                drawCircle(Brush.radialGradient(listOf(glowColor.copy(alpha = glowColor.alpha * (if (light) 0.22f else 0.30f)), Color.Transparent), c, size.width * 0.48f),
                    size.width * 0.48f, c)
            }
            if (light) {
                val sc = Offset(size.width / 2, size.height * 0.93f)
                scale(1f, 0.09f, pivot = sc) {
                    drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.Black.copy(alpha = 0.10f), Color.Transparent), sc, size.width * 0.42f),
                        size.width * 0.42f, sc)
                }
            }
        }

        // волны удара сбоку от машины: одна анимация 600 мс, дальше остаются бледными, пока тревога
        if (sensorAlarm) {
            val red = Theme.danger
            Canvas(Modifier.fillMaxSize()) {
                val p = ripple.value
                val c = Offset(size.width * 0.9f, size.height * 0.62f)
                for (i in 0..2) {
                    val r = size.minDimension * (0.10f + 0.09f * i + 0.10f * p)
                    val a = (0.85f - 0.25f * i) * (1f - 0.6f * p)
                    drawArc(red.copy(alpha = a), startAngle = -50f, sweepAngle = 100f, useCenter = false,
                        topLeft = Offset(c.x - r, c.y - r), size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
            }
        }

        Box(Modifier.fillMaxSize().graphicsLayer { translationX = shake.value * density }) {
            when {
                photo != null -> UserPhoto(photo, hazard)
                renders.hasRenders -> Renders(renders, frame, hazard)
                else -> Silhouette(open, hazard)
            }
        }

        // значок: тревога — красный с причиной; открыто под охраной — красный; открыто без охраны — спокойный
        val badge: Pair<String, Boolean>? = when {
            state.alarm && cause != null -> cause.badge to true
            state.alarm && (doors || trunk || hood) -> "Тревога: " + openText(doors, trunk, hood).replaceFirstChar { it.lowercase() } to true
            doors || trunk || hood -> openText(doors, trunk, hood) to state.armed
            else -> null
        }
        AnimatedVisibility(badge != null, Modifier.align(Alignment.TopCenter), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            badge?.let { (text, danger) -> OpenBadge(text, danger) }
        }
    }
}

fun openText(s: CarState): String = openText(s.doorsOpen, s.trunkOpen, s.hoodOpen)

/** «Открыта дверь», «Открыт багажник», «Открыты дверь и капот», «Открыты дверь, багажник и капот». */
fun openText(doors: Boolean, trunk: Boolean, hood: Boolean): String {
    val parts = listOfNotNull("дверь".takeIf { doors }, "багажник".takeIf { trunk }, "капот".takeIf { hood })
    return when (parts.size) {
        0 -> ""
        1 -> when (parts[0]) { "дверь" -> "Открыта дверь"; "багажник" -> "Открыт багажник"; else -> "Открыт капот" }
        else -> "Открыты " + parts.dropLast(1).joinToString(", ") + " и " + parts.last()
    }
}

@Composable
fun OpenBadge(text: String, danger: Boolean) {
    // danger — красный (под охраной/тревога); иначе нейтральная плашка цвета поверхности
    val bg = if (danger) Theme.danger.copy(alpha = 0.92f) else Theme.cardRaised
    val fg = if (danger) Theme.onDanger else Theme.textPrimary
    Row(Modifier.clip(RoundedCornerShape(50)).background(bg)
        .then(if (danger) Modifier else Modifier.border(0.8.dp, Theme.fieldBorder, RoundedCornerShape(50)))
        .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(if (danger) Icons.Rounded.Warning else Icons.Rounded.Info, null, tint = if (danger) fg else Theme.textSecondary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Заглушка: векторная машина, открытые двери — отдельный кадр, аварийка — свечение в фарах. */
@Composable
private fun Silhouette(open: Boolean, hazard: Float) {
    Box(Modifier.fillMaxSize().padding(top = 30.dp)) {
        Crossfade(open, animationSpec = tween(350), label = "doors") { o ->
            Canvas(Modifier.fillMaxSize()) {
                drawIntoCanvas { CarArt.draw(it.nativeCanvas, size.width, size.height, o) }
            }
        }
        if (hazard > 0f) Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = hazard }) {
            drawLights(fitRect(CarArt.W, CarArt.H, size.width, size.height), CarArt.lights)
        }
    }
}

/** Настоящие рендеры: кадры в общей рамке, кадр аварийки — поверх. */
@Composable
private fun Renders(ids: CarRenders.Ids, frame: CarRenders.Frame, hazard: Float) {
    val base = ids.base(frame)
    val hazardId = ids.hazardFor(base)
    Box(Modifier.fillMaxSize().padding(top = 26.dp)) {
        Crossfade(base, animationSpec = tween(350), label = "render") { id ->
            Image(painterResource(id), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        if (hazardId != 0) {
            Image(painterResource(hazardId), null, Modifier.fillMaxSize().graphicsLayer { alpha = hazard }, contentScale = ContentScale.Fit)
        } else if (hazard > 0f) {
            val painter = painterResource(base)
            val src = painter.intrinsicSize
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = hazard }) {
                drawLights(fitRect(src.width, src.height, size.width, size.height), CarRenders.renderLights)
            }
        }
    }
}

/** Своё фото: прозрачный PNG — как есть, обычное фото — со скруглёнными углами. Аварийка — янтарная подсветка снизу. */
@Composable
private fun UserPhoto(photo: Bitmap, hazard: Float) {
    val transparent = remember(photo) { CarPhotoStore.isTransparent(photo) }
    val img = remember(photo) { photo.asImageBitmap() }
    BoxWithConstraints(Modifier.fillMaxSize().padding(top = if (transparent) 26.dp else 8.dp)) {
        if (hazard > 0f) Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = hazard }) {
            drawLights(Rect(0f, 0f, size.width, size.height),
                listOf(HazardLight(0.12f, 0.62f, 1.2f), HazardLight(0.88f, 0.62f, 1.2f)))
        }
        Image(img, null, Modifier.fillMaxSize().padding(horizontal = if (transparent) 0.dp else 8.dp)
            .clip(RoundedCornerShape(if (transparent) 0.dp else 24.dp)), contentScale = ContentScale.Fit)
    }
}

/** Прямоугольник, который займёт картинка srcW×srcH при ContentScale.Fit в области dstW×dstH. */
fun fitRect(srcW: Float, srcH: Float, dstW: Float, dstH: Float): Rect {
    if (srcW <= 0f || srcH <= 0f || srcW.isInfinite() || srcH.isInfinite()) return Rect(0f, 0f, dstW, dstH)
    val s = minOf(dstW / srcW, dstH / srcH)
    val w = srcW * s; val h = srcH * s
    return Rect((dstW - w) / 2, (dstH - h) / 2, (dstW + w) / 2, (dstH + h) / 2)
}

/** Янтарное свечение поворотников: широкий ореол + яркое ядро. */
fun DrawScope.drawLights(frame: Rect, lights: List<HazardLight>, amber: Color = Color(0xFFFFA726)) {
    for (l in lights) {
        val c = Offset(frame.left + frame.width * l.x, frame.top + frame.height * l.y)
        val halo = frame.width * 0.13f * l.size
        drawCircle(Brush.radialGradient(listOf(amber.copy(alpha = 0.75f), amber.copy(alpha = 0.25f), Color.Transparent), c, halo), halo, c)
        val core = frame.width * 0.032f * l.size
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3D6), amber, amber.copy(alpha = 0f)), c, core), core, c)
    }
}

/** Системная настройка «убрать анимации» (масштаб анимаций 0) — тогда без «вздрагивания». */
fun reducedMotion(ctx: android.content.Context): Boolean = runCatching {
    android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)
