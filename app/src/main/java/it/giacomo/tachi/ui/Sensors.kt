package it.giacomo.tachi.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Posizione e velocità attuali. [speedKmh] è null se il GPS non dà dati recenti. */
data class LiveLoc(val lat: Double, val lng: Double, val speedKmh: Int?)

fun hasLocationPermission(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

/** Ultima posizione nota del telefono, senza accendere il GPS: basta per alba e tramonto. */
@SuppressLint("MissingPermission")
fun lastKnown(context: Context): Location? {
    if (!hasLocationPermission(context)) return null
    val lm = context.getSystemService(LocationManager::class.java) ?: return null
    return listOf(LocationManager.FUSED_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .mapNotNull { p -> try { lm.getLastKnownLocation(p) } catch (e: Exception) { null } }
        .maxByOrNull { it.time }
}

/** Legge il GPS una volta al secondo solo mentre [enabled] è vero, cioè con il cruscotto a schermo. */
@SuppressLint("MissingPermission")
@Composable
fun rememberLiveLocation(enabled: Boolean, permissionKey: Any): State<LiveLoc?> {
    val context = LocalContext.current
    val state = remember { mutableStateOf<LiveLoc?>(lastKnown(context)?.let { LiveLoc(it.latitude, it.longitude, null) }) }
    val lastFix = remember { mutableStateOf(0L) }
    DisposableEffect(enabled, permissionKey) {
        val lm = context.getSystemService(LocationManager::class.java)
        if (!enabled || lm == null || !hasLocationPermission(context)) return@DisposableEffect onDispose { }
        val listener = LocationListener { l ->
            // sotto i 5 km/h è il piccolo errore naturale del GPS: da fermo deve restare a 0
            val kmh = if (l.hasSpeed()) (l.speed * 3.6f).roundToInt().let { if (it < 5) 0 else it } else null
            state.value = LiveLoc(l.latitude, l.longitude, kmh)
            lastFix.value = System.currentTimeMillis()
        }
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper())
        } catch (e: Exception) {
        }
        onDispose { try { lm.removeUpdates(listener) } catch (e: Exception) { } }
    }
    // senza dati per 5 secondi la velocità non è più affidabile
    LaunchedEffect(enabled) {
        while (enabled) {
            delay(1000)
            val s = state.value
            if (s?.speedKmh != null && System.currentTimeMillis() - lastFix.value > 5000) state.value = s.copy(speedKmh = null)
        }
    }
    return state
}

/** Luce ambiente in lux, null se il telefono non ha il sensore. */
@Composable
fun rememberLux(enabled: Boolean): State<Float?> {
    val context = LocalContext.current
    val state = remember { mutableStateOf<Float?>(null) }
    DisposableEffect(enabled) {
        val sm = context.getSystemService(SensorManager::class.java)
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_LIGHT)
        if (!enabled || sm == null || sensor == null) return@DisposableEffect onDispose { }
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) { state.value = e.values.firstOrNull() }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        onDispose { sm.unregisterListener(l) }
    }
    return state
}
