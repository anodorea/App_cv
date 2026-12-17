import { useEffect, useMemo, useState } from 'react';
import {
  DYNAMICS,
  findClass,
  findDynamic,
  findFoundPathology,
  findProcedure,
  LOCATION_CODES,
  locationFromCode,
  PATHOLOGY_CLASSES,
  proceduresFor,
  RETURN_OUTCOME_OPTIONS,
  returnOutcomeFromCode,
  SEVERITY_CODES,
  severityFromCode,
  type LocationCodeChar,
  type ReturnOutcomeCode,
  type SeverityCode,
} from '../../data/catalog/codici118Catalog.ts';
import {
  keywordsForClass,
  keywordsForDynamic,
  keywordsForProcedure,
} from '../../data/catalog/codiciSearchEngine.ts';
import {
  EQUIPMENT_CATALOG,
  EQUIPMENT_CATEGORY_LABELS,
  findStation,
  isAdvancedEquipmentKey,
  type EquipmentCategoryCode,
} from '../../data/catalog/cvTorinoCatalog.ts';
import {
  getOrderedStations,
  hasAdvancedVehicle,
  SECONDARY_TRIP_SEVERITY,
  type CustomEquipmentEntity,
  type InterventionEntity,
  type ShiftWithDetails,
} from '../../data/models.ts';
import {
  FoundPathologyPickerModal,
  MultiCodePickerModal,
  SingleCodePickerModal,
} from '../components/CodePickers.tsx';
import { CvCompactTopBar } from '../components/CvComponents.tsx';
import { returnOutcomeColors, severityColors } from '../themeColors.ts';

