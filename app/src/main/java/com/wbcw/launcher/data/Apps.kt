package com.wbcw.launcher.data

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.wbcw.launcher.model.Categories
import com.wbcw.launcher.model.Item
import com.wbcw.launcher.model.Layout
import com.wbcw.launcher.model.Type
import java.text.Collator
import java.util.concurrent.Executors

data class AppEntry(
    val key: String,
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    val category: String,
    val icon: ImageBitmap,
)

class Apps(private val context: Context, private val store: Store) {
    private val launcher: LauncherApps = context.getSystemService(LauncherApps::class.java)
    private val users: UserManager = context.getSystemService(UserManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val cache = HashMap<String, Pair<Long, ImageBitmap>>() // usata solo dal thread worker

    var all: List<AppEntry> by mutableStateOf(emptyList())
        private set
    var byKey: Map<String, AppEntry> by mutableStateOf(emptyMap())
        private set

    fun visible(): List<AppEntry> = all.filter { it.key !in store.state.hidden }
    fun get(key: String): AppEntry? = if (key in store.state.hidden) null else byKey[key]

    init {
        launcher.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageAdded(packageName: String, user: UserHandle) = reload()
            override fun onPackageChanged(packageName: String, user: UserHandle) = reload()
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                val serial = users.getSerialNumberForUser(user)
                store.update { s ->
                    val keys = (s.dock + s.items.flatMap { it.apps } + s.recents + s.hidden)
                        .filter { it.startsWith("$packageName/") && it.endsWith("#$serial") }.toSet()
                    val cleaned = keys.fold(s) { acc, k -> Layout.removeApp(acc, k) }
                    cleaned.copy(recents = s.recents.filter { it !in keys }, hidden = s.hidden.filter { it !in keys }.toSet())
                }
                reload()
            }
            override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
            override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
        }, main)
        reload()
    }

    fun reload() {
        worker.execute {
            val collator = Collator.getInstance()
            val list = users.userProfiles.flatMap { user ->
                runCatching { launcher.getActivityList(null, user) }.getOrDefault(emptyList<LauncherActivityInfo>())
                    .filter { it.componentName.packageName != context.packageName }
                    .mapNotNull { runCatching { entry(it, user) }.getOrNull() }
            }.sortedWith { a, b -> collator.compare(a.label, b.label) }
            main.post {
                all = list
                byKey = list.associateBy { it.key }
                if (!store.state.seeded && list.isNotEmpty()) seed()
            }
        }
    }

    private fun entry(info: LauncherActivityInfo, user: UserHandle): AppEntry {
        val cn = info.componentName
        val key = "${cn.packageName}/${cn.className}#${users.getSerialNumberForUser(user)}"
        val stamp = runCatching { context.packageManager.getPackageInfo(cn.packageName, 0).lastUpdateTime }.getOrDefault(0L)
        val cached = cache[key]
        val icon = if (cached != null && cached.first == stamp) cached.second
        else render(info).also { cache[key] = stamp to it }
        val category = info.applicationInfo?.category ?: ApplicationInfo.CATEGORY_UNDEFINED
        return AppEntry(key, info.label.toString(), cn, user, Categories.of(cn.packageName, category), icon)
    }

    /** Icona quadrata a pieno formato: la forma viene applicata in fase di disegno. */
    private fun render(info: LauncherActivityInfo): ImageBitmap {
        val size = (56 * context.resources.displayMetrics.density).toInt().coerceIn(96, 192)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val d: Drawable = info.getIcon(0)
        if (d is AdaptiveIconDrawable) {
            val extra = size / 4
            val bounds = Rect(-extra, -extra, size + extra, size + extra)
            listOfNotNull(d.background, d.foreground).forEach { it.bounds = bounds; it.draw(canvas) }
        } else {
            canvas.drawColor(Color.WHITE)
            val pad = size / 9
            d.setBounds(pad, pad, size - pad, size - pad)
            d.draw(canvas)
        }
        if (info.user == Process.myUserHandle()) return bmp.asImageBitmap()
        val badged = context.packageManager.getUserBadgedIcon(BitmapDrawable(context.resources, bmp), info.user)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        badged.setBounds(0, 0, size, size)
        badged.draw(Canvas(out))
        return out.asImageBitmap()
    }

    /** Prima disposizione: due widget, il Dock con le app di base e una selezione sulla Home. */
    private fun seed() {
        val pm = context.packageManager
        fun find(intent: Intent): AppEntry? {
            val pkg = pm.resolveActivity(intent, 0)?.activityInfo?.packageName ?: return null
            return all.firstOrNull { it.component.packageName == pkg }
        }
        val dock = listOfNotNull(
            find(Intent(Intent.ACTION_DIAL)),
            find(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))),
            find(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))),
            find(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
        ).map { it.key }.distinct()
        store.update { s ->
            var n = s.copy(seeded = true, dock = dock.take(s.prefs.dockCount), items = emptyList(), pages = 1)
            val half = s.prefs.columns / 2
            n = Layout.add(n, Item(Layout.newId(), Type.CLOCK, 0, 0, 0, half, 2))
            n = Layout.add(n, Item(Layout.newId(), Type.CALENDAR, 0, 0, 0, s.prefs.columns - half, 2))
            val free = s.prefs.columns * (s.prefs.rows - 2)
            all.filter { it.key !in n.dock }.take(free).forEach { n = Layout.addApp(n, it.key) }
            n
        }
    }

    fun launch(key: String, bounds: Rect? = null, options: Bundle? = null) {
        val app = byKey[key] ?: return
        try {
            launcher.startMainActivity(app.component, app.user, bounds, options)
            store.update {
                it.copy(
                    recents = (listOf(key) + it.recents.filter { r -> r != key }).take(12),
                    usage = it.usage + (key to (it.usage[key] ?: 0) + 1),
                )
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Impossibile aprire ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    fun info(key: String) {
        val app = byKey[key] ?: return
        runCatching { launcher.startAppDetailsActivity(app.component, app.user, null, null) }
    }

    fun uninstall(key: String) {
        val app = byKey[key] ?: return
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.component.packageName, null))
            .putExtra(Intent.EXTRA_USER, app.user).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
