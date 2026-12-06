# GEMINI.md — Memoria di Contesto (`App_cv`)

- **Stato attuale:**
  - Applicazione Android **Croce Verde Torino — Guardie 118** (`it.cvto.diario`, 100% offline, senza permessi di rete) per gestione turnazione fissa a 9 squadre, guardie 118 (MSB / MSA1 / MSA2), trasporti secondari, assistenze sanitarie eventi, statistiche per periodo, tessere in Impostazioni con OCR locale e backup/ripristino JSON. Include inoltre il simulatore interattivo `app_preview.html` nella root del repository.
  - **Stack tecnologico** (`gradle/libs.versions.toml`, `app/build.gradle.kts`, `.github/workflows/build-apk.yml`):
    - Kotlin `2.0.21`, AGP `8.7.2`, KSP `2.0.21-1.0.27`, JVM `17`, `minSdk 26`, `compileSdk`/`targetSdk 35`.
    - Jetpack Compose BOM `2024.10.01` (Material 3, Navigation Compose `2.8.3`, `HorizontalPager`, Icons Extended).
    - Persistenza locale Room `2.6.1`, `kotlinx-serialization-json 1.7.3`, ML Kit `text-recognition 16.0.1` (`FileProvider` in `app/src/main/AndroidManifest.xml`).
    - CI build APK debug su GitHub Actions (`gradle assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`).

- **Modifiche recenti:**
  - `app/src/main/java/it/cvto/diario/CvDiarioApp.kt`: sostituito lo `Scaffold` root con `Surface` + `Box` e wrapper `ScreenContainer` (`LocalContentColor` corretto per evitare testo nero in dark mode); convertiti i tab principali (`Home`, `Calendario`, `Statistiche`) in `HorizontalPager` (`beyondViewportPageCount = 2`, `BackHandler`, `CvBottomBar` compatta in overlay) e applicate transizioni `NavHost` `FastOutSlowInEasing` (`360ms`/`340ms`) verso le schermate interne.
  - `app/src/main/java/it/cvto/diario/ui/theme/Theme.kt`: aggiunto `CvGreenSelected` (`#047857`) al posto del blu su `secondaryContainer`, aggiornate le superfici scure e introdotto `animateTheme()` (`animateColorAsState` `320ms`) in `DiarioCvTheme` per la transizione animata Chiaro ↔ Scuro.
  - `app/src/main/java/it/cvto/diario/ui/components/CvStyleComponents.kt`: aggiunti `CvCompactTopBar`, `CvSegmentedTabs`, `CvSearchField`, `CvBottomBar`, `CvMotionEasing` (`FastOutSlowInEasing`) e `cvSpring()`.
  - `app/src/main/java/it/cvto/diario/ui/screens/HomeScreen.kt`: animata l'icona tema in alto con `AnimatedContent`, card turno cliccabile sull'intera superficie senza tasto `Apri guardia`, rimossi testi di ritrovo/via e lista `Ultime guardie registrate`; in fase `IN GUARDIA`, riquadro `Interventi` con badge R/G/V/B filtrati ai soli codici `> 0` (senza `"Codici di chiamata"`) allineato a `Postazione` con codice e badge mezzo ingranditi.
  - `app/src/main/java/it/cvto/diario/ui/components/ContributionGrid.kt`: tile `Ultime guardie` reso annuale con reset automatico ogni 1° gennaio (`LocalDate.of(today.year, 1, 1)` fino a `today`), intestazione `Anno <anno>` e legenda abbreviata (`MSB`, `MSA`, `Secondari`, `Assente`).
  - `app/src/main/java/it/cvto/diario/ui/screens/ShiftDetailScreen.kt`: rimosso `AddStationDialog` (aggiunta postazione 1-tap da menu a tendina senza duplicati, orario in sola lettura), rinominata sezione in `Servizi (...)` con pulsanti allineati `+ Secondario` / `+ 118`, rimosso il pulsante secondario duplicato e migliorata l'espansione con rotazione icona `ExpandMore`.
  - `app/src/main/java/it/cvto/diario/ui/screens/CalendarScreen.kt`: animazioni su cambio mese/giorno, eventi del giorno selezionato separati in mini-riquadri distinti per guardia, assistenza sanitaria (violetto) e turnazione, e aggiunto indicatore della giornata odierna (`todayNeutralBg` + pallino centrato in basso).
  - `app/src/main/java/it/cvto/diario/ui/screens/StatsScreen.kt` e `app/src/main/java/it/cvto/diario/ui/screens/CodiciReferenceScreen.kt`: adottati `CvCompactTopBar`, `CvSegmentedTabs`, `CvSearchField` e animazioni `AnimatedContent` / `animateContentSize(cvSpring())` su tab, periodi e patologie.
  - `app/src/main/java/it/cvto/diario/ui/screens/SettingsScreen.kt` e `app/src/main/java/it/cvto/diario/ui/screens/OnboardingScreen.kt`: rimossi testi esplicativi ridondanti (ciclo fisso 9 squadre e sottotitolo modalità) e rimosse le icone dai pulsanti `Scarica profilo`, `Carica profilo` e `Carica file profilo (.json)`.
  - `app/src/main/res/drawable/ic_launcher_background.xml`, `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml` e `app/src/main/res/mipmap-anydpi-v26/ic_launcher*.xml`: nuova icona adattiva Croce Verde Torino (sfondo bianco `#FFFFFF`, doppio anello + croce greca verde `#00873E`, livello monocromatico Android 13+).
  - `app_preview.html`: riallineato 1:1 alle modifiche Android (transizioni CSS tema, card `IN GUARDIA` cliccabile, riquadri `Interventi`/`Postazione`, griglia annuale, calendario con oggi/mini-riquadri, sezione `Servizi`, barra inferiore compatta e impostazioni pulite).
  - `setup-android-cli.sh` e `dev-run.sh`: aggiunti gli script per il flusso locale Arch Linux senza Android Studio (setup una tantum di `jdk17-openjdk`, `android-tools`, `scrcpy`, Android Command-Line Tools API 35 e Gradle 8.9 + `local.properties`; loop 1-comando `assembleDebug` → `adb install -r` → `am start` → `scrcpy`, con supporto `--wifi`, `--no-scrcpy`, `--build-only`).
  - `DOCUMENTAZIONE.md`: aggiornata con tutte le novità UI/funzionali e con la guida rapida ai nuovi script `setup-android-cli.sh` e `dev-run.sh`.

