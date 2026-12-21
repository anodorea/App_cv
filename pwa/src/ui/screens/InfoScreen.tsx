import { BadgeCheck, Gavel, Info, Lock, ShieldCheck } from 'lucide-react';
import { formatDateIt } from '../../data/schedule/dateUtils.ts';
import { CvCompactTopBar } from '../components/CvComponents.tsx';
import { CV_GREEN_SELECTED } from '../themeColors.ts';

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
      title: "1. Natura dell'applicazione (Strumento personale)",
      body: "Questa applicazione è un diario personale indipendente pensato per i volontari soccorritori. Non è un'app ufficiale né affiliata ad Azienda Zero / 118 Piemonte o a Croce Verde Torino ODV e non sostituisce in alcun modo la scheda di intervento 118, i registri di sede o le comunicazioni operative ufficiali.",
    },
    {
      Icon: ShieldCheck,
      title: '2. Privacy e conformità GDPR (Reg. UE 2016/679)',
      body:
        "L'applicazione è progettata secondo il principio di Privacy by Design per garantire l'assoluto rispetto della normativa sulla protezione dei dati personali (GDPR e D.Lgs. 196/2003):\n\n" +
        '• Nessun dato identificativo o sanitario di pazienti o terzi viene raccolto o memorizzato (nessun nome, cognome, codice fiscale, indirizzo, data di nascita, numero di telefono o documento clinico).\n' +
        '• Vengono registrati esclusivamente indicatori statistici e operativi generici (codice colore, classe Tab. A–D, località generica S/P/Y/K/L/Q/Z e presidi usati), ovvero dati pienamente anonimi ai sensi del Considerando 26 del GDPR.\n' +
        "• L'utente si impegna a non inserire mai dati personali o riferimenti idonei a identificare pazienti o persone nei campi liberi delle Note.",
    },
    {
      Icon: Lock,
      title: '3. Architettura 100% offline e controllo dei dati',
      body:
        '• Nessun account, nessuna registrazione, nessun server esterno e nessun tracker.\n' +
        '• Dopo il caricamento iniziale, la Web App (PWA) funziona interamente offline tramite Service Worker e database locale IndexedDB sul dispositivo.\n' +
        '• Tutti i dati (turni, statistiche, profilo, equipaggiamento e tessere) restano esclusivamente nella memoria privata del dispositivo. Anche il campionamento colore delle tessere avviene localmente su canvas.\n' +
        "• L'eventuale file di backup (.json) esportato per il salvataggio o il trasferimento tra dispositivi rimane sotto l'esclusiva custodia dell'utente.",
    },
    {
      Icon: BadgeCheck,
      title: '4. Tessere personali',
      body: 'La sezione Tessere consente al solo titolare del dispositivo di conservare un promemoria digitale delle proprie qualifiche e certificazioni personali. Le schede visualizzate hanno valore puramente informativo e non sostituiscono i tesserini fisici o le autorizzazioni ufficiali.',
    },
    {
      Icon: Gavel,
      title: '5. Esclusione di responsabilità',
      body: 'Le tabelle dei codici e delle prestazioni 118 incluse nell\'app hanno finalità esclusivamente consultive e di supporto alla memoria personale. L\'applicazione viene fornita "così com\'è" (as is), senza garanzie di alcun tipo, e l\'autore declina ogni responsabilità per un uso improprio o difforme dalle presenti indicazioni.',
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
            <h2 className="text-base font-bold">Diario CV Torino</h2>
            <span
              className="px-2 py-0.5 rounded-lg text-xs font-bold text-white shrink-0"
              style={{ backgroundColor: CV_GREEN_SELECTED }}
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
