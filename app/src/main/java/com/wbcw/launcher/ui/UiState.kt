package com.wbcw.launcher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset

data class MenuAction(val label: String, val danger: Boolean = false, val run: () -> Unit)
data class Menu(val title: String, val actions: List<MenuAction>)

enum class Panel { NONE, SEARCH, CONTROLS, SETTINGS, WIDGETS }

class UiState {
    var panel by mutableStateOf(Panel.NONE)
    var settingsPage by mutableStateOf<String?>(null)
    var folderId by mutableStateOf<String?>(null)
    var folderOrigin by mutableStateOf(Offset(0.5f, 0.5f))
    var menu by mutableStateOf<Menu?>(null)
    var resizeId by mutableStateOf<String?>(null)
    var renameId by mutableStateOf<String?>(null)
    var editing by mutableStateOf(false)
    var currentPage by mutableIntStateOf(0)
    var homeRequest by mutableIntStateOf(0)

    val overlayOpen: Boolean get() = panel != Panel.NONE || folderId != null || menu != null

    fun openSettings(page: String? = null) {
        menu = null
        folderId = null
        settingsPage = page
        panel = Panel.SETTINGS
    }

    fun goHome() {
        panel = Panel.NONE
        settingsPage = null
        folderId = null
        menu = null
        resizeId = null
        renameId = null
        editing = false
        homeRequest++
    }
}
