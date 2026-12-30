import {
  addDays,
  dayOfWeek,
  daysInMonth,
  diffDays,
  formatIsoDate,
  parseIsoDate,
  type HmTime,
  type IsoDate,
} from './dateUtils.ts';
import type { ShiftKindCode } from '../models.ts';

export const SHIFT_KIND_LABELS: Record<ShiftKindCode, string> = {
  NOTTURNA: 'Guardia notturna',
  FESTIVA_DIURNA: 'Guardia festiva diurna',
  DIURNA_SABATO: 'Guardia diurna (Sabato)',
  SUPPORTO: 'Supporto altra squadra',
  ASSISTENZA: 'Assistenza sanitaria',
};

export function shiftKindFromCode(code: string | null | undefined): ShiftKindCode {
  if (code === 'NOTTURNA' || code === 'NOTTURNA_G1' || code === 'NOTTURNA_G2') {
    return 'NOTTURNA';
  }
  if (code === 'EXTRA' || code === 'SUPPORTO') {
    return 'SUPPORTO';
  }
  if (code === 'FESTIVA_DIURNA') return 'FESTIVA_DIURNA';
  if (code === 'DIURNA_SABATO') return 'DIURNA_SABATO';
  if (code === 'ASSISTENZA') return 'ASSISTENZA';
  return 'NOTTURNA';
}

export interface ScheduledShiftCandidate {
  dateIso: IsoDate;
  kind: ShiftKindCode;
  startTime: HmTime;
  endTime: HmTime;
}

export const DEFAULT_SQUAD_NUMBER = 9;
export const SATURDAY_SQUAD_NUMBER = 10;
export const ALL_SQUADS: readonly number[] = [1, 2, 3, 4, 5, 6, 7, 8, 9, SATURDAY_SQUAD_NUMBER];
export const DEFAULT_ANCHOR_DATE: IsoDate = '2026-12-06';

export const FESTIVO_DIURNO_START: HmTime = '08:00';
export const FESTIVO_DIURNO_END: HmTime = '19:00';

export const FESTIVE_DAY_SQUAD_BY_DATE: Readonly<Record<IsoDate, number>> = {
  // 2027 - Gennaio
  '2027-01-01': 4,
  '2027-01-03': 6,
  '2027-01-06': 9,
  '2027-01-10': 3,
  '2027-01-17': 2,
  '2027-01-24': 8,
  '2027-01-31': 5,
  // 2027 - Febbraio
  '2027-02-07': 4,
  '2027-02-14': 1,
  '2027-02-21': 7,
  '2027-02-28': 6,
  // 2027 - Marzo
  '2027-03-07': 3,
  '2027-03-14': 1,
  '2027-03-21': 2,
  '2027-03-28': 8,
  '2027-03-29': 9,
  // 2027 - Aprile
  '2027-04-04': 4,
  '2027-04-11': 5,
  '2027-04-18': 1,
  '2027-04-25': 7,
  // 2027 - Maggio
  '2027-05-01': SATURDAY_SQUAD_NUMBER,
  '2027-05-02': 6,
  '2027-05-09': 4,
  '2027-05-16': 3,
  '2027-05-23': 8,
  '2027-05-30': 7,
  // 2027 - Giugno
  '2027-06-02': 1,
  '2027-06-06': 5,
  '2027-06-13': 2,
  '2027-06-20': 4,
  '2027-06-24': 6,
  '2027-06-27': 8,
  // 2027 - Luglio
  '2027-07-04': 9,
  '2027-07-11': 7,
  '2027-07-18': 3,
  '2027-07-25': 1,
  // 2027 - Agosto
  '2027-08-01': 8,
  '2027-08-08': 5,
  '2027-08-15': 2,
  '2027-08-22': 4,
  '2027-08-29': 7,
  // 2027 - Settembre
  '2027-09-05': 6,
  '2027-09-12': 3,
  '2027-09-19': 1,
  '2027-09-26': 2,
  // 2027 - Ottobre
  '2027-10-03': 8,
  '2027-10-04': 9,
  '2027-10-10': 5,
  '2027-10-17': 6,
  '2027-10-24': 4,
  '2027-10-31': 7,
  // 2027 - Novembre
  '2027-11-01': 8,
  '2027-11-07': 9,
  '2027-11-14': 3,
  '2027-11-21': 1,
  '2027-11-28': 2,
  // 2027 - Dicembre
  '2027-12-05': 6,
  '2027-12-08': 9,
  '2027-12-12': 7,
  '2027-12-19': 5,
  '2027-12-25': SATURDAY_SQUAD_NUMBER,
  '2027-12-26': 2,
};

