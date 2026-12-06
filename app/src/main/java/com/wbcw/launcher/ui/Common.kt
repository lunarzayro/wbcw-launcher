package com.wbcw.launcher.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wbcw.launcher.R
import com.wbcw.launcher.data.AppEntry
import com.wbcw.launcher.model.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

val LocalPrefs = staticCompositionLocalOf { Prefs() }
val LocalDark = staticCompositionLocalOf { true }

val Prefs.accentColor: Color get() = Color(accent.toInt())

fun <T> Prefs.spec(ms: Int = 260): FiniteAnimationSpec<T> =
    if (animations) tween((ms / animSpeed).toInt()) else snap()

@Composable
fun WbcwTheme(prefs: Prefs, content: @Composable () -> Unit) {
    val dark = when (prefs.themeMode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val accent = prefs.accentColor
    val scheme = if (dark) darkColorScheme(
        primary = accent, onPrimary = Color.White, secondaryContainer = accent.copy(alpha = .35f),
        background = Color(0xFF07040D), onBackground = Color(0xFFF4F0FF),
        surface = Color(0xFF151020), onSurface = Color(0xFFF4F0FF),
        surfaceVariant = Color(0xFF241B35), onSurfaceVariant = Color(0xFFB9AFCB),
    ) else lightColorScheme(
        primary = accent, onPrimary = Color.White, secondaryContainer = accent.copy(alpha = .2f),
        background = Color(0xFFF4F0FC), onBackground = Color(0xFF160F24),
        surface = Color.White, onSurface = Color(0xFF160F24),
        surfaceVariant = Color(0xFFE9E1F8), onSurfaceVariant = Color(0xFF5E5373),
    )
    CompositionLocalProvider(LocalPrefs provides prefs, LocalDark provides dark) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Effetto vetro leggero: velo traslucido e bordo sottile. */
@Composable
fun Modifier.glass(radius: Dp = 24.dp, strength: Float = .22f): Modifier {
    val shape = RoundedCornerShape(radius)
    val base = if (LocalDark.current) Color(0xFF1B1030) else Color.White
    return this.clip(shape)
        .background(base.copy(alpha = (strength + .2f).coerceAtMost(1f)))
        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .10f), Color.White.copy(alpha = .02f))))
        .border(0.7.dp, Color.White.copy(alpha = .16f), shape)
}

/** Pressione con rimpicciolimento; onTap riceve il rettangolo sullo schermo. */
@Composable
fun Modifier.pressable(enabled: Boolean = true, onLong: (() -> Unit)? = null, onTap: (Rect) -> Unit): Modifier {
    val prefs = LocalPrefs.current
    var pressed by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val tap by rememberUpdatedState(onTap)
    val long by rememberUpdatedState(onLong)
    val scale by animateFloatAsState(if (pressed && prefs.animations) .9f else 1f, prefs.spec(110), label = "press")
    val hasLong = onLong != null
    val longHandler: ((Offset) -> Unit)? = if (hasLong) ({ _: Offset -> long?.invoke() }) else null
    return this.onGloballyPositioned { bounds = it.boundsInRoot() }
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .pointerInput(enabled, hasLong) {
            if (enabled) detectTapGestures(
                onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                onLongPress = longHandler,
                onTap = { tap(bounds) },
            )
        }
}

fun Rect.toAndroid() = android.graphics.Rect(left.toInt(), top.toInt(), right.toInt(), bottom.toInt())

fun iconShape(style: Int): Shape = when (style) {
    1 -> CircleShape
    2 -> RoundedCornerShape(14)
    else -> RoundedCornerShape(27)
}

@Composable
fun AppIcon(app: AppEntry, size: Dp, modifier: Modifier = Modifier) {
    val prefs = LocalPrefs.current
    val filter = remember(prefs.tintIcons, prefs.accent) {
        if (!prefs.tintIcons) null else {
            val c = prefs.accentColor
            fun row(t: Float) = floatArrayOf(.2126f * t, .7152f * t, .0722f * t, 0f, 20f * t)
            ColorFilter.colorMatrix(
                ColorMatrix(row(.35f + c.red) + row(.35f + c.green) + row(.35f + c.blue) + floatArrayOf(0f, 0f, 0f, 1f, 0f))
            )
        }
    }
    Image(app.icon, app.label, modifier.size(size).clip(iconShape(prefs.iconShape)), colorFilter = filter)
}

