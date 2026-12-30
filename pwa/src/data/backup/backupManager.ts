import {
  locationFromCode,
  returnOutcomeFromCode,
  severityFromCode,
} from '../catalog/codici118Catalog.ts';
import { volontarioRoleFromCode, type VehicleType } from '../catalog/cvTorinoCatalog.ts';
import { db } from '../db/cvDatabase.ts';
import {
  getGearTrackerState,
  getSettings,
  getShiftsForBackup,
  replaceAllFromBackup,
} from '../db/cvRepository.ts';
import { normalizeGearState, type GearTrackerState } from '../gear/gearTracker.ts';
import { sanitizeTppEvaluation, type TppEvaluation } from '../tpp/tppEvaluation.ts';
import {
  appThemeModeFromCode,
  getOrderedInterventions,
  getOrderedStations,
  homeSummaryPeriodFromCode,
  SECONDARY_TRIP_SEVERITY,
  shiftStatusFromCode,
  walletCategoryFromCode,
  walletCategoryLabel,
  type AppSettings,
  type CustomEquipmentEntity,
  type ShiftWithDetails,
  type WalletCardEntity,
} from '../models.ts';
import { formatHmTime, isValidIsoDate, parseHmTime } from '../schedule/dateUtils.ts';
import {
  anchorDateForSquad,
  DEFAULT_ANCHOR_DATE,
  SATURDAY_SQUAD_NUMBER,
  shiftKindFromCode,
  squadNumberForAnchor,
  normalizeSquadNumber,
} from '../schedule/shiftScheduleEngine.ts';
import { DEFAULT_ORGANIZATION_NAME } from '../theme/orgTheme.ts';

export interface StationBackup {
  stationCode: string;
  vehicleType: string;
  location: string;
  startTime: string;
  endTime: string;
  checklistDone: boolean;
  sortOrder: number;
}

export interface InterventionBackup {
  stationCode: string;
  severity: string;
  presumedClassCode: string;
  foundPathologyCode: string;
  dynamicsCsv: string;
  proceduresCsv: string;
  equipmentCsv: string;
  returnOutcome: string;
  locationCode: string;
  notes: string;
}

export interface ShiftBackup {
  dateIso: string;
  kind: string;
  startTime: string;
  endTime: string;
  role: string;
  status: string;
  supportSquad: string;
  notes: string;
  tppEvaluation?: TppEvaluation | null;
  stations: StationBackup[];
  interventions: InterventionBackup[];
}

export interface CustomEquipmentBackup {
  name: string;
  isAdvanced: boolean;
}

export interface WalletCardBackup {
  title: string;
  category: string;
  holderName: string;
  cardNumber: string;
  issuer: string;
  issueDateIso: string;
  expiryDateIso: string;
  notes: string;
  accentColorHex: string;
}

export interface BackupPayload {
  version: number;
  exportedAt: string;
  anchorDateIso: string;
  showEarlyArrival: boolean;
  defaultRole: string;
  userName: string;
  organizationName?: string;
  squadNumber: number;
  themeMode: string;
  preShiftNotifyEnabled: boolean;
  preShiftNotifyMinutes: number;
  tppExtraHours: number;
  tppStartDateIso: string;
  expiryNotifyEnabled: boolean;
  expiryNotifyDays: number;
  homeSummaryPeriod: string;
  shifts: ShiftBackup[];
  customEquipment: CustomEquipmentBackup[];
  walletCards: WalletCardBackup[];
  gearTracker: GearTrackerState | null;
}

function asString(v: unknown, fallback: string = ''): string {
  return typeof v === 'string' ? v : fallback;
}

function asBoolean(v: unknown, fallback: boolean = false): boolean {
  return typeof v === 'boolean' ? v : fallback;
}

function asNumber(v: unknown, fallback: number): number {
  return typeof v === 'number' && Number.isFinite(v) ? v : fallback;
}

