package it.giacomo.tachi.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.giacomo.tachi.R
import it.giacomo.tachi.voice.VoiceOption
import it.giacomo.tachi.voice.VoiceStage
import it.giacomo.tachi.voice.VoiceUi
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val HMS = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault())

// ---------------- riquadro mentre Tachi ascolta o parla ----------------

@Composable
fun ListeningPanel(v: VoiceUi, modifier: Modifier = Modifier) {
    Box(
        modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Col.surface)
            .border(1.dp, Col.warnBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 22.dp, vertical = 18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Box(
                    Modifier
                        .size(66.dp)
                        .border(2.dp, if (v.stage == VoiceStage.LISTENING) Col.amber else Col.warnBorder, CircleShape)
                        .padding(5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painterResource(R.drawable.logo_mark), contentDescription = "Tachi", modifier = Modifier.size(52.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Ico(if (v.stage == VoiceStage.LISTENING) R.drawable.ic_mic else R.drawable.ic_speaker, Col.amberInk, 16.dp)
                        Text(
                            if (v.stage == VoiceStage.LISTENING) "TI ASCOLTO" else "TACHI",
                            style = Type.label.copy(color = Col.amberInk),
                        )
                    }
                    Text(
                        "«${v.said ?: "Dimmi"}»",
                        style = Type.title.copy(fontSize = 28.sp, lineHeight = 32.sp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val heard = v.heard
            if (heard != null || v.stage == VoiceStage.LISTENING) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Col.surfaceLow).padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Ico(R.drawable.ic_mic, Col.amberInk, 22.dp)
                    Text(
                        heard ?: "…",
                        style = Type.itemTitle.copy(fontSize = 17.sp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(Modifier.fillMaxWidth()) {
                Text("La frase finisce dopo 5 s di pausa", style = Type.itemSub.copy(fontSize = 12.sp))
                Spacer(Modifier.weight(1f))
                Text("Smette dopo 10 s di silenzio", style = Type.itemSub.copy(fontSize = 12.sp))
            }
        }
    }
}

// ---------------- permessi per la voce ----------------

@Composable
fun VoicePermissionsScreen(
    hasMic: Boolean,
    hasMedia: Boolean,
    hasOverlay: Boolean,
    onMic: () -> Unit,
    onMedia: () -> Unit,
    onOverlay: () -> Unit,
    onNext: () -> Unit,
) {
    ScreenBox {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            Column(Modifier.width(290.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    LogoRow()
                    Text("Tre permessi per la voce.", style = Type.title)
                    Text(
                        "Il microfono si usa solo con l'auto collegata o in prova. Se manca un permesso, la pagina Stato mostra «Sistema».",
                        style = Type.body,
                    )
                }
                Text("Chiesti una volta sola", style = Type.itemSub)
            }
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PermissionCard(R.drawable.ic_mic, "Microfono", "Per sentire «Ehi Tachi» e i comandi.", hasMic, onMic)
                PermissionCard(R.drawable.ic_bell, "Accesso alle notifiche", "Per mettere in pausa la musica con «chiudi».", hasMedia, onMedia)
                PermissionCard(R.drawable.ic_layers, "Mostra sopra altre app", "Per il pulsante fisso che riporta al cruscotto.", hasOverlay, onOverlay)
                if (!hasMedia) {
                    Text(
                        "Se nelle impostazioni Tachimetro è grigio: Impostazioni › App › Tachimetro › menu con i tre puntini › «Consenti impostazioni con limitazioni», poi riprova.",
                        style = Type.itemSub,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    PrimaryButton("Avanti", onClick = onNext)
                }
            }
        }
    }
}

// ---------------- impostazioni della voce ----------------

private val RATES = listOf(0.85f to "Lenta", 1f to "Normale", 1.2f to "Veloce")
private val LEVELS = listOf("low" to "Bassa", "mid" to "Media", "high" to "Alta")

@Composable
private fun Chips(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (k, label) ->
            val on = k == selected
            Box(
                Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) Col.amber else Col.surfaceLow)
                    .border(1.dp, if (on) Col.amber else Col.border, RoundedCornerShape(12.dp))
                    .clickable(role = Role.RadioButton) { onSelect(k) },
                contentAlignment = Alignment.Center,
            ) { Text(label, style = Type.button.copy(fontSize = 14.sp, color = if (on) Col.onAmber else Col.text)) }
        }
    }
}

