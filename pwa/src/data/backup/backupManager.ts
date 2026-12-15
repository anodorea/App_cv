import { volontarioRoleFromCode } from '../catalog/cvTorinoCatalog.ts';
import { db } from '../db/cvDatabase.ts';
import {
  getGearTrackerState,
  getSettings,
  getShiftsForBackup,
  markBackupCompletedNow,
  replaceAllFromBackup,
} from '../db/cvRepository.ts';
import { normalizeGearState, type GearTrackerState } from '../gear/gearTracker.ts';
import {
  appThemeModeFromCode,
  getOrderedInterventions,
  getOrderedStations,
  homeSummaryPeriodFromCode,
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
  squadNumberForAnchor,
  normalizeSquadNumber,
} from '../schedule/shiftScheduleEngine.ts';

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

const MAX_BACKUP_JSON_CHARS = 25 * 1024 * 1024; // 25 MB safety guard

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
  const hasBackupMarker =
    Array.isArray(obj.shifts) ||
    (typeof obj.version === 'number' && Number.isFinite(obj.version) && obj.version >= 1) ||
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
    const rawStations = Array.isArray(s.stations) ? s.stations : [];
    const rawInterventions = Array.isArray(s.interventions) ? s.interventions : [];
    return {
      dateIso,
      kind: asString(s.kind, 'NOTTURNA'),
      startTime: normalizeHmOrDefault(s.startTime, '20:00'),
      endTime: normalizeHmOrDefault(s.endTime, '06:00'),
      role: asString(s.role, 'MILITE'),
      status: asString(s.status, 'PROGRAMMATA'),
      supportSquad: asString(s.supportSquad),
      notes: asString(s.notes),
      stations: rawStations.map((st, idx) => {
        if (!isPlainObject(st)) {
          throw new Error('Postazione guardia non valida nel file di backup.');
        }
        const stationCode = asString(st.stationCode).trim();
        const vehicleType = asString(st.vehicleType).trim();
        if (!stationCode || !vehicleType) {
          throw new Error('Dati postazione incompleti nel file di backup.');
        }
        return {
          stationCode,
          vehicleType,
          location: asString(st.location),
          startTime: asString(st.startTime),
          endTime: asString(st.endTime),
          checklistDone: asBoolean(st.checklistDone, false),
          sortOrder: asNumber(st.sortOrder, idx),
        };
      }),
      interventions: rawInterventions.map((iv) => {
        if (!isPlainObject(iv)) {
          throw new Error('Intervento non valido nel file di backup.');
        }
        return {
          stationCode: asString(iv.stationCode),
          severity: asString(iv.severity, 'Verde'),
          presumedClassCode: asString(iv.presumedClassCode),
          foundPathologyCode: asString(iv.foundPathologyCode),
          dynamicsCsv: asString(iv.dynamicsCsv),
          proceduresCsv: asString(iv.proceduresCsv),
          equipmentCsv: asString(iv.equipmentCsv),
          returnOutcome: asString(iv.returnOutcome),
          locationCode: asString(iv.locationCode),
          notes: asString(iv.notes),
        };
      }),
    };
  });

  const rawEquipment = Array.isArray(obj.customEquipment) ? obj.customEquipment : [];
  const customEquipment: CustomEquipmentBackup[] = rawEquipment.map((eq) => {
    if (!isPlainObject(eq)) {
      throw new Error('Presidio personalizzato non valido nel file di backup.');
    }
    const name = asString(eq.name).trim();
    if (!name) {
      throw new Error('Nome presidio mancante nel file di backup.');
    }
    return {
      name,
      isAdvanced: asBoolean(eq.isAdvanced, false),
    };
  });

  const rawCards = Array.isArray(obj.walletCards) ? obj.walletCards : [];
  const walletCards: WalletCardBackup[] = rawCards.map((c) => {
    if (!isPlainObject(c)) {
      throw new Error('Tessera non valida nel file di backup.');
    }
    const title = asString(c.title).trim();
    if (!title) {
      throw new Error('Titolo tessera mancante nel file di backup.');
    }
    return {
      title,
      category: asString(c.category, 'ALTRO'),
      holderName: asString(c.holderName),
      cardNumber: asString(c.cardNumber),
      issuer: asString(c.issuer),
      issueDateIso: asString(c.issueDateIso),
      expiryDateIso: asString(c.expiryDateIso),
      notes: asString(c.notes),
      accentColorHex: asString(c.accentColorHex),
    };
  });

  const rawGear = isPlainObject(obj.gearTracker)
    ? normalizeGearState(obj.gearTracker as Partial<GearTrackerState>)
    : null;

  return {
    version: asNumber(obj.version, 3),
    exportedAt: asString(obj.exportedAt),
    anchorDateIso: asString(obj.anchorDateIso),
    showEarlyArrival: asBoolean(obj.showEarlyArrival, true),
    defaultRole: asString(obj.defaultRole, 'MILITE'),
    userName: asString(obj.userName),
    squadNumber: asNumber(obj.squadNumber, 9),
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
    squadNumber: squad,
    onboardingCompleted: true,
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
  await markBackupCompletedNow();
  return serializeBackupPayload(payload);
}

export async function importFullBackupJson(rawJson: string): Promise<number> {
  const currentSettings = await getSettings();
  const payload = decodeBackupPayload(rawJson);
  const models = payloadToAppModels(payload, currentSettings.themeMode);
  return replaceAllFromBackup(models);
}
