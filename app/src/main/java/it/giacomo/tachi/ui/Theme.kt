package it.giacomo.tachi.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import it.giacomo.tachi.R

/** I colori di un tema. Notte e giorno hanno gli stessi nomi, con valori diversi. */
class Pal(
    val night: Boolean,
    val bg: Color, val surface: Color, val surfaceLow: Color, val border: Color, val borderStrong: Color,
    val text: Color, val muted: Color, val faint: Color,
    val amber: Color, val amberInk: Color, val onAmber: Color, val amberSoft: Color,
    val blue: Color, val green: Color, val greenBg: Color, val greenBorder: Color, val greenText: Color,
    val warnBorder: Color, val warnText: Color, val red: Color, val redBorder: Color, val removeText: Color,
    val deviceIcon: Color, val circleBg: Color, val circleBorder: Color, val track: Color, val dashTitle: Color,
    val scrim: Color, val leavingBorder: Color, val chip: Color, val bar: Color,
) {
    val type = TypeSet(this)
}

val NightPal = Pal(
    night = true,
    bg = Color(0xFF0E1116), surface = Color(0xFF171B22), surfaceLow = Color(0xFF11151B), border = Color(0xFF262C36), borderStrong = Color(0xFF3A414D),
    text = Color(0xFFF2F4F7), muted = Color(0xFFA9B2BF), faint = Color(0xFF5B6472),
    amber = Color(0xFFF5A524), amberInk = Color(0xFFF5A524), onAmber = Color(0xFF111418), amberSoft = Color(0xFF1E1A10),
    blue = Color(0xFF7CB7FF), green = Color(0xFF3DD68C), greenBg = Color(0xFF10241A), greenBorder = Color(0xFF1F4D33), greenText = Color(0xFFCFF5E0),
    warnBorder = Color(0xFF4A3A16), warnText = Color(0xFFF7C66B), red = Color(0xFFFF8A80), redBorder = Color(0xFF5A2B2B), removeText = Color(0xFFFF9A92),
    deviceIcon = Color(0xFF7C8796), circleBg = Color(0xFF121A26), circleBorder = Color(0xFF23344D), track = Color(0xFF2C333E), dashTitle = Color(0xFFD5DAE1),
    scrim = Color(0xFF07090C), leavingBorder = Color(0xFF3A2F18), chip = Color(0xDB0E1116), bar = Color(0xFF11151B),
)

val DayPal = Pal(
    night = false,
    bg = Color(0xFFEEF1F5), surface = Color(0xFFFFFFFF), surfaceLow = Color(0xFFF4F6F9), border = Color(0xFFD5DBE3), borderStrong = Color(0xFFBCC4CF),
    text = Color(0xFF141820), muted = Color(0xFF4F5966), faint = Color(0xFF7D8794),
    amber = Color(0xFFF5A524), amberInk = Color(0xFF8F5A00), onAmber = Color(0xFF111418), amberSoft = Color(0xFFFFF4DD),
    blue = Color(0xFF1F6FD1), green = Color(0xFF1B8A4F), greenBg = Color(0xFFE3F6EC), greenBorder = Color(0xFFA9DEC1), greenText = Color(0xFF0F5132),
    warnBorder = Color(0xFFE9C77A), warnText = Color(0xFF7A4F00), red = Color(0xFFC93A30), redBorder = Color(0xFFF0B4AE), removeText = Color(0xFFB8322A),
    deviceIcon = Color(0xFF6B7585), circleBg = Color(0xFFE6EEF8), circleBorder = Color(0xFFC4D4EA), track = Color(0xFFD5DBE3), dashTitle = Color(0xFF2A303A),
    scrim = Color(0xFFDCE1E8), leavingBorder = Color(0xFFE9C77A), chip = Color(0xEBFFFFFF), bar = Color(0xFFFFFFFF),
)

val LocalPal = staticCompositionLocalOf { NightPal }

/** I colori del tema attuale. */
val Col: Pal
    @Composable @ReadOnlyComposable get() = LocalPal.current

/** I testi del tema attuale. */
val Type: TypeSet
    @Composable @ReadOnlyComposable get() = LocalPal.current.type

@OptIn(ExperimentalTextApi::class)
private fun inter(w: Int) = Font(R.font.inter, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

@OptIn(ExperimentalTextApi::class)
private fun grotesk(w: Int) = Font(R.font.space_grotesk, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Inter = FontFamily(inter(400), inter(500), inter(600), inter(700))
val Grotesk = FontFamily(grotesk(500), grotesk(700))

class TypeSet(p: Pal) {
    val title = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 35.sp, color = p.text)
    val titleSmall = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp, color = p.text)
    val body = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp, color = p.muted)
    val itemTitle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 21.sp, color = p.text)
    val itemSub = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp, color = p.muted)
    val button = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = p.text)
    val label = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.5.sp, color = p.muted)
}