export function buildBackupPayload(params: {
  settings: AppSettings;
  shifts: ShiftWithDetails[];
  customEquipment: CustomEquipmentEntity[];
  walletCards: WalletCardEntity[];
  gearTracker: GearTrackerState | null;
  exportedAt?: string;
}): BackupPayload {
  const { settings, shifts, customEquipment, walletCards, gearTracker } = params;
  return {
    version: 3,
    exportedAt: params.exportedAt ?? new Date().toISOString(),
    anchorDateIso: settings.anchorDateIso,
    showEarlyArrival: settings.showEarlyArrival,
    defaultRole: settings.defaultRole,
    userName: settings.userName,
    organizationName: settings.organizationName,
    squadNumber: settings.squadNumber,
    themeMode: settings.themeMode,
    preShiftNotifyEnabled: settings.preShiftNotifyEnabled,
    preShiftNotifyMinutes: settings.preShiftNotifyMinutes,
    tppExtraHours: settings.tppExtraHours,
    tppStartDateIso: settings.tppStartDateIso,
    expiryNotifyEnabled: settings.expiryNotifyEnabled,
    expiryNotifyDays: settings.expiryNotifyDays,
    homeSummaryPeriod: settings.homeSummaryPeriod,
    shifts: shifts.map((bundle) => ({
      dateIso: bundle.shift.dateIso,
      kind: bundle.shift.kind,
      startTime: bundle.shift.startTime,
      endTime: bundle.shift.endTime,
      role: bundle.shift.role,
      status: bundle.shift.status,
      supportSquad: bundle.shift.supportSquad,
      notes: bundle.shift.notes,
      tppEvaluation: sanitizeTppEvaluation(bundle.shift.tppEvaluation),
      stations: getOrderedStations(bundle).map((s) => ({
        stationCode: s.stationCode,
        vehicleType: String(s.vehicleType),
        location: s.location,
        startTime: s.startTime,
        endTime: s.endTime,
        checklistDone: s.checklistDone,
        sortOrder: s.sortOrder,
      })),
      interventions: getOrderedInterventions(bundle).map((i) => ({
        stationCode: i.stationCode,
        severity: i.severity,
        presumedClassCode: i.presumedClassCode,
        foundPathologyCode: i.foundPathologyCode,
        dynamicsCsv: i.dynamicsCsv,
        proceduresCsv: i.proceduresCsv,
        equipmentCsv: i.equipmentCsv,
        returnOutcome: i.returnOutcome,
        locationCode: i.locationCode,
        notes: i.notes,
      })),
    })),
    customEquipment: customEquipment.map((eq) => ({
      name: eq.name,
      isAdvanced: eq.isAdvanced,
    })),
    walletCards: walletCards.map((card) => ({
      title: card.title,
      category: card.category,
      holderName: card.holderName,
      cardNumber: card.cardNumber,
      issuer: card.issuer,
      issueDateIso: card.issueDateIso,
      expiryDateIso: card.expiryDateIso,
      notes: card.notes,
      accentColorHex: card.accentColorHex,
    })),
    gearTracker: gearTracker ?? null,
  };
}

export function serializeBackupPayload(payload: BackupPayload): string {
  return JSON.stringify(payload, null, 2);
}

function isPlainObject(v: unknown): v is Record<string, unknown> {
  return Boolean(v && typeof v === 'object' && !Array.isArray(v));
}

function normalizeHmOrDefault(v: unknown, fallback: string): string {
  const s = asString(v, fallback).trim();
  const parsed = parseHmTime(s);
  return parsed ? formatHmTime(parsed.hours, parsed.minutes) : fallback;
}

function normalizeOptionalHm(v: unknown): string {
  const s = asString(v).trim();
  if (!s) return '';
  const parsed = parseHmTime(s);
  return parsed ? formatHmTime(parsed.hours, parsed.minutes) : '';
}

function normalizeCsv(v: unknown): string {
  return asString(v)
    .split(',')
    .map((p) => p.trim())
    .filter(Boolean)
    .join(',');
}

function normalizeVehicleType(raw: string): VehicleType {
  const upper = raw.trim().toUpperCase();
  if (upper === 'MSA1' || upper === 'MSA2' || upper === 'SECONDARI' || upper === 'ASSISTENZA') {
    return upper;
  }
  return 'MSB';
}

function normalizeOptionalIsoDate(raw: unknown): string {
  const s = asString(raw).trim();
  return s && isValidIsoDate(s) ? s : '';
}

function normalizeOptionalHexColor(raw: unknown): string {
  const s = asString(raw).trim();
  return /^#[0-9A-Fa-f]{6}$/.test(s) ? s.toUpperCase() : '';
}

export const MAX_BACKUP_JSON_CHARS = 25 * 1024 * 1024;

