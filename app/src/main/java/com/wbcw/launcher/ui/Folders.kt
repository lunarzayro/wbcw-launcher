package com.wbcw.launcher.ui

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.wbcw.launcher.MainActivity
import com.wbcw.launcher.model.*

@Composable
private fun Modifier.folderSurface(radius: Dp): Modifier {
    val prefs = LocalPrefs.current
    return when (prefs.folderStyle) {
        1 -> this.clip(RoundedCornerShape(radius)).background(Color(0xF2191029))
        2 -> this.clip(RoundedCornerShape(radius)).background(prefs.accentColor.copy(alpha = .72f))
        else -> this.glass(radius, .12f)
    }
}

@Composable
fun FolderIcon(activity: MainActivity, item: Item, cellW: Dp, cellH: Dp, rootW: Float, rootH: Float) {
    val prefs = LocalPrefs.current
    val ui = activity.ui
    val size = iconSize(cellW, cellH, prefs.iconScale, prefs.showLabels)
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        Box(
            Modifier.pressable(enabled = !ui.editing) {
                ui.folderOrigin = androidx.compose.ui.geometry.Offset(
                    (it.center.x / rootW).coerceIn(0f, 1f), (it.center.y / rootH).coerceIn(0f, 1f),
                )
                ui.folderId = item.id
            }.size(size).folderSurface(size * .27f).padding(size * .11f),
        ) {
            val mini = size * .22f
            Column(verticalArrangement = Arrangement.spacedBy(size * .06f)) {
                item.apps.mapNotNull { activity.apps.get(it) }.take(9).chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(size * .06f)) { row.forEach { AppIcon(it, mini) } }
                }
            }
        }
        if (prefs.showLabels) Label(item.title, onWallpaper(), Modifier.padding(top = 4.dp))
    }
}

