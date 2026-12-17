import {
  getEventLocation,
  getEventName,
  getOrderedStations,
  isAssistenzaShift,
  walletCategoryLabel,
  type ShiftWithDetails,
  type WalletCardEntity,
} from '../models.ts';
import { formatHmTime, parseHmTime, parseIsoDate } from '../schedule/dateUtils.ts';
import { shiftEndDateIso } from '../schedule/nextShiftResolver.ts';
import { SHIFT_KIND_LABELS, shiftKindFromCode } from '../schedule/shiftScheduleEngine.ts';
import { shareOrDownloadBlob } from './reportShareIO.ts';

function pad2(n: number): string {
  return n < 10 ? `0${n}` : `${n}`;
}

function toIcsLocalStamp(dateIso: string, hm: string): string {
  const dp = parseIsoDate(dateIso);
  const tp = parseHmTime(hm);
  if (!dp || !tp) {
    throw new Error(`Data o orario non validi per file .ics (${dateIso} ${hm}).`);
  }
  return `${dp.year}${pad2(dp.month)}${pad2(dp.day)}T${pad2(tp.hours)}${pad2(tp.minutes)}00`;
}

function toIcsUtcStamp(date: Date = new Date()): string {
  return (
    `${date.getUTCFullYear()}${pad2(date.getUTCMonth() + 1)}${pad2(date.getUTCDate())}T` +
    `${pad2(date.getUTCHours())}${pad2(date.getUTCMinutes())}${pad2(date.getUTCSeconds())}Z`
  );
}

function escapeIcsText(raw: string): string {
  return raw
    .replaceAll('\\', '\\\\')
    .replaceAll(';', '\\;')
    .replaceAll(',', '\\,')
    .replaceAll('\r\n', '\\n')
    .replaceAll('\r', '\\n')
    .replaceAll('\n', '\\n');
}

const textEncoder = typeof TextEncoder !== 'undefined' ? new TextEncoder() : null;

function utf8ByteLength(ch: string): number {
  if (textEncoder) return textEncoder.encode(ch).length;
  const cp = ch.codePointAt(0) ?? 0;
  if (cp <= 0x7f) return 1;
  if (cp <= 0x7ff) return 2;
  if (cp <= 0xffff) return 3;
  return 4;
}

/**
 * RFC 5545 §3.1: fold lines longer than 75 UTF-8 octets on code point boundaries.
 */
export function foldIcsLine(line: string): string {
  if (!line) return '';
  const chunks: string[] = [];
  let current = '';
  let currentBytes = 0;
  let limit = 75;

  for (const ch of line) {
    const chBytes = utf8ByteLength(ch);
    if (currentBytes + chBytes > limit && current.length > 0) {
      chunks.push(current);
      current = ` ${ch}`;
      currentBytes = 1 + chBytes;
      limit = 75;
    } else {
      current += ch;
      currentBytes += chBytes;
    }
  }
  if (current.length > 0) {
    chunks.push(current);
  }
  return chunks.join('\r\n');
}

export function buildShiftIcs(
  bundle: ShiftWithDetails,
  leadMinutes: number = 60
): string {
  const shift = bundle.shift;
  if (!parseIsoDate(shift.dateIso)) {
    throw new Error('Data guardia non valida.');
  }
  const sp = parseHmTime(shift.startTime);
  const ep = parseHmTime(shift.endTime);
  const startHm = sp ? formatHmTime(sp.hours, sp.minutes) : '20:00';
  const endHm = ep ? formatHmTime(ep.hours, ep.minutes) : '06:00';
  const endDateIso = shiftEndDateIso(shift.dateIso, startHm, endHm);

  const isAss = isAssistenzaShift(bundle);
  const kindLabel = SHIFT_KIND_LABELS[shiftKindFromCode(shift.kind)];
  const summary = isAss
    ? `Assistenza: ${getEventName(bundle) || 'Evento'}`
    : shift.supportSquad.trim()
      ? `${kindLabel} (${shift.supportSquad.trim()})`
      : kindLabel;

  const orderedStations = getOrderedStations(bundle);
  const detachedLocation = orderedStations
    .map((s) => s.location.trim())
    .find(
      (loc) =>
        loc.length > 0 &&
        loc.toLowerCase() !== 'sede cv to' &&
        loc.toLowerCase() !== 'trasporti interospedalieri'
    );
  const location = isAss
    ? getEventLocation(bundle) || 'Torino'
    : detachedLocation
      ? `${detachedLocation}, Torino`
      : 'Via Tommaso Dorè 4, Torino';

  const descParts: string[] = [];
  if (orderedStations.length > 0) {
    descParts.push(
      `Postazioni: ${orderedStations
        .map((s) => `${s.stationCode} (${s.vehicleType})`)
        .join(', ')}`
    );
  }
  if (shift.notes.trim()) {
    descParts.push(`Note: ${shift.notes.trim()}`);
  }
  const description = descParts.join('\n') || 'Diario CV Torino';

  const rawLead = Number.isFinite(leadMinutes) ? Math.trunc(leadMinutes) : 60;
  const safeLead = Math.min(720, Math.max(5, rawLead));
  const uidSuffix =
    shift.id !== undefined && shift.id > 0
      ? `${shift.id}`
      : `${shiftKindFromCode(shift.kind)}-${startHm.replace(':', '')}`;
  const uid = `cvto-shift-${shift.dateIso}-${uidSuffix}@diario.local`;

  const lines = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//Diario CV Torino//PWA//IT',
    'CALSCALE:GREGORIAN',
    'METHOD:PUBLISH',
    'BEGIN:VEVENT',
    `UID:${uid}`,
    `DTSTAMP:${toIcsUtcStamp()}`,
    `DTSTART:${toIcsLocalStamp(shift.dateIso, startHm)}`,
    `DTEND:${toIcsLocalStamp(endDateIso, endHm)}`,
    `SUMMARY:${escapeIcsText(summary)}`,
    `LOCATION:${escapeIcsText(location)}`,
    `DESCRIPTION:${escapeIcsText(description)}`,
    'BEGIN:VALARM',
    'ACTION:DISPLAY',
    `DESCRIPTION:${escapeIcsText(summary)}`,
    `TRIGGER:-PT${safeLead}M`,
    'END:VALARM',
    'END:VEVENT',
    'END:VCALENDAR',
  ].map(foldIcsLine);

  return `${lines.join('\r\n')}\r\n`;
}

