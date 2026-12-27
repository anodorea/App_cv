# Diario CV Torino

Un diario personale per volontari della Croce Verde di Torino (sede Via Tommaso Dorè, 4). Serve a segnare guardie, postazioni, interventi 118, ore e valutazioni del TPP, tessere e divisa. Funziona tutto in locale sul dispositivo, senza account e senza server.

La versione principale del progetto è la **Web App / PWA** (`pwa/`), pensata per distribuire facilmente l'app a tutti tramite un unico link su Android, iPhone, iPad, Windows, macOS e Linux, con aggiornamenti automatici senza dover rigirare file APK.

- **Web App / PWA** (`pwa/`): versione ufficiale multi-piattaforma, installabile direttamente dal browser su telefono e PC.
- **App Android nativa** (`app/`): mantenuta nel repository come versione legacy congelata (stesso formato di backup `.json`).

> Progetto personale non ufficiale, non collegato ad Azienda Zero / 118 Piemonte o a Croce Verde Torino ODV. Per il GDPR non vanno mai inseriti nomi, cognomi, codici fiscali, indirizzi o targhe dei pazienti: solo i codici anonimi di servizio.

## Cosa fa

Le funzioni operative sono le stesse su Android e su Web App.

### Turnazione e orari

La rotazione notturna è sul ciclo fisso di 9 giorni (1 notte di guardia, 8 di riposo; ancoraggio di default: Squadra 9 domenica 06/12/2026). La notte compare come una sola guardia anche se scavalca la mezzanotte.

