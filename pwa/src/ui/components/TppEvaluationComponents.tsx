import { Camera, Image as ImageIcon, SlidersHorizontal, Trash2, X } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import type { ShiftWithDetails } from '../../data/models.ts';
import { formatDateIt } from '../../data/schedule/dateUtils.ts';
import { SHIFT_KIND_LABELS, shiftKindFromCode } from '../../data/schedule/shiftScheduleEngine.ts';
import {
  getTppGrade,
  sanitizeTppEvaluation,
  setTppGrade,
  TPP_AREAS,
  TPP_CRITERIA,
  TPP_GRADE_COLORS,
  TPP_GRADES,
  tppEvaluationStats,
  tppGradeKey,
  type TppAreaCode,
  type TppCriterionCode,
  type TppEvaluation,
  type TppGradeCode,
} from '../../data/tpp/tppEvaluation.ts';
import {
  DEFAULT_TPP_GRID_RECT,
  loadTppSheetImage,
  normalizeGridRect,
  reanalyzeImageDataWithGrid,
  scanImageData,
  type LoadedTppSheetImage,
  type TppGridRect,
} from '../../data/tpp/tppSheetScanner.ts';
import { useModalLock } from '../../hooks/useModalLock.ts';

export function TppGradeBadge({
  grade,
  label,
}: {
  grade: TppGradeCode;
  label?: string;
}) {
  const c = TPP_GRADE_COLORS[grade];
  return (
    <span
      className="inline-flex items-center px-1.5 py-0.5 rounded-md text-[11px] font-bold leading-none whitespace-nowrap"
      style={{ backgroundColor: c.bg, color: c.fg }}
    >
      {label ?? grade}
    </span>
  );
}

export function TppEvaluationSummaryChip({
  evaluation,
}: {
  evaluation: TppEvaluation | null | undefined;
}) {
  const stats = tppEvaluationStats(evaluation);
  if (stats.filledCount === 0 || !stats.summaryGrade) {
    return (
      <span
        className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-medium whitespace-nowrap"
        style={{
          backgroundColor: 'var(--cv-surface-variant)',
          color: 'var(--cv-on-surface-variant)',
        }}
      >
        Da valutare
      </span>
    );
  }
  const c = TPP_GRADE_COLORS[stats.summaryGrade];
  return (
    <span
      className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-bold whitespace-nowrap"
      style={{ backgroundColor: c.bg, color: c.fg }}
    >
      {stats.summaryBadgeLabel}
    </span>
  );
}

export function TppEvaluationMatrixPreview({
  evaluation,
  hasPhoto,
  onViewPhoto,
}: {
  evaluation: TppEvaluation;
  hasPhoto: boolean;
  onViewPhoto: () => void;
}) {
  const stats = tppEvaluationStats(evaluation);
  return (
    <div className="space-y-2">
      <div className="grid grid-cols-[1.35fr_repeat(4,1fr)] gap-1 items-center">
        <span />
        {TPP_CRITERIA.map((cr) => (
          <span
            key={cr.code}
            className="text-[10px] font-semibold text-center truncate"
            style={{ color: 'var(--cv-on-surface-variant)' }}
          >
            {cr.shortLabel}
          </span>
        ))}
        {TPP_AREAS.map((area) => (
          <div key={area.code} className="contents">
            <span className="text-[11px] truncate pr-1">{area.shortLabel}</span>
            {TPP_CRITERIA.map((cr) => {
              const g = getTppGrade(evaluation, area.code, cr.code);
              const colors = g ? TPP_GRADE_COLORS[g] : null;
              return (
                <span
                  key={cr.code}
                  className="h-6 rounded-md flex items-center justify-center text-[11px] font-bold"
                  style={{
                    backgroundColor: colors ? colors.bg : 'var(--cv-surface-variant)',
                    color: colors ? colors.fg : 'var(--cv-on-surface-variant)',
                  }}
                >
                  {g ?? '—'}
                </span>
              );
            })}
          </div>
        ))}
      </div>
      {stats.compactCountsText && (
        <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
          {stats.compactCountsText}
        </p>
      )}
      {evaluation.notes.trim() && (
        <p
          className="text-xs rounded-lg px-2.5 py-2"
          style={{
            backgroundColor: 'var(--cv-surface-variant)',
            color: 'var(--cv-on-surface)',
          }}
        >
          {evaluation.notes}
        </p>
      )}
      {hasPhoto && (
        <button
          type="button"
          onClick={onViewPhoto}
          className="px-3 py-1.5 rounded-lg border text-xs font-semibold"
          style={{ borderColor: 'var(--cv-border)' }}
        >
          Vedi scheda
        </button>
      )}
    </div>
  );
}

