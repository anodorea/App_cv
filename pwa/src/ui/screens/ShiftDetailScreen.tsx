import {
  CheckCircle2,
  ChevronDown,
  Circle,
  Edit2,
  Share2,
  Trash2,
} from 'lucide-react';
import { useEffect, useMemo, useRef, useState } from 'react';
import {
  buildReportExportData,
  type ReportExportData,
} from '../../data/export/reportExportModels.ts';
import {
  findClass,
  findDynamic,
  findFoundPathology,
  findProcedure,
  locationFromCode,
  returnOutcomeFromCode,
  severityFromCode,
} from '../../data/catalog/codici118Catalog.ts';
import {
  ASSISTENZA_STATIONS,
  equipmentNameForKey,
  STATIONS_CATALOG,
  VEHICLE_TYPES,
  VOLONTARIO_ROLES,
  volontarioRoleFromCode,
  type StationPreset,
} from '../../data/catalog/cvTorinoCatalog.ts';
import {
  getEmergencyInterventions,
  getEventLocation,
  getOrderedStations,
  getSecondaryTrips,
  hasSecondariStation,
  isAssistenzaShift,
  isOnlySecondari,
  isTppShift,
  SHIFT_STATUS_OPTIONS,
  shiftStatusFromCode,
  type AppSettings,
  type CustomEquipmentEntity,
  type InterventionEntity,
  type ShiftEntity,
  type ShiftStationEntity,
  type ShiftStatusCode,
  type ShiftWithDetails,
  type TppProgressUi,
} from '../../data/models.ts';
import { sanitizeTppEvaluation, type TppEvaluation } from '../../data/tpp/tppEvaluation.ts';
import {
  formatHmTime,
  formatShortDayIt,
  parseHmTime,
  type IsoDate,
} from '../../data/schedule/dateUtils.ts';
import { SHIFT_KIND_LABELS, shiftKindFromCode } from '../../data/schedule/shiftScheduleEngine.ts';
import { useModalLock } from '../../hooks/useModalLock.ts';
import { CvCollapsible, CvCompactTopBar } from '../components/CvComponents.tsx';
import { ExportReportDialog } from '../components/ExportReportDialog.tsx';
import {
  TppEvaluationEditorModal,
  TppEvaluationMatrixPreview,
  TppEvaluationSummaryChip,
  TppSheetPhotoViewerModal,
  TppSheetScannerModal,
} from '../components/TppEvaluationComponents.tsx';
import {
  COLOR_ASSISTENZA_VIOLET,
  COLOR_SECONDARI_GREEN,
  returnOutcomeColors,
  severityColors,
  vehicleColorFromCode,
} from '../themeColors.ts';

