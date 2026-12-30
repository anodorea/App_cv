import { Camera, ChevronRight, Image as ImageIcon, X } from 'lucide-react';
import { useMemo, useState } from 'react';
import {
  buildReportExportData,
  type ReportExportData,
} from '../../data/export/reportExportModels.ts';
import {
  getOrderedStations,
  type AppSettings,
  type CustomEquipmentEntity,
  type ShiftWithDetails,
  type TppProgressUi,
} from '../../data/models.ts';
import {
  formatShortDayIt,
  isValidIsoDate,
  type IsoDate,
} from '../../data/schedule/dateUtils.ts';
import {
  computeShiftDurationMinutes,
  formatDurationMinutes,
} from '../../data/schedule/nextShiftResolver.ts';
import { SHIFT_KIND_LABELS, shiftKindFromCode } from '../../data/schedule/shiftScheduleEngine.ts';
import {
  filterTppShiftsForList,
  tppFormattedTotal,
  tppOverTargetMinutes,
  tppProgressFraction,
  tppRemainingMinutes,
} from '../../data/stats/statsEngine.ts';
import {
  computeTppEvaluationOverview,
  formatScoreIt,
  sanitizeTppEvaluation,
  TPP_AREAS,
  tppGradeFromScore,
  type TppEvaluation,
} from '../../data/tpp/tppEvaluation.ts';
import { useModalLock } from '../../hooks/useModalLock.ts';
import { CvCompactTopBar } from '../components/CvComponents.tsx';
import { ExportReportDialog } from '../components/ExportReportDialog.tsx';
import {
  TppEvaluationSummaryChip,
  TppGradeBadge,
  TppSheetScannerModal,
} from '../components/TppEvaluationComponents.tsx';
import { vehicleColorFromCode } from '../themeColors.ts';