@Composable
fun Label(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text, modifier, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        style = TextStyle(
            fontSize = 11.5.sp,
            shadow = if (color == Color.White) Shadow(Color.Black.copy(alpha = .55f), blurRadius = 5f) else null,
        ),
    )
}

/** Colore delle etichette sopra lo sfondo. */
@Composable
fun onWallpaper(): Color = if (LocalPrefs.current.wallpaper == "lilac") Color(0xFF1B1030) else Color.White

val BUNDLED_WALLPAPERS: List<Triple<String, String, Int>> = listOf(
    Triple("aurora", "Aurora", R.drawable.wall_aurora),
    Triple("nebula", "Nebulosa", R.drawable.wall_nebula),
    Triple("lilac", "Lilla", R.drawable.wall_lilac),
    Triple("onyx", "Onice", R.drawable.wall_onyx),
)

@Composable
fun Wallpaper(modifier: Modifier = Modifier) {
    val prefs = LocalPrefs.current
    val context = LocalContext.current
    val narrow = LocalConfiguration.current.screenWidthDp * context.resources.displayMetrics.density < 800
    val image by produceState<ImageBitmap?>(null, prefs.wallpaper) {
        value = if (prefs.wallpaper == "system") null else withContext(Dispatchers.IO) {
            val options = BitmapFactory.Options().apply { inSampleSize = if (narrow) 2 else 1 }
            val res = BUNDLED_WALLPAPERS.firstOrNull { it.first == prefs.wallpaper }?.third
            val bmp = if (res != null) BitmapFactory.decodeResource(context.resources, res, options)
            else BitmapFactory.decodeFile(File(context.filesDir, prefs.wallpaper).path)
                ?: BitmapFactory.decodeResource(context.resources, R.drawable.wall_aurora, options)
            bmp?.asImageBitmap()
        }
    }
    Box(modifier) {
        image?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        if (prefs.wallpaperDim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = prefs.wallpaperDim)))
    }
}

enum class G { WIFI, BLUETOOTH, PLANE, DATA, SUN, VOLUME, MOON, TORCH, BATTERY, GEAR, ROTATE, TIMER, CALC, CAMERA, PREV, PLAY, NEXT, SEARCH, CLOSE, MINUS, CHEVRON, CONTROLS }

