package com.wbcw.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.wbcw.launcher.MainActivity
import com.wbcw.launcher.model.Layout

@Composable
fun Onboarding(activity: MainActivity) {
    val store = activity.store
    val prefs = store.state.prefs
    var step by rememberSaveable { mutableIntStateOf(0) }
    BackHandler { if (step > 0) step-- }
    val intro = remember { Animatable(0f) }
    LaunchedEffect(Unit) { intro.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2A0F5C), Color(0xFF0B0516), Color.Black)))) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(if (step == 0) 80.dp else 12.dp))
            Logo(
                if (step == 0) 180.dp else 76.dp,
                Modifier.graphicsLayer { alpha = intro.value; scaleX = .6f + .4f * intro.value; scaleY = .6f + .4f * intro.value },
            )
            Spacer(Modifier.height(32.dp))
            AnimatedContent(
                targetState = step, label = "step",
                transitionSpec = { (fadeIn(tween(300)) + slideInHorizontally { it / 5 }) togetherWith fadeOut(tween(150)) },
            ) { current ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    when (current) {
                        0 -> {
                            Title("Welcome to WBCW Launcher")
                            Body("La tua Home, in nero e viola.")
                            Spacer(Modifier.height(60.dp))
                            PillButton("Get Started", Modifier.fillMaxWidth()) { step = 1 }
                        }
                        1 -> {
                            Title("Scegli il tuo stile")
                            WallpaperRow(prefs.wallpaper) { id ->
                                val preset = PRESETS.first { it.wallpaper == id }
                                store.prefs { it.with(preset) }
                            }
                            Body("Colore")
                            AccentRow(prefs.accent) { a -> store.prefs { it.copy(accent = a) } }
                            PillButton("Continua", Modifier.fillMaxWidth()) { step = 2 }
                        }
                        2 -> {
                            Title("Griglia e icone")
                            Body("Colonne")
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                (3..6).forEach { c ->
                                    PillButton("$c", primary = prefs.columns == c) {
                                        store.update { Layout.compact(Layout.reflow(it.copy(prefs = it.prefs.copy(columns = c)))) }
                                    }
                                }
                            }
                            Body("Dimensione icone")
                            Slider(prefs.iconScale, { v -> store.prefs { it.copy(iconScale = v) } }, valueRange = 0.7f..1.25f)
                            PillButton("Continua", Modifier.fillMaxWidth()) { step = 3 }
                        }
                        else -> {
                            val isDefault = remember(activity.resumeTick) { activity.isDefaultLauncher() }
                            Title("Ultimo passo")
                            Body(if (isDefault) "WBCW Launcher è il tuo launcher predefinito." else "Imposta WBCW Launcher come schermata Home predefinita.")
                            if (!isDefault) PillButton("Imposta come predefinito", Modifier.fillMaxWidth()) { activity.requestDefaultLauncher() }
                            Body("Scorri verso il basso per cercare, dall'alto a destra per il Control Center, fino all'ultima pagina per la Libreria app.")
                            PillButton("Entra in WBCW", Modifier.fillMaxWidth(), primary = isDefault) { store.update { it.copy(onboarded = true) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, color = Color.White, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

@Composable
private fun Body(text: String) {
    Text(text, color = Color(0xFFCFC3E6), fontSize = 15.sp, textAlign = TextAlign.Center)
}
