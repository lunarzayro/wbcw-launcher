package com.wbcw.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wbcw.launcher.MainActivity
import com.wbcw.launcher.model.Layout

private const val STEPS = 4
private val SOFT = Color(0xFFD8CCF0)

@Composable
fun Onboarding(activity: MainActivity) {
    val store = activity.store
    val prefs = store.state.prefs
    var step by rememberSaveable { mutableIntStateOf(0) }
    val isDefault = remember(activity.resumeTick) { activity.isDefaultLauncher() }
    BackHandler(enabled = step > 0) { step-- }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // Lo sfondo scelto si vede dal vivo dietro la configurazione.
        Wallpaper(Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = .25f), Color.Black.copy(alpha = .55f), Color.Black.copy(alpha = .88f)))
            )
        )
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(90.dp)) {
                    if (step > 0) Text("‹ Indietro", Modifier.pressable { step-- }, color = Color.White.copy(alpha = .85f), fontSize = 15.sp)
                }
                Row(Modifier.weight(1f), Arrangement.Center, Alignment.CenterVertically) {
                    repeat(STEPS) { i ->
                        val w by animateDpAsState(if (i == step) 24.dp else 7.dp, tween(250), label = "dot")
                        Box(
                            Modifier.padding(horizontal = 3.dp).height(7.dp).width(w).clip(CircleShape)
                                .background(Color.White.copy(alpha = if (i <= step) 1f else .3f))
                        )
                    }
                }
                Spacer(Modifier.width(90.dp))
            }

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "step",
                transitionSpec = {
                    val forward = targetState > initialState
                    val enter = slideInHorizontally(tween(320)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(320))
                    val exit = slideOutHorizontally(tween(220)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(180))
                    ContentTransform(enter, exit)
                },
            ) { current ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (current) {
                        0 -> Welcome()
                        1 -> StyleStep(activity)
                        2 -> GridStep(activity)
                        else -> FinishStep(isDefault)
                    }
                }
            }

            val mainLabel = when {
                step == 0 -> "Get Started"
                step < STEPS - 1 -> "Continua"
                isDefault -> "Entra in WBCW"
                else -> "Imposta come predefinito"
            }
            PillButton(mainLabel, Modifier.fillMaxWidth().height(54.dp)) {
                when {
                    step < STEPS - 1 -> step++
                    isDefault -> store.update { it.copy(onboarded = true) }
                    else -> activity.requestDefaultLauncher()
                }
            }
            if (step == STEPS - 1 && !isDefault) {
                Text(
                    "Più tardi",
                    Modifier.pressable { store.update { it.copy(onboarded = true) } }.padding(top = 6.dp, bottom = 2.dp).padding(10.dp),
                    color = SOFT, fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, color = Color.White, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

@Composable
private fun Body(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = SOFT, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, Modifier.fillMaxWidth().padding(top = 6.dp), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun GlassCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().glass(26.dp, .25f).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content,
    )
}

@Composable
private fun GlowLogo(size: Dp) {
    val pulse by rememberInfiniteTransition(label = "glow").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse",
    )
    val intro = remember { Animatable(0f) }
    LaunchedEffect(Unit) { intro.animateTo(1f, tween(1000, easing = FastOutSlowInEasing)) }
    Box(Modifier.size(size * 1.9f), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFF8B5CF6).copy(alpha = (.35f + .25f * pulse) * intro.value), Color.Transparent), center, r),
                r, center,
            )
            listOf(.62f, .78f, .94f).forEachIndexed { i, f ->
                drawCircle(
                    Color(0xFFC4A1FF).copy(alpha = (.26f - i * .07f) * intro.value),
                    r * f * (.96f + .04f * pulse), center, style = Stroke(1.5.dp.toPx()),
                )
            }
        }
        Logo(size, Modifier.graphicsLayer { alpha = intro.value; scaleX = .6f + .4f * intro.value; scaleY = .6f + .4f * intro.value })
    }
}

