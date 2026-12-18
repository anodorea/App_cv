# Diario CV Torino — App Android Soccorritore

Documentazione funzionale, tecnica e guida operativa per l'applicazione Android personale dedicata al servizio volontario presso la **Croce Verde di Torino** (Sede Via Tommaso Dorè, 4).

---

## 1. Panoramica e Target Dispositivi

- **Dispositivi target**: attualmente **Samsung Galaxy S21**, con futura migrazione su **Google Pixel 11 Pro con GrapheneOS**.
- **Design Privacy & GrapheneOS-ready**:
  - **100% offline-first**: tutti i dati restano nel database locale del telefono (`Room` / SQLite).
  - **Zero Google Play Services**, zero Firebase, zero tracker, zero SDK proprietari.
  - **Nessun permesso di rete** (`INTERNET` non è nemmeno presente nel `AndroidManifest.xml`; sono dichiarati solo i permessi opzionali `POST_NOTIFICATIONS` e `RECEIVE_BOOT_COMPLETED` per i promemoria locali pre-guardia).
  - **Backup e cambio telefono in 1 minuto**: esportazione e importazione completa in file `.json` tramite il selettore di sistema Android (Storage Access Framework, senza bisogno di permessi invasivi).
  - **Build ottimizzata e leggera**: filtro ABI (`arm64-v8a`, `armeabi-v7a`) e lingue (`it`, `en`), reindirizzamento locale su SSD di build/cache Gradle in `dev-run.sh` (per evitare rallentamenti I/O su share di rete CIFS/SMB), heap JVM dedicato (`-Xmx3072m`) e regole R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) pronte per la release.

---

## 2. Turnazione a 9 Squadre + Squadra del Sabato e Orari Ufficiali CV Torino

### 2.1 Regola della turnazione notturna e del sabato
- Le guardie notturne seguono un **ciclo fisso ogni 9 giorni**:
  - **1 notte di guardia**
  - **8 notti di riposo**
  - *(Nota: Google Calendar mostra la singola notte divisa su due righe giornaliere, sera + mattina successiva, ma il servizio è una sola guardia ogni 9 giorni.)*
- **Data di ancoraggio predefinita**: **06 dicembre 2026** per la **Squadra 9** (notturna ogni 9 giorni: Squadra 9 dom `06/12/2026`, Squadra 1 lun `07/12/2026`, ..., Squadra 8 lun `14/12/2026`).
- **Squadra del sabato** (diurna settimanale): svolge la guardia in giornata **ogni sabato** (`07:00–20:00`, oppure `08:00–19:00` se festivo).
- In **Impostazioni** si seleziona direttamente la propria squadra (`Squadra 1` – `Squadra 9` oppure `Squadra del sabato`) aggiornando subito calendario, widget e prossima guardia.
- **Guardie festive e supporti**: gestite fuori dalla rotazione fissa; dal **Calendario** si aggiungono con un tap sia le **Guardie festive diurne (`08:00–19:00`)** sia eventuali turni di **Supporto altra squadra** (`Sq. 1`–`Sq. 9` e `Sq. Sabato`).

### 2.2 Orari ufficiali di guardia (Sede Via Tommaso Dorè, 4)

| Tipologia guardia | Condizione | Inizio | Termine | Durata |
| :--- | :--- | :---: | :---: | :---: |
| **Notturna** | Giorni feriali (giorno successivo feriale) | `20:00` | `06:00` | 10h |
| **Notturna** | Giorni feriali (giorno successivo festivo) | `20:00` | `08:00` | 12h |
| **Notturna** | Venerdì notte | `20:00` | `07:00` | 11h |
| **Notturna** | Giorni festivi (giorno successivo feriale) | `19:00` | `06:00` | 11h |
| **Notturna** | Giorni festivi (giorno successivo sabato) | `19:00` | `07:00` | 12h |
| **Notturna** | Giorni festivi (giorno successivo festivo) | `19:00` | `08:00` | 13h |
| **Festiva diurna** | Domenica o altra festività | `08:00` | `19:00` | 11h |
| **Diurna (Sabato)** | Ogni sabato (Squadra del sabato; `08:00–19:00` se festivo) | `07:00` | `20:00` | 13h |

- L'app calcola automaticamente domeniche, festività nazionali italiane (incluse Pasqua e Lunedì dell'Angelo) e **San Giovanni (24 giugno, patrono di Torino)**, mostrando l'orario ufficiale del turno in modo pulito nella card principale e in sola lettura nel riepilogo guardia.

---

## 3. Postazioni Torino Precaricate e Tipologie Mezzo

### Legenda 118 Torino
- **MSB**: Mezzo di Soccorso di Base (almeno 2 soccorritori abilitati 118)
- **MSA1 (*India*)**: Mezzo di Soccorso Avanzato (almeno 2 soccorritori abilitati 118 + 1 sanitario/infermiere)
- **MSA2 (*Tango*)**: Mezzo di Soccorso Avanzato (2 soccorritori 118 + 1 medico *Mike* + 1 infermiere *India*)
- **Secondari**: Trasporti programmati da ospedale ad ospedale (colore verde `#52A869`), con semplice aggiunta di **+ Aggiungi uscita** senza necessità di codici colore, patologie o presidi 118.
- Centrale Operativa 118 Torino: **Tango Zero**

### Elenco postazioni integrate