export function decodeBackupPayload(rawJson: string): BackupPayload {
  if (typeof rawJson !== 'string' || rawJson.length === 0 || rawJson.length > MAX_BACKUP_JSON_CHARS) {
    throw new Error('Dimensione del file di backup non valida.');
  }

  let parsed: unknown;
  try {
    parsed = JSON.parse(rawJson);
  } catch {
    throw new Error('File JSON non valido o corrotto.');
  }

  if (!isPlainObject(parsed)) {
    throw new Error('Struttura del file di backup non valida.');
  }

  const obj = parsed;
  const hasExplicitVersion = typeof obj.version === 'number' && Number.isFinite(obj.version);
  const hasExplicitSquad = typeof obj.squadNumber === 'number' && Number.isFinite(obj.squadNumber);
  const hasBackupMarker =
    Array.isArray(obj.shifts) ||
    (typeof obj.anchorDateIso === 'string' && isValidIsoDate(obj.anchorDateIso));

  if (!hasBackupMarker) {
    throw new Error('Il file selezionato non è un backup di Diario CV Torino.');
  }

  if (obj.shifts !== undefined && !Array.isArray(obj.shifts)) {
    throw new Error('Elenco guardie non valido nel file di backup.');
  }
  if (obj.walletCards !== undefined && !Array.isArray(obj.walletCards)) {
    throw new Error('Elenco tessere non valido nel file di backup.');
  }
  if (obj.customEquipment !== undefined && !Array.isArray(obj.customEquipment)) {
    throw new Error('Elenco presidi personalizzati non valido nel file di backup.');
  }

  const rawShifts = Array.isArray(obj.shifts) ? obj.shifts : [];
  const shifts: ShiftBackup[] = rawShifts.map((item) => {
    if (!isPlainObject(item)) {
      throw new Error('Elemento guardia non valido nel file di backup.');
    }
    const s = item;
    const dateIso = asString(s.dateIso).trim();
    if (!isValidIsoDate(dateIso)) {
      throw new Error('Data guardia mancante o non valida nel file di backup.');
    }
    const kind = shiftKindFromCode(asString(s.kind, 'NOTTURNA'));
    const defaultStart =
      kind === 'DIURNA_SABATO'
        ? '07:00'
        : kind === 'ASSISTENZA' || kind === 'FESTIVA_DIURNA'
          ? '08:00'
          : '20:00';
    const defaultEnd =
      kind === 'DIURNA_SABATO'
        ? '20:00'
        : kind === 'FESTIVA_DIURNA'
          ? '19:00'
          : kind === 'ASSISTENZA'
            ? '18:00'
            : '06:00';
    const rawStations = Array.isArray(s.stations) ? s.stations : [];
    const rawInterventions = Array.isArray(s.interventions) ? s.interventions : [];
    return {
      dateIso,
      kind,
      startTime: normalizeHmOrDefault(s.startTime, defaultStart),
      endTime: normalizeHmOrDefault(s.endTime, defaultEnd),
      role: volontarioRoleFromCode(asString(s.role, 'MILITE')).code,
      status: shiftStatusFromCode(asString(s.status, 'PROGRAMMATA')),
      supportSquad: asString(s.supportSquad).trim(),
      notes: asString(s.notes).trim(),
      tppEvaluation: sanitizeTppEvaluation(s.tppEvaluation),
      stations: rawStations
        .map((st, idx) => {
          if (!isPlainObject(st)) {
            throw new Error('Postazione guardia non valida nel file di backup.');
          }
          const stationCode = asString(st.stationCode).trim();
          const rawVehicle = asString(st.vehicleType).trim();
          if (!stationCode) return null;
          return {
            stationCode,
            vehicleType: normalizeVehicleType(rawVehicle),
            location: asString(st.location).trim(),
            startTime: normalizeOptionalHm(st.startTime),
            endTime: normalizeOptionalHm(st.endTime),
            checklistDone: asBoolean(st.checklistDone, false),
            sortOrder: asNumber(st.sortOrder, idx),
          };
        })
        .filter((st): st is NonNullable<typeof st> => st !== null),
      interventions: rawInterventions.map((iv) => {
        if (!isPlainObject(iv)) {
          throw new Error('Intervento non valido nel file di backup.');
        }
        const rawSev = asString(iv.severity, 'Verde').trim();
        const isSecondary = rawSev.toUpperCase() === SECONDARY_TRIP_SEVERITY;
        const normSev = isSecondary ? SECONDARY_TRIP_SEVERITY : severityFromCode(rawSev);
        return {
          stationCode: asString(iv.stationCode).trim(),
          severity: normSev,
          presumedClassCode: isSecondary ? '' : asString(iv.presumedClassCode).trim(),
          foundPathologyCode: isSecondary ? '' : asString(iv.foundPathologyCode).trim(),
          dynamicsCsv: isSecondary ? '' : normalizeCsv(iv.dynamicsCsv),
          proceduresCsv: isSecondary ? '' : normalizeCsv(iv.proceduresCsv),
          equipmentCsv: isSecondary ? '' : normalizeCsv(iv.equipmentCsv),
          returnOutcome: isSecondary ? '' : returnOutcomeFromCode(asString(iv.returnOutcome).trim()),
          locationCode: isSecondary
            ? ''
            : (locationFromCode(asString(iv.locationCode).trim())?.code ?? ''),
          notes: asString(iv.notes).trim(),
        };
      }),
    };
  });

  const rawEquipment = Array.isArray(obj.customEquipment) ? obj.customEquipment : [];
  const customEquipment: CustomEquipmentBackup[] = rawEquipment
    .map((eq) => {
      if (!isPlainObject(eq)) {
        throw new Error('Presidio personalizzato non valido nel file di backup.');
      }
      const name = asString(eq.name).trim();
      if (!name) return null;
      return {
        name,
        isAdvanced: asBoolean(eq.isAdvanced, false),
      };
    })
    .filter((eq): eq is NonNullable<typeof eq> => eq !== null);

  const rawCards = Array.isArray(obj.walletCards) ? obj.walletCards : [];
  const walletCards: WalletCardBackup[] = rawCards.map((c) => {
    if (!isPlainObject(c)) {
      throw new Error('Tessera non valida nel file di backup.');
    }
    const normCategory = walletCategoryFromCode(asString(c.category, 'ALTRO').trim());
    const rawTitle = asString(c.title).trim();
    return {
      title: rawTitle || walletCategoryLabel(normCategory),
      category: normCategory,
      holderName: asString(c.holderName).trim(),
      cardNumber: asString(c.cardNumber).trim(),
      issuer: asString(c.issuer).trim(),
      issueDateIso: normalizeOptionalIsoDate(c.issueDateIso),
      expiryDateIso: normalizeOptionalIsoDate(c.expiryDateIso),
      notes: asString(c.notes),
      accentColorHex: normalizeOptionalHexColor(c.accentColorHex),
    };
  });

  const rawGear = isPlainObject(obj.gearTracker)
    ? normalizeGearState(obj.gearTracker as Partial<GearTrackerState>)
    : null;

  return {
    version: hasExplicitVersion ? Math.trunc(obj.version as number) : 2,
    exportedAt: asString(obj.exportedAt),
    anchorDateIso: asString(obj.anchorDateIso),
    showEarlyArrival: asBoolean(obj.showEarlyArrival, true),
    defaultRole: volontarioRoleFromCode(asString(obj.defaultRole, 'MILITE')).code,
    userName: asString(obj.userName),
    organizationName: asString(obj.organizationName).trim() || DEFAULT_ORGANIZATION_NAME,
    squadNumber: hasExplicitSquad ? Math.trunc(obj.squadNumber as number) : 0,
    themeMode: asString(obj.themeMode, 'DARK'),
    preShiftNotifyEnabled: asBoolean(obj.preShiftNotifyEnabled, false),
    preShiftNotifyMinutes: asNumber(obj.preShiftNotifyMinutes, 60),
    tppExtraHours: asNumber(obj.tppExtraHours, 0),
    tppStartDateIso: asString(obj.tppStartDateIso),
    expiryNotifyEnabled: asBoolean(obj.expiryNotifyEnabled, false),
    expiryNotifyDays: asNumber(obj.expiryNotifyDays, 30),
    homeSummaryPeriod: asString(obj.homeSummaryPeriod, 'TOTAL'),
    shifts,
    customEquipment,
    walletCards,
    gearTracker: rawGear,
  };
}

