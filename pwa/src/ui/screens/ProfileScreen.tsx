import { Camera, ChevronRight, Image as ImageIcon, Trash2, X } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import {
  VOLONTARIO_ROLES,
  volontarioRoleFromCode,
  type VolontarioRoleCode,
} from '../../data/catalog/cvTorinoCatalog.ts';
import {
  updateOrganizationName,
  updateProfilePhotoDataUrl,
  updateSquadNumber,
  updateTppConfig,
  updateUserName,
  updateUserRole,
} from '../../data/db/cvRepository.ts';
import type { AppSettings, ShiftWithDetails, TppProgressUi } from '../../data/models.ts';
import { processProfilePhotoFile } from '../../data/profile/profilePhoto.ts';
import { isValidIsoDate } from '../../data/schedule/dateUtils.ts';
import { formatDurationMinutes } from '../../data/schedule/nextShiftResolver.ts';
import { ALL_SQUADS, squadLabel } from '../../data/schedule/shiftScheduleEngine.ts';
import {
  filterTppShiftsForList,
  tppFormattedTotal,
  tppOverTargetMinutes,
  tppProgressFraction,
  tppRemainingMinutes,
} from '../../data/stats/statsEngine.ts';
import {
  CROCE_ROSSA_NAME,
  DEFAULT_ORGANIZATION_NAME,
  resolveOrgMode,
  type OrgChoiceMode,
} from '../../data/theme/orgTheme.ts';
import { useModalLock } from '../../hooks/useModalLock.ts';
import { CvCompactTopBar } from '../components/CvComponents.tsx';

