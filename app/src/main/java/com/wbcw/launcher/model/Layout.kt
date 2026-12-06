package com.wbcw.launcher.model

import java.util.UUID

/** Logica pura della griglia: nessuna dipendenza da Android, testabile su JVM. */
object Layout {
    fun newId(): String = UUID.randomUUID().toString()

    private fun overlaps(i: Item, page: Int, x: Int, y: Int, w: Int, h: Int) =
        i.page == page && x < i.x + i.w && i.x < x + w && y < i.y + i.h && i.y < y + h

    fun itemAt(items: List<Item>, page: Int, x: Int, y: Int): Item? =
        items.firstOrNull { overlaps(it, page, x, y, 1, 1) }

    fun fits(items: List<Item>, page: Int, x: Int, y: Int, w: Int, h: Int, cols: Int, rows: Int, ignore: String? = null): Boolean =
        x >= 0 && y >= 0 && x + w <= cols && y + h <= rows &&
            items.none { it.id != ignore && overlaps(it, page, x, y, w, h) }

    /** Primo spazio libero a partire da startPage; se necessario restituisce una pagina nuova. */
    fun findSlot(items: List<Item>, w: Int, h: Int, cols: Int, rows: Int, startPage: Int = 0): Triple<Int, Int, Int> {
        val cw = w.coerceIn(1, cols)
        val ch = h.coerceIn(1, rows)
        var page = startPage
        while (true) {
            for (y in 0..rows - ch) for (x in 0..cols - cw) {
                if (fits(items, page, x, y, cw, ch, cols, rows)) return Triple(page, x, y)
            }
            page++
        }
    }

    fun add(s: LauncherState, item: Item, startPage: Int = 0): LauncherState {
        val w = item.w.coerceIn(1, s.prefs.columns)
        val h = item.h.coerceIn(1, s.prefs.rows)
        val (p, x, y) = findSlot(s.items, w, h, s.prefs.columns, s.prefs.rows, startPage)
        return s.copy(
            items = s.items + item.copy(page = p, x = x, y = y, w = w, h = h),
            pages = maxOf(s.pages, p + 1),
        )
    }

    fun addApp(s: LauncherState, key: String, startPage: Int = 0): LauncherState =
        add(s, Item(newId(), Type.APP, 0, 0, 0, apps = listOf(key)), startPage)

    /** Riadatta tutto dopo un cambio di griglia. */
    fun reflow(s: LauncherState): LauncherState {
        val cols = s.prefs.columns
        val rows = s.prefs.rows
        val placed = mutableListOf<Item>()
        val pending = mutableListOf<Item>()
        s.items.sortedWith(compareBy<Item>({ it.page }, { it.y }, { it.x })).forEach {
            val c = it.copy(w = it.w.coerceIn(1, cols), h = it.h.coerceIn(1, rows))
            if (fits(placed, c.page, c.x, c.y, c.w, c.h, cols, rows)) placed.add(c) else pending.add(c)
        }
        pending.forEach {
            val (p, x, y) = findSlot(placed, it.w, it.h, cols, rows, it.page)
            placed.add(it.copy(page = p, x = x, y = y))
        }
        val pages = maxOf(s.pages, (placed.maxOfOrNull { it.page } ?: 0) + 1)
        return s.copy(items = placed, pages = pages)
    }

    /** Rimuove le pagine vuote. */
    fun compact(s: LauncherState): LauncherState {
        val used = s.items.map { it.page }.distinct().sorted()
        val map = used.withIndex().associate { it.value to it.index }
        return s.copy(items = s.items.map { it.copy(page = map.getValue(it.page)) }, pages = maxOf(1, used.size))
    }

    private fun merge(target: Item, key: String, folderName: String): Item =
        if (target.type == Type.FOLDER) target.copy(apps = (target.apps + key).distinct())
        else target.copy(type = Type.FOLDER, apps = (target.apps + key).distinct(), title = folderName)

