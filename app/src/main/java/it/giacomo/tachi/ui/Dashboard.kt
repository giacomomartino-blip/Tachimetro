package it.giacomo.tachi.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.giacomo.tachi.BuildConfig
import it.giacomo.tachi.R
import it.giacomo.tachi.data.AppInfo
import it.giacomo.tachi.map.MapController
import it.giacomo.tachi.voice.VoiceStage
import it.giacomo.tachi.voice.VoiceUi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ITALIAN)
private val DATE = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ITALIAN)

/** Cosa serve al cruscotto per disegnarsi. */
class DashboardData(
    val test: Boolean,
    val carName: String?,
    val speedKmh: Int?,
    val hasLocation: Boolean,
    val mapProblem: String?,
    val bar: List<AppInfo>,
    val opened: Set<String>,
    val inMultiWindow: Boolean,
    val voice: VoiceUi,
    /** Il microfono aspetta «Ehi Tachi». */
    val wakeOn: Boolean,
)

class DashboardActions(
    val onAskLocation: () -> Unit,
    val onApp: (String) -> Unit,
    val onHome: () -> Unit,
    val onSettings: () -> Unit,
    val onClose: () -> Unit,
    /** Pressione lunga sul logo: parla con Tachi. */
    val onTalk: () -> Unit,
)

@Composable
fun DashboardScreen(d: DashboardData, a: DashboardActions) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Col.bg).windowInsetsPadding(WindowInsets.safeDrawing)) {
        // in schermo diviso la metà di Tachimetro è stretta: solo mappa e velocità
        if (maxWidth < 600.dp) {
            Box(Modifier.fillMaxSize().padding(8.dp)) {
                MapArea(d, a, compact = true)
            }
        } else {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f).fillMaxHeight()) { MapArea(d, a, compact = false) }
                    InfoColumn(d, a)
                }
                Bar(d, a)
            }
        }
    }
}

// ---------------- mappa ----------------

@Composable
private fun MapArea(d: DashboardData, a: DashboardActions, compact: Boolean) {
    val night = Col.night
    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(Col.surfaceLow)
            .border(1.dp, Col.border, RoundedCornerShape(16.dp)),
    ) {
        if (BuildConfig.HAS_MAPS_KEY && d.hasLocation) {
            MapController.Map(night)
        }
        val problem = when {
            !d.hasLocation -> "Per la mappa serve il permesso di posizione."
            !BuildConfig.HAS_MAPS_KEY -> "Manca la chiave di Google Maps."
            else -> d.mapProblem
        }
        if (problem != null) {
            Column(
                Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Ico(R.drawable.ic_map, Col.faint, 40.dp)
                Text(problem, style = Type.body, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 360.dp))
                if (!d.hasLocation) PrimaryButton("Consenti la posizione", onClick = a.onAskLocation)
            }
        }
        // logo in alto a sinistra, e l'avviso della prova senza auto
        Column(Modifier.align(Alignment.TopStart).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Col.chip)
                    .pointerInput(Unit) { detectTapGestures(onLongPress = { a.onTalk() }) }
                    .semantics { contentDescription = "Tieni premuto per parlare con Tachi" }
                    .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            ) { LogoRow(small = true) }
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).background(Col.chip).padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Ico(R.drawable.ic_mic, if (d.wakeOn) Col.amberInk else Col.faint, 16.dp)
                Text(
                    if (d.wakeOn) "«Ehi Tachi»" else "Microfono spento",
                    style = Type.itemSub.copy(color = if (d.wakeOn) Col.amberInk else Col.muted, fontWeight = FontWeight.SemiBold),
                )
            }
            if (d.test) {
                Row(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(Col.amberSoft).border(1.dp, Col.warnBorder, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Col.amber))
                    Text("Prova senza auto", style = Type.itemSub.copy(color = Col.warnText, fontWeight = FontWeight.SemiBold))
                }
            }
        }
        // nord sempre in alto
        Box(
            Modifier.align(Alignment.TopEnd).padding(10.dp).size(40.dp).clip(CircleShape).background(Col.chip).semantics { contentDescription = "Nord in alto" },
            contentAlignment = Alignment.Center,
        ) { Text("N", style = Type.button.copy(fontFamily = Grotesk, fontWeight = FontWeight.Bold, color = Color(0xFFFF5A36), fontSize = 15.sp)) }
        if (compact) {
            // velocità sovrapposta alla mappa
            Row(
                Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(RoundedCornerShape(14.dp)).background(Col.chip).padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(d.speedKmh?.toString() ?: "–", style = Type.title.copy(fontSize = 40.sp, lineHeight = 42.sp))
                Text("km/h", style = Type.itemSub, modifier = Modifier.padding(bottom = 6.dp))
            }
            if (d.inMultiWindow) {
                Text(
                    "Per tornare a tutto schermo trascina la linea centrale verso il bordo.",
                    style = Type.itemSub.copy(fontSize = 12.sp),
                    modifier = Modifier.align(Alignment.BottomStart).padding(10.dp).widthIn(max = 220.dp)
                        .clip(RoundedCornerShape(10.dp)).background(Col.chip).padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        } else if (problem == null) {
            Row(
                Modifier.align(Alignment.BottomStart).padding(10.dp).clip(RoundedCornerShape(12.dp)).background(Col.chip).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Legend(Color(0xFF3DD68C), "scorrevole")
                Legend(Color(0xFFF5A524), "rallentato")
                Legend(Color(0xFFFF5A36), "coda")
            }
        }
        // Tachi ascolta o parla: riquadro al centro della mappa
        if (d.voice.stage == VoiceStage.LISTENING || d.voice.stage == VoiceStage.SPEAKING) {
            Box(Modifier.fillMaxSize().background(Col.scrim.copy(alpha = 0.55f)).padding(16.dp), contentAlignment = Alignment.Center) {
                ListeningPanel(d.voice)
            }
        }
    }
}

