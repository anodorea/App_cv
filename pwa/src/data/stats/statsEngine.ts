import { findClass, findProcedure, returnOutcomeFromCode, severityFromCode } from '../catalog/codici118Catalog.ts';
import {
  equipmentNameForKey,
  isAdvancedEquipmentKey,
  volontarioRoleFromCode,
} from '../catalog/cvTorinoCatalog.ts';
import {
  getEmergencyInterventions,
  getEventLocation,
  getEventName,
  getGridCategory,
  getOrderedStations,
  getPrimaryStatBucket,
  getServiceBuckets,
  homeSummaryStartDate,
  isAssistenzaShift,
  isSecondaryTrip,
  type CustomEquipmentEntity,
  type DetailedStatsUi,
  type HomeSummaryPeriod,
  type NextAssistenzaUi,
  type ServiceBucket,
  type ShiftInterventionsBar,
  type ShiftWithDetails,
  type StatsPeriod,
  type TppProgressUi,
  type UsageStatItem,
} from '../models.ts';
import { isValidIsoDate, parseHmTime, parseIsoDate, todayIsoDate, type IsoDate } from '../schedule/dateUtils.ts';
import {
  computeShiftDurationMinutes,
  isShiftActiveAt,
  shiftEndEpochMs,
  shiftStartEpochMs,
} from '../schedule/nextShiftResolver.ts';

export function filterTppShiftsForList(
  shifts: ShiftWithDetails[],
  startDateIso: string
): ShiftWithDetails[] {
  const startFilter =
    startDateIso.trim() && isValidIsoDate(startDateIso.trim()) ? startDateIso.trim() : null;

  return shifts
    .filter((bundle) => {
      if (isAssistenzaShift(bundle)) return false;
      if (volontarioRoleFromCode(bundle.shift.role).code !== 'TPP') return false;
      const d = bundle.shift.dateIso;
      if (!isValidIsoDate(d)) return false;
      if (startFilter && d < startFilter) return false;
      return true;
    })
    .sort((a, b) => {
      const dc = b.shift.dateIso.localeCompare(a.shift.dateIso);
      if (dc !== 0) return dc;
      const tc = b.shift.startTime.localeCompare(a.shift.startTime);
      if (tc !== 0) return tc;
      return (b.shift.id ?? 0) - (a.shift.id ?? 0);
    });
}

export function filterTppCountedShifts(
  shifts: ShiftWithDetails[],
  startDateIso: string,
  nowMs: number = Date.now(),
  todayIso: IsoDate = todayIsoDate(new Date(nowMs))
): ShiftWithDetails[] {
  const startFilter = startDateIso.trim() && isValidIsoDate(startDateIso.trim())
    ? startDateIso.trim()
    : null;

  return shifts.filter((bundle) => {
    if (isAssistenzaShift(bundle) || bundle.shift.status === 'SALTATA') return false;
    if (volontarioRoleFromCode(bundle.shift.role).code !== 'TPP') return false;
    const d = bundle.shift.dateIso;
    if (!isValidIsoDate(d)) return false;
    if (d > todayIso) return false;
    if (startFilter && d < startFilter) return false;
    if (!parseHmTime(bundle.shift.startTime) || !parseHmTime(bundle.shift.endTime)) return false;

    const endMs = shiftEndEpochMs(d, bundle.shift.startTime, bundle.shift.endTime);
    return !(endMs > nowMs && bundle.shift.status !== 'COMPLETATA');
  });
}

export function computeTppProgress(
  shifts: ShiftWithDetails[],
  extraHours: number,
  startDateIso: string,
  nowMs: number = Date.now(),
  todayIso: IsoDate = todayIsoDate(new Date(nowMs))
): TppProgressUi {
  const countedShifts = filterTppCountedShifts(shifts, startDateIso, nowMs, todayIso);
  let totalShiftMinutes = 0;
  for (const bundle of countedShifts) {
    totalShiftMinutes += computeShiftDurationMinutes(bundle.shift);
  }

  const safeExtraHours =
    typeof extraHours === 'number' && Number.isFinite(extraHours)
      ? Math.min(200, Math.max(0, Math.trunc(extraHours)))
      : 0;

  return {
    completedMinutesFromShifts: totalShiftMinutes,
    countedShifts: countedShifts.length,
    extraHours: safeExtraHours,
    targetHours: 100,
  };
}

export function tppTotalMinutes(tpp: TppProgressUi): number {
  return Math.max(0, tpp.completedMinutesFromShifts + tpp.extraHours * 60);
}

export function tppFormattedTotal(tpp: TppProgressUi): string {
  const mins = tppTotalMinutes(tpp);
  const h = Math.floor(mins / 60);
  const m = mins % 60;
  return m > 0 ? `${h}h ${m}m` : `${h}h`;
}

export function tppProgressFraction(tpp: TppProgressUi): number {
  const targetMins = tpp.targetHours * 60;
  if (targetMins <= 0) return 0;
  return Math.min(1, Math.max(0, tppTotalMinutes(tpp) / targetMins));
}

