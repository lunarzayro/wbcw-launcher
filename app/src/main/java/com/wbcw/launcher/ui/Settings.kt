package com.wbcw.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.wbcw.launcher.MainActivity
import com.wbcw.launcher.model.*

val ACCENTS: List<Long> = listOf(0xFF8B5CF6, 0xFF6D28D9, 0xFFA855F7, 0xFFC026D3, 0xFF6366F1, 0xFFEC4899)

data class ThemePreset(val name: String, val wallpaper: String, val accent: Long, val mode: Int, val folder: Int)

val PRESETS: List<ThemePreset> = listOf(
    ThemePreset("WBCW Notte", "aurora", 0xFF8B5CF6, 2, 0),
    ThemePreset("Nebulosa", "nebula", 0xFFA855F7, 2, 0),
    ThemePreset("Lilla chiaro", "lilac", 0xFF6D28D9, 1, 0),
    ThemePreset("Onice", "onyx", 0xFF6D28D9, 2, 1),
)

fun Prefs.with(t: ThemePreset): Prefs = copy(wallpaper = t.wallpaper, accent = t.accent, themeMode = t.mode, folderStyle = t.folder)

@Composable
fun Screen(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
            Text("‹ Indietro", Modifier.pressable { onBack() }.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.primary)
            Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 12.dp))
            content()
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text.uppercase(), Modifier.padding(start = 6.dp, top = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp), content = content,
    )
}

@Composable
fun Entry(title: String, subtitle: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable { onClick() }.clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp)
            if (subtitle != null) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        Glyph(G.CHEVRON, MaterialTheme.colorScheme.primary, 16.dp)
    }
}

@Composable
private fun Toggle(title: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(value, onChange)
    }
}

/** Il valore viene salvato al rilascio, per non riscrivere la configurazione a ogni movimento. */
@Composable
private fun Level(title: String, value: Float, range: ClosedFloatingPointRange<Float>, text: (Float) -> String, onDone: (Float) -> Unit) {
    var local by remember(value) { mutableFloatStateOf(value) }
    Text("$title: ${text(local)}")
    Slider(local, { local = it }, valueRange = range, onValueChangeFinished = { onDone(local) })
}

@Composable
private fun Choice(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Text(title)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, o -> FilterChip(i == selected, { onSelect(i) }, { Text(o) }) }
    }
}

private fun percent(v: Float): String = "${(v * 100).toInt()}%"

@Composable
fun SettingsPanel(activity: MainActivity) {
    val ui = activity.ui
    val page = ui.settingsPage
    Screen(page ?: "Impostazioni WBCW", { if (page != null) ui.settingsPage = null else ui.panel = Panel.NONE }) {
        key(page) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (page) {
                    null -> Index(activity)
                    "Aspetto" -> Appearance(activity)
                    "Personalizzazione" -> Personalization(activity)
                    "Animazioni" -> Animations(activity)
                    "Home Screen" -> HomeSettings(activity)
                    "Dock" -> DockSettings(activity)
                    "Widget" -> WidgetSettings(activity)
                    "Control Center" -> ControlSettings(activity)
                    "App nascoste" -> HiddenApps(activity)
                    "Prestazioni" -> Performance(activity)
                    "Backup e ripristino" -> Backup(activity)
                    else -> About()
                }
            }
        }
    }
}

@Composable
private fun Index(activity: MainActivity) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Logo(58.dp)
        Column(Modifier.padding(start = 14.dp)) {
            Text("WBCW Launcher", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Black & Purple", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
        }
    }
    val isDefault = remember(activity.resumeTick) { activity.isDefaultLauncher() }
    Entry("Launcher predefinito", if (isDefault) "WBCW è il launcher predefinito" else "Tocca per impostare WBCW") {
        if (isDefault) activity.openHomeSettings() else activity.requestDefaultLauncher()
    }
    listOf("Aspetto", "Personalizzazione", "Animazioni", "Home Screen", "Dock", "Widget", "Control Center", "App nascoste", "Prestazioni", "Backup e ripristino", "Informazioni su WBCW")
        .forEach { name -> Entry(name) { activity.ui.settingsPage = name } }
}

@Composable
private fun Appearance(activity: MainActivity) {
    val store = activity.store
    val p = store.state.prefs
    SectionTitle("Temi predefiniti")
    PRESETS.forEach { t -> Entry(t.name) { store.prefs { it.with(t) } } }
    Card {
        Choice("Modalità", listOf("Sistema", "Chiara", "Scura"), p.themeMode) { v -> store.prefs { it.copy(themeMode = v) } }
        Text("Colore dell'interfaccia")
        AccentRow(p.accent) { v -> store.prefs { it.copy(accent = v) } }
    }
    Card {
        Text("Sfondo")
        WallpaperRow(p.wallpaper) { v -> store.prefs { it.copy(wallpaper = v) } }
        PillButton("Scegli una foto", Modifier.fillMaxWidth()) { activity.chooseWallpaper() }
        PillButton("Usa lo sfondo di sistema", Modifier.fillMaxWidth(), primary = false) { store.prefs { it.copy(wallpaper = "system") } }
        PillButton("Cambia sfondo di sistema", Modifier.fillMaxWidth(), primary = false) { activity.openSystemWallpaperPicker() }
        PillButton("Usa questo sfondo sul blocco schermo", Modifier.fillMaxWidth(), primary = false) { activity.applyLockWallpaper() }
        Text("Il blocco schermo è gestito da Android: un launcher non può cambiarne l'interfaccia, solo lo sfondo.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        Level("Oscuramento", p.wallpaperDim, 0f..0.7f, ::percent) { v -> store.prefs { it.copy(wallpaperDim = v) } }
    }
}

@Composable
fun AccentRow(selected: Long, onSelect: (Long) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ACCENTS.forEach { a ->
            Box(
                Modifier.pressable { onSelect(a) }.size(38.dp).clip(CircleShape).background(Color(a.toInt()))
                    .border(if (a == selected) 3.dp else 0.dp, if (a == selected) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape),
            )
        }
    }
}