@Composable
private fun Legend(c: Color, text: String) {
    Box(Modifier.width(18.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c))
    Text(text, style = Type.itemSub.copy(fontSize = 12.sp))
}

// ---------------- colonna a destra ----------------

@Composable
private fun InfoColumn(d: DashboardData, a: DashboardActions) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }
    Column(Modifier.width(214.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
                Text(now.format(TIME), style = Type.title.copy(fontSize = 28.sp, lineHeight = 32.sp))
                Spacer(Modifier.weight(1f))
                Text(now.format(DATE), style = Type.itemSub.copy(fontSize = 12.sp), modifier = Modifier.padding(bottom = 4.dp))
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("VELOCITÀ", style = Type.label.copy(fontSize = 11.sp))
                if (d.hasLocation) {
                    Text(d.speedKmh?.toString() ?: "–", style = Type.title.copy(fontSize = 52.sp, lineHeight = 56.sp))
                    Text(if (d.speedKmh == null) "in attesa del GPS" else "km/h", style = Type.itemSub)
                } else {
                    Text("Serve la posizione", style = Type.itemTitle.copy(fontSize = 14.sp), modifier = Modifier.padding(vertical = 8.dp))
                    OutlineButton("Consenti", minHeight = 44.dp, onClick = a.onAskLocation)
                }
            }
        }
        Panel(Modifier.fillMaxWidth().weight(1f), borderColor = Col.track) {
            Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                Upcoming(R.drawable.ic_cloud, "Meteo", "in arrivo")
                Upcoming(R.drawable.ic_music, "Musica", "in arrivo")
                Upcoming(R.drawable.ic_chat, "Messaggi", "in arrivo")
            }
        }
    }
}

@Composable
private fun Upcoming(icon: Int, title: String, sub: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Ico(icon, Col.faint, 18.dp)
        Column {
            Text(title, style = Type.itemTitle.copy(fontSize = 13.sp, lineHeight = 16.sp))
            Text(sub, style = Type.itemSub.copy(fontSize = 11.sp, lineHeight = 14.sp))
        }
    }
}

// ---------------- barra in basso ----------------

@Composable
private fun Bar(d: DashboardData, a: DashboardActions) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Col.bar)
            .border(1.dp, Col.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        BarTile("Casa", Modifier.weight(1f), active = true, onClick = a.onHome) { Ico(R.drawable.ic_home, Col.amberInk, 24.dp) }
        d.bar.forEach { app ->
            BarTile(app.label, Modifier.weight(1f), running = app.packageName in d.opened, onClick = { a.onApp(app.packageName) }) {
                val bmp = app.icon
                if (bmp != null) Image(bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.size(28.dp))
                else Ico(R.drawable.ic_device, Col.muted, 24.dp)
            }
        }
        // posti liberi: la barra resta della stessa larghezza
        repeat((6 - d.bar.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
        Box(Modifier.padding(horizontal = 2.dp).width(1.dp).fillMaxHeight(0.7f).background(Col.border))
        BarTile("Impostazioni", Modifier.weight(1f), onClick = a.onSettings) { Ico(R.drawable.ic_gear, Col.muted, 24.dp) }
        BarTile("Chiudi", Modifier.weight(1f), onClick = a.onClose) { Ico(R.drawable.ic_power, Col.red, 24.dp) }
    }
}

@Composable
private fun BarTile(label: String, modifier: Modifier, active: Boolean = false, running: Boolean = false, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) Col.amberSoft else Color.Transparent)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            icon()
            Text(
                label,
                style = Type.itemSub.copy(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, color = if (active) Col.amberInk else Col.text),
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
        if (running) {
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 1.dp).size(6.dp).clip(CircleShape).background(Col.amber).semantics { contentDescription = "aperta" })
        }
    }
}
