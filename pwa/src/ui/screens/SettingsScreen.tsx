import { Camera, ChevronRight, Image as ImageIcon, Moon, Smartphone, Sun, Trash2, X } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import {
  decodeBackupPayload,
  exportFullBackupJson,
  importFullBackupJson,
  MAX_BACKUP_JSON_CHARS,
} from '../../data/backup/backupManager.ts';
import {
  VOLONTARIO_ROLES,
  volontarioRoleFromCode,
  type VolontarioRoleCode,
} from '../../data/catalog/cvTorinoCatalog.ts';
import {
  markBackupCompletedNow,
  updateExpiryNotifications,
  updateHomeSummaryPeriod,
  updatePreShiftNotifications,
  updateProfilePhotoDataUrl,
  updateSquadNumber,
  updateThemeMode,
  updateTppConfig,
  updateUserName,
  updateUserRole,
} from '../../data/db/cvRepository.ts';
import { processProfilePhotoFile } from '../../data/profile/profilePhoto.ts';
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
  type TppProgressUi,
  type WalletCardEntity,
} from '../../data/models.ts';
import {
  formatDateIt,
  isValidIsoDate,
  todayIsoDate,
  type IsoDate,
} from '../../data/schedule/dateUtils.ts';
import { formatDurationMinutes, formatLeadMinutes } from '../../data/schedule/nextShiftResolver.ts';
import { ALL_SQUADS, squadLabel } from '../../data/schedule/shiftScheduleEngine.ts';
import {
  filterTppShiftsForList,
  tppFormattedTotal,
  tppOverTargetMinutes,
  tppProgressFraction,
  tppRemainingMinutes,
} from '../../data/stats/statsEngine.ts';
import { CvCompactTopBar, CvSegmentedTabs } from '../components/CvComponents.tsx';
import { CV_GREEN_SELECTED } from '../themeColors.ts';

const PRE_SHIFT_LEAD_OPTIONS = [30, 60, 120, 180] as const;
const EXPIRY_LEAD_OPTIONS = [7, 14, 30, 60] as const;

