package it.giacomo.tachi.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime

class ThemeRulesTest {
    private val roma = 41.9028 to 12.4964

    private fun hm(min: Double) = "%02d:%02d".format((min / 60).toInt(), (min % 60).toInt())

    @Test
    fun albaETramontoARomaInEstate() {
        val st = Sun.times(LocalDate.of(2026, 6, 21), roma.first, roma.second)!!
        // valori attesi in ora UTC: alba 03:35 circa, tramonto 18:48 circa
        assertEquals("alba ${hm(st.sunriseUtcMin)}", 215.0, st.sunriseUtcMin, 6.0)
        assertEquals("tramonto ${hm(st.sunsetUtcMin)}", 1128.0, st.sunsetUtcMin, 6.0)
    }

    @Test
    fun albaETramontoARomaInInverno() {
        val st = Sun.times(LocalDate.of(2026, 12, 21), roma.first, roma.second)!!
        // alba 06:33 circa UTC, tramonto 15:42 circa UTC
        assertEquals("alba ${hm(st.sunriseUtcMin)}", 393.0, st.sunriseUtcMin, 6.0)
        assertEquals("tramonto ${hm(st.sunsetUtcMin)}", 942.0, st.sunsetUtcMin, 6.0)
    }

    @Test
    fun notteEGiornoNelleOreGiuste() {
        val noon = ZonedDateTime.of(2026, 11, 28, 12, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        val night = ZonedDateTime.of(2026, 11, 28, 21, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        val earlyMorning = ZonedDateTime.of(2026, 11, 28, 4, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        assertFalse(Sun.isNight(noon, roma.first, roma.second))
        assertTrue(Sun.isNight(night, roma.first, roma.second))
        assertTrue(Sun.isNight(earlyMorning, roma.first, roma.second))
    }

    @Test
    fun diNotteSempreScuro() {
        val a = AutoTheme()
        assertTrue(a.isDark(0, sunNight = true, lux = 5000f))
    }

    @Test
    fun galleriaBreveNonCambiaIlTema() {
        val a = AutoTheme()
        for (s in 0..15) assertFalse(a.isDark(s * 1000L, false, 5f))
        assertFalse(a.isDark(16_000, false, 800f))
        assertFalse(a.isDark(40_000, false, 800f))
    }

    @Test
    fun galleriaLungaPassaAScuroEPoiTornaChiaro() {
        val a = AutoTheme()
        var dark = false
        for (s in 0..25) dark = a.isDark(s * 1000L, false, 5f)
        assertTrue(dark)
        // appena fuori dalla galleria resta scuro per 20 secondi
        assertTrue(a.isDark(26_000, false, 900f))
        assertTrue(a.isDark(40_000, false, 900f))
        assertFalse(a.isDark(46_000, false, 900f))
    }

    @Test
    fun senzaSensoreDiGiornoChiaro() {
        val a = AutoTheme()
        assertFalse(a.isDark(0, false, null))
    }
}
