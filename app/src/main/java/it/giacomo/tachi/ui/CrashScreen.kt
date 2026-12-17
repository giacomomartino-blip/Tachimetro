package it.giacomo.tachi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Mostrata alla riapertura se l'ultima volta l'app si è chiusa per un errore. */
@Composable
fun CrashScreen(report: String, onCopy: () -> Unit, onContinue: () -> Unit) {
    var copied by remember { mutableStateOf(false) }
    ScreenBox {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth()) {
                LogoRow()
                Spacer(Modifier.weight(1f))
            }
            Text("L'ultima volta Tachimetro si è chiuso per un errore", style = Type.titleSmall)
            Text(
                if (copied) "Testo copiato: incollalo nella chat con Claude." else "Copia il testo qui sotto e mandalo a Claude: serve a correggere l'errore.",
                style = Type.body,
            )
            Panel(Modifier.weight(1f).fillMaxWidth()) {
                Text(
                    report,
                    style = Type.itemSub.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp),
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryButton("Copia il testo", Modifier.weight(1f)) {
                    onCopy()
                    copied = true
                }
                OutlineButton("Continua", Modifier.weight(1f), color = Col.text, borderColor = Col.borderStrong, onClick = onContinue)
            }
        }
    }
}
