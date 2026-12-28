import { useMemo, useRef, useState } from 'react';
import { MAX_BACKUP_JSON_CHARS } from '../../data/backup/backupManager.ts';
import {
  VOLONTARIO_ROLES,
  volontarioRoleFromCode,
  type VolontarioRoleCode,
} from '../../data/catalog/cvTorinoCatalog.ts';
import { formatDateIt, todayIsoDate, type IsoDate } from '../../data/schedule/dateUtils.ts';
import {
  ALL_SQUADS,
  DEFAULT_SQUAD_NUMBER,
  isSaturdaySquad,
  squadShortLabel,
  upcomingScheduledShifts,
} from '../../data/schedule/shiftScheduleEngine.ts';
import { clearBackupReminderSnooze } from '../components/BackupReminderBanner.tsx';

export function OnboardingScreen({
  todayIso,
  onComplete,
  onImportBackup,
  onImportedSuccess,
}: {
  todayIso?: IsoDate;
  onComplete: (
    userName: string,
    squadNumber: number,
    defaultRole: VolontarioRoleCode
  ) => Promise<void>;
  onImportBackup: (rawJson: string) => Promise<number>;
  onImportedSuccess: () => void;
}) {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [userName, setUserName] = useState('');
  const [selectedRole, setSelectedRole] = useState<VolontarioRoleCode>('MILITE');
  const [selectedSquad, setSelectedSquad] = useState<number>(DEFAULT_SQUAD_NUMBER);
  const [importError, setImportError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const activeRole = volontarioRoleFromCode(selectedRole);
  const effectiveToday = todayIso ?? todayIsoDate();
  const previewShifts = useMemo(
    () => upcomingScheduledShifts(effectiveToday, 2, selectedSquad),
    [effectiveToday, selectedSquad]
  );

  const handleComplete = async () => {
    if (busy) return;
    setImportError(null);
    setBusy(true);
    try {
      await onComplete(userName, selectedSquad, selectedRole);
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
          Croce Verde Torino
        </p>
        <h1 className="text-2xl font-bold tracking-tight">Configurazione iniziale</h1>
        <p className="text-sm leading-relaxed" style={{ color: 'var(--cv-on-surface-variant)' }}>
          Imposta il tuo profilo locale oppure carica una configurazione salvata in precedenza
          (.json). Tutti i dati restano esclusivamente sul tuo dispositivo.
        </p>
      </header>

      <section
        className="rounded-2xl p-4 border space-y-3.5"
        style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
      >
        <h2 className="text-base font-semibold">Nuova configurazione</h2>

        <div className="space-y-1">
          <label
            htmlFor="onboarding-name"
            className="text-xs font-semibold block"
            style={{ color: 'var(--cv-on-surface-variant)' }}
          >
            Nome
          </label>
          <input
            id="onboarding-name"
            type="text"
            value={userName}
            onChange={(e) => setUserName(e.target.value)}
            placeholder="Lascia vuoto per mostrare solo Ciao"
            className="w-full px-3.5 py-2.5 rounded-xl border outline-none text-[16px]"
            style={{
              backgroundColor: 'var(--cv-bg)',
              borderColor: 'var(--cv-border)',
              color: 'var(--cv-on-surface)',
            }}
          />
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