@Composable
fun FolderOverlay(activity: MainActivity) {
    val prefs = LocalPrefs.current
    val ui = activity.ui
    var lastId by remember { mutableStateOf<String?>(null) }
    ui.folderId?.let { lastId = it }
    val folder = activity.store.state.items.firstOrNull { it.id == lastId && it.type == Type.FOLDER }
    val origin = TransformOrigin(ui.folderOrigin.x, ui.folderOrigin.y)
    AnimatedVisibility(
        visible = ui.folderId != null && folder != null,
        enter = if (!prefs.animations) EnterTransition.None else fadeIn(prefs.spec()) + scaleIn(prefs.spec(300), .25f, origin),
        exit = if (!prefs.animations) ExitTransition.None else fadeOut(prefs.spec(200)) + scaleOut(prefs.spec(220), .25f, origin),
    ) {
        if (folder == null) return@AnimatedVisibility
        Column(
            Modifier.fillMaxSize().pressable { ui.folderId = null }.background(Color.Black.copy(alpha = .35f)).padding(28.dp),
            Arrangement.Center, Alignment.CenterHorizontally,
        ) {
            Text(
                folder.title, Modifier.pressable { ui.renameId = folder.id }.padding(12.dp),
                color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            )
            Column(
                Modifier.fillMaxWidth().heightIn(max = 440.dp).pressable { }.folderSurface(34.dp)
                    .verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                folder.apps.mapNotNull { activity.apps.get(it) }.chunked(prefs.folderColumns).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { app ->
                            Column(
                                Modifier.weight(1f).pressable(
                                    onLong = {
                                        ui.menu = appMenu(activity, app.key, listOf(MenuAction("Sposta fuori dalla cartella") {
                                            activity.store.update { s -> Layout.takeOutOfFolder(s, folder.id, app.key) }
                                            if (activity.store.state.items.none { it.id == folder.id && it.type == Type.FOLDER }) ui.folderId = null
                                        }))
                                    },
                                ) { activity.launchApp(app.key, it.toAndroid()); ui.folderId = null },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                AppIcon(app, 56.dp * prefs.iconScale)
                                Label(app.label, Color.White, Modifier.padding(top = 5.dp))
                            }
                        }
                        repeat(prefs.folderColumns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

fun appMenu(activity: MainActivity, key: String, extra: List<MenuAction> = emptyList()): Menu {
    val store = activity.store
    return Menu(activity.apps.byKey[key]?.label ?: "App", extra + listOf(
        MenuAction("Nascondi app") {
            store.update { Layout.compact(Layout.removeApp(it, key)).copy(hidden = it.hidden + key) }
            activity.toast("Nascosta. La ritrovi in Impostazioni WBCW › App nascoste")
        },
        MenuAction("Informazioni app") { activity.apps.info(key) },
        MenuAction("Disinstalla", danger = true) { activity.apps.uninstall(key) },
    ))
}

/** Menu contestuale, rinomina e ridimensionamento. */
@Composable
fun Dialogs(activity: MainActivity) {
    val ui = activity.ui
    val store = activity.store
    val prefs = LocalPrefs.current
    var lastMenu by remember { mutableStateOf<Menu?>(null) }
    ui.menu?.let { lastMenu = it }
    AnimatedVisibility(
        visible = ui.menu != null,
        enter = if (!prefs.animations) EnterTransition.None else fadeIn(prefs.spec(180)) + scaleIn(prefs.spec(220), .88f),
        exit = if (!prefs.animations) ExitTransition.None else fadeOut(prefs.spec(140)) + scaleOut(prefs.spec(140), .92f),
    ) {
        val menu = lastMenu ?: return@AnimatedVisibility
        Box(Modifier.fillMaxSize().pressable { ui.menu = null }.background(Color.Black.copy(alpha = .45f)).padding(40.dp), Alignment.Center) {
            Column(
                Modifier.widthIn(max = 320.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = .97f)).padding(vertical = 8.dp),
            ) {
                Text(menu.title, Modifier.padding(horizontal = 22.dp, vertical = 10.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                menu.actions.forEach { action ->
                    Text(
                        action.label,
                        Modifier.fillMaxWidth().pressable { ui.menu = null; action.run() }.padding(horizontal = 22.dp, vertical = 14.dp),
                        color = if (action.danger) Color(0xFFFF5C7A) else MaterialTheme.colorScheme.onSurface, fontSize = 16.sp,
                    )
                }
            }
        }
    }

    val rename = store.state.items.firstOrNull { it.id == ui.renameId }
    if (rename != null) {
        var name by remember(rename.id) { mutableStateOf(rename.title) }
        AlertDialog(
            onDismissRequest = { ui.renameId = null },
            title = { Text("Nome cartella") },
            text = {
                BasicTextField(
                    name, { name = it.take(30) }, singleLine = true,
                    textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp),
                )
            },
            confirmButton = {
                TextButton({
                    store.update { s -> s.copy(items = s.items.map { if (it.id == rename.id) it.copy(title = name.ifBlank { "Cartella" }) else it }) }
                    ui.renameId = null
                }) { Text("Salva") }
            },
            dismissButton = { TextButton({ ui.renameId = null }) { Text("Annulla") } },
        )
    }

    val widget = store.state.items.firstOrNull { it.id == ui.resizeId }
    if (widget != null) {
        fun change(dw: Int, dh: Int) {
            val before = store.state
            store.update { Layout.resize(it, widget.id, widget.w + dw, widget.h + dh) }
            if (store.state == before) activity.toast("Spazio non disponibile")
        }
        AlertDialog(
            onDismissRequest = { ui.resizeId = null },
            title = { Text("Dimensione widget") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Stepper("Larghezza", widget.w, { change(-1, 0) }, { change(1, 0) })
                    Stepper("Altezza", widget.h, { change(0, -1) }, { change(0, 1) })
                }
            },
            confirmButton = { TextButton({ ui.resizeId = null }) { Text("Fine") } },
        )
    }
}

@Composable
fun Stepper(label: String, value: Int, minus: () -> Unit, plus: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        PillButton("−", primary = false, onClick = minus)
        Text("$value", Modifier.width(40.dp), textAlign = TextAlign.Center)
        PillButton("+", primary = false, onClick = plus)
    }
}
