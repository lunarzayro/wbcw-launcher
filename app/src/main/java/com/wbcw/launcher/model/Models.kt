package com.wbcw.launcher.model

enum class Type { APP, FOLDER, CLOCK, CALENDAR, BATTERY, APPWIDGET }

/** Un elemento della Home. x/y/w/h sono espressi in celle della griglia. */
data class Item(
    val id: String,
    val type: Type,
    val page: Int,
    val x: Int,
    val y: Int,
    val w: Int = 1,
    val h: Int = 1,
    val apps: List<String> = emptyList(),
    val title: String = "",
    val widgetId: Int = 0,
) {
    val isIcon get() = type == Type.APP || type == Type.FOLDER
    val isWidget get() = !isIcon
}

val CONTROL_IDS = listOf(
    "net", "media", "rotation", "dnd", "brightness", "volume",
    "settings", "torch", "timer", "calc", "camera", "saver",
)

data class Prefs(
    val columns: Int = 4,
    val rows: Int = 6,
    val iconScale: Float = 1f,
    val showLabels: Boolean = true,
    val iconShape: Int = 0,
    val tintIcons: Boolean = false,
    val themeMode: Int = 2,
    val accent: Long = 0xFF8B5CF6,
    val wallpaper: String = "aurora",
    val wallpaperDim: Float = 0f,
    val dockCount: Int = 4,
    val dockStyle: Int = 0,
    val dockLabels: Boolean = false,
    val folderStyle: Int = 0,
    val folderColumns: Int = 3,
    val animations: Boolean = true,
    val animSpeed: Float = 1f,
    val pageEffect: Boolean = true,
    val blur: Boolean = true,
    val widgetCorner: Int = 24,
    val widgetOpacity: Float = 0.4f,
    val showSearchPill: Boolean = true,
    val controls: List<String> = CONTROL_IDS,
)

data class LauncherState(
    val prefs: Prefs = Prefs(),
    val items: List<Item> = emptyList(),
    val dock: List<String> = emptyList(),
    val pages: Int = 1,
    val hidden: Set<String> = emptySet(),
    val recents: List<String> = emptyList(),
    val usage: Map<String, Int> = emptyMap(),
    val seeded: Boolean = false,
    val onboarded: Boolean = false,
)