export function buildWalletExpiryIcs(
  card: WalletCardEntity,
  leadDays: number = 30
): string {
  const expiryIso = card.expiryDateIso.trim();
  if (!parseIsoDate(expiryIso)) {
    throw new Error('Data di scadenza tessera non valida.');
  }
  const rawLead = Number.isFinite(leadDays) ? Math.trunc(leadDays) : 30;
  const safeLead = Math.min(180, Math.max(1, rawLead));
  const summary = `Scadenza: ${card.title || walletCategoryLabel(card.category)}`;

  const descParts: string[] = [`Categoria: ${walletCategoryLabel(card.category)}`];
  if (card.cardNumber.trim()) descParts.push(`Numero: ${card.cardNumber.trim()}`);
  if (card.issuer.trim()) descParts.push(`Ente: ${card.issuer.trim()}`);
  if (card.notes.trim()) descParts.push(`Note: ${card.notes.trim()}`);

  const slug = (card.title || 'card')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 24);
  const uidSuffix =
    card.id !== undefined && card.id > 0
      ? `${card.id}`
      : `${card.category}-${slug || 'card'}`;
  const uid = `cvto-wallet-${expiryIso}-${uidSuffix}@diario.local`;

  const lines = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//Diario CV Torino//PWA//IT',
    'CALSCALE:GREGORIAN',
    'METHOD:PUBLISH',
    'BEGIN:VEVENT',
    `UID:${uid}`,
    `DTSTAMP:${toIcsUtcStamp()}`,
    `DTSTART:${toIcsLocalStamp(expiryIso, '09:00')}`,
    `DTEND:${toIcsLocalStamp(expiryIso, '09:30')}`,
    `SUMMARY:${escapeIcsText(summary)}`,
    `DESCRIPTION:${escapeIcsText(descParts.join('\n'))}`,
    'BEGIN:VALARM',
    'ACTION:DISPLAY',
    `DESCRIPTION:${escapeIcsText(summary)}`,
    `TRIGGER:-P${safeLead}D`,
    'END:VALARM',
    'END:VEVENT',
    'END:VCALENDAR',
  ].map(foldIcsLine);

  return `${lines.join('\r\n')}\r\n`;
}

export function downloadIcsFile(filename: string, icsContent: string): void {
  const safeName = filename.endsWith('.ics') ? filename : `${filename}.ics`;
  const blob = new Blob([icsContent], { type: 'text/calendar;charset=utf-8' });
  void shareOrDownloadBlob({
    blob,
    filename: safeName,
    mimeType: 'text/calendar',
    title: safeName.replace(/\.ics$/, ''),
  }).catch(() => {
    // Ignore transient share/download cancellation errors
  });
}

export function tryExportShiftIcs(
  bundle: ShiftWithDetails,
  leadMinutes: number,
  filename: string
): boolean {
  try {
    const content = buildShiftIcs(bundle, leadMinutes);
    downloadIcsFile(filename, content);
    return true;
  } catch {
    return false;
  }
}

export function tryExportWalletExpiryIcs(
  card: WalletCardEntity,
  leadDays: number,
  filename: string
): boolean {
  try {
    const content = buildWalletExpiryIcs(card, leadDays);
    downloadIcsFile(filename, content);
    return true;
  } catch {
    return false;
  }
}
