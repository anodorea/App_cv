import {
  findClass,
  findDynamic,
  findFoundPathology,
  findProcedure,
  locationFromCode,
  returnOutcomeFromCode,
  severityFromCode,
  type ReturnOutcomeCode,
  type SeverityCode,
} from '../catalog/codici118Catalog.ts';
import {
  equipmentNameForKey,
  findStation,
  volontarioRoleFromCode,
  type VolontarioRoleInfo,
} from '../catalog/cvTorinoCatalog.ts';
import {
  getEmergencyInterventions,
  getOrderedInterventions,
  getOrderedStations,
  getSecondaryTrips,
  isAssistenzaShift,
  isSecondaryTrip,
  type AppSettings,
  type CustomEquipmentEntity,
  type DetailedStatsUi,
  type InterventionEntity,
  type ShiftWithDetails,
  type TppProgressUi,
} from '../models.ts';
import {
  formatDateIt,
  formatMonthYearIt,
  formatShortDayIt,
  isValidIsoDate,
  parseIsoDate,
  todayIsoDate,
  type IsoDate,
} from '../schedule/dateUtils.ts';
import {
  computeShiftDurationMinutes,
  formatDurationMinutes,
  shiftStartEpochMs,
} from '../schedule/nextShiftResolver.ts';
import { SHIFT_KIND_LABELS, shiftKindFromCode } from '../schedule/shiftScheduleEngine.ts';
import {
  computeStatsForPeriod,
  computeStatsFromFilteredShifts,
  filterTppCountedShifts,
} from '../stats/statsEngine.ts';
import {
  computeTppEvaluationOverview,
  formatScoreIt,
  sanitizeTppEvaluation,
  tppEvaluationStats,
  type TppEvaluation,
  type TppEvaluationOverview,
} from '../tpp/tppEvaluation.ts';

export type ReportScope =
  | { type: 'total' }
  | { type: 'year'; year: number }
  | { type: 'month'; year: number; month: number }
  | { type: 'singleShift'; shift: ShiftWithDetails }
  | { type: 'training' };

export interface ShiftServiceReportRow {
  index: number;
  stationLabel: string;
  isSecondaryTrip: boolean;
  callCode: string;
  callBgColor: string;
  callTextColor: string;
  callNeedsBorder: boolean;
  returnCode: string;
  returnBgColor: string;
  returnTextColor: string;
  returnNeedsBorder: boolean;
  hasReturn: boolean;
}

export interface ShiftReportRow {
  dateIso: string;
  dateFormatted: string;
  kindLabel: string;
  startTime: string;
  endTime: string;
  durationMinutes: number;
  durationFormatted: string;
  stationsLabel: string;
  statusLabel: string;
  summaryLabel: string;
  isAssistenza: boolean;
  isSkipped: boolean;
  services: ShiftServiceReportRow[];
  tppEvaluationSummary: string;
  tppEvaluation: TppEvaluation | null;
}

export interface SingleShiftInterventionRow {
  index: number;
  callCode: string;
  callBgColor: string;
  callTextColor: string;
  returnCode: string;
  returnBgColor: string;
  returnTextColor: string;
  hasReturn: boolean;
  presumedClass: string;
  foundPathology: string;
  dynamics: string;
  procedures: string;
  equipment: string;
  notes: string;
}

export interface SingleShiftReportDetails {
  dateFormatted: string;
  kindLabel: string;
  startTime: string;
  endTime: string;
  durationMinutes: number;
  durationFormatted: string;
  statusLabel: string;
  notes: string;
  isAssistenza: boolean;
  eventName: string;
  stations: string[];
  checklistSummary: string;
  interventions: SingleShiftInterventionRow[];
  secondaryTripsCount: number;
}

