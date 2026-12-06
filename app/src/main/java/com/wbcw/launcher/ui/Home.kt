package com.wbcw.launcher.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.*
import com.wbcw.launcher.MainActivity
import com.wbcw.launcher.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

private data class Drag(val itemId: String?, val dockKey: String?, val start: Offset, val pos: Offset, val moved: Boolean = false)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Home(activity: MainActivity) {
    val store = activity.store
    val state = store.state
    val prefs = state.prefs
    val ui = activity.ui
    val haptic = LocalHapticFeedback.current

    var drag by remember { mutableStateOf<Drag?>(null) }
    var gridRect by remember { mutableStateOf(Rect.Zero) }
    var dockRect by remember { mutableStateOf(Rect.Zero) }
    var rootWidth by remember { mutableFloatStateOf(1f) }
    var rootHeight by remember { mutableFloatStateOf(1f) }

    // Durante il trascinamento compare una pagina vuota in più; l'ultima pagina è la Libreria app.
    fun homePages(): Int = store.state.pages + if (drag?.moved == true) 1 else 0
    val pager = rememberPagerState { homePages() + 1 }
    val homeCount = homePages()
    val onLibrary = pager.currentPage >= homeCount
    val libShift by animateFloatAsState(if (onLibrary) 1f else 0f, prefs.spec(300), label = "library")
    val veil = if (LocalDark.current) Color.Black.copy(alpha = .45f) else Color.White.copy(alpha = .4f)

    LaunchedEffect(pager.currentPage) { ui.currentPage = pager.currentPage.coerceAtMost(store.state.pages - 1) }
    LaunchedEffect(ui.homeRequest) {
        if (ui.homeRequest > 0) {
            if (store.state.prefs.animations) pager.animateScrollToPage(0) else pager.scrollToPage(0)
        }
    }

    val current = drag
    val edge = when {
        current == null || !current.moved -> 0
        current.pos.x < rootWidth * .07f -> -1
        current.pos.x > rootWidth * .93f -> 1
        else -> 0
    }
    LaunchedEffect(edge) {
        while (edge != 0) {
            delay(550)
            val next = (pager.currentPage + edge).coerceIn(0, homePages() - 1)
            pager.animateScrollToPage(next)
        }
    }

    fun cellAt(pos: Offset): Triple<Int, Int, Boolean> {
        val p = store.state.prefs
        val cw = (gridRect.width / p.columns).coerceAtLeast(1f)
        val ch = (gridRect.height / p.rows).coerceAtLeast(1f)
        val fx = (pos.x - gridRect.left) / cw
        val fy = (pos.y - gridRect.top) / ch
        val x = fx.toInt().coerceIn(0, p.columns - 1)
        val y = fy.toInt().coerceIn(0, p.rows - 1)
        // Rilascio al centro = cartella, vicino al bordo = scambio.
        val centre = abs(fx - x - .5f) < .3f && abs(fy - y - .5f) < .33f
        return Triple(x, y, centre)
    }

    fun dockIndex(pos: Offset): Int {
        val n = maxOf(1, store.state.dock.size)
        return ((pos.x - dockRect.left) / (dockRect.width / n).coerceAtLeast(1f)).toInt().coerceIn(0, n - 1)
    }

    fun drop(d: Drag, page: Int) {
        store.update { s ->
            val next = when {
                dockRect.contains(d.pos) && d.dockKey != null -> Layout.reorderDock(s, d.dockKey, dockIndex(d.pos))
                dockRect.contains(d.pos) && d.itemId != null -> Layout.toDock(s, d.itemId, dockIndex(d.pos))
                !gridRect.contains(d.pos) -> s
                d.dockKey != null -> {
                    val (x, y, centre) = cellAt(d.pos)
                    Layout.dockToGrid(s, d.dockKey, page, x, y, centre)
                }
                else -> {
                    val item = s.items.firstOrNull { it.id == d.itemId }
                    if (item == null) s else {
                        val (x, y, centre) = cellAt(d.pos)
                        // Per i widget conta il centro dell'elemento, non l'angolo.
                        Layout.move(s, item.id, page, x - (item.w - 1) / 2, y - (item.h - 1) / 2, centre)
                    }
                }
            }
            Layout.compact(next)
        }
    }