export function festiveDaySquadOnDate(dateIso: IsoDate): number | null {
  return FESTIVE_DAY_SQUAD_BY_DATE[dateIso] ?? null;
}

export function normalizeSquadNumber(squadNumber: number): number {
  if (squadNumber === SATURDAY_SQUAD_NUMBER) return SATURDAY_SQUAD_NUMBER;
  if (!Number.isFinite(squadNumber)) return DEFAULT_SQUAD_NUMBER;
  return Math.min(9, Math.max(1, Math.trunc(squadNumber)));
}

export function isSaturdaySquad(squadNumber: number): boolean {
  return squadNumber === SATURDAY_SQUAD_NUMBER;
}

export function squadLabel(squadNumber: number): string {
  if (isSaturdaySquad(squadNumber)) return 'Squadra del sabato';
  const clamped = Math.min(9, Math.max(1, Math.trunc(squadNumber)));
  return `Squadra ${clamped}`;
}

export function squadShortLabel(squadNumber: number): string {
  if (isSaturdaySquad(squadNumber)) return 'Sq. Sabato';
  const clamped = Math.min(9, Math.max(1, Math.trunc(squadNumber)));
  return `Sq. ${clamped}`;
}

const FIXED_HOLIDAYS = new Set<number>([
  101,
  106,
  425,
  501,
  602,
  624,
  815,
  1101,
  1208,
  1225,
  1226,
]);

const easterCache = new Map<number, IsoDate>();

export function easterSunday(year: number): IsoDate {
  const cached = easterCache.get(year);
  if (cached) return cached;

  const a = year % 19;
  const b = Math.floor(year / 100);
  const c = year % 100;
  const d = Math.floor(b / 4);
  const e = b % 4;
  const f = Math.floor((b + 8) / 25);
  const g = Math.floor((b - f + 1) / 3);
  const h = (19 * a + b - d - g + 15) % 30;
  const i = Math.floor(c / 4);
  const k = c % 4;
  const l = (32 + 2 * e + 2 * i - h - k) % 7;
  const m = Math.floor((a + 11 * h + 22 * l) / 451);
  const month = Math.floor((h + l - 7 * m + 114) / 31);
  const day = ((h + l - 7 * m + 114) % 31) + 1;
  const iso = formatIsoDate(year, month, day);
  easterCache.set(year, iso);
  return iso;
}

export function isFestivo(dateIso: IsoDate): boolean {
  const parts = parseIsoDate(dateIso);
  if (!parts) return false;
  if (dayOfWeek(dateIso) === 7) return true;

  const monthDay = parts.month * 100 + parts.day;
  if (FIXED_HOLIDAYS.has(monthDay)) return true;
  if (parts.year >= 2026 && monthDay === 1004) return true;

  const easter = easterSunday(parts.year);
  const easterMonday = addDays(easter, 1);
  return dateIso === easter || dateIso === easterMonday;
}

function isNightShiftDate(dateIso: IsoDate, anchorDateIso: IsoDate = DEFAULT_ANCHOR_DATE): boolean {
  const diff = diffDays(anchorDateIso, dateIso);
  const mod = ((diff % 9) + 9) % 9;
  return mod === 0;
}

