export type IsoDate = string; // YYYY-MM-DD
export type HmTime = string; // HH:mm

export interface DateParts {
  year: number;
  month: number; // 1..12
  day: number; // 1..31
}

export interface TimeParts {
  hours: number; // 0..23
  minutes: number; // 0..59
}

export interface LocalDateTimeParts {
  dateIso: IsoDate;
  hours: number;
  minutes: number;
  epochMs: number;
}

const ISO_DATE_RE = /^(\d{4})-(\d{2})-(\d{2})$/;
const HM_TIME_RE = /^(\d{1,2}):(\d{2})$/;

const MONTHS_SHORT_IT = [
  'Gen',
  'Feb',
  'Mar',
  'Apr',
  'Mag',
  'Giu',
  'Lug',
  'Ago',
  'Set',
  'Ott',
  'Nov',
  'Dic',
];

const MONTHS_FULL_IT = [
  'Gennaio',
  'Febbraio',
  'Marzo',
  'Aprile',
  'Maggio',
  'Giugno',
  'Luglio',
  'Agosto',
  'Settembre',
  'Ottobre',
  'Novembre',
  'Dicembre',
];

const WEEKDAYS_SHORT_IT = ['Lun', 'Mar', 'Mer', 'Gio', 'Ven', 'Sab', 'Dom'];

function pad2(n: number): string {
  return n < 10 ? `0${n}` : `${n}`;
}

export function daysInMonth(year: number, month: number): number {
  if (month < 1 || month > 12) return 0;
  return new Date(Date.UTC(year, month, 0)).getUTCDate();
}

export function parseIsoDate(iso: string | null | undefined): DateParts | null {
  if (!iso) return null;
  const m = ISO_DATE_RE.exec(iso.trim());
  if (!m) return null;
  const year = Number(m[1]);
  const month = Number(m[2]);
  const day = Number(m[3]);
  if (year < 1900 || year > 2200) return null;
  if (month < 1 || month > 12) return null;
  const maxDay = daysInMonth(year, month);
  if (day < 1 || day > maxDay) return null;
  return { year, month, day };
}

export function isValidIsoDate(iso: string | null | undefined): boolean {
  return parseIsoDate(iso) !== null;
}

export function formatIsoDate(year: number, month: number, day: number): IsoDate {
  return `${String(year).padStart(4, '0')}-${pad2(month)}-${pad2(day)}`;
}

export function datePartsToUtcMs(parts: DateParts): number {
  return Date.UTC(parts.year, parts.month - 1, parts.day);
}

export function addDays(dateIso: IsoDate, deltaDays: number): IsoDate {
  const parts = parseIsoDate(dateIso);
  if (!parts) return dateIso;
  const d = new Date(Date.UTC(parts.year, parts.month - 1, parts.day + deltaDays));
  return formatIsoDate(d.getUTCFullYear(), d.getUTCMonth() + 1, d.getUTCDate());
}

export function diffDays(fromIso: IsoDate, toIso: IsoDate): number {
  const a = parseIsoDate(fromIso);
  const b = parseIsoDate(toIso);
  if (!a || !b) return 0;
  const ms = datePartsToUtcMs(b) - datePartsToUtcMs(a);
  return Math.round(ms / 86_400_000);
}

/**
 * 1 = Monday .. 7 = Sunday (matching java.time.DayOfWeek)
 */
export function dayOfWeek(dateIso: IsoDate): number {
  const parts = parseIsoDate(dateIso);
  if (!parts) return 1;
  const utcDay = new Date(Date.UTC(parts.year, parts.month - 1, parts.day)).getUTCDay();
  return utcDay === 0 ? 7 : utcDay;
}

export function parseHmTime(hm: string | null | undefined): TimeParts | null {
  if (!hm) return null;
  const m = HM_TIME_RE.exec(hm.trim());
  if (!m) return null;
  const hours = Number(m[1]);
  const minutes = Number(m[2]);
  if (hours < 0 || hours > 23 || minutes < 0 || minutes > 59) return null;
  return { hours, minutes };
}

export function formatHmTime(hours: number, minutes: number): HmTime {
  return `${pad2(hours)}:${pad2(minutes)}`;
}

export function compareHmTimes(a: HmTime, b: HmTime): number {
  const pa = parseHmTime(a);
  const pb = parseHmTime(b);
  if (!pa || !pb) return a.localeCompare(b);
  return pa.hours * 60 + pa.minutes - (pb.hours * 60 + pb.minutes);
}

export function toLocalEpochMs(dateIso: IsoDate, hm: HmTime): number {
  const dp = parseIsoDate(dateIso);
  const tp = parseHmTime(hm);
  if (!dp || !tp) return 0;
  return new Date(dp.year, dp.month - 1, dp.day, tp.hours, tp.minutes, 0, 0).getTime();
}

export function todayIsoDate(now: Date = new Date()): IsoDate {
  return formatIsoDate(now.getFullYear(), now.getMonth() + 1, now.getDate());
}

export function nowLocalDateTime(now: Date = new Date()): LocalDateTimeParts {
  return {
    dateIso: todayIsoDate(now),
    hours: now.getHours(),
    minutes: now.getMinutes(),
    epochMs: now.getTime(),
  };
}

export function formatDateIt(dateIso: IsoDate): string {
  const p = parseIsoDate(dateIso);
  if (!p) return dateIso;
  return `${pad2(p.day)}/${pad2(p.month)}/${p.year}`;
}

export function formatShortDayIt(dateIso: IsoDate): string {
  const p = parseIsoDate(dateIso);
  if (!p) return dateIso;
  const dow = dayOfWeek(dateIso);
  const wd = WEEKDAYS_SHORT_IT[dow - 1] ?? '';
  const mon = MONTHS_SHORT_IT[p.month - 1] ?? '';
  return `${wd} ${pad2(p.day)} ${mon} ${p.year}`;
}

export function formatMonthYearIt(year: number, month: number): string {
  const mon = MONTHS_FULL_IT[month - 1] ?? '';
  return `${mon} ${year}`;
}

export function addMonths(year: number, month: number, delta: number): { year: number; month: number } {
  const total = year * 12 + (month - 1) + delta;
  const nextYear = Math.floor(total / 12);
  const nextMonth = ((total % 12) + 12) % 12 + 1;
  return { year: nextYear, month: nextMonth };
}

export function minusYearsPlusOneDay(dateIso: IsoDate, years: number): IsoDate {
  const p = parseIsoDate(dateIso);
  if (!p) return dateIso;
  const targetYear = p.year - years;
  const maxDay = daysInMonth(targetYear, p.month);
  const clampedDay = Math.min(p.day, maxDay);
  return addDays(formatIsoDate(targetYear, p.month, clampedDay), 1);
}

export function minusMonthsPlusOneDay(dateIso: IsoDate, months: number): IsoDate {
  const p = parseIsoDate(dateIso);
  if (!p) return dateIso;
  const target = addMonths(p.year, p.month, -months);
  const maxDay = daysInMonth(target.year, target.month);
  const clampedDay = Math.min(p.day, maxDay);
  return addDays(formatIsoDate(target.year, target.month, clampedDay), 1);
}