    fun itemMenu(id: String?, dockKey: String?) {
        val item = store.state.items.firstOrNull { it.id == id }
        val key = dockKey ?: item?.takeIf { it.type == Type.APP }?.apps?.firstOrNull()
        val edit = MenuAction("Modifica Home") { ui.editing = true }
        ui.menu = when {
            key != null -> appMenu(activity, key, listOf(
                edit,
                MenuAction(if (dockKey != null) "Rimuovi dal Dock" else "Rimuovi dalla Home") {
                    store.update { Layout.compact(Layout.removeApp(it, key)) }
                },
            ))
            item != null && item.type == Type.FOLDER -> Menu(item.title, listOf(
                MenuAction("Apri") { ui.folderId = item.id },
                MenuAction("Rinomina") { ui.renameId = item.id },
                edit,
                MenuAction("Elimina cartella", danger = true) { activity.removeItem(item) },
            ))
            item != null -> Menu("Widget", listOf(
                MenuAction("Ridimensiona") { ui.resizeId = item.id },
                edit,
                MenuAction("Rimuovi widget", danger = true) { activity.removeItem(item) },
            ))
            else -> null
        }
    }

    fun homeMenu() {
        ui.menu = Menu("Home", listOf(
            MenuAction("Aggiungi widget") { ui.panel = Panel.WIDGETS },
            MenuAction("Modifica Home") { ui.editing = true },
            MenuAction("Sfondo") { ui.openSettings("Aspetto") },
            MenuAction("Control Center") { ui.panel = Panel.CONTROLS },
            MenuAction("Impostazioni WBCW") { ui.openSettings() },
        ))
    }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootWidth = it.size.width.toFloat(); rootHeight = it.size.height.toFloat() }
            .pointerInput(Unit) {
                var total = 0f
                var start = Offset.Zero
                detectVerticalDragGestures(
                    onDragStart = { start = it; total = 0f },
                    onDragEnd = {
                        if (total > 70.dp.toPx() && !ui.editing && pager.currentPage < homePages()) {
                            ui.panel = if (start.x > size.width * .45f && start.y < size.height * .4f) Panel.CONTROLS else Panel.SEARCH
                        }
                    },
                ) { _, dy -> total += dy }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (pager.currentPage >= homePages() || pager.isScrollInProgress) return@awaitEachGesture
                    val page = pager.currentPage
                    var itemId: String? = null
                    var dockKey: String? = null
                    if (dockRect.contains(down.position)) dockKey = store.state.dock.getOrNull(dockIndex(down.position))
                    else if (gridRect.contains(down.position)) {
                        val (x, y, _) = cellAt(down.position)
                        itemId = Layout.itemAt(store.state.items, page, x, y)?.id
                    } else return@awaitEachGesture

                    val wait = if (ui.editing) 160L else viewConfiguration.longPressTimeoutMillis
                    val released = withTimeoutOrNull(wait) {
                        var waiting = true
                        while (waiting) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val c = event.changes.firstOrNull { it.id == down.id }
                            waiting = c != null && c.pressed && event.changes.size == 1 &&
                                (c.position - down.position).getDistance() <= viewConfiguration.touchSlop
                        }
                        true
                    }
                    if (released != null) return@awaitEachGesture

                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    var session: Drag? = if (itemId != null || dockKey != null) Drag(itemId, dockKey, down.position, down.position) else null
                    drag = session
                    var finished = false
                    var dropPage = page
                    try {
                        var active = true
                        while (active) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val c = event.changes.firstOrNull { it.id == down.id }
                            event.changes.forEach { it.consume() }
                            if (c == null) {
                                active = false
                            } else {
                                val d = session
                                if (d != null) {
                                    val moved = d.moved || (c.position - d.start).getDistance() > viewConfiguration.touchSlop
                                    session = d.copy(pos = c.position, moved = moved)
                                    if (moved) ui.editing = true
                                    drag = session
                                }
                                if (!c.pressed) {
                                    finished = true
                                    active = false
                                }
                            }
                        }
                        dropPage = pager.currentPage.coerceAtMost(homePages() - 1)
                    } finally {
                        drag = null
                    }
                    if (finished) {
                        val d = session
                        if (d == null) homeMenu()
                        else if (d.moved) drop(d, dropPage)
                        else if (!ui.editing) itemMenu(d.itemId, d.dockKey)
                    }
                }
            },
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = libShift }.background(veil))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                if (ui.editing) {
                    GlassChip("+ Widget") { ui.panel = Panel.WIDGETS }
                    GlassChip("Fine") { ui.editing = false }
                } else {
                    Spacer(Modifier.width(1.dp))
                    Box(Modifier.pressable { ui.panel = Panel.CONTROLS }.glass(18.dp, .2f).padding(horizontal = 12.dp, vertical = 7.dp)) {
                        Glyph(G.CONTROLS, Color.White, 18.dp)
                    }
                }
            }
            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f),
                beyondViewportPageCount = 1,
                userScrollEnabled = drag == null,
            ) { page ->
                val effect = Modifier.graphicsLayer {
                    if (prefs.animations && prefs.pageEffect) {
                        val off = abs((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceAtMost(1f)
                        scaleX = 1f - off * .1f
                        scaleY = 1f - off * .1f
                        alpha = 1f - off * .45f
                    }
                }
                if (page >= homeCount) {
                    Box(effect.fillMaxSize()) { AppLibrary(activity) }
                } else {
                    BoxWithConstraints(
                        effect.fillMaxSize().padding(horizontal = 12.dp)
                            .onGloballyPositioned {
                                // Solo la pagina ferma definisce l'area della griglia.
                                if (page == pager.currentPage && !pager.isScrollInProgress) gridRect = it.boundsInRoot()
                            },
                    ) {
                        val cw = maxWidth / prefs.columns
                        val ch = maxHeight / prefs.rows
                        state.items.filter { it.page == page }.forEach { item ->
                            key(item.id) {
                                val x by animateDpAsState(cw * item.x, prefs.spec(), label = "x")
                                val y by animateDpAsState(ch * item.y, prefs.spec(), label = "y")
                                val w by animateDpAsState(cw * item.w, prefs.spec(), label = "w")
                                val h by animateDpAsState(ch * item.h, prefs.spec(), label = "h")
                                val hidden = drag?.let { it.moved && it.itemId == item.id } == true
                                Box(Modifier.offset(x, y).size(w, h).graphicsLayer { alpha = if (hidden) 0f else 1f }.wiggle(ui.editing, item.id)) {
                                    when (item.type) {
                                        Type.APP -> HomeApp(activity, item.apps.first(), cw, ch, prefs.showLabels)
                                        Type.FOLDER -> FolderIcon(activity, item, cw, ch, rootWidth, rootHeight)
                                        else -> WidgetView(activity, item, w, h)
                                    }
                                    if (ui.editing) {
                                        Box(Modifier.align(Alignment.TopStart)) {
                                            RemoveBadge {
                                                if (item.type == Type.APP) store.update { Layout.compact(Layout.removeApp(it, item.apps.first())) }
                                                else activity.removeItem(item)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pillola di ricerca / indicatore pagine
            Box(Modifier.fillMaxWidth().height(40.dp), contentAlignment = Alignment.Center) {
                if (!onLibrary) {
                    if (pager.isScrollInProgress || ui.editing || !prefs.showSearchPill) {
                        Row(Modifier.glass(20.dp, .05f).padding(horizontal = 10.dp, vertical = 8.dp), Arrangement.spacedBy(6.dp)) {
                            repeat(homeCount + 1) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White.copy(alpha = if (it == pager.currentPage) 1f else .35f)))
                            }
                        }
                    } else {
                        Row(
                            Modifier.pressable { ui.panel = Panel.SEARCH }.glass(20.dp, .05f).padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Glyph(G.SEARCH, Color.White, 13.dp)
                            Spacer(Modifier.width(5.dp))
                            Text("Cerca", color = Color.White, fontSize = 13.sp)
                        }
                    }
                }
            }

            val dockBase = when (prefs.dockStyle) {
                1 -> Modifier.clip(RoundedCornerShape(32.dp)).background(Color(0xF2120A22))
                2 -> Modifier
                else -> Modifier.glass(32.dp, .12f)
            }
            Row(
                Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp).fillMaxWidth()
                    .height(if (prefs.dockLabels) 104.dp else 90.dp)
                    .graphicsLayer { translationY = libShift * size.height * 1.4f; alpha = 1f - libShift }
                    .onGloballyPositioned { if (!onLibrary) dockRect = it.boundsInRoot() }
                    .then(dockBase),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                state.dock.forEach { appKey ->
                    key(appKey) {
                        val hidden = drag?.let { it.moved && it.dockKey == appKey } == true
                        Box(Modifier.weight(1f).fillMaxHeight().graphicsLayer { alpha = if (hidden) 0f else 1f }.wiggle(ui.editing, appKey)) {
                            HomeApp(activity, appKey, 80.dp, 90.dp, prefs.dockLabels)
                        }
                    }
                }
            }
        }

        // Elemento trascinato, disegnato sotto il dito
        val dragged = drag
        if (dragged != null && dragged.moved) {
            val side = 72.dp
            val half = with(LocalDensity.current) { side.toPx() / 2 }
            val item = state.items.firstOrNull { it.id == dragged.itemId }
            val appKey = dragged.dockKey ?: item?.takeIf { it.type == Type.APP }?.apps?.firstOrNull()
            Box(
                Modifier.offset { IntOffset((dragged.pos.x - half).roundToInt(), (dragged.pos.y - half).roundToInt()) }
                    .size(side).graphicsLayer { scaleX = 1.12f; scaleY = 1.12f; alpha = .92f },
                contentAlignment = Alignment.Center,
            ) {
                val app = appKey?.let { activity.apps.get(it) }
                if (app != null) AppIcon(app, 60.dp * prefs.iconScale)
                else Box(Modifier.size(60.dp).glass(18.dp, .4f), contentAlignment = Alignment.Center) {
                    Text(if (item?.type == Type.FOLDER) item.title else "Widget", color = Color.White, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun GlassChip(text: String, onClick: () -> Unit) {
    Box(Modifier.pressable { onClick() }.glass(18.dp, .2f).padding(horizontal = 14.dp, vertical = 7.dp)) {
        Text(text, color = if (LocalDark.current) Color.White else Color(0xFF160F24), fontSize = 13.sp)
    }
}

@Composable
private fun Modifier.wiggle(active: Boolean, seed: String): Modifier {
    if (!active || !LocalPrefs.current.animations) return this
    val transition = rememberInfiniteTransition(label = "wiggle")
    val angle = transition.animateFloat(
        initialValue = -1.3f, targetValue = 1.3f,
        animationSpec = infiniteRepeatable(tween(120 + abs(seed.hashCode() % 40), easing = LinearEasing), RepeatMode.Reverse),
        label = "angle",
    )
    return this.graphicsLayer { rotationZ = angle.value }
}

@Composable
private fun RemoveBadge(onClick: () -> Unit) {
    Box(
        Modifier.padding(2.dp).pressable { onClick() }.size(24.dp).clip(CircleShape).background(Color(0xEE3A3047)),
        contentAlignment = Alignment.Center,
    ) { Glyph(G.MINUS, Color.White, 18.dp) }
}

@Composable
fun HomeApp(activity: MainActivity, appKey: String, cellW: Dp, cellH: Dp, label: Boolean) {
    val app = activity.apps.get(appKey) ?: return
    val prefs = LocalPrefs.current
    val size = iconSize(cellW, cellH, prefs.iconScale, label)
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        AppIcon(app, size, Modifier.pressable(enabled = !activity.ui.editing) { activity.launchApp(appKey, it.toAndroid()) })
        if (label) Label(app.label, onWallpaper(), Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp))
    }
}

fun iconSize(cellW: Dp, cellH: Dp, scale: Float, label: Boolean): Dp =
    minOf(60.dp * scale, cellW - 8.dp, cellH - if (label) 22.dp else 6.dp).coerceAtLeast(24.dp)