// 19:00 nei festivi, 20:00 feriali; fine 08:00 festivo, 07:00 sabato, 06:00 feriale
export function calculateNightShiftHours(dateIso: IsoDate): [HmTime, HmTime] {
  const tomorrow = addDays(dateIso, 1);
  const todayFestivo = isFestivo(dateIso);
  const tomorrowFestivo = isFestivo(tomorrow);

  const start: HmTime = todayFestivo ? '19:00' : '20:00';
  let end: HmTime;
  if (tomorrowFestivo) {
    end = '08:00';
  } else if (dayOfWeek(tomorrow) === 6) {
    end = '07:00';
  } else {
    end = '06:00';
  }
  return [start, end];
}

export function calculateSaturdayShiftHours(dateIso: IsoDate): [HmTime, HmTime] {
  if (isFestivo(dateIso)) {
    return [FESTIVO_DIURNO_START, FESTIVO_DIURNO_END];
  }
  return ['07:00', '20:00'];
}

export function anchorDateForSquad(squadNumber: number): IsoDate {
  if (isSaturdaySquad(squadNumber)) return DEFAULT_ANCHOR_DATE;
  const sq = Math.min(9, Math.max(1, Math.trunc(squadNumber)));
  const offsetDays = sq % 9;
  return addDays(DEFAULT_ANCHOR_DATE, offsetDays);
}

export function squadNumberForAnchor(anchorDateIso: IsoDate): number {
  const diff = diffDays(DEFAULT_ANCHOR_DATE, anchorDateIso);
  const mod = ((diff % 9) + 9) % 9;
  return mod === 0 ? 9 : mod;
}

export function nightSquadOnDate(dateIso: IsoDate): number {
  return squadNumberForAnchor(dateIso);
}

export function scheduledShiftForDate(
  dateIso: IsoDate,
  squadNumber: number
): ScheduledShiftCandidate | null {
  if (isSaturdaySquad(squadNumber)) {
    if (dayOfWeek(dateIso) !== 6) return null;
    const [startTime, endTime] = calculateSaturdayShiftHours(dateIso);
    return {
      dateIso,
      kind: 'DIURNA_SABATO',
      startTime,
      endTime,
    };
  }
  if (festiveDaySquadOnDate(dateIso) === squadNumber) {
    return {
      dateIso,
      kind: 'FESTIVA_DIURNA',
      startTime: FESTIVO_DIURNO_START,
      endTime: FESTIVO_DIURNO_END,
    };
  }
  const anchor = anchorDateForSquad(squadNumber);
  if (!isNightShiftDate(dateIso, anchor)) return null;
  const [startTime, endTime] = calculateNightShiftHours(dateIso);
  return {
    dateIso,
    kind: 'NOTTURNA',
    startTime,
    endTime,
  };
}

export function upcomingScheduledShifts(
  fromDateIso: IsoDate,
  count: number,
  squadNumber: number
): ScheduledShiftCandidate[] {
  const result: ScheduledShiftCandidate[] = [];
  let cursor = fromDateIso;
  let guard = 0;
  while (result.length < count && guard < 365) {
    const cand = scheduledShiftForDate(cursor, squadNumber);
    if (cand) result.push(cand);
    cursor = addDays(cursor, 1);
    guard++;
  }
  return result;
}

export function scheduledShiftsInMonth(
  year: number,
  month: number,
  squadNumber: number
): Map<IsoDate, ScheduledShiftCandidate> {
  const result = new Map<IsoDate, ScheduledShiftCandidate>();
  const totalDays = daysInMonth(year, month);
  for (let day = 1; day <= totalDays; day++) {
    const dateIso = formatIsoDate(year, month, day);
    const cand = scheduledShiftForDate(dateIso, squadNumber);
    if (cand) result.set(dateIso, cand);
  }
  return result;
}
