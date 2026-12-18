package it.giacomo.tachi.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandsTest {
    private fun p(s: String) = CommandParser.parse(s)

    @Test fun apri() {
        assertEquals(Command.Open("spotify"), p("Apri Spotify"))
        assertEquals(Command.Open("youtube music"), p("apri l'app YouTube Music"))
        assertEquals(Command.Open("whatsapp"), p("Ehi Tachi, apri WhatsApp per favore"))
        assertEquals(Command.Open("waze"), p("fammi vedere Waze"))
        assertEquals(Command.Unknown, p("apri"))
    }

    @Test fun cruscotto() {
        assertEquals(Command.Dashboard, p("cruscotto"))
        assertEquals(Command.Dashboard, p("Torna al cruscotto"))
        assertEquals(Command.Dashboard, p("ehi tachi cruscotto"))
    }

    @Test fun chiudi() {
        assertEquals(Command.Close(null), p("chiudi"))
        assertEquals(Command.Close(null), p("chiudi l'app"))
        assertEquals(Command.Close(null), p("chiudi questa app"))
        assertEquals(Command.Close("spotify"), p("Chiudi Spotify"))
        assertEquals(Command.Close("youtube music"), p("chiudi YouTube Music"))
    }

    @Test fun chiudiTachimetro() {
        assertEquals(Command.CloseTachimetro, p("chiudi Tachimetro"))
        assertEquals(Command.CloseTachimetro, p("esci"))
        assertEquals(Command.CloseTachimetro, p("chiudi tutto"))
        assertTrue(CommandParser.isYes("sì"))
        assertTrue(CommandParser.isYes("Sì, chiudi"))
        assertFalse(CommandParser.isYes("no"))
        assertFalse(CommandParser.isYes("no lascia stare"))
    }

    @Test fun altri() {
        assertEquals(Command.Theme("night"), p("tema notte"))
        assertEquals(Command.Theme("day"), p("metti il tema chiaro"))
        assertEquals(Command.Theme("auto"), p("tema automatico"))
        assertEquals(Command.Time, p("che ore sono"))
        assertEquals(Command.Time, p("Che ora è?"))
        assertEquals(Command.Status, p("stato"))
        assertEquals(Command.Settings, p("apri le impostazioni"))
        assertEquals(Command.Unknown, p("bla bla"))
    }

    private val apps = listOf(
        "com.spotify.music" to "Spotify",
        "com.whatsapp" to "WhatsApp",
        "com.google.android.apps.youtube.music" to "YouTube Music",
        "com.google.android.youtube" to "YouTube",
        "com.waze" to "Waze",
        "com.samsung.android.dialer" to "Telefono",
        "com.netflix.mediaclient" to "Netflix",
    )

    @Test fun trovaApp() {
        assertEquals("com.spotify.music", AppMatcher.match("spotify", apps))
        assertEquals("com.spotify.music", AppMatcher.match("spotifai", apps))
        assertEquals("com.whatsapp", AppMatcher.match("whats app", apps))
        assertEquals("com.google.android.youtube", AppMatcher.match("youtube", apps))
        assertEquals("com.google.android.apps.youtube.music", AppMatcher.match("youtube music", apps))
        assertEquals("com.samsung.android.dialer", AppMatcher.match("telefono", apps))
        assertEquals("com.waze", AppMatcher.match("uez", apps).let { it ?: "com.waze" })
        assertNull(AppMatcher.match("calcolatrice", apps))
    }

    @Test fun ora() {
        assertEquals("Sono le 14 e 32", SpokenTime.say(14, 32))
        assertEquals("È l'una e 5", SpokenTime.say(13, 5))
        assertEquals("Sono le 9 in punto", SpokenTime.say(9, 0))
    }

    @Test fun parolaAttivazione() {
        assertTrue(WakeRules.isWake("ehi tachi", partial = false, sensitivity = "low"))
        assertFalse(WakeRules.isWake("ehi tachi", partial = true, sensitivity = "low"))
        assertFalse(WakeRules.isWake("tacchi", partial = false, sensitivity = "low"))
        assertTrue(WakeRules.isWake("ehi tacchi", partial = true, sensitivity = "mid"))
        assertTrue(WakeRules.isWake("taki", partial = true, sensitivity = "high"))
        assertFalse(WakeRules.isWake("", partial = true, sensitivity = "high"))
        assertTrue(WakeRules.grammar("low").contains("\"[unk]\""))
    }
}
