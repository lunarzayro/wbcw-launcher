package com.wbcw.launcher.data

import com.wbcw.launcher.model.*
import org.json.JSONArray
import org.json.JSONObject

/** Serializzazione JSON della configurazione (salvataggio e backup). */
object Codec {
    private const val FORMAT = "wbcw-launcher"

    private fun arr(l: Collection<String>) = JSONArray().also { a -> l.forEach { a.put(it) } }
    private fun JSONObject.strings(name: String): List<String> {
        val a = optJSONArray(name) ?: return emptyList()
        return List(a.length()) { a.getString(it) }
    }

    fun encode(s: LauncherState): String {
        val p = s.prefs
        val prefs = JSONObject()
            .put("columns", p.columns).put("rows", p.rows).put("iconScale", p.iconScale.toDouble())
            .put("showLabels", p.showLabels).put("iconShape", p.iconShape).put("tintIcons", p.tintIcons)
            .put("themeMode", p.themeMode).put("accent", p.accent).put("wallpaper", p.wallpaper)
            .put("wallpaperDim", p.wallpaperDim.toDouble()).put("dockCount", p.dockCount)
            .put("dockStyle", p.dockStyle).put("dockLabels", p.dockLabels).put("folderStyle", p.folderStyle)
            .put("folderColumns", p.folderColumns).put("animations", p.animations)
            .put("animSpeed", p.animSpeed.toDouble()).put("pageEffect", p.pageEffect).put("blur", p.blur)
            .put("widgetCorner", p.widgetCorner).put("widgetOpacity", p.widgetOpacity.toDouble())
            .put("showSearchPill", p.showSearchPill).put("controls", arr(p.controls))
        val items = JSONArray()
        s.items.forEach {
            items.put(
                JSONObject().put("id", it.id).put("type", it.type.name).put("page", it.page)
                    .put("x", it.x).put("y", it.y).put("w", it.w).put("h", it.h)
                    .put("apps", arr(it.apps)).put("title", it.title).put("widgetId", it.widgetId)
            )
        }
        val usage = JSONObject()
        s.usage.forEach { (k, v) -> usage.put(k, v) }
        return JSONObject().put("format", FORMAT).put("version", 1).put("prefs", prefs).put("items", items)
            .put("dock", arr(s.dock)).put("pages", s.pages).put("hidden", arr(s.hidden))
            .put("recents", arr(s.recents)).put("usage", usage)
            .put("seeded", s.seeded).put("onboarded", s.onboarded).toString()
    }

    /** Lancia un'eccezione se il testo non è una configurazione WBCW valida. */
    fun decode(text: String): LauncherState {
        val o = JSONObject(text)
        require(o.optString("format") == FORMAT) { "File non riconosciuto" }
        val j = o.getJSONObject("prefs")
        val d = Prefs()
        fun f(n: String, v: Float) = j.optDouble(n, v.toDouble()).toFloat()
        val prefs = Prefs(
            columns = j.optInt("columns", d.columns).coerceIn(3, 6),
            rows = j.optInt("rows", d.rows).coerceIn(4, 8),
            iconScale = f("iconScale", d.iconScale).coerceIn(0.7f, 1.25f),
            showLabels = j.optBoolean("showLabels", d.showLabels),
            iconShape = j.optInt("iconShape", d.iconShape),
            tintIcons = j.optBoolean("tintIcons", d.tintIcons),
            themeMode = j.optInt("themeMode", d.themeMode),
            accent = j.optLong("accent", d.accent),
            wallpaper = j.optString("wallpaper", d.wallpaper),
            wallpaperDim = f("wallpaperDim", d.wallpaperDim).coerceIn(0f, 0.7f),
            dockCount = j.optInt("dockCount", d.dockCount).coerceIn(3, 5),
            dockStyle = j.optInt("dockStyle", d.dockStyle),
            dockLabels = j.optBoolean("dockLabels", d.dockLabels),
            folderStyle = j.optInt("folderStyle", d.folderStyle),
            folderColumns = j.optInt("folderColumns", d.folderColumns).coerceIn(3, 4),
            animations = j.optBoolean("animations", d.animations),
            animSpeed = f("animSpeed", d.animSpeed).coerceIn(0.5f, 2f),
            pageEffect = j.optBoolean("pageEffect", d.pageEffect),
            blur = j.optBoolean("blur", d.blur),
            widgetCorner = j.optInt("widgetCorner", d.widgetCorner).coerceIn(0, 36),
            widgetOpacity = f("widgetOpacity", d.widgetOpacity).coerceIn(0.1f, 1f),
            showSearchPill = j.optBoolean("showSearchPill", d.showSearchPill),
            controls = if (j.has("controls")) j.strings("controls").filter { it in CONTROL_IDS }.distinct() else d.controls,
        )
        val a = o.optJSONArray("items") ?: JSONArray()
        val items = (0 until a.length()).map { n ->
            val i = a.getJSONObject(n)
            Item(
                i.getString("id"), Type.valueOf(i.getString("type")), i.optInt("page").coerceIn(0, 50),
                i.optInt("x"), i.optInt("y"), i.optInt("w", 1), i.optInt("h", 1),
                i.strings("apps"), i.optString("title"), i.optInt("widgetId"),
            )
        }.filter { it.isWidget || it.apps.isNotEmpty() }.distinctBy { it.id }
        val u = o.optJSONObject("usage") ?: JSONObject()
        val usage = u.keys().asSequence().toList().associateWith { u.optInt(it) }
        return Layout.reflow(
            LauncherState(
                prefs, items, o.strings("dock").distinct().take(prefs.dockCount), o.optInt("pages", 1).coerceIn(1, 51),
                o.strings("hidden").toSet(), o.strings("recents").distinct(), usage,
                o.optBoolean("seeded"), o.optBoolean("onboarded"),
            )
        )
    }
}
