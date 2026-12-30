import { ShieldAlert, X } from 'lucide-react';
import type { BackupReminderMeta } from '../../data/models.ts';
import { addDays, diffDays, isValidIsoDate, type IsoDate } from '../../data/schedule/dateUtils.ts';

const SNOOZE_UNTIL_KEY = 'cv_diario_backup_snooze_until';
const SNOOZE_DAYS = 7;

export function snoozeBackupReminder(todayIso: IsoDate): void {
  try {
    window.localStorage.setItem(SNOOZE_UNTIL_KEY, addDays(todayIso, SNOOZE_DAYS));
  } catch {
  }
}

export function clearBackupReminderSnooze(): void {
  try {
    window.localStorage.removeItem(SNOOZE_UNTIL_KEY);
  } catch {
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
  meta: BackupReminderMeta,
  todayIso: IsoDate
): boolean {
  if (shiftsCount === 0) return false;
  if (isBackupReminderSnoozed(todayIso)) return false;
  if (meta.shiftsSinceLastBackup >= 10) return true;
  if (!meta.lastBackupAtIso) return shiftsCount >= 10;
  const lastDate = meta.lastBackupAtIso.slice(0, 10);
  const days = diffDays(lastDate, todayIso);
  return days >= 30;
}

export function BackupReminderBanner({
  shiftsSinceLastBackup,
  onDownloadNow,
  onDismiss,
}: {
  shiftsSinceLastBackup: number;
  onDownloadNow: () => void;
  onDismiss: () => void;
}) {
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
          Salva una copia di sicurezza del diario (
          {shiftsSinceLastBackup > 0
            ? `${shiftsSinceLastBackup} nuove guardie senza backup`
            : 'più di 30 giorni dall’ultimo backup'}
          ).
        </p>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onDownloadNow}
            className="px-3 py-1.5 rounded-lg text-xs font-bold"
            style={{
              backgroundColor: 'var(--cv-selected)',
              color: 'var(--cv-on-selected)',
            }}
          >
            Scarica .json
          </button>
          <button
            type="button"
            onClick={onDismiss}
            className="px-2.5 py-1.5 rounded-lg text-xs font-medium"
            style={{ color: 'var(--cv-on-surface-variant)' }}
          >
            Più tardi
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
