# Diario CV Torino

Diario personale per volontari della **Croce Verde di Torino** (Sede Via Tommaso Dorè, 4). Serve a tenere traccia di turni, postazioni, interventi 118, ore di tirocinio TPP, valutazioni dei tutor, tessere e dotazioni personali, lavorando sempre offline e senza account.

Esiste in due versioni che usano lo stesso formato di backup (`.json`) e si possono usare insieme:

- **App Android** (`app/`) — app nativa pensata per smartphone Android (testata su Samsung S21 e pronta per GrapheneOS).
- **Web App / PWA** (`pwa/`) — gira nel browser e si installa come app su **iPhone**, **PC Windows**, **macOS**, **Linux** e Android.

---

## 1. Panoramica e funzioni in comune

Tutto quello che riguarda l'operatività di turno è identico su Android e su Web App. I dati restano sempre sul dispositivo: non ci sono server, registrazioni, pubblicità o tracker.

> **Privacy e GDPR.** Diario CV è uno strumento personale non ufficiale. Non inserire mai nomi, cognomi, codici fiscali, indirizzi o targhe di pazienti: vanno registrati solo i codici anonimi di chiamata, patologia, dinamica e prestazione 118.

### Turnazione e orari ufficiali
- **Rotazione notturna a 9 squadre**: ciclo fisso di 1 notte di servizio e 8 di riposo (ancoraggio predefinito: Squadra 9 domenica 06/12/2026). La notte compare come unica guardia anche se a cavallo della mezzanotte.
- **Squadra del sabato**: servizio diurno settimanale ogni sabato (`07:00–20:00`, oppure `08:00–19:00` se festivo).
- **Festivi e supporti**: dal calendario si aggiungono con un tap guardie festive diurne, supporti ad altre squadre (`Sq. 1`–`Sq. 9` e `Sq. Sabato`) e assistenze sanitarie ad eventi.
- **Festività automatiche**: domeniche, festività nazionali italiane (incluse Pasqua e Pasquetta) e San Giovanni (24 giugno).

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

### Postazioni e mezzi
Sono già caricate le postazioni di Torino con tipologia mezzo (**MSB**, **MSA1 / India**, **MSA2 / Tango**, **Secondari**):

| Postazione | Tipo | Sede / Note |
| :---: | :---: | :--- |
| `003` | MSA1 | Sede CV TO (H24) |
| `007`, `011` | MSA2 | Sede CV TO (H24) |
| `055` | MSA2 | CTO (H24 distaccata) |
| `360` | MSB | Sede CV TO (estemporanea) |
| `400`, `410`, `430` | MSB | Sede CV TO (H24) |
| `Secondari` | Secondari | Trasporti interospedalieri (senza codici 118) |

Ogni guardia accetta una o più postazioni (senza duplicati), ciascuna con la propria spunta checklist mezzo.

