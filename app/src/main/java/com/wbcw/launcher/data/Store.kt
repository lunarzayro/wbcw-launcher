package com.wbcw.launcher.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wbcw.launcher.model.LauncherState
import com.wbcw.launcher.model.Prefs

class Store(context: Context) {
    private val sp = context.getSharedPreferences("wbcw", Context.MODE_PRIVATE)

    var state: LauncherState by mutableStateOf(load())
        private set

    private fun load(): LauncherState =
        sp.getString("state", null)?.let { runCatching { Codec.decode(it) }.getOrNull() } ?: LauncherState()

    fun update(change: (LauncherState) -> LauncherState) {
        val next = change(state)
        if (next == state) return
        state = next
        sp.edit().putString("state", Codec.encode(next)).apply()
    }

    fun prefs(change: (Prefs) -> Prefs) = update { it.copy(prefs = change(it.prefs)) }
}
