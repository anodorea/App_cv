# InGuardia

Diario personale offline per volontari soccorritori del servizio 118. Permette di tenere traccia di guardie, postazioni, interventi 118, ore e valutazioni TPP, tessere ed equipaggiamento. I dati restano in locale sul dispositivo, senza account né server.

La versione principale è la **Web App / PWA** in `pwa/`, usabile su Android, iPhone, iPad, Windows, macOS e Linux e aggiornabile da un solo link. La vecchia app Android nativa (`app/`) resta nel repository solo come riferimento storico e non riceve più sviluppi (condivide lo stesso formato di backup `.json`).

> Progetto personale non ufficiale, non affiliato ad Azienda Zero / 118 Piemonte né ad alcuna associazione o ente di soccorso. Per motivi di privacy non vanno mai inseriti nomi, cognomi, codici fiscali, indirizzi o altri dati identificativi dei pazienti: solo codici di servizio anonimi.

## Funzioni principali

- **Turnazione e calendario**: rotazione fissa notturna a 9 squadre (ancoraggio: Squadra 9 domenica 06/12/2026) più la Squadra del sabato. Domeniche, festività nazionali (Pasqua e Pasquetta incluse), San Giovanni (24 giugno) e San Francesco d'Assisi (4 ottobre, dal 2026) sono calcolati in automatico. Per la PWA sono già inseriti anche i 62 festivi diurni del 2027 per tutte le squadre. Festivi extra, supporti e assistenze ad eventi si aggiungono dal calendario.
- **Home e scheda guardia**: fuori turno mostra la prossima guardia (e l'eventuale assistenza in arrivo); in guardia mostra tempo rimasto, codici già inseriti, postazione e aggiunta rapida di interventi o uscite secondarie. Ogni guardia permette di impostare stato, qualifica, postazioni con checklist mezzo e note.
- **Interventi 118**: compilazione veloce con default (`Verde`, località `K`, classe `19`, dinamica `16`, prestazione `66`). Presidi e prestazioni avanzate compaiono solo su `MSA1`/`MSA2`.
- **Codici e parametri 118**: consultazione offline con ricerca per sinonimi e tolleranza ai refusi di Tab. A/B, prestazioni Base Tab. D, dinamiche e località Tab. C e parametri vitali/scale (Adulto e Pediatrico).
- **Statistiche**: riepilogo Totale, Anno e Mese, con grafico per singola guardia nella vista mensile. Nei conteggi un turno misto Base+Avanzata conta una volta come Avanzata; secondari e assistenze restano esclusi dai totali emergenze 118.
- **Tirocinio TPP**: conteggio delle sole guardie con qualifica `TPP` (anche oltre le 100 ore, escludendo assenze, assistenze e turni futuri o precedenti alla data di inizio). Include la griglia di valutazione 4×4 con voti `I/A/B/O`, compilazione manuale o da foto della scheda cartacea e storico consultabile dopo il cambio qualifica.
- **Tessere e DPI**: archivio locale delle tessere (con colore estratto dalla foto e scadenze) e sezione Equipaggiamento & DPI con checklist guardia collegata al conteggio lavaggi/controlli.
- **Export e backup**: immagini PNG (chiaro/scuro), PDF A4 (periodo, singola guardia o Registro TPP con valutazioni) e backup completo `.json` v3 compatibile in import anche con v2. Foto profilo, tessere e schede TPP restano solo sul singolo dispositivo e non entrano nel `.json`.

## Orari dei turni

| Tipologia | Giorno | Orario | Durata |
| :--- | :--- | :---: | :---: |
| Notturna | Feriale -> feriale | `20:00–06:00` | 10h |
| Notturna | Feriale -> festivo | `20:00–08:00` | 12h |
| Notturna | Venerdì notte | `20:00–07:00` | 11h |
| Notturna | Festivo -> feriale | `19:00–06:00` | 11h |
| Notturna | Festivo -> sabato | `19:00–07:00` | 12h |
| Notturna | Festivo -> festivo | `19:00–08:00` | 13h |
| Festiva diurna | Domenica / festività | `08:00–19:00` | 11h |
| Diurna sabato | Ogni sabato (`08:00–19:00` se festivo) | `07:00–20:00` | 13h |

## Postazioni precaricate

| Postazione | Tipo | Note |
| :---: | :---: | :--- |
| `003` | MSA1 | Sede (H24) |
| `007`, `011` | MSA2 | Sede (H24) |
| `055` | MSA2 | CTO (H24) |
| `360` | MSB | Sede (estemporanea) |
| `400`, `410`, `430` | MSB | Sede (H24) |
| `Secondari` | Secondari | Trasporti interospedalieri (senza codici 118) |

## Installazione e utilizzo (Web App)

La PWA è pubblicata su GitHub Pages dal workflow `.github/workflows/deploy-pwa.yml` e funziona offline dopo la prima apertura.

- **Android (Chrome / Edge)**: apri il link e tocca *Installa app* dal banner o da *Impostazioni*.
- **iPhone / iPad (Safari)**: apri il link in Safari e usa *Condividi -> Aggiungi alla schermata Home*.
- **Desktop**: utilizzabile direttamente da browser o installabile come finestra app da Chrome/Edge/Safari.

Il salvataggio avviene in IndexedDB del browser; ogni 21 giorni (14 giorni prima del primo backup) o 5 nuove guardie l'app ricorda di esportare un backup `.json` (posticipabile di 7 giorni).

## Privacy, dati locali e note legali

- **Riservatezza e dati anonimi (GDPR)**: progettata nel rispetto dei principi del Regolamento UE 2016/679 (GDPR), del D.Lgs. 196/2003 e del codice deontologico sanitario. Non vanno mai inseriti dati o dettagli che possano identificare, direttamente o indirettamente, persone soccorse, familiari o colleghi (niente nomi, cognomi, codici fiscali, indirizzi, date di nascita, numeri di telefono, foto di persone o riferimenti a episodi reali nei campi *Note*). L'app salva solo codici operativi e statistici generici (codice colore, Tab. A-D, lettera località `S/P/Y/K/L/Q/Z`, presidi utilizzati).
- **Condivisione, social e messaggistica**: in linea con la media policy associativa, i contenuti relativi a interventi reali non vanno mai pubblicati su social network (Instagram, Facebook, X, ecc.) né inoltrati in chat o gruppi di messaggistica (WhatsApp, Telegram, ecc.). Report PDF/PNG, screenshot e schede di singola guardia servono esclusivamente per archivio personale o documentazione del tirocinio TPP: anche senza nomi, data, orario, postazione e codici di un singolo intervento possono rendere riconoscibile l'episodio.
- **Tutto in locale, zero tracciamento**: nessun account, nessun server backend, nessun cookie di profilazione, analytics o telemetria. Dopo il primo caricamento l'app lavora interamente offline su IndexedDB e Service Worker; anche il campionamento colore delle tessere e l'analisi delle schede TPP avvengono sul dispositivo senza inviare immagini in rete.
- **Backup e foto**: i file `.json` esportati restano sotto l'esclusivo controllo di chi li salva. Foto profilo, immagini delle tessere e foto delle schede TPP non entrano nel `.json` di backup e rimangono solo sul singolo dispositivo (evita comunque di fotografare o salvare documenti contenenti dati di pazienti). Per eliminare tutto è sufficiente cancellare i dati del sito dal browser o disinstallare l'app.
- **Strumento personale, immagine e responsabilità**: progetto personale indipendente, non affiliato ad Azienda Zero / 118 Piemonte né ad alcuna associazione, comitato o ente di soccorso; non utilizza loghi ufficiali di enti e non rappresenta comunicazione istituzionale. Non sostituisce la scheda 118, i registri di sede, i tesserini fisici o le comunicazioni di servizio. Ciascun utente resta personalmente responsabile dei dati inseriti in locale e di qualsiasi contenuto condiviso al di fuori dell'app, nel rispetto della normativa vigente e della media policy e del regolamento del proprio ente.

## Sviluppo locale

### Web App (`pwa/`)

Stack: Vite 6, React 18, TypeScript, Tailwind CSS v4, Dexie (IndexedDB), jsPDF, Workbox.

```bash
cd pwa
npm install
npm run dev
```

Controllo tipi e build di produzione:

```bash
cd pwa
npm run typecheck && npm run build
```

### App Android legacy (`app/`)

Rimasta congelata in Kotlin / Jetpack Compose / Room (`minSdk 26`, `targetSdk 35`, zero permesso `INTERNET`, con notifiche `AlarmManager`, widget Home e OCR ML Kit).

- Su GitHub Actions: workflow **Build Android APK** (`app-debug.apk`).
- In locale su Arch Linux: `./setup-android-cli.sh` per installare SDK/Gradle e `./dev-run.sh` per compilare, installare e aprire `scrcpy`.

## Versione e licenza

La versione attuale è **`v1.1.0`** (`pwa/package.json` e `app/build.gradle.kts`).

Distribuito con licenza **GNU Affero General Public License v3.0** (`AGPL-3.0-or-later`), vedi [LICENSE](LICENSE).
