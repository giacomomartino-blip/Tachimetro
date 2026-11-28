package it.giacomo.tachi.theme

import java.time.LocalDate
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Alba e tramonto in minuti dalla mezzanotte UTC, calcolati con le formule della NOAA. */
data class SunTimes(val sunriseUtcMin: Double, val sunsetUtcMin: Double)

object Sun {
    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)

    /** null = giorno o notte perenni (vicino ai poli). */
    fun times(date: LocalDate, lat: Double, lng: Double): SunTimes? {
        val jd = date.toEpochDay() + 2440587.5 + 0.5
        val t = (jd - 2451545.0) / 36525.0
        val l0 = (280.46646 + t * (36000.76983 + t * 0.0003032)).mod(360.0)
        val m = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val c = sin(rad(m)) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            sin(rad(2 * m)) * (0.019993 - 0.000101 * t) + sin(rad(3 * m)) * 0.000289
        val omega = 125.04 - 1934.136 * t
        val lambda = l0 + c - 0.00569 - 0.00478 * sin(rad(omega))
        val eps0 = 23 + (26 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60) / 60
        val eps = eps0 + 0.00256 * cos(rad(omega))
        val decl = asin(sin(rad(eps)) * sin(rad(lambda)))
        val y = tan(rad(eps / 2)).let { it * it }
        val eqTime = 4 * deg(
            y * sin(2 * rad(l0)) - 2 * e * sin(rad(m)) + 4 * e * y * sin(rad(m)) * cos(2 * rad(l0)) -
                0.5 * y * y * sin(4 * rad(l0)) - 1.25 * e * e * sin(2 * rad(m)),
        )
        val cosHa = cos(rad(90.833)) / (cos(rad(lat)) * cos(decl)) - tan(rad(lat)) * tan(decl)
        if (cosHa > 1 || cosHa < -1) return null
        val ha = deg(acos(cosHa))
        val noon = 720 - 4 * lng - eqTime
        return SunTimes(noon - 4 * ha, noon + 4 * ha)
    }

    /** Vero se in quel momento il sole è sotto l'orizzonte. */
    fun isNight(epochMillis: Long, lat: Double, lng: Double): Boolean {
        val day = Math.floorDiv(epochMillis, 86_400_000L)
        val minutes = (epochMillis - day * 86_400_000L) / 60_000.0
        val date = LocalDate.ofEpochDay(day)
        val st = times(date, lat, lng)
        if (st == null) {
            // giorno o notte perenni: decide la declinazione rispetto all'emisfero
            val summerNorth = date.monthValue in 4..9
            return if (lat >= 0) !summerNorth else summerNorth
        }
        return minutes < st.sunriseUtcMin || minutes > st.sunsetUtcMin
    }
}

/**
 * Regola concordata: di notte sempre scuro. Di giorno chiaro, ma se il sensore vede buio per più di
 * 20 secondi diventa scuro, e torna chiaro dopo 20 secondi di luce. Gallerie brevi e ponti non cambiano nulla.
 */
class AutoTheme(
    private val holdMs: Long = 20_000,
    private val darkLux: Float = 40f,
    private val lightLux: Float = 120f,
) {
    private var darkSince: Long? = null
    private var lightSince: Long? = null
    private var tunnel = false

    fun isDark(nowMs: Long, sunNight: Boolean, lux: Float?): Boolean {
        if (sunNight) {
            tunnel = false
            darkSince = null
            lightSince = null
            return true
        }
        if (lux == null) return tunnel
        if (!tunnel) {
            if (lux < darkLux) {
                val since = darkSince ?: nowMs.also { darkSince = it }
                if (nowMs - since >= holdMs) {
                    tunnel = true
                    lightSince = null
                }
            } else {
                darkSince = null
            }
        } else {
            if (lux > lightLux) {
                val since = lightSince ?: nowMs.also { lightSince = it }
                if (nowMs - since >= holdMs) {
                    tunnel = false
                    darkSince = null
                }
            } else {
                lightSince = null
            }
        }
        return tunnel
    }
}