export function TppScreen({
  allShifts,
  customEquipment,
  settings,
  tppProgress,
  todayIso,
  nowMs,
  isDarkTheme,
  onBack,
  onOpenShift,
  onUpdateTppConfig,
  onSaveTppEvaluation,
}: {
  allShifts: ShiftWithDetails[];
  customEquipment: CustomEquipmentEntity[];
  settings: AppSettings;
  tppProgress: TppProgressUi;
  todayIso: IsoDate;
  nowMs: number;
  isDarkTheme: boolean;
  onBack: () => void;
  onOpenShift: (shiftId: number) => void;
  onUpdateTppConfig: (extraHours: number, startDateIso: string) => Promise<void>;
  onSaveTppEvaluation: (
    shiftId: number,
    evaluation: TppEvaluation | null,
    photoDataUrl?: string | null
  ) => Promise<void>;
}) {
  const tppShifts = useMemo(
    () => filterTppShiftsForList(allShifts, settings.tppStartDateIso),
    [allShifts, settings.tppStartDateIso]
  );

  const overview = useMemo(() => computeTppEvaluationOverview(tppShifts), [tppShifts]);

  const [showConfig, setShowConfig] = useState(false);
  const [showScanner, setShowScanner] = useState(false);
  const [exportData, setExportData] = useState<ReportExportData | null>(null);

  const tppFrac = tppProgressFraction(tppProgress);
  const tppRem = tppRemainingMinutes(tppProgress);
  const tppOver = tppOverTargetMinutes(tppProgress);
  const extraNote = tppProgress.extraHours > 0 ? ` + ${tppProgress.extraHours}h pregresse` : '';
  const statusText =
    tppOver > 0
      ? `Minimo 100h superato (+${formatDurationMinutes(tppOver)})`
      : tppRem === 0
        ? 'Minimo 100h raggiunto ✓'
        : `Mancano ${formatDurationMinutes(tppRem)}`;

  return (
    <div className="min-h-dvh safe-bottom-pad max-w-lg mx-auto">
      <CvCompactTopBar
        backLabel="Indietro"
        title="Tirocinio TPP"
        onBack={onBack}
        trailing={
          <button
            type="button"
            onClick={() => setShowConfig(true)}
            className="px-2.5 py-1.5 rounded-lg text-xs font-semibold"
            style={{ color: 'var(--cv-primary)' }}
          >
            Imposta
          </button>
        }
      />

      <div className="px-4 pt-3 space-y-3.5">
        <section
          className="rounded-2xl p-4 border space-y-3"
          style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        >
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-sm font-bold">Progresso TPP — 100 ore</h2>
            <span className="text-sm font-bold" style={{ color: 'var(--cv-primary)' }}>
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

          <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
            {tppProgress.countedShifts} guardie{extraNote} • {statusText}
          </p>

          <div className="flex items-center gap-2">
            <button
              type="button"
              disabled={tppShifts.length === 0}
              onClick={() => setShowScanner(true)}
              className="flex-1 inline-flex items-center justify-center gap-1.5 px-3 py-2.5 rounded-xl text-xs font-bold disabled:opacity-45"
              style={{
                backgroundColor: 'var(--cv-selected)',
                color: 'var(--cv-on-selected)',
              }}
            >
              <Camera size={15} />
              Scansiona scheda
            </button>
            <button
              type="button"
              onClick={() =>
                setExportData(
                  buildReportExportData({
                    scope: { type: 'training' },
                    allShifts,
                    customEquipment,
                    settings,
                    tppProgress,
                    todayIso,
                    nowMs,
                  })
                )
              }
              className="px-3.5 py-2.5 rounded-xl border text-xs font-semibold shrink-0"
              style={{ borderColor: 'var(--cv-border)' }}
            >
              Esporta PDF
            </button>
          </div>
        </section>

        {overview.evaluatedShifts > 0 && (
          <section
            className="rounded-2xl p-4 border space-y-3"
            style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
          >
            <div className="flex items-center justify-between gap-2">
              <h2 className="text-sm font-bold">Riepilogo valutazioni</h2>
              {overview.overallAverage !== null && (
                <TppGradeBadge
                  grade={tppGradeFromScore(overview.overallAverage)}
                  label={`${tppGradeFromScore(overview.overallAverage)} • ${formatScoreIt(overview.overallAverage)}`}
                />
              )}
            </div>

            <div className="flex items-center justify-between gap-2 flex-wrap">
              <span className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                {overview.evaluatedShifts} / {overview.totalShifts} guardie valutate
              </span>
              <div className="flex items-center gap-1">
                {overview.countO > 0 && <TppGradeBadge grade="O" label={`${overview.countO} O`} />}
                {overview.countB > 0 && <TppGradeBadge grade="B" label={`${overview.countB} B`} />}
                {overview.countA > 0 && <TppGradeBadge grade="A" label={`${overview.countA} A`} />}
                {overview.countI > 0 && <TppGradeBadge grade="I" label={`${overview.countI} I`} />}
              </div>
            </div>

            <div className="grid grid-cols-4 gap-1.5">
              {TPP_AREAS.map((area) => {
                const avg = overview.areaAverages[area.code];
                return (
                  <div
                    key={area.code}
                    className="rounded-xl px-1.5 py-2 text-center"
                    style={{ backgroundColor: 'var(--cv-surface-variant)' }}
                  >
                    <p
                      className="text-[10px] truncate"
                      style={{ color: 'var(--cv-on-surface-variant)' }}
                    >
                      {area.shortLabel}
                    </p>
                    <p className="text-sm font-bold">{avg !== undefined ? formatScoreIt(avg) : '—'}</p>
                  </div>
                );
              })}
            </div>
          </section>
        )}

        <div className="space-y-2.5 pt-1">
          <h3 className="text-base font-semibold">Guardie TPP ({tppShifts.length})</h3>

          {tppShifts.length === 0 ? (
            <section
              className="rounded-2xl p-4 border space-y-1.5"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <p className="text-sm font-semibold">Nessuna guardia TPP registrata</p>
              <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                Le guardie aggiunte mentre il profilo è impostato su TPP compaiono qui
                automaticamente con ore e valutazione.
              </p>
            </section>
          ) : (
            tppShifts.map((bundle) => {
              const { shift } = bundle;
              const stations = getOrderedStations(bundle);
              const durationLabel = formatDurationMinutes(computeShiftDurationMinutes(shift));
              const evalData = sanitizeTppEvaluation(shift.tppEvaluation);
              const isSkipped = shift.status === 'SALTATA';
              return (
                <button
                  key={shift.id}
                  type="button"
                  onClick={() => shift.id !== undefined && onOpenShift(shift.id)}
                  className="w-full text-left rounded-2xl p-3.5 border flex items-center gap-3 active:opacity-80"
                  style={{
                    backgroundColor: 'var(--cv-surface)',
                    borderColor: 'var(--cv-border)',
                  }}
                >
                  <div className="flex-1 min-w-0 space-y-1.5">
                    <p className="text-sm font-bold truncate">{formatShortDayIt(shift.dateIso)}</p>
                    <p
                      className="text-xs truncate"
                      style={{ color: 'var(--cv-on-surface-variant)' }}
                    >
                      {SHIFT_KIND_LABELS[shiftKindFromCode(shift.kind)]} • {shift.startTime}–
                      {shift.endTime} • {durationLabel}
                    </p>
                    <div className="flex items-center gap-1.5 flex-wrap">
                      {isSkipped ? (
                        <span
                          className="px-1.5 py-0.5 rounded-md text-[11px] font-medium"
                          style={{
                            backgroundColor: 'var(--cv-surface-variant)',
                            color: 'var(--cv-on-surface-variant)',
                          }}
                        >
                          Assente
                        </span>
                      ) : (
                        stations.slice(0, 2).map((st, idx) => (
                          <span
                            key={st.id ?? idx}
                            className="px-1.5 py-0.5 rounded-md text-[11px] font-bold text-white"
                            style={{ backgroundColor: vehicleColorFromCode(String(st.vehicleType)) }}
                          >
                            {st.stationCode}
                          </span>
                        ))
                      )}
                      <TppEvaluationSummaryChip evaluation={evalData} />
                      {shift.tppSheetPhotoDataUrl && (
                        <ImageIcon
                          size={13}
                          style={{ color: 'var(--cv-on-surface-variant)' }}
                        />
                      )}
                    </div>
                  </div>
                  <ChevronRight
                    size={18}
                    style={{ color: 'var(--cv-on-surface-variant)' }}
                    className="shrink-0"
                  />
                </button>
              );
            })
          )}
        </div>
      </div>

      {showConfig && (
        <TppConfigModal
          initialExtraHours={settings.tppExtraHours}
          initialStartDateIso={settings.tppStartDateIso}
          todayIso={todayIso}
          onDismiss={() => setShowConfig(false)}
          onSave={async (extra, startIso) => {
            await onUpdateTppConfig(extra, startIso);
            setShowConfig(false);
          }}
        />
      )}

      {showScanner && (
        <TppSheetScannerModal
          availableTppShifts={tppShifts}
          onDismiss={() => setShowScanner(false)}
          onConfirm={async (target, evaluation, photoDataUrl) => {
            if (target.shift.id !== undefined) {
              await onSaveTppEvaluation(target.shift.id, evaluation, photoDataUrl ?? undefined);
            }
            setShowScanner(false);
          }}
        />
      )}

      {exportData && (
        <ExportReportDialog
          data={exportData}
          initialDarkTheme={isDarkTheme}
          initialFormat="PDF"
          onClose={() => setExportData(null)}
        />
      )}
    </div>
  );
}