export function SettingsScreen({
  settings,
  allShifts,
  walletCards,
  gearState,
  tppProgress,
  backupMeta,
  todayIso: propTodayIso,
  isDarkTheme,
  onBack,
  onOpenWallet,
  onOpenTpp,
  onOpenGearTracker,
  onOpenInfo,
}: {
  settings: AppSettings;
  allShifts: ShiftWithDetails[];
  walletCards: WalletCardEntity[];
  gearState: GearTrackerState;
  tppProgress: TppProgressUi;
  backupMeta: BackupReminderMeta;
  todayIso?: IsoDate;
  isDarkTheme: boolean;
  onBack: () => void;
  onOpenWallet: () => void;
  onOpenTpp: () => void;
  onOpenGearTracker: () => void;
  onOpenInfo: () => void;
}) {
  const fileRef = useRef<HTMLInputElement | null>(null);
  const avatarGalleryRef = useRef<HTMLInputElement | null>(null);
  const avatarCameraRef = useRef<HTMLInputElement | null>(null);
  const [showAvatarModal, setShowAvatarModal] = useState(false);
  const [avatarFeedback, setAvatarFeedback] = useState<string | null>(null);
  const [avatarBusy, setAvatarBusy] = useState(false);
  const [nameDraft, setNameDraft] = useState(settings.userName);
  const [nameFocused, setNameFocused] = useState(false);
  const [tppExtraDraft, setTppExtraDraft] = useState(String(settings.tppExtraHours));
  const [tppStartDraft, setTppStartDraft] = useState(settings.tppStartDateIso);
  const [tppStartFocused, setTppStartFocused] = useState(false);
  const [tppBoxFocused, setTppBoxFocused] = useState(false);
  const [backupBusy, setBackupBusy] = useState(false);
  const [backupFeedback, setBackupFeedback] = useState<{ text: string; isError: boolean } | null>(
    null
  );
  const [pendingImport, setPendingImport] = useState<{
    raw: string;
    shiftCount: number;
    cardCount: number;
  } | null>(null);
  const nameSaveTimerRef = useRef<number | null>(null);

  useModalLock(() => setPendingImport(null), pendingImport !== null);
  useModalLock(() => setShowAvatarModal(false), showAvatarModal);

  const handleAvatarFile = async (file: File | undefined) => {
    if (!file || avatarBusy) return;
    setAvatarBusy(true);
    setAvatarFeedback(null);
    try {
      const dataUrl = await processProfilePhotoFile(file);
      await updateProfilePhotoDataUrl(dataUrl);
      setShowAvatarModal(false);
    } catch (err) {
      setAvatarFeedback(err instanceof Error ? err.message : 'Impossibile salvare la foto');
    } finally {
      setAvatarBusy(false);
    }
  };

  useEffect(() => {
    return () => {
      if (nameSaveTimerRef.current !== null) {
        window.clearTimeout(nameSaveTimerRef.current);
      }
    };
  }, []);

  useEffect(() => {
    if (!nameFocused) {
      setNameDraft(settings.userName);
    }
  }, [settings.userName, nameFocused]);

  useEffect(() => {
    if (!tppBoxFocused) {
      setTppExtraDraft(String(settings.tppExtraHours));
    }
  }, [settings.tppExtraHours, tppBoxFocused]);

  useEffect(() => {
    if (!tppStartFocused) {
      setTppStartDraft(settings.tppStartDateIso);
    }
  }, [settings.tppStartDateIso, tppStartFocused]);

  const currentRole = volontarioRoleFromCode(settings.defaultRole);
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
      if (nameSaveTimerRef.current !== null) {
        window.clearTimeout(nameSaveTimerRef.current);
        nameSaveTimerRef.current = null;
      }
      const count = await importFullBackupJson(raw);
      setPendingImport(null);
      setNameFocused(false);
      setTppBoxFocused(false);
      setTppStartFocused(false);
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

  const showTppBox = currentRole.code === 'TPP';
  const tppStartValid = !tppStartDraft.trim() || isValidIsoDate(tppStartDraft.trim());
  const tppFrac = tppProgressFraction(tppProgress);
  const tppRem = tppRemainingMinutes(tppProgress);
  const tppOver = tppOverTargetMinutes(tppProgress);
  const tppExtraNote = settings.tppExtraHours > 0 ? ` + ${settings.tppExtraHours}h pregresse` : '';
  const tppStatusText =
    tppOver > 0
      ? `Minimo 100h superato (+${formatDurationMinutes(tppOver)})`
      : tppRem === 0
        ? 'Minimo 100h raggiunto ✓'
        : `Mancano ${formatDurationMinutes(tppRem)}`;

  const ThemeIcon =
    settings.themeMode === 'SYSTEM' ? Smartphone : isDarkTheme ? Moon : Sun;

  return (
    <div className="min-h-dvh safe-bottom-pad max-w-lg mx-auto">
      <CvCompactTopBar backLabel="Home" title="Impostazioni" onBack={onBack} />

      <div className="px-4 pt-3 space-y-3.5">
        <section
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <div className="flex items-center gap-3">
            <input
              ref={avatarGalleryRef}
              type="file"
              accept="image/*"
              className="hidden"
              onChange={(e) => {
                void handleAvatarFile(e.target.files?.[0]);
                e.target.value = '';
              }}
            />
            <input
              ref={avatarCameraRef}
              type="file"
              accept="image/*"
              capture="user"
              className="hidden"
              onChange={(e) => {
                void handleAvatarFile(e.target.files?.[0]);
                e.target.value = '';
              }}
            />
            <button
              type="button"
              onClick={() => {
                setAvatarFeedback(null);
                setShowAvatarModal(true);
              }}
              className="relative w-13 h-13 shrink-0 rounded-full focus:outline-none"
              aria-label="Cambia foto profilo"
            >
              <div
                className="w-full h-full rounded-full overflow-hidden flex items-center justify-center text-sm font-bold border"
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
              <span
                className="absolute -bottom-0.5 -right-0.5 w-5 h-5 rounded-full flex items-center justify-center text-white border-2"
                style={{
                  backgroundColor: CV_GREEN_SELECTED,
                  borderColor: 'var(--cv-surface)',
                }}
              >
                <Camera size={10} />
              </span>
            </button>
            <div className="min-w-0">
              <h2 className="text-base font-bold truncate">
                {settings.userName.trim() || 'Volontario CV Torino'}
              </h2>
              <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                {squadLabel(settings.squadNumber)} • {currentRole.shortLabel}
              </p>
            </div>
          </div>

          {avatarFeedback && (
            <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
              {avatarFeedback}
            </p>
          )}

          <div>
            <label className="text-[11px] font-medium block mb-1">Nome (opzionale)</label>
            <input
              type="text"
              value={nameDraft}
              onFocus={() => setNameFocused(true)}
              onBlur={() => {
                setNameFocused(false);
                if (nameSaveTimerRef.current !== null) {
                  window.clearTimeout(nameSaveTimerRef.current);
                  nameSaveTimerRef.current = null;
                }
                const trimmed = nameDraft.trim();
                setNameDraft(trimmed);
                void updateUserName(trimmed);
              }}
              onChange={(e) => {
                const nextVal = e.target.value;
                setNameDraft(nextVal);
                if (nameSaveTimerRef.current !== null) {
                  window.clearTimeout(nameSaveTimerRef.current);
                }
                nameSaveTimerRef.current = window.setTimeout(() => {
                  nameSaveTimerRef.current = null;
                  void updateUserName(nextVal);
                }, 300);
              }}
              placeholder="Lascia vuoto per mostrare solo Ciao"
              className="w-full px-3 py-2 rounded-xl border text-[16px]"
              style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
            <div>
              <label className="text-[11px] font-medium block mb-1">Squadra</label>
              <select
                value={settings.squadNumber}
                onChange={(e) => void updateSquadNumber(Number(e.target.value))}
                className="w-full px-3 py-2 rounded-xl border text-[16px]"
                style={{
                  backgroundColor: 'var(--cv-bg)',
                  borderColor: 'var(--cv-border)',
                  color: 'var(--cv-on-surface)',
                }}
              >
                {ALL_SQUADS.map((sq) => (
                  <option key={sq} value={sq}>
                    {squadLabel(sq)}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="text-[11px] font-medium block mb-1">Qualifica / Ruolo</label>
              <select
                value={currentRole.code}
                onChange={(e) => void updateUserRole(e.target.value as VolontarioRoleCode)}
                className="w-full px-3 py-2 rounded-xl border text-[16px]"
                style={{
                  backgroundColor: 'var(--cv-bg)',
                  borderColor: 'var(--cv-border)',
                  color: 'var(--cv-on-surface)',
                }}
              >
                {VOLONTARIO_ROLES.map((r) => (
                  <option key={r.code} value={r.code}>
                    {r.label}
                  </option>
                ))}
              </select>
            </div>
          </div>

          {showTppBox && (
            <div
              onFocus={() => setTppBoxFocused(true)}
              onBlur={(e) => {
                if (!e.currentTarget.contains(e.relatedTarget as Node | null)) {
                  setTppBoxFocused(false);
                }
              }}
              className="rounded-xl p-3 border space-y-2.5"
              style={{
                backgroundColor: 'var(--cv-surface-variant)',
                borderColor: 'var(--cv-border)',
              }}
            >
              <div className="flex items-center justify-between gap-2">
                <span className="text-xs font-bold">Progresso TPP — 100 ore</span>
                <span className="text-xs font-bold" style={{ color: 'var(--cv-primary)' }}>
                  {tppFormattedTotal(tppProgress)} / {tppProgress.targetHours}h
                </span>
              </div>

              <div
                className="w-full h-2 rounded-full overflow-hidden"
                style={{ backgroundColor: 'rgba(128,128,128,0.22)' }}
              >
                <div
                  className="h-full rounded-full transition-all"
                  style={{ width: `${tppFrac * 100}%`, backgroundColor: CV_GREEN_SELECTED }}
                />
              </div>

              <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
                {tppProgress.countedShifts} guardie{tppExtraNote} • {tppStatusText}
              </p>

              <div className="grid grid-cols-2 gap-2">
                <div>
                  <label className="text-[10px] font-medium block mb-1">Ore pregresse</label>
                  <input
                    type="number"
                    min={0}
                    max={200}
                    value={tppExtraDraft}
                    onBlur={() => {
                      if (tppExtraDraft.trim() === '') {
                        setTppExtraDraft(String(settings.tppExtraHours));
                      }
                    }}
                    onChange={(e) => {
                      setTppExtraDraft(e.target.value);
                      if (e.target.value.trim() === '') return;
                      const num = Number(e.target.value);
                      if (Number.isFinite(num)) {
                        const safeStart = tppStartValid ? tppStartDraft.trim() : settings.tppStartDateIso;
                        void updateTppConfig(num, safeStart);
                      }
                    }}
                    className="w-full px-2.5 py-1.5 rounded-lg border text-[16px]"
                    style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
                  />
                </div>
                <div>
                  <label className="text-[10px] font-medium block mb-1">
                    Data inizio (AAAA-MM-GG)
                  </label>
                  <input
                    type="text"
                    value={tppStartDraft}
                    onFocus={() => setTppStartFocused(true)}
                    onBlur={() => setTppStartFocused(false)}
                    onChange={(e) => {
                      const val = e.target.value;
                      setTppStartDraft(val);
                      if (!val.trim() || isValidIsoDate(val.trim())) {
                        const safeExtra =
                          tppExtraDraft.trim() !== '' && Number.isFinite(Number(tppExtraDraft))
                            ? Number(tppExtraDraft)
                            : settings.tppExtraHours;
                        void updateTppConfig(safeExtra, val.trim());
                      }
                    }}
                    placeholder="Opzionale"
                    className="w-full px-2.5 py-1.5 rounded-lg border text-[16px]"
                    style={{
                      backgroundColor: 'var(--cv-bg)',
                      borderColor: tppStartValid ? 'var(--cv-border)' : 'var(--cv-error)',
                    }}
                  />
                </div>
              </div>

              <button
                type="button"
                onClick={onOpenTpp}
                className="w-full py-2 rounded-xl text-xs font-bold text-white"
                style={{ backgroundColor: CV_GREEN_SELECTED }}
              >
                Apri scheda TPP
              </button>
            </div>
          )}

          {!showTppBox && (() => {
            const historyCount = filterTppShiftsForList(
              allShifts,
              settings.tppStartDateIso
            ).length;
            if (historyCount === 0) return null;
            return (
              <button
                type="button"
                onClick={onOpenTpp}
                className="w-full text-left rounded-xl px-3 py-2.5 border flex items-center justify-between gap-2"
                style={{
                  backgroundColor: 'var(--cv-surface-variant)',
                  borderColor: 'var(--cv-border)',
                }}
              >
                <div className="min-w-0">
                  <p className="text-xs font-bold">Storico Tirocinio TPP</p>
                  <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
                    {historyCount} guardie • {tppFormattedTotal(tppProgress)}
                  </p>
                </div>
                <ChevronRight size={16} style={{ color: 'var(--cv-on-surface-variant)' }} />
              </button>
            );
          })()}
        </section>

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
              Architettura offline, GDPR e note operative
            </p>
          </div>
          <ChevronRight size={18} style={{ color: 'var(--cv-on-surface-variant)' }} />
        </button>
      </div>

      {showAvatarModal && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4 cv-backdrop-fade"
          style={{ backgroundColor: 'rgba(0,0,0,0.58)' }}
          onClick={() => !avatarBusy && setShowAvatarModal(false)}
        >
          <div
            className="w-full max-w-xs rounded-2xl p-4 border space-y-3 cv-dialog-pop"
            style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            onClick={(e) => e.stopPropagation()}
            role="dialog"
            aria-modal="true"
            aria-label="Foto profilo"
          >
            <div className="flex items-center justify-between">
              <h3 className="text-base font-bold">Foto profilo</h3>
              <button
                type="button"
                disabled={avatarBusy}
                onClick={() => setShowAvatarModal(false)}
                className="w-8 h-8 rounded-full flex items-center justify-center"
                aria-label="Chiudi"
              >
                <X size={18} />
              </button>
            </div>
            <div className="space-y-2">
              <button
                type="button"
                disabled={avatarBusy}
                onClick={() => avatarGalleryRef.current?.click()}
                className="w-full flex items-center justify-center gap-2 px-3 py-2.5 rounded-xl border text-xs font-semibold disabled:opacity-50"
                style={{ borderColor: 'var(--cv-border)' }}
              >
                <ImageIcon size={15} />
                Scegli dalla galleria
              </button>
              <button
                type="button"
                disabled={avatarBusy}
                onClick={() => avatarCameraRef.current?.click()}
                className="w-full flex items-center justify-center gap-2 px-3 py-2.5 rounded-xl border text-xs font-semibold disabled:opacity-50"
                style={{ borderColor: 'var(--cv-border)' }}
              >
                <Camera size={15} />
                Scatta foto
              </button>
              {settings.profilePhotoDataUrl && (
                <button
                  type="button"
                  disabled={avatarBusy}
                  onClick={() => {
                    setAvatarBusy(true);
                    void updateProfilePhotoDataUrl('')
                      .then(() => {
                        setAvatarFeedback(null);
                        setShowAvatarModal(false);
                      })
                      .finally(() => setAvatarBusy(false));
                  }}
                  className="w-full flex items-center justify-center gap-2 px-3 py-2 rounded-xl text-xs font-semibold disabled:opacity-50"
                  style={{ color: 'var(--cv-error)' }}
                >
                  <Trash2 size={15} />
                  Rimuovi foto
                </button>
              )}
            </div>
          </div>
        </div>
      )}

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
