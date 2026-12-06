package com.wbcw.launcher.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import com.wbcw.launcher.MainActivity

@Composable
fun Root(activity: MainActivity) {
    val state = activity.store.state
    val prefs = state.prefs
    val ui = activity.ui
    if (!state.onboarded) {
        WbcwTheme(prefs.copy(themeMode = 2)) { Onboarding(activity) }
        return
    }
    WbcwTheme(prefs) {
        // Il launcher non si chiude mai con "indietro".
        BackHandler {
            when {
                ui.menu != null -> ui.menu = null
                ui.resizeId != null -> ui.resizeId = null
                ui.renameId != null -> ui.renameId = null
                ui.panel == Panel.SETTINGS && ui.settingsPage != null -> ui.settingsPage = null
                ui.panel != Panel.NONE -> ui.panel = Panel.NONE
                ui.folderId != null -> ui.folderId = null
                ui.editing -> ui.editing = false
                else -> ui.homeRequest++
            }
        }
        val blurred = prefs.blur && Build.VERSION.SDK_INT >= 31 && ui.overlayOpen && ui.panel != Panel.SETTINGS
        val radius by animateDpAsState(if (blurred) 22.dp else 0.dp, prefs.spec(220), label = "blur")
        Box(Modifier.fillMaxSize()) {
            Box(if (radius > 0.dp) Modifier.fillMaxSize().blur(radius) else Modifier.fillMaxSize()) {
                Wallpaper(Modifier.fillMaxSize())
                Home(activity)
            }
            FolderOverlay(activity)
            PanelHost(activity, Panel.SEARCH) { SearchPanel(activity) }
            PanelHost(activity, Panel.CONTROLS) { ControlCenter(activity) }
            PanelHost(activity, Panel.WIDGETS) { WidgetPicker(activity) }
            PanelHost(activity, Panel.SETTINGS) { SettingsPanel(activity) }
            Dialogs(activity)
        }
    }
}

@Composable
private fun PanelHost(activity: MainActivity, panel: Panel, content: @Composable () -> Unit) {
    val prefs = LocalPrefs.current
    val visible = activity.ui.panel == panel
    val fromTop = panel == Panel.CONTROLS
    AnimatedVisibility(
        visible = visible,
        enter = if (!prefs.animations) EnterTransition.None else
            fadeIn(prefs.spec()) + slideInVertically(prefs.spec()) { if (fromTop) -it / 8 else it / 8 },
        exit = if (!prefs.animations) ExitTransition.None else
            fadeOut(prefs.spec(180)) + slideOutVertically(prefs.spec(180)) { if (fromTop) -it / 8 else it / 8 },
    ) { content() }
}
