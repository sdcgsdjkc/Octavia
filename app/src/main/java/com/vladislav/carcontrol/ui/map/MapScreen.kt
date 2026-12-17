package com.vladislav.carcontrol.ui.map

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.CarLocation
import com.vladislav.carcontrol.ui.Fmt
import com.vladislav.carcontrol.ui.components.AppBackground
import com.vladislav.carcontrol.ui.components.AppSwitch
import com.vladislav.carcontrol.ui.components.ScreenHeader
import com.vladislav.carcontrol.ui.components.cardBackground
import com.vladislav.carcontrol.ui.components.pressable
import com.vladislav.carcontrol.ui.theme.Theme
import com.vladislav.carcontrol.ui.theme.onColor
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.TilesOverlay
import java.io.File

/** Карта (OpenStreetMap, без ключей): где машина, маршрут до неё, поездки за сегодня. */
@Composable
fun MapScreen(store: CarStore, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var showTrips by remember { mutableStateOf(store.demo) }
    var selected by remember { mutableStateOf<Int?>(null) }
    val loc = store.state.location
    val light = Theme.isLight
    val map = remember(light) { createMap(ctx, light = light) }
    DisposableEffect(map) {
        map.onResume()
        onDispose { map.onPause(); map.onDetach() }
    }

    AppBackground {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader("Карта", onBack)
            Box(Modifier.fillMaxSize()) {
                key(map) { AndroidView({ map }, Modifier.fillMaxSize().clipToBounds()) { m ->
                    updateOverlays(m, store, loc, if (showTrips) store.trips?.trips.orEmpty() else emptyList(), selected)
                } }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(12.dp)
                    .cardBackground(26.dp).background(Theme.card.copy(alpha = 0.55f)).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (loc != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(store.state.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Theme.textPrimary)
                                loc.timestamp?.let { Text("Координаты от ${Fmt.time(it)}", fontSize = 14.sp, color = Theme.textSecondary) }
                            }
                            Row(Modifier.pressable { openNavigation(ctx, loc, store.state.name) }.clip(RoundedCornerShape(14.dp))
                                .background(Theme.accent).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Navigation, null, tint = Theme.onAccent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Маршрут", color = Theme.onAccent, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            }
                        }
                    } else {
                        Text("Координаты машины неизвестны", color = Theme.textSecondary, fontSize = 15.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Поездки за сегодня", fontSize = 16.sp, color = Theme.textPrimary)
                            val t = store.trips
                            if (showTrips && t != null) Text("${Fmt.km(t.mileageMeters)} · поездок: ${t.trips.size}", fontSize = 14.sp, color = Theme.textSecondary)
                        }
                        AppSwitch(showTrips) { on -> showTrips = on; if (on && store.trips == null) store.loadTrips() }
                    }
                    val trips = store.trips?.trips.orEmpty()
                    if (showTrips && trips.isNotEmpty()) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            trips.forEach { t ->
                                Column(Modifier.clip(RoundedCornerShape(14.dp))
                                    .background(if (t.id == selected) Theme.accent.copy(alpha = 0.2f) else Theme.cardRaised)
                                    .clickable { selected = t.id; zoomTo(map, t.points) }.padding(12.dp)) {
                                    Text("${Fmt.time(t.start)}–${Fmt.time(t.end)}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Theme.textPrimary)
                                    Text(Fmt.km(t.mileageMeters), fontSize = 12.sp, color = Theme.textSecondary)
                                }
                            }
                        }
                    } else if (showTrips && store.tripsLoading) {
                        CircularProgressIndicator(Modifier.size(24.dp), color = Theme.accent, strokeWidth = 2.dp)
                    }
                }
            }
        }
    }
}

