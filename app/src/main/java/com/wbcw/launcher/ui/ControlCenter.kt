package com.wbcw.launcher.ui

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.wbcw.launcher.MainActivity
import com.wbcw.launcher.model.*
import kotlinx.coroutines.delay

private data class Status(
    val wifi: Boolean, val bluetooth: Boolean, val airplane: Boolean, val saver: Boolean, val dnd: Boolean,
    val rotation: Boolean, val brightness: Float, val volume: Float, val battery: Int,
)

private fun readStatus(c: Context): Status {
    val resolver = c.contentResolver
    val audio = c.getSystemService(AudioManager::class.java)
    val filter = c.getSystemService(NotificationManager::class.java).currentInterruptionFilter
    return Status(
        wifi = runCatching { c.applicationContext.getSystemService(WifiManager::class.java).isWifiEnabled }.getOrDefault(false),
        bluetooth = Settings.Global.getInt(resolver, "bluetooth_on", 0) != 0,
        airplane = Settings.Global.getInt(resolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0,
        saver = c.getSystemService(PowerManager::class.java).isPowerSaveMode,
        dnd = filter != NotificationManager.INTERRUPTION_FILTER_ALL && filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN,
        rotation = Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0) != 0,
        brightness = (Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f).coerceIn(0f, 1f),
        volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1),
        battery = c.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY),
    )
}

val CONTROL_NAMES: Map<String, String> = mapOf(
    "net" to "Connessioni", "media" to "Controlli multimediali", "rotation" to "Rotazione automatica",
    "dnd" to "Non disturbare", "brightness" to "Luminosità", "volume" to "Volume", "settings" to "Impostazioni",
    "torch" to "Torcia", "timer" to "Timer", "calc" to "Calcolatrice", "camera" to "Fotocamera", "saver" to "Risparmio energetico",
)

private fun span(id: String): Pair<Int, Int> = when (id) {
    "net", "media" -> 2 to 2
    "brightness", "volume" -> 1 to 2
    "settings" -> 2 to 1
    else -> 1 to 1
}

private fun canWrite(activity: MainActivity): Boolean {
    if (Settings.System.canWrite(activity)) return true
    activity.toast("Consenti a WBCW di modificare le impostazioni di sistema")
    activity.open(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${activity.packageName}")))
    return false
}

private fun Modifier.block(): Modifier = this.clip(RoundedCornerShape(28.dp))
    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = .20f), Color.White.copy(alpha = .09f))))

