# WBCW Launcher

Launcher Android nativo (Kotlin + Jetpack Compose + Material 3), ispirato a iOS 18, nero e viola.
Android 10 (API 29) o superiore. Nessuna WebView, nessun accesso a Internet, nessun servizio in background.

## Ottenere l'APK

### Opzione A — GitHub (non installi nulla)
1. Crea un repository su github.com e carica tutto il contenuto di questa cartella.
2. Apri la scheda **Actions** → *Build WBCW Launcher APK* (parte da sola a ogni push, oppure *Run workflow*).
3. A fine build scarica **WBCW-Launcher-apk** dagli *Artifacts*: dentro c'è `app-release.apk`.

### Opzione B — Android Studio
1. Installa Android Studio (Ladybug o successivo) e apri questa cartella: scarica da solo SDK e dipendenze.
2. **Build ▸ Build APK(s)**, oppure da terminale: `./gradlew assembleRelease`
3. L'APK è in `app/build/outputs/apk/release/`.

Test della logica: `./gradlew testDebugUnitTest`

## Installazione
Copia l'APK sul telefono, aprilo e consenti l'installazione da fonti sconosciute. Al primo avvio segui la
configurazione e tocca **Imposta come predefinito**. Il Control Center chiede i permessi (luminosità,
rotazione, Non disturbare) solo quando usi quei controlli.

## Gesti
- Tocco lungo su icona, cartella, widget o sfondo: menu; trascina per spostare.
- Trascina un'app su un'altra: cartella. Trascina su/giù dal Dock per portarla dentro/fuori.
- Scorri verso il basso: ricerca. Scorri verso il basso dall'angolo alto a destra: Control Center.
- Ultima pagina a destra: Libreria app (categorie, recenti, suggerite, ricerca).

## Struttura
```
app/src/main/java/com/wbcw/launcher/
  model/  Layout.kt (griglia, cartelle, dock: logica pura testata), Models.kt, Categories.kt
  data/   Apps.kt (LauncherApps, icone), Store.kt, Codec.kt (salvataggio e backup JSON)
  ui/     Home, Library, ControlCenter, Folders, Widgets, Settings, Onboarding, Common
app/src/main/res/drawable-nodpi/  logo WBCW originale (inalterato) e 4 sfondi originali
```

## Note oneste
- Wi-Fi, Bluetooth, modalità aereo e risparmio energetico: Android vieta alle app di cambiarli, quindi aprono il pannello di sistema. Luminosità, volume, rotazione, torcia e Non disturbare funzionano direttamente (con permesso).
- L'APK è firmato con la chiave di debug: installabile subito. Per il Play Store serve una tua chiave.
- Sfocatura vera: Android 12+. Su Android 10-11 resta l'effetto vetro traslucido.