@Composable
fun WallpaperRow(selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BUNDLED_WALLPAPERS.forEach { (id, name, res) ->
            Column(Modifier.pressable { onSelect(id) }, horizontalAlignment = Alignment.CenterHorizontally) {
                val shape = RoundedCornerShape(14.dp)
                Image(
                    painterResource(res), name,
                    Modifier.size(68.dp, 130.dp).clip(shape).border(if (id == selected) 3.dp else 0.dp, if (id == selected) MaterialTheme.colorScheme.primary else Color.Transparent, shape),
                    contentScale = ContentScale.Crop,
                )
                Text(name, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun Personalization(activity: MainActivity) {
    val store = activity.store
    val p = store.state.prefs
    Card {
        Level("Dimensione icone", p.iconScale, 0.7f..1.25f, ::percent) { v -> store.prefs { it.copy(iconScale = v) } }
        Choice("Forma icone", listOf("WBCW", "Cerchio", "Quadrata"), p.iconShape) { v -> store.prefs { it.copy(iconShape = v) } }
        Toggle("Icone uniformi nel colore tema", p.tintIcons) { v -> store.prefs { it.copy(tintIcons = v) } }
    }
    Card {
        Choice("Stile cartelle", listOf("Vetro", "Scura", "Colorata"), p.folderStyle) { v -> store.prefs { it.copy(folderStyle = v) } }
        Choice("Colonne nelle cartelle", listOf("3", "4"), p.folderColumns - 3) { v -> store.prefs { it.copy(folderColumns = v + 3) } }
    }
    Entry("Colori, temi e sfondo") { activity.ui.settingsPage = "Aspetto" }
    Entry("Disposizione della griglia") { activity.ui.settingsPage = "Home Screen" }
    Entry("Dock") { activity.ui.settingsPage = "Dock" }
    Entry("Widget") { activity.ui.settingsPage = "Widget" }
    Entry("App nascoste") { activity.ui.settingsPage = "App nascoste" }
}

@Composable
private fun Animations(activity: MainActivity) {
    val store = activity.store
    val p = store.state.prefs
    Card {
        Toggle("Animazioni", p.animations) { v -> store.prefs { it.copy(animations = v) } }
        if (p.animations) {
            Level("Velocità", p.animSpeed, 0.5f..2f, { "%.1f×".format(it) }) { v -> store.prefs { it.copy(animSpeed = v) } }
            Toggle("Effetto di transizione tra pagine", p.pageEffect) { v -> store.prefs { it.copy(pageEffect = v) } }
        }
    }
}

@Composable
private fun HomeSettings(activity: MainActivity) {
    val store = activity.store
    val p = store.state.prefs
    fun grid(c: Int, r: Int) = store.update { Layout.compact(Layout.reflow(it.copy(prefs = it.prefs.copy(columns = c, rows = r)))) }
    Card {
        Choice("Colonne", listOf("3", "4", "5", "6"), p.columns - 3) { grid(it + 3, p.rows) }
        Choice("Righe", listOf("4", "5", "6", "7", "8"), p.rows - 4) { grid(p.columns, it + 4) }
        Toggle("Nomi delle app", p.showLabels) { v -> store.prefs { it.copy(showLabels = v) } }
        Toggle("Pulsante Cerca", p.showSearchPill) { v -> store.prefs { it.copy(showSearchPill = v) } }
    }
    Entry("Aggiungi widget") { activity.ui.panel = Panel.WIDGETS }
    Entry("Sposta le icone", "Tieni premuta un'icona e trascinala") { activity.ui.goHome(); activity.ui.editing = true }
    var confirm by remember { mutableStateOf(false) }
    Entry("Ripristina disposizione", "Ricrea Home e Dock iniziali") { confirm = true }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Ripristinare la Home?") },
        text = { Text("Disposizione, cartelle, widget e app nascoste verranno azzerati.") },
        confirmButton = { TextButton({ confirm = false; activity.resetLayout(); activity.ui.goHome() }) { Text("Ripristina") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Annulla") } },
    )
}

@Composable
private fun DockSettings(activity: MainActivity) {
    val store = activity.store
    val s = store.state
    val p = s.prefs
    Card {
        Choice("Numero massimo di app", listOf("3", "4", "5"), p.dockCount - 3) { v ->
            store.update { st ->
                var n = st.copy(prefs = st.prefs.copy(dockCount = v + 3), dock = st.dock.take(v + 3))
                st.dock.drop(v + 3).forEach { n = Layout.addApp(n, it) }
                n
            }
        }
        Choice("Sfondo del Dock", listOf("Vetro", "Pieno", "Nessuno"), p.dockStyle) { v -> store.prefs { it.copy(dockStyle = v) } }
        Toggle("Nomi nel Dock", p.dockLabels) { v -> store.prefs { it.copy(dockLabels = v) } }
    }
    SectionTitle("App nel Dock (tocca per rimuovere)")
    s.dock.mapNotNull { activity.apps.get(it) }.forEach { app ->
        Entry(app.label) { store.update { Layout.addApp(it.copy(dock = it.dock - app.key), app.key) } }
    }
    SectionTitle("Per aggiungerne: tieni premuta un'app nella Libreria")
}

@Composable
private fun WidgetSettings(activity: MainActivity) {
    val store = activity.store
    val p = store.state.prefs
    Card {
        Level("Arrotondamento", p.widgetCorner.toFloat(), 0f..36f, { "${it.toInt()} dp" }) { v -> store.prefs { it.copy(widgetCorner = v.toInt()) } }
        Level("Intensità widget WBCW", p.widgetOpacity, 0.1f..1f, ::percent) { v -> store.prefs { it.copy(widgetOpacity = v) } }
    }
    Entry("Aggiungi widget") { activity.ui.panel = Panel.WIDGETS }
    Card { Text("Per ridimensionare o rimuovere un widget tienilo premuto sulla Home.") }
}

@Composable
private fun ControlSettings(activity: MainActivity) {
    val store = activity.store
    val active = store.state.prefs.controls
    Card {
        (active + CONTROL_IDS.filter { it !in active }).forEach { id ->
            val index = active.indexOf(id)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(CONTROL_NAMES.getValue(id), Modifier.weight(1f))
                if (index > 0) TextButton({
                    store.prefs { p -> p.copy(controls = p.controls.toMutableList().also { it.add(index - 1, it.removeAt(index)) }) }
                }) { Text("↑") }
                Switch(index >= 0, { on -> store.prefs { it.copy(controls = if (on) it.controls + id else it.controls - id) } })
            }
        }
    }
    Entry("Apri Control Center", "Scorri verso il basso dalla parte alta destra") { activity.ui.panel = Panel.CONTROLS }
}

@Composable
private fun HiddenApps(activity: MainActivity) {
    val store = activity.store
    val hidden = store.state.hidden
    Card {
        Text("Le app nascoste non compaiono in Home, Dock, Libreria e ricerca.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        activity.apps.all.forEach { app ->
            key(app.key) {
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app, 36.dp)
                    Text(app.label, Modifier.weight(1f).padding(start = 12.dp))
                    Switch(app.key in hidden, { hide ->
                        store.update {
                            if (hide) Layout.compact(Layout.removeApp(it, app.key)).copy(hidden = it.hidden + app.key)
                            else it.copy(hidden = it.hidden - app.key)
                        }
                    })
                }
            }
        }
    }
}

@Composable
private fun Performance(activity: MainActivity) {
    val store = activity.store
    val p = store.state.prefs
    Card {
        Toggle("Sfocatura (Android 12+)", p.blur) { v -> store.prefs { it.copy(blur = v) } }
        Toggle("Animazioni", p.animations) { v -> store.prefs { it.copy(animations = v) } }
    }
    PillButton("Modalità massime prestazioni", Modifier.fillMaxWidth()) {
        store.prefs { it.copy(blur = false, animations = false, pageEffect = false) }
    }
    PillButton("Ripristina effetti", Modifier.fillMaxWidth(), primary = false) {
        store.prefs { it.copy(blur = true, animations = true, pageEffect = true) }
    }
    val runtime = Runtime.getRuntime()
    Card { Text("Memoria Java in uso: ${(runtime.totalMemory() - runtime.freeMemory()) / 1048576} MB\nApp rilevate: ${activity.apps.all.size}\nNessun servizio in background.") }
    Entry("Ricarica elenco app") { activity.apps.reload() }
}

@Composable
private fun Backup(activity: MainActivity) {
    Card { Text("Il backup contiene disposizione, cartelle, Dock, app nascoste e preferenze. La foto di sfondo personale non è inclusa; i widget Android si ripristinano solo sulla stessa installazione.") }
    PillButton("Esporta backup", Modifier.fillMaxWidth()) { activity.backup() }
    PillButton("Ripristina da file", Modifier.fillMaxWidth(), primary = false) { activity.chooseRestore() }
}

@Composable
private fun About() {
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    Column(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Logo(150.dp)
        Text("WBCW Launcher", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
        Text("Versione $version", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "Launcher Android nativo, Kotlin e Jetpack Compose.\nNessuna pubblicità, nessun tracciamento, nessun accesso a Internet.",
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 18.dp),
        )
    }
}
