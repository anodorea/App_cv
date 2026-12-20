import { BadgeCheck, Gavel, Info, Lock, ShieldCheck } from 'lucide-react';
import { CvCompactTopBar } from '../components/CvComponents.tsx';

export function InfoScreen({ onBack }: { onBack: () => void }) {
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
