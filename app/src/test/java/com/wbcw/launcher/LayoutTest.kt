package com.wbcw.launcher

import com.wbcw.launcher.data.Codec
import com.wbcw.launcher.model.*
import org.junit.Assert.*
import org.junit.Test

class LayoutTest {
    private fun base(): LauncherState {
        var s = LauncherState()
        listOf("a", "b", "c").forEach { s = Layout.addApp(s, it) }
        return s
    }

    @Test fun addPlacesInFreeCells() {
        val s = base()
        assertEquals(setOf(0 to 0, 1 to 0, 2 to 0), s.items.map { it.x to it.y }.toSet())
    }

    @Test fun overflowCreatesNewPage() {
        var s = LauncherState()
        repeat(25) { s = Layout.addApp(s, "app$it") }
        assertEquals(2, s.pages)
        assertEquals(1, s.items.count { it.page == 1 })
    }

    @Test fun dropOnAppMakesFolder() {
        val s = base()
        val a = s.items.first { it.apps[0] == "a" }
        val b = s.items.first { it.apps[0] == "b" }
        val n = Layout.move(s, a.id, 0, b.x, b.y, merge = true)
        assertEquals(2, n.items.size)
        assertEquals(listOf("b", "a"), n.items.first { it.type == Type.FOLDER }.apps)
    }

    @Test fun dropOnAppWithoutMergeSwaps() {
        val s = base()
        val a = s.items.first { it.apps[0] == "a" }
        val b = s.items.first { it.apps[0] == "b" }
        val n = Layout.move(s, a.id, 0, b.x, b.y, merge = false)
        assertEquals(b.x, n.items.first { it.id == a.id }.x)
        assertEquals(a.x, n.items.first { it.id == b.id }.x)
    }

    @Test fun lastAppLeavesFolderDissolvesIt() {
        val s = base()
        val a = s.items.first { it.apps[0] == "a" }
        val b = s.items.first { it.apps[0] == "b" }
        val folder = Layout.move(s, a.id, 0, b.x, b.y, merge = true)
        val f = folder.items.first { it.type == Type.FOLDER }
        val out = Layout.removeApp(folder, "a")
        assertEquals(Type.APP, out.items.first { it.id == f.id }.type)
    }

    @Test fun dockMovesAndSwapsWhenFull() {
        var s = base().copy(dock = listOf("d1", "d2", "d3", "d4"))
        val a = s.items.first { it.apps[0] == "a" }
        s = Layout.toDock(s, a.id, 1)
        assertEquals(listOf("d1", "a", "d3", "d4"), s.dock)
        assertEquals("d2", s.items.first { it.id == a.id }.apps[0])
    }

    @Test fun reflowKeepsEverything() {
        var s = LauncherState()
        repeat(20) { s = Layout.addApp(s, "app$it") }
        val n = Layout.reflow(s.copy(prefs = s.prefs.copy(columns = 3, rows = 4)))
        assertEquals(20, n.items.size)
        val cells = n.items.map { Triple(it.page, it.x, it.y) }
        assertEquals(cells.size, cells.toSet().size)
        assertTrue(n.items.all { it.x < 3 && it.y < 4 })
    }

    @Test fun widgetResizeRespectsNeighbours() {
        var s = LauncherState()
        s = Layout.add(s, Item("w", Type.CLOCK, 0, 0, 0, 2, 2))
        s = Layout.addApp(s, "a") // finisce in (2,0)
        assertEquals(s, Layout.resize(s, "w", 3, 2))
        assertEquals(1, Layout.resize(s, "w", 2, 1).items.first { it.id == "w" }.h)
    }

    @Test fun codecRoundTrip() {
        var s = base().copy(dock = listOf("x"), hidden = setOf("h"), onboarded = true)
        s = s.copy(prefs = s.prefs.copy(columns = 5, accent = 0xFFA855F7))
        val back = Codec.decode(Codec.encode(s))
        assertEquals(s.prefs.columns, back.prefs.columns)
        assertEquals(s.prefs.accent, back.prefs.accent)
        assertEquals(s.dock, back.dock)
        assertEquals(s.hidden, back.hidden)
        assertEquals(s.items.size, back.items.size)
    }

    @Test fun codecRejectsForeignFiles() {
        assertThrows(Exception::class.java) { Codec.decode("{\"format\":\"altro\"}") }
    }

    @Test fun categoriesFallbackToPackageName() {
        assertEquals("Social", Categories.of("org.telegram.messenger", -1))
        assertEquals("Altro", Categories.of("com.example.xyz", -1))
    }
}