export function ShiftDetailScreen({
  bundle,
  settings,
  tppProgress,
  customEquipment,
  todayIso,
  isDarkTheme,
  isLoading,
  onBack,
  onUpdateShift,
  onUpdateAssistenza,
  onDeleteShift,
  onAddPresetStation,
  onToggleStationChecklist,
  onDeleteStation,
  onNewIntervention,
  onAddSecondaryTrip,
  onEditIntervention,
  onDeleteIntervention,
  onSaveTppEvaluation,
}: {
  bundle: ShiftWithDetails | null;
  settings: AppSettings;
  tppProgress: TppProgressUi;
  customEquipment: CustomEquipmentEntity[];
  todayIso: IsoDate;
  isDarkTheme: boolean;
  isLoading?: boolean;
  onBack: () => void;
  onUpdateShift: (shift: ShiftEntity) => void;
  onUpdateAssistenza: (
    shift: ShiftEntity,
    existingStation: ShiftStationEntity | null,
    postazione: string,
    eventName: string,
    location: string
  ) => Promise<void>;
  onDeleteShift: (shiftId: number) => Promise<void>;
  onAddPresetStation: (preset: StationPreset) => void;
  onToggleStationChecklist: (station: ShiftStationEntity) => void;
  onDeleteStation: (station: ShiftStationEntity) => void;
  onNewIntervention: () => void;
  onAddSecondaryTrip: () => void;
  onEditIntervention: (interventionId: number) => void;
  onDeleteIntervention: (interventionId: number) => void;
  onSaveTppEvaluation: (
    shiftId: number,
    evaluation: TppEvaluation | null,
    photoDataUrl?: string | null
  ) => Promise<void>;
}) {
  const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState<string | null>(null);
  const [showStationPicker, setShowStationPicker] = useState(false);
  const [showTppEditor, setShowTppEditor] = useState(false);
  const [showTppScanner, setShowTppScanner] = useState(false);
  const [showTppPhotoViewer, setShowTppPhotoViewer] = useState(false);
  const [exportData, setExportData] = useState<ReportExportData | null>(null);

  const shift = bundle?.shift;
  const orderedStations = useMemo(
    () => (bundle ? getOrderedStations(bundle) : []),
    [bundle]
  );
  const firstAssStation = orderedStations[0] ?? null;

  const [startTime, setStartTime] = useState(shift?.startTime ?? '');
  const [endTime, setEndTime] = useState(shift?.endTime ?? '');
  const [notes, setNotes] = useState(shift?.notes ?? '');
  const [eventName, setEventName] = useState(shift?.supportSquad ?? '');
  const [eventLocation, setEventLocation] = useState(bundle ? getEventLocation(bundle) : '');
  const [assStationCode, setAssStationCode] = useState(
    firstAssStation?.stationCode || ASSISTENZA_STATIONS[0]
  );
  const [assSavedHint, setAssSavedHint] = useState(false);
  const [assSaving, setAssSaving] = useState(false);
  const [assErrorMsg, setAssErrorMsg] = useState<string | null>(null);
  const hintTimerRef = useRef<number | null>(null);

  useModalLock(() => setShowDeleteConfirm(false), showDeleteConfirm);
  useModalLock(() => setShowStationPicker(false), showStationPicker);

  useEffect(() => {
    return () => {
      if (hintTimerRef.current !== null) window.clearTimeout(hintTimerRef.current);
    };
  }, []);

  const sanitizedAssLocation = bundle ? getEventLocation(bundle) : '';

  useEffect(() => {
    if (!shift) return;
    setStartTime(shift.startTime);
    setEndTime(shift.endTime);
    setNotes(shift.notes);
    setEventName(shift.supportSquad);
    setEventLocation(sanitizedAssLocation);
    setAssStationCode(firstAssStation?.stationCode || ASSISTENZA_STATIONS[0]);
    setAssErrorMsg(null);
  }, [
    shift?.id,
    shift?.startTime,
    shift?.endTime,
    shift?.notes,
    shift?.supportSquad,
    firstAssStation?.stationCode,
    sanitizedAssLocation,
  ]);

  if (!bundle || !shift) {
    const showSpinner = isLoading || deleting;
    return (
      <div className="min-h-dvh max-w-lg mx-auto">
        <CvCompactTopBar backLabel="Indietro" title="Dettaglio guardia" onBack={onBack} />
        <div className="p-4 space-y-3">
          <p className="text-sm" style={{ color: 'var(--cv-on-surface-variant)' }}>
            {deleting ? 'Eliminazione in corso...' : showSpinner ? 'Caricamento guardia...' : 'Guardia non trovata.'}
          </p>
          {!showSpinner && (
            <button
              type="button"
              onClick={onBack}
              className="px-4 py-2 rounded-xl text-xs font-semibold"
              style={{ backgroundColor: 'var(--cv-selected)', color: 'var(--cv-on-selected)' }}
            >
              Torna indietro
            </button>
          )}
        </div>
      </div>
    );
  }

  const formattedDate = formatShortDayIt(shift.dateIso);
  const isPastShift = shift.dateIso < todayIso;
  const currentStatus = shiftStatusFromCode(shift.status);

  const statusLabelFor = (code: ShiftStatusCode) =>
    code === 'COMPLETATA' ? 'Presente' : code === 'SALTATA' ? 'Assente' : 'Programmata';

  const availableStatuses =
    isPastShift && currentStatus !== 'PROGRAMMATA'
      ? SHIFT_STATUS_OPTIONS.filter((s) => s.code !== 'PROGRAMMATA')
      : SHIFT_STATUS_OPTIONS;

  const existingCodes = new Set(orderedStations.map((s) => s.stationCode.trim().toUpperCase()));
  const availablePresets = STATIONS_CATALOG.filter(
    (p) => !existingCodes.has(p.code.trim().toUpperCase())
  );

  const emergIvs = getEmergencyInterventions(bundle);
  const secTrips = getSecondaryTrips(bundle);
  const onlySecondari = isOnlySecondari(bundle);

  return (
    <div className="min-h-dvh safe-bottom-pad max-w-lg mx-auto">
      <CvCompactTopBar
        backLabel="Indietro"
        title={formattedDate}
        onBack={onBack}
        trailing={
          <div className="flex items-center gap-0.5">
            <button
              type="button"
              onClick={() =>
                setExportData(
                  buildReportExportData({
                    scope: { type: 'singleShift', shift: bundle },
                    allShifts: [bundle],
                    customEquipment,
                    settings,
                    tppProgress,
                    todayIso,
                  })
                )
              }
              className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg active:opacity-60"
              style={{ color: 'var(--cv-primary)' }}
              title="Esporta scheda PNG / PDF"
              aria-label="Esporta scheda"
            >
              <Share2 size={18} />
            </button>
            <button
              type="button"
              onClick={() => setShowDeleteConfirm(true)}
              className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg active:opacity-60"
              style={{ color: 'var(--cv-error)' }}
              aria-label="Elimina guardia"
            >
              <Trash2 size={18} />
            </button>
          </div>
        }
      />

      <div className="px-4 pt-3 space-y-3.5">
        {deleteError && (
          <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
            {deleteError}
          </p>
        )}
        {isAssistenzaShift(bundle) ? (
          <section
            className="rounded-2xl p-4 border space-y-3"
            style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
          >
            <span
              className="inline-block px-2.5 py-1 rounded-md text-xs font-bold text-white"
              style={{ backgroundColor: COLOR_ASSISTENZA_VIOLET }}
            >
              Assistenza sanitaria
            </span>

            <div>
              <label className="text-[11px] font-medium block mb-1">Evento</label>
              <input
                type="text"
                value={eventName}
                onChange={(e) => setEventName(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border text-[16px]"
                style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
              />
            </div>

            <div>
              <label className="text-[11px] font-medium block mb-1">Luogo (opzionale)</label>
              <input
                type="text"
                value={eventLocation}
                onChange={(e) => setEventLocation(e.target.value)}
                placeholder="es. Stadio Olimpico, Piazza Castello"
                className="w-full px-3 py-2 rounded-xl border text-[16px]"
                style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
              />
            </div>

            <div className="space-y-1.5">
              <p className="text-xs font-medium">Postazione</p>
              <div className="flex flex-wrap gap-1.5">
                {ASSISTENZA_STATIONS.map((st) => {
                  const active = st === assStationCode;
                  return (
                    <button
                      key={st}
                      type="button"
                      onClick={() => setAssStationCode(st)}
                      className="px-3 py-1.5 rounded-lg text-xs font-semibold border"
                      style={{
                        backgroundColor: active ? 'var(--cv-selected)' : 'var(--cv-surface-variant)',
                        color: active ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                        borderColor: 'var(--cv-border)',
                      }}
                    >
                      {st}
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="grid grid-cols-2 gap-2">
              <div>
                <label className="text-[11px] font-medium block mb-1">Inizio</label>
                <input
                  type="text"
                  value={startTime}
                  onChange={(e) => setStartTime(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl border text-[16px]"
                  style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
                />
              </div>
              <div>
                <label className="text-[11px] font-medium block mb-1">Fine</label>
                <input
                  type="text"
                  value={endTime}
                  onChange={(e) => setEndTime(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl border text-[16px]"
                  style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
                />
              </div>
            </div>

            <div>
              <label className="text-[11px] font-medium block mb-1">Note assistenza</label>
              <textarea
                rows={2}
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border text-[16px]"
                style={{ backgroundColor: 'var(--cv-bg)', borderColor: 'var(--cv-border)' }}
              />
            </div>

            {assErrorMsg && (
              <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
                {assErrorMsg}
              </p>
            )}

            <button
              type="button"
              disabled={assSaving}
              onClick={() => {
                if (assSaving) return;
                const cleanEv = eventName.trim();
                if (!cleanEv) {
                  setAssErrorMsg("Inserisci il nome dell'evento.");
                  return;
                }
                const sParsed = parseHmTime(startTime);
                const eParsed = parseHmTime(endTime);
                if (!sParsed || !eParsed) {
                  setAssErrorMsg('Inserisci gli orari nel formato HH:mm (es. 08:00).');
                  return;
                }
                setAssErrorMsg(null);
                setAssSaving(true);
                void onUpdateAssistenza(
                  {
                    ...shift,
                    startTime: formatHmTime(sParsed.hours, sParsed.minutes),
                    endTime: formatHmTime(eParsed.hours, eParsed.minutes),
                    notes: notes.trim(),
                    supportSquad: cleanEv,
                  },
                  firstAssStation,
                  assStationCode,
                  cleanEv,
                  eventLocation.trim()
                )
                  .then(() => {
                    setAssSavedHint(true);
                    if (hintTimerRef.current !== null) window.clearTimeout(hintTimerRef.current);
                    hintTimerRef.current = window.setTimeout(() => setAssSavedHint(false), 2000);
                  })
                  .catch((err) => {
                    setAssErrorMsg(
                      err instanceof Error ? err.message : 'Errore nel salvataggio assistenza.'
                    );
                  })
                  .finally(() => {
                    setAssSaving(false);
                  });
              }}
              className="w-full py-2.5 rounded-xl text-sm font-bold disabled:opacity-50"
              style={{ backgroundColor: 'var(--cv-primary)', color: 'var(--cv-on-primary)' }}
            >
              {assSaving ? 'Salvataggio...' : assSavedHint ? 'Assistenza salvata ✓' : 'Salva assistenza'}
            </button>
          </section>
        ) : (
          <>
            <section
              className="rounded-2xl p-4 border space-y-2.5"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <div className="flex items-center justify-between gap-2">
                <h2 className="text-base font-bold">
                  {SHIFT_KIND_LABELS[shiftKindFromCode(shift.kind)]}
                  {shift.supportSquad.trim() ? ` — ${shift.supportSquad.trim()}` : ''}
                </h2>
                <select
                  value={currentStatus}
                  onChange={(e) =>
                    onUpdateShift({
                      ...shift,
                      status: e.target.value,
                    })
                  }
                  aria-label="Stato guardia"
                  className="px-2.5 py-1.5 rounded-xl border text-sm font-semibold shrink-0"
                  style={{
                    backgroundColor: 'var(--cv-surface-variant)',
                    borderColor: 'var(--cv-border)',
                    color: 'var(--cv-on-surface)',
                  }}
                >
                  {availableStatuses.map((st) => (
                    <option key={st.code} value={st.code}>
                      {statusLabelFor(st.code)}
                    </option>
                  ))}
                </select>
              </div>
              <div className="flex items-center justify-between gap-2">
                <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                  Orario: {shift.startTime} – {shift.endTime}
                </p>
                <select
                  value={volontarioRoleFromCode(shift.role).code}
                  onChange={(e) =>
                    onUpdateShift({
                      ...shift,
                      role: e.target.value,
                    })
                  }
                  aria-label="Qualifica guardia"
                  className="px-2.5 py-1 rounded-full text-[11px] font-semibold border"
                  style={{
                    backgroundColor:
                      volontarioRoleFromCode(shift.role).code === 'TPP'
                        ? 'rgba(4, 120, 87, 0.16)'
                        : 'var(--cv-surface-variant)',
                    color:
                      volontarioRoleFromCode(shift.role).code === 'TPP'
                        ? 'var(--cv-primary)'
                        : 'var(--cv-on-surface-variant)',
                    borderColor: 'var(--cv-border)',
                  }}
                >
                  {VOLONTARIO_ROLES.map((r) => (
                    <option key={r.code} value={r.code}>
                      Qualifica: {r.shortLabel}
                    </option>
                  ))}
                </select>
              </div>
            </section>

            <section
              className="rounded-2xl p-4 border space-y-2.5"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <div className="flex items-center justify-between gap-2">
                <h3 className="text-sm font-bold">Postazioni ({orderedStations.length})</h3>
                <div className="relative">
                  <button
                    type="button"
                    onClick={() => setShowStationPicker((v) => !v)}
                    className="px-3 py-1.5 rounded-xl border text-xs font-semibold flex items-center gap-1"
                    style={{ borderColor: 'var(--cv-border)' }}
                  >
                    + Aggiungi
                    <ChevronDown size={14} />
                  </button>

                  {showStationPicker && (
                    <div
                      className="fixed inset-0 z-50 flex items-end sm:items-center justify-center p-4"
                      style={{ backgroundColor: 'rgba(0,0,0,0.58)' }}
                      onClick={() => setShowStationPicker(false)}
                    >
                      <div
                        className="w-full max-w-md max-h-[75dvh] flex flex-col rounded-2xl border overflow-hidden shadow-xl"
                        style={{
                          backgroundColor: 'var(--cv-surface)',
                          borderColor: 'var(--cv-border)',
                        }}
                        onClick={(e) => e.stopPropagation()}
                        role="dialog"
                        aria-modal="true"
                        aria-label="Seleziona postazione"
                      >
                        <div
                          className="px-4 py-3 border-b flex items-center justify-between gap-2 shrink-0"
                          style={{ borderColor: 'var(--cv-border)' }}
                        >
                          <h3 className="text-sm font-bold">Aggiungi postazione</h3>
                          <button
                            type="button"
                            onClick={() => setShowStationPicker(false)}
                            className="px-2.5 py-1 rounded-lg text-xs font-semibold"
                            style={{ color: 'var(--cv-primary)' }}
                          >
                            Chiudi
                          </button>
                        </div>
                        <div className="overflow-y-auto overscroll-contain safe-bottom-modal">
                          {availablePresets.length === 0 ? (
                            <div
                              className="p-4 text-xs"
                              style={{ color: 'var(--cv-on-surface-variant)' }}
                            >
                              Tutte le postazioni già presenti
                            </div>
                          ) : (
                            availablePresets.map((preset) => (
                              <button
                                key={preset.code}
                                type="button"
                                onClick={() => {
                                  setShowStationPicker(false);
                                  onAddPresetStation(preset);
                                }}
                                className="w-full px-4 py-3 text-left text-xs flex items-center gap-2.5 hover:bg-black/10 border-b last:border-b-0"
                                style={{ borderColor: 'var(--cv-border)' }}
                              >
                                <span
                                  className="px-1.5 py-0.5 rounded text-[10px] font-bold text-white shrink-0"
                                  style={{
                                    backgroundColor: vehicleColorFromCode(preset.vehicleType),
                                  }}
                                >
                                  {VEHICLE_TYPES[preset.vehicleType].shortLabel}
                                </span>
                                <span className="truncate">
                                  {preset.location
                                    ? `${preset.code} — ${preset.location}`
                                    : preset.code}
                                </span>
                              </button>
                            ))
                          )}
                        </div>
                      </div>
                    </div>
                  )}
                </div>
              </div>

              {orderedStations.map((st, idx) => (
                <div
                  key={st.id ?? idx}
                  className="rounded-xl p-3 border space-y-2"
                  style={{ borderColor: 'var(--cv-border)', backgroundColor: 'var(--cv-bg)' }}
                >
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2 min-w-0">
                      <span
                        className="px-1.5 py-0.5 rounded-md text-[11px] font-bold text-white shrink-0"
                        style={{ backgroundColor: vehicleColorFromCode(String(st.vehicleType)) }}
                      >
                        {st.vehicleType}
                      </span>
                      <span className="text-sm font-semibold truncate">
                        {st.location ? `${st.stationCode} — ${st.location}` : st.stationCode}
                      </span>
                    </div>
                    <button
                      type="button"
                      onClick={() => onDeleteStation(st)}
                      className="min-w-[40px] min-h-[40px] -m-1.5 flex items-center justify-center rounded-lg active:opacity-60"
                      aria-label="Rimuovi postazione"
                    >
                      <Trash2 size={15} />
                    </button>
                  </div>

                  <button
                    type="button"
                    onClick={() => onToggleStationChecklist(st)}
                    className="px-2.5 py-1.5 rounded-lg border text-xs font-semibold inline-flex items-center gap-1.5"
                    style={{
                      backgroundColor: st.checklistDone ? 'var(--cv-selected)' : 'transparent',
                      borderColor: st.checklistDone ? 'var(--cv-selected)' : 'var(--cv-border)',
                      color: st.checklistDone ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                    }}
                  >
                    {st.checklistDone ? <CheckCircle2 size={14} /> : <Circle size={14} />}
                    {st.checklistDone ? 'Checklist mezzo fatta ✓' : 'Segna checklist mezzo'}
                  </button>
                </div>
              ))}
            </section>

            {onlySecondari ? (
              <div className="space-y-2.5">
                <div className="flex items-center justify-between gap-2">
                  <h3 className="text-base font-semibold">Servizi ({secTrips.length})</h3>
                  <button
                    type="button"
                    onClick={onAddSecondaryTrip}
                    className="px-3.5 py-2 rounded-xl text-xs font-bold"
                    style={{
                      backgroundColor: 'var(--cv-selected)',
                      color: 'var(--cv-on-selected)',
                    }}
                  >
                    + Secondario
                  </button>
                </div>
                {secTrips.map((trip, idx) => (
                  <SecondaryTripCard
                    key={trip.id ?? idx}
                    index={idx + 1}
                    onDelete={() => trip.id !== undefined && onDeleteIntervention(trip.id)}
                  />
                ))}
              </div>
            ) : (
              <div className="space-y-2.5">
                <div className="flex items-center justify-between gap-2">
                  <h3 className="text-base font-semibold">
                    Servizi ({emergIvs.length + secTrips.length})
                  </h3>
                  <div className="flex gap-2">
                    <button
                      type="button"
                      onClick={onAddSecondaryTrip}
                      className="px-3 py-2 rounded-xl text-xs font-semibold border"
                      style={{ borderColor: 'var(--cv-border)' }}
                    >
                      + Secondario
                    </button>
                    <button
                      type="button"
                      onClick={onNewIntervention}
                      className="px-3.5 py-2 rounded-xl text-xs font-bold"
                      style={{
                        backgroundColor: 'var(--cv-selected)',
                        color: 'var(--cv-on-selected)',
                      }}
                    >
                      + 118
                    </button>
                  </div>
                </div>

                {emergIvs.map((iv, idx) => (
                  <InterventionSummaryCard
                    key={iv.id ?? idx}
                    intervention={iv}
                    onEdit={() => iv.id !== undefined && onEditIntervention(iv.id)}
                    onDelete={() => iv.id !== undefined && onDeleteIntervention(iv.id)}
                  />
                ))}

                {(hasSecondariStation(bundle) || secTrips.length > 0) && (
                  <div className="space-y-2 pt-1">
                    <p
                      className="text-xs font-semibold"
                      style={{ color: 'var(--cv-on-surface-variant)' }}
                    >
                      Trasporti secondari ({secTrips.length})
                    </p>
                    {secTrips.map((trip, idx) => (
                      <SecondaryTripCard
                        key={trip.id ?? idx}
                        index={idx + 1}
                        onDelete={() => trip.id !== undefined && onDeleteIntervention(trip.id)}
                      />
                    ))}
                  </div>
                )}
              </div>
            )}
            {isTppShift(bundle) && (() => {
              const evalData = sanitizeTppEvaluation(shift.tppEvaluation);
              const hasPhoto = Boolean(shift.tppSheetPhotoDataUrl);
              return (
                <section
                  className="rounded-2xl p-4 border space-y-3"
                  style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
                >
                  <div className="flex items-center justify-between gap-2">
                    <h3 className="text-sm font-bold">Valutazione TPP</h3>
                    <TppEvaluationSummaryChip evaluation={evalData} />
                  </div>

                  {evalData ? (
                    <TppEvaluationMatrixPreview
                      evaluation={evalData}
                      hasPhoto={hasPhoto}
                      onViewPhoto={() => setShowTppPhotoViewer(true)}
                    />
                  ) : (
                    <div className="space-y-2">
                      <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                        Nessuna valutazione inserita per questa guardia.
                      </p>
                      {hasPhoto && (
                        <button
                          type="button"
                          onClick={() => setShowTppPhotoViewer(true)}
                          className="px-3 py-1.5 rounded-lg border text-xs font-semibold"
                          style={{ borderColor: 'var(--cv-border)' }}
                        >
                          Vedi scheda
                        </button>
                      )}
                    </div>
                  )}

                  <div className="grid grid-cols-2 gap-2">
                    <button
                      type="button"
                      onClick={() => setShowTppScanner(true)}
                      className="px-3 py-2 rounded-xl border text-xs font-semibold"
                      style={{ borderColor: 'var(--cv-border)' }}
                    >
                      Scansiona
                    </button>
                    <button
                      type="button"
                      onClick={() => setShowTppEditor(true)}
                      className="px-3 py-2 rounded-xl text-xs font-bold"
                      style={{
                        backgroundColor: 'var(--cv-selected)',
                        color: 'var(--cv-on-selected)',
                      }}
                    >
                      {evalData ? 'Modifica' : 'Compila'}
                    </button>
                  </div>
                </section>
              );
            })()}
          </>
        )}
      </div>

      {showDeleteConfirm && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60"
          onClick={() => setShowDeleteConfirm(false)}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-label="Eliminare questa guardia?"
            className="w-full max-w-sm rounded-2xl p-4 border space-y-3"
            style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="text-base font-bold">Eliminare questa guardia?</h3>
            <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
              Verranno eliminati anche postazioni e interventi associati a questo turno.
            </p>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowDeleteConfirm(false)}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold border"
                style={{ borderColor: 'var(--cv-border)' }}
              >
                Annulla
              </button>
              <button
                type="button"
                onClick={() => {
                  setDeleting(true);
                  setShowDeleteConfirm(false);
                  setDeleteError(null);
                  if (shift.id !== undefined) {
                    void onDeleteShift(shift.id).catch((err) => {
                      setDeleting(false);
                      setDeleteError(
                        err instanceof Error ? err.message : 'Errore eliminazione guardia.'
                      );
                    });
                  } else {
                    setDeleting(false);
                  }
                }}
                className="px-3.5 py-2 rounded-xl text-xs font-bold"
                style={{ backgroundColor: 'var(--cv-error)', color: 'var(--cv-on-error)' }}
              >
                Elimina
              </button>
            </div>
          </div>
        </div>
      )}

      {showTppEditor && shift.id !== undefined && (
        <TppEvaluationEditorModal
          initialEvaluation={sanitizeTppEvaluation(shift.tppEvaluation)}
          shiftLabel={`${formatShortDayIt(shift.dateIso)} • ${SHIFT_KIND_LABELS[shiftKindFromCode(shift.kind)]}`}
          onDismiss={() => setShowTppEditor(false)}
          onSave={async (updated) => {
            if (shift.id !== undefined) {
              await onSaveTppEvaluation(shift.id, updated, undefined);
            }
            setShowTppEditor(false);
          }}
          onDelete={async () => {
            if (shift.id !== undefined) {
              await onSaveTppEvaluation(shift.id, null, undefined);
            }
            setShowTppEditor(false);
          }}
        />
      )}

      {showTppScanner && bundle && shift.id !== undefined && (
        <TppSheetScannerModal
          fixedShift={bundle}
          onDismiss={() => setShowTppScanner(false)}
          onConfirm={async (target, evaluation, photoDataUrl) => {
            if (target.shift.id !== undefined) {
              await onSaveTppEvaluation(target.shift.id, evaluation, photoDataUrl ?? undefined);
            }
            setShowTppScanner(false);
          }}
        />
      )}

      {showTppPhotoViewer && shift.tppSheetPhotoDataUrl && shift.id !== undefined && (
        <TppSheetPhotoViewerModal
          photoDataUrl={shift.tppSheetPhotoDataUrl}
          onDismiss={() => setShowTppPhotoViewer(false)}
          onDeletePhoto={async () => {
            if (shift.id !== undefined) {
              await onSaveTppEvaluation(
                shift.id,
                sanitizeTppEvaluation(shift.tppEvaluation),
                null
              );
            }
            setShowTppPhotoViewer(false);
          }}
        />
      )}

      {exportData && (
        <ExportReportDialog
          data={exportData}
          initialDarkTheme={isDarkTheme}
          onClose={() => setExportData(null)}
        />
      )}
    </div>
  );
}

function SecondaryTripCard({ index, onDelete }: { index: number; onDelete: () => void }) {
  return (
    <div
      className="rounded-xl p-3 border flex items-center gap-2.5"
      style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
    >
      <span
        className="px-2 py-1 rounded-md text-[11px] font-bold text-white shrink-0"
        style={{ backgroundColor: COLOR_SECONDARI_GREEN }}
      >
        Secondari
      </span>
      <div className="flex-1 min-w-0">
        <p className="text-sm font-semibold">Trasporto secondario #{index}</p>
        <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
          Trasporto interospedaliero (ospedale ↔ ospedale)
        </p>
      </div>
      <button
        type="button"
        onClick={onDelete}
        className="min-w-[40px] min-h-[40px] -m-1.5 flex items-center justify-center rounded-lg active:opacity-60"
        aria-label="Elimina uscita"
      >
        <Trash2 size={16} />
      </button>
    </div>
  );
}

function InterventionSummaryCard({
  intervention,
  onEdit,
  onDelete,
}: {
  intervention: InterventionEntity;
  onEdit: () => void;
  onDelete: () => void;
}) {
  const [expanded, setExpanded] = useState(false);

  const sev = severityFromCode(intervention.severity);
  const ret = returnOutcomeFromCode(intervention.returnOutcome);
  const loc = locationFromCode(intervention.locationCode);
  const cls = findClass(intervention.presumedClassCode);
  const found = findFoundPathology(intervention.foundPathologyCode);
  const classLabel = cls ? `${cls.code} ${cls.label}` : null;
  const foundLabel = found ? `${found.code} ${found.label}` : null;

  const dynLabels = intervention.dynamicsCsv
    .split(',')
    .map((c) => c.trim())
    .filter(Boolean)
    .map((code) => {
      const d = findDynamic(code);
      return d ? `${d.code} ${d.label}` : code;
    });

  const procLabels = intervention.proceduresCsv
    .split(',')
    .map((c) => c.trim())
    .filter(Boolean)
    .map((code) => {
      const p = findProcedure(code);
      return p ? `${p.code} ${p.label}` : code;
    });

  const eqLabels = intervention.equipmentCsv
    .split(',')
    .map((k) => k.trim())
    .filter(Boolean)
    .map((key) => equipmentNameForKey(key));

  const locLetter = loc?.code ?? '';
  const callBoxText =
    intervention.presumedClassCode && locLetter
      ? `${intervention.presumedClassCode}${locLetter}`
      : intervention.presumedClassCode
        ? intervention.presumedClassCode
        : locLetter
          ? `${sev.toUpperCase()} ${locLetter}`
          : sev.toUpperCase();

  const returnEffectiveCode = intervention.foundPathologyCode || intervention.presumedClassCode;
  const returnBoxText =
    returnEffectiveCode && locLetter
      ? `${returnEffectiveCode}${locLetter}`
      : returnEffectiveCode
        ? returnEffectiveCode
        : locLetter
          ? `${ret.toUpperCase()} ${locLetter}`
          : ret.toUpperCase();

  const callCol = severityColors(sev);
  const retCol = returnOutcomeColors(ret);

  return (
    <div
      className="rounded-xl p-3 border"
      style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
    >
      <button
        type="button"
        onClick={() => setExpanded((v) => !v)}
        className="w-full text-left flex items-center justify-between gap-2"
      >
        <div className="min-w-0 space-y-1">
          <div className="flex items-center gap-1.5 flex-wrap">
            <span
              className="px-2 py-0.5 rounded-md text-[11px] font-bold"
              style={{ backgroundColor: callCol.bg, color: callCol.fg }}
            >
              {callBoxText}
            </span>
            {ret !== '' && (
              <>
                <span className="text-xs">→</span>
                <span
                  className="px-2 py-0.5 rounded-md text-[11px] font-bold"
                  style={{ backgroundColor: retCol.bg, color: retCol.fg }}
                >
                  {returnBoxText}
                </span>
              </>
            )}
            {intervention.stationCode && (
              <span className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
                Post. {intervention.stationCode}
              </span>
            )}
          </div>
          <p className="text-sm font-semibold">
            {foundLabel ?? classLabel ?? 'Codice patologia non specificato'}
          </p>
          {foundLabel && classLabel && (
            <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
              Presunta: {classLabel}
            </p>
          )}
          <p className="text-[11px]" style={{ color: 'var(--cv-on-surface-variant)' }}>
            {procLabels.length} prestazioni • {eqLabels.length} presidi
          </p>
        </div>

        <ChevronDown
          size={18}
          className={`shrink-0 transition-transform duration-300 ${expanded ? 'rotate-180' : ''}`}
          style={{ color: 'var(--cv-on-surface-variant)' }}
        />
      </button>

      <CvCollapsible open={expanded}>
        <div
          className="mt-2.5 pt-2.5 border-t space-y-1.5 text-xs"
          style={{ borderColor: 'var(--cv-border)' }}
        >
          {loc && (
            <p>
              Luogo: {loc.code} ({loc.label})
            </p>
          )}
          {classLabel && <p>Classe presunta (Tab. A): {classLabel}</p>}
          {foundLabel && <p>Patologia riscontrata (Tab. B): {foundLabel}</p>}
          {dynLabels.length > 0 && <p>Dinamica (Tab. C): {dynLabels.join(', ')}</p>}
          <p>
            {procLabels.length > 0
              ? `Prestazioni: ${procLabels.join(' • ')}`
              : 'Prestazioni: nessuna'}
          </p>
          <p>{eqLabels.length > 0 ? `Presidi: ${eqLabels.join(', ')}` : 'Presidi: nessuno'}</p>
          {intervention.notes && (
            <p style={{ color: 'var(--cv-on-surface-variant)' }}>Note: {intervention.notes}</p>
          )}
          <div className="grid grid-cols-2 gap-2 pt-1.5">
            <button
              type="button"
              onClick={onEdit}
              className="py-2 rounded-xl border font-semibold flex items-center justify-center gap-1.5"
              style={{ borderColor: 'var(--cv-border)' }}
            >
              <Edit2 size={14} />
              Modifica
            </button>
            <button
              type="button"
              onClick={onDelete}
              className="py-2 rounded-xl border font-semibold flex items-center justify-center gap-1.5"
              style={{ borderColor: 'var(--cv-border)', color: 'var(--cv-error)' }}
            >
              <Trash2 size={14} />
              Elimina
            </button>
          </div>
        </div>
      </CvCollapsible>
    </div>
  );
}