@Composable
fun VoiceSettingsScreen(
    voices: List<VoiceOption>,
    ttsReady: Boolean?,
    voiceId: String?,
    rate: Float,
    sensitivity: String,
    onVoice: (String) -> Unit,
    onRate: (Float) -> Unit,
    onSensitivity: (String) -> Unit,
    onListen: () -> Unit,
    onTest: () -> Unit,
    onTtsSettings: () -> Unit,
    onBack: () -> Unit,
) {
    ScreenBox {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Header("Voce di Tachi", onBack)
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Panel(Modifier.weight(1f).fillMaxHeight()) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("VOCE", style = Type.label)
                        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            when {
                                ttsReady == null -> Text("Preparo le voci…", style = Type.body)
                                voices.isEmpty() -> {
                                    Text("Nessuna voce italiana installata. Scaricala dalle impostazioni della sintesi vocale di Google.", style = Type.body.copy(fontSize = 14.sp))
                                    OutlineButton("Apri sintesi vocale", Modifier.fillMaxWidth(), minHeight = 46.dp, onClick = onTtsSettings)
                                }
                                else -> {
                                    val current = voiceId ?: voices.first().id
                                    voices.forEach { v -> VoiceRow(v, v.id == current) { onVoice(v.id) } }
                                }
                            }
                        }
                        Text("VELOCITÀ", style = Type.label)
                        val rateKey = RATES.minBy { kotlin.math.abs(it.first - rate) }.first.toString()
                        Chips(RATES.map { it.first.toString() to it.second }, rateKey) { onRate(it.toFloat()) }
                    }
                }
                Panel(Modifier.weight(1f).fillMaxHeight()) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconOutline("Ascolta: «Apro Spotify»", R.drawable.ic_speaker, onListen)
                        Text("SENSIBILITÀ DI «EHI TACHI»", style = Type.label)
                        Chips(LEVELS, sensitivity, onSensitivity)
                        Text("Più alta: ti sente anche col finestrino aperto, ma può attivarsi per sbaglio.", style = Type.itemSub)
                        Spacer(Modifier.weight(1f))
                        PrimaryButton("Prova la sensibilità", Modifier.fillMaxWidth(), onClick = onTest)
                    }
                }
            }
        }
    }
}

@Composable
private fun IconOutline(text: String, icon: Int, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, Col.amberInk, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Ico(icon, Col.amberInk, 20.dp)
        Text(text, style = Type.button.copy(color = Col.amberInk, fontSize = 15.sp))
    }
}

@Composable
private fun VoiceRow(v: VoiceOption, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Col.amberSoft else Col.surfaceLow)
            .border(1.dp, if (selected) Col.warnBorder else Col.surfaceLow, RoundedCornerShape(12.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(22.dp).border(2.dp, if (selected) Col.amber else Col.faint, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(Col.amber))
        }
        Text(v.label, style = Type.itemTitle.copy(fontSize = 15.sp), modifier = Modifier.weight(1f))
        Text(if (v.needsInternet) "serve internet" else "sul telefono", style = Type.itemSub)
    }
}

// ---------------- prova della sensibilità ----------------

@Composable
fun VoiceTestScreen(
    hasMic: Boolean,
    modelReady: Boolean?,
    levels: List<Float>,
    hits: List<Long>,
    heard: String,
    sensitivity: String,
    onSensitivity: (String) -> Unit,
    onReset: () -> Unit,
    onAskMic: () -> Unit,
    onBack: () -> Unit,
) {
    ScreenBox {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Header("Prova la sensibilità", onBack)
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Panel(Modifier.weight(1.1f).fillMaxHeight()) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when {
                            !hasMic -> {
                                Text("Per la prova serve il permesso del microfono.", style = Type.itemTitle)
                                OutlineButton("Consenti il microfono", minHeight = 46.dp, onClick = onAskMic)
                            }
                            modelReady == null -> Text("Preparo il riconoscimento di «Ehi Tachi»…", style = Type.itemTitle)
                            modelReady == false -> Text("Il riconoscimento di «Ehi Tachi» non è disponibile in questa versione.", style = Type.itemTitle)
                            else -> Text("Di' «Ehi Tachi» qualche volta, come in auto.", style = Type.itemTitle)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Ico(R.drawable.ic_mic, Col.amberInk, 18.dp)
                            Text("Volume del microfono", style = Type.itemSub)
                        }
                        Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            levels.forEach { l ->
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxHeight(fraction = l.coerceIn(0.04f, 1f))
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (l > 0.8f) Col.red else Col.amber),
                                )
                            }
                        }
                        Text(
                            if (heard.isBlank()) "Sento: …" else "Sento: «$heard»",
                            style = Type.itemSub.copy(color = Col.text),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text("SENSIBILITÀ", style = Type.label)
                        Chips(LEVELS, sensitivity, onSensitivity)
                    }
                }
                Panel(Modifier.weight(1f).fillMaxHeight()) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("RISULTATO", style = Type.label)
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (hits.size == 1) "1 volta" else "${hits.size} volte",
                                style = Type.titleSmall.copy(color = if (hits.isEmpty()) Col.muted else Col.green, fontSize = 22.sp),
                            )
                        }
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            hits.take(8).forEach { t ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Col.surfaceLow).padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Ico(R.drawable.ic_check_circle, Col.green, 18.dp)
                                    Text("Sentito «Ehi Tachi»", style = Type.itemTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                                    Text(HMS.format(Instant.ofEpochMilli(t)), style = Type.itemSub)
                                }
                            }
                        }
                        Text("Se non ti sente, alza la sensibilità. Se si attiva da solo, abbassala.", style = Type.itemSub)
                        OutlineButton("Ricomincia", Modifier.fillMaxWidth(), color = Col.text, borderColor = Col.borderStrong, minHeight = 44.dp, onClick = onReset)
                    }
                }
            }
        }
    }
}
