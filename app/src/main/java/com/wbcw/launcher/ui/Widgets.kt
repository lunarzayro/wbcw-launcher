package com.wbcw.launcher.ui

import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.provider.AlarmClock
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.wbcw.launcher.MainActivity
import com.wbcw.launcher.model.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Ascolta un broadcast di sistema solo mentre il componente è visibile. */
@Composable
private fun <T> rememberBroadcast(action: String, read: (Context, Intent?) -> T): T {
    val context = LocalContext.current
    var value by remember { mutableStateOf(read(context, null)) }
    DisposableEffect(action) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { value = read(c, i) }
        }
        val sticky = ContextCompat.registerReceiver(context, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
        value = read(context, sticky)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return value
}

@Composable
fun WidgetView(activity: MainActivity, item: Item, width: Dp, height: Dp) {
    val prefs = LocalPrefs.current
    val shape = RoundedCornerShape(prefs.widgetCorner.dp)
    val inner = Modifier.fillMaxSize().padding(6.dp)
    if (item.type == Type.APPWIDGET) {
        val info = remember(item.widgetId) { activity.widgetManager.getAppWidgetInfo(item.widgetId) }
        if (info == null) {
            Box(inner.clip(shape).background(Color(0xAA120A22)), Alignment.Center) { Text("Widget non disponibile", color = Color.White, fontSize = 12.sp) }
            return
        }
        key(item.widgetId) {
            AndroidView(
                factory = { activity.widgetHost.createView(activity, item.widgetId, info) },
                update = {
                    val w = (width.value - 12).toInt().coerceAtLeast(1)
                    val h = (height.value - 12).toInt().coerceAtLeast(1)
                    if (it.tag != (w to h)) {
                        it.tag = w to h
                        it.updateAppWidgetSize(Bundle(), w, h, w, h)
                    }
                },
                modifier = inner.clip(shape),
            )
        }
        return
    }
    val gradient = androidx.compose.ui.graphics.Brush.linearGradient(
        listOf(prefs.accentColor.copy(alpha = prefs.widgetOpacity * .9f), prefs.accentColor.copy(alpha = prefs.widgetOpacity * .15f)),
    )
    val base = inner
        .pressable(enabled = !activity.ui.editing) {
            when (item.type) {
                Type.CLOCK -> activity.open(Intent(AlarmClock.ACTION_SHOW_ALARMS))
                Type.CALENDAR -> activity.open(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))
                else -> activity.open(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
            }
        }
        .clip(shape).background(Color.Black.copy(alpha = prefs.widgetOpacity)).background(gradient)
        .padding(14.dp)
    Column(base, Arrangement.Center) {
        val small = height < 110.dp
        if (item.type == Type.BATTERY) {
            val battery = rememberBroadcast(Intent.ACTION_BATTERY_CHANGED) { _, i ->
                val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = (i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
                val charging = (i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
                (if (level < 0) 0 else level * 100 / scale) to charging
            }
            if (!small) Glyph(G.BATTERY, Color.White, 28.dp)
            Text("${battery.first}%", color = Color.White, fontSize = if (small) 22.sp else 34.sp, fontWeight = FontWeight.Light)
            Text(if (battery.second) "In carica" else "Batteria", color = Color.White.copy(alpha = .75f), fontSize = 12.sp, maxLines = 1)
        } else {
            val context = LocalContext.current
            val now = rememberNow()
            if (item.type == Type.CLOCK) {
                Text(DateFormat.getTimeFormat(context).format(now), color = Color.White, fontSize = if (small || width < 140.dp) 24.sp else 38.sp, fontWeight = FontWeight.Light, maxLines = 1)
                Text("WBCW", color = Color.White.copy(alpha = .7f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            } else {
                Text(format("EEEE", now).uppercase(Locale.getDefault()), color = Color(0xFFE0CCFF), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(format("d", now), color = Color.White, fontSize = if (small) 24.sp else 42.sp, fontWeight = FontWeight.Light)
                if (!small) Text(format("MMMM yyyy", now), color = Color.White.copy(alpha = .75f), fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}

private fun format(pattern: String, date: Date): String = SimpleDateFormat(pattern, Locale.getDefault()).format(date)

@Composable
fun rememberNow(): Date {
    val minute = rememberBroadcast(Intent.ACTION_TIME_TICK) { _, _ -> System.currentTimeMillis() }
    return Date(maxOf(minute, System.currentTimeMillis()))
}

@Composable
fun WidgetPicker(activity: MainActivity) {
    val ui = activity.ui
    val context = LocalContext.current
    val providers = remember {
        val pm = context.packageManager
        activity.apps.all.map { it.user }.distinct()
            .flatMap { activity.widgetManager.getInstalledProvidersForProfile(it) }
            .map { info: AppWidgetProviderInfo ->
                val owner = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString() }
                    .getOrDefault(info.provider.packageName)
                Triple(owner, info.loadLabel(pm), info)
            }.sortedBy { it.first.lowercase() }
    }
    fun addBuiltIn(type: Type) {
        activity.store.update { Layout.add(it, Item(Layout.newId(), type, 0, 0, 0, 2, 2), ui.currentPage) }
        ui.panel = Panel.NONE
    }
    Screen("Widget", { ui.panel = Panel.NONE }) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 40.dp)) {
            item { SectionTitle("WBCW") }
            item { Entry("Orologio WBCW", "Ora, tocca per le sveglie") { addBuiltIn(Type.CLOCK) } }
            item { Entry("Calendario WBCW", "Data, tocca per il calendario") { addBuiltIn(Type.CALENDAR) } }
            item { Entry("Batteria WBCW", "Livello e stato di carica") { addBuiltIn(Type.BATTERY) } }
            item { SectionTitle("Widget delle app installate") }
            items(providers) { (owner, name, info) ->
                Entry(name, owner) { ui.panel = Panel.NONE; activity.addAppWidget(info) }
            }
        }
    }
}
