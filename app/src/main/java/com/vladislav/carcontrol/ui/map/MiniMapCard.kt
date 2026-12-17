package com.vladislav.carcontrol.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.CarLocation
import com.vladislav.carcontrol.data.UrlConnectionHttp
import com.vladislav.carcontrol.ui.Fmt
import com.vladislav.carcontrol.ui.RU
import com.vladislav.carcontrol.ui.components.cardBackground
import com.vladislav.carcontrol.ui.components.pressable
import com.vladislav.carcontrol.ui.theme.Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.osmdroid.util.GeoPoint

/** Мини-карта на главном: где машина, адрес, расстояние. Нажатие — полная карта с поездками. */
@Composable
fun MiniMapCard(store: CarStore, onOpen: () -> Unit, container: Modifier? = null,
                mapShape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp), mapHeight: androidx.compose.ui.unit.Dp = 140.dp) {
    val ctx = LocalContext.current
    val loc = store.state.location
    var distance by remember { mutableStateOf<Float?>(null) }
    var granted by remember { mutableStateOf(hasLocationPermission(ctx)) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }

    LaunchedEffect(loc?.latitude, loc?.longitude, granted) { distance = if (granted && loc != null) distanceTo(ctx, loc) else null }

    Column(Modifier.fillMaxWidth().pressable(onClick = onOpen).then(container ?: Modifier.cardBackground())) {
        if (loc != null) {
            val light = Theme.isLight
            val map = remember(light) { createMap(ctx, interactive = false, light = light) }
            DisposableEffect(map) { map.onResume(); onDispose { map.onPause(); map.onDetach() } }
            Box(Modifier.fillMaxWidth().height(mapHeight).clip(mapShape)) {
                key(map) { AndroidView({ map }, Modifier.matchParentSize()) { m ->
                    m.controller.setZoom(15.5)
                    m.controller.setCenter(GeoPoint(loc.latitude, loc.longitude))
                    m.tag = "centered"
                    updateOverlays(m, store, loc, emptyList(), null)
                } }
                // карта не интерактивная: нажатие по ней открывает полную карту
                Box(Modifier.matchParentSize().pressable(onClick = onOpen))
            }
        }
        Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Place, null, tint = Theme.accentText, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                // на карточке — только «когда» и «далеко ли»; координаты водителю ни к чему (адрес — на полной карте)
                val line = buildList {
                    add(if (loc == null) "Место машины неизвестно" else "Обновлено ${Fmt.relative(loc.timestamp ?: store.state.updatedAt)}")
                    distance?.let { add(if (it < 1000) "${it.toInt()} м от вас" else String.format(RU, "%.1f км от вас", it / 1000)) }
                }.joinToString(" · ")
                Text(line, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Theme.textPrimary, lineHeight = 21.sp)
                if (loc != null && !granted) {
                    Text("Показать расстояние до машины", fontSize = 15.sp, color = Theme.accentText,
                        modifier = Modifier.padding(top = 2.dp).pressable { askPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }.padding(vertical = 8.dp))
                }
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = Theme.textTertiary)
        }
    }
}

private fun hasLocationPermission(ctx: Context) =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

/** Последнее известное положение телефона (без отдельного запроса GPS) → расстояние до машины, м. */
@SuppressLint("MissingPermission")
private fun distanceTo(ctx: Context, car: CarLocation): Float? = runCatching {
    if (!hasLocationPermission(ctx)) return null
    val lm = ctx.getSystemService(LocationManager::class.java) ?: return null
    val me = lm.getProviders(true).mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time } ?: return null
    val out = FloatArray(1)
    Location.distanceBetween(me.latitude, me.longitude, car.latitude, car.longitude, out)
    out[0]
}.getOrNull()

/** Адрес по координатам (системный Geocoder, без ключей). Нет сервиса — покажем координаты. */
private suspend fun reverseGeocode(ctx: Context, l: CarLocation): String? {
    if (UrlConnectionHttp.isTestEnvironment || !Geocoder.isPresent()) return null
    return withContext(Dispatchers.IO) {
        runCatching {
            @Suppress("DEPRECATION")
            Geocoder(ctx, RU).getFromLocation(l.latitude, l.longitude, 1)?.firstOrNull()?.let { a ->
                listOfNotNull(a.thoroughfare, a.subThoroughfare).joinToString(", ").ifEmpty { a.locality ?: a.getAddressLine(0) }
            }
        }.getOrNull()
    }
}