export interface ReportExportData {
  scope: ReportScope;
  headerTitle: string;
  heroTitle: string;
  periodLabel: string;
  fileSlug: string;
  volunteerName: string;
  organizationName: string;
  squadNumber: number;
  role: VolontarioRoleInfo;
  generatedDateIso: IsoDate;
  stats: DetailedStatsUi;
  totalShiftMinutes: number;
  totalShiftHoursFormatted: string;
  assistenzaCount: number;
  assistenzaMinutes: number;
  totalAssistenzaHoursFormatted: string;
  secondaryTripsCount: number;
  tppProgress: TppProgressUi;
  tppStartDateIso: string;
  tppEvaluationOverview: TppEvaluationOverview | null;
  shiftRows: ShiftReportRow[];
  singleShift: SingleShiftReportDetails | null;
}

function severityColorHex(sev: SeverityCode): string {
  if (sev === 'Bianco') return '#F5F5F5';
  if (sev === 'Verde') return '#2E7D32';
  if (sev === 'Giallo') return '#F9A825';
  return '#C62828';
}

function severityTextColorHex(sev: SeverityCode): string {
  if (sev === 'Bianco') return '#263238';
  if (sev === 'Giallo') return '#1A1400';
  return '#FFFFFF';
}

function returnColorHex(ret: ReturnOutcomeCode): string {
  if (ret === 'Bianco') return '#F5F5F5';
  if (ret === 'Verde') return '#2E7D32';
  if (ret === 'Giallo') return '#F9A825';
  if (ret === 'Rosso') return '#C62828';
  if (ret === 'Nero') return '#1C1C1C';
  return '#CFD8DC';
}

function returnTextColorHex(ret: ReturnOutcomeCode): string {
  if (ret === 'Bianco' || ret === '') return '#263238';
  if (ret === 'Giallo') return '#1A1400';
  return '#FFFFFF';
}

function filterShiftsForScope(
  scope: ReportScope,
  allShifts: ShiftWithDetails[],
  tppStartDateIso: string,
  nowMs: number,
  todayIso: IsoDate
): ShiftWithDetails[] {
  if (scope.type === 'total') return allShifts;
  if (scope.type === 'year') {
    return allShifts.filter((b) => parseIsoDate(b.shift.dateIso)?.year === scope.year);
  }
  if (scope.type === 'month') {
    return allShifts.filter((b) => {
      const dp = parseIsoDate(b.shift.dateIso);
      return dp !== null && dp.year === scope.year && dp.month === scope.month;
    });
  }
  if (scope.type === 'training') {
    return filterTppCountedShifts(allShifts, tppStartDateIso, nowMs, todayIso);
  }
  return [scope.shift];
}

function buildTitles(
  scope: ReportScope,
  singleShift: SingleShiftReportDetails | null,
  todayIso: IsoDate,
  tppStartDateIso: string
): [string, string, string, string] {
  if (scope.type === 'total') {
    return [
      'WRAPPED 118',
      'Il tuo percorso 118',
      'Riepilogo Totale',
      `InGuardia_Riepilogo_Totale_${todayIso}`,
    ];
  }
  if (scope.type === 'year') {
    return [
      'WRAPPED 118',
      `Il tuo ${scope.year}`,
      `Anno ${scope.year}`,
      `InGuardia_Wrapped_${scope.year}`,
    ];
  }
  if (scope.type === 'month') {
    const formatted = formatMonthYearIt(scope.year, scope.month);
    const mm = scope.month < 10 ? `0${scope.month}` : `${scope.month}`;
    return [
      'WRAPPED 118',
      formatted,
      formatted,
      `InGuardia_Riepilogo_${scope.year}_${mm}`,
    ];
  }
  if (scope.type === 'training') {
    const periodLabel = tppStartDateIso
      ? `Registro Tirocinio TPP • dal ${formatDateIt(tppStartDateIso)}`
      : 'Registro Tirocinio TPP (100h)';
    return [
      'TIROCINIO TPP 118',
      'Tirocinio TPP (100h)',
      periodLabel,
      `InGuardia_Tirocinio_TPP_${todayIso}`,
    ];
  }
  const dateIso = scope.shift.shift.dateIso;
  const fullDate = singleShift?.dateFormatted ?? dateIso;
  const kindLabel =
    singleShift?.kindLabel ?? SHIFT_KIND_LABELS[shiftKindFromCode(scope.shift.shift.kind)];
  return [
    'SCHEDA GUARDIA 118',
    `Guardia ${formatDateIt(dateIso)}`,
    `${fullDate} • ${kindLabel}`,
    `InGuardia_Guardia_${dateIso}`,
  ];
}