export function InterventionFormScreen({
  shiftId,
  existingIntervention,
  shiftBundle,
  customEquipment,
  onBack,
  onSave,
}: {
  shiftId: number;
  existingIntervention: InterventionEntity | null;
  shiftBundle: ShiftWithDetails | null;
  customEquipment: CustomEquipmentEntity[];
  onBack: () => void;
  onSave: (intervention: InterventionEntity) => Promise<void>;
}) {
  const isEditing = existingIntervention !== null;
  const orderedStations = useMemo(
    () => (shiftBundle ? getOrderedStations(shiftBundle) : []),
    [shiftBundle]
  );
  const default118Station = useMemo(
    () =>
      orderedStations.find((s) => s.vehicleType !== 'SECONDARI')?.stationCode ??
      orderedStations[0]?.stationCode ??
      '',
    [orderedStations]
  );

  const [severity, setSeverity] = useState<SeverityCode>(() =>
    existingIntervention ? severityFromCode(existingIntervention.severity) : 'Verde'
  );
  const [stationCode, setStationCode] = useState<string>(() =>
    existingIntervention?.stationCode ?? default118Station
  );
  const [presumedClassCode, setPresumedClassCode] = useState<string>(() =>
    existingIntervention ? existingIntervention.presumedClassCode : '19'
  );
  const [foundPathologyCode, setFoundPathologyCode] = useState<string>(
    () => existingIntervention?.foundPathologyCode ?? ''
  );
  const [selectedDynamics, setSelectedDynamics] = useState<string[]>(() =>
    existingIntervention
      ? existingIntervention.dynamicsCsv.split(',').map((s) => s.trim()).filter(Boolean)
      : ['16']
  );
  const [selectedProcedures, setSelectedProcedures] = useState<string[]>(() =>
    existingIntervention
      ? existingIntervention.proceduresCsv.split(',').map((s) => s.trim()).filter(Boolean)
      : ['66']
  );
  const [selectedEquipment, setSelectedEquipment] = useState<string[]>(() =>
    existingIntervention
      ? existingIntervention.equipmentCsv.split(',').map((s) => s.trim()).filter(Boolean)
      : []
  );
  const [returnOutcome, setReturnOutcome] = useState<ReturnOutcomeCode>(() =>
    existingIntervention ? returnOutcomeFromCode(existingIntervention.returnOutcome) : 'Verde'
  );
  const [returnColorCustomized, setReturnColorCustomized] = useState<boolean>(() =>
    existingIntervention !== null &&
    returnOutcomeFromCode(existingIntervention.returnOutcome) !==
      returnOutcomeFromCode(existingIntervention.severity)
  );
  const [selectedLocation, setSelectedLocation] = useState<LocationCodeChar | null>(() =>
    existingIntervention
      ? (locationFromCode(existingIntervention.locationCode)?.code ?? null)
      : 'K'
  );
  const [notes, setNotes] = useState<string>(() => existingIntervention?.notes ?? '');

  const [showClassDialog, setShowClassDialog] = useState(false);
  const [showFoundDialog, setShowFoundDialog] = useState(false);
  const [showDynamicsDialog, setShowDynamicsDialog] = useState(false);
  const [showProceduresDialog, setShowProceduresDialog] = useState(false);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);

  useEffect(() => {
    if (!existingIntervention && !stationCode && default118Station) {
      setStationCode(default118Station);
    }
  }, [existingIntervention, stationCode, default118Station]);

  const selectedStationType = useMemo(() => {
    const fromShift = orderedStations.find((s) => s.stationCode === stationCode)?.vehicleType;
    const fromCatalog = findStation(stationCode)?.vehicleType;
    return fromShift ?? fromCatalog ?? null;
  }, [stationCode, orderedStations]);

  const isSecondariSelected = selectedStationType === 'SECONDARI';
  const showAdvancedEquipment =
    selectedStationType === 'MSB'
      ? false
      : selectedStationType === 'MSA1' || selectedStationType === 'MSA2'
        ? true
        : shiftBundle
          ? hasAdvancedVehicle(shiftBundle)
          : false;

  const customAdvancedNames = useMemo(
    () => new Set(customEquipment.filter((e) => e.isAdvanced).map((e) => e.name)),
    [customEquipment]
  );

  const visibleSelectedProcedures = useMemo(
    () =>
      showAdvancedEquipment
        ? selectedProcedures
        : selectedProcedures.filter((c) => !findProcedure(c)?.isAdvanced),
    [showAdvancedEquipment, selectedProcedures]
  );

  const handleSaveAsync = async (payload: InterventionEntity) => {
    if (saving) return;
    setSaving(true);
    setSaveError(null);
    try {
      await onSave(payload);
    } catch (err) {
      setSaveError(
        err instanceof Error ? err.message : 'Errore nel salvataggio su archivio locale.'
      );
      setSaving(false);
    }
  };

  const visibleCustomEq = useMemo(
    () =>
      customEquipment
        .filter((eq) => showAdvancedEquipment || !eq.isAdvanced)
        .sort((a, b) => {
          const aSel = selectedEquipment.includes(a.name) ? 0 : 1;
          const bSel = selectedEquipment.includes(b.name) ? 0 : 1;
          return aSel - bSel;
        }),
    [customEquipment, showAdvancedEquipment, selectedEquipment]
  );

  const categoriesOrder: EquipmentCategoryCode[] = showAdvancedEquipment
    ? ['AVANZATA', 'BASE_VIE_AEREE', 'BASE_TRASPORTO']
    : ['BASE_VIE_AEREE', 'BASE_TRASPORTO'];

  const presumedObj = findClass(presumedClassCode);
  const foundObj = findFoundPathology(foundPathologyCode);
  const selectedLocObj = locationFromCode(selectedLocation);
  const primaryReturnCodes = RETURN_OUTCOME_OPTIONS.filter((o) => o.code !== '');

  return (
    <div className="min-h-dvh safe-bottom-pad max-w-lg mx-auto">
      <CvCompactTopBar
        backLabel="Annulla"
        title={isEditing ? 'Modifica Intervento' : 'Nuovo Intervento'}
        onBack={onBack}
      />

      <div className="px-4 pt-3 space-y-4">
        <section className="space-y-1.5">
          {orderedStations.length > 0 && (
            <p className="text-xs font-semibold">Postazione</p>
          )}
          <div className="flex flex-wrap gap-1.5">
            {orderedStations.length > 0 ? (
              <>
                {orderedStations.map((st) => {
                  const active = stationCode === st.stationCode;
                  return (
                    <button
                      key={st.id ?? st.stationCode}
                      type="button"
                      onClick={() => setStationCode(st.stationCode)}
                      className="px-3 py-1.5 rounded-xl text-xs font-semibold border"
                      style={{
                        backgroundColor: active ? 'var(--cv-selected)' : 'var(--cv-surface)',
                        color: active ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                        borderColor: active ? 'var(--cv-selected)' : 'var(--cv-border)',
                      }}
                    >
                      {st.stationCode} ({st.vehicleType})
                    </button>
                  );
                })}
                {orderedStations.every((s) => s.vehicleType !== 'SECONDARI') && (
                  <button
                    type="button"
                    onClick={() => setStationCode('Secondari')}
                    className="px-3 py-1.5 rounded-xl text-xs font-semibold border"
                    style={{
                      backgroundColor: isSecondariSelected
                        ? 'var(--cv-selected)'
                        : 'var(--cv-surface)',
                      color: isSecondariSelected
                        ? 'var(--cv-on-selected)'
                        : 'var(--cv-on-surface)',
                      borderColor: isSecondariSelected
                        ? 'var(--cv-selected)'
                        : 'var(--cv-border)',
                    }}
                  >
                    Trasporto Secondario
                  </button>
                )}
              </>
            ) : (
              <>
                <button
                  type="button"
                  onClick={() => {
                    if (isSecondariSelected) setStationCode('');
                  }}
                  className="px-3 py-1.5 rounded-xl text-xs font-semibold border"
                  style={{
                    backgroundColor: !isSecondariSelected
                      ? 'var(--cv-selected)'
                      : 'var(--cv-surface)',
                    color: !isSecondariSelected
                      ? 'var(--cv-on-selected)'
                      : 'var(--cv-on-surface)',
                    borderColor: !isSecondariSelected
                      ? 'var(--cv-selected)'
                      : 'var(--cv-border)',
                  }}
                >
                  Intervento 118
                </button>
                <button
                  type="button"
                  onClick={() => setStationCode('Secondari')}
                  className="px-3 py-1.5 rounded-xl text-xs font-semibold border"
                  style={{
                    backgroundColor: isSecondariSelected
                      ? 'var(--cv-selected)'
                      : 'var(--cv-surface)',
                    color: isSecondariSelected
                      ? 'var(--cv-on-selected)'
                      : 'var(--cv-on-surface)',
                    borderColor: isSecondariSelected
                      ? 'var(--cv-selected)'
                      : 'var(--cv-border)',
                  }}
                >
                  Trasporto Secondario
                </button>
              </>
            )}
          </div>
        </section>

        {isSecondariSelected ? (
          <>
            <section
              className="rounded-2xl p-4 border space-y-1.5"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <h2 className="text-base font-bold">Trasporto Secondario</h2>
              <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                Trasporto interospedaliero (ospedale ↔ ospedale): non richiede codice gravità,
                patologia, località o presidi.
              </p>
            </section>
            {saveError && (
              <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
                {saveError}
              </p>
            )}
            <button
              type="button"
              disabled={saving}
              onClick={() =>
                void handleSaveAsync({
                  id: existingIntervention?.id,
                  shiftId,
                  stationCode: stationCode || 'Secondari',
                  severity: SECONDARY_TRIP_SEVERITY,
                  presumedClassCode: '',
                  foundPathologyCode: '',
                  dynamicsCsv: '',
                  proceduresCsv: '',
                  equipmentCsv: '',
                  returnOutcome: '',
                  locationCode: '',
                  notes: '',
                })
              }
              className="w-full py-3.5 rounded-xl text-sm font-bold disabled:opacity-50"
              style={{ backgroundColor: 'var(--cv-primary)', color: 'var(--cv-on-primary)' }}
            >
              Salva trasporto secondario
            </button>
          </>
        ) : (
          <>
            {/* Chiamata */}
            <section
              className="rounded-2xl p-3.5 border space-y-2.5"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <p className="text-sm font-semibold">Chiamata (invio 118)</p>
              <div className="flex items-center gap-1.5">
                {SEVERITY_CODES.map((sev) => {
                  const active = severity === sev;
                  const col = severityColors(sev);
                  return (
                    <button
                      key={sev}
                      type="button"
                      onClick={() => {
                        setSeverity(sev);
                        if (!returnColorCustomized) {
                          setReturnOutcome(returnOutcomeFromCode(sev));
                        }
                      }}
                      className="flex-1 py-2.5 rounded-xl text-sm font-bold transition-all"
                      style={{
                        backgroundColor: active
                          ? col.bg
                          : `color-mix(in srgb, ${col.bg} 28%, transparent)`,
                        color: active ? col.fg : 'var(--cv-on-surface)',
                        border: active
                          ? '2.5px solid var(--cv-on-surface)'
                          : '1px solid var(--cv-border)',
                      }}
                    >
                      {sev[0]}
                    </button>
                  );
                })}
                <button
                  type="button"
                  onClick={() => setShowClassDialog(true)}
                  className="w-[86px] py-2.5 px-2 rounded-xl border text-xs font-bold truncate shrink-0"
                  style={{ borderColor: 'var(--cv-border)' }}
                >
                  {presumedClassCode ? `Cod. ${presumedClassCode}` : 'Cod. --'}
                </button>
              </div>
              {presumedObj && (
                <p className="text-xs font-medium" style={{ color: 'var(--cv-primary)' }}>
                  Classe presunta: {presumedObj.code} — {presumedObj.label}
                </p>
              )}
            </section>

            {/* Rientro */}
            <section
              className="rounded-2xl p-3.5 border space-y-2.5"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <div className="flex items-center justify-between">
                <p className="text-sm font-semibold">Rientro / Esito</p>
                {returnOutcome !== '' && (
                  <button
                    type="button"
                    onClick={() => {
                      setReturnOutcome('');
                      setReturnColorCustomized(true);
                    }}
                    className="px-2.5 py-1 rounded-lg border text-xs font-medium"
                    style={{ borderColor: 'var(--cv-border)' }}
                  >
                    Azzera
                  </button>
                )}
              </div>
              <div className="flex items-center gap-1.5">
                {primaryReturnCodes.map((opt) => {
                  const active = returnOutcome === opt.code;
                  const col = returnOutcomeColors(opt.code);
                  return (
                    <button
                      key={opt.code}
                      type="button"
                      onClick={() => {
                        setReturnOutcome(active ? '' : opt.code);
                        setReturnColorCustomized(true);
                      }}
                      className="flex-1 py-2.5 rounded-xl text-sm font-bold transition-all"
                      style={{
                        backgroundColor: active
                          ? col.bg
                          : `color-mix(in srgb, ${col.bg} 28%, transparent)`,
                        color: active ? col.fg : 'var(--cv-on-surface)',
                        border: active
                          ? '2.5px solid var(--cv-on-surface)'
                          : '1px solid var(--cv-border)',
                      }}
                    >
                      {opt.label[0]}
                    </button>
                  );
                })}
                <button
                  type="button"
                  onClick={() => setShowFoundDialog(true)}
                  className="w-[86px] py-2.5 px-2 rounded-xl border text-xs font-bold truncate shrink-0"
                  style={{ borderColor: 'var(--cv-border)' }}
                >
                  {foundPathologyCode
                    ? `Cod. ${foundPathologyCode}`
                    : presumedClassCode
                      ? `Cod. ${presumedClassCode}`
                      : 'Cod. --'}
                </button>
              </div>
              {foundObj ? (
                <p className="text-xs font-medium" style={{ color: 'var(--cv-primary)' }}>
                  Patologia riscontrata: {foundObj.code} — {foundObj.label}
                </p>
              ) : (
                presumedClassCode && (
                  <p className="text-xs" style={{ color: 'var(--cv-on-surface-variant)' }}>
                    Rientro uguale a chiamata ({presumedClassCode}) — tocca Cod. se cambia
                  </p>
                )
              )}
            </section>

            {/* Località */}
            <section
              className="rounded-2xl p-3.5 border space-y-2"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <p className="text-sm font-semibold">Località (luogo intervento)</p>
              <div className="grid grid-cols-7 gap-1.5">
                {LOCATION_CODES.map((loc) => {
                  const active = selectedLocation === loc.code;
                  return (
                    <button
                      key={loc.code}
                      type="button"
                      onClick={() => setSelectedLocation(active ? null : loc.code)}
                      className="py-2 rounded-xl border text-sm font-bold"
                      style={{
                        backgroundColor: active ? 'var(--cv-primary)' : 'transparent',
                        color: active ? 'var(--cv-on-primary)' : 'var(--cv-on-surface)',
                        borderColor: active ? 'var(--cv-primary)' : 'var(--cv-border)',
                      }}
                    >
                      {loc.code}
                    </button>
                  );
                })}
              </div>
              <p
                className="text-xs"
                style={{
                  color: selectedLocObj ? 'var(--cv-primary)' : 'var(--cv-on-surface-variant)',
                }}
              >
                {selectedLocObj
                  ? `${selectedLocObj.code} — ${selectedLocObj.label}`
                  : 'S strada • P pubbl. • Y sport • K casa • L lavoro • Q scuola • Z altro'}
              </p>
            </section>

            {/* Dinamica & Prestazioni */}
            <section
              className="rounded-2xl p-3.5 border space-y-2"
              style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
            >
              <p className="text-sm font-semibold">Dinamica e Prestazioni 118</p>
              <button
                type="button"
                onClick={() => setShowDynamicsDialog(true)}
                className="w-full py-2.5 px-3 rounded-xl border text-xs font-semibold text-left"
                style={{ borderColor: 'var(--cv-border)' }}
              >
                {selectedDynamics.length === 0
                  ? 'Dinamica riscontrata (Tab. C, max 2)'
                  : selectedDynamics
                      .map((c) => {
                        const d = findDynamic(c);
                        return d ? `${d.code} ${d.label}` : c;
                      })
                      .join(', ')}
              </button>

              <button
                type="button"
                onClick={() => setShowProceduresDialog(true)}
                className="w-full py-2.5 px-3 rounded-xl border text-xs font-semibold text-left"
                style={{ borderColor: 'var(--cv-border)' }}
              >
                {visibleSelectedProcedures.length === 0
                  ? showAdvancedEquipment
                    ? 'Prestazioni erogate 118 (Base + Avanzata)'
                    : 'Prestazioni erogate 118 (solo Base)'
                  : visibleSelectedProcedures
                      .map((c) => {
                        const p = findProcedure(c);
                        return p ? `${p.code} ${p.label}` : c;
                      })
                      .join(', ')}
              </button>
            </section>

            {/* Presidi */}
            <section className="space-y-2.5">
              <p className="text-sm font-semibold">
                {showAdvancedEquipment
                  ? 'Presidi utilizzati (Base + Avanzata)'
                  : 'Presidi utilizzati (solo Base)'}
              </p>

              {categoriesOrder.map((cat) => {
                const items = EQUIPMENT_CATALOG.filter((e) => e.category === cat).sort((a, b) => {
                  const aSel =
                    selectedEquipment.includes(a.id) || selectedEquipment.includes(a.name) ? 0 : 1;
                  const bSel =
                    selectedEquipment.includes(b.id) || selectedEquipment.includes(b.name) ? 0 : 1;
                  return aSel - bSel;
                });

                return (
                  <div key={cat} className="space-y-1.5">
                    <p className="text-xs font-medium" style={{ color: 'var(--cv-on-surface-variant)' }}>
                      {EQUIPMENT_CATEGORY_LABELS[cat]}
                    </p>
                    <div className="flex flex-wrap gap-1.5">
                      {items.map((eq) => {
                        const active =
                          selectedEquipment.includes(eq.id) ||
                          selectedEquipment.includes(eq.name);
                        return (
                          <button
                            key={eq.id}
                            type="button"
                            onClick={() =>
                              setSelectedEquipment((prev) =>
                                active
                                  ? prev.filter((x) => x !== eq.id && x !== eq.name)
                                  : [...prev, eq.id]
                              )
                            }
                            className="px-3 py-1.5 rounded-xl border text-xs font-medium"
                            style={{
                              backgroundColor: active ? 'var(--cv-selected)' : 'var(--cv-surface)',
                              color: active ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                              borderColor: active ? 'var(--cv-selected)' : 'var(--cv-border)',
                            }}
                          >
                            {eq.name}
                          </button>
                        );
                      })}
                    </div>
                  </div>
                );
              })}

              {visibleCustomEq.length > 0 && (
                <div className="space-y-1.5">
                  <p className="text-xs font-medium" style={{ color: 'var(--cv-on-surface-variant)' }}>
                    Presidi personalizzati
                  </p>
                  <div className="flex flex-wrap gap-1.5">
                    {visibleCustomEq.map((eq) => {
                      const active = selectedEquipment.includes(eq.name);
                      return (
                        <button
                          key={eq.id ?? eq.name}
                          type="button"
                          onClick={() =>
                            setSelectedEquipment((prev) =>
                              active ? prev.filter((x) => x !== eq.name) : [...prev, eq.name]
                            )
                          }
                          className="px-3 py-1.5 rounded-xl border text-xs font-medium"
                          style={{
                            backgroundColor: active ? 'var(--cv-selected)' : 'var(--cv-surface)',
                            color: active ? 'var(--cv-on-selected)' : 'var(--cv-on-surface)',
                            borderColor: active ? 'var(--cv-selected)' : 'var(--cv-border)',
                          }}
                        >
                          {eq.name}
                        </button>
                      );
                    })}
                  </div>
                </div>
              )}
            </section>

            {/* Note */}
            <section className="space-y-1">
              <label className="text-xs font-medium block" style={{ color: 'var(--cv-on-surface-variant)' }}>
                Note personali anonime (NON inserire nomi o dati paziente)
              </label>
              <textarea
                rows={2}
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
                className="w-full px-3.5 py-2.5 rounded-xl border text-[16px]"
                style={{ backgroundColor: 'var(--cv-surface)', borderColor: 'var(--cv-border)' }}
              />
            </section>

            {saveError && (
              <p className="text-xs font-medium" style={{ color: 'var(--cv-error)' }}>
                {saveError}
              </p>
            )}

            <button
              type="button"
              disabled={saving}
              onClick={() => {
                const cleanProcedures = showAdvancedEquipment
                  ? selectedProcedures
                  : selectedProcedures.filter((c) => !findProcedure(c)?.isAdvanced);
                const cleanEquipment = showAdvancedEquipment
                  ? selectedEquipment
                  : selectedEquipment.filter((k) => !isAdvancedEquipmentKey(k, customAdvancedNames));
                void handleSaveAsync({
                  id: existingIntervention?.id,
                  shiftId,
                  stationCode,
                  severity,
                  presumedClassCode,
                  foundPathologyCode,
                  dynamicsCsv: selectedDynamics.join(','),
                  proceduresCsv: cleanProcedures.join(','),
                  equipmentCsv: cleanEquipment.join(','),
                  returnOutcome,
                  locationCode: selectedLocation ?? '',
                  notes: notes.trim(),
                });
              }}
              className="w-full py-3.5 rounded-xl text-sm font-bold disabled:opacity-50"
              style={{ backgroundColor: 'var(--cv-primary)', color: 'var(--cv-on-primary)' }}
            >
              {isEditing ? 'Aggiorna intervento' : 'Salva intervento'}
            </button>
          </>
        )}
      </div>

      {showClassDialog && (
        <SingleCodePickerModal
          title="Classe patologia presunta (Tab. A)"
          items={PATHOLOGY_CLASSES}
          selectedCode={presumedClassCode}
          extraKeywordsProvider={keywordsForClass}
          onSelect={(c) => setPresumedClassCode(c)}
          onClose={() => setShowClassDialog(false)}
        />
      )}

      {showFoundDialog && (
        <FoundPathologyPickerModal
          presumedClassCode={presumedClassCode}
          selectedCode={foundPathologyCode}
          onSelect={(code) => {
            setFoundPathologyCode(code);
            if (!presumedClassCode && code) {
              const fp = findFoundPathology(code);
              if (fp) setPresumedClassCode(fp.classCode);
            }
          }}
          onClose={() => setShowFoundDialog(false)}
        />
      )}

      {showDynamicsDialog && (
        <MultiCodePickerModal
          title="Dinamica riscontrata (Tab. C)"
          items={DYNAMICS}
          selectedCodes={selectedDynamics}
          maxSelections={2}
          extraKeywordsProvider={keywordsForDynamic}
          onConfirm={(next) => setSelectedDynamics(next)}
          onClose={() => setShowDynamicsDialog(false)}
        />
      )}

      {showProceduresDialog && (
        <MultiCodePickerModal
          title={
            showAdvancedEquipment
              ? 'Prestazioni 118 (Base + Avanzata)'
              : 'Prestazioni 118 (solo Base)'
          }
          items={proceduresFor(showAdvancedEquipment)}
          selectedCodes={visibleSelectedProcedures}
          maxSelections={null}
          extraKeywordsProvider={keywordsForProcedure}
          onConfirm={(next) => {
            if (showAdvancedEquipment) {
              setSelectedProcedures(next);
            } else {
              // Preserve hidden advanced selections until save in case user toggles back to MSA
              setSelectedProcedures((prev) => {
                const hiddenAdv = prev.filter((c) => findProcedure(c)?.isAdvanced);
                return [...new Set([...next, ...hiddenAdv])];
              });
            }
          }}
          onClose={() => setShowProceduresDialog(false)}
        />
      )}
    </div>
  );
}
