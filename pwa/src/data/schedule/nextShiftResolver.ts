import {
  addDays,
  compareHmTimes,
  parseHmTime,
  parseIsoDate,
  toLocalEpochMs,
  type HmTime,
  type IsoDate,
} from './dateUtils.ts';
import {
  scheduledShiftForDate,
  shiftKindFromCode,
} from './shiftScheduleEngine.ts';
import {
  isAssistenzaShift,
  type NextShiftUi,
  type ShiftEntity,
  type ShiftWithDetails,
} from '../models.ts';

export const DEFAULT_PRE_SHIFT_MINUTES = 60;

export function shiftEndDateIso(dateIso: IsoDate, startTime: HmTime, endTime: HmTime): IsoDate {
  return compareHmTimes(endTime, startTime) > 0 ? dateIso : addDays(dateIso, 1);
}

export function shiftStartEpochMs(dateIso: IsoDate, startTime: HmTime): number {
  return toLocalEpochMs(dateIso, startTime);
}

export function shiftEndEpochMs(dateIso: IsoDate, startTime: HmTime, endTime: HmTime): number {
  const endDate = shiftEndDateIso(dateIso, startTime, endTime);
  return toLocalEpochMs(endDate, endTime);
}

export function isShiftActiveAt(
  dateIso: IsoDate,
  startTime: HmTime,
  endTime: HmTime,
  nowMs: number
): boolean {
  const startMs = shiftStartEpochMs(dateIso, startTime);
  const endMs = shiftEndEpochMs(dateIso, startTime, endTime);
  return nowMs >= startMs && nowMs < endMs;
}

export function computeShiftDurationMinutes(shift: Pick<ShiftEntity, 'dateIso' | 'startTime' | 'endTime'>): number {
  const sp = parseHmTime(shift.startTime);
  const ep = parseHmTime(shift.endTime);
  if (!parseIsoDate(shift.dateIso) || !sp || !ep) {
    return 0;
  }
  const startMin = sp.hours * 60 + sp.minutes;
  const endMin = ep.hours * 60 + ep.minutes;
  return endMin > startMin ? endMin - startMin : 1440 - startMin + endMin;
}

function candidatesForDate(
  dateIso: IsoDate,
  nowMs: number,
  squadNumber: number,
  byDate: Map<IsoDate, ShiftWithDetails[]>
): NextShiftUi[] {
  const savedForDay = byDate.get(dateIso) ?? [];
  const candidates: NextShiftUi[] = [];

  for (const saved of savedForDay) {
    if (saved.shift.status === 'SALTATA' || isAssistenzaShift(saved)) continue;
    const start: HmTime = parseHmTime(saved.shift.startTime) ? saved.shift.startTime : '20:00';
    const end: HmTime = parseHmTime(saved.shift.endTime) ? saved.shift.endTime : '06:00';
    const active = isShiftActiveAt(dateIso, start, end, nowMs);
    const endMs = shiftEndEpochMs(dateIso, start, end);
    const remaining = active ? Math.max(0, Math.floor((endMs - nowMs) / 60_000)) : 0;
    candidates.push({
      dateIso,
      kind: shiftKindFromCode(saved.shift.kind),
      startTime: start,
      endTime: end,
      savedShift: saved,
      isInProgress: active,
      remainingMinutes: remaining,
    });
  }

  const autoShift = scheduledShiftForDate(dateIso, squadNumber);
  if (autoShift) {
    const alreadyHandled = savedForDay.some(
      (s) => shiftKindFromCode(s.shift.kind) === autoShift.kind
    );
    if (!alreadyHandled) {
      const active = isShiftActiveAt(dateIso, autoShift.startTime, autoShift.endTime, nowMs);
      const endMs = shiftEndEpochMs(dateIso, autoShift.startTime, autoShift.endTime);
      const remaining = active ? Math.max(0, Math.floor((endMs - nowMs) / 60_000)) : 0;
      candidates.push({
        dateIso,
        kind: autoShift.kind,
        startTime: autoShift.startTime,
        endTime: autoShift.endTime,
        savedShift: null,
        isInProgress: active,
        remainingMinutes: remaining,
      });
    }
  }

  return candidates;
}

export function resolveCurrentOrNextShift(
  nowMs: number,
  todayIso: IsoDate,
  squadNumber: number,
  byDate: Map<IsoDate, ShiftWithDetails[]>
): NextShiftUi | null {
  for (let offset = -1; offset <= 45; offset++) {
    const dateIso = addDays(todayIso, offset);
    const valid = candidatesForDate(dateIso, nowMs, squadNumber, byDate)
      .filter((c) => shiftEndEpochMs(c.dateIso, c.startTime, c.endTime) > nowMs)
      .sort(
        (a, b) =>
          shiftStartEpochMs(a.dateIso, a.startTime) - shiftStartEpochMs(b.dateIso, b.startTime)
      );
    if (valid.length > 0) return valid[0];
  }
  return null;
}

export function formatRemainingMinutes(remainingMinutes: number): string {
  const clamped = Math.max(0, Math.floor(remainingMinutes));
  const remH = Math.floor(clamped / 60);
  const remM = clamped % 60;
  if (remH > 0 && remM > 0) return `Mancano ${remH}h ${remM}m`;
  if (remH > 0) return `Mancano ${remH}h`;
  return `Mancano ${remM}m`;
}

export function formatLeadMinutes(minutes: number): string {
  if (minutes === 30) return '30 min';
  if (minutes === 60) return '1 ora';
  if (minutes === 120) return '2 ore';
  if (minutes === 180) return '3 ore';
  return `${minutes} min`;
}

export function formatDurationMinutes(minutes: number): string {
  const safe = Math.max(0, Math.round(minutes));
  const h = Math.floor(safe / 60);
  const m = safe % 60;
  return m > 0 ? `${h}h ${m}m` : `${h}h`;
}