export function ProfileScreen({
  settings,
  allShifts,
  tppProgress,
  onBack,
  onOpenTpp,
}: {
  settings: AppSettings;
  allShifts: ShiftWithDetails[];
  tppProgress: TppProgressUi;
  onBack: () => void;
  onOpenTpp: () => void;
}) {
  const avatarGalleryRef = useRef<HTMLInputElement | null>(null);
  const avatarCameraRef = useRef<HTMLInputElement | null>(null);
  const nameSaveTimerRef = useRef<number | null>(null);
  const latestNameRef = useRef(settings.userName);
  const orgSaveTimerRef = useRef<number | null>(null);
  const latestOrgRef = useRef(settings.organizationName);

  const [showAvatarModal, setShowAvatarModal] = useState(false);
  const [avatarFeedback, setAvatarFeedback] = useState<string | null>(null);
  const [avatarBusy, setAvatarBusy] = useState(false);

  const [nameDraft, setNameDraft] = useState(settings.userName);
  const [nameFocused, setNameFocused] = useState(false);
  const [nameError, setNameError] = useState<string | null>(null);
  const [orgMode, setOrgMode] = useState<OrgChoiceMode>(() =>
    resolveOrgMode(settings.organizationName)
  );
  const [customOrgDraft, setCustomOrgDraft] = useState(() =>
    resolveOrgMode(settings.organizationName) === 'OTHER' ? settings.organizationName : ''
  );
  const [orgFocused, setOrgFocused] = useState(false);
  const [tppExtraDraft, setTppExtraDraft] = useState(String(settings.tppExtraHours));
  const [tppStartDraft, setTppStartDraft] = useState(settings.tppStartDateIso);
  const [tppStartFocused, setTppStartFocused] = useState(false);
  const [tppBoxFocused, setTppBoxFocused] = useState(false);

  useModalLock(() => {
    if (!avatarBusy) setShowAvatarModal(false);
  }, showAvatarModal);

  useEffect(() => {
    return () => {
      if (nameSaveTimerRef.current !== null) {
        window.clearTimeout(nameSaveTimerRef.current);
        nameSaveTimerRef.current = null;
        if (latestNameRef.current.trim()) {
          void updateUserName(latestNameRef.current);
        }
      }
      if (orgSaveTimerRef.current !== null) {
        window.clearTimeout(orgSaveTimerRef.current);
        orgSaveTimerRef.current = null;
        void updateOrganizationName(latestOrgRef.current);
      }
    };
  }, []);

  useEffect(() => {
    if (!nameFocused) {
      setNameDraft(settings.userName);
      latestNameRef.current = settings.userName;
    }
  }, [settings.userName, nameFocused]);

  useEffect(() => {
    if (!orgFocused) {
      const nextMode = resolveOrgMode(settings.organizationName);
      setOrgMode(nextMode);
      setCustomOrgDraft(nextMode === 'OTHER' ? settings.organizationName : '');
      latestOrgRef.current = settings.organizationName;
    }
  }, [settings.organizationName, orgFocused]);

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

  const currentRole = volontarioRoleFromCode(settings.defaultRole);
  const trimmedName = settings.userName.trim();
  const nameWords = trimmedName ? trimmedName.split(/\s+/).filter(Boolean) : [];
  const initials =
    nameWords.length >= 2
      ? `${nameWords[0][0] ?? ''}${nameWords[1][0] ?? ''}`.toUpperCase()
      : nameWords.length === 1
        ? nameWords[0].slice(0, 2).toUpperCase()
        : 'CV';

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

  const historyCount = !showTppBox
    ? filterTppShiftsForList(allShifts, settings.tppStartDateIso).length
    : 0;

  return (
    <div className="min-h-dvh safe-bottom-pad max-w-lg mx-auto">
      <CvCompactTopBar backLabel="Impostazioni" title="Profilo" onBack={onBack} />

      <div className="px-4 pt-5 space-y-4">
        <div className="flex flex-col items-center gap-1.5">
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
            className="relative w-22 h-22 rounded-full focus:outline-none"
            aria-label="Cambia foto profilo"
          >
            <div
              className="w-full h-full rounded-full overflow-hidden flex items-center justify-center text-2xl font-bold border-2"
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
              className="absolute bottom-0 right-0 w-7 h-7 rounded-full flex items-center justify-center border-2"
              style={{
                backgroundColor: 'var(--cv-selected)',
                color: 'var(--cv-on-selected)',
                borderColor: 'var(--cv-bg)',
              }}
            >
              <Camera size={13} />
            </span>
          </button>

          <button
            type="button"
            onClick={() => {
              setAvatarFeedback(null);
              setShowAvatarModal(true);
            }}
            className="text-xs font-semibold px-2 py-1"
            style={{ color: 'var(--cv-primary)' }}
          >
            {settings.profilePhotoDataUrl ? 'Cambia foto' : 'Aggiungi foto'}
          </button>

          {avatarFeedback && (
            <p className="text-xs font-medium text-center" style={{ color: 'var(--cv-error)' }}>
              {avatarFeedback}
            </p>
          )}
        </div>

        <section
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <div>
            <label className="text-[11px] font-medium block mb-1">Nome</label>
            <input
              type="text"
              value={nameDraft}
              aria-invalid={nameError !== null}
              onFocus={() => setNameFocused(true)}
              onBlur={() => {
                setNameFocused(false);
                if (nameSaveTimerRef.current !== null) {
                  window.clearTimeout(nameSaveTimerRef.current);
                  nameSaveTimerRef.current = null;
                }
                const trimmed = nameDraft.trim();
                if (!trimmed) {
                  if (settings.userName.trim()) {
                    setNameDraft(settings.userName);
                    latestNameRef.current = settings.userName;
                  }
                  setNameError('Il nome è obbligatorio');
                  return;
                }
                setNameError(null);
                latestNameRef.current = trimmed;
                setNameDraft(trimmed);
                void updateUserName(trimmed);
              }}
              onChange={(e) => {
                const nextVal = e.target.value;
                latestNameRef.current = nextVal;
                setNameDraft(nextVal);
                if (nameSaveTimerRef.current !== null) {
                  window.clearTimeout(nameSaveTimerRef.current);
                  nameSaveTimerRef.current = null;
                }
                if (!nextVal.trim()) {
                  setNameError('Il nome è obbligatorio');
                  return;
                }
                setNameError(null);
                nameSaveTimerRef.current = window.setTimeout(() => {
                  nameSaveTimerRef.current = null;
                  void updateUserName(nextVal);
                }, 300);
              }}
              placeholder="Il tuo nome"
              className="w-full px-3 py-2 rounded-xl border text-[16px]"
              style={{
                backgroundColor: 'var(--cv-bg)',
                borderColor: nameError ? 'var(--cv-error)' : 'var(--cv-border)',
              }}
            />
            {nameError && (
              <p className="text-[11px] font-medium mt-1" style={{ color: 'var(--cv-error)' }}>
                {nameError}
              </p>
            )}
          </div>

          <div className="space-y-2">
            <p className="text-[11px] font-medium block">Ente / Associazione</p>
            <div className="flex flex-wrap gap-1.5">
              {(
                [
                  { mode: 'CV_TORINO', label: DEFAULT_ORGANIZATION_NAME, swatch: '#047857' },
                  { mode: 'CROCE_ROSSA', label: CROCE_ROSSA_NAME, swatch: '#C62828' },
                  { mode: 'OTHER', label: 'Altra croce', swatch: '#047857' },
                ] as const
              ).map((opt) => {
                const active = orgMode === opt.mode;
                return (
                  <button
                    key={opt.mode}
                    type="button"
                    onClick={() => {
                      if (orgSaveTimerRef.current !== null) {
                        window.clearTimeout(orgSaveTimerRef.current);
                        orgSaveTimerRef.current = null;
                      }
                      setOrgMode(opt.mode);
                      if (opt.mode === 'CV_TORINO') {
                        setCustomOrgDraft('');
                        latestOrgRef.current = DEFAULT_ORGANIZATION_NAME;
                        void updateOrganizationName(DEFAULT_ORGANIZATION_NAME);
                      } else if (opt.mode === 'CROCE_ROSSA') {
                        setCustomOrgDraft('');
                        latestOrgRef.current = CROCE_ROSSA_NAME;
                        void updateOrganizationName(CROCE_ROSSA_NAME);
                      }
                    }}
                    className="px-2.5 py-1 rounded-xl text-[11px] font-semibold border inline-flex items-center gap-1.5 transition-colors"
                    style={{
                      backgroundColor: active ? 'var(--cv-selected)' : 'var(--cv-surface-variant)',
                      color: active ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                      borderColor: active ? 'var(--cv-selected)' : 'var(--cv-border)',
                    }}
                  >
                    <span
                      className="w-2 h-2 rounded-full shrink-0"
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
              <input
                type="text"
                value={customOrgDraft}
                onFocus={() => setOrgFocused(true)}
                onBlur={() => {
                  setOrgFocused(false);
                  if (orgSaveTimerRef.current !== null) {
                    window.clearTimeout(orgSaveTimerRef.current);
                    orgSaveTimerRef.current = null;
                  }
                  const trimmed = customOrgDraft.trim();
                  if (!trimmed) {
                    setOrgMode('CV_TORINO');
                    setCustomOrgDraft('');
                    latestOrgRef.current = DEFAULT_ORGANIZATION_NAME;
                    void updateOrganizationName(DEFAULT_ORGANIZATION_NAME);
                    return;
                  }
                  latestOrgRef.current = trimmed;
                  setCustomOrgDraft(trimmed);
                  void updateOrganizationName(trimmed);
                }}
                onChange={(e) => {
                  const nextVal = e.target.value;
                  setCustomOrgDraft(nextVal);
                  latestOrgRef.current = nextVal.trim() || DEFAULT_ORGANIZATION_NAME;
                  if (orgSaveTimerRef.current !== null) {
                    window.clearTimeout(orgSaveTimerRef.current);
                  }
                  orgSaveTimerRef.current = window.setTimeout(() => {
                    orgSaveTimerRef.current = null;
                    void updateOrganizationName(nextVal);
                  }, 300);
                }}
                placeholder="Nome dell'ente / associazione"
                className="w-full px-3 py-2 rounded-xl border text-[16px]"
                style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
              />
            )}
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
                  style={{ width: `${tppFrac * 100}%`, backgroundColor: 'var(--cv-selected)' }}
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
                        const safeStart = tppStartValid
                          ? tppStartDraft.trim()
                          : settings.tppStartDateIso;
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
                className="w-full py-2 rounded-xl text-xs font-bold"
                style={{
                  backgroundColor: 'var(--cv-selected)',
                  color: 'var(--cv-on-selected)',
                }}
              >
                Apri scheda TPP
              </button>
            </div>
          )}

          {!showTppBox && historyCount > 0 && (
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
          )}
        </section>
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
    </div>
  );
}