@Composable
fun ControlCenter(activity: MainActivity) {
    val context = LocalContext.current
    val prefs = LocalPrefs.current
    val ui = activity.ui
    var tick by remember { mutableIntStateOf(0) }
    // Aggiornamento solo mentre il pannello è aperto: nessun lavoro in background.
    LaunchedEffect(Unit) { while (true) { delay(1000); tick++ } }
    val status = remember(tick, activity.resumeTick) { readStatus(context) }

    val camera = remember { context.getSystemService(CameraManager::class.java) }
    val torchId = remember {
        runCatching {
            camera.cameraIdList.firstOrNull { camera.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrNull()
    }
    var torch by remember { mutableStateOf(false) }
    DisposableEffect(torchId) {
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { if (cameraId == torchId) torch = enabled }
        }
        camera.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
        onDispose { camera.unregisterTorchCallback(callback) }
    }

    fun go(intent: Intent) { ui.panel = Panel.NONE; activity.open(intent) }
    fun media(code: Int) {
        val audio = context.getSystemService(AudioManager::class.java)
        val now = SystemClock.uptimeMillis()
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
    }

    // Disposizione automatica su 4 colonne, nell'ordine scelto dall'utente.
    val tiles = remember(prefs.controls) {
        val placed = mutableListOf<Item>()
        prefs.controls.forEach { id ->
            val (w, h) = span(id)
            val (_, x, y) = Layout.findSlot(placed, w, h, 4, 100)
            placed.add(Item(id, Type.APP, 0, x, y, w, h))
        }
        placed.toList()
    }

    Column(
        Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { ui.panel = Panel.NONE } }
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(onDragStart = { total = 0f }, onDragEnd = { if (total < -60.dp.toPx()) ui.panel = Panel.NONE }) { _, dy -> total += dy }
            }
            .background(Color(0xB3090412)).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), Arrangement.SpaceBetween) {
            Text("Modifica", Modifier.pressable { ui.openSettings("Control Center") }, color = Color.White)
            Text("WBCW  ·  ${status.battery}%", color = Color.White)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cell = minOf(maxWidth / 4, 96.dp)
            val gap = 6.dp
            val rows = tiles.maxOfOrNull { it.y + it.h } ?: 0
            Box(Modifier.align(Alignment.TopCenter).size(cell * 4, cell * rows)) {
                tiles.forEach { t ->
                    Box(Modifier.offset(cell * t.x, cell * t.y).size(cell * t.w, cell * t.h).padding(gap), Alignment.Center) {
                        val small = cell - gap * 2
                        when (t.id) {
                            "net" -> Column(Modifier.fillMaxSize().block().padding(8.dp), Arrangement.SpaceEvenly) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                                    Round(G.PLANE, status.airplane, cell * .72f, "Aereo") { go(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)) }
                                    Round(G.WIFI, status.wifi, cell * .72f, "Wi-Fi") { go(Intent(Settings.Panel.ACTION_WIFI)) }
                                }
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                                    Round(G.BLUETOOTH, status.bluetooth, cell * .72f, "Bluetooth") { go(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                                    Round(G.DATA, false, cell * .72f, "Rete") { go(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) }
                                }
                            }
                            "media" -> Column(Modifier.fillMaxSize().block().padding(10.dp), Arrangement.SpaceEvenly, Alignment.CenterHorizontally) {
                                Text("Multimedia", color = Color.White.copy(alpha = .7f), fontSize = 13.sp)
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                                    Glyph(G.PREV, Color.White, 28.dp, Modifier.pressable { media(KeyEvent.KEYCODE_MEDIA_PREVIOUS) })
                                    Glyph(G.PLAY, Color.White, 30.dp, Modifier.pressable { media(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) })
                                    Glyph(G.NEXT, Color.White, 28.dp, Modifier.pressable { media(KeyEvent.KEYCODE_MEDIA_NEXT) })
                                }
                            }
                            "brightness" -> VSlider(status.brightness, G.SUN) { v ->
                                if (canWrite(activity)) {
                                    val r = context.contentResolver
                                    Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                                    Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS, (v * 255).toInt().coerceIn(1, 255))
                                    tick++
                                }
                            }
                            "volume" -> VSlider(status.volume, G.VOLUME) { v ->
                                val audio = context.getSystemService(AudioManager::class.java)
                                runCatching {
                                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, (v * audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) + .5f).toInt(), 0)
                                }
                                tick++
                            }
                            "rotation" -> Round(G.ROTATE, status.rotation, small, "Rotazione") {
                                if (canWrite(activity)) {
                                    Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (status.rotation) 0 else 1)
                                    tick++
                                }
                            }
                            "dnd" -> Round(G.MOON, status.dnd, small, "Non disturbare") {
                                val manager = context.getSystemService(NotificationManager::class.java)
                                if (manager.isNotificationPolicyAccessGranted) {
                                    manager.setInterruptionFilter(if (status.dnd) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                                    tick++
                                } else {
                                    activity.toast("Concedi a WBCW l'accesso a Non disturbare")
                                    go(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                                }
                            }
                            "torch" -> Round(G.TORCH, torch, small, "Torcia") {
                                if (torchId == null) activity.toast("Torcia non disponibile")
                                else runCatching { camera.setTorchMode(torchId, !torch) }.onFailure { activity.toast("Torcia occupata da un'altra app") }
                            }
                            "settings" -> Row(
                                Modifier.fillMaxSize().pressable { go(Intent(Settings.ACTION_SETTINGS)) }.block(), Arrangement.Center, Alignment.CenterVertically,
                            ) {
                                Glyph(G.GEAR, Color.White, 26.dp)
                                Text("Impostazioni", Modifier.padding(start = 8.dp), color = Color.White, fontSize = 13.sp, maxLines = 1)
                            }
                            "timer" -> Round(G.TIMER, false, small, "Timer") { go(Intent(AlarmClock.ACTION_SHOW_TIMERS)) }
                            "calc" -> Round(G.CALC, false, small, "Calcolatrice") { go(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)) }
                            "camera" -> Round(G.CAMERA, false, small, "Fotocamera") { go(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
                            "saver" -> Round(G.BATTERY, status.saver, small, "Risparmio energetico") { go(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) }
                        }
                    }
                }
            }
        }
        Text(
            "Wi-Fi, Bluetooth, aereo e risparmio energetico aprono il pannello Android: il sistema non consente alle app di cambiarli direttamente.",
            Modifier.fillMaxWidth().padding(top = 20.dp), color = Color.White.copy(alpha = .55f), fontSize = 11.sp, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Round(glyph: G, on: Boolean, size: Dp, name: String, onClick: () -> Unit) {
    val prefs = LocalPrefs.current
    Box(
        Modifier.semantics { contentDescription = name }.pressable { onClick() }.size(size).clip(CircleShape)
            .background(if (on) prefs.accentColor else Color.White.copy(alpha = .14f)),
        Alignment.Center,
    ) { Glyph(glyph, Color.White, size * .44f) }
}

@Composable
private fun VSlider(value: Float, glyph: G, onChange: (Float) -> Unit) {
    val prefs = LocalPrefs.current
    var local by remember { mutableFloatStateOf(value) }
    var dragging by remember { mutableStateOf(false) }
    if (!dragging) local = value
    val change by rememberUpdatedState(onChange)
    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp)).background(Color.White.copy(alpha = .12f))
            .pointerInput(Unit) {
                detectTapGestures { local = (1f - it.y / size.height).coerceIn(0f, 1f); change(local) }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(onDragStart = { dragging = true }, onDragEnd = { dragging = false }, onDragCancel = { dragging = false }) { c, dy ->
                    c.consume()
                    local = (local - dy / size.height).coerceIn(0f, 1f)
                    change(local)
                }
            },
        Alignment.BottomCenter,
    ) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(local).background(prefs.accentColor))
        Glyph(glyph, Color.White, 28.dp, Modifier.padding(bottom = 16.dp))
    }
}