function formatStationWithVehicle(stationCode: string, vehicleType?: string): string {
  const code = stationCode.trim();
  const vehicle = (vehicleType ?? '').trim();
  if (!code) return vehicle || '—';
  if (!vehicle || code.toLowerCase() === vehicle.toLowerCase()) return code;
  return `${code} (${vehicle})`;
}

function resolveServiceStationLabel(
  bundle: ShiftWithDetails,
  iv: InterventionEntity
): string {
  const raw = iv.stationCode.trim();
  const ordered = getOrderedStations(bundle);
  if (raw) {
    const fromShift = ordered.find(
      (s) => s.stationCode.trim().toLowerCase() === raw.toLowerCase()
    )?.vehicleType;
    const vehicle = fromShift ?? findStation(raw)?.vehicleType;
    return formatStationWithVehicle(raw, vehicle ? String(vehicle) : undefined);
  }
  if (isSecondaryTrip(iv)) return 'Secondari';
  const fallback = ordered.find((s) => s.vehicleType !== 'SECONDARI') ?? ordered[0];
  return fallback
    ? formatStationWithVehicle(fallback.stationCode, String(fallback.vehicleType))
    : '—';
}

function buildShiftServiceRows(bundle: ShiftWithDetails): ShiftServiceReportRow[] {
  return getOrderedInterventions(bundle).map((iv, idx) => {
    const stationLabel = resolveServiceStationLabel(bundle, iv);
    if (isSecondaryTrip(iv)) {
      return {
        index: idx + 1,
        stationLabel,
        isSecondaryTrip: true,
        callCode: 'Secondario',
        callBgColor: '#52A869',
        callTextColor: '#FFFFFF',
        callNeedsBorder: false,
        returnCode: '',
        returnBgColor: '#CFD8DC',
        returnTextColor: '#263238',
        returnNeedsBorder: false,
        hasReturn: false,
      };
    }

    const sev = severityFromCode(iv.severity);
    const sevInitial = sev.charAt(0).toUpperCase();
    const ret = returnOutcomeFromCode(iv.returnOutcome);
    const retInitial = ret ? ret.charAt(0).toUpperCase() : '';
    const locLetter = locationFromCode(iv.locationCode)?.code ?? '';

    const callCode =
      iv.presumedClassCode && locLetter
        ? `${sevInitial} ${iv.presumedClassCode}${locLetter}`
        : iv.presumedClassCode
          ? `${sevInitial} ${iv.presumedClassCode}`
          : locLetter
            ? `${sevInitial} ${locLetter}`
            : sev;

    const retEffective = iv.foundPathologyCode || iv.presumedClassCode;
    const returnCode =
      ret === ''
        ? ''
        : retEffective && locLetter
          ? `${retInitial} ${retEffective}${locLetter}`
          : retEffective
            ? `${retInitial} ${retEffective}`
            : locLetter
              ? `${retInitial} ${locLetter}`
              : ret;

    return {
      index: idx + 1,
      stationLabel,
      isSecondaryTrip: false,
      callCode,
      callBgColor: severityColorHex(sev),
      callTextColor: severityTextColorHex(sev),
      callNeedsBorder: sev === 'Bianco',
      returnCode,
      returnBgColor: returnColorHex(ret),
      returnTextColor: returnTextColorHex(ret),
      returnNeedsBorder: ret === 'Bianco',
      hasReturn: ret !== '',
    };
  });
}

