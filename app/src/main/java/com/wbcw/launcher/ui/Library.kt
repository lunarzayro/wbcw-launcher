package com.wbcw.launcher.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.*
import com.wbcw.launcher.MainActivity
import com.wbcw.launcher.data.AppEntry
import com.wbcw.launcher.model.Layout
import java.text.Normalizer

private fun plain(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

fun search(apps: List<AppEntry>, query: String): List<AppEntry> {
    val q = plain(query.trim())
    if (q.isEmpty()) return apps
    return apps.filter { plain(it.label).contains(q) }.sortedBy { if (plain(it.label).startsWith(q)) 0 else 1 }
}

fun libraryMenu(activity: MainActivity, key: String): Menu {
    val store = activity.store
    return appMenu(activity, key, listOf(
        MenuAction("Aggiungi alla Home") {
            if (store.state.items.any { key in it.apps } || key in store.state.dock) activity.toast("È già sulla Home o nel Dock")
            else { store.update { Layout.addApp(it, key, activity.ui.currentPage) }; activity.toast("Aggiunta alla Home") }
        },
        MenuAction("Aggiungi al Dock") {
            val s = store.state
            when {
                key in s.dock -> activity.toast("È già nel Dock")
                s.dock.size >= s.prefs.dockCount -> activity.toast("Il Dock è pieno")
                else -> store.update { val n = Layout.compact(Layout.removeApp(it, key)); n.copy(dock = n.dock + key) }
            }
        },
    ))
}

@Composable
private fun fgColor(): Color = if (LocalDark.current) Color.White else Color(0xFF160F24)

@Composable
fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, onGo: () -> Unit = {}) {
    val fg = fgColor()
    Row(modifier.fillMaxWidth().glass(18.dp, .3f).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(G.SEARCH, fg.copy(alpha = .7f), 18.dp)
        Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            if (query.isEmpty()) Text("Cerca app", color = fg.copy(alpha = .55f), fontSize = 16.sp)
            BasicTextField(
                query, onChange, Modifier.fillMaxWidth(), singleLine = true,
                textStyle = TextStyle(color = fg, fontSize = 16.sp), cursorBrush = SolidColor(fg),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onGo() }),
            )
        }
        if (query.isNotEmpty()) Glyph(G.CLOSE, fg, 18.dp, Modifier.pressable { onChange("") })
    }
}

@Composable
private fun AppRow(activity: MainActivity, app: AppEntry, close: Boolean = false) {
    val fg = fgColor()
    Row(
        Modifier.fillMaxWidth().pressable(onLong = { activity.ui.menu = libraryMenu(activity, app.key) }) {
            activity.launchApp(app.key, it.toAndroid())
            if (close) activity.ui.panel = Panel.NONE
        }.padding(vertical = 8.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app, 44.dp)
        Column(Modifier.padding(start = 14.dp)) {
            Text(app.label, color = fg, fontSize = 16.sp)
            Text(app.category, color = fg.copy(alpha = .6f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun IconTile(activity: MainActivity, app: AppEntry, modifier: Modifier) {
    Column(
        modifier.pressable(onLong = { activity.ui.menu = libraryMenu(activity, app.key) }) { activity.launchApp(app.key, it.toAndroid()) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIcon(app, 54.dp)
        Label(app.label, fgColor(), Modifier.padding(top = 4.dp))
    }
}

@Composable
fun AppLibrary(activity: MainActivity) {
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(activity.ui.homeRequest) { query = ""; open = null }
    val state = activity.store.state
    val apps = activity.apps.visible()
    val recents = state.recents.mapNotNull { activity.apps.get(it) }.take(4)
    val frequent = state.usage.entries.sortedByDescending { it.value }.mapNotNull { activity.apps.get(it.key) }.take(4)
    val groups = remember(apps) { apps.groupBy { it.category }.toList().sortedByDescending { it.second.size } }
    val fg = fgColor()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SearchField(query, { query = it }, Modifier.padding(bottom = 12.dp)) {
            search(apps, query).firstOrNull()?.let { activity.launchApp(it.key) }
        }
        val selected = groups.firstOrNull { it.first == open }
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (query.isNotBlank()) {
                items(search(apps, query), key = { it.key }) { AppRow(activity, it) }
            } else if (selected != null) {
                item {
                    Row(Modifier.pressable { open = null }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("‹  ${selected.first}", color = fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }
                items(selected.second, key = { it.key }) { AppRow(activity, it) }
            } else {
                listOf("Suggerite" to frequent, "Usate di recente" to recents).forEach { (title, list) ->
                    if (list.isNotEmpty()) item {
                        Column(Modifier.fillMaxWidth().glass(26.dp, .08f).animateContentSize().padding(12.dp)) {
                            Text(title, color = fg, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 10.dp))
                            Row {
                                list.forEach { IconTile(activity, it, Modifier.weight(1f)) }
                                repeat(4 - list.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                items(groups.chunked(2)) { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { (name, list) -> CategoryCard(activity, name, list, Modifier.weight(1f)) { open = name } }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryCard(activity: MainActivity, name: String, list: List<AppEntry>, modifier: Modifier, expand: () -> Unit) {
    val fg = fgColor()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.fillMaxWidth().aspectRatio(1f).pressable { expand() }.glass(28.dp, .1f).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (row in 0..1) Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (col in 0..1) {
                    val n = row * 2 + col
                    val app = list.getOrNull(n)
                    BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        val side = minOf(maxWidth, maxHeight) * .94f
                        when {
                            // La quarta casella apre l'intera categoria.
                            n == 3 && list.size > 4 -> Box(
                                Modifier.size(side).pressable { expand() }.glass(side * .22f, .25f),
                                contentAlignment = Alignment.Center,
                            ) { Text("+${list.size - 3}", color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                            app != null -> AppIcon(app, side, Modifier.pressable(onLong = { activity.ui.menu = libraryMenu(activity, app.key) }) { activity.launchApp(app.key, it.toAndroid()) })
                            else -> Unit
                        }
                    }
                }
            }
        }
        Text(name, Modifier.pressable { expand() }.padding(top = 6.dp), color = fg, fontSize = 12.5.sp, maxLines = 1)
    }
}

@Composable
fun SearchPanel(activity: MainActivity) {
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val apps = activity.apps.visible()
    val results = if (query.isBlank()) activity.store.state.recents.mapNotNull { activity.apps.get(it) } else search(apps, query)
    val bg = if (LocalDark.current) Color(0xD907040D) else Color(0xD9F4F0FC)
    Column(Modifier.fillMaxSize().background(bg).statusBarsPadding().imePadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SearchField(query, { query = it }, Modifier.weight(1f).focusRequester(focus)) {
                results.firstOrNull()?.let { activity.launchApp(it.key); activity.ui.panel = Panel.NONE }
            }
            Text("Annulla", Modifier.pressable { activity.ui.panel = Panel.NONE }.padding(start = 12.dp), color = MaterialTheme.colorScheme.primary)
        }
        LazyColumn(Modifier.fillMaxSize().padding(top = 8.dp)) {
            if (results.isEmpty()) item {
                Text(if (query.isBlank()) "Scrivi il nome di un'app" else "Nessuna app trovata", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(results, key = { it.key }) { AppRow(activity, it, close = true) }
        }
    }
}