export function tppRemainingMinutes(tpp: TppProgressUi): number {
  return Math.max(0, tpp.targetHours * 60 - tppTotalMinutes(tpp));
}

export function tppOverTargetMinutes(tpp: TppProgressUi): number {
  return Math.max(0, tppTotalMinutes(tpp) - tpp.targetHours * 60);
}

export function computeNextAssistenza(
  nowMs: number,
  shifts: ShiftWithDetails[]
): NextAssistenzaUi | null {
  let best: NextAssistenzaUi | null = null;
  let bestStartMs: number | null = null;

  for (const bundle of shifts) {
    if (!isAssistenzaShift(bundle) || bundle.shift.status === 'SALTATA') continue;
    const d = bundle.shift.dateIso;
    if (!isValidIsoDate(d)) continue;
    const start = parseHmTime(bundle.shift.startTime) ? bundle.shift.startTime : '08:00';
    const end = parseHmTime(bundle.shift.endTime) ? bundle.shift.endTime : '18:00';
    const startMs = shiftStartEpochMs(d, start);
    const endMs = shiftEndEpochMs(d, start, end);
    if (endMs <= nowMs) continue;

    if (bestStartMs === null || startMs < bestStartMs) {
      const active = isShiftActiveAt(d, start, end, nowMs);
      const remaining = active ? Math.max(0, Math.floor((endMs - nowMs) / 60_000)) : 0;
      bestStartMs = startMs;
      best = {
        shiftId: bundle.shift.id ?? 0,
        dateIso: d,
        startTime: start,
        endTime: end,
        eventName: getEventName(bundle).trim() || 'Assistenza sanitaria',
        location: getEventLocation(bundle),
        stationCode: getOrderedStations(bundle)[0]?.stationCode ?? '',
        isInProgress: active,
        remainingMinutes: remaining,
      };
    }
  }

  return best;
}

export function computeStatsForHomePeriod(
  shifts: ShiftWithDetails[],
  customEquipment: CustomEquipmentEntity[],
  period: HomeSummaryPeriod,
  todayIso: IsoDate = todayIsoDate()
): DetailedStatsUi {
  const startDate = homeSummaryStartDate(period, todayIso);
  const periodShifts =
    startDate === null
      ? shifts
      : shifts.filter((b) => {
          const d = b.shift.dateIso;
          return isValidIsoDate(d) && d >= startDate && d <= todayIso;
        });

  return computeStatsFromFilteredShifts(periodShifts, shifts, customEquipment, todayIso);
}

export function computeStatsForPeriod(
  shifts: ShiftWithDetails[],
  customEquipment: CustomEquipmentEntity[],
  period: StatsPeriod,
  year: number,
  month: number,
  todayIso: IsoDate = todayIsoDate()
): DetailedStatsUi {
  const periodShifts = shifts.filter((b) => {
    const dp = parseIsoDate(b.shift.dateIso);
    if (!dp) return false;
    if (period === 'TOTAL') return true;
    if (period === 'YEAR') return dp.year === year;
    return dp.year === year && dp.month === month;
  });

  return computeStatsFromFilteredShifts(periodShifts, shifts, customEquipment, todayIso);
}