/** Icone vettoriali WBCW disegnate in codice (nessuna libreria aggiuntiva). */
@Composable
fun Glyph(g: G, color: Color, size: Dp = 24.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 24f
        fun o(x: Float, y: Float) = Offset(x * u, y * u)
        fun s(w: Float, h: Float) = Size(w * u, h * u)
        val pen = Stroke(2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, o(x1, y1), o(x2, y2), 2f * u, StrokeCap.Round)
        fun path(vararg p: Float, fill: Boolean = false) {
            val shape = Path()
            shape.moveTo(p[0] * u, p[1] * u)
            for (i in 2 until p.size step 2) shape.lineTo(p[i] * u, p[i + 1] * u)
            if (fill) { shape.close(); drawPath(shape, color) } else drawPath(shape, color, style = pen)
        }
        fun ring(cx: Float, cy: Float, r: Float) = drawCircle(color, r * u, o(cx, cy), style = pen)
        fun box(x: Float, y: Float, w: Float, h: Float, r: Float) =
            drawRoundRect(color, o(x, y), s(w, h), CornerRadius(r * u), style = pen)
        fun rays(inner: Float, outer: Float) {
            for (i in 0 until 8) {
                val a = (i * Math.PI / 4).toFloat()
                line(12f + inner * cos(a), 12f + inner * sin(a), 12f + outer * cos(a), 12f + outer * sin(a))
            }
        }
        when (g) {
            G.WIFI -> {
                for (r in listOf(5.5f, 10.5f)) drawArc(color, 225f, 90f, false, o(12 - r, 19 - r), s(2 * r, 2 * r), style = pen)
                drawCircle(color, 1.8f * u, o(12f, 18.5f))
            }
            G.BLUETOOTH -> path(7f, 7.5f, 17f, 16.5f, 12f, 21f, 12f, 3f, 17f, 7.5f, 7f, 16.5f)
            G.PLANE -> path(12f, 2f, 13.8f, 4f, 13.8f, 9f, 22f, 14f, 22f, 16f, 13.8f, 13.5f, 13.8f, 18f, 16f, 20f, 16f, 22f, 12f, 21f, 8f, 22f, 8f, 20f, 10.2f, 18f, 10.2f, 13.5f, 2f, 16f, 2f, 14f, 10.2f, 9f, 10.2f, 4f, fill = true)
            G.DATA -> listOf(4f to 5f, 9.3f to 8f, 14.6f to 12f, 20f to 16f).forEach { (x, h) -> line(x, 20f, x, 20f - h) }
            G.SUN -> { drawCircle(color, 4.5f * u, o(12f, 12f)); rays(7.5f, 10f) }
            G.VOLUME -> {
                path(3f, 9f, 7f, 9f, 13f, 4f, 13f, 20f, 7f, 15f, 3f, 15f, fill = true)
                for (r in listOf(4f, 8f)) drawArc(color, -45f, 90f, false, o(13 - r, 12 - r), s(2 * r, 2 * r), style = pen)
            }
            G.MOON -> {
                val moon = Path()
                moon.moveTo(14f * u, 3f * u)
                moon.cubicTo(7f * u, 5f * u, 8f * u, 18f * u, 21f * u, 15f * u)
                moon.cubicTo(17f * u, 24f * u, 3f * u, 22f * u, 3f * u, 12f * u)
                moon.cubicTo(3f * u, 7f * u, 8f * u, 3f * u, 14f * u, 3f * u)
                drawPath(moon, color)
            }
            G.TORCH -> { path(7f, 3f, 17f, 3f, 17f, 7f, 15f, 10f, 15f, 21f, 9f, 21f, 9f, 10f, 7f, 7f, 7f, 3f); line(12f, 13f, 12f, 15f) }
            G.BATTERY -> { box(2f, 7f, 18f, 10f, 3f); line(22f, 10.5f, 22f, 13.5f); line(6f, 10.5f, 6f, 13.5f) }
            G.GEAR -> { ring(12f, 12f, 6.5f); ring(12f, 12f, 2f); rays(7f, 10f) }
            G.ROTATE -> { drawArc(color, 20f, 300f, false, o(3f, 3f), s(18f, 18f), style = pen); path(21.5f, 4f, 20.5f, 9f, 16f, 8f); box(9f, 11f, 6f, 5f, 1f) }
            G.TIMER -> { ring(12f, 13f, 8.5f); line(12f, 13f, 12f, 8.5f); line(9.5f, 2f, 14.5f, 2f) }
            G.CALC -> {
                box(5f, 2f, 14f, 20f, 3f); line(8.5f, 6.5f, 15.5f, 6.5f)
                for (x in listOf(8.5f, 12f, 15.5f)) for (y in listOf(11.5f, 15f, 18.5f)) drawCircle(color, 1.1f * u, o(x, y))
            }
            G.CAMERA -> { box(2f, 7f, 20f, 13f, 3f); path(8f, 7f, 9.5f, 4f, 14.5f, 4f, 16f, 7f); ring(12f, 13.5f, 3.5f) }
            G.PREV -> { path(12f, 5f, 3f, 12f, 12f, 19f, fill = true); path(21f, 5f, 12f, 12f, 21f, 19f, fill = true) }
            G.PLAY -> { path(3f, 4f, 15f, 12f, 3f, 20f, fill = true); line(18f, 5f, 18f, 19f); line(22f, 5f, 22f, 19f) }
            G.NEXT -> { path(3f, 5f, 12f, 12f, 3f, 19f, fill = true); path(12f, 5f, 21f, 12f, 12f, 19f, fill = true) }
            G.SEARCH -> { ring(10.5f, 10.5f, 6.5f); line(15.5f, 15.5f, 21f, 21f) }
            G.CLOSE -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
            G.MINUS -> line(6f, 12f, 18f, 12f)
            G.CHEVRON -> path(9f, 5f, 16f, 12f, 9f, 19f)
            G.CONTROLS -> { line(4f, 8f, 20f, 8f); line(4f, 16f, 20f, 16f); drawCircle(color, 3f * u, o(15f, 8f)); drawCircle(color, 3f * u, o(9f, 16f)) }
        }
    }
}

@Composable
fun PillButton(text: String, modifier: Modifier = Modifier, primary: Boolean = true, onClick: () -> Unit) {
    val color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier.pressable { onClick() }.clip(CircleShape).background(color).padding(horizontal = 22.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (primary) Color.White else MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
    }
}

@Composable
fun Logo(size: Dp, modifier: Modifier = Modifier) {
    // Logo originale WBCW, mostrato senza ritagli né ricolorazioni.
    Image(painterResource(R.drawable.wbcw_logo), "Logo WBCW", modifier.size(size))
}
