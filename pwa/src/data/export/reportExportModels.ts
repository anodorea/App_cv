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
  volontarioRoleFromCode,
  type VolontarioRoleInfo,
} from '../catalog/cvTorinoCatalog.ts';
import {
  getEmergencyInterventions,
  getOrderedStations,
  getSecondaryTrips,
  isAssistenzaShift,
  isSecondaryTrip,
  type AppSettings,
  type CustomEquipmentEntity,
  type DetailedStatsUi,
  type ShiftWithDetails,
  type TppProgressUi,
} from '../models.ts';
import {
  formatDateIt,
  formatMonthYearIt,
  formatShortDayIt,
  parseIsoDate,
  todayIsoDate,
  type IsoDate,
} from '../schedule/dateUtils.ts';
import {
  computeShiftDurationMinutes,
  formatDurationMinutes,
} from '../schedule/nextShiftResolver.ts';
import { SHIFT_KIND_LABELS, shiftKindFromCode } from '../schedule/shiftScheduleEngine.ts';
import { computeStatsForPeriod } from '../stats/statsEngine.ts';

export type ReportScope =
  | { type: 'total' }
  | { type: 'year'; year: number }
  | { type: 'month'; year: number; month: number }
  | { type: 'singleShift'; shift: ShiftWithDetails }
  | { type: 'training'; year: number };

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
  allShifts: ShiftWithDetails[]
): ShiftWithDetails[] {
  if (scope.type === 'total') return allShifts;
  if (scope.type === 'year' || scope.type === 'training') {
    return allShifts.filter((b) => parseIsoDate(b.shift.dateIso)?.year === scope.year);
  }
  if (scope.type === 'month') {
    return allShifts.filter((b) => {
      const dp = parseIsoDate(b.shift.dateIso);
      return dp !== null && dp.year === scope.year && dp.month === scope.month;
    });
  }
  return [scope.shift];
}

function buildTitles(
  scope: ReportScope,
  singleShift: SingleShiftReportDetails | null,
  todayIso: IsoDate
): [string, string, string, string] {
  if (scope.type === 'total') {
    return [
      'WRAPPED 118',
      'Il tuo percorso 118',
      'Riepilogo Totale',
      `Diario118_Riepilogo_Totale_${todayIso}`,
    ];
  }
  if (scope.type === 'year') {
    return [
      'WRAPPED 118',
      `Il tuo ${scope.year}`,
      `Anno ${scope.year}`,
      `Diario118_Wrapped_${scope.year}`,
    ];
  }
  if (scope.type === 'month') {
    const formatted = formatMonthYearIt(scope.year, scope.month);
    const mm = scope.month < 10 ? `0${scope.month}` : `${scope.month}`;
    return [
      'WRAPPED 118',
      formatted,
      formatted,
      `Diario118_Riepilogo_${scope.year}_${mm}`,
    ];
  }
  if (scope.type === 'training') {
    return [
      'FORMAZIONE 118',
      `Formazione ${scope.year}`,
      `Stato Formazione • Anno ${scope.year}`,
      `Diario118_Formazione_${scope.year}`,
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
    `Diario118_Guardia_${dateIso}`,
  ];
}

function buildShiftRows(shifts: ShiftWithDetails[]): ShiftReportRow[] {
  return [...shifts]
    .sort((a, b) => {
      const dc = a.shift.dateIso.localeCompare(b.shift.dateIso);
      if (dc !== 0) return dc;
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
}): ReportExportData {
  const todayIso = params.todayIso ?? todayIsoDate();
  const nowFallback = new Date();
  const todayParts = parseIsoDate(todayIso) ?? {
    year: nowFallback.getFullYear(),
    month: nowFallback.getMonth() + 1,
    day: nowFallback.getDate(),
  };
  const role = volontarioRoleFromCode(params.settings.defaultRole);
  const scopedShifts = filterShiftsForScope(params.scope, params.allShifts);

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
      : params.scope.type === 'year' || params.scope.type === 'training'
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

  const shiftRows = buildShiftRows(scopedShifts);
  const singleShift =
    params.scope.type === 'singleShift' ? buildSingleShiftDetails(params.scope.shift) : null;
  const [headerTitle, heroTitle, periodLabel, fileSlug] = buildTitles(
    params.scope,
    singleShift,
    todayIso
  );

  return {
    scope: params.scope,
    headerTitle,
    heroTitle,
    periodLabel,
    fileSlug,
    volunteerName: params.settings.userName.trim(),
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
    tppProgress: params.tppProgress,
    shiftRows,
    singleShift,
  };
}