- **Problemi aperti / Bug:**
  - In questo container Linux non sono installati JDK, Gradle o Android SDK: la compilazione `gradle assembleDebug` non è stata eseguita localmente; le ultime verifiche eseguite sono controlli statici Python (`ALL SYNC & POLISH CHECKS PASSED: XML=9 KT=26 IMPORTS=0 HTML=OK`).
  - Da verificare su dispositivo fisico Android/GrapheneOS la fluidità di `HorizontalPager`, `NavHost` (`FastOutSlowInEasing`) e animazione tema (assicurarsi anche che nelle impostazioni di sistema/sviluppatore le animazioni non siano disattivate).

- **Prossimi passi:**
  1. Eseguire `./setup-android-cli.sh` una volta sull'host Arch Linux e poi usare `./dev-run.sh` (o `./dev-run.sh --wifi IP:PORTA`) per compilare in locale, installare sopra e testare subito su telefono in finestra `scrcpy` senza attendere GitHub Actions (che resta attivo su `.github/workflows/build-apk.yml`).
  2. Installare l'APK debug sul dispositivo e verificare visivamente contrasto testo in tema scuro/chiaro, fluidità transizioni, tile annuale, calendario con indicatore di oggi, sezione `Servizi` e icona app Croce Verde Torino.
  3. Per ogni futura modifica grafica o di flusso, aggiornare sempre in parallelo il codice Kotlin (`app/src/main/java/it/cvto/diario/...`) e `app_preview.html`.

- **Regole e convenzioni:**
  - **Documentazione e memoria sempre aggiornate:** alla fine di ogni prompt/intervento, aggiornare sempre sia `DOCUMENTAZIONE.md` sia `GEMINI.md` con le modifiche effettive e lo stato corrente.
  - **Parità App ↔ Simulatore:** ogni modifica di UI o logica visibile va applicata sia ai file Kotlin sia a `app_preview.html`.
  - **Privacy / Offline:** nessun permesso di rete, nessun account, nessun riferimento clinico identificativo a pazienti; tutti i dati restano in locale (Room + export/import JSON).
  - **Architettura Compose & Stile:** evitare `Scaffold`/`TopAppBar` annidati nei figli di `NavHost`; usare sempre `ScreenContainer` (con `Surface` che imposta `contentColor = MaterialTheme.colorScheme.onBackground`) e `CvCompactTopBar`. Usare `CvGreenSelected` (`#047857`) per le selezioni attive, evitare `FilterChip` blu, non aggiungere testi esplicativi ovvi né icone superflue nei tasti di import/export, e usare esclusivamente API stabili di Compose BOM `2024.10.01`.
