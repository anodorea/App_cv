import { ShieldAlert } from 'lucide-react';
import { MAX_BACKUP_JSON_CHARS } from '../../data/backup/backupManager.ts';
import {
  VOLONTARIO_ROLES,
  volontarioRoleFromCode,
  type VolontarioRoleCode,
} from '../../data/catalog/cvTorinoCatalog.ts';
import { applyAccentToDom } from '../../data/db/cvRepository.ts';
import { formatDateIt, todayIsoDate, type IsoDate } from '../../data/schedule/dateUtils.ts';
import {
  ALL_SQUADS,
  DEFAULT_SQUAD_NUMBER,
  isSaturdaySquad,
  squadShortLabel,
  upcomingScheduledShifts,
} from '../../data/schedule/shiftScheduleEngine.ts';
import {
  CROCE_ROSSA_NAME,
  DEFAULT_ORGANIZATION_NAME,
  formatOrgHeaderLabel,
  resolveOrgAccent,
  type OrgChoiceMode,
} from '../../data/theme/orgTheme.ts';
import { clearBackupReminderSnooze } from '../components/BackupReminderBanner.tsx';
import { useEffect, useMemo, useRef, useState } from 'react';

export function OnboardingScreen({
  todayIso,
  isDarkTheme,
  onComplete,
  onImportBackup,
  onImportedSuccess,
}: {
  todayIso?: IsoDate;
  isDarkTheme: boolean;
  onComplete: (
    userName: string,
    squadNumber: number,
    defaultRole: VolontarioRoleCode,
    organizationName: string
  ) => Promise<void>;
  onImportBackup: (rawJson: string) => Promise<number>;
  onImportedSuccess: () => void;
}) {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const nameInputRef = useRef<HTMLInputElement | null>(null);
  const [userName, setUserName] = useState('');
  const [orgMode, setOrgMode] = useState<OrgChoiceMode>('CV_TORINO');
  const [customOrgName, setCustomOrgName] = useState('');
  const [nameError, setNameError] = useState<string | null>(null);
  const [selectedRole, setSelectedRole] = useState<VolontarioRoleCode>('MILITE');
  const [selectedSquad, setSelectedSquad] = useState<number>(DEFAULT_SQUAD_NUMBER);
  const [importError, setImportError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const effectiveOrgName =
    orgMode === 'CV_TORINO'
      ? DEFAULT_ORGANIZATION_NAME
      : orgMode === 'CROCE_ROSSA'
        ? CROCE_ROSSA_NAME
        : customOrgName.trim() || DEFAULT_ORGANIZATION_NAME;
  const liveAccent = resolveOrgAccent(effectiveOrgName);

  useEffect(() => {
    applyAccentToDom(liveAccent, isDarkTheme, false);
  }, [liveAccent, isDarkTheme]);

  const activeRole = volontarioRoleFromCode(selectedRole);
  const effectiveToday = todayIso ?? todayIsoDate();
  const previewShifts = useMemo(
    () => upcomingScheduledShifts(effectiveToday, 2, selectedSquad),
    [effectiveToday, selectedSquad]
  );

  const handleComplete = async () => {
    if (busy) return;
    if (!userName.trim()) {
      setNameError('Inserisci il tuo nome per continuare.');
      nameInputRef.current?.focus();
      return;
    }
    setNameError(null);
    setImportError(null);
    setBusy(true);
    try {
      await onComplete(userName, selectedSquad, selectedRole, effectiveOrgName);
    } catch (err) {
      setImportError(
        err instanceof Error ? err.message : 'Errore nel salvataggio della configurazione.'
      );
      setBusy(false);
    }
  };

  const handleFileChange = async (file: File) => {
    setImportError(null);
    if (file.size > MAX_BACKUP_JSON_CHARS) {
      setImportError('File non valido: dimensione massima 25 MB.');
      return;
    }
    setBusy(true);
    try {
      const raw = await file.text();
      await onImportBackup(raw);
      clearBackupReminderSnooze();
      onImportedSuccess();
    } catch (err) {
      setImportError(
        `File non valido: ${err instanceof Error ? err.message : 'errore lettura JSON'}`
      );
    } finally {
      setBusy(false);
    }
  };

  return (
    <div
      className="min-h-dvh safe-top-pad-lg safe-bottom-pad px-5 max-w-lg mx-auto space-y-5"
      style={{ backgroundColor: 'var(--cv-bg)', color: 'var(--cv-on-bg)' }}
    >
      <header className="space-y-1.5">
        <p className="text-sm font-semibold" style={{ color: 'var(--cv-primary)' }}>
          {formatOrgHeaderLabel(effectiveOrgName)}
        </p>
        <h1 className="text-2xl font-bold tracking-tight">Configurazione iniziale</h1>
        <p className="text-sm leading-relaxed" style={{ color: 'var(--cv-on-surface-variant)' }}>
          Imposta nome, associazione, ruolo e squadra oppure importa un backup (.json). I dati restano
          salvati in locale sul dispositivo.
        </p>
      </header>

      <section
        className="rounded-2xl p-4 border space-y-3.5"
        style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
      >
        <h2 className="text-base font-semibold">Nuova configurazione</h2>

        <div className="space-y-1">
          <div className="flex items-center justify-between gap-2">
            <label
              htmlFor="onboarding-name"
              className="text-xs font-semibold block"
              style={{ color: 'var(--cv-on-surface-variant)' }}
            >
              Nome
            </label>
            <span className="text-[11px] font-medium" style={{ color: 'var(--cv-primary)' }}>
              Obbligatorio
            </span>
          </div>
          <input
            ref={nameInputRef}
            id="onboarding-name"
            type="text"
            required
            aria-invalid={nameError !== null}
            value={userName}
            onChange={(e) => {
              setUserName(e.target.value);
              if (nameError && e.target.value.trim()) {
                setNameError(null);
              }
            }}
            placeholder="Il tuo nome"
            className="w-full px-3.5 py-2.5 rounded-xl border outline-none text-[16px]"
            style={{
              backgroundColor: 'var(--cv-bg)',
              borderColor: nameError ? 'var(--cv-error)' : 'var(--cv-border)',
              color: 'var(--cv-on-surface)',
            }}
          />
          {nameError && (
            <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
              {nameError}
            </p>
          )}
        </div>

        <div className="space-y-2">
          <p className="text-xs font-semibold" style={{ color: 'var(--cv-on-surface)' }}>
            Associazione / Tema
          </p>
          <div className="flex flex-wrap gap-1.5">
            {(
              [
                { mode: 'CV_TORINO', label: DEFAULT_ORGANIZATION_NAME, swatch: '#047857' },
                { mode: 'CROCE_ROSSA', label: CROCE_ROSSA_NAME, swatch: '#C62828' },
                { mode: 'OTHER', label: 'Altro', swatch: '#047857' },
              ] as const
            ).map((opt) => {
              const active = orgMode === opt.mode;
              return (
                <button
                  key={opt.mode}
                  type="button"
                  onClick={() => setOrgMode(opt.mode)}
                  className="px-2.5 py-1.5 rounded-xl text-xs font-semibold border inline-flex items-center gap-1.5 transition-colors"
                  style={{
                    backgroundColor: active ? 'var(--cv-selected)' : 'var(--cv-surface-variant)',
                    color: active ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                    borderColor: active ? 'var(--cv-selected)' : 'var(--cv-border)',
                  }}
                >
                  <span
                    className="w-2.5 h-2.5 rounded-full shrink-0"
                    style={{
                      backgroundColor: opt.swatch,
                      outline: active ? '1.5px solid rgba(255,255,255,0.85)' : 'none',
                    }}
                  />
                  {opt.label}
                </button>
              );
            })}
          </div>

          {orgMode === 'OTHER' && (
            <div className="space-y-1 pt-0.5">
              <input
                id="onboarding-org"
                type="text"
                value={customOrgName}
                onChange={(e) => setCustomOrgName(e.target.value)}
                placeholder="Es. Croce Bianca, PA, 118..."
                className="w-full px-3.5 py-2.5 rounded-xl border outline-none text-[16px]"
                style={{
                  backgroundColor: 'var(--cv-bg)',
                  borderColor: 'var(--cv-border)',
                  color: 'var(--cv-on-surface)',
                }}
              />
              <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
                Se lasciato vuoto, rimane CVTO.
              </p>
            </div>
          )}
        </div>

        <div className="space-y-2">
          <p className="text-xs font-semibold" style={{ color: 'var(--cv-on-surface)' }}>
            Qualifica / Ruolo
          </p>
          <div className="flex flex-wrap gap-2">
            {VOLONTARIO_ROLES.map((r) => {
              const active = r.code === selectedRole;
              return (
                <button
                  key={r.code}
                  type="button"
                  onClick={() => setSelectedRole(r.code)}
                  className="px-3 py-1.5 rounded-xl text-xs font-semibold border transition-colors"
                  style={{
                    backgroundColor: active ? 'var(--cv-selected)' : 'var(--cv-surface-variant)',
                    color: active ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                    borderColor: active ? 'var(--cv-selected)' : 'var(--cv-border)',
                  }}
                >
                  {r.shortLabel}
                </button>
              );
            })}
          </div>
          <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
            {activeRole.label} • {activeRole.subtitle}
          </p>
        </div>

        <div className="space-y-2">
          <p className="text-xs font-semibold" style={{ color: 'var(--cv-on-surface)' }}>
            Seleziona la tua squadra
          </p>
          <div className="flex flex-wrap gap-2">
            {ALL_SQUADS.map((sq) => {
              const active = sq === selectedSquad;
              return (
                <button
                  key={sq}
                  type="button"
                  onClick={() => setSelectedSquad(sq)}
                  className="px-3 py-1.5 rounded-xl text-xs font-semibold border transition-colors"
                  style={{
                    backgroundColor: active ? 'var(--cv-selected)' : 'var(--cv-surface-variant)',
                    color: active ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                    borderColor: active ? 'var(--cv-selected)' : 'var(--cv-border)',
                  }}
                >
                  {squadShortLabel(sq)}
                </button>
              );
            })}
          </div>
        </div>

        <div className="space-y-1 pt-0.5">
          <p className="text-xs font-semibold" style={{ color: 'var(--cv-primary)' }}>
            {isSaturdaySquad(selectedSquad)
              ? 'Prossime guardie (Squadra del sabato):'
              : `Prossime guardie (Squadra ${selectedSquad}):`}
          </p>
          {previewShifts.map((n) => (
            <p
              key={`${n.dateIso}-${n.kind}`}
              className="text-xs"
              style={{ color: 'var(--cv-on-surface-variant)' }}
            >
              • {formatDateIt(n.dateIso)} ({n.startTime}–{n.endTime})
              {n.kind === 'FESTIVA_DIURNA' ? ' • Festivo diurno' : ''}
            </p>
          ))}
        </div>

        <div
          className="rounded-xl p-3 border flex items-start gap-2.5"
          style={{
            backgroundColor: 'rgba(249, 168, 37, 0.12)',
            borderColor: 'rgba(249, 168, 37, 0.42)',
          }}
        >
          <ShieldAlert size={17} style={{ color: '#F9A825' }} className="shrink-0 mt-0.5" />
          <div className="space-y-0.5 min-w-0">
            <p className="text-xs font-bold">Backup manuale</p>
            <p className="text-[11px] leading-snug" style={{ color: 'var(--cv-on-surface-variant)' }}>
              I dati restano salvati solo nella memoria del browser su questo dispositivo (nessun
              cloud o account). Se svuoti i dati del browser, rimuovi l&apos;app o cambi
              dispositivo potresti perderli: esporta ogni tanto il file .json da{' '}
              <strong>Impostazioni → Scarica profilo</strong> e conservalo al sicuro (es. Drive,
              iCloud o file locali).
            </p>
          </div>
        </div>

        <button
          type="button"
          disabled={busy}
          onClick={() => void handleComplete()}
          className="w-full py-3 rounded-xl text-sm font-bold transition-opacity active:opacity-80 disabled:opacity-50"
          style={{
            backgroundColor: 'var(--cv-primary)',
            color: 'var(--cv-on-primary)',
          }}
        >
          Inizia
        </button>
      </section>

      <section
        className="rounded-2xl p-4 border space-y-2.5"
        style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
      >
        <h2 className="text-base font-semibold">Carica configurazione esistente</h2>
        <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
          Hai già un file di backup esportato da un altro dispositivo?
        </p>
        <button
          type="button"
          disabled={busy}
          onClick={() => fileInputRef.current?.click()}
          className="w-full py-2.5 rounded-xl text-sm font-semibold border transition-opacity active:opacity-75"
          style={{
            backgroundColor: 'var(--cv-surface-variant)',
            borderColor: 'var(--cv-border)',
            color: 'var(--cv-on-surface)',
          }}
        >
          Carica file profilo (.json)
        </button>
        <input
          ref={fileInputRef}
          type="file"
          accept=".json,application/json,text/plain"
          className="hidden"
          onChange={(e) => {
            const f = e.target.files?.[0];
            if (f) void handleFileChange(f);
            e.target.value = '';
          }}
        />
        {importError && (
          <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
            {importError}
          </p>
        )}
      </section>
    </div>
  );
}