internal fun createMap(ctx: Context, interactive: Boolean = true, light: Boolean = com.vladislav.carcontrol.ui.theme.ThemeStore.isLight): MapView {
    Configuration.getInstance().apply {
        userAgentValue = ctx.packageName
        osmdroidBasePath = File(ctx.cacheDir, "osmdroid")
        osmdroidTileCache = File(ctx.cacheDir, "osmdroid/tiles")
    }
    return MapView(ctx).apply {
        setTileSource(TileSourceFactory.MAPNIK)
        setMultiTouchControls(interactive)
        // в тестах (Robolectric) тайлы не качаем
        if (com.vladislav.carcontrol.data.UrlConnectionHttp.isTestEnvironment) setUseDataConnection(false)
        if (!interactive) setOnTouchListener { _, _ -> true }
        zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
        // тёмная тема — инвертированные тайлы под стиль приложения; светлая — обычная карта
        if (!light) {
            overlayManager.tilesOverlay.setColorFilter(TilesOverlay.INVERT_COLORS)
            overlayManager.tilesOverlay.loadingBackgroundColor = android.graphics.Color.rgb(24, 25, 28)
            overlayManager.tilesOverlay.loadingLineColor = android.graphics.Color.rgb(40, 41, 45)
        } else {
            overlayManager.tilesOverlay.loadingBackgroundColor = android.graphics.Color.rgb(236, 235, 232)
            overlayManager.tilesOverlay.loadingLineColor = android.graphics.Color.rgb(222, 221, 218)
        }
        controller.setZoom(16.0)
    }
}

internal fun updateOverlays(m: MapView, store: CarStore, loc: CarLocation?, trips: List<com.vladislav.carcontrol.data.TripsSummary.Trip>, selected: Int?) {
    m.overlays.clear()
    trips.forEach { t ->
        m.overlays.add(Polyline(m).apply {
            setPoints(t.points.map { GeoPoint(it.latitude, it.longitude) })
            outlinePaint.color = com.vladislav.carcontrol.ui.theme.ThemeStore.tokens.let { tk -> if (t.id == selected) tk.accent else tk.info.copy(alpha = 0.85f) }.toArgb()
            outlinePaint.strokeWidth = if (t.id == selected) 14f else 10f
            outlinePaint.strokeCap = Paint.Cap.ROUND
        })
    }
    if (loc != null) {
        val p = GeoPoint(loc.latitude, loc.longitude)
        m.overlays.add(Marker(m).apply {
            position = p
            title = store.state.name
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = BitmapDrawable(m.resources, markerBitmap(m.context, store.state.armed))
        })
        if (m.tag != "centered") { m.controller.setCenter(p); m.tag = "centered" }
    }
    m.invalidate()
}

private fun zoomTo(m: MapView, pts: List<CarLocation>) {
    if (pts.size < 2) return
    val box = BoundingBox.fromGeoPoints(pts.map { GeoPoint(it.latitude, it.longitude) })
    m.post { m.zoomToBoundingBox(box.increaseByScale(1.4f), true) }
}

/** Метка машины: круг цвета акцента (под охраной) или белый, с силуэтом машины. */
private fun markerBitmap(ctx: Context, armed: Boolean): Bitmap {
    val d = ctx.resources.displayMetrics.density
    val size = (44 * d).toInt()
    val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(b)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = 0x66000000; c.drawCircle(size / 2f, size / 2f + d, size / 2f - d, p)
    p.color = if (armed) com.vladislav.carcontrol.ui.theme.ThemeStore.tokens.accent.toArgb() else android.graphics.Color.WHITE
    c.drawCircle(size / 2f, size / 2f, size / 2f - 3 * d, p)
    ctx.getDrawable(com.vladislav.carcontrol.R.drawable.ic_car)?.let { ic ->
        val pad = (12 * d).toInt()
        ic.setBounds(pad, pad, size - pad, size - pad); ic.setTint(android.graphics.Color.BLACK); ic.draw(c)
    }
    return b
}

/** Маршрут к машине во внешнем приложении карт (geo:). */
internal fun openNavigation(ctx: Context, loc: CarLocation, name: String) {
    val uri = Uri.parse("geo:${loc.latitude},${loc.longitude}?q=${loc.latitude},${loc.longitude}(${Uri.encode(name)})")
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(ctx, "Нет приложения карт", Toast.LENGTH_SHORT).show()
    }
}