| Postazione | Tipo | Ubicazione | Note |
| :---: | :---: | :--- | :--- |
| **003** | `MSA1` | Sede CV TO | H24 |
| **007** | `MSA2` | Sede CV TO | H24 |
| **011** | `MSA2` | Sede CV TO | H24 |
| **055** | `MSA2` | CTO | H24 (distaccata) |
| **360** | `MSB` | Sede CV TO | Estemporanea |
| **400** | `MSB` | Sede CV TO | H24 |
| **410** | `MSB` | Sede CV TO | H24 |
| **430** | `MSB` | Sede CV TO | H24 |
| **Secondari** | `SECONDARI` | Trasporti interospedalieri | Ospedale ↔ Ospedale |

Ogni guardia supporta **1 o più postazioni** selezionabili con 1 tap da menu a tendina (senza duplicati nello stesso turno) e con spunta **Checklist mezzo fatta** per gestire eventuali cambi di postazione o di mezzo durante la stessa notte.

---

## 4. Codici Scheda Intervento 118 (da `Codici118CVTO.pdf`)

Tutte e quattro le tabelle ufficiali del documento [Codici118CVTO.pdf](file:///mnt/servermeow/Progetti/App_cv/Codici118CVTO.pdf) sono precaricate e ricercabili direttamente nel modulo intervento:

1. **A) Classe patologia presunta (`01` – `20`)**: codice evento e valutazione arrivo (17 classi: *Traumatica*, *Cardiocircolatoria*, *Respiratoria*, *Neurologica*, *Psichiatrica*, *Neoplastica*, *Intossicazione*, *Metabolica*, *Gastroenterologica*, *Urologica*, *Oculistica*, *Otorinolaringoiatrica*, *Dermatologica*, *Ostetrico-ginecologica*, *Infettiva*, *Altra patologia*, *Patologia non identificata*).
2. **B) Patologia riscontrata (`001` – `201`)**: tutte le 84 sottocategorie ufficiali (incluse fasce temporali `024.1`–`024.3` e `026.1`–`026.3`), filtrabili per classe selezionata o ricercabili su tutto l'elenco.
3. **C) Dinamica riscontrata (`01` – `20`)**: fino a **2 dinamiche** selezionabili per intervento (es. *06 incidente auto*, *13 precipitato < 3 mt*, *16 soccorso a persona*).
4. **D) Codici prestazioni per il sistema 118 (Base + EMUR Piemonte Avanzata)**: elenco completo di **62 prestazioni** (le 26 voci Base `03`–`73` di `Codici118CVTO.pdf` + `EM93.59.2` materassino a depressione + 35 prestazioni ufficiali Avanzata EMUR Regione Piemonte come `EM93.90` CPAP, `EM96.02` IOT, `EM99.18` accesso venoso periferico, `EM99.29.1` intraosseo, `EM89.65.4` capnometria, `EM99.62` terapie elettriche, ecc.), **filtrate automaticamente** in base alla postazione (su **Base** mostra solo le 27 prestazioni Base; su **MSA** mostra tutte e 62).
- **Tabella Codici & Prestazioni 118** e modulo intervento usano `CodiciSearchEngine` (ricerca 100% offline con normalizzazione accenti/punteggiatura, dizionario sinonimi clinici italiani — es. *febbre* → *stato febbrile*, *svenimento* → *perdita di coscienza*, *infarto* → *sindrome coronarica acuta*, *sangue dal naso* → *epistassi* — frasi multi-parola, stemming leggero, tolleranza errori di battitura Damerau-Levenshtein e ordinamento per rilevanza).
- **Chiamata, Rientro e Località**:
  - Riga **Chiamata**: bottoni `B`, `V`, `G`, `R` + pulsante codice `Tab. A` in fondo.
  - Riga **Rientro**: bottoni `B`, `V`, `G`, `R`, **N** (**Nero**) + pulsante codice `Tab. B` in fondo (rimossi *Rifiuto* / *A vuoto*, orario e ospedale).
  - Riga **Località (luogo intervento)**: selezione rapida con i 7 codici ufficiali `S` (*Sierra — strada*), `P` (*Papa — luogo/esercizio pubblico*), `Y` (*Yankee — impianto sportivo*), `K` (*Kilo — casa*), `L` (*Lima — lavoro*), `Q` (*Quebec — scuola*), `Z` (*Zulu — altro luogo*).
  - **Predefiniti rapidi nuovo intervento**: gravità **Verde**, località **K (Kilo — casa)**, classe patologia presunta **19 (Altra patologia)**, dinamica riscontrata **16 (soccorso a persona)** e prestazione **66 (Supporto psicologico al paziente)** già preselezionati (su **Android** e **iPhone PWA**).

---

## 5. Catalogo Presidi Precaricati

### Base — Immobilizzazione e Trasporto
- Telo portaferiti a sei maniglie (coltrino)
- Barella
- Barella atraumatica a cucchiaio (con 3 cinghie di sicurezza)
- Sedia portantina pieghevole
- Tavola spinale (con ragno, cuscini fermatesta e fionde)
- Estricatore per traumatizzati (KED)
- Set di collari cervicali (varie misure)
- Steccobende a depressione (tre misure e pompa)
- Pedimate

### Base — Vie Aeree, Ossigeno e DAE
- Impianto / bombole di ossigeno (fisse e portatili)
- Aspiratore portatile a batteria
- Ambu
- DAE (Defibrillatore Semiautomatico Esterno)

### Avanzata (`MSA1` / `MSA2`) — solo azioni di competenza del soccorritore
- Monitoraggio base LP15
- Monitoraggio 12 derivazioni LP15
- Deflussaggio
- Lucas
- Controllo glicemia