function buildShiftRows(shifts: ShiftWithDetails[]): ShiftReportRow[] {
  return [...shifts]
    .sort((a, b) => {
      const dc = a.shift.dateIso.localeCompare(b.shift.dateIso);
      if (dc !== 0) return dc;
      const tc = a.shift.startTime.localeCompare(b.shift.startTime);
      if (tc !== 0) return tc;
      return (a.shift.id ?? 0) - (b.shift.id ?? 0);
    })
    .map((bundle) => {
      const shift = bundle.shift;
      const isSkipped = shift.status === 'SALTATA';
      const durationMin = isSkipped ? 0 : computeShiftDurationMinutes(shift);
      const durationFmt = isSkipped ? '—' : formatDurationMinutes(durationMin);

      const kindBase = SHIFT_KIND_LABELS[shiftKindFromCode(shift.kind)];
      const kindLabel =
        isAssistenzaShift(bundle) && shift.supportSquad.trim()
          ? `Assistenza (${shift.supportSquad.trim()})`
          : shift.supportSquad.trim()
            ? `${kindBase} (${shift.supportSquad.trim()})`
            : kindBase;

      const stationsLabel =
        getOrderedStations(bundle)
          .map((st) =>
            st.stationCode.toLowerCase() === String(st.vehicleType).toLowerCase()
              ? st.stationCode
              : `${st.stationCode} ${st.vehicleType}`.trim()
          )
          .join(' / ') || '—';

      const statusLabel =
        shift.status === 'COMPLETATA'
          ? 'Presente'
          : shift.status === 'SALTATA'
            ? 'Assente'
            : 'Programmata';

      const emergCount = bundle.interventions.filter((i) => !isSecondaryTrip(i)).length;
      const secCount = bundle.interventions.filter(isSecondaryTrip).length;
      const summaryLabel = isSkipped
        ? 'Assente'
        : isAssistenzaShift(bundle)
          ? 'Evento'
          : emergCount > 0 && secCount > 0
            ? `${emergCount} int. + ${secCount} sec.`
            : emergCount > 0
              ? emergCount === 1
                ? '1 intervento'
                : `${emergCount} interventi`
              : secCount > 0
                ? secCount === 1
                  ? '1 secondario'
                  : `${secCount} secondari`
                : '0 servizi';

      const evalData = sanitizeTppEvaluation(shift.tppEvaluation);
      const evalStats = tppEvaluationStats(evalData);
      const tppEvaluationSummary =
        evalData && evalStats.filledCount > 0
          ? evalStats.averageScore !== null && evalStats.summaryGrade !== null
            ? `${evalStats.summaryGrade} (${formatScoreIt(evalStats.averageScore)})`
            : `${evalStats.filledCount}/16`
          : '';

      return {
        dateIso: shift.dateIso,
        dateFormatted: formatShortDayIt(shift.dateIso),
        kindLabel,
        startTime: shift.startTime,
        endTime: shift.endTime,
        durationMinutes: durationMin,
        durationFormatted: durationFmt,
        stationsLabel,
        statusLabel,
        summaryLabel,
        isAssistenza: isAssistenzaShift(bundle),
        isSkipped,
        services: buildShiftServiceRows(bundle),
        tppEvaluationSummary,
        tppEvaluation: evalData,
      };
    });
}

