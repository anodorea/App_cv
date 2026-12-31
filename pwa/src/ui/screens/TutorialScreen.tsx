import {
  BarChart3,
  BookOpen,
  Calendar,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  CreditCard,
  GraduationCap,
  Lock,
  Plus,
  Search,
  ShieldCheck,
  Shirt,
  HardDrive,
} from 'lucide-react';
import { useRef, useState } from 'react';
import { volontarioRoleFromCode } from '../../data/catalog/cvTorinoCatalog.ts';
import type { AppSettings } from '../../data/models.ts';
import { formatOrgHeaderLabel } from '../../data/theme/orgTheme.ts';
import {
  COLOR_ASSISTENZA_VIOLET,
  COLOR_ASSISTENZA_VIOLET_DARK,
  COLOR_AVANZATA_RED,
  COLOR_AVANZATA_RED_DARK,
  COLOR_BASE_BLUE,
  COLOR_BASE_BLUE_DARK,
  COLOR_SECONDARI_GREEN,
  COLOR_SECONDARI_GREEN_DARK,
  pastelGridBgColor,
  severityColors,
} from '../themeColors.ts';

const TOTAL_SLIDES = 5;

export function TutorialScreen({
  settings,
  isDarkTheme,
  onComplete,
}: {
  settings: AppSettings;
  isDarkTheme: boolean;
  onComplete: () => Promise<void>;
}) {
  const [step, setStep] = useState(0);
  const [animDir, setAnimDir] = useState<'none' | 'next' | 'prev'>('none');
  const [finishing, setFinishing] = useState(false);
  const touchStartXRef = useRef<number | null>(null);

  const isTpp = volontarioRoleFromCode(settings.defaultRole).code === 'TPP';
  const greeting = settings.userName.trim() ? `Ciao ${settings.userName.trim()}` : 'Benvenuto';

  const baseColor = isDarkTheme ? COLOR_BASE_BLUE_DARK : COLOR_BASE_BLUE;
  const advColor = isDarkTheme ? COLOR_AVANZATA_RED_DARK : COLOR_AVANZATA_RED;
  const secColor = isDarkTheme ? COLOR_SECONDARI_GREEN_DARK : COLOR_SECONDARI_GREEN;
  const assColor = isDarkTheme ? COLOR_ASSISTENZA_VIOLET_DARK : COLOR_ASSISTENZA_VIOLET;
  const emptyDayBg = isDarkTheme ? '#232A25' : '#E7EDE8';

  const goToStep = (next: number) => {
    if (next === step || next < 0 || next >= TOTAL_SLIDES) return;
    setAnimDir(next > step ? 'next' : 'prev');
    setStep(next);
    window.scrollTo({ top: 0 });
  };

  const finish = () => {
    if (finishing) return;
    setFinishing(true);
    void onComplete().catch(() => {
      setFinishing(false);
    });
  };

  const handleNext = () => {
    if (step < TOTAL_SLIDES - 1) {
      goToStep(step + 1);
    } else {
      finish();
    }
  };

  const handleTouchStart = (e: React.TouchEvent<HTMLDivElement>) => {
    touchStartXRef.current = e.touches[0]?.clientX ?? null;
  };

  const handleTouchEnd = (e: React.TouchEvent<HTMLDivElement>) => {
    const startX = touchStartXRef.current;
    touchStartXRef.current = null;
    if (startX === null) return;
    const endX = e.changedTouches[0]?.clientX ?? startX;
    const delta = endX - startX;
    if (delta < -40 && step < TOTAL_SLIDES - 1) {
      goToStep(step + 1);
    } else if (delta > 40 && step > 0) {
      goToStep(step - 1);
    }
  };

  const slideAnimClass =
    animDir === 'next'
      ? 'cv-anim-tab-right'
      : animDir === 'prev'
        ? 'cv-anim-tab-left'
        : 'cv-anim-fade';

  return (
    <div
      className="min-h-dvh max-w-lg mx-auto px-5 safe-top-pad flex flex-col justify-between overflow-x-clip"
      style={{ backgroundColor: 'var(--cv-bg)', color: 'var(--cv-on-bg)' }}
      onTouchStart={handleTouchStart}
      onTouchEnd={handleTouchEnd}
    >
      <div className="h-11 flex items-center justify-between">
        <div className="min-w-[84px]">
          {step > 0 && (
            <button
              type="button"
              disabled={finishing}
              onClick={() => goToStep(step - 1)}
              className="inline-flex items-center gap-0.5 py-1.5 pr-2 rounded-lg text-sm font-medium active:opacity-60 disabled:opacity-50"
              style={{ color: 'var(--cv-primary)' }}
            >
              <ChevronLeft size={18} strokeWidth={2.3} />
              Indietro
            </button>
          )}
        </div>
        <span
          className="text-xs font-semibold tabular-nums px-2.5 py-1 rounded-full"
          style={{
            backgroundColor: 'var(--cv-surface-variant)',
            color: 'var(--cv-on-surface-variant)',
          }}
        >
          {step + 1} / {TOTAL_SLIDES}
        </span>
      </div>

      <main key={step} className={`flex-1 flex flex-col justify-center py-4 space-y-5 ${slideAnimClass}`}>
        {step === 0 && (
          <>
            <header className="space-y-1.5 text-center">
              <p className="text-xs font-bold tracking-wide uppercase" style={{ color: 'var(--cv-primary)' }}>
                {formatOrgHeaderLabel(settings.organizationName)}
              </p>
              <h1 className="text-2xl font-bold tracking-tight">{greeting}, è tutto pronto</h1>
              <p className="text-sm leading-relaxed" style={{ color: 'var(--cv-on-surface-variant)' }}>
                Ecco in breve cosa fa InGuardia e come funzionano privacy e salvataggio dati.
              </p>
            </header>

            <div
              className="rounded-3xl p-5 flex items-center justify-center gap-3 border"
              style={{
                backgroundColor: 'var(--cv-primary-container)',
                borderColor: 'color-mix(in srgb, var(--cv-primary) 28%, transparent)',
                color: 'var(--cv-on-primary-container)',
              }}
            >
              <div
                className="w-14 h-14 rounded-2xl flex items-center justify-center shrink-0"
                style={{ backgroundColor: 'var(--cv-selected)', color: 'var(--cv-on-selected)' }}
              >
                <ShieldCheck size={30} />
              </div>
              <div className="min-w-0 text-left">
                <p className="text-base font-bold leading-snug">Strumento personale offline</p>
                <p className="text-xs opacity-85 mt-0.5">
                  Nessun account, nessun server, solo sul tuo dispositivo.
                </p>
              </div>
            </div>

            <div
              className="rounded-2xl p-4 border space-y-3"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <TutorialPoint
                icon={<CheckCircle2 size={17} style={{ color: 'var(--cv-primary)' }} />}
                title="Non ufficiale"
                text="InGuardia è uno strumento personale indipendente: non sostituisce la scheda 118, i registri di sede o le comunicazioni ufficiali."
              />
              <TutorialPoint
                icon={<Lock size={17} style={{ color: 'var(--cv-primary)' }} />}
                title="Solo codici anonimi"
                text="Non inserire mai nomi, indirizzi, contatti o dettagli che possano identificare pazienti, familiari o colleghi (nemmeno nelle Note) e non condividere interventi reali su social o chat."
              />
              <TutorialPoint
                icon={<HardDrive size={17} style={{ color: 'var(--cv-primary)' }} />}
                title="Salvataggio locale e backup"
                text="I dati restano nel browser: per non perderli esporta ogni tanto il file .json da Impostazioni → Scarica profilo."
              />
            </div>
          </>
        )}

        {step === 1 && (
          <>
            <header className="space-y-1.5 text-center">
              <p className="text-xs font-bold tracking-wide uppercase" style={{ color: 'var(--cv-primary)' }}>
                Guardie e servizi
              </p>
              <h1 className="text-2xl font-bold tracking-tight">Segna turni e interventi</h1>
              <p className="text-sm leading-relaxed" style={{ color: 'var(--cv-on-surface-variant)' }}>
                Dalla Home apri la guardia per assegnare la postazione e registrare i servizi in tempo reale.
              </p>
            </header>

            <div className="space-y-2.5">
              <div
                className="rounded-[18px] p-4"
                style={{
                  backgroundColor: 'var(--cv-primary-container)',
                  color: 'var(--cv-on-primary-container)',
                }}
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs font-bold tracking-wide">IN GUARDIA</span>
                  <span
                    className="px-2.5 py-1 rounded-full text-[11px] font-bold"
                    style={{ backgroundColor: COLOR_SECONDARI_GREEN, color: '#FFFFFF' }}
                  >
                    Mancano 4h 20m
                  </span>
                </div>
                <p className="text-lg font-bold mt-2 leading-snug">Sabato 14 Marzo</p>
                <p className="text-xs font-medium opacity-95">Guardia notturna</p>
                <div className="flex items-center gap-1.5 mt-1.5 text-xs">
                  <Clock size={14} />
                  <span>Fine alle 08:00</span>
                </div>
                <div
                  className="mt-3 w-full py-2 px-3 rounded-xl text-xs font-semibold flex items-center justify-center gap-1.5"
                  style={{
                    backgroundColor: 'var(--cv-primary)',
                    color: 'var(--cv-on-primary)',
                  }}
                >
                  <Plus size={15} />
                  Aggiungi intervento
                </div>
              </div>

              <div className="grid grid-cols-2 gap-2.5">
                <div
                  className="rounded-2xl p-3 border flex flex-col gap-1.5"
                  style={{
                    backgroundColor: 'var(--cv-surface)',
                    borderColor: 'var(--cv-border)',
                  }}
                >
                  <span
                    className="text-xs font-medium"
                    style={{ color: 'var(--cv-on-surface-variant)' }}
                  >
                    Interventi
                  </span>
                  <span className="text-xl font-extrabold tabular-nums">4</span>
                  <div className="flex flex-wrap gap-1.5">
                    {(
                      [
                        { sev: 'Rosso', count: 1 },
                        { sev: 'Giallo', count: 1 },
                        { sev: 'Verde', count: 2 },
                      ] as const
                    ).map(({ sev, count }) => {
                      const col = severityColors(sev);
                      return (
                        <span
                          key={sev}
                          className="px-1.5 py-0.5 rounded-md text-[11px] font-bold"
                          style={{ backgroundColor: col.bg, color: col.fg }}
                        >
                          {sev[0]} {count}
                        </span>
                      );
                    })}
                  </div>
                </div>

                <div
                  className="rounded-2xl p-3 border flex flex-col gap-1.5"
                  style={{
                    backgroundColor: `color-mix(in srgb, ${baseColor} ${isDarkTheme ? 24 : 16}%, var(--cv-surface))`,
                    borderColor: `color-mix(in srgb, ${baseColor} 45%, transparent)`,
                  }}
                >
                  <span
                    className="text-xs font-medium"
                    style={{ color: 'var(--cv-on-surface-variant)' }}
                  >
                    Postazione
                  </span>
                  <span className="text-xl font-extrabold leading-tight">400</span>
                  <div className="flex items-center gap-1.5 flex-wrap">
                    <span
                      className="px-2 py-0.5 rounded-md text-[11px] font-bold text-white"
                      style={{ backgroundColor: COLOR_BASE_BLUE }}
                    >
                      MSB
                    </span>
                    <span className="text-xs font-semibold">Sede ✓</span>
                  </div>
                </div>
              </div>
            </div>

            <div
              className="rounded-2xl p-4 border space-y-2.5"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <TutorialPoint
                title="Postazione e checklist"
                text="Dentro la guardia scegli una o più postazioni (MSB, MSA1, MSA2, Secondari) con la spunta sulla checklist mezzo."
              />
              <TutorialPoint
                title="Modalità In guardia"
                text="Mentre sei in turno la Home mostra il tempo rimasto, i codici già inseriti e il pulsante rapido per un nuovo servizio."
              />
              <TutorialPoint
                title="Interventi 118 e secondari"
                text="I nuovi interventi partono con i codici più comuni preimpostati (Verde, K, 19, 16, 66). Presidi avanzati solo su MSA."
              />
            </div>
          </>
        )}

        {step === 2 && (
          <>
            <header className="space-y-1.5 text-center">
              <p className="text-xs font-bold tracking-wide uppercase" style={{ color: 'var(--cv-primary)' }}>
                Calendario
              </p>
              <h1 className="text-2xl font-bold tracking-tight">Turnazione e guardie extra</h1>
              <p className="text-sm leading-relaxed" style={{ color: 'var(--cv-on-surface-variant)' }}>
                I tuoi turni regolari compaiono da soli; su ogni giorno puoi aggiungere extra o segnare assenze.
              </p>
            </header>

            <div
              className="rounded-2xl p-4 border space-y-3"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <div className="flex items-center justify-between text-xs font-semibold">
                <span className="inline-flex items-center gap-1.5">
                  <Calendar size={15} style={{ color: 'var(--cv-primary)' }} />
                  Settimana tipo
                </span>
                <span style={{ color: 'var(--cv-on-surface-variant)' }}>Colori per servizio</span>
              </div>

              <div className="grid grid-cols-7 gap-1.5">
                {(
                  [
                    { d: '12', cat: 'BASE_BLUE', isToday: false },
                    { d: '13', cat: 'EMPTY', isToday: false },
                    { d: '14', cat: 'AVANZATA_RED', isToday: true },
                    { d: '15', cat: 'EMPTY', isToday: false },
                    { d: '16', cat: 'SECONDARI_GREEN', isToday: false },
                    { d: '17', cat: 'ASSISTENZA_VIOLET', isToday: false },
                    { d: '18', cat: 'EMPTY', isToday: false },
                  ] as const
                ).map((c) => (
                  <div
                    key={c.d}
                    className="aspect-square rounded-lg flex items-center justify-center text-xs"
                    style={{
                      backgroundColor: pastelGridBgColor(c.cat, isDarkTheme, emptyDayBg),
                      color:
                        c.cat === 'EMPTY'
                          ? c.d === '18'
                            ? 'var(--cv-error)'
                            : 'var(--cv-on-surface)'
                          : '#FFFFFF',
                      border: c.isToday ? '1.6px solid var(--cv-primary)' : '1.6px solid transparent',
                      fontWeight: c.isToday || c.cat !== 'EMPTY' ? 700 : 400,
                    }}
                  >
                    {c.d}
                  </div>
                ))}
              </div>

              <div className="space-y-1.5 pt-0.5">
                <div className="grid grid-cols-2 gap-1.5">
                  <span
                    className="text-center py-2 rounded-xl border text-[11px] font-semibold"
                    style={{ borderColor: 'var(--cv-border)' }}
                  >
                    + Festivo
                  </span>
                  <span
                    className="text-center py-2 rounded-xl border text-[11px] font-semibold"
                    style={{ borderColor: 'var(--cv-border)' }}
                  >
                    + Supporto
                  </span>
                </div>
                <span
                  className="block text-center py-2 rounded-xl border text-[11px] font-semibold"
                  style={{ borderColor: assColor, color: assColor }}
                >
                  + Assistenza sanitaria (evento)
                </span>
              </div>
            </div>

            <div
              className="rounded-2xl p-4 border space-y-2.5"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <TutorialPoint
                title="Rotazione automatica"
                text="Notturne a 9 squadre, Squadra del sabato e festività sono già calcolati nel calendario."
              />
              <TutorialPoint
                title="Aggiunta guardie extra"
                text="Tocca un giorno per aggiungere un festivo diurno, un supporto ad un'altra squadra o un'assistenza sanitaria a un evento."
              />
              <TutorialPoint
                title="Assenze e storici"
                text="Puoi segnare un turno come Assente e aprire qualsiasi guardia passata per consultarla o modificarla."
              />
            </div>
          </>
        )}

        {step === 3 && (
          <>
            <header className="space-y-1.5 text-center">
              <p className="text-xs font-bold tracking-wide uppercase" style={{ color: 'var(--cv-primary)' }}>
                Consultazione e analisi
              </p>
              <h1 className="text-2xl font-bold tracking-tight">Codici 118 e Statistiche</h1>
              <p className="text-sm leading-relaxed" style={{ color: 'var(--cv-on-surface-variant)' }}>
                Tutto consultabile offline durante il servizio, con grafici ed export pronti da condividere.
              </p>
            </header>

            <div
              className="rounded-2xl p-4 border space-y-3"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <div
                className="flex items-center gap-2 px-3 py-2 rounded-xl border text-xs"
                style={{
                  backgroundColor: 'var(--cv-bg)',
                  borderColor: 'var(--cv-border)',
                  color: 'var(--cv-on-surface-variant)',
                }}
              >
                <Search size={14} />
                <span>Cerca &ldquo;infarto&rdquo;, &ldquo;019&rdquo;, &ldquo;SpO2&rdquo;...</span>
              </div>

              <div className="space-y-1.5">
                <div className="flex items-center justify-between text-xs font-semibold">
                  <span className="inline-flex items-center gap-1.5">
                    <BarChart3 size={14} style={{ color: 'var(--cv-primary)' }} />
                    Basi vs Avanzate
                  </span>
                  <span
                    className="px-2 py-0.5 rounded-md text-[10px] font-bold"
                    style={{ backgroundColor: 'var(--cv-selected)', color: 'var(--cv-on-selected)' }}
                  >
                    Esporta PNG / PDF
                  </span>
                </div>
                <div className="w-full h-3.5 rounded-full overflow-hidden flex gap-0.5">
                  <div className="h-full" style={{ flex: 5, backgroundColor: baseColor }} />
                  <div className="h-full" style={{ flex: 3, backgroundColor: advColor }} />
                  <div className="h-full" style={{ flex: 2, backgroundColor: secColor }} />
                </div>
              </div>
            </div>

            <div
              className="rounded-2xl p-4 border space-y-2.5"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <TutorialPoint
                icon={<BookOpen size={17} style={{ color: 'var(--cv-primary)' }} />}
                title="Tabella Codici & Parametri"
                text="Accesso rapido dalla Home: patologie Tab. A/B, prestazioni Base Tab. D, dinamiche, località e parametri vitali Adulto/Pediatrico."
              />
              <TutorialPoint
                icon={<BarChart3 size={17} style={{ color: 'var(--cv-primary)' }} />}
                title="Statistiche per periodo"
                text="Filtra per Totale, Anno o Mese per vedere medie, codici chiamata/rientro, presidi e prestazioni più usati."
              />
              <TutorialPoint
                title="Export offline"
                text="Da Statistiche o dalla singola guardia puoi generare riepiloghi grafici PNG o report PDF A4 multi-pagina."
              />
            </div>
          </>
        )}

        {step === 4 && (
          <>
            <header className="space-y-1.5 text-center">
              <p className="text-xs font-bold tracking-wide uppercase" style={{ color: 'var(--cv-primary)' }}>
                Strumenti extra
              </p>
              <h1 className="text-2xl font-bold tracking-tight">Tessere, DPI e Impostazioni</h1>
              <p className="text-sm leading-relaxed" style={{ color: 'var(--cv-on-surface-variant)' }}>
                Tutto il resto lo trovi toccando l&apos;icona Impostazioni in alto a destra nella Home.
              </p>
            </header>

            <div className="space-y-2.5">
              <div
                className="rounded-2xl p-3.5 border flex items-start gap-3"
                style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
              >
                <div
                  className="w-9 h-9 rounded-xl flex items-center justify-center shrink-0"
                  style={{
                    backgroundColor: 'var(--cv-primary-container)',
                    color: 'var(--cv-on-primary-container)',
                  }}
                >
                  <CreditCard size={18} />
                </div>
                <div className="min-w-0">
                  <p className="text-sm font-bold">Tessere</p>
                  <p className="text-xs mt-0.5 leading-snug" style={{ color: 'var(--cv-on-surface-variant)' }}>
                    Conserva scadenze, numeri e foto di brevetti BLSD, DAE, LUCAS, patente o tessera socio.
                  </p>
                </div>
              </div>

              <div
                className="rounded-2xl p-3.5 border flex items-start gap-3"
                style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
              >
                <div
                  className="w-9 h-9 rounded-xl flex items-center justify-center shrink-0"
                  style={{
                    backgroundColor: 'var(--cv-primary-container)',
                    color: 'var(--cv-on-primary-container)',
                  }}
                >
                  <Shirt size={18} />
                </div>
                <div className="min-w-0">
                  <p className="text-sm font-bold">Equipaggiamento &amp; DPI</p>
                  <p className="text-xs mt-0.5 leading-snug" style={{ color: 'var(--cv-on-surface-variant)' }}>
                    Checklist divisa prima della guardia collegata al conteggio lavaggi e manutenzione DPI.
                  </p>
                </div>
              </div>

              <div
                className="rounded-2xl p-3.5 border flex items-start gap-3"
                style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
              >
                <div
                  className="w-9 h-9 rounded-xl flex items-center justify-center shrink-0"
                  style={{
                    backgroundColor: 'var(--cv-primary-container)',
                    color: 'var(--cv-on-primary-container)',
                  }}
                >
                  {isTpp ? <GraduationCap size={18} /> : <HardDrive size={18} />}
                </div>
                <div className="min-w-0">
                  <p className="text-sm font-bold">
                    {isTpp ? 'Tirocinio TPP (100h)' : 'Backup .json e Profilo'}
                  </p>
                  <p className="text-xs mt-0.5 leading-snug" style={{ color: 'var(--cv-on-surface-variant)' }}>
                    {isTpp
                      ? 'Traccia le ore verso le 100h, compila o scansiona le schede di valutazione 4×4 ed esporta il Registro TPP in PDF.'
                      : 'Da Impostazioni puoi scaricare o caricare il backup .json, cambiare tema chiaro/scuro, ente, qualifica e squadra.'}
                  </p>
                </div>
              </div>
            </div>
          </>
        )}
      </main>

      <footer className="safe-bottom-pad pt-2 space-y-3">
        <div className="flex items-center justify-center gap-1.5">
          {Array.from({ length: TOTAL_SLIDES }, (_, idx) => {
            const active = idx === step;
            return (
              <button
                key={idx}
                type="button"
                aria-label={`Vai alla schermata ${idx + 1}`}
                onClick={() => goToStep(idx)}
                className="py-2 px-0.5 flex items-center justify-center"
              >
                <span
                  className="h-2 rounded-full transition-all duration-300"
                  style={{
                    width: active ? 22 : 8,
                    backgroundColor: active
                      ? 'var(--cv-selected)'
                      : 'color-mix(in srgb, var(--cv-on-surface-variant) 30%, transparent)',
                  }}
                />
              </button>
            );
          })}
        </div>

        <button
          type="button"
          disabled={finishing}
          onClick={handleNext}
          className="w-full py-3 rounded-xl text-sm font-bold inline-flex items-center justify-center gap-1.5 transition-opacity active:opacity-80 disabled:opacity-50"
          style={{
            backgroundColor: 'var(--cv-primary)',
            color: 'var(--cv-on-primary)',
          }}
        >
          {step < TOTAL_SLIDES - 1 ? (
            <>
              Avanti
              <ChevronRight size={17} />
            </>
          ) : finishing ? (
            'Apertura...'
          ) : (
            'Inizia'
          )}
        </button>

        {step < TOTAL_SLIDES - 1 && (
          <button
            type="button"
            disabled={finishing}
            onClick={finish}
            className="w-full py-2 rounded-xl text-xs font-semibold transition-opacity active:opacity-60 disabled:opacity-50"
            style={{ color: 'var(--cv-on-surface-variant)' }}
          >
            Salta tutorial
          </button>
        )}
      </footer>
    </div>
  );
}

function TutorialPoint({
  icon,
  title,
  text,
}: {
  icon?: React.ReactNode;
  title: string;
  text: string;
}) {
  return (
    <div className="flex items-start gap-2.5">
      {icon ? (
        <span className="shrink-0 mt-0.5">{icon}</span>
      ) : (
        <span
          className="w-2 h-2 rounded-full shrink-0 mt-1.5"
          style={{ backgroundColor: 'var(--cv-primary)' }}
        />
      )}
      <div className="min-w-0">
        <p className="text-xs font-bold">{title}</p>
        <p className="text-[11px] leading-snug mt-0.5" style={{ color: 'var(--cv-on-surface-variant)' }}>
          {text}
        </p>
      </div>
    </div>
  );
}