*(Su postazione **Base** l'app mostra solo i presidi Base; su postazione **MSA** mostra sia quelli Base che questi 5 presidi Avanzata. Altre manovre sanitarie, es. intubazione, restano annotabili nelle **Prestazioni 118**.)*

---

## 6. Schermate Principali, Navigazione e Design

- **Configurazione iniziale (Onboarding al primo avvio)**:
  - Solo al primo avvio su una nuova installazione compare la schermata di benvenuto per impostare **Nome (opzionale)**, **Qualifica / Ruolo** (*Aggregato*, *TPP*, *Milite*, *Autista*) e **Squadra (`1–9` / `Squadra del sabato`)** oppure caricare subito un file di configurazione (`.json`). A ogni apertura successiva l'app entra direttamente in **Home**.
- **Navigazione, barra inferiore e transizioni**:
  - I 3 tab principali (**Home**, **Calendario**, **Statistiche**) scorrono in modo continuo tramite `HorizontalPager` con barra inferiore compatta integrata (`CvBottomBar`) sullo stesso sfondo dell'app; le schermate interne usano barra superiore compatta (`CvCompactTopBar`), tab verdi arrotondati (`CvSegmentedTabs` in `#047857`) e transizioni `FastOutSlowInEasing`, oltre al crossfade GPU via snapshot (`GraphicsLayer`) per il passaggio **Chiaro ↔ Scuro** (con contrasto icone barre di sistema sincronizzato via `WindowCompat`) e all'icona app adattiva **Croce Verde Torino**.
- **Home**:
  - Header in **modalità scura predefinita**: in alto **Croce Verde Torino** in verde, sotto **Ciao** (eventualmente seguito dal proprio nome se impostato nelle **Impostazioni**), switch rapido animato **Modalità Scura / Chiara** e accesso alle **Impostazioni**.
  - Card principale cliccabile sull'intera superficie e layout dinamico:
    - **Fuori guardia**: card **PROSSIMA GUARDIA** (conto alla rovescia, data, tipologia, orario ufficiale, postazioni e pulsante *"Apri e segna postazione"* solo quando la postazione non è ancora segnata), griglia **Ultime guardie** e riepilogo **Basi vs Avanzate** / **Interventi 118** calcolati sul **Periodo riepilogo Home** selezionato nelle **Impostazioni** (`Totale` di default, `Ultimo anno` o `Ultimo mese`). Se è presente un'assistenza sanitaria programmata o in corso, la card principale diventa un **carosello orizzontale** (`HorizontalPager`) con **indicatore a punti** stile Instagram tra la card verde **PROSSIMA GUARDIA** e la card viola **PROSSIMA ASSISTENZA** (nome evento, data, orari, luogo opzionale e postazione, cliccabile per aprire il dettaglio assistenza); senza assistenze programmate compare solo la card della guardia senza indicatori. La griglia **Ultime guardie** mostra fino a **4 righe da 15** (ultime 60 voci) partendo dalla prima guardia segnata nel periodo (nessun quadrato grigio fittizio precedente), includendo i quadrati **viola Assistenza** e sdoppiando in **Assistenza + Guardia** quando nella stessa giornata si svolgono sia assistenza che servizi di guardia.
    - **IN GUARDIA**: card cliccabile con ore/minuti rimanenti, orario di fine e scorciatoia primaria **+ Aggiungi intervento** (o **+ Aggiungi uscita** su Secondari, senza pulsante *Apri guardia* ridondante); subito sotto compaiono i due riquadri allineati in diretta (**Interventi** con badge R/G/V/B filtrati ai soli codici `> 0` e **Postazione** con codice e badge mezzo ingranditi), seguiti da **Tabella Codici & Prestazioni 118** e dal riepilogo Home (**Ultime guardie**, **Basi vs Avanzate**, **Interventi 118**) riferito al periodo configurato.
  - Tile di accesso rapido **Tabella Codici & Prestazioni 118**: barra di ricerca intelligente offline (`CodiciSearchEngine` con sinonimi medici 118, tolleranza battitura e ordinamento per rilevanza) e tab segmentati in verde per **Patologie** (toccando una singola patologia si apre a tendina l'elenco delle **prestazioni correlate solo Base**), **Prestazioni** (elenco filtrato alle **sole prestazioni Base**), **Dinamiche** (dinamiche Tab. C e località 118) e **Parametri** (`VitalSignsCatalog`, suddivisi in **Parametri vitali** `PSNI`, `FC`, `SpO₂`, `FR`, `TC`, `GLIC`, `Refill capillare`, `EtCO₂` e **Scale e valutazioni rapide** `AVPU/GCS`, `Pupille PERRLA`, `Dolore NRS/FLACC/Wong-Baker`, `Cincinnati/FAST`, `Regola del 9 ustioni`, `Peso stimato pediatrico`, con selettore **Adulto / Pediatrico**).
  - **Barra progresso TPP in fondo alla Home** (visibile solo con qualifica `TPP`): tile largo cliccabile con ore totali su minimo `100h`, guardie conteggiate ed eventuale eccedenza (`Minimo 100h superato (+...)`), poiché il contatore continua a sommare anche oltre le 100h finché non si cambia qualifica (es. *Milite Soccorritore*).
- **Calendario**:
  - Vista mensile a cubetti con **tutti i giorni del mese**, dove i giorni di guardia riempiono l'intera casella con gli stessi identici colori e tagli diagonali della Home, sfondo grigino neutro per le guardie future (distinto dal verde dei Secondari) e **indicatore della giornata odierna** (sfondo neutro distinto + pallino centrato in basso).
  - Nel riepilogo del giorno selezionato ogni elemento (**Guardia**, **Assistenza sanitaria** e **Turnazione**) è racchiuso in un mini-riquadro separato con bordo e badge dedicati; nei giorni normali senza turni personali viene mostrata la **squadra in turno** quel giorno (e al sabato anche la Squadra del sabato). Pulsanti rapidi su ogni data per aggiungere **+ Festivo**, **+ Supporto squadra** (`Sq. 1`–`Sq. 9` e `Sq. Sabato`) e **+ Assistenza sanitaria (evento)** in colore **violetto** (campo Evento, Luogo opzionale + postazione `MSA`, `MSB`, `PMA`, `SAP`, separata dalle statistiche 118), oltre a **Rimuovi assenza**.
- **Scheda Guardia e Servizi**:
  - Menu a tendina compatto in testa alla scheda per selezionare lo stato (`Presente` / `Assente` sulle guardie passate o già terminate; `Programmata` / `Presente` / `Assente` su quelle in corso o future), orario ufficiale mostrato in sola lettura (`Orario: ...`), pulsante di esportazione rapida (**PNG / PDF**) e pulsante rosso di eliminazione guardia in alto a destra.
  - Sezione **Postazioni** con aggiunta 1-tap filtrata automaticamente per impedire duplicati e toggle checklist sul singolo mezzo.
  - Sezione **Servizi** con pulsanti allineati su riga singola (**+ Secondario** e **+ 118** evidenziato in verde smeraldo, oppure il solo **+ Secondario** se in turno solo Secondari, senza pulsanti duplicati).
  - Nel riepilogo intervento 118 compaiono direttamente i riquadri colorati con codice e lettera località (es. `02K → 024K`); toccando la riga si espande **a tendina** il dettaglio completo con animazione fluida dell'icona e i pulsanti **Modifica** ed **Elimina**.
  - Nel modulo intervento, località predefinita `K`, chiamata predefinita `Verde`, patologia presunta predefinita `19 Altra patologia`, dinamica riscontrata predefinita `16 soccorso a persona` e prestazione `66 Supporto psicologico`; se non modificato manualmente, il **Rientro** copia automaticamente codice e colore della **Chiamata**; prestazioni e presidi selezionati salgono automaticamente in cima all'elenco. Su postazione MSB i codici avanzati non vengono salvati.
- **Statistiche**:
  - Selettore temporale a segmenti verdi **Totale** / **Anno** / **Mese** (con frecce per scorrere anni e mesi) e riquadri numerici dedicati per **Guardie** e **Interventi** (le statistiche sugli interventi 118 considerano **solo le emergenze**, escludendo trasporti Secondari e Assistenze ad eventi).
  - Nel conteggio **Avanzate vs Basi**, un turno misto Base+Avanzata viene contato una sola volta come Avanzata per garantire piena coerenza tra Home e Statistiche.
  - Sezione **Interventi per guardia** in fondo alla schermata: su **Totale** e **Anno** mostra la **media interventi per guardia** (generale, Base e Avanzata); su **Mese** mostra un **grafico a barre verticali** per ogni singola guardia del mese, colorato in base alla postazione e alto in proporzione al numero di interventi.
  - **Esportazione offline PNG e PDF** (da **Statistiche**, **Scheda Guardia** e **Profilo → TPP 100h**):
    - **Scheda grafica PNG** (`WrappedPngRenderer`, larghezza `1080px` e altezza dinamica compatta, tema scuro/chiaro selezionabile con anteprima dal vivo, senza loghi né diciture istituzionali non ufficiali): riepilogo essenziale senza ripetizioni con durata/guardie, ore di servizio, ripartizione Basi/Avanzate/Secondari e blocco unificato **Interventi 118** + codici chiamata/rientro (più avanzamento **TPP 100h** se in qualifica `TPP`, senza brevetti né scadenze tessere), salvabile via SAF o condivisibile offline via `FileProvider`.
    - **Report PDF A4 multi-pagina** (`ReportPdfRenderer`, senza loghi né intestazioni non ufficiali): riepilogo operativo, codici 118/presidi/prestazioni, eventuale avanzamento **TPP 100h** (solo se in qualifica `TPP`, senza brevetti né scadenze tessere) ed elenco cronologico turni/ore (oppure riepilogo essenziale della singola guardia e interventi anonimi 118). Dal tracker **TPP 100h** (`Profilo → Esporta PDF`) genera il **Registro TPP** dedicato con intestazione essenziale (nome, squadra, data inizio), riepilogo a 2 riquadri (**Ore** su 100h continuando a contare anche oltre il minimo finché si resta in TPP e **Guardie** conteggiate, escluse assenze/assistenze/turni futuri o precedenti la data di inizio senza vincolo di anno solare) e tabella strutturata **Data & Turno • Orario • Ore • Postazione • Andata • Rientro** per ogni servizio registrato; salvabile via SAF o condivisibile via `FileProvider`.
- **Impostazioni, Strumenti e Tessere**:
  - 8 aree essenziali in Impostazioni: **Profilo** (monogramma, Nome opzionale, menu a tendina **Squadra 1–9** / **Squadra del sabato** e **Qualifica / Ruolo**: *Aggregato*, *TPP — Tirocinio Pratico Protetto* con barra progresso **100 ore** calcolata sulle guardie + eventuali ore pregresse e data di inizio ed esportazione diretta PDF tirocinio/PNG, *Milite Soccorritore*, *Autista Soccorritore*), **Tessere** (stile base manuale oppure **scansione OCR offline** con ML Kit bundled, riconoscimento colore migliorato in spazio HSV con esclusione sfondo ai bordi, 6 colori rapidi, categorie incluse **Brevetto LUCAS** e **Brevetto PHTLS-FR** e modifica/eliminazione diretta), **Strumenti → Equipaggiamento & DPI** (schermata dedicata a due tab collegati tra loro, con predefiniti iniziali limitati ai soli 4 capi della divisa *Pantaloni*, *Gilet*, *Giacca* e *Pile*: **Checklist guardia** personalizzabile con badge di stato in tempo reale delle dotazioni collegate e dialogo di fine guardia per segnare automaticamente come *da lavare / controllare* i capi usati prima di azzerare le spunte, e **Manutenzione & DPI** per tracciare *Lavaggi*, *Sanificazioni* e *Controlli* con soglie verde/giallo/rosso, ordinamento prioritario dei capi da manutenere, data ultimo intervento e collegamento bidirezionale con la checklist), **Modalità** (intero tile cliccabile per ciclare `Default: Scuro` → `Default: Chiaro` → `Default: Sistema`, sincronizzato col sistema Android), **Periodo riepilogo Home** (tab segmentati `Totale` / `Ultimo anno` / `Ultimo mese` per i widget della Home), **Notifiche** (card unificata con **Notifiche pre-guardia** `30 min`/`1h`/`2h`/`3h` e **Scadenza brevetti e tessere** `7`/`14`/`30`/`60 giorni` tramite `AlarmManager` 100% locale), **Caricamento dati** (pulsanti testuali **Scarica profilo** e **Carica profilo** in `.json`, inclusi preferenze notifiche, periodo Home, ruolo, contatore TPP ed equipaggiamento/DPI) e **Info, Privacy e Note Legali** (disclaimer non ufficiale, conformità GDPR e funzionamento 100% offline).
- **Widget Schermata Home Android (`Prossima guardia 118`)**:
  - Widget nativo responsive (`NextShiftWidgetProvider`) compatibile con tema chiaro/scuro di sistema e ridimensionabile liberamente da **2×1** fino a **4×2+** grazie a 4 layout dinamici (`widget_next_shift_compact`, `widget_next_shift_wide`, `widget_next_shift_square`, `widget_next_shift`): compatto su **2×1** (badge + orario + data/postazione o conto alla rovescia), orizzontale su **3×1 / 4×1**, quadrato su **2×2** ed esteso su **3×2 / 4×2+** (con tipologia completa, postazioni o conteggio interventi/uscite in diretta, senza la dicitura del numero squadra né la durata in ore del turno); un tocco apre subito l'app.

---

## 7. Struttura del Progetto

```text
App_cv/
├── .github/workflows/
│   ├── build-apk.yml                 # Compilazione automatica APK Android su GitHub (ignora pwa/ e docs)
│   └── deploy-pwa.yml                # Build e deploy automatico PWA su GitHub Pages
├── pwa/                              # Web App offline-first iOS/iPhone (Vite + React + TS + Tailwind + Dexie + Workbox)
│   ├── public/                       # Icone CVTO + apple-touch-icon.png (180×180)
│   └── src/
│       ├── data/                     # Cataloghi 118, CodiciSearchEngine, Turnazione, GearTracker, IndexedDB, Backup JSON, Export PNG/PDF/.ics, HSV
│       ├── hooks/                    # useLiveClock (tick + document visibilitychange), useModalLock (scroll-lock + Escape)
│       └── ui/                       # Schermate e componenti iOS-like + IosInstallBanner + BackupReminderBanner
├── gradle/libs.versions.toml         # Versioni librerie Android (Compose, Room, ecc.)
├── app/src/main/
│   ├── AndroidManifest.xml           # Offline-first: ZERO permessi di rete
│   ├── res/                          # Icona adattiva Croce Verde Torino, 4 layout widget responsive XML/colori, icona notifica, FileProvider
│   └── java/it/cvto/diario/
│       ├── data/catalog/             # Postazioni, Presidi, Codici 118 (Tab. A-D), Motore ricerca offline (CodiciSearchEngine), Parametri vitali & Scale (VitalSignsCatalog)
│       ├── data/export/              # Export offline PNG (Wrapped) e PDF A4 + helper SAF/FileProvider
│       ├── data/gear/                # Modelli e store JSON checklist guardia + lavaggi DPI
│       ├── data/schedule/            # Motore rotazione 9 squadre + festivi + NextShiftResolver
│       ├── data/db/                  # Database SQLite locale (Room)
│       ├── data/backup/              # Export/Import JSON per cambio telefono
│       ├── notifications/            # Promemoria locali pre-guardia e scadenza brevetti (ShiftReminderManager, WalletExpiryReminderManager, Receiver)
│       ├── widget/                   # Widget Home Android (NextShiftWidgetProvider)
│       ├── ui/components/            # Griglia annuale, selettori codici, CvStyleComponents
│       ├── ui/screens/               # Onboarding, Home, Calendario, Statistiche, Tessere, Equipaggiamento & DPI, Guardia, Intervento, Impostazioni, Info
│       └── ui/viewmodel/             # Stato reattivo e azioni app
├── gradle.properties                 # JVM args (-Xmx3072m), workers.max=4 e ksp.incremental=false
├── setup-android-cli.sh              # Setup una tantum su Arch Linux (JDK 17, SDK CLI, Gradle 8.9, scrcpy)
├── dev-run.sh                        # Loop 1 comando: build locale + adb install + avvio + scrcpy
├── Codici118CVTO.pdf                 # Tabella ufficiale codici 118 di riferimento
└── DOCUMENTAZIONE.md                 # Questo documento
```

---

## 8. Come Installare l'App da GitHub e Provarla Subito (Guida Rapida)

### 1) Installazione su Android da GitHub (senza Android Studio e senza SDK sul PC)
Il progetto è già configurato con **GitHub Actions** (`.github/workflows/build-apk.yml`), che compila automaticamente l'APK Android ad ogni *push* su `main` / `master` (oppure su richiesta manuale):

1. Apri il tuo repository su **GitHub** (anche direttamente dall'app o dal browser del telefono).
2. Tocca la scheda **Actions** e seleziona il workflow **Build Android APK**.
   - Se non vedi una compilazione recente, tocca **Run workflow → Run workflow** sul ramo `main` (o `master`) e attendi circa 2–3 minuti finché compare la spunta verde.
3. Apri l'ultima esecuzione completata (con spunta verde), scorri in fondo alla pagina nella sezione **Artifacts** e scarica **`Diario-CV-Torino-APK`** *(richiede l'accesso al tuo account GitHub)*.
4. Estrai il file `.zip` scaricato (su Samsung *Archivio / I miei file* basta toccare lo `.zip` → *Estrai*) per ottenere **`app-debug.apk`**.
5. Tocca **`app-debug.apk`** per installarlo su **Samsung S21** (o sul futuro **Pixel / GrapheneOS**):
   - Al primo avvio dell'installazione Android chiederà di consentire *"Installa app sconosciute"* per l'app Archivio/Browser usata: abilita l'opzione e conferma **Installa**.
   - Alla prima apertura dell'app scegli **Nome (opzionale)** e **Squadra (1–9)** oppure importa un file `.json` già salvato.
6. **Aggiornamenti futuri senza perdere i dati**: quando scarichi una nuova versione di `app-debug.apk` e la installi sopra quella esistente, tutti i turni, le tessere e le impostazioni restano conservati (per ulteriore sicurezza puoi comunque fare **Impostazioni → Scarica profilo (.json)**).

### Metodi rapidi in locale (senza Android Studio, su Arch Linux + `scrcpy`)
- **Setup una tantum** (installa pacchetti `jdk17-openjdk`, `android-tools`, `scrcpy`, scarica Android SDK Command-Line Tools API 35 e Gradle 8.9, crea `local.properties`):
  ```bash
  ./setup-android-cli.sh
  ```
- **Test rapido dopo ogni modifica** (build incrementale, `adb install -r` senza perdere i dati, avvio app e finestra `scrcpy` sul PC):
  ```bash
  ./dev-run.sh
  ```
  - Con **Debug Wireless** (dopo eventuale `adb pair IP:PORTA_ABBINAMENTO` la prima volta):
    ```bash
    ./dev-run.sh --wifi IP:PORTA_CONNESSIONE
    ```
  - Altre opzioni: `./dev-run.sh --release` (build R8 ottimizzata per massima fluidità 120Hz), `./dev-run.sh --stop-daemon` (arresta eventuali Gradle Daemon bloccati prima di compilare), `./dev-run.sh --clean` (pulisce la build prima di compilare), `./dev-run.sh --no-scrcpy` (installa e avvia solo sul telefono) oppure `./dev-run.sh --build-only` (compila solo l'APK). Lo script salva automaticamente cache `.gradle` e directory `build` sul disco locale (`~/.cache/app_cv_gradle`), disabilita il file-watching VFS (`--no-watch-fs`) e riavvia eventuali daemon `BUSY` così da evitare blocchi in `:app:mergeReleaseResources` quando il progetto risiede su montaggi CIFS/SMB.
- **Alternativa manuale o con Android Studio**: **Open** sulla cartella `App_cv` → attendi il *Gradle Sync* → **Play** con Debug USB attivo oppure **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

### Come spostare tutti i dati su un nuovo telefono (es. Pixel / GrapheneOS)
1. Sul telefono attuale apri **Impostazioni → Caricamento dati → Scarica profilo** e salva il file `.json`.
2. Sul nuovo telefono installa `app-debug.apk`.
3. Alla schermata iniziale (o in **Impostazioni → Caricamento dati**) scegli **Carica file profilo (.json)** e seleziona il file esportato.

---

## 9. Privacy e Riservatezza (118 / GDPR)

- L'app è un diario operativo personale **esclusivamente locale**.
- **Non inserire mai** nomi, cognomi, codici fiscali, indirizzi, numeri di telefono o targhe di pazienti.
- Annotare solo codici anonimi di invio/patologia/dinamica/prestazione 118, presidi usati e note formative personali.

---

## 10. Versione Web App / PWA per iPhone (`pwa/`)

- **Obiettivo e compatibilità**: Web App progressiva 100% offline-first dentro `pwa/` (Vite + React + TypeScript + Tailwind CSS + Dexie.js su IndexedDB + `vite-plugin-pwa` / Workbox precache totale), progettata per iOS Safari in modalità standalone (`apple-mobile-web-app-capable`, `apple-mobile-web-app-status-bar-style="default"` con `<meta name="theme-color">` dinamico, `viewport-fit=cover`, safe-area additive, `100dvh`, input `>= 16px`) e `base: './'` con routing hash senza history loop per GitHub Pages, senza modificare alcun file dell'app Android.
- **Interoperabilità backup JSON 1:1**: replica fedelmente `BackupPayload` v3 di Android (`shifts`, `stations`, `interventions`, `customEquipment`, `walletCards`, `gearTracker`, squadra `1–9` / `10` Squadra del sabato, `homeSummaryPeriod`, ruolo, TPP e preferenze notifiche) e accetta anche backup legacy v2.
- **Funzionalità implementate (Fasi 1–4 completate)**:
  - Porting completo di cataloghi 118 (`Tab. A–D`, 62 prestazioni, 18 presidi, `VitalSignsCatalog` Adulto/Pediatrico), motore di ricerca offline (`CodiciSearchEngine`), motore di turnazione 9 squadre + Squadra del sabato + festivi italiani/San Giovanni, `GearTracker` bidirezionale e motore statistiche.
  - **Interfaccia iOS-like e animazioni GPU**: barra inferiore a capsula fluttuante (dock traslucido `.cv-floating-dock` con pillola attiva scorrevole in verde CVTO chiaro/scuro e contenuto che scorre dietro il dock) sui 3 tab principali senza swipe orizzontale (`Home`, `Calendario`, `Statistiche`), `CvSegmentedTabs` con pillola verde scorrevole, sistema di transizioni CSS GPU in `pwa/src/index.css` e `App.tsx` (push/pop proporzionali su sottoschermate, slide direzionale fra i tab con dock fisso, backdrop fade + slide-up su iPhone / scale-pop su desktop per bottom sheet e modali, `<CvCollapsible>` con animazione altezza CSS Grid in apertura e chiusura per menu a tendina in Codici, Scheda guardia e griglia `Ultime guardie`, cambio mese e giorno nel calendario, cambio periodo statistiche / fascia età e transizione tema, con supporto `@media (prefers-reduced-motion: reduce)` e senza bloccare `position: sticky` / `position: fixed` su iOS Safari), `OnboardingScreen`, `HomeScreen` (Fuori guardia / In guardia, carosello orizzontale con pallini per Prossima Assistenza, esportazione rapida `.ics` su card guardia/assistenza, griglia `Ultime guardie` `4×15` con tagli diagonali, tile lungo `Tirocinio TPP` in fondo alla Home visibile con qualifica `TPP` e conteggio ore continuo oltre 100h, banner discreto di installazione iOS Safari `IosInstallBanner` e promemoria backup `.json` su Safari ogni 30 giorni / 10 guardie), `CodiciReferenceScreen` (inclusi Parametri vitali & Scale), `CalendarScreen`, `ShiftDetailScreen` e `InterventionFormScreen` con predefiniti rapidi (`Verde`, `K`, `19`, dinamica `16 — soccorso a persona`, prestazione `66`) e picker ricercabili.
  - `StatsScreen` completo (regola mista Base+Avanzata, barre interattive chiamata/rientro, classifiche presidi/prestazioni/patologie e grafico mensile a barre verticali bicolore per singola guardia).
  - `SettingsScreen` completo (Profilo con monogramma, ruoli CVTO e tracker **100h TPP** + esportazione diretta **PDF Tirocinio**, **Tessere** con foto locale e campionamento colore HSV su `<canvas>`, **Equipaggiamento & DPI** bidirezionale, **Promemoria Calendario `.ics`** con `VALARM` configurabile verso Calendario iPhone, caricamento/scaricamento `.json` via Share Sheet iOS nativo con modale di conferma anti-sovrascrittura accidentale e **Info & Privacy**).
  - Esportazione 100% offline **PNG** (`1080px` scuro/chiaro con anteprima live, senza loghi né brevetti) e **PDF** A4 multi-pagina offline (`jsPDF` caricato on-demand in chunk dedicato e precachato da Workbox — inclusa la tabella strutturata **Tirocinio TPP 100h** con le sole guardie conteggiate, ore per turno, postazione e codici andata/rientro per servizio), con condivisione nativa Web Share API e fallback download, più generazione file `.ics` con allarmi `VALARM` da `HomeScreen`, `ShiftDetailScreen` e `WalletScreen`.
  - **Mega Audit & Hardening completo (Android + iPhone PWA)**:
    - **Android**: calcolo DST-safe via `ZonedDateTime`/`Duration` in `NextShiftResolver` e `ShiftReminderManager`; fix bug critico dopo mezzanotte (`isShiftEnded` basato su fine turno reale invece di `date.isBefore(today)` su notturne attive); eliminato freeze `clockFlow` a freddo con `baseDataFlow.transformLatest`; transazioni `@Transaction` atomiche in `CvDao` contro doppi tap; `BackupManager` blindato (`coerceInputValues`, limit 25 MB, marker specifici `shifts`/`anchorDateIso`, normalizzazione completa in `toRoomModels`, fallback v2 e troncamento `"wt"` su SAF + pulizia foto tessere orfane su `Dispatchers.IO`); `WalletExpiryReminderManager` con aggregazione chiara anche su scadenze diverse allo stesso istante; lettura orientamento EXIF in `WalletCardOcrParser`; `android:allowBackup="false"` e `windowSoftInputMode="adjustResize"`; `InterventionFormScreen` con guardia `isSaving`, inizializzazione `remember(existingIntervention?.id)`, filtro avanzate su MSB e default `"16"`; `safePopBackStack`, `launchSingleTop`, `CvBottomBar` a capsule con `widthIn` corretto, `IntOffset` e rimozione rim-passthrough; `WalletScreen` `rememberSaveable` + `runCatching` camera; dialoghi scrollabili in `CalendarScreen`; validazione Assistenza e ellipsi su `CvCompactTopBar`/`HomeScreen`/`ShiftDetailScreen`; correzione contrasti temi chiaro/scuro e `ShiftColorBox` click post-clip.
    - **iPhone PWA**: Service Worker in modalità `prompt` (`vite-plugin-pwa`, `11` precache entry senza duplicati icone) che applica eventuali aggiornamenti solo fuori da `#shift`, `#intervention`, `#wallet`, `#gear` e a modali chiusi; richiesta automatica `navigator.storage.persist()`; backup `.json` esportabile su iOS Share Sheet ("Salva su File" / iCloud Drive) con aggiornamento promemoria solo a salvataggio confermato, validazione stretta e sanitizzazione 1:1 con Android (fallback orari per tipologia, CSV, esiti/località e pulizia campi clinici sui secondari) e modale di conferma importazione; `useModalLock` + `App.tsx` sincronizzati sullo scroll (forward sempre in cima, back ripristina posizione, tab dock con `history.replaceState`) con passaggio `nowMs` per l'export TPP; estrazione HSV su canvas già ridimensionato (`<=900px`) contro picchi RAM 48MP; guardia anni `1900..2200` in `dateUtils`; selezione postazioni in modale scrollabile su `ShiftDetailScreen`, debounce salvataggio nome e preservazione chip notifiche `.ics`.

### Guida Installazione su iPhone (iOS Safari)
1. **Abilitazione hosting (solo la prima volta su GitHub)**:
   - Nel repository GitHub apri **Settings → Pages → Build and deployment**.
   - Imposta **Source: GitHub Actions**: ad ogni push su `main`/`master` che modifica `pwa/`, il workflow [.github/workflows/deploy-pwa.yml](file:///home/anodo/Progetti/App_cv/.github/workflows/deploy-pwa.yml) pubblica automaticamente l'app statica senza bisogno di server esterni.
2. **Installazione su iPhone**:
   - Apri **Safari** su iPhone (non usare browser in-app come WhatsApp/Instagram; su iOS l'installazione Web App completa è gestita da Safari) e visita l'URL di GitHub Pages del progetto.
   - Tocca il pulsante **Condividi** (icona quadrato con freccia in alto) nella barra di Safari e scorri fino a **Aggiungi alla schermata Home**.
   - Conferma il nome (**Diario CV**) e tocca **Aggiungi**: comparirà l'icona ufficiale della Croce Verde Torino sulla Home dell'iPhone.
3. **Primo avvio, dati e verifica offline**:
   - Avvia sempre l'app **dall'icona sulla schermata Home** (si aprirà a schermo intero senza barra di Safari).
   - Completa l'Onboarding scegliendo Nome, **Qualifica / Ruolo** (*Aggregato*, *TPP*, *Milite*, *Autista*), Squadra (`1–9` o `Squadra del sabato`) oppure tocca **Carica file profilo (.json)** per importare subito un backup esportato da Android.
   - Concedi/verifica al primo salvataggio: i dati restano in **IndexedDB** sullo storage persistente dell'iPhone. Per verificare che sia tutto già salvato in cache per l'ambulanza, attiva la **Modalità Aereo** e riapri l'icona dalla Home: tutte le schede, statistiche, codici 118, parametri vitali ed export PNG/PDF/ICS continueranno a funzionare al 100% senza rete.

### Mantenimento, Aggiornamenti e Sicurezza Dati su iPhone
- **Aggiornamento dell'app quando esce una nuova versione**:
  - I dati personali (guardie, interventi, tessere, DPI) **non vengono mai sovrascritti** dagli aggiornamenti dell'app perché vivono in IndexedDB separato dalla cache del Service Worker.
  - Quando hai campo e apri l'app, il Service Worker controlla in silenzio eventuali nuove release (al massimo una volta ogni 15 minuti al ritorno in primo piano). Per evitare qualsiasi perdita di dati, l'aggiornamento viene applicato **solo quando ti trovi sui tab principali senza moduli/modali aperti** (mai durante la compilazione di un intervento, una scheda guardia, tessere o DPI).
  - Se desideri forzare subito il controllo di un nuovo rilascio dopo un deploy su GitHub Pages: torna sulla schermata **Home**, chiudi completamente l'app dallo switcher di iOS e riaprila con connessione attiva (dalla seconda apertura successiva è già attiva la nuova versione in cache).
- **Routine consigliata di Backup (`.json`)**:
  - Anche se l'app richiede `navigator.storage.persist()` all'avvio per proteggere IndexedDB dalle pulizie automatiche di iOS, su iPhone conviene mantenere una copia esterna periodica (l'app stessa mostra un discreto promemoria in Home ogni 30 giorni o dopo 10 nuove guardie).
  - Vai in **Impostazioni → Caricamento dati → Scarica profilo** (oppure tocca **Scarica ora** nel banner): usa il foglio di condivisione nativo di iOS (**Salva su File → iCloud Drive**, **AirDrop**, ecc.).
  - *Importante*: i file `.json` sono **interoperabili 1:1 tra Android e iPhone** per turni, postazioni, interventi 118, impostazioni, TPP, metadati tessere ed Equipaggiamento & DPI; le **foto delle tessere**, invece, restano esclusivamente sul singolo dispositivo per leggerezza e privacy, quindi in caso di cambio telefono vanno ri-allegate localmente dopo il ripristino.
- **Notifiche e Calendario Apple (`.ics`)**:
  - Poiché iOS non espone alle app 100% offline un equivalente locale di `AlarmManager`, usa i pulsanti **Aggiungi al Calendario (.ics)** presenti sulle card **Prossima guardia** / **Prossima assistenza**, in cima alla **Scheda Guardia** e nelle singole **Tessere** (con scadenza). iOS aprirà direttamente **Calendario** proponendo l'evento già completo di allarme `VALARM` con l'anticipo scelto in **Impostazioni → Promemoria Calendario (.ics)**.
- **Manutenzione lato sviluppo (`pwa/` e GitHub Actions)**:
  - Per verificare localmente prima di un push: esegui `npm run typecheck && npm run build` dentro `pwa/` controllando che `precache` non riporti asset mancanti o duplicati.
  - Il workflow `.github/workflows/build-apk.yml` ignora `pwa/**`, mentre `.github/workflows/deploy-pwa.yml` si attiva automaticamente solo sulle modifiche in `pwa/`. Non aggiungere dipendenze con chiamate di rete esterne (font CDN, tracker, API remote) e mantieni `base: './'` + routing hash in `pwa/vite.config.ts`.
  - Commenti sorgente (Android e PWA) ripuliti e ridotti alle sole note tecniche essenziali in inglese minuscolo senza punteggiatura.