    /** Sposta un elemento in una cella. Con merge=true due app diventano una cartella. */
    fun move(s: LauncherState, id: String, page: Int, x: Int, y: Int, merge: Boolean, folderName: String = "Cartella"): LauncherState {
        val item = s.items.firstOrNull { it.id == id } ?: return s
        val cols = s.prefs.columns
        val rows = s.prefs.rows
        val pages = maxOf(s.pages, page + 1)
        val nx = x.coerceIn(0, maxOf(0, cols - item.w))
        val ny = y.coerceIn(0, maxOf(0, rows - item.h))
        if (fits(s.items, page, nx, ny, item.w, item.h, cols, rows, id)) {
            return s.copy(items = s.items.map { if (it.id == id) it.copy(page = page, x = nx, y = ny) else it }, pages = pages)
        }
        val px = x.coerceIn(0, cols - 1)
        val py = y.coerceIn(0, rows - 1)
        val target = itemAt(s.items.filter { it.id != id }, page, px, py) ?: return s
        if (merge && item.type == Type.APP && target.isIcon) {
            val merged = merge(target, item.apps.first(), folderName)
            return s.copy(items = s.items.filter { it.id != id }.map { if (it.id == target.id) merged else it })
        }
        if (target.w == item.w && target.h == item.h) {
            return s.copy(
                items = s.items.map {
                    when (it.id) {
                        id -> it.copy(page = target.page, x = target.x, y = target.y)
                        target.id -> it.copy(page = item.page, x = item.x, y = item.y)
                        else -> it
                    }
                },
                pages = pages,
            )
        }
        return s
    }

    /** Porta un'icona della Home nel Dock; se è pieno scambia con l'app in quella posizione. */
    fun toDock(s: LauncherState, id: String, index: Int): LauncherState {
        val item = s.items.firstOrNull { it.id == id && it.type == Type.APP } ?: return s
        val key = item.apps.first()
        val dock = s.dock.toMutableList()
        if (key in dock) return s.copy(items = s.items.filter { it.id != id })
        if (dock.size < s.prefs.dockCount) {
            dock.add(index.coerceIn(0, dock.size), key)
            return s.copy(items = s.items.filter { it.id != id }, dock = dock)
        }
        val i = index.coerceIn(0, dock.size - 1)
        val old = dock[i]
        dock[i] = key
        return s.copy(items = s.items.map { if (it.id == id) it.copy(apps = listOf(old)) else it }, dock = dock)
    }

    fun reorderDock(s: LauncherState, key: String, index: Int): LauncherState {
        if (key !in s.dock) return s
        val dock = s.dock.toMutableList()
        dock.remove(key)
        dock.add(index.coerceIn(0, dock.size), key)
        return s.copy(dock = dock)
    }

    fun dockToGrid(s: LauncherState, key: String, page: Int, x: Int, y: Int, merge: Boolean, folderName: String = "Cartella"): LauncherState {
        if (key !in s.dock) return s
        val pages = maxOf(s.pages, page + 1)
        val target = itemAt(s.items, page, x, y)
            ?: return s.copy(dock = s.dock - key, items = s.items + Item(newId(), Type.APP, page, x, y, apps = listOf(key)), pages = pages)
        if (merge && target.isIcon) {
            val merged = merge(target, key, folderName)
            return s.copy(dock = s.dock - key, items = s.items.map { if (it.id == target.id) merged else it })
        }
        if (target.type == Type.APP) {
            val other = target.apps.first()
            return s.copy(
                dock = s.dock.map { if (it == key) other else it },
                items = s.items.map { if (it.id == target.id) it.copy(apps = listOf(key)) else it },
            )
        }
        return s
    }

    private fun shrink(i: Item): Item? = when {
        i.apps.isEmpty() -> null
        i.type == Type.FOLDER && i.apps.size == 1 -> i.copy(type = Type.APP, title = "")
        else -> i
    }

    /** Elimina un'app da Home, cartelle e Dock. */
    fun removeApp(s: LauncherState, key: String): LauncherState = s.copy(
        dock = s.dock - key,
        items = s.items.mapNotNull { if (it.isWidget || key !in it.apps) it else shrink(it.copy(apps = it.apps - key)) },
    )

    fun takeOutOfFolder(s: LauncherState, folderId: String, key: String): LauncherState {
        val folder = s.items.firstOrNull { it.id == folderId } ?: return s
        val rest = s.items.mapNotNull { if (it.id == folderId) shrink(it.copy(apps = it.apps - key)) else it }
        return addApp(s.copy(items = rest), key, folder.page)
    }

    fun resize(s: LauncherState, id: String, w: Int, h: Int): LauncherState {
        val item = s.items.firstOrNull { it.id == id } ?: return s
        val cols = s.prefs.columns
        val rows = s.prefs.rows
        if (w < 1 || h < 1 || w > cols || h > rows) return s
        val x = item.x.coerceAtMost(cols - w)
        val y = item.y.coerceAtMost(rows - h)
        if (!fits(s.items, item.page, x, y, w, h, cols, rows, id)) return s
        return s.copy(items = s.items.map { if (it.id == id) it.copy(x = x, y = y, w = w, h = h) else it })
    }
}