function buildSingleShiftDetails(bundle: ShiftWithDetails): SingleShiftReportDetails {
  const shift = bundle.shift;
  const dateFormatted = formatDateIt(shift.dateIso);
  const isSkipped = shift.status === 'SALTATA';
  const durationMin = isSkipped ? 0 : computeShiftDurationMinutes(shift);
  const statusLabel =
    shift.status === 'COMPLETATA'
      ? 'Presente'
      : shift.status === 'SALTATA'
        ? 'Assente'
        : 'Programmata';

  const kindBase = SHIFT_KIND_LABELS[shiftKindFromCode(shift.kind)];
  const kindLabel =
    !isAssistenzaShift(bundle) && shift.supportSquad.trim()
      ? `${kindBase} — ${shift.supportSquad.trim()}`
      : kindBase;

  const orderedStations = getOrderedStations(bundle);
  const stationsList = orderedStations.map((st) => {
    const check = st.checklistDone ? ' ✓' : '';
    return st.location.trim()
      ? `${st.stationCode} (${st.vehicleType}) — ${st.location}${check}`
      : `${st.stationCode} (${st.vehicleType})${check}`;
  });

  const totalSt = orderedStations.length;
  const doneSt = orderedStations.filter((s) => s.checklistDone).length;
  const checklistSummary =
    totalSt === 0
      ? 'Nessuna postazione'
      : isAssistenzaShift(bundle)
        ? 'Postazione evento'
        : doneSt === totalSt
          ? `Checklist ${doneSt}/${totalSt} ✓`
          : `Checklist ${doneSt}/${totalSt}`;

  const ivRows: SingleShiftInterventionRow[] = getEmergencyInterventions(bundle).map((iv, idx) => {
    const sev = severityFromCode(iv.severity);
    const ret = returnOutcomeFromCode(iv.returnOutcome);
    const loc = locationFromCode(iv.locationCode);
    const locLetter = loc?.code ?? '';

    const callCode =
      iv.presumedClassCode && locLetter
        ? `${iv.presumedClassCode}${locLetter}`
        : iv.presumedClassCode
          ? iv.presumedClassCode
          : locLetter
            ? `${sev.toUpperCase()} ${locLetter}`
            : sev.toUpperCase();

    const retEffective = iv.foundPathologyCode || iv.presumedClassCode;
    const returnCode =
      retEffective && locLetter
        ? `${retEffective}${locLetter}`
        : retEffective
          ? retEffective
          : locLetter
            ? `${ret.toUpperCase()} ${locLetter}`
            : ret.toUpperCase();

    const cls = findClass(iv.presumedClassCode);
    const presumedClass = cls ? `${cls.code} ${cls.label}` : iv.presumedClassCode;
    const fp = findFoundPathology(iv.foundPathologyCode);
    const foundPathology = fp ? `${fp.code} ${fp.label}` : iv.foundPathologyCode;

    const dynamics = iv.dynamicsCsv
      .split(',')
      .map((c) => c.trim())
      .filter(Boolean)
      .map((c) => {
        const d = findDynamic(c);
        return d ? `${d.code} ${d.label}` : c;
      })
      .join(', ');

    const procedures = iv.proceduresCsv
      .split(',')
      .map((c) => c.trim())
      .filter(Boolean)
      .map((c) => {
        const p = findProcedure(c);
        return p ? `${p.code} ${p.label}` : c;
      })
      .join(', ');

    const equipment = iv.equipmentCsv
      .split(',')
      .map((k) => k.trim())
      .filter(Boolean)
      .map((k) => equipmentNameForKey(k))
      .join(', ');

    return {
      index: idx + 1,
      callCode,
      callBgColor: severityColorHex(sev),
      callTextColor: severityTextColorHex(sev),
      returnCode,
      returnBgColor: returnColorHex(ret),
      returnTextColor: returnTextColorHex(ret),
      hasReturn: ret !== '',
      presumedClass,
      foundPathology,
      dynamics,
      procedures,
      equipment,
      notes: iv.notes.trim(),
    };
  });

  return {
    dateFormatted,
    kindLabel,
    startTime: shift.startTime,
    endTime: shift.endTime,
    durationMinutes: durationMin,
    durationFormatted: formatDurationMinutes(durationMin),
    statusLabel,
    notes: shift.notes.trim(),
    isAssistenza: isAssistenzaShift(bundle),
    eventName: shift.supportSquad.trim(),
    stations: stationsList,
    checklistSummary,
    interventions: ivRows,
    secondaryTripsCount: getSecondaryTrips(bundle).length,
  };
}