export function computeStatsFromFilteredShifts(
  periodShifts: ShiftWithDetails[],
  allShifts: ShiftWithDetails[],
  customEquipment: CustomEquipmentEntity[],
  todayIso: IsoDate = todayIsoDate()
): DetailedStatsUi {
  const currentYear = parseIsoDate(todayIso)?.year ?? new Date().getFullYear();

  const guardiePeriod = periodShifts.filter((b) => !isAssistenzaShift(b));
  const activeShifts = guardiePeriod.filter((b) => b.shift.status !== 'SALTATA');
  const yearShifts = allShifts.filter((b) => {
    if (b.shift.status === 'SALTATA' || isAssistenzaShift(b)) return false;
    const dp = parseIsoDate(b.shift.dateIso);
    return dp !== null && dp.year === currentYear && b.shift.dateIso <= todayIso;
  }).length;

  let baseCount = 0;
  let avanzataCount = 0;
  let secondariCount = 0;
  for (const s of activeShifts) {
    const primary = getPrimaryStatBucket(s);
    if (primary === 'BASE') baseCount++;
    else if (primary === 'AVANZATA') avanzataCount++;
    else if (primary === 'SECONDARI') secondariCount++;
  }

  const unassignedOrAbsentCount = guardiePeriod.filter(
    (s) => getGridCategory(s) === 'GRAY_UNASSIGNED_OR_ABSENT'
  ).length;

  const allInterventions = activeShifts.flatMap((s) =>
    s.interventions.filter((iv) => !isSecondaryTrip(iv))
  );

  const customAdvNames = new Set(
    customEquipment.filter((e) => e.isAdvanced).map((e) => e.name)
  );

  const baseEquipmentCounts = new Map<string, number>();
  const advEquipmentCounts = new Map<string, number>();
  const procedureCounts = new Map<string, number>();
  const classCounts = new Map<string, number>();

  let callRosso = 0;
  let callGiallo = 0;
  let callVerde = 0;
  let callBianco = 0;
  let returnNero = 0;
  let returnRosso = 0;
  let returnGiallo = 0;
  let returnVerde = 0;
  let returnBianco = 0;

  for (const iv of allInterventions) {
    const sev = severityFromCode(iv.severity);
    if (sev === 'Rosso') callRosso++;
    else if (sev === 'Giallo') callGiallo++;
    else if (sev === 'Verde') callVerde++;
    else if (sev === 'Bianco') callBianco++;

    const ret = returnOutcomeFromCode(iv.returnOutcome);
    if (ret === 'Nero') returnNero++;
    else if (ret === 'Rosso') returnRosso++;
    else if (ret === 'Giallo') returnGiallo++;
    else if (ret === 'Verde') returnVerde++;
    else if (ret === 'Bianco') returnBianco++;

    for (const rawKey of iv.equipmentCsv.split(',')) {
      const key = rawKey.trim();
      if (!key) continue;
      const name = equipmentNameForKey(key);
      if (isAdvancedEquipmentKey(key, customAdvNames)) {
        advEquipmentCounts.set(name, (advEquipmentCounts.get(name) ?? 0) + 1);
      } else {
        baseEquipmentCounts.set(name, (baseEquipmentCounts.get(name) ?? 0) + 1);
      }
    }

    for (const rawCode of iv.proceduresCsv.split(',')) {
      const code = rawCode.trim();
      if (!code) continue;
      const proc = findProcedure(code);
      const label = proc ? `${proc.code} — ${proc.label}` : code;
      procedureCounts.set(label, (procedureCounts.get(label) ?? 0) + 1);
    }

    if (iv.presumedClassCode.trim()) {
      const cls = findClass(iv.presumedClassCode);
      const label = cls ? `${cls.code} — ${cls.label}` : iv.presumedClassCode;
      classCounts.set(label, (classCounts.get(label) ?? 0) + 1);
    }
  }

  const emergencyShifts = activeShifts.filter((s) => {
    const p = getPrimaryStatBucket(s);
    return p === 'BASE' || p === 'AVANZATA';
  });
  const baseShifts = activeShifts.filter((s) => getPrimaryStatBucket(s) === 'BASE');
  const avanzataShifts = activeShifts.filter((s) => getPrimaryStatBucket(s) === 'AVANZATA');

  const avgInterventionsPerShift =
    emergencyShifts.length > 0 ? allInterventions.length / emergencyShifts.length : 0;
  const avgBaseInterventions =
    baseShifts.length > 0
      ? baseShifts.reduce((sum, s) => sum + getEmergencyInterventions(s).length, 0) /
        baseShifts.length
      : 0;
  const avgAvanzataInterventions =
    avanzataShifts.length > 0
      ? avanzataShifts.reduce((sum, s) => sum + getEmergencyInterventions(s).length, 0) /
        avanzataShifts.length
      : 0;

  const shiftBars: ShiftInterventionsBar[] = [...emergencyShifts]
    .sort((a, b) => {
      const cmp = a.shift.dateIso.localeCompare(b.shift.dateIso);
      if (cmp !== 0) return cmp;
      return (a.shift.id ?? 0) - (b.shift.id ?? 0);
    })
    .map((bundle) => {
      const buckets: ServiceBucket[] = getServiceBuckets(bundle).filter(
        (b) => b === 'BASE' || b === 'AVANZATA'
      );
      const stLabel =
        getOrderedStations(bundle)
          .filter((s) => s.vehicleType !== 'SECONDARI')
          .map((s) => s.stationCode.trim() || String(s.vehicleType))
          .join('/') || '—';
      return {
        dateIso: bundle.shift.dateIso,
        stationLabel: stLabel,
        interventionCount: getEmergencyInterventions(bundle).length,
        primaryBucket: buckets[0] ?? null,
        secondaryBucket: buckets[1] ?? null,
      };
    });

  const sortUsage = (map: Map<string, number>): UsageStatItem[] =>
    Array.from(map.entries())
      .sort((a, b) => {
        if (b[1] !== a[1]) return b[1] - a[1];
        return a[0].localeCompare(b[0], 'it');
      })
      .map(([label, count]) => ({ label, count }));

  return {
    totalActiveShifts: activeShifts.length,
    yearShifts,
    baseCount,
    avanzataCount,
    secondariCount,
    unassignedOrAbsentCount,
    totalInterventions: allInterventions.length,
    avgInterventionsPerShift,
    avgBaseInterventions,
    avgAvanzataInterventions,
    shiftBars,
    callRosso,
    callGiallo,
    callVerde,
    callBianco,
    returnNero,
    returnRosso,
    returnGiallo,
    returnVerde,
    returnBianco,
    baseEquipmentUsage: sortUsage(baseEquipmentCounts),
    advancedEquipmentUsage: sortUsage(advEquipmentCounts),
    procedureUsage: sortUsage(procedureCounts),
    pathologyClassUsage: sortUsage(classCounts),
  };
}
