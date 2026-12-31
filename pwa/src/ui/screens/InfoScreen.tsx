import { BadgeCheck, Gavel, Info, Lock, Share2, ShieldCheck } from 'lucide-react';
import { formatDateIt } from '../../data/schedule/dateUtils.ts';
import { CvCompactTopBar } from '../components/CvComponents.tsx';

function detectPlatformLabel(): string {
  if (typeof navigator === 'undefined') return 'Web';
  const ua = navigator.userAgent || '';
  if (/iPhone/i.test(ua)) return 'iPhone / iOS';
  if (/iPad/i.test(ua) || (/Macintosh/i.test(ua) && navigator.maxTouchPoints > 1)) {
    return 'iPad / iPadOS';
  }
  if (/Android/i.test(ua)) return 'Android';
  if (/Windows/i.test(ua)) return 'Windows';
  if (/Macintosh|Mac OS X/i.test(ua)) return 'macOS';
  if (/Linux/i.test(ua)) return 'Linux';
  return 'Web';
}

function detectStandaloneMode(): string {
  if (typeof window === 'undefined') return 'Browser web';
  const isMediaStandalone = window.matchMedia?.('(display-mode: standalone)').matches ?? false;
  const isIosStandalone =
    'standalone' in window.navigator &&
    Boolean((window.navigator as { standalone?: boolean }).standalone);
  return isMediaStandalone || isIosStandalone ? 'App installata (standalone)' : 'Browser web';
}

export function InfoScreen({ onBack }: { onBack: () => void }) {
  const versionRows = [
    { label: 'Versione', value: `v${__APP_VERSION__} (${formatDateIt(__APP_BUILD_DATE__)})` },
    { label: 'Edizione', value: 'Web App (PWA)' },
    { label: 'Modalità', value: detectStandaloneMode() },
    { label: 'Piattaforma', value: detectPlatformLabel() },
    { label: 'Archivio locale', value: 'IndexedDB + Service Worker' },
    { label: 'Licenza', value: 'GNU AGPLv3 (open source)' },
  ];

  const sections = [
    {
      Icon: Info,
      title: 'Strumento personale',
      body: "InGuardia è un diario personale indipendente per volontari soccorritori. Non è un'app ufficiale, non rappresenta comunicazione istituzionale né è collegata ad Azienda Zero / 118 Piemonte, Croce Verde Torino ODV o ANPAS. Non sostituisce la scheda 118, i registri di sede o le comunicazioni di servizio.",
    },
    {
      Icon: ShieldCheck,
      title: 'Privacy e dati anonimi',
      body:
        'In linea con il Regolamento UE 2016/679 (GDPR), il D.Lgs. 196/2003 e il codice deontologico sanitario, non raccoglie né va usato per inserire dati o dettagli che possano identificare, direttamente o indirettamente, pazienti, familiari o colleghi (niente nomi, cognomi, codici fiscali, indirizzi, date di nascita, numeri di telefono o foto di persone).\n\n' +
        'Vengono salvati solo dati statistici e operativi generici (codice colore, codici Tab. A–D, lettera località S/P/Y/K/L/Q/Z e presidi utilizzati). Evita sempre riferimenti a episodi o persone reali nei campi Note.',
    },
    {
      Icon: Share2,
      title: 'Condivisione, social e media policy',
      body:
        'Report PNG/PDF, schede di singola guardia, foto delle schede TPP e screenshot servono esclusivamente per archivio personale o tirocinio.\n\n' +
        'Non pubblicare contenuti o dettagli relativi a interventi reali su social network (Instagram, Facebook, X, ecc.) né inoltrarli in chat o gruppi di messaggistica (WhatsApp, Telegram, ecc.): anche senza nomi, data, orario, postazione e codici possono permettere l\'identificazione indiretta delle persone coinvolte.',
    },
    {
      Icon: Lock,
      title: 'Salvataggio in locale',
      body:
        '• Nessun account, nessun server esterno e nessun tracciamento.\n' +
        '• Dopo la prima apertura la Web App funziona offline grazie a Service Worker e IndexedDB.\n' +
        '• Turni, statistiche, profilo, equipaggiamento, tessere e relativi campionamenti colore restano sul dispositivo.\n' +
        '• I file di backup (.json) esportati per sicurezza o cambio dispositivo restano sotto il controllo di chi li salva.',
    },
    {
      Icon: BadgeCheck,
      title: 'Tessere',
      body: 'Spazio personale per segnare qualifiche, brevetti e scadenze. Ha solo valore di promemoria e non sostituisce i tesserini fisici o le autorizzazioni ufficiali.',
    },
    {
      Icon: Gavel,
      title: 'Note e responsabilità',
      body: "Ciascun utente è personalmente responsabile dei dati inseriti e di qualsiasi contenuto esportato o condiviso al di fuori dell'app, nel rispetto della normativa vigente, della media policy e del regolamento del proprio ente. Le tabelle codici e prestazioni 118 servono solo come supporto di consultazione rapida; l'app viene fornita senza garanzie e l'autore non risponde di eventuali usi impropri o errori rispetto ai protocolli ufficiali.",
    },
  ];

  return (
    <div className="min-h-dvh safe-bottom-pad max-w-lg mx-auto">
      <CvCompactTopBar backLabel="Impostazioni" title="Info e Privacy" onBack={onBack} />
      <div className="px-4 pt-3 space-y-3">
        <section
          className="rounded-2xl p-4 border space-y-2.5"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <div className="flex items-center justify-between gap-2 pb-2 border-b" style={{ borderColor: 'var(--cv-border)' }}>
            <h2 className="text-base font-bold">InGuardia</h2>
            <span
              className="px-2 py-0.5 rounded-lg text-xs font-bold shrink-0"
              style={{
                backgroundColor: 'var(--cv-selected)',
                color: 'var(--cv-on-selected)',
              }}
            >
              v{__APP_VERSION__}
            </span>
          </div>
          <div className="space-y-1.5">
            {versionRows.map((row) => (
              <div key={row.label} className="flex items-center justify-between gap-3 text-xs">
                <span style={{ color: 'var(--cv-on-surface-variant)' }}>{row.label}</span>
                <span className="font-semibold text-right">{row.value}</span>
              </div>
            ))}
          </div>
        </section>

        {sections.map(({ Icon, title, body }) => (
          <section
            key={title}
            className="rounded-2xl p-4 border space-y-2"
            style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
          >
            <div className="flex items-center gap-2.5">
              <Icon size={19} style={{ color: 'var(--cv-primary)' }} className="shrink-0" />
              <h2 className="text-sm font-bold">{title}</h2>
            </div>
            <p
              className="text-xs leading-relaxed whitespace-pre-line"
              style={{ color: 'var(--cv-on-surface-variant)' }}
            >
              {body}
            </p>
          </section>
        ))}
      </div>
    </div>
  );
}
