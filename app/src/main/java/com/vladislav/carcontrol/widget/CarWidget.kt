package com.vladislav.carcontrol.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.vladislav.carcontrol.MainActivity
import com.vladislav.carcontrol.R
import com.vladislav.carcontrol.Services
import com.vladislav.carcontrol.data.CarPhotoStore
import com.vladislav.carcontrol.data.WidgetSnapshot
import com.vladislav.carcontrol.ui.Fmt
import com.vladislav.carcontrol.ui.home.CarArt
import com.vladislav.carcontrol.ui.home.CarRenders
import com.vladislav.carcontrol.ui.theme.Tokens
import com.vladislav.carcontrol.ui.theme.Theme
import com.vladislav.carcontrol.ui.theme.ThemeStore

/**
 * Виджет: маленький (2×2) и средний (4×2). Весь вид рисует [WidgetPainter] одной картинкой —
 * так углы скруглены на любом Android, а машина крупная. Нажатие — открыть приложение,
 * значок ⟳ в среднем — обновить (с учётом лимита и правила «свежее 10 минут»).
 */
class CarWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Services.init(context)
        provideContent {
            // данные читаем при каждой перерисовке — update() их подхватит
            val snap = Services.snapshots.load() ?: WidgetSnapshot.placeholder
            val size = LocalSize.current
            val kind = if (size.width >= 220.dp) WidgetPainter.Kind.MEDIUM else WidgetPainter.Kind.SMALL
            val colors = if (ThemeStore.widgetLight(context)) WidgetColors.light() else WidgetColors.dark()
            val refreshing = System.currentTimeMillis() - Services.prefs.getLong(REFRESHING, 0) < 30_000
            val density = context.resources.displayMetrics.density.coerceAtMost(3f)
            val flashAt = Services.prefs.getLong(FLASH_AT, 0)
            val flash = Services.prefs.getString(FLASH, null)?.takeIf { System.currentTimeMillis() - flashAt < 10_000 }
            val bmp = WidgetPainter.render(context, snap, colors, size.width.value, size.height.value, density, kind, refreshing,
                fontScale = context.resources.configuration.fontScale, flash = flash)
            Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>())) {
                Image(ImageProvider(bmp), contentDescription = "${snap.name}: ${statusText(snap)}", modifier = GlanceModifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds)
                if (kind == WidgetPainter.Kind.MEDIUM) Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
                    Box(GlanceModifier.size(width = 130.dp, height = 52.dp).clickable(actionRunCallback<WidgetRefreshAction>())
                        .semantics { contentDescription = "Обновить данные" }) {}
                }
            }
        }
    }

    companion object {
        const val REFRESHING = "widget.refreshing"
        const val FLASH = "widget.flash"
        const val FLASH_AT = "widget.flashAt"
        val SMALL = DpSize(110.dp, 110.dp)
        val MEDIUM = DpSize(250.dp, 110.dp)
    }
}

/** ⟳ в виджете: одно обновление (если данным больше 10 минут и есть запас запросов), «обновляю…» на время запроса. */
class WidgetRefreshAction : androidx.glance.appwidget.action.ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: androidx.glance.action.ActionParameters) {
        Services.init(context)
        val prefs = Services.prefs
        val fetched = Services.snapshots.load()?.fetchedAt
        val fresh = fetched != null && System.currentTimeMillis() - fetched < WidgetRefresher.FRESH_FOR_MS
        if (fresh) {
            // запрос не нужен — но говорим об этом, а не молчим
            prefs.edit().putString(CarWidget.FLASH, "Данные свежие").putLong(CarWidget.FLASH_AT, System.currentTimeMillis()).apply()
        } else {
            prefs.edit().putLong(CarWidget.REFRESHING, System.currentTimeMillis()).apply()
            runCatching { CarWidget().update(context, glanceId) }
            val ok = runCatching { WidgetRefresher.refreshIfStale(Services.api, Services.budget, Services.snapshots, prefs) }.getOrDefault(false)
            prefs.edit().remove(CarWidget.REFRESHING).apply()
            if (!ok) prefs.edit().putString(CarWidget.FLASH, "Не удалось обновить").putLong(CarWidget.FLASH_AT, System.currentTimeMillis()).apply()
        }
        runCatching { updateCarWidgets(context) }
        // подсказка видна несколько секунд, потом снова «Обновить»
        kotlinx.coroutines.delay(5000)
        prefs.edit().remove(CarWidget.FLASH).apply()
        runCatching { updateCarWidgets(context) }
    }
}

class CarWidgetSmallReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CarWidget()
    override fun onEnabled(context: Context) { super.onEnabled(context); runCatching { WidgetScheduler.ensure(context) } }
    override fun onDisabled(context: Context) { super.onDisabled(context); runCatching { WidgetScheduler.ensure(context) } }
}

class CarWidgetMediumReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CarWidget()
    override fun onEnabled(context: Context) { super.onEnabled(context); runCatching { WidgetScheduler.ensure(context) } }
    override fun onDisabled(context: Context) { super.onDisabled(context); runCatching { WidgetScheduler.ensure(context) } }
}

// ── Подписи ──

internal fun statusText(s: WidgetSnapshot) = when {
    s.alarm -> "Тревога!"
    s.engineRunning -> "Двигатель работает"
    s.armed -> "Под охраной"
    else -> "Охрана снята"
}
