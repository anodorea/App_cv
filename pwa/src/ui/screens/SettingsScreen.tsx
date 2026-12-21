import { ChevronRight, Moon, Smartphone, Sun } from 'lucide-react';
import { useRef, useState } from 'react';
import {
  decodeBackupPayload,
  exportFullBackupJson,
  importFullBackupJson,
  MAX_BACKUP_JSON_CHARS,
} from '../../data/backup/backupManager.ts';
import {
  markBackupCompletedNow,
  updateExpiryNotifications,
  updateHomeSummaryPeriod,
  updatePreShiftNotifications,
  updateThemeMode,
} from '../../data/db/cvRepository.ts';
import { shareOrDownloadBlob } from '../../data/export/reportShareIO.ts';
import { useModalLock } from '../../hooks/useModalLock.ts';
import type { GearTrackerState } from '../../data/gear/gearTracker.ts';
import {
  HOME_SUMMARY_PERIOD_OPTIONS,
  THEME_MODE_LABELS,
  type AppSettings,
  type AppThemeMode,
  type BackupReminderMeta,
  type ShiftWithDetails,
  type WalletCardEntity,
} from '../../data/models.ts';
import {
  formatDateIt,
  isValidIsoDate,
  todayIsoDate,
  type IsoDate,
} from '../../data/schedule/dateUtils.ts';
import { formatLeadMinutes } from '../../data/schedule/nextShiftResolver.ts';
import { CvCompactTopBar, CvSegmentedTabs } from '../components/CvComponents.tsx';
import { CV_GREEN_SELECTED } from '../themeColors.ts';

const PRE_SHIFT_LEAD_OPTIONS = [30, 60, 120, 180] as const;
const EXPIRY_LEAD_OPTIONS = [7, 14, 30, 60] as const;

