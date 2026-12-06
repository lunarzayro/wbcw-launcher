package com.wbcw.launcher

import android.app.Activity
import android.app.ActivityOptions
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.wbcw.launcher.data.Apps
import com.wbcw.launcher.data.Codec
import com.wbcw.launcher.data.Store
import com.wbcw.launcher.model.Item
import com.wbcw.launcher.model.Layout
import com.wbcw.launcher.model.Type
import com.wbcw.launcher.ui.BUNDLED_WALLPAPERS
import com.wbcw.launcher.ui.Root
import com.wbcw.launcher.ui.UiState
import java.io.File
import kotlin.math.ceil

class MainActivity : ComponentActivity() {
    val store: Store get() = (application as WbcwApp).store
    val apps: Apps get() = (application as WbcwApp).apps
    val ui = UiState()
    lateinit var widgetHost: AppWidgetHost
        private set
    val widgetManager: AppWidgetManager by lazy { AppWidgetManager.getInstance(this) }
    private var pendingWidget = 0

    /** Cambia a ogni onResume: serve a rileggere gli stati di sistema. */
    var resumeTick: Int by mutableIntStateOf(0)
        private set

    private val pickImage = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) saveWallpaper(uri)
    }
    private val exportFile = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) runCatching {
            contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Codec.encode(store.state).toByteArray()) }
        }.onSuccess { toast("Backup salvato") }.onFailure { toast("Backup non riuscito") }
    }
    private val importFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) restore(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        widgetHost = AppWidgetHost(applicationContext, 0x5742)
        pendingWidget = savedInstanceState?.getInt("pendingWidget") ?: 0
        setContent { Root(this) }
    }

    override fun onStart() {
        super.onStart()
        runCatching { widgetHost.startListening() }
    }

    override fun onStop() {
        runCatching { widgetHost.stopListening() }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("pendingWidget", pendingWidget)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) ui.goHome()
    }

    fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    fun open(intent: Intent, fallback: Intent? = Intent(Settings.ACTION_SETTINGS)) {
        try {
            startActivity(intent)
        } catch (e: Exception) {
            if (fallback != null) open(fallback, null) else toast("Funzione non disponibile su questo dispositivo")
        }
    }

    fun launchApp(key: String, rect: android.graphics.Rect? = null) {
        val options = if (store.state.prefs.animations && rect != null)
            ActivityOptions.makeScaleUpAnimation(window.decorView, rect.left, rect.top, rect.width(), rect.height()).toBundle()
        else null
        apps.launch(key, rect, options)
    }

    // ---- Launcher predefinito ----

    fun isDefaultLauncher(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(home, 0)?.activityInfo?.packageName == packageName
    }

    @Suppress("DEPRECATION")
    fun requestDefaultLauncher() {
        val roles = getSystemService(RoleManager::class.java)
        if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)) {
            startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME), REQ_ROLE)
        } else openHomeSettings()
    }

    fun openHomeSettings() = open(Intent(Settings.ACTION_HOME_SETTINGS))

    // ---- Widget Android ----

    @Suppress("DEPRECATION")
    fun addAppWidget(info: AppWidgetProviderInfo) {
        val id = widgetHost.allocateAppWidgetId()
        pendingWidget = id
        if (widgetManager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)) configureWidget(id)
        else startActivityForResult(
            Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile),
            REQ_BIND,
        )
    }

    private fun configureWidget(id: Int) {
        val info = widgetManager.getAppWidgetInfo(id)
        if (info == null) {
            dropPending()
            return
        }
        val optional = Build.VERSION.SDK_INT >= 31 &&
            info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        if (info.configure == null || optional) {
            placeWidget(id)
            return
        }
        try {
            widgetHost.startAppWidgetConfigureActivityForResult(this, id, 0, REQ_CONFIGURE, null)
        } catch (e: Exception) {
            toast("Configurazione del widget non disponibile")
            dropPending()
        }
    }

    private fun placeWidget(id: Int) {
        val info = widgetManager.getAppWidgetInfo(id)
        if (info == null) {
            dropPending()
            return
        }
        val density = resources.displayMetrics.density
        val prefs = store.state.prefs
        val w = ceil(info.minWidth / density / 90f).toInt().coerceIn(1, prefs.columns)
        val h = ceil(info.minHeight / density / 100f).toInt().coerceIn(1, prefs.rows)
        store.update { Layout.add(it, Item(Layout.newId(), Type.APPWIDGET, 0, 0, 0, w, h, widgetId = id), ui.currentPage) }
        pendingWidget = 0
        toast("Widget aggiunto")
    }

    private fun dropPending() {
        if (pendingWidget != 0) widgetHost.deleteAppWidgetId(pendingWidget)
        pendingWidget = 0
    }

    fun removeItem(item: Item) {
        if (item.type == Type.APPWIDGET) widgetHost.deleteAppWidgetId(item.widgetId)
        store.update { s -> Layout.compact(s.copy(items = s.items.filter { it.id != item.id })) }
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val ok = resultCode == Activity.RESULT_OK
        when (requestCode) {
            REQ_BIND -> if (ok) configureWidget(pendingWidget) else dropPending()
            REQ_CONFIGURE -> if (ok) placeWidget(pendingWidget) else dropPending()
            REQ_ROLE -> {
                resumeTick++
                if (!ok) openHomeSettings()
            }
        }
    }

    // ---- Sfondo ----

    fun chooseWallpaper() = pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    private fun wallpaperFile(name: String) = File(filesDir, name)

    private fun saveWallpaper(uri: Uri) {
        Thread {
            val result = runCatching {
                val name = "custom_${System.currentTimeMillis()}"
                // ImageDecoder rispetta l'orientamento della foto
                val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
                    var sample = 1
                    while (maxOf(info.size.width, info.size.height) / sample > 3200) sample *= 2
                    decoder.setTargetSampleSize(sample)
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                wallpaperFile(name).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                name
            }
            runOnUiThread {
                result.onSuccess { name ->
                    filesDir.listFiles()?.filter { it.name.startsWith("custom_") && it.name != name }?.forEach { it.delete() }
                    store.prefs { it.copy(wallpaper = name) }
                }.onFailure { toast("Immagine non leggibile") }
            }
        }.start()
    }

    fun openSystemWallpaperPicker() =
        open(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Sfondo di sistema"))

    /** Applica lo sfondo scelto anche al blocco schermo (l'interfaccia del blocco resta quella di Android). */
    fun applyLockWallpaper() {
        val name = store.state.prefs.wallpaper
        if (name == "system") {
            toast("Stai usando lo sfondo di sistema")
            return
        }
        Thread {
            val ok = runCatching {
                val res = BUNDLED_WALLPAPERS.firstOrNull { it.first == name }?.third
                val bmp = if (res != null) BitmapFactory.decodeResource(resources, res) else BitmapFactory.decodeFile(wallpaperFile(name).path)
                WallpaperManager.getInstance(this).setBitmap(bmp!!, null, true, WallpaperManager.FLAG_LOCK)
            }.isSuccess
            runOnUiThread { toast(if (ok) "Sfondo del blocco schermo aggiornato" else "Il telefono non permette di cambiarlo") }
        }.start()
    }

    // ---- Backup ----

    fun backup() = exportFile.launch("wbcw-backup.json")
    fun chooseRestore() = importFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))

    private fun restore(uri: Uri) {
        runCatching {
            val text = contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
            Codec.decode(text)
        }.onSuccess { restored ->
            // I widget Android sono validi solo se il sistema li conosce ancora.
            val current = store.state.items.filter { it.type == Type.APPWIDGET }.map { it.widgetId }.toSet()
            val valid = restored.items.filter { it.type != Type.APPWIDGET || it.widgetId in current }
            val keep = valid.map { it.widgetId }.toSet()
            current.filter { it !in keep }.forEach { widgetHost.deleteAppWidgetId(it) }
            var prefs = restored.prefs
            if (prefs.wallpaper.startsWith("custom_") && !wallpaperFile(prefs.wallpaper).exists()) prefs = prefs.copy(wallpaper = "aurora")
            store.update { Layout.compact(restored.copy(prefs = prefs, items = valid, onboarded = true, seeded = true)) }
            toast("Configurazione ripristinata")
        }.onFailure { toast("File di backup non valido") }
    }

    fun resetLayout() {
        widgetHost.deleteHost()
        runCatching { widgetHost.startListening() }
        store.update { it.copy(items = emptyList(), dock = emptyList(), pages = 1, seeded = false, hidden = emptySet()) }
        apps.reload()
    }

    private companion object {
        const val REQ_BIND = 10
        const val REQ_CONFIGURE = 11
        const val REQ_ROLE = 12
    }
}
