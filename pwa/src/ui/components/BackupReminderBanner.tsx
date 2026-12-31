import { ShieldAlert, X } from 'lucide-react';
import type { BackupReminderMeta } from '../../data/models.ts';
import { addDays, diffDays, isValidIsoDate, type IsoDate } from '../../data/schedule/dateUtils.ts';

const SNOOZE_UNTIL_KEY = 'cv_diario_backup_snooze_until';
const FIRST_DATA_SEEN_KEY = 'cv_diario_first_data_iso';
const SNOOZE_DAYS = 7;
export const SHIFTS_THRESHOLD = 5;
export const FIRST_BACKUP_DAYS = 14;
export const PERIODIC_BACKUP_DAYS = 21;

export function snoozeBackupReminder(todayIso: IsoDate): void {
  try {
    window.localStorage.setItem(SNOOZE_UNTIL_KEY, addDays(todayIso, SNOOZE_DAYS));
  } catch {
  }
}

export function clearBackupReminderSnooze(): void {
  try {
    window.localStorage.removeItem(SNOOZE_UNTIL_KEY);
    window.localStorage.removeItem(FIRST_DATA_SEEN_KEY);
  } catch {
  }
}

function getOrRecordFirstDataDate(todayIso: IsoDate): IsoDate {
  try {
    const stored = window.localStorage.getItem(FIRST_DATA_SEEN_KEY);
    if (stored && isValidIsoDate(stored) && stored <= todayIso) {
      return stored;
    }
    window.localStorage.setItem(FIRST_DATA_SEEN_KEY, todayIso);
    return todayIso;
  } catch {
    return todayIso;
  }
}

function isBackupReminderSnoozed(todayIso: IsoDate): boolean {
  try {
    const snoozeUntil = window.localStorage.getItem(SNOOZE_UNTIL_KEY);
    if (!snoozeUntil || !isValidIsoDate(snoozeUntil)) return false;
    return todayIso < snoozeUntil;
  } catch {
    return false;
  }
}

export function shouldShowBackupReminder(
  shiftsCount: number,
  walletCardsCount: number,
  meta: BackupReminderMeta,
  todayIso: IsoDate
): boolean {
  if (shiftsCount === 0 && walletCardsCount === 0) return false;
  if (isBackupReminderSnoozed(todayIso)) return false;
  if (meta.shiftsSinceLastBackup >= SHIFTS_THRESHOLD) return true;
  if (!meta.lastBackupAtIso) {
    if (shiftsCount >= SHIFTS_THRESHOLD) return true;
    return diffDays(getOrRecordFirstDataDate(todayIso), todayIso) >= FIRST_BACKUP_DAYS;
  }
  const lastDate = meta.lastBackupAtIso.slice(0, 10);
  if (!isValidIsoDate(lastDate)) return false;
  return diffDays(lastDate, todayIso) >= PERIODIC_BACKUP_DAYS;
}

export function BackupReminderBanner({
  shiftsSinceLastBackup,
  hasPreviousBackup,
  busy = false,
  onDownloadNow,
  onDismiss,
}: {
  shiftsSinceLastBackup: number;
  hasPreviousBackup: boolean;
  busy?: boolean;
  onDownloadNow: () => void;
  onDismiss: () => void;
}) {
  const reasonText = !hasPreviousBackup
    ? shiftsSinceLastBackup > 0
      ? `${shiftsSinceLastBackup === 1 ? '1 guardia' : `${shiftsSinceLastBackup} guardie`} senza ancora un backup`
      : 'nessun backup salvato finora'
    : shiftsSinceLastBackup >= SHIFTS_THRESHOLD
      ? `${shiftsSinceLastBackup} nuove guardie dall’ultimo backup`
      : `più di ${PERIODIC_BACKUP_DAYS} giorni dall’ultimo backup`;

  return (
    <section
      className="rounded-2xl p-3.5 border flex items-start gap-2.5"
      style={{
        backgroundColor: 'rgba(249, 168, 37, 0.12)',
        borderColor: 'rgba(249, 168, 37, 0.45)',
      }}
    >
      <ShieldAlert size={18} style={{ color: '#F9A825' }} className="shrink-0 mt-0.5" />
      <div className="flex-1 min-w-0 space-y-2">
        <p className="text-xs font-semibold leading-snug">
          Ricordati di salvare una copia di InGuardia ({reasonText}).
        </p>
        <div className="flex items-center gap-2">
          <button
            type="button"
            disabled={busy}
            onClick={onDownloadNow}
            className="px-3 py-1.5 rounded-lg text-xs font-bold disabled:opacity-60"
            style={{
              backgroundColor: 'var(--cv-selected)',
              color: 'var(--cv-on-selected)',
            }}
          >
            {busy ? 'Esporto...' : 'Scarica .json'}
          </button>
          <button
            type="button"
            onClick={onDismiss}
            className="px-2.5 py-1.5 rounded-lg text-xs font-medium"
            style={{ color: 'var(--cv-on-surface-variant)' }}
          >
            Tra {SNOOZE_DAYS} giorni
          </button>
        </div>
      </div>
      <button
        type="button"
        onClick={onDismiss}
        className="min-w-[40px] min-h-[40px] -m-1.5 flex items-center justify-center rounded-full"
        aria-label="Chiudi promemoria backup"
        style={{ color: 'var(--cv-on-surface-variant)' }}
      >
        <X size={16} />
      </button>
    </section>
  );
}