export function SettingsScreen({
  settings,
  allShifts,
  walletCards,
  gearState,
  backupMeta,
  todayIso: propTodayIso,
  isDarkTheme,
  onBack,
  onOpenProfile,
  onOpenWallet,
  onOpenGearTracker,
  onOpenInfo,
}: {
  settings: AppSettings;
  allShifts: ShiftWithDetails[];
  walletCards: WalletCardEntity[];
  gearState: GearTrackerState;
  backupMeta: BackupReminderMeta;
  todayIso?: IsoDate;
  isDarkTheme: boolean;
  onBack: () => void;
  onOpenProfile: () => void;
  onOpenWallet: () => void;
  onOpenGearTracker: () => void;
  onOpenInfo: () => void;
}) {
  const fileRef = useRef<HTMLInputElement | null>(null);
  const [backupBusy, setBackupBusy] = useState(false);
  const [backupFeedback, setBackupFeedback] = useState<{ text: string; isError: boolean } | null>(
    null
  );
  const [pendingImport, setPendingImport] = useState<{
    raw: string;
    shiftCount: number;
    cardCount: number;
  } | null>(null);

  useModalLock(() => setPendingImport(null), pendingImport !== null);

  const todayIso = propTodayIso ?? todayIsoDate();

  const trimmedName = settings.userName.trim();
  const nameWords = trimmedName ? trimmedName.split(/\s+/).filter(Boolean) : [];
  const initials =
    nameWords.length >= 2
      ? `${nameWords[0][0] ?? ''}${nameWords[1][0] ?? ''}`.toUpperCase()
      : nameWords.length === 1
        ? nameWords[0].slice(0, 2).toUpperCase()
        : 'CV';

  const checklistTotal = gearState.checklist.length;
  const checklistReady = gearState.checklist.filter((c) => c.checked).length;
  const pendingGearCount = gearState.dpiItems.filter(
    (d) => d.needsMaintenance || d.washCount >= d.maxWashes
  ).length;
  const nearLimitGearCount = gearState.dpiItems.filter((d) => {
    const maxSafe = Math.max(1, d.maxWashes);
    return !d.needsMaintenance && d.washCount < maxSafe && d.washCount / maxSafe >= 0.8;
  }).length;

  const expiringCardsCount = walletCards.filter((c) => {
    if (!isValidIsoDate(c.expiryDateIso)) return false;
    return c.expiryDateIso < todayIso;
  }).length;

  const cycleTheme = () => {
    const order: AppThemeMode[] = ['DARK', 'LIGHT', 'SYSTEM'];
    const idx = order.indexOf(settings.themeMode);
    const next = order[(idx + 1) % order.length];
    void updateThemeMode(next);
  };

  const handleExport = async () => {
    if (backupBusy) return;
    setBackupBusy(true);
    try {
      const raw = await exportFullBackupJson();
      const blob = new Blob([raw], { type: 'application/json' });
      const status = await shareOrDownloadBlob({
        blob,
        filename: `diario_cv_torino_${todayIso}.json`,
        mimeType: 'application/json',
        title: 'Backup Diario CV Torino',
      });
      if (status === 'cancelled') {
        setBackupFeedback({ text: 'Esportazione annullata.', isError: false });
      } else {
        await markBackupCompletedNow();
        setBackupFeedback({ text: 'Profilo esportato in .json', isError: false });
      }
    } catch (err) {
      setBackupFeedback({
        text: err instanceof Error ? err.message : 'Errore esportazione',
        isError: true,
      });
    } finally {
      setBackupBusy(false);
    }
  };

  const commitImport = async (raw: string) => {
    setBackupBusy(true);
    try {
      const count = await importFullBackupJson(raw);
      setPendingImport(null);
      setBackupFeedback({ text: `Caricate ${count} guardie dal backup.`, isError: false });
    } catch (err) {
      setBackupFeedback({
        text: err instanceof Error ? err.message : 'File non valido',
        isError: true,
      });
    } finally {
      setBackupBusy(false);
    }
  };

  const handleImport = async (file: File) => {
    if (backupBusy) return;
    if (file.size > MAX_BACKUP_JSON_CHARS) {
      setBackupFeedback({ text: 'File troppo grande (max 25 MB).', isError: true });
      return;
    }
    try {
      const raw = await file.text();
      const decoded = decodeBackupPayload(raw);
      if (allShifts.length > 0 || walletCards.length > 0) {
        setPendingImport({
          raw,
          shiftCount: decoded.shifts.length,
          cardCount: decoded.walletCards.length,
        });
        return;
      }
      await commitImport(raw);
    } catch (err) {
      setBackupFeedback({
        text: err instanceof Error ? err.message : 'File non valido',
        isError: true,
      });
    }
  };

  const ThemeIcon =
    settings.themeMode === 'SYSTEM' ? Smartphone : isDarkTheme ? Moon : Sun;

  return (
    <div className="min-h-dvh safe-bottom-pad max-w-lg mx-auto">
      <CvCompactTopBar backLabel="Home" title="Impostazioni" onBack={onBack} />

      <div className="px-4 pt-3 space-y-3.5">
        <button
          type="button"
          onClick={onOpenProfile}
          className="w-full text-left rounded-2xl p-4 border flex items-center gap-4 active:opacity-85"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <div
            className="w-16 h-16 rounded-full overflow-hidden flex items-center justify-center text-lg font-bold shrink-0 border"
            style={{
              backgroundColor: 'var(--cv-primary-container)',
              color: 'var(--cv-on-primary-container)',
              borderColor: 'var(--cv-border)',
            }}
          >
            {settings.profilePhotoDataUrl ? (
              <img
                src={settings.profilePhotoDataUrl}
                alt="Foto profilo"
                className="w-full h-full object-cover"
              />
            ) : (
              initials
            )}
          </div>
          <h2 className="flex-1 min-w-0 text-xl font-bold truncate">
            {trimmedName || 'Volontario CV Torino'}
          </h2>
          <ChevronRight
            size={20}
            className="shrink-0"
            style={{ color: 'var(--cv-on-surface-variant)' }}
          />
        </button>

        <button
          type="button"
          onClick={onOpenWallet}
          className="w-full text-left rounded-2xl p-4 border flex items-center justify-between gap-2"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <div>
            <p className="text-sm font-bold">Tessere</p>
            <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
              {walletCards.length === 0
                ? 'Nessuna tessera salvata'
                : (() => {
                    const countLabel =
                      walletCards.length === 1 ? '1 tessera' : `${walletCards.length} tessere`;
                    if (expiringCardsCount > 0) {
                      const expLabel =
                        expiringCardsCount === 1
                          ? '1 scaduta'
                          : `${expiringCardsCount} scadute`;
                      return `${countLabel} (${expLabel})`;
                    }
                    return walletCards.length === 1
                      ? '1 tessera salvata'
                      : `${walletCards.length} tessere salvate`;
                  })()}
            </p>
          </div>
          <ChevronRight size={18} style={{ color: 'var(--cv-on-surface-variant)' }} />
        </button>

        <button
          type="button"
          onClick={onOpenGearTracker}
          className="w-full text-left rounded-2xl p-4 border flex items-center justify-between gap-2"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <div>
            <p className="text-[11px] font-semibold" style={{ color: 'var(--cv-primary)' }}>
              Strumenti
            </p>
            <p className="text-sm font-bold">Equipaggiamento &amp; DPI</p>
            <p
              className="text-xs"
              style={{
                color:
                  pendingGearCount > 0 || nearLimitGearCount > 0
                    ? '#F9A825'
                    : 'var(--cv-on-surface-variant)',
              }}
            >
              {pendingGearCount > 0
                ? `Checklist ${checklistReady}/${checklistTotal} • ${pendingGearCount} dotazioni da manutenere`
                : nearLimitGearCount > 0
                  ? `Checklist ${checklistReady}/${checklistTotal} • ${nearLimitGearCount} DPI vicini al limite`
                  : `Checklist ${checklistReady}/${checklistTotal} • DPI in regola`}
            </p>
          </div>
          <ChevronRight size={18} style={{ color: 'var(--cv-on-surface-variant)' }} />
        </button>

        <button
          type="button"
          onClick={cycleTheme}
          className="w-full text-left rounded-2xl p-4 border flex items-center justify-between gap-2"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <span className="text-sm font-bold">Modalità</span>
          <span
            className="text-xs font-semibold flex items-center gap-1.5"
            style={{ color: 'var(--cv-primary)' }}
          >
            <ThemeIcon size={15} />
            Default: {THEME_MODE_LABELS[settings.themeMode]}
          </span>
        </button>

        <section
          className="rounded-2xl p-4 border space-y-2.5"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <h2 className="text-sm font-bold">Periodo riepilogo Home</h2>
          <CvSegmentedTabs
            options={HOME_SUMMARY_PERIOD_OPTIONS.map((o) => ({ value: o.code, label: o.label }))}
            selected={settings.homeSummaryPeriod}
            onSelect={(p) => void updateHomeSummaryPeriod(p)}
          />
        </section>

        <section
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <div>
            <h2 className="text-sm font-bold">Promemoria Calendario (.ics)</h2>
            <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
              Anticipo predefinito per gli allarmi VALARM nei file .ics esportati verso Calendario iOS
            </p>
          </div>

          <div className="space-y-1.5">
            <p className="text-xs font-semibold">Pre-guardia</p>
            <div className="flex flex-wrap gap-1.5">
              {PRE_SHIFT_LEAD_OPTIONS.map((mins) => {
                const active = settings.preShiftNotifyMinutes === mins;
                return (
                  <button
                    key={mins}
                    type="button"
                    onClick={() => void updatePreShiftNotifications(settings.preShiftNotifyEnabled, mins)}
                    className="px-3 py-1.5 rounded-lg text-xs font-semibold border"
                    style={{
                      backgroundColor: active ? CV_GREEN_SELECTED : 'var(--cv-surface-variant)',
                      color: active ? '#FFFFFF' : 'var(--cv-on-surface)',
                      borderColor: 'var(--cv-border)',
                    }}
                  >
                    {formatLeadMinutes(mins)}
                  </button>
                );
              })}
            </div>
          </div>

          <div className="space-y-1.5">
            <p className="text-xs font-semibold">Scadenza brevetti e tessere</p>
            <div className="flex flex-wrap gap-1.5">
              {EXPIRY_LEAD_OPTIONS.map((days) => {
                const active = settings.expiryNotifyDays === days;
                return (
                  <button
                    key={days}
                    type="button"
                    onClick={() => void updateExpiryNotifications(settings.expiryNotifyEnabled, days)}
                    className="px-3 py-1.5 rounded-lg text-xs font-semibold border"
                    style={{
                      backgroundColor: active ? CV_GREEN_SELECTED : 'var(--cv-surface-variant)',
                      color: active ? '#FFFFFF' : 'var(--cv-on-surface)',
                      borderColor: 'var(--cv-border)',
                    }}
                  >
                    {days} giorni
                  </button>
                );
              })}
            </div>
          </div>
        </section>

        <section
          className="rounded-2xl p-4 border space-y-2.5"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-sm font-bold">Caricamento dati</h2>
            {backupMeta.lastBackupAtIso && (
              <span className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
                Ultimo: {formatDateIt(backupMeta.lastBackupAtIso.slice(0, 10))}
              </span>
            )}
          </div>
          <div className="grid grid-cols-2 gap-2">
            <button
              type="button"
              disabled={backupBusy}
              onClick={() => void handleExport()}
              className="py-2.5 rounded-xl text-xs font-semibold disabled:opacity-50"
              style={{ backgroundColor: 'var(--cv-selected)', color: 'var(--cv-on-selected)' }}
            >
              Scarica profilo
            </button>
            <button
              type="button"
              disabled={backupBusy}
              onClick={() => fileRef.current?.click()}
              className="py-2.5 rounded-xl text-xs font-semibold border disabled:opacity-50"
              style={{ borderColor: 'var(--cv-border)' }}
            >
              Carica profilo
            </button>
            <input
              ref={fileRef}
              type="file"
              accept=".json,application/json,text/plain"
              className="hidden"
              onChange={(e) => {
                const f = e.target.files?.[0];
                if (f) void handleImport(f);
                e.target.value = '';
              }}
            />
          </div>
          {backupFeedback && (
            <p
              className="text-xs font-medium"
              style={{ color: backupFeedback.isError ? 'var(--cv-error)' : 'var(--cv-primary)' }}
            >
              {backupFeedback.text}
            </p>
          )}
        </section>

        <button
          type="button"
          onClick={onOpenInfo}
          className="w-full text-left rounded-2xl p-4 border flex items-center justify-between gap-2"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <div>
            <p className="text-sm font-bold">Info, Privacy e Note Legali</p>
            <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
              v{__APP_VERSION__} • Privacy, GDPR e dettagli app
            </p>
          </div>
          <ChevronRight size={18} style={{ color: 'var(--cv-on-surface-variant)' }} />
        </button>
      </div>

      {pendingImport && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4"
          style={{ backgroundColor: 'rgba(0,0,0,0.62)' }}
          onClick={() => !backupBusy && setPendingImport(null)}
        >
          <div
            className="w-full max-w-sm rounded-2xl p-5 border space-y-3"
            style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            onClick={(e) => e.stopPropagation()}
            role="dialog"
            aria-modal="true"
            aria-label="Ripristinare il backup?"
          >
            <h3 className="text-base font-bold">Ripristinare il backup?</h3>
            <p className="text-xs leading-relaxed" style={{ color: 'var(--cv-on-surface-variant)' }}>
              Il file contiene{' '}
              <strong>
                {pendingImport.shiftCount}{' '}
                {pendingImport.shiftCount === 1 ? 'guardia' : 'guardie'}
              </strong>{' '}
              e{' '}
              <strong>
                {pendingImport.cardCount}{' '}
                {pendingImport.cardCount === 1 ? 'tessera' : 'tessere'}
              </strong>
              . L&apos;importazione sostituirà tutti i dati attuali e le foto locali (profilo,
              tessere e schede TPP).
            </p>
            <div className="flex justify-end gap-2 pt-1">
              <button
                type="button"
                disabled={backupBusy}
                onClick={() => setPendingImport(null)}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold border disabled:opacity-50"
                style={{ borderColor: 'var(--cv-border)' }}
              >
                Annulla
              </button>
              <button
                type="button"
                disabled={backupBusy}
                onClick={() => void commitImport(pendingImport.raw)}
                className="px-3.5 py-2 rounded-xl text-xs font-bold text-white disabled:opacity-50"
                style={{ backgroundColor: CV_GREEN_SELECTED }}
              >
                {backupBusy ? 'Importo...' : 'Sostituisci e carica'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