### Le schermate principali
- **Onboarding (primo avvio)**: scelta rapida di nome (opzionale), qualifica (*Aggregato*, *TPP*, *Milite Soccorritore*, *Autista Soccorritore*) e squadra, oppure importazione immediata di un backup `.json`.
- **Home**:
  - *Fuori guardia*: card della prossima guardia (conto alla rovescia, data, orario e postazioni). Se c'è un'assistenza sanitaria programmata appare un carosello con la card viola dell'evento.
  - *In guardia*: tempo rimanente, pulsante rapido per aggiungere un intervento 118 (o un'uscita secondaria), riepilogo in diretta dei codici della notte e della postazione assegnata.
  - Sotto: accesso alla tabella codici 118, griglia annuale **Ultime guardie** (colorata per tipologia con tagli diagonali sui turni misti) e riquadri riepilogativi su Totale / Ultimo anno / Ultimo mese.
  - Con qualifica `TPP` compare in fondo la barra **Tirocinio TPP**, che apre la schermata dedicata.
- **Calendario**: vista mensile a celle colorate con gli stessi colori della Home, riepilogo separato per guardia, assistenza e squadra di turno del giorno, più creazione rapida di festivi, supporti e assistenze.
- **Scheda guardia e servizi**: cambio stato (`Presente` / `Assente` / `Programmata`), pillola discreta **Qualifica** per correggere il ruolo di una singola guardia, gestione postazioni, elenco servizi (emergenze 118 e trasporti secondari) con dettaglio espandibile a tendina ed esportazione rapida PNG/PDF.
- **Modulo intervento 118**: pensato per compilare velocemente a fine uscita. Nuovi interventi precompilati su `Verde`, località `K` (casa), classe `19` (altra patologia), dinamica `16` (soccorso a persona) e prestazione `66` (supporto psicologico). Se non cambiato a mano, il codice rientro segue quello di chiamata. Prestazioni e presidi avanzati compaiono solo su postazioni `MSA1`/`MSA2`.
- **Tabella codici e parametri 118**: ricerca offline con sinonimi comuni (es. *febbre*, *infarto*, *svenimento*) e tolleranza ai refusi. Include patologie (Tab. A e B), prestazioni Base (Tab. D), dinamiche e località (Tab. C) e scheda **Parametri vitali e scale** con selettore *Adulto / Pediatrico*.
- **Statistiche**: filtri *Totale*, *Anno* e *Mese*, conteggio guardie (un turno misto Base+Avanzata conta una sola volta come Avanzata), soli interventi 118 di emergenza, medie per guardia e grafico mensile a barre verticali.
- **Tessere**: archivio locale di tessera socio, DAE, BLSD, LUCAS, PHTLS-FR, patente e corsi, con scadenze e foto opzionale.
- **Equipaggiamento & DPI**: due schede collegate tra loro (**Checklist guardia** e **Manutenzione & DPI**). I capi predefiniti sono *Pantaloni*, *Gilet*, *Giacca* e *Pile*; a fine guardia puoi segnare automaticamente come *da lavare/controllare* i capi usati e resettare le spunte.

### Tirocinio Pratico Protetto (TPP 100h) e valutazioni
- **Regola di conteggio**: nel TPP entrano solo le guardie create con qualifica **`TPP`** (escluse assenze, assistenze e turni futuri o precedenti la data di inizio impostata). Le ore continuano a sommarsi anche oltre il minimo di `100h`. Quando passi a *Milite* o *Autista*, le nuove guardie non si aggiungono più al conteggio e la barra sparisce dalla Home, ma lo storico resta sempre consultabile da **Impostazioni → Storico Tirocinio TPP**.
- **Correzione manuale**: se ti sei dimenticato di cambiare qualifica prima di creare un turno, puoi correggerla direttamente dalla pillola *Qualifica* in testa alla scheda guardia.
- **Valutazione 4×4 (Allegato A 2026B)**: sulle guardie `TPP`, sotto la sezione *Servizi*, compare la scheda **Valutazione TPP** con le 4 aree ufficiali (*Valutazione del soggetto*, *Manovre di soccorso*, *Gestione del soccorso*, *Coordinamento con la squadra*) e i 4 criteri (*Competenza ed affidabilità*, *Autonomia*, *Puntualità*, *Relazionalità*), voti `I / A / B / O` e note tutor opzionali.
- **Inserimento manuale o scansione**: oltre alla compilazione a mano con un tap per casella, puoi fotografare o selezionare la scheda cartacea compilata. L'app evidenzia in giallo eventuali caselle incerte, mostra una griglia regolabile con 4 cursori (alto, basso, sinistra, destra) per centrarla bene e salva opzionalmente anche la foto sul dispositivo (non inclusa nel backup `.json`).

### Esportazioni e backup
- **Immagine PNG** (`1080px`, tema chiaro o scuro con anteprima): riepilogo compatto pronto da salvare o condividere.
- **Report PDF A4**: riepilogo operativo per periodo, scheda della singola guardia, oppure **Registro TPP** dedicato con ore su 100h, tabella guardie/servizi con codici andata e rientro e sezione **Riepilogo Valutazioni TPP** (media generale, distribuzione `O/B/A/I`, medie sulle 4 aree e matrice delle guardie valutate).
- **Backup JSON**: esporta e importa tutto il profilo (turni, postazioni, interventi, valutazioni TPP, impostazioni, metadati tessere, equipaggiamento/DPI). Le **foto** di tessere e schede TPP restano solo sul singolo dispositivo per motivi di spazio e privacy.

---

## 2. Le due versioni

| Funzione | App Android (`app/`) | Web App / PWA (`pwa/`) |
| :--- | :--- | :--- |
| Dove gira | Smartphone e tablet Android (8.0+) | iPhone, iPad, PC Windows, macOS, Linux, Android |
| Funzionamento offline | Completo (zero permessi di rete) | Completo dopo la prima apertura (Service Worker) |
| Notifiche pre-guardia e scadenze | Locali automatiche (`AlarmManager`) | Esportazione evento con allarme nel calendario (`.ics`) |
| Widget schermata Home | Sì, 4 layout responsive (`2×1` – `4×2+`) | Non disponibile sul browser |
| Scansione tessere | OCR offline ML Kit + colore HSV | Estrazione colore HSV da foto locale |
| Scansione scheda TPP | OCR data (`TURNO DEL:`) + lettura caselle OMR | Lettura caselle OMR su `<canvas>` + scelta guardia |
| Salvataggio e condivisione file | SAF + condivisione nativa Android | Web Share API (iOS/Android) + download diretto (PC) |
| Backup `.json` | Interoperabile 1:1 con Web App | Interoperabile 1:1 con Android |

### 2.1 Versione Android (`app/`)
Pensata per chi vuole un'app nativa leggera, senza Google Play Services e compatibile con **GrapheneOS** (nel `AndroidManifest.xml` non è nemmeno presente il permesso `INTERNET`).

- **Widget Home (`Prossima guardia 118`)**: si adatta automaticamente dal formato compatto `2×1` fino a `4×2+`, seguendo il tema chiaro/scuro del telefono e aprendo l'app al tocco.
- **Notifiche locali**: promemoria pre-guardia (`30 min`, `1h`, `2h`, `3h`) e avvisi scadenza tessere/brevetti (`7`, `14`, `30`, `60` giorni) gestiti in locale.
- **Installazione da GitHub (senza PC)**:
  1. Sul repository GitHub apri **Actions → Build Android APK** (se serve, avvialo con *Run workflow*).
  2. Scarica l'artifact **`Diario-CV-Torino-APK`** dall'ultima run con spunta verde.
  3. Estrai lo `.zip` e apri `app-debug.apk` per installarlo (alla prima volta Android chiede di consentire *Installa app sconosciute*).
  4. Gli aggiornamenti successivi si installano sopra la versione precedente senza perdere i dati.
- **Compilazione locale (Arch Linux senza Android Studio)**:
  - Setup iniziale (JDK 17, Android SDK CLI API 35, Gradle 8.9, `scrcpy`): `./setup-android-cli.sh`
  - Build + installazione + avvio + mirror: `./dev-run.sh` (opzioni utili: `--release` per build R8 veloce, `--wifi IP:PORTA`, `--stop-daemon`, `--clean`, `--no-scrcpy`, `--build-only`). Lo script sposta cache e output Gradle su SSD locale (`~/.cache/app_cv_gradle`) per evitare rallentamenti se il progetto sta su una cartella di rete.
- **Cambio telefono**: in *Impostazioni → Caricamento dati → Scarica profilo* salvi il `.json`; sul nuovo dispositivo lo ricarichi dall'Onboarding o dalle Impostazioni.

### 2.2 Versione Web App / PWA (`pwa/`)
Versione web installabile, usabile allo stesso modo su **iPhone** e su **PC Windows** (oltre che macOS e Linux), pubblicata automaticamente su GitHub Pages dal workflow `deploy-pwa.yml`.

- **Su iPhone (iOS Safari)**:
  1. Apri l'URL GitHub Pages in **Safari** (non da browser interni di altre app).
  2. Tocca **Condividi → Aggiungi alla schermata Home**.
  3. Avvia sempre l'app dalla nuova icona: si apre a schermo intero senza barra di Safari e continua a funzionare anche in modalità aereo.
- **Su PC Windows (e macOS / Linux)**:
  1. Apri l'URL in **Chrome** o **Edge** (o Safari su Mac).
  2. Puoi usarla direttamente nella scheda del browser oppure cliccare l'icona di installazione nella barra indirizzi per averla come app in finestra dedicata.
  3. L'interfaccia resta leggibile in qualsiasi formato finestra (senza blocco verticale), con contrasto corretto anche nei menu a tendina in modalità scura.
- **Aggiornamenti sicuri**: il Service Worker scarica le nuove versioni in background e le applica solo quando ti trovi sulle schermate principali senza moduli o finestre aperte (mai mentre stai compilando un intervento, una guardia, una tessera o la scheda TPP).
- **Backup consigliato**: i dati vivono in **IndexedDB** del browser. L'app richiede lo storage persistente e ricorda ogni 30 giorni (o 10 nuove guardie) di salvare una copia `.json` su iCloud Drive, OneDrive o disco locale — comodissimo anche per passare rapidamente i dati dal telefono al PC per consultare statistiche o stampare il Registro TPP.
- **Promemoria calendario (`.ics`)**: non essendoci `AlarmManager` sul web, puoi generare un file `.ics` con allarme già configurato da Home, Scheda Guardia e Tessere.

---

## 3. Dettagli tecnici

### 3.1 Stack e architetture
- **Android**: Kotlin `2.0.21`, AGP `8.7.2`, KSP `2.0.21-1.0.27`, JVM `17`, `minSdk 26`, `compileSdk`/`targetSdk 35`, Jetpack Compose BOM `2024.10.01` (Material 3, Navigation Compose `2.8.3`, `HorizontalPager`), Room `2.6.1` (**schema v7** con `MIGRATION_6_7` non distruttiva per `tppEvaluationJson` e `tppSheetPhotoPath`), `kotlinx-serialization-json 1.7.3`, ML Kit `text-recognition 16.0.1` bundled. Release ottimizzata con R8 (`isMinifyEnabled`, `isShrinkResources`), ABI `arm64-v8a` / `armeabi-v7a`, lingue `it`/`en`.
- **Web / PWA**: Vite `6`, React `18`, TypeScript strict, Tailwind CSS v4, Dexie `4` (IndexedDB), `lucide-react`, `jsPDF` (caricato su richiesta e separato in chunk dedicato) e `vite-plugin-pwa` (Workbox `generateSW`, `registerType: 'prompt'`, `base: './'`, routing hash). Build suddivisa in chunk vendor (`vendor-react`, `vendor-dexie`, `vendor-icons`) per mantenere leggero il bundle principale.

### 3.2 Struttura del progetto

```text
App_cv/
├── .github/workflows/
│   ├── build-apk.yml          # CI APK Android (ignora pwa/** e docs)
│   └── deploy-pwa.yml         # CI build e deploy PWA su GitHub Pages
├── app/src/main/
│   ├── AndroidManifest.xml    # Zero permessi di rete
│   ├── res/                   # Icona adattiva, layout widget, FileProvider (wallet_photos, tpp_sheets, exports)
│   └── java/it/cvto/diario/
│       ├── data/catalog/      # Postazioni, presidi, codici 118 (Tab. A–D), CodiciSearchEngine, VitalSignsCatalog
│       ├── data/db/           # Room v7 (Entities, CvDao, CvDatabase + MIGRATION_6_7)
│       ├── data/schedule/     # Turnazione 9 squadre + sabato, festivi, NextShiftResolver
│       ├── data/tpp/          # Modello, codec JSON e statistiche valutazione TPP 4×4
│       ├── data/ocr/          # WalletCardOcrParser (tessere) e TppSheetScanner (OCR+OMR Allegato A)
│       ├── data/gear/         # Store checklist guardia e manutenzione DPI
│       ├── data/export/       # WrappedPngRenderer, ReportPdfRenderer (incluso Registro TPP), SAF/FileProvider
│       ├── data/backup/       # BackupManager JSON v2/v3
│       ├── notifications/     # AlarmManager locale per guardie e scadenze tessere
│       ├── widget/            # NextShiftWidgetProvider
│       ├── ui/components/     # Componenti comuni, ContributionGrid, ExportReportDialog, TppEvaluationComponents
│       ├── ui/screens/        # Onboarding, Home, Calendario, Statistiche, Tpp, Tessere, GearTracker, ShiftDetail, InterventionForm, Settings, Info, CodiciReference
│       └── ui/viewmodel/      # DiarioViewModel
├── pwa/
│   ├── vite.config.ts         # Config Vite, chunking vendor e Workbox
│   └── src/
│       ├── data/              # Porting TS di cataloghi, turnazione, stats, TPP, scanner OMR, Dexie, backup JSON, export PNG/PDF/.ics
│       ├── hooks/             # useLiveClock, useModalLock
│       └── ui/                # Schermate e componenti React con transizioni CSS GPU
├── setup-android-cli.sh       # Setup locale Arch Linux
├── dev-run.sh                 # Loop rapido build/install/scrcpy
├── Codici118CVTO.pdf          # Riferimento ufficiale codici 118
├── LICENSE                    # Licenza GNU AGPLv3 (AGPL-3.0-or-later)
└── DOCUMENTAZIONE.md
```

### 3.3 Cataloghi integrati
- **Codici 118** (da `Codici118CVTO.pdf` + EMUR Piemonte):
  - **Tab. A**: 17 classi di patologia presunta (`01`–`20`).
  - **Tab. B**: 84 patologie riscontrate (`001`–`201`, comprese fasce orarie `024.x` / `026.x`).
  - **Tab. C**: dinamiche riscontrate (fino a 2 per intervento) e 7 codici località (`S`, `P`, `Y`, `K`, `L`, `Q`, `Z`).
  - **Tab. D**: 62 prestazioni totali (27 Base visibili sempre + 35 Avanzata visibili solo su `MSA1`/`MSA2`).
  - **Motore di ricerca (`CodiciSearchEngine`)**: normalizzazione accenti, dizionario sinonimi clinici italiani, stemming leggero e distanza Damerau-Levenshtein per refusi.
- **Presidi precaricati**:
  - *Base (immobilizzazione/trasporto)*: telo portaferiti, barella, barella a cucchiaio, sedia portantina, tavola spinale, KED, collari cervicali, steccobende a depressione, Pedimate.
  - *Base (vie aeree/O₂/DAE)*: ossigeno, aspiratore portatile, Ambu, DAE.
  - *Avanzata (`MSA1`/`MSA2`)*: monitoraggio base LP15, monitoraggio 12 derivazioni LP15, deflussaggio, Lucas, controllo glicemia.
- **Parametri vitali e scale (`VitalSignsCatalog`)**: `PSNI`, `FC`, `SpO₂`, `FR`, `TC`, `GLIC`, refill capillare, `EtCO₂`, `AVPU/GCS`, `PERRLA`, dolore `NRS/FLACC/Wong-Baker`, `Cincinnati/FAST`, regola del 9 ustioni, peso stimato pediatrico.

### 3.4 Come funziona lo scanner TPP (OCR + OMR)
Poiché sul modulo **Allegato A 2026B** le lettere `I A B O` sono già stampate in tutte e 64 le caselle, un OCR puro non basta per capire quale casella è stata barrata. Lo scanner combina quindi:
- **Localizzazione griglia**: su Android ML Kit cerca le etichette di riga/colonna e `LEGENDA` e aggancia i bordi sulle righe scure della tabella; in mancanza di ancore (e su Web App) usa la proiezione delle linee orizzontali/verticali con fallback geometrico.
- **Lettura caselle (OMR)**: calcola un riferimento locale del bianco carta per ogni gruppo di 4 caselle, misura la cromia dell'inchiostro (penna blu/rossa/verde), l'annerimento nell'**anello esterno** (dove cerchi, croci e spunte passano mentre la lettera stampata non arriva) e la densità totale sottraendo il peso base di ciascuna lettera (`I`, `A`, `B`, `O`).
- **Abbinamento guardia (Android)**: ML Kit estrae la data vicina a `TURNO DEL:` / `DATA` e propone la guardia TPP corrispondente (con tolleranza ±1 giorno per le notturne).
- **Prestazioni**: su Android i pixel della bitmap vengono estratti una sola volta in `IntArray`, e lo spostamento dei cursori di allineamento rilavora l'immagine già in memoria con debounce; sulla Web App l'overlay usa un `<svg>` leggero sopra l'immagine senza ridisegnare il `<canvas>` ad ogni movimento.
- **Conservazione foto**: le foto salvate stanno in `filesDir/tpp_sheets/` su Android e come JPEG compresso (`<= 1200px`) in IndexedDB sulla Web App; vengono rimosse automaticamente se elimini la guardia o sostituisci la foto, e non entrano mai nel backup JSON.

### 3.5 Formato backup JSON e verifiche locali
- Schema **v3** (retrocompatibile in import con **v2**), con sanitizzazione identica su Android e Web App (limite 25 MB, validazione date ISO e orari `HH:mm`, pulizia campi clinici sui trasporti secondari, sanitizzazione voti `I/A/B/O` e note `<= 500` caratteri in `ShiftBackup.tppEvaluation`).
- Prima di un push su `pwa/`, verificare con:
  ```bash
  cd pwa
  npm run typecheck && npm run build
  ```
- Su Android, mantenere il rispetto delle convenzioni Compose del repository (`ScreenContainer`, `CvCompactTopBar`, selezioni attive in `CvGreenSelected` `#047857`, API stabili Compose BOM `2024.10.01`).

---

## 4. Licenza

Copyright (C) 2026 anodorea.

Questo progetto è distribuito con licenza **GNU Affero General Public License v3.0** (`AGPL-3.0-or-later`): vedi il file [LICENSE](file:///home/anodo/Progetti/App_cv/LICENSE). Sia l'app Android sia la Web App / PWA devono rimanere open source con la stessa licenza anche in caso di modifiche ridistribuite o messe online su un server.