export function buildReportExportData(params: {
  scope: ReportScope;
  allShifts: ShiftWithDetails[];
  customEquipment: CustomEquipmentEntity[];
  settings: AppSettings;
  tppProgress: TppProgressUi;
  todayIso?: IsoDate;
  nowMs?: number;
}): ReportExportData {
  const realTodayIso = todayIsoDate();
  const todayIso = params.todayIso ?? realTodayIso;
  const effectiveNowMs =
    params.nowMs !== undefined
      ? params.nowMs
      : todayIso !== realTodayIso
        ? shiftStartEpochMs(todayIso, '23:59')
        : Date.now();
  const nowFallback = new Date();
  const todayParts = parseIsoDate(todayIso) ?? {
    year: nowFallback.getFullYear(),
    month: nowFallback.getMonth() + 1,
    day: nowFallback.getDate(),
  };
  const validTppStartDateIso = isValidIsoDate(params.settings.tppStartDateIso.trim())
    ? params.settings.tppStartDateIso.trim()
    : '';
  const role = volontarioRoleFromCode(params.settings.defaultRole);
  const scopedShifts = filterShiftsForScope(
    params.scope,
    params.allShifts,
    validTppStartDateIso,
    effectiveNowMs,
    todayIso
  );

  const stats =
    params.scope.type === 'total'
      ? computeStatsForPeriod(
          params.allShifts,
          params.customEquipment,
          'TOTAL',
          todayParts.year,
          todayParts.month,
          todayIso
        )
      : params.scope.type === 'year'
        ? computeStatsForPeriod(
            params.allShifts,
            params.customEquipment,
            'YEAR',
            params.scope.year,
            todayParts.month,
            todayIso
          )
        : params.scope.type === 'month'
          ? computeStatsForPeriod(
              params.allShifts,
              params.customEquipment,
              'MONTH',
              params.scope.year,
              params.scope.month,
              todayIso
            )
          : params.scope.type === 'training'
            ? computeStatsFromFilteredShifts(
                scopedShifts,
                params.allShifts,
                params.customEquipment,
                todayIso
              )
            : computeStatsForPeriod(
                [params.scope.shift],
                params.customEquipment,
                'TOTAL',
                todayParts.year,
                todayParts.month,
                todayIso
              );

  const activeNonAssistenza = scopedShifts.filter(
    (s) => !isAssistenzaShift(s) && s.shift.status !== 'SALTATA'
  );
  const activeAssistenza = scopedShifts.filter(
    (s) => isAssistenzaShift(s) && s.shift.status !== 'SALTATA'
  );

  const totalShiftMinutes = activeNonAssistenza.reduce(
    (sum, s) => sum + computeShiftDurationMinutes(s.shift),
    0
  );
  const assistenzaMinutes = activeAssistenza.reduce(
    (sum, s) => sum + computeShiftDurationMinutes(s.shift),
    0
  );
  const secondaryTripsCount = activeNonAssistenza.reduce(
    (sum, b) => sum + b.interventions.filter(isSecondaryTrip).length,
    0
  );

  const safeExtraHours =
    typeof params.settings.tppExtraHours === 'number' && Number.isFinite(params.settings.tppExtraHours)
      ? Math.min(200, Math.max(0, Math.trunc(params.settings.tppExtraHours)))
      : 0;
  const effectiveTppProgress: TppProgressUi =
    params.scope.type === 'training'
      ? {
          completedMinutesFromShifts: totalShiftMinutes,
          countedShifts: activeNonAssistenza.length,
          extraHours: safeExtraHours,
          targetHours: 100,
        }
      : params.tppProgress;

  const shiftRows = buildShiftRows(scopedShifts);
  const rawOverview =
    params.scope.type === 'training' ? computeTppEvaluationOverview(scopedShifts) : null;
  const tppEvaluationOverview =
    rawOverview && rawOverview.evaluatedShifts > 0 ? rawOverview : null;
  const singleShift =
    params.scope.type === 'singleShift' ? buildSingleShiftDetails(params.scope.shift) : null;
  const [headerTitle, heroTitle, periodLabel, fileSlug] = buildTitles(
    params.scope,
    singleShift,
    todayIso,
    validTppStartDateIso
  );

  return {
    scope: params.scope,
    headerTitle,
    heroTitle,
    periodLabel,
    fileSlug,
    volunteerName: params.settings.userName.trim(),
    organizationName: params.settings.organizationName,
    squadNumber: params.settings.squadNumber,
    role,
    generatedDateIso: todayIso,
    stats,
    totalShiftMinutes,
    totalShiftHoursFormatted: formatDurationMinutes(totalShiftMinutes),
    assistenzaCount: activeAssistenza.length,
    assistenzaMinutes,
    totalAssistenzaHoursFormatted: formatDurationMinutes(assistenzaMinutes),
    secondaryTripsCount,
    tppProgress: effectiveTppProgress,
    tppStartDateIso: validTppStartDateIso,
    tppEvaluationOverview,
    shiftRows,
    singleShift,
  };
}