La Squadra del sabato copre il turno diurno ogni sabato (`07:00–20:00`, oppure `08:00–19:00` se cade in un festivo). Nella PWA i **62 turni festivi diurni del 2027** per tutte le squadre (incluse le festività di sabato coperte dalla Squadra del sabato e San Francesco d'Assisi il 4 ottobre, dal 2026) sono già precaricati in automatico e compaiono in Home, Calendario e Onboarding. Ulteriori festivi diurni, supporti ad altre squadre e assistenze sanitarie ad eventi si aggiungono direttamente dal calendario. Domeniche, festività nazionali (Pasqua e Pasquetta comprese), San Giovanni (24 giugno) e San Francesco d'Assisi (4 ottobre, dal 2026) sono calcolati in automatico.

| Tipologia | Giorno | Orario | Durata |
| :--- | :--- | :---: | :---: |
| Notturna | Feriale → feriale | `20:00–06:00` | 10h |
| Notturna | Feriale → festivo | `20:00–08:00` | 12h |
| Notturna | Venerdì notte | `20:00–07:00` | 11h |
| Notturna | Festivo → feriale | `19:00–06:00` | 11h |
| Notturna | Festivo → sabato | `19:00–07:00` | 12h |
| Notturna | Festivo → festivo | `19:00–08:00` | 13h |
| Festiva diurna | Domenica / festività | `08:00–19:00` | 11h |
| Diurna sabato | Ogni sabato (`08:00–19:00` se festivo) | `07:00–20:00` | 13h |

### Postazioni precaricate

| Postazione | Tipo | Note |
| :---: | :---: | :--- |
| `003` | MSA1 | Sede CV TO (H24) |
| `007`, `011` | MSA2 | Sede CV TO (H24) |
| `055` | MSA2 | CTO (H24) |
| `360` | MSB | Sede CV TO (estemporanea) |
| `400`, `410`, `430` | MSB | Sede CV TO (H24) |
| `Secondari` | Secondari | Trasporti interospedalieri (senza codici 118) |

Nello stesso turno si possono aggiungere più postazioni (senza duplicati), ognuna con la spunta per la checklist mezzo.

### Schermate e uso quotidiano

- **Primo avvio (Onboarding)**: nome, qualifica (Aggregato, TPP, Milite Soccorritore, Autista Soccorritore) e squadra, oppure importazione subito di un `.json`.
- **Home**: fuori guardia mostra la prossima guardia con conto alla rovescia (e un carosello viola se c'è un'assistenza sanitaria programmata). Durante il turno mostra il tempo rimasto, il tasto rapido per un nuovo intervento (o uscita secondaria), i codici già registrati e la postazione. Sotto ci sono l'accesso rapido ai codici 118, la griglia annuale *Ultime guardie* e i totali sul periodo scelto (*Totale*, *Ultimo anno*, *Ultimo mese*). Quando la qualifica è `TPP` in fondo compare la barra *Tirocinio TPP*.
- **Calendario**: vista mensile con gli stessi colori della Home, dettaglio separato per guardia, assistenza e squadra di turno, più pulsanti per aggiungere festivi, supporti e assistenze.
- **Scheda guardia**: cambio stato (`Presente`, `Assente`, `Programmata`), pillola *Qualifica* per correggere il ruolo di una singola guardia se serve, postazioni, servizi (118 e secondari) con riga espandibile ed export rapido PNG/PDF.
- **Intervento 118**: pensato per essere compilato in fretta. Un nuovo intervento parte da `Verde`, località `K` (casa), classe `19` (altra patologia), dinamica `16` (soccorso a persona) e prestazione `66` (supporto psicologico). Se non cambiato, il rientro segue il codice di chiamata. Presidi e prestazioni avanzate compaiono solo su `MSA1`/`MSA2`.
- **Codici e parametri 118**: ricerca offline con sinonimi comuni (*febbre*, *infarto*, *svenimento*...) e tolleranza ai refusi. Contiene patologie Tab. A e B, prestazioni Base Tab. D, dinamiche e località Tab. C e una sezione *Parametri vitali e scale* con vista Adulto / Pediatrico.
- **Statistiche**: vista *Totale*, *Anno* e *Mese*. Nei conteggi un turno misto Base+Avanzata conta una sola volta come Avanzata, e le statistiche interventi includono solo le emergenze 118 (non i secondari né le assistenze). Su *Mese* c'è anche il grafico a barre per singola guardia.
- **Tessere**: spazio locale per tessera socio, DAE, BLSD, LUCAS, PHTLS-FR, patente e corsi, con scadenze e foto opzionale.
- **Equipaggiamento & DPI**: *Checklist guardia* e *Manutenzione & DPI* collegate tra loro. Di base ci sono i 4 capi divisa (*Pantaloni*, *Gilet*, *Giacca*, *Pile*); a fine guardia si possono segnare come da lavare/controllare i capi usati e resettare le spunte.

### Tirocinio TPP e valutazioni

Nel conteggio TPP entrano solo le guardie create con qualifica `TPP` (escluse assenze, assistenze, turni futuri o precedenti la data di inizio impostata). Le ore continuano a sommarsi anche oltre le `100h`. Quando si passa a Milite o Autista le nuove guardie non finiscono più nel TPP e la barra in Home sparisce, ma lo storico resta in *Impostazioni → Storico Tirocinio TPP*.

Se una vecchia guardia è stata registrata con il ruolo sbagliato, si corregge dalla pillola *Qualifica* in alto nella scheda guardia.

Sulle guardie `TPP`, sotto *Servizi*, compare la scheda **Valutazione TPP** con la griglia 4×4 dell'Allegato A 2026B (*Valutazione del soggetto*, *Manovre di soccorso*, *Gestione del soccorso*, *Coordinamento con la squadra* × *Competenza ed affidabilità*, *Autonomia*, *Puntualità*, *Relazionalità*), voti `I / A / B / O` e note opzionali del tutor.

Si può compilare a mano oppure dalla foto della scheda cartacea: l'app evidenzia in giallo le caselle su cui ha dubbi, mostra la griglia regolabile con 4 cursori per centrarla meglio e salva la foto solo sul dispositivo (se lasciato spuntato).

### Esportazioni e backup

- **PNG** (`1080px`, tema chiaro o scuro con anteprima): riepilogo rapido da salvare o condividere.
- **PDF A4**: report per periodo, scheda della singola guardia, oppure **Registro TPP** con ore su 100h, tabella guardie/servizi con codici andata e rientro e riepilogo valutazioni (media, conteggio `O/B/A/I`, medie per area e tabella delle guardie valutate).
- **Backup `.json`**: salva e ripristina tutto il profilo (turni, postazioni, interventi, valutazioni TPP, impostazioni, metadati tessere, equipaggiamento/DPI). Foto profilo, tessere e schede TPP non entrano nel `.json` e restano solo sul singolo dispositivo.

## Web App / PWA e Android legacy a confronto

| | Web App / PWA (`pwa/`) — principale | App Android (`app/`) — legacy |
| :--- | :--- | :--- |
| Dispositivi | Android, iPhone, iPad, Windows, macOS, Linux | Android 8.0+ |
| Aggiornamenti | Automatici (Service Worker) | Manuali (nuovo `.apk`) |
| Offline | Completo dopo la prima apertura | Completo (zero permessi di rete) |
| Promemoria / notifiche | Non previsti | Notifiche locali (`AlarmManager`) |
| Widget Home | No | 4 layout ridimensionabili (`2×1` – `4×2+`) |
| Scansione tessere | Colore HSV da foto locale | OCR offline ML Kit + colore HSV |
| Scansione scheda TPP | Lettura caselle OMR su `<canvas>` + scelta guardia | OCR data (`TURNO DEL:`) + lettura caselle OMR |
| Salvataggio / condivisione | Web Share API (mobile) e download (PC) | SAF e condivisione Android |
| Backup `.json` | Compatibile con Android legacy | Compatibile con Web App |

### Web App / PWA (`pwa/`)

Pubblicata automaticamente su GitHub Pages dal workflow `deploy-pwa.yml`. Funziona da telefono e da PC con un solo indirizzo:

- **Android (Chrome / Edge)**: apri il link e tocca **Installa app** dal banner in Home, dalla voce dedicata in *Impostazioni* o dal menu del browser. Viene aggiunta al drawer come app offline a schermo intero.
- **iPhone / iPad (Safari)**: apri l'URL in Safari, tocca **Condividi → Aggiungi alla schermata Home** (guida disponibile anche in app dal banner o da *Impostazioni → Installa app*) e aprila sempre dalla nuova icona.
- **PC Windows / macOS / Linux**: aprila in Chrome o Edge (o Safari su Mac), direttamente nel browser o installandola come finestra separata. L'interfaccia non è bloccata in verticale e i menu a tendina rispettano il tema scuro.
- **Aggiornamenti**: il Service Worker scarica le nuove versioni in background e aggiorna solo quando sei sui tab principali senza finestre o moduli aperti.
- **Backup**: i dati stanno in IndexedDB del browser. L'app richiede lo storage persistente, mostra lo stato in *Impostazioni* e ogni 30 giorni (o 10 nuove guardie) ricorda di scaricare un `.json` (posticipabile di 7 giorni).

### App Android (`app/` — legacy congelata)

Resta nel repository come riferimento storico e non riceve più sviluppi attivi. Non usa Google Play Services e nel manifest non dichiara il permesso `INTERNET`. Include notifiche locali pre-guardia (`30 min`, `1h`, `2h`, `3h`), avvisi scadenza tessere (`7`, `14`, `30`, `60` giorni) e il widget Home responsive.

Per compilarla da GitHub Actions senza Android Studio:
1. Apri **Actions → Build Android APK** nel repository (se non c'è una build recente, usa *Run workflow*).
2. Scarica l'artifact `Diario-CV-Torino-APK` dall'ultima run verde.
3. Estrai lo `.zip` e apri `app-debug.apk` (alla prima installazione abilita *Installa app sconosciute*).

In locale su Arch Linux senza Android Studio:
- Setup iniziale (JDK 17, Android SDK CLI API 35, Gradle 8.9, `scrcpy`): `./setup-android-cli.sh`
- Compila, installa e apre `scrcpy`: `./dev-run.sh` (opzioni: `--release`, `--wifi IP:PORTA`, `--stop-daemon`, `--clean`, `--no-scrcpy`, `--build-only`). Cache e output Gradle vanno in `~/.cache/app_cv_gradle` per evitare rallentamenti su cartelle di rete.

## Note tecniche

### Stack

- **Android**: Kotlin `2.0.21`, AGP `8.7.2`, KSP `2.0.21-1.0.27`, JVM `17`, `minSdk 26`, `compileSdk`/`targetSdk 35`, Jetpack Compose BOM `2024.10.01`, Navigation Compose `2.8.3`, Room `2.6.1` (schema v7 con `MIGRATION_6_7` per `tppEvaluationJson` e `tppSheetPhotoPath`), `kotlinx-serialization-json 1.7.3`, ML Kit `text-recognition 16.0.1` bundled. Release con R8, ABI `arm64-v8a` / `armeabi-v7a`, lingue `it`/`en`.
- **Web / PWA**: Vite `6`, React `18`, TypeScript strict, Tailwind CSS v4, Dexie `4` (IndexedDB), `lucide-react`, `jsPDF` (chunk separato caricato su richiesta), `vite-plugin-pwa` (Workbox `generateSW`, `registerType: 'prompt'`, `base: './'`, routing hash). Vendor divisi in chunk (`vendor-react`, `vendor-dexie`, `vendor-icons`).

### Cartelle principali

```text
App_cv/
├── .github/workflows/
│   ├── build-apk.yml          # APK Android (ignora pwa/**, README.md, LICENSE)
│   └── deploy-pwa.yml         # Build e deploy PWA su GitHub Pages
├── app/src/main/
│   ├── AndroidManifest.xml    # Nessun permesso di rete
│   ├── res/                   # Icona adattiva, widget, FileProvider (wallet_photos, tpp_sheets, profile, exports)
│   └── java/it/cvto/diario/
│       ├── data/catalog/      # Postazioni, presidi, Tab. A–D, CodiciSearchEngine, VitalSignsCatalog
│       ├── data/db/           # Room v7 (Entities, CvDao, CvDatabase)
│       ├── data/schedule/     # Turnazione 9 squadre + sabato, festivi, NextShiftResolver
│       ├── data/tpp/          # Modello, codec JSON e statistiche valutazione TPP 4×4
│       ├── data/ocr/          # WalletCardOcrParser e TppSheetScanner (OCR+OMR Allegato A)
│       ├── data/profile/      # Salvataggio e ritaglio quadrato locale foto profilo
│       ├── data/gear/         # Checklist guardia e manutenzione DPI
│       ├── data/export/       # WrappedPngRenderer, ReportPdfRenderer, SAF/FileProvider
│       ├── data/backup/       # BackupManager JSON v2/v3
│       ├── notifications/     # AlarmManager locale
│       ├── widget/            # NextShiftWidgetProvider
│       ├── ui/components/     # Componenti comuni, griglia, dialoghi export e TPP
│       ├── ui/screens/        # Schermate Compose (incl. Profile, Settings, Tpp, Info)
│       └── ui/viewmodel/      # DiarioViewModel
├── pwa/
│   ├── vite.config.ts         # Vite, chunking vendor e Workbox
│   └── src/
│       ├── data/              # Porting TS di cataloghi, turnazione, stats, TPP, OMR, Dexie, backup, export
│       ├── hooks/             # useLiveClock, useModalLock, usePwaInstall
│       └── ui/                # Schermate e componenti React (incl. InstallAppBanner, BackupReminderBanner)
├── setup-android-cli.sh       # Setup locale Arch Linux
├── dev-run.sh                 # Loop rapido build/install/scrcpy
├── Codici118CVTO.pdf          # Tabella di riferimento 118
├── LICENSE                    # GNU AGPLv3
└── README.md
```

### Cataloghi inclusi

- **Codici 118** (da `Codici118CVTO.pdf` + EMUR Piemonte): Tab. A (17 classi presunte `01`–`20`), Tab. B (84 patologie `001`–`201`, incluse `024.x` / `026.x`), Tab. C (dinamiche, max 2 per intervento, e 7 località `S/P/Y/K/L/Q/Z`), Tab. D (62 prestazioni: 27 Base + 35 Avanzata solo su MSA). La ricerca in `CodiciSearchEngine` gestisce accenti, sinonimi italiani, stemming leggero e distanza Damerau-Levenshtein.
- **Presidi**: base immobilizzazione/trasporto (coltrino, barella, cucchiaio, sedia, spinale, KED, collari, steccobende, Pedimate), base vie aeree/O₂/DAE (ossigeno, aspiratore, Ambu, DAE) e 5 avanzati per `MSA1`/`MSA2` (monitoraggio base LP15, 12 derivazioni LP15, deflussaggio, Lucas, controllo glicemia).
- **Parametri vitali e scale**: `PSNI`, `FC`, `SpO₂`, `FR`, `TC`, `GLIC`, refill capillare, `EtCO₂`, `AVPU/GCS`, `PERRLA`, dolore `NRS/FLACC/Wong-Baker`, `Cincinnati/FAST`, regola del 9 ustioni, peso stimato pediatrico.

### Scanner scheda TPP (OCR + OMR)

Sul modulo Allegato A 2026B le lettere `I A B O` sono già stampate in tutte le 64 caselle, quindi un OCR da solo non distingue quelle barrate. Lo scanner fa due cose:

1. **Trova la griglia**: su Android ML Kit cerca le etichette di riga/colonna e `LEGENDA`, poi aggancia i bordi alle righe scure; senza ancore (e su Web App) usa la proiezione delle linee orizzontali e verticali.
2. **Legge le caselle (OMR)**: calcola il bianco carta locale per ogni gruppo di 4 caselle, guarda la cromia dell'inchiostro (penne blu/rosse/verdi), la densità nell'anello esterno (dove passano cerchi, croci e spunte) e il totale sottraendo il peso base di ciascuna lettera stampata.

Su Android ML Kit legge anche la data vicino a `TURNO DEL:` / `DATA` per proporre la guardia TPP giusta (tolleranza ±1 giorno per le notturne). I pixel vengono letti in un solo `IntArray` e la regolazione dei cursori rianalizza in memoria con debounce; sulla Web App la griglia è disegnata con un `<svg>` sopra l'immagine senza ridisegnare il `<canvas>`.

Le foto allegate restano in `filesDir/tpp_sheets/` (Android) o come JPEG ridimensionato (`<= 1200px`) in IndexedDB (Web App), e vengono cancellate quando elimini la guardia o sostituisci la foto.

### Versionamento

Le due piattaforme condividono la versione semantica (`MAJOR.MINOR.PATCH`, attualmente **`v1.1.0`**):
- Android: `versionCode` e `versionName` in `app/build.gradle.kts` (con `BuildConfig`).
- Web App: `version` in `pwa/package.json` (iniettata in build via Vite come `__APP_VERSION__` e `__APP_BUILD_DATE__`).

La schermata **Info e Privacy** mostra versione, edizione (*App nativa Android* o *Web App (PWA)*), modalità di esecuzione/sistema, archivio locale e licenza.

### Backup e verifica locale

Il backup JSON è in formato v3 (accetta anche v2 in import), con limite 25 MB e sanitizzazione di date ISO, orari `HH:mm`, campi clinici sui secondari e voti TPP (`I/A/B/O`, note max 500 caratteri).

Prima di fare push su `pwa/`:

```bash
cd pwa
npm run typecheck && npm run build
```

## Licenza

Copyright (C) 2026 anodorea.

Distribuito con licenza **GNU Affero General Public License v3.0** (`AGPL-3.0-or-later`), vedi [LICENSE](LICENSE). Sia l'app Android sia la Web App devono restare open source con la stessa licenza anche se modificate e ridistribuite o messe online su un server.