export function TppEvaluationEditorModal({
  initialEvaluation,
  shiftLabel,
  onDismiss,
  onSave,
  onDelete,
}: {
  initialEvaluation: TppEvaluation | null;
  shiftLabel: string;
  onDismiss: () => void;
  onSave: (evaluation: TppEvaluation | null) => void | Promise<void>;
  onDelete?: () => void | Promise<void>;
}) {
  const [draft, setDraft] = useState<TppEvaluation>(
    () => initialEvaluation ?? { grades: {}, notes: '' }
  );
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);

  const safeDismiss = () => {
    if (!saving) onDismiss();
  };
  useModalLock(safeDismiss, true);

  const hasInitial = Boolean(initialEvaluation && !tppEvaluationStats(initialEvaluation).isEmpty);

  const handleSave = async () => {
    if (saving) return;
    setSaving(true);
    setSaveError(null);
    try {
      await onSave(sanitizeTppEvaluation(draft));
    } catch (err) {
      setSaveError(err instanceof Error ? err.message : 'Errore nel salvataggio valutazione.');
      setSaving(false);
    }
  };

  const handleDelete = async () => {
    if (!onDelete || saving) return;
    setSaving(true);
    setSaveError(null);
    try {
      await onDelete();
    } catch (err) {
      setSaveError(err instanceof Error ? err.message : 'Errore eliminazione valutazione.');
      setSaving(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-end sm:items-center justify-center p-0 sm:p-4 cv-backdrop-fade"
      style={{ backgroundColor: 'rgba(0,0,0,0.55)' }}
      onClick={safeDismiss}
    >
      <div
        className="w-full sm:max-w-lg max-h-[90dvh] rounded-t-3xl sm:rounded-2xl border flex flex-col cv-sheet-up sm:cv-dialog-pop"
        style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        onClick={(e) => e.stopPropagation()}
      >
        <div
          className="px-4 py-3 border-b flex items-center justify-between gap-2 shrink-0"
          style={{ borderColor: 'var(--cv-border)' }}
        >
          <div className="min-w-0">
            <h3 className="text-base font-bold">Valutazione TPP</h3>
            {shiftLabel && (
              <p className="text-xs truncate" style={{ color: 'var(--cv-on-surface-variant)' }}>
                {shiftLabel}
              </p>
            )}
          </div>
          <button
            type="button"
            disabled={saving}
            onClick={safeDismiss}
            className="w-9 h-9 rounded-full flex items-center justify-center disabled:opacity-50"
            aria-label="Chiudi"
          >
            <X size={18} />
          </button>
        </div>

        <div className="px-4 py-3 overflow-y-auto space-y-4">
          <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
            I = Insufficiente • A = Accettabile • B = Buono • O = Ottimo
          </p>

          {TPP_AREAS.map((area, areaIdx) => (
            <div
              key={area.code}
              className={areaIdx > 0 ? 'pt-3 border-t space-y-2.5' : 'space-y-2.5'}
              style={{ borderColor: 'var(--cv-border)' }}
            >
              <h4 className="text-sm font-semibold" style={{ color: 'var(--cv-primary)' }}>
                {area.label}
              </h4>
              {TPP_CRITERIA.map((cr) => {
                const selected = getTppGrade(draft, area.code, cr.code);
                return (
                  <div key={cr.code} className="flex items-center justify-between gap-2">
                    <div className="min-w-0">
                      <p className="text-xs font-medium truncate">{cr.label}</p>
                      <p
                        className="text-[11px] truncate"
                        style={{ color: 'var(--cv-on-surface-variant)' }}
                      >
                        {cr.subtitle}
                      </p>
                    </div>
                    <div className="flex items-center gap-1 shrink-0">
                      {TPP_GRADES.map((g) => {
                        const isSelected = selected === g.code;
                        const c = TPP_GRADE_COLORS[g.code];
                        return (
                          <button
                            key={g.code}
                            type="button"
                            onClick={() =>
                              setDraft((prev) =>
                                setTppGrade(prev, area.code, cr.code, isSelected ? null : g.code)
                              )
                            }
                            className="w-8 h-8 rounded-lg text-xs font-bold transition-colors"
                            style={{
                              backgroundColor: isSelected ? c.bg : 'var(--cv-surface-variant)',
                              color: isSelected ? c.fg : 'var(--cv-on-surface-variant)',
                            }}
                          >
                            {g.code}
                          </button>
                        );
                      })}
                    </div>
                  </div>
                );
              })}
            </div>
          ))}

          <div className="pt-3 border-t space-y-1.5" style={{ borderColor: 'var(--cv-border)' }}>
            <label className="text-xs font-medium block">Note tutor (opzionale)</label>
            <textarea
              value={draft.notes}
              maxLength={500}
              rows={3}
              onChange={(e) => setDraft((prev) => ({ ...prev, notes: e.target.value }))}
              className="w-full rounded-xl border px-3 py-2 text-[16px] bg-transparent"
              style={{ borderColor: 'var(--cv-border)' }}
              placeholder="Osservazioni del tutor..."
            />
          </div>

          {onDelete && hasInitial && !confirmDelete && (
            <button
              type="button"
              onClick={() => setConfirmDelete(true)}
              className="inline-flex items-center gap-1.5 text-xs font-semibold"
              style={{ color: '#DC2626' }}
            >
              <Trash2 size={14} />
              Elimina valutazione
            </button>
          )}
          {onDelete && confirmDelete && (
            <div
              className="rounded-xl p-3 border flex items-center justify-between gap-2"
              style={{ borderColor: '#DC2626', backgroundColor: 'rgba(220,38,38,0.08)' }}
            >
              <span className="text-xs font-medium">Confermi eliminazione?</span>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  disabled={saving}
                  onClick={() => setConfirmDelete(false)}
                  className="text-xs font-medium px-2 py-1 disabled:opacity-50"
                >
                  Annulla
                </button>
                <button
                  type="button"
                  disabled={saving}
                  onClick={() => {
                    setConfirmDelete(false);
                    void handleDelete();
                  }}
                  className="text-xs font-bold px-2.5 py-1 rounded-lg text-white disabled:opacity-50"
                  style={{ backgroundColor: '#DC2626' }}
                >
                  Elimina
                </button>
              </div>
            </div>
          )}
        </div>

        <div
          className="px-4 py-3 border-t space-y-2 shrink-0"
          style={{ borderColor: 'var(--cv-border)' }}
        >
          {saveError && (
            <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
              {saveError}
            </p>
          )}
          <div className="flex items-center justify-end gap-2">
            <button
              type="button"
              disabled={saving}
              onClick={safeDismiss}
              className="px-4 py-2 rounded-xl text-xs font-semibold disabled:opacity-50"
            >
              Annulla
            </button>
            <button
              type="button"
              disabled={saving}
              onClick={() => void handleSave()}
              className="px-4 py-2 rounded-xl text-xs font-bold disabled:opacity-50"
              style={{
                backgroundColor: 'var(--cv-selected)',
                color: 'var(--cv-on-selected)',
              }}
            >
              {saving ? 'Salvataggio...' : 'Salva'}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}

export function TppSheetPhotoViewerModal({
  photoDataUrl,
  onDismiss,
  onDeletePhoto,
}: {
  photoDataUrl: string;
  onDismiss: () => void;
  onDeletePhoto: () => void | Promise<void>;
}) {
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [busy, setBusy] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const safeDismiss = () => {
    if (!busy) onDismiss();
  };
  useModalLock(safeDismiss, true);

  const handleDeletePhoto = async () => {
    if (busy) return;
    setBusy(true);
    setErrorMsg(null);
    try {
      await onDeletePhoto();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Errore rimozione foto.');
      setBusy(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 cv-backdrop-fade"
      style={{ backgroundColor: 'rgba(0,0,0,0.7)' }}
      onClick={safeDismiss}
    >
      <div
        className="w-full max-w-lg rounded-2xl border p-4 space-y-3 cv-dialog-pop"
        style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-bold">Scheda TPP allegata</h3>
          <button
            type="button"
            disabled={busy}
            onClick={safeDismiss}
            className="w-8 h-8 rounded-full flex items-center justify-center disabled:opacity-50"
            aria-label="Chiudi"
          >
            <X size={18} />
          </button>
        </div>
        <img
          src={photoDataUrl}
          alt="Scheda TPP allegata"
          className="w-full max-h-[65dvh] object-contain rounded-xl border"
          style={{ borderColor: 'var(--cv-border)' }}
        />
        {errorMsg && (
          <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
            {errorMsg}
          </p>
        )}
        <div className="flex items-center justify-between">
          {!confirmDelete ? (
            <button
              type="button"
              disabled={busy}
              onClick={() => setConfirmDelete(true)}
              className="text-xs font-semibold disabled:opacity-50"
              style={{ color: '#DC2626' }}
            >
              Rimuovi foto
            </button>
          ) : (
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={busy}
                onClick={() => setConfirmDelete(false)}
                className="text-xs font-medium disabled:opacity-50"
              >
                Annulla
              </button>
              <button
                type="button"
                disabled={busy}
                onClick={() => {
                  setConfirmDelete(false);
                  void handleDeletePhoto();
                }}
                className="text-xs font-bold px-2.5 py-1 rounded-lg text-white disabled:opacity-50"
                style={{ backgroundColor: '#DC2626' }}
              >
                Conferma
              </button>
            </div>
          )}
          <button
            type="button"
            disabled={busy}
            onClick={safeDismiss}
            className="px-4 py-1.5 rounded-xl text-xs font-semibold border disabled:opacity-50"
            style={{ borderColor: 'var(--cv-border)' }}
          >
            Chiudi
          </button>
        </div>
      </div>
    </div>
  );
}

export function TppSheetScannerModal({
  fixedShift,
  availableTppShifts,
  onDismiss,
  onConfirm,
}: {
  fixedShift?: ShiftWithDetails | null;
  availableTppShifts?: ShiftWithDetails[];
  onDismiss: () => void;
  onConfirm: (
    shift: ShiftWithDetails,
    evaluation: TppEvaluation,
    photoDataUrl: string | null
  ) => void | Promise<void>;
}) {
  const shiftsList = availableTppShifts ?? [];
  const cameraRef = useRef<HTMLInputElement | null>(null);
  const galleryRef = useRef<HTMLInputElement | null>(null);
  const reanalyzeTimerRef = useRef<number | null>(null);
  const fileReqIdRef = useRef(0);
  const mountedRef = useRef(true);

  const [loaded, setLoaded] = useState<LoadedTppSheetImage | null>(null);
  const [gridRect, setGridRect] = useState<TppGridRect>(DEFAULT_TPP_GRID_RECT);
  const [autoDetected, setAutoDetected] = useState(false);
  const [showGridControls, setShowGridControls] = useState(false);
  const [evaluation, setEvaluation] = useState<TppEvaluation>({ grades: {}, notes: '' });
  const [lowConfKeys, setLowConfKeys] = useState<Set<string>>(() => new Set());
  const [selectedCellKey, setSelectedCellKey] = useState<string | null>(null);
  const [savePhotoLocally, setSavePhotoLocally] = useState(true);
  const [scanning, setScanning] = useState(false);
  const [saving, setSaving] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);

  const [selectedShiftId, setSelectedShiftId] = useState<number>(() => {
    if (fixedShift?.shift.id !== undefined) return fixedShift.shift.id;
    const unevaluated = shiftsList.find((s) => !sanitizeTppEvaluation(s.shift.tppEvaluation));
    return unevaluated?.shift.id ?? shiftsList[0]?.shift.id ?? -1;
  });

  const safeDismiss = () => {
    if (!saving) onDismiss();
  };
  useModalLock(safeDismiss, true);

  const targetShift =
    fixedShift ?? shiftsList.find((s) => s.shift.id === selectedShiftId) ?? null;

  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
      if (reanalyzeTimerRef.current !== null) {
        window.clearTimeout(reanalyzeTimerRef.current);
      }
    };
  }, []);

  const handleFile = async (file: File | undefined) => {
    if (!file) return;
    const reqId = ++fileReqIdRef.current;
    if (reanalyzeTimerRef.current !== null) {
      window.clearTimeout(reanalyzeTimerRef.current);
      reanalyzeTimerRef.current = null;
    }
    setScanning(true);
    setStatusMsg('Analisi caselle in corso...');
    setSelectedCellKey(null);
    try {
      const img = await loadTppSheetImage(file);
      if (!mountedRef.current || reqId !== fileReqIdRef.current) return;
      const res = scanImageData(img.imageData);
      setLoaded(img);
      setGridRect(res.gridRect);
      setAutoDetected(res.autoDetectedGrid);
      setEvaluation(res.evaluation);
      setLowConfKeys(res.lowConfidenceKeys);
      if (!res.autoDetectedGrid) {
        setShowGridControls(true);
        setStatusMsg("Griglia non rilevata con certezza: usa 'Allinea griglia' per centrare");
      } else if (res.lowConfidenceKeys.size > 0) {
        setStatusMsg(
          `Verifica le caselle evidenziate in giallo (${res.lowConfidenceKeys.size})`
        );
      } else {
        setStatusMsg('Griglia trovata, controlla i voti prima di salvare');
      }
    } catch (err) {
      if (!mountedRef.current || reqId !== fileReqIdRef.current) return;
      setStatusMsg(err instanceof Error ? err.message : 'Errore lettura immagine');
    } finally {
      if (mountedRef.current && reqId === fileReqIdRef.current) {
        setScanning(false);
      }
    }
  };

  const updateGridEdge = (patch: Partial<TppGridRect>) => {
    const next = normalizeGridRect({ ...gridRect, ...patch });
    setGridRect(next);
    if (!loaded) return;
    if (reanalyzeTimerRef.current !== null) {
      window.clearTimeout(reanalyzeTimerRef.current);
    }
    const imgData = loaded.imageData;
    reanalyzeTimerRef.current = window.setTimeout(() => {
      reanalyzeTimerRef.current = null;
      const res = reanalyzeImageDataWithGrid(imgData, next);
      setEvaluation(res.evaluation);
      setLowConfKeys(res.lowConfidenceKeys);
    }, 50);
  };

  const evalStats = tppEvaluationStats(evaluation);

  const selectedParts = selectedCellKey ? selectedCellKey.split('.') : null;
  const selectedArea = selectedParts
    ? TPP_AREAS.find((a) => a.code === selectedParts[0]) ?? null
    : null;
  const selectedCriterion = selectedParts
    ? TPP_CRITERIA.find((c) => c.code === selectedParts[1]) ?? null
    : null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-end sm:items-center justify-center p-0 sm:p-4 cv-backdrop-fade"
      style={{ backgroundColor: 'rgba(0,0,0,0.58)' }}
      onClick={safeDismiss}
    >
      <div
        className="w-full sm:max-w-lg max-h-[92dvh] rounded-t-3xl sm:rounded-2xl border flex flex-col cv-sheet-up sm:cv-dialog-pop"
        style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        onClick={(e) => e.stopPropagation()}
      >
        <div
          className="px-4 py-3 border-b flex items-center justify-between shrink-0"
          style={{ borderColor: 'var(--cv-border)' }}
        >
          <h3 className="text-base font-bold">Scansiona scheda TPP</h3>
          <button
            type="button"
            disabled={saving}
            onClick={safeDismiss}
            className="w-9 h-9 rounded-full flex items-center justify-center disabled:opacity-50"
            aria-label="Chiudi"
          >
            <X size={18} />
          </button>
        </div>

        <div className="px-4 py-3 overflow-y-auto space-y-3">
          <input
            ref={cameraRef}
            type="file"
            accept="image/*"
            capture="environment"
            className="hidden"
            onChange={(e) => {
              void handleFile(e.target.files?.[0]);
              e.target.value = '';
            }}
          />
          <input
            ref={galleryRef}
            type="file"
            accept="image/*"
            className="hidden"
            onChange={(e) => {
              void handleFile(e.target.files?.[0]);
              e.target.value = '';
            }}
          />

          <div className="grid grid-cols-2 gap-2">
            <button
              type="button"
              onClick={() => cameraRef.current?.click()}
              className="flex items-center justify-center gap-1.5 px-3 py-2.5 rounded-xl border text-xs font-semibold"
              style={{ borderColor: 'var(--cv-border)' }}
            >
              <Camera size={15} />
              Scatta
            </button>
            <button
              type="button"
              onClick={() => galleryRef.current?.click()}
              className="flex items-center justify-center gap-1.5 px-3 py-2.5 rounded-xl border text-xs font-semibold"
              style={{ borderColor: 'var(--cv-border)' }}
            >
              <ImageIcon size={15} />
              Galleria
            </button>
          </div>

          {statusMsg && (
            <p
              className="text-xs"
              style={{
                color:
                  autoDetected && lowConfKeys.size === 0
                    ? 'var(--cv-primary)'
                    : 'var(--cv-on-surface-variant)',
              }}
            >
              {statusMsg}
            </p>
          )}

          {!loaded ? (
            <div
              className="rounded-xl p-3 text-xs"
              style={{
                backgroundColor: 'var(--cv-surface-variant)',
                color: 'var(--cv-on-surface-variant)',
              }}
            >
              Fai una foto dritta e ben illuminata della scheda Allegato A. Puoi poi sistemare i
              bordi della griglia o correggere singole caselle.
            </div>
          ) : (
            <>
              <div
                className="relative w-full rounded-xl border overflow-hidden"
                style={{ borderColor: 'var(--cv-border)' }}
              >
                <img
                  src={loaded.dataUrl}
                  alt="Anteprima scheda TPP"
                  className="w-full h-auto block select-none"
                  draggable={false}
                />
                <svg
                  viewBox="0 0 1 1"
                  preserveAspectRatio="none"
                  className="absolute inset-0 w-full h-full pointer-events-none"
                >
                  <rect
                    x={gridRect.left}
                    y={gridRect.top}
                    width={gridRect.right - gridRect.left}
                    height={gridRect.bottom - gridRect.top}
                    fill="color-mix(in srgb, var(--cv-selected) 14%, transparent)"
                    stroke="var(--cv-selected)"
                    strokeWidth={0.005}
                    vectorEffect="non-scaling-stroke"
                  />
                  {[1, 2, 3].map((r) => {
                    const y = gridRect.top + ((gridRect.bottom - gridRect.top) * r) / 4;
                    return (
                      <line
                        key={`r-${r}`}
                        x1={gridRect.left}
                        y1={y}
                        x2={gridRect.right}
                        y2={y}
                        stroke="color-mix(in srgb, var(--cv-selected) 85%, transparent)"
                        strokeWidth={0.003}
                        vectorEffect="non-scaling-stroke"
                      />
                    );
                  })}
                  {Array.from({ length: 15 }, (_, idx) => idx + 1).map((c) => {
                    const x = gridRect.left + ((gridRect.right - gridRect.left) * c) / 16;
                    const major = c % 4 === 0;
                    return (
                      <line
                        key={`c-${c}`}
                        x1={x}
                        y1={gridRect.top}
                        x2={x}
                        y2={gridRect.bottom}
                        stroke={
                          major
                            ? 'color-mix(in srgb, var(--cv-selected) 95%, transparent)'
                            : 'color-mix(in srgb, var(--cv-selected) 45%, transparent)'
                        }
                        strokeWidth={major ? 0.004 : 0.002}
                        vectorEffect="non-scaling-stroke"
                      />
                    );
                  })}
                </svg>
              </div>

              <button
                type="button"
                onClick={() => setShowGridControls((v) => !v)}
                className="inline-flex items-center gap-1.5 text-xs font-semibold"
                style={{ color: 'var(--cv-primary)' }}
              >
                <SlidersHorizontal size={14} />
                {showGridControls ? 'Nascondi allineamento' : 'Allinea griglia'}
              </button>

              {showGridControls && (
                <div className="space-y-1.5">
                  <EdgeSlider
                    label="Alto"
                    value={gridRect.top}
                    min={0.02}
                    max={0.88}
                    onChange={(v) => updateGridEdge({ top: v })}
                  />
                  <EdgeSlider
                    label="Basso"
                    value={gridRect.bottom}
                    min={0.12}
                    max={0.98}
                    onChange={(v) => updateGridEdge({ bottom: v })}
                  />
                  <EdgeSlider
                    label="Sinistra"
                    value={gridRect.left}
                    min={0.02}
                    max={0.85}
                    onChange={(v) => updateGridEdge({ left: v })}
                  />
                  <EdgeSlider
                    label="Destra"
                    value={gridRect.right}
                    min={0.15}
                    max={0.98}
                    onChange={(v) => updateGridEdge({ right: v })}
                  />
                </div>
              )}

              {!fixedShift && (
                <div className="space-y-1">
                  <label
                    className="text-[11px] font-medium block"
                    style={{ color: 'var(--cv-on-surface-variant)' }}
                  >
                    Guardia di destinazione
                  </label>
                  <select
                    value={selectedShiftId}
                    onChange={(e) => setSelectedShiftId(Number(e.target.value))}
                    className="w-full rounded-xl border px-3 py-2 text-[16px]"
                    style={{
                      backgroundColor: 'var(--cv-bg)',
                      borderColor: 'var(--cv-border)',
                      color: 'var(--cv-on-surface)',
                    }}
                  >
                    {shiftsList.length === 0 ? (
                      <option value={-1}>Nessuna guardia TPP disponibile</option>
                    ) : (
                      shiftsList.map((s) => {
                        const evaluated = sanitizeTppEvaluation(s.shift.tppEvaluation) !== null;
                        const kindLabel = SHIFT_KIND_LABELS[shiftKindFromCode(s.shift.kind)];
                        return (
                          <option key={s.shift.id} value={s.shift.id}>
                            {formatDateIt(s.shift.dateIso)} — {kindLabel}
                            {evaluated ? ' • valutata' : ''}
                          </option>
                        );
                      })
                    )}
                  </select>
                </div>
              )}

              <div className="pt-2 border-t space-y-2" style={{ borderColor: 'var(--cv-border)' }}>
                <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
                  Tocca una casella per correggerla ({evalStats.filledCount}/16)
                </p>
                <div className="grid grid-cols-[1.3fr_repeat(4,1fr)] gap-1 items-center">
                  <span />
                  {TPP_CRITERIA.map((cr) => (
                    <span
                      key={cr.code}
                      className="text-[10px] font-semibold text-center"
                      style={{ color: 'var(--cv-on-surface-variant)' }}
                    >
                      {cr.shortLabel}
                    </span>
                  ))}
                  {TPP_AREAS.map((area) => (
                    <div key={area.code} className="contents">
                      <span className="text-[11px] truncate pr-1">{area.shortLabel}</span>
                      {TPP_CRITERIA.map((cr) => {
                        const key = tppGradeKey(area.code, cr.code);
                        const g = getTppGrade(evaluation, area.code, cr.code);
                        const colors = g ? TPP_GRADE_COLORS[g] : null;
                        const isLow = lowConfKeys.has(key);
                        const isSelected = selectedCellKey === key;
                        return (
                          <button
                            key={cr.code}
                            type="button"
                            onClick={() => setSelectedCellKey(isSelected ? null : key)}
                            className="h-7 rounded-md text-xs font-bold"
                            style={{
                              backgroundColor: colors ? colors.bg : 'var(--cv-surface-variant)',
                              color: colors ? colors.fg : 'var(--cv-on-surface-variant)',
                              border: isSelected
                                ? '2px solid var(--cv-on-bg)'
                                : isLow
                                  ? '2px solid #F9A825'
                                  : '1px solid transparent',
                            }}
                          >
                            {g ?? '?'}
                          </button>
                        );
                      })}
                    </div>
                  ))}
                </div>

                {selectedArea && selectedCriterion && (
                  <div
                    className="rounded-xl p-2.5 flex items-center justify-between gap-2"
                    style={{ backgroundColor: 'var(--cv-surface-variant)' }}
                  >
                    <span className="text-[11px] font-semibold truncate">
                      {selectedArea.shortLabel} • {selectedCriterion.shortLabel}
                    </span>
                    <div className="flex items-center gap-1">
                      {TPP_GRADES.map((g) => {
                        const c = TPP_GRADE_COLORS[g.code];
                        return (
                          <button
                            key={g.code}
                            type="button"
                            onClick={() => {
                              setEvaluation((prev) =>
                                setTppGrade(
                                  prev,
                                  selectedArea.code as TppAreaCode,
                                  selectedCriterion.code as TppCriterionCode,
                                  g.code
                                )
                              );
                              setLowConfKeys((prev) => {
                                const next = new Set(prev);
                                next.delete(tppGradeKey(selectedArea.code, selectedCriterion.code));
                                return next;
                              });
                              setSelectedCellKey(null);
                            }}
                            className="w-8 h-7 rounded-md text-xs font-bold"
                            style={{ backgroundColor: c.bg, color: c.fg }}
                          >
                            {g.code}
                          </button>
                        );
                      })}
                    </div>
                  </div>
                )}

                <label className="flex items-center gap-2 text-xs pt-1 cursor-pointer select-none">
                  <input
                    type="checkbox"
                    checked={savePhotoLocally}
                    onChange={(e) => setSavePhotoLocally(e.target.checked)}
                    style={{ accentColor: 'var(--cv-selected)' }}
                  />
                  Salva anche foto della scheda (solo locale)
                </label>
              </div>
            </>
          )}
        </div>

        <div
          className="px-4 py-3 border-t flex items-center justify-end gap-2 shrink-0"
          style={{ borderColor: 'var(--cv-border)' }}
        >
          <button
            type="button"
            disabled={saving}
            onClick={safeDismiss}
            className="px-4 py-2 rounded-xl text-xs font-semibold disabled:opacity-50"
          >
            Annulla
          </button>
          <button
            type="button"
            disabled={!loaded || !targetShift || evalStats.isEmpty || scanning || saving}
            onClick={() => {
              if (!targetShift || !loaded || saving) return;
              const clean = sanitizeTppEvaluation(evaluation);
              if (!clean) return;
              const existingNotes =
                sanitizeTppEvaluation(targetShift.shift.tppEvaluation)?.notes ?? '';
              const merged: TppEvaluation = { ...clean, notes: existingNotes };
              setSaving(true);
              void Promise.resolve(
                onConfirm(targetShift, merged, savePhotoLocally ? loaded.dataUrl : null)
              )
                .catch((err) => {
                  const isQuota =
                    err instanceof Error && err.name === 'QuotaExceededError';
                  setStatusMsg(
                    isQuota
                      ? "Spazio di archiviazione insufficiente: deseleziona 'Salva anche foto della scheda' e riprova."
                      : err instanceof Error
                        ? err.message
                        : 'Errore nel salvataggio della valutazione.'
                  );
                  setSaving(false);
                });
            }}
            className="px-4 py-2 rounded-xl text-xs font-bold disabled:opacity-45"
            style={{
              backgroundColor: 'var(--cv-selected)',
              color: 'var(--cv-on-selected)',
            }}
          >
            {saving ? 'Salvataggio...' : 'Salva valutazione'}
          </button>
        </div>
      </div>
    </div>
  );
}

function EdgeSlider({
  label,
  value,
  min,
  max,
  onChange,
}: {
  label: string;
  value: number;
  min: number;
  max: number;
  onChange: (value: number) => void;
}) {
  return (
    <div className="flex items-center gap-2">
      <span
        className="text-[11px] w-12 shrink-0"
        style={{ color: 'var(--cv-on-surface-variant)' }}
      >
        {label}
      </span>
      <input
        type="range"
        min={min}
        max={max}
        step={0.005}
        value={Math.min(max, Math.max(min, value))}
        onChange={(e) => onChange(Number(e.target.value))}
        className="w-full"
        style={{ accentColor: 'var(--cv-selected)' }}
      />
    </div>
  );
}