function TppConfigModal({
  initialExtraHours,
  initialStartDateIso,
  todayIso,
  onDismiss,
  onSave,
}: {
  initialExtraHours: number;
  initialStartDateIso: string;
  todayIso: IsoDate;
  onDismiss: () => void;
  onSave: (extraHours: number, startDateIso: string) => Promise<void>;
}) {
  const [extraText, setExtraText] = useState(String(initialExtraHours));
  const [startText, setStartText] = useState(initialStartDateIso);
  const [saving, setSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const safeDismiss = () => {
    if (!saving) onDismiss();
  };
  useModalLock(safeDismiss, true);

  const parsed = Number(extraText);
  const hoursValid = extraText.trim() !== '' && Number.isFinite(parsed) && parsed >= 0 && parsed <= 200;
  const dateValid = !startText.trim() || isValidIsoDate(startText.trim());
  const valid = hoursValid && dateValid;

  const handleSave = async () => {
    if (!valid || saving) return;
    setSaving(true);
    setErrorMsg(null);
    try {
      await onSave(Math.trunc(parsed), startText.trim());
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Errore nel salvataggio.');
      setSaving(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 cv-backdrop-fade"
      style={{ backgroundColor: 'rgba(0,0,0,0.55)' }}
      onClick={safeDismiss}
    >
      <div
        className="w-full max-w-sm rounded-2xl border p-4 space-y-3 cv-dialog-pop"
        style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <h3 className="text-base font-bold">Contatore 100h TPP</h3>
          <button
            type="button"
            disabled={saving}
            onClick={safeDismiss}
            className="w-8 h-8 rounded-full flex items-center justify-center disabled:opacity-50"
            aria-label="Chiudi"
          >
            <X size={18} />
          </button>
        </div>

        <div className="space-y-2.5">
          <div>
            <label className="text-xs font-medium block mb-1">Ore già svolte fuori app</label>
            <input
              type="number"
              min={0}
              max={200}
              value={extraText}
              onChange={(e) => setExtraText(e.target.value)}
              className="w-full rounded-xl border px-3 py-2 text-[16px] bg-transparent"
              style={{ borderColor: hoursValid ? 'var(--cv-border)' : 'var(--cv-error)' }}
            />
          </div>
          <div>
            <label className="text-xs font-medium block mb-1">
              Data inizio TPP (AAAA-MM-GG, opzionale)
            </label>
            <input
              type="text"
              value={startText}
              onChange={(e) => setStartText(e.target.value)}
              placeholder="Vuoto = conta tutte le guardie TPP"
              className="w-full rounded-xl border px-3 py-2 text-[16px] bg-transparent"
              style={{ borderColor: dateValid ? 'var(--cv-border)' : 'var(--cv-error)' }}
            />
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setStartText('')}
              className="px-3 py-1.5 rounded-lg text-xs font-semibold border"
              style={{
                backgroundColor: !startText.trim() ? 'var(--cv-selected)' : 'var(--cv-surface-variant)',
                color: !startText.trim() ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                borderColor: 'var(--cv-border)',
              }}
            >
              Tutte
            </button>
            <button
              type="button"
              onClick={() => setStartText(todayIso)}
              className="px-3 py-1.5 rounded-lg text-xs font-semibold border"
              style={{
                backgroundColor:
                  startText.trim() === todayIso ? 'var(--cv-selected)' : 'var(--cv-surface-variant)',
                color:
                  startText.trim() === todayIso ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                borderColor: 'var(--cv-border)',
              }}
            >
              Da oggi
            </button>
          </div>
        </div>

        {errorMsg && (
          <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
            {errorMsg}
          </p>
        )}

        <div className="flex justify-end gap-2 pt-1">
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
            disabled={!valid || saving}
            onClick={() => void handleSave()}
            className="px-4 py-2 rounded-xl text-xs font-bold disabled:opacity-45"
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
  );
}