export function payloadToAppModels(
  payload: BackupPayload,
  currentThemeMode: AppSettings['themeMode'] = 'DARK'
): {
  shifts: ShiftWithDetails[];
  customEquipment: CustomEquipmentEntity[];
  walletCards: WalletCardEntity[];
  settings: AppSettings;
  gearTracker: GearTrackerState | null;
} {
  const parsedAnchor = isValidIsoDate(payload.anchorDateIso)
    ? payload.anchorDateIso
    : DEFAULT_ANCHOR_DATE;

  const hasValidSquadInV3 =
    ((payload.squadNumber >= 1 && payload.squadNumber <= 9) ||
      payload.squadNumber === SATURDAY_SQUAD_NUMBER) &&
    payload.version >= 3;

  const squad = hasValidSquadInV3
    ? normalizeSquadNumber(payload.squadNumber)
    : squadNumberForAnchor(parsedAnchor);
  const effectiveAnchor = anchorDateForSquad(squad);

  const restoredTheme =
    payload.version >= 3 ? appThemeModeFromCode(payload.themeMode) : currentThemeMode;

  const restoredHomePeriod =
    payload.version >= 3
      ? homeSummaryPeriodFromCode(payload.homeSummaryPeriod)
      : 'TOTAL';

  const rawTppStart = payload.tppStartDateIso.trim();
  const restoredTppStart = rawTppStart && isValidIsoDate(rawTppStart) ? rawTppStart : '';

  const settings: AppSettings = {
    anchorDateIso: effectiveAnchor,
    showEarlyArrival: payload.showEarlyArrival,
    defaultRole: volontarioRoleFromCode(payload.defaultRole).code,
    themeMode: restoredTheme,
    userName: payload.userName.trim(),
    organizationName: (payload.organizationName ?? '').trim() || DEFAULT_ORGANIZATION_NAME,
    squadNumber: squad,
    onboardingCompleted: true,
    tutorialCompleted: true,
    preShiftNotifyEnabled: payload.preShiftNotifyEnabled,
    preShiftNotifyMinutes: Math.min(720, Math.max(15, Math.trunc(payload.preShiftNotifyMinutes))),
    tppExtraHours: Math.min(200, Math.max(0, Math.trunc(payload.tppExtraHours))),
    tppStartDateIso: restoredTppStart,
    expiryNotifyEnabled: payload.expiryNotifyEnabled,
    expiryNotifyDays: Math.min(180, Math.max(1, Math.trunc(payload.expiryNotifyDays))),
    homeSummaryPeriod: restoredHomePeriod,
  };

  const shifts: ShiftWithDetails[] = payload.shifts.map((sb) => ({
    shift: {
      dateIso: sb.dateIso,
      kind: sb.kind,
      startTime: sb.startTime,
      endTime: sb.endTime,
      role: sb.role,
      status: sb.status,
      supportSquad: sb.supportSquad,
      notes: sb.notes,
      tppEvaluation: sanitizeTppEvaluation(sb.tppEvaluation),
    },
    stations: sb.stations.map((st, idx) => ({
      shiftId: 0,
      stationCode: st.stationCode,
      vehicleType: st.vehicleType,
      location: st.location,
      startTime: st.startTime,
      endTime: st.endTime,
      checklistDone: st.checklistDone,
      sortOrder: idx,
    })),
    interventions: sb.interventions.map((iv) => ({
      shiftId: 0,
      stationCode: iv.stationCode,
      severity: iv.severity,
      presumedClassCode: iv.presumedClassCode,
      foundPathologyCode: iv.foundPathologyCode,
      dynamicsCsv: iv.dynamicsCsv,
      proceduresCsv: iv.proceduresCsv,
      equipmentCsv: iv.equipmentCsv,
      returnOutcome: iv.returnOutcome,
      locationCode: iv.locationCode,
      notes: iv.notes,
    })),
  }));

  const customEquipment: CustomEquipmentEntity[] = payload.customEquipment.map((eq) => ({
    name: eq.name,
    isAdvanced: eq.isAdvanced,
  }));

  const walletCards: WalletCardEntity[] = payload.walletCards.map((c) => ({
    title: c.title,
    category: c.category,
    holderName: c.holderName,
    cardNumber: c.cardNumber,
    issuer: c.issuer,
    issueDateIso: c.issueDateIso,
    expiryDateIso: c.expiryDateIso,
    notes: c.notes,
    accentColorHex: c.accentColorHex,
  }));

  return {
    shifts,
    customEquipment,
    walletCards,
    settings,
    gearTracker: payload.gearTracker ? normalizeGearState(payload.gearTracker) : null,
  };
}

export async function exportFullBackupJson(): Promise<string> {
  const [settings, shifts, customEquipment, walletCards, gearTracker] = await db.transaction(
    'r',
    [
      db.meta,
      db.shifts,
      db.shiftStations,
      db.interventions,
      db.customEquipment,
      db.walletCards,
    ],
    async () =>
      Promise.all([
        getSettings(),
        getShiftsForBackup(),
        db.customEquipment.orderBy('id').toArray(),
        db.walletCards.orderBy('id').toArray(),
        getGearTrackerState(),
      ])
  );

  const payload = buildBackupPayload({
    settings,
    shifts,
    customEquipment,
    walletCards,
    gearTracker,
  });
  return serializeBackupPayload(payload);
}

export async function importFullBackupJson(rawJson: string): Promise<number> {
  const currentSettings = await getSettings();
  const payload = decodeBackupPayload(rawJson);
  const models = payloadToAppModels(payload, currentSettings.themeMode);
  return replaceAllFromBackup(models);
}