@Composable
private fun Welcome() {
    Spacer(Modifier.height(24.dp))
    GlowLogo(150.dp)
    Spacer(Modifier.height(8.dp))
    Text("Welcome to", color = SOFT, fontSize = 18.sp, letterSpacing = 2.sp)
    Spacer(Modifier.height(4.dp))
    Text("WBCW Launcher", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    Spacer(Modifier.height(14.dp))
    Body("Veloce, elegante, tuo.\nLa tua Home in nero e viola.")
}

@Composable
private fun StyleStep(activity: MainActivity) {
    val store = activity.store
    val prefs = store.state.prefs
    Spacer(Modifier.height(12.dp))
    Title("Scegli il tuo stile")
    Spacer(Modifier.height(6.dp))
    Body("Lo sfondo cambia subito qui dietro.")
    Spacer(Modifier.height(18.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BUNDLED_WALLPAPERS.forEach { (id, name, res) ->
            val selected = id == prefs.wallpaper
            Column(Modifier.pressable { store.prefs { it.with(PRESETS.first { p -> p.wallpaper == id }) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    val shape = RoundedCornerShape(20.dp)
                    Image(
                        painterResource(res), name,
                        Modifier.size(104.dp, 206.dp).clip(shape).border(if (selected) 3.dp else 1.dp, if (selected) Color.White else Color.White.copy(alpha = .25f), shape),
                        contentScale = ContentScale.Crop,
                    )
                    if (selected) Box(
                        Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).clip(CircleShape).background(prefs.accentColor),
                        Alignment.Center,
                    ) { Text("✓", color = Color.White, fontSize = 13.sp) }
                }
                Text(name, Modifier.padding(top = 6.dp), color = Color.White, fontSize = 13.sp)
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    GlassCard {
        Text("Colore", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        AccentRow(prefs.accent) { a -> store.prefs { it.copy(accent = a) } }
        Text("Aspetto", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Sistema", "Chiaro", "Scuro").forEachIndexed { i, label ->
                FilterChip(prefs.themeMode == i, { store.prefs { it.copy(themeMode = i) } }, { Text(label) })
            }
        }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun GridStep(activity: MainActivity) {
    val store = activity.store
    val prefs = store.state.prefs
    fun grid(c: Int, r: Int) = store.update { Layout.compact(Layout.reflow(it.copy(prefs = it.prefs.copy(columns = c, rows = r)))) }
    Spacer(Modifier.height(12.dp))
    Title("Griglia e icone")
    Spacer(Modifier.height(6.dp))
    Body("Anteprima della tua Home.")
    Spacer(Modifier.height(16.dp))
    GlassCard {
        BoxWithConstraints(Modifier.fillMaxWidth().height(250.dp)) {
            val cell = minOf(maxWidth / prefs.columns, maxHeight / prefs.rows)
            val icon = cell * .66f * prefs.iconScale
            Column(Modifier.fillMaxSize(), Arrangement.SpaceEvenly) {
                repeat(prefs.rows) { r ->
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                        repeat(prefs.columns) { c ->
                            val shade = ((r * 3 + c * 5) % 4) * .12f
                            Box(Modifier.size(icon).clip(RoundedCornerShape(icon * .27f)).background(prefs.accentColor.copy(alpha = .35f + shade)))
                        }
                    }
                }
            }
        }
    }
    FieldLabel("Colonne")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (3..6).forEach { c -> FilterChip(prefs.columns == c, { grid(c, prefs.rows) }, { Text("$c") }) }
    }
    FieldLabel("Righe")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (4..8).forEach { r -> FilterChip(prefs.rows == r, { grid(prefs.columns, r) }, { Text("$r") }) }
    }
    FieldLabel("Dimensione icone")
    Slider(prefs.iconScale, { v -> store.prefs { it.copy(iconScale = v) } }, valueRange = 0.7f..1.25f)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Tip(glyph: G, title: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = .14f)), Alignment.Center) { Glyph(glyph, Color.White, 22.dp) }
        Column(Modifier.padding(start = 14.dp)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(text, color = SOFT, fontSize = 13.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun FinishStep(isDefault: Boolean) {
    Spacer(Modifier.height(12.dp))
    Title(if (isDefault) "Tutto pronto" else "Ultimo passo")
    Spacer(Modifier.height(6.dp))
    Body(
        if (isDefault) "WBCW Launcher è il tuo launcher predefinito."
        else "Imposta WBCW come schermata Home: tocca il pulsante qui sotto e scegli WBCW Launcher.",
    )
    Spacer(Modifier.height(18.dp))
    GlassCard {
        Tip(G.SEARCH, "Cerca", "Scorri verso il basso sulla Home.")
        Tip(G.CONTROLS, "Control Center", "Tocca l'icona in alto a destra, o scorri verso il basso da lì.")
        Tip(G.CHEVRON, "Libreria app", "Scorri fino all'ultima pagina a destra.")
        Tip(G.GEAR, "Impostazioni", "Tieni premuto sullo sfondo della Home.")
    }
    Spacer(Modifier.height(12.dp))
}
