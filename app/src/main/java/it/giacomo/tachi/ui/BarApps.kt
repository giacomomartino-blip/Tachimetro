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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.giacomo.tachi.R
import it.giacomo.tachi.data.AppInfo
import it.giacomo.tachi.data.Prefs

/** Impostazioni › App della barra: scegli, togli e riordini fino a 6 app. */
@Composable
fun BarAppsScreen(bar: List<AppInfo>, installed: List<AppInfo>?, onChange: (List<String>) -> Unit, onBack: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var full by remember { mutableStateOf(false) }
    val chosen = bar.map { it.packageName }
    ScreenBox {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                LogoRow()
                Spacer(Modifier.width(18.dp))
                Box(Modifier.width(1.dp).height(28.dp).background(Col.track))
                Spacer(Modifier.width(18.dp))
                Text("App della barra", style = Type.titleSmall.copy(fontSize = 22.sp))
                Spacer(Modifier.weight(1f))
                OutlineButton("Fatto", color = Col.text, borderColor = Col.borderStrong, minHeight = 44.dp, onClick = onBack)
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                // a sinistra: quelle già nella barra, in ordine
                Panel(Modifier.weight(1.15f).fillMaxHeight()) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            Text("NELLA BARRA", style = Type.label)
                            Spacer(Modifier.weight(1f))
                            Text("${bar.size} DI ${Prefs.BAR_MAX}", style = Type.label)
                        }
                        if (bar.isEmpty()) Text("Nessuna app. Scegline fino a ${Prefs.BAR_MAX} dall'elenco a destra.", style = Type.body.copy(fontSize = 14.sp))
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(bar, key = { it.packageName }) { app ->
                                val i = chosen.indexOf(app.packageName)
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Col.surfaceLow).padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("${i + 1}", style = Type.itemSub, modifier = Modifier.width(16.dp))
                                    AppIcon(app)
                                    Text(app.label, style = Type.itemTitle.copy(fontSize = 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    SquareButton(R.drawable.ic_up, "Sposta su", Col.muted, Col.border, enabled = i > 0) {
                                        onChange(chosen.toMutableList().apply { add(i - 1, removeAt(i)) })
                                    }
                                    SquareButton(R.drawable.ic_down, "Sposta giù", Col.muted, Col.border, enabled = i < chosen.size - 1) {
                                        onChange(chosen.toMutableList().apply { add(i + 1, removeAt(i)) })
                                    }
                                    SquareButton(R.drawable.ic_x, "Togli dalla barra", Col.removeText, Col.redBorder) {
                                        full = false
                                        onChange(chosen - app.packageName)
                                    }
                                }
                            }
                        }
                    }
                }
                // a destra: tutte le app installate, con la ricerca
                Panel(Modifier.weight(1f).fillMaxHeight()) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp).clip(RoundedCornerShape(10.dp)).background(Col.surfaceLow).border(1.dp, Col.border, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Ico(R.drawable.ic_search, Col.muted, 18.dp)
                            Box(Modifier.weight(1f)) {
                                if (query.isEmpty()) Text("Cerca tra le app installate", style = Type.body.copy(fontSize = 14.sp, color = Col.faint))
                                BasicTextField(
                                    value = query, onValueChange = { query = it }, singleLine = true,
                                    textStyle = Type.body.copy(fontSize = 14.sp, color = Col.text), cursorBrush = SolidColor(Col.amber),
                                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Cerca tra le app installate" },
                                )
                            }
                        }
                        if (full) Text("La barra è piena: togline una per aggiungerne un'altra.", style = Type.itemSub.copy(color = Col.warnText))
                        if (installed == null) {
                            Text("Carico le app…", style = Type.body.copy(fontSize = 14.sp))
                        } else {
                            val list = installed.filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) }
                            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(list, key = { it.packageName }) { app ->
                                    val on = app.packageName in chosen
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (on) Col.amberSoft else Col.surfaceLow)
                                            .border(1.dp, if (on) Col.warnBorder else Col.surfaceLow, RoundedCornerShape(12.dp))
                                            .clickable(role = Role.Checkbox) {
                                                if (on) {
                                                    full = false
                                                    onChange(chosen - app.packageName)
                                                } else if (chosen.size >= Prefs.BAR_MAX) {
                                                    full = true
                                                } else {
                                                    onChange(chosen + app.packageName)
                                                }
                                            }
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        AppIcon(app)
                                        Text(app.label, style = Type.itemTitle.copy(fontSize = 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        if (on) {
                                            Box(Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(Col.amber), contentAlignment = Alignment.Center) {
                                                Ico(R.drawable.ic_check, Col.onAmber, 16.dp)
                                            }
                                        } else {
                                            Box(Modifier.size(24.dp).border(2.dp, Col.faint, RoundedCornerShape(7.dp)))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIcon(app: AppInfo) {
    val bmp = app.icon
    if (bmp != null) Image(bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.size(28.dp))
    else Ico(R.drawable.ic_device, Col.muted, 24.dp)
}

@Composable
private fun SquareButton(icon: Int, label: String, tint: androidx.compose.ui.graphics.Color, border: androidx.compose.ui.graphics.Color, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Ico(icon, if (enabled) tint else Col.track, 18.dp) }
}
