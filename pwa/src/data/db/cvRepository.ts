import type { StationPreset, VehicleType } from '../catalog/cvTorinoCatalog.ts';
import { volontarioRoleFromCode, type VolontarioRoleCode } from '../catalog/cvTorinoCatalog.ts';
import {
  defaultGearState,
  deleteDpiItem,
  deleteGearChecklistItem,
  decrementDpiWash,
  incrementDpiWash,
  normalizeGearState,
  resetGearChecklist,
  saveDpiItem,
  saveGearChecklistItem,
  toggleDpiNeedsMaintenance,
  toggleGearChecklistItem,
  type GearTrackerState,
} from '../gear/gearTracker.ts';
import {
  appThemeModeFromCode,
  homeSummaryPeriodFromCode,
  SECONDARY_TRIP_SEVERITY,
  type AppSettings,
  type AppThemeMode,
  type BackupReminderMeta,
  type CustomEquipmentEntity,
  type HomeSummaryPeriod,
  type InterventionEntity,
  type ShiftEntity,
  type ShiftKindCode,
  type ShiftStationEntity,
  type ShiftWithDetails,
  type WalletCardEntity,
} from '../models.ts';
import { sanitizeTppEvaluation, type TppEvaluation } from '../tpp/tppEvaluation.ts';
import {
  formatHmTime,
  isValidIsoDate,
  parseHmTime,
  todayIsoDate,
  type HmTime,
  type IsoDate,
} from '../schedule/dateUtils.ts';
import { DEFAULT_PRE_SHIFT_MINUTES } from '../schedule/nextShiftResolver.ts';
import {
  anchorDateForSquad,
  DEFAULT_ANCHOR_DATE,
  DEFAULT_SQUAD_NUMBER,
  normalizeSquadNumber,
} from '../schedule/shiftScheduleEngine.ts';
import {
  DEFAULT_ORGANIZATION_NAME,
  normalizeOrgAccentKey,
  ORG_META_THEME_COLORS,
  resolveOrgAccent,
  type OrgAccentKey,
} from '../theme/orgTheme.ts';
import { db } from './cvDatabase.ts';

export const THEME_LOCAL_STORAGE_KEY = 'cv_diario_theme_mode';
export const ACCENT_LOCAL_STORAGE_KEY = 'cv_diario_accent';
export const DEFAULT_EXPIRY_LEAD_DAYS = 30;

export function defaultAppSettings(): AppSettings {
  return {
    anchorDateIso: DEFAULT_ANCHOR_DATE,
    showEarlyArrival: true,
    defaultRole: 'MILITE',
    themeMode: 'DARK',
    userName: '',
    organizationName: DEFAULT_ORGANIZATION_NAME,
    squadNumber: DEFAULT_SQUAD_NUMBER,
    onboardingCompleted: false,
    tutorialCompleted: false,
    preShiftNotifyEnabled: false,
    preShiftNotifyMinutes: DEFAULT_PRE_SHIFT_MINUTES,
    tppExtraHours: 0,
    tppStartDateIso: '',
    expiryNotifyEnabled: false,
    expiryNotifyDays: DEFAULT_EXPIRY_LEAD_DAYS,
    homeSummaryPeriod: 'TOTAL',
    profilePhotoDataUrl: '',
  };
}

export function defaultBackupReminderMeta(): BackupReminderMeta {
  return {
    lastBackupAtIso: '',
    shiftsSinceLastBackup: 0,
  };
}

export function applyAccentToDom(
  accent: OrgAccentKey,
  isDark?: boolean,
  persist: boolean = false
): void {
  try {
    const safeAccent = normalizeOrgAccentKey(accent);
    if (persist && typeof window !== 'undefined' && window.localStorage) {
      window.localStorage.setItem(ACCENT_LOCAL_STORAGE_KEY, safeAccent);
    }
    if (typeof document !== 'undefined') {
      document.documentElement.setAttribute('data-accent', safeAccent);
      const effectiveDark =
        isDark !== undefined
          ? isDark
          : document.documentElement.getAttribute('data-theme') !== 'light';
      const meta = document.getElementById('theme-color-meta');
      if (meta) {
        const pair = ORG_META_THEME_COLORS[safeAccent];
        meta.setAttribute('content', effectiveDark ? pair.dark : pair.light);
      }
    }
  } catch {
  }
}

export function syncThemeToLocalStorage(mode: AppThemeMode, organizationName?: string): void {
  try {
    if (typeof window !== 'undefined' && window.localStorage) {
      window.localStorage.setItem(THEME_LOCAL_STORAGE_KEY, mode);
    }
    if (typeof document !== 'undefined') {
      const isDark =
        mode === 'SYSTEM'
          ? window.matchMedia?.('(prefers-color-scheme: dark)').matches ?? true
          : mode !== 'LIGHT';
      document.documentElement.setAttribute('data-theme', isDark ? 'dark' : 'light');
      const currentAttr = document.documentElement.getAttribute('data-accent');
      const accent: OrgAccentKey =
        organizationName !== undefined
          ? resolveOrgAccent(organizationName)
          : normalizeOrgAccentKey(currentAttr);
      applyAccentToDom(accent, isDark, organizationName !== undefined);
    }
  } catch {
  }
}

export function normalizeSettings(raw: Partial<AppSettings> | null | undefined): AppSettings {
  const def = defaultAppSettings();
  if (!raw || typeof raw !== 'object') return def;

  const squadNumber = normalizeSquadNumber(
    typeof raw.squadNumber === 'number' ? raw.squadNumber : def.squadNumber
  );
  const anchorDateIso = anchorDateForSquad(squadNumber);
  const themeMode = appThemeModeFromCode(raw.themeMode);
  const homeSummaryPeriod = homeSummaryPeriodFromCode(raw.homeSummaryPeriod);
  const defaultRole = volontarioRoleFromCode(raw.defaultRole).code;
  const tppExtraHours =
    typeof raw.tppExtraHours === 'number' && Number.isFinite(raw.tppExtraHours)
      ? Math.min(200, Math.max(0, Math.trunc(raw.tppExtraHours)))
      : 0;
  const rawTppStart = typeof raw.tppStartDateIso === 'string' ? raw.tppStartDateIso.trim() : '';
  const tppStartDateIso = rawTppStart && isValidIsoDate(rawTppStart) ? rawTppStart : '';

  const rawOrg = typeof raw.organizationName === 'string' ? raw.organizationName.trim() : '';
  const organizationName = rawOrg || DEFAULT_ORGANIZATION_NAME;

  const onboardingCompleted = Boolean(raw.onboardingCompleted);
  const tutorialCompleted =
    typeof raw.tutorialCompleted === 'boolean' ? raw.tutorialCompleted : onboardingCompleted;

  return {
    anchorDateIso,
    showEarlyArrival: typeof raw.showEarlyArrival === 'boolean' ? raw.showEarlyArrival : true,
    defaultRole,
    themeMode,
    userName: typeof raw.userName === 'string' ? raw.userName.trim() : '',
    organizationName,
    squadNumber,
    onboardingCompleted,
    tutorialCompleted,
    preShiftNotifyEnabled: Boolean(raw.preShiftNotifyEnabled),
    preShiftNotifyMinutes:
      typeof raw.preShiftNotifyMinutes === 'number' && Number.isFinite(raw.preShiftNotifyMinutes)
        ? Math.min(720, Math.max(15, Math.trunc(raw.preShiftNotifyMinutes)))
        : DEFAULT_PRE_SHIFT_MINUTES,
    tppExtraHours,
    tppStartDateIso,
    expiryNotifyEnabled: Boolean(raw.expiryNotifyEnabled),
    expiryNotifyDays:
      typeof raw.expiryNotifyDays === 'number' && Number.isFinite(raw.expiryNotifyDays)
        ? Math.min(180, Math.max(1, Math.trunc(raw.expiryNotifyDays)))
        : DEFAULT_EXPIRY_LEAD_DAYS,
    homeSummaryPeriod,
    profilePhotoDataUrl:
      typeof raw.profilePhotoDataUrl === 'string' &&
      raw.profilePhotoDataUrl.startsWith('data:image/')
        ? raw.profilePhotoDataUrl
        : '',
  };
}

function normalizeHmOrKeep(hm: string): string {
  const tp = parseHmTime(hm);
  return tp ? formatHmTime(tp.hours, tp.minutes) : hm.trim();
}

export async function getSettings(): Promise<AppSettings> {
  const row = await db.meta.get('settings');
  return normalizeSettings((row?.value as Partial<AppSettings>) ?? null);
}

export async function saveSettings(next: AppSettings): Promise<AppSettings> {
  const normalized = normalizeSettings(next);
  await db.meta.put({ key: 'settings', value: normalized });
  syncThemeToLocalStorage(normalized.themeMode, normalized.organizationName);
  return normalized;
}

export async function patchSettings(partial: Partial<AppSettings>): Promise<AppSettings> {
  const normalized = await db.transaction('rw', db.meta, async () => {
    const current = await getSettings();
    const next = normalizeSettings({ ...current, ...partial });
    await db.meta.put({ key: 'settings', value: next });
    return next;
  });
  syncThemeToLocalStorage(normalized.themeMode, normalized.organizationName);
  return normalized;
}

export async function getGearTrackerState(): Promise<GearTrackerState> {
  const row = await db.meta.get('gearTracker');
  if (!row?.value) return defaultGearState();
  const normalized = normalizeGearState(row.value as Partial<GearTrackerState>);
  return normalized;
}

export async function saveGearTrackerState(state: GearTrackerState): Promise<GearTrackerState> {
  const normalized = normalizeGearState(state);
  await db.meta.put({ key: 'gearTracker', value: normalized });
  return normalized;
}

export async function updateGearState(
  transform: (current: GearTrackerState) => GearTrackerState
): Promise<GearTrackerState> {
  return db.transaction('rw', db.meta, async () => {
    const current = await getGearTrackerState();
    const normalized = normalizeGearState(transform(current));
    await db.meta.put({ key: 'gearTracker', value: normalized });
    return normalized;
  });
}

export async function getBackupReminderMeta(): Promise<BackupReminderMeta> {
  const row = await db.meta.get('backupReminder');
  const val = row?.value as Partial<BackupReminderMeta> | undefined;
  if (!val || typeof val !== 'object') return defaultBackupReminderMeta();
  return {
    lastBackupAtIso: typeof val.lastBackupAtIso === 'string' ? val.lastBackupAtIso : '',
    shiftsSinceLastBackup:
      typeof val.shiftsSinceLastBackup === 'number' && Number.isFinite(val.shiftsSinceLastBackup)
        ? Math.max(0, Math.trunc(val.shiftsSinceLastBackup))
        : 0,
  };
}

export async function markBackupCompletedNow(): Promise<void> {
  await db.meta.put({
    key: 'backupReminder',
    value: {
      lastBackupAtIso: new Date().toISOString(),
      shiftsSinceLastBackup: 0,
    } satisfies BackupReminderMeta,
  });
}

async function incrementBackupShiftCounterInTx(): Promise<void> {
  const current = await getBackupReminderMeta();
  await db.meta.put({
    key: 'backupReminder',
    value: {
      ...current,
      shiftsSinceLastBackup: current.shiftsSinceLastBackup + 1,
    } satisfies BackupReminderMeta,
  });
}

export async function getAllCustomEquipmentSorted(): Promise<CustomEquipmentEntity[]> {
  const list = await db.customEquipment.toArray();
  return list.sort((a, b) => a.name.localeCompare(b.name, 'it', { sensitivity: 'base' }));
}

export async function getAllWalletCardsSorted(): Promise<WalletCardEntity[]> {
  const list = await db.walletCards.toArray();
  return list.sort((a, b) => {
    const catCmp = a.category.localeCompare(b.category, 'it');
    if (catCmp !== 0) return catCmp;
    return a.title.localeCompare(b.title, 'it', { sensitivity: 'base' });
  });
}

export async function getAllShiftsWithDetails(): Promise<ShiftWithDetails[]> {
  const [shifts, stations, interventions] = await db.transaction(
    'r',
    [db.shifts, db.shiftStations, db.interventions],
    async () =>
      Promise.all([
        db.shifts.toArray(),
        db.shiftStations.toArray(),
        db.interventions.toArray(),
      ])
  );

  shifts.sort((a, b) => {
    const dc = b.dateIso.localeCompare(a.dateIso);
    if (dc !== 0) return dc;
    const tc = b.startTime.localeCompare(a.startTime);
    if (tc !== 0) return tc;
    return (b.id ?? 0) - (a.id ?? 0);
  });

  const stationsByShift = new Map<number, ShiftStationEntity[]>();
  for (const st of stations) {
    const arr = stationsByShift.get(st.shiftId);
    if (arr) arr.push(st);
    else stationsByShift.set(st.shiftId, [st]);
  }

  const interventionsByShift = new Map<number, InterventionEntity[]>();
  for (const iv of interventions) {
    const arr = interventionsByShift.get(iv.shiftId);
    if (arr) arr.push(iv);
    else interventionsByShift.set(iv.shiftId, [iv]);
  }

  return shifts.map((shift) => ({
    shift,
    stations: stationsByShift.get(shift.id ?? -1) ?? [],
    interventions: interventionsByShift.get(shift.id ?? -1) ?? [],
  }));
}

export async function getShiftsForBackup(): Promise<ShiftWithDetails[]> {
  const bundles = await getAllShiftsWithDetails();
  return bundles.sort((a, b) => {
    const dc = a.shift.dateIso.localeCompare(b.shift.dateIso);
    if (dc !== 0) return dc;
    return (a.shift.id ?? 0) - (b.shift.id ?? 0);
  });
}

export async function getShiftWithDetails(shiftId: number): Promise<ShiftWithDetails | null> {
  return db.transaction(
    'r',
    [db.shifts, db.shiftStations, db.interventions],
    async () => {
      const shift = await db.shifts.get(shiftId);
      if (!shift) return null;
      const [stations, interventions] = await Promise.all([
        db.shiftStations.where('shiftId').equals(shiftId).toArray(),
        db.interventions.where('shiftId').equals(shiftId).toArray(),
      ]);
      return { shift, stations, interventions };
    }
  );
}

export async function openOrCreateScheduledShift(params: {
  dateIso: IsoDate;
  kind: ShiftKindCode;
  startTime: HmTime;
  endTime: HmTime;
}): Promise<number> {
  return db.transaction('rw', [db.shifts, db.meta], async () => {
    const existing = await db.shifts
      .where('[dateIso+kind]')
      .equals([params.dateIso, params.kind])
      .first();
    if (existing?.id !== undefined) return existing.id;

    const settings = await getSettings();
    const today = todayIsoDate();
    const initialStatus =
      params.dateIso < today && params.kind !== 'ASSISTENZA'
        ? 'SALTATA'
        : params.dateIso < today
          ? 'COMPLETATA'
          : 'PROGRAMMATA';

    const id = await db.shifts.add({
      dateIso: params.dateIso,
      kind: params.kind,
      startTime: normalizeHmOrKeep(params.startTime),
      endTime: normalizeHmOrKeep(params.endTime),
      role: settings.defaultRole,
      status: initialStatus,
      supportSquad: '',
      notes: '',
    });
    await incrementBackupShiftCounterInTx();
    return id;
  });
}

export async function createShift(params: {
  dateIso: IsoDate;
  kind: ShiftKindCode;
  startTime: HmTime;
  endTime: HmTime;
  supportSquad?: string;
}): Promise<number> {
  return db.transaction('rw', [db.shifts, db.meta], async () => {
    const settings = await getSettings();
    const today = todayIsoDate();
    const initialStatus =
      params.dateIso < today && params.kind !== 'ASSISTENZA'
        ? 'SALTATA'
        : params.dateIso < today
          ? 'COMPLETATA'
          : 'PROGRAMMATA';

    const id = await db.shifts.add({
      dateIso: params.dateIso,
      kind: params.kind,
      startTime: normalizeHmOrKeep(params.startTime),
      endTime: normalizeHmOrKeep(params.endTime),
      role: settings.defaultRole,
      status: initialStatus,
      supportSquad: (params.supportSquad ?? '').trim(),
      notes: '',
    });
    await incrementBackupShiftCounterInTx();
    return id;
  });
}

export async function updateShift(shift: ShiftEntity): Promise<void> {
  if (shift.id === undefined) return;
  const current = await db.shifts.get(shift.id);
  await db.shifts.put({
    ...shift,
    startTime: normalizeHmOrKeep(shift.startTime),
    endTime: normalizeHmOrKeep(shift.endTime),
    tppEvaluation:
      shift.tppEvaluation !== undefined ? shift.tppEvaluation : (current?.tppEvaluation ?? null),
    tppSheetPhotoDataUrl:
      shift.tppSheetPhotoDataUrl !== undefined
        ? shift.tppSheetPhotoDataUrl
        : current?.tppSheetPhotoDataUrl,
  });
}

export async function saveShiftTppEvaluation(
  shiftId: number,
  evaluation: TppEvaluation | null,
  photoDataUrl?: string | null
): Promise<void> {
  await db.transaction('rw', db.shifts, async () => {
    const existing = await db.shifts.get(shiftId);
    if (!existing) return;
    const cleanEval = sanitizeTppEvaluation(evaluation);
    const nextPhoto =
      photoDataUrl === undefined
        ? existing.tppSheetPhotoDataUrl
        : photoDataUrl || undefined;
    await db.shifts.put({
      ...existing,
      tppEvaluation: cleanEval,
      tppSheetPhotoDataUrl: nextPhoto,
    });
  });
}

export async function createAssistenza(params: {
  dateIso: IsoDate;
  eventName: string;
  location?: string;
  postazione: string;
  startTime: HmTime;
  endTime: HmTime;
}): Promise<number> {
  const today = todayIsoDate();
  const cleanEvent = params.eventName.trim();
  const cleanLocation = (params.location ?? '').trim();
  const cleanStation = params.postazione.trim() || 'MSB';
  const initialStatus = params.dateIso < today ? 'COMPLETATA' : 'PROGRAMMATA';

  return db.transaction('rw', [db.shifts, db.shiftStations, db.meta], async () => {
    const settings = await getSettings();
    const id = await db.shifts.add({
      dateIso: params.dateIso,
      kind: 'ASSISTENZA',
      startTime: normalizeHmOrKeep(params.startTime),
      endTime: normalizeHmOrKeep(params.endTime),
      role: settings.defaultRole,
      status: initialStatus,
      supportSquad: cleanEvent,
      notes: '',
    });
    await db.shiftStations.add({
      shiftId: id,
      stationCode: cleanStation,
      vehicleType: 'ASSISTENZA',
      location: cleanLocation,
      startTime: '',
      endTime: '',
      checklistDone: false,
      sortOrder: 0,
    });
    await incrementBackupShiftCounterInTx();
    return id;
  });
}

export async function updateAssistenzaStation(params: {
  shift: ShiftEntity;
  existingStation: ShiftStationEntity | null;
  postazione: string;
  eventName: string;
  location?: string;
}): Promise<void> {
  if (params.shift.id === undefined) return;
  const shiftId = params.shift.id;
  const cleanEvent = params.eventName.trim();
  const cleanLocation = (params.location ?? '').trim();
  const cleanStation = params.postazione.trim() || 'MSB';

  await db.transaction('rw', db.shifts, db.shiftStations, async () => {
    await db.shifts.put({
      ...params.shift,
      startTime: normalizeHmOrKeep(params.shift.startTime),
      endTime: normalizeHmOrKeep(params.shift.endTime),
      supportSquad: cleanEvent,
    });
    if (params.existingStation?.id !== undefined) {
      await db.shiftStations.put({
        ...params.existingStation,
        stationCode: cleanStation,
        vehicleType: 'ASSISTENZA',
        location: cleanLocation,
      });
    } else {
      await db.shiftStations.add({
        shiftId,
        stationCode: cleanStation,
        vehicleType: 'ASSISTENZA',
        location: cleanLocation,
        startTime: '',
        endTime: '',
        checklistDone: false,
        sortOrder: 0,
      });
    }
  });
}

export async function deleteShift(shiftId: number): Promise<void> {
  await db.transaction('rw', db.shifts, db.shiftStations, db.interventions, async () => {
    await db.shiftStations.where('shiftId').equals(shiftId).delete();
    await db.interventions.where('shiftId').equals(shiftId).delete();
    await db.shifts.delete(shiftId);
  });
}

export async function markScheduledNightSkipped(params: {
  dateIso: IsoDate;
  kind: ShiftKindCode;
  startTime: HmTime;
  endTime: HmTime;
}): Promise<void> {
  await db.transaction('rw', [db.shifts, db.meta], async () => {
    const existing = await db.shifts
      .where('[dateIso+kind]')
      .equals([params.dateIso, params.kind])
      .first();
    if (existing) {
      await db.shifts.put({ ...existing, status: 'SALTATA' });
    } else {
      const settings = await getSettings();
      await db.shifts.add({
        dateIso: params.dateIso,
        kind: params.kind,
        startTime: normalizeHmOrKeep(params.startTime),
        endTime: normalizeHmOrKeep(params.endTime),
        role: settings.defaultRole,
        status: 'SALTATA',
        supportSquad: '',
        notes: '',
      });
    }
  });
}

export async function clearSkippedShift(shift: ShiftEntity, hasDetails: boolean): Promise<void> {
  if (shift.id === undefined) return;
  if (!hasDetails) {
    await deleteShift(shift.id);
  } else {
    const today = todayIsoDate();
    const restoredStatus = shift.dateIso < today ? 'COMPLETATA' : 'PROGRAMMATA';
    await db.shifts.put({ ...shift, status: restoredStatus });
  }
}

export async function addPresetStation(params: {
  shiftId: number;
  preset: StationPreset;
  startTime: string;
  endTime: string;
  checklistDone: boolean;
}): Promise<void> {
  return addCustomStation({
    shiftId: params.shiftId,
    stationCode: params.preset.code,
    vehicleType: params.preset.vehicleType,
    location: params.preset.location,
    startTime: params.startTime,
    endTime: params.endTime,
    checklistDone: params.checklistDone,
  });
}

async function addCustomStation(params: {
  shiftId: number;
  stationCode: string;
  vehicleType: VehicleType;
  location: string;
  startTime: string;
  endTime: string;
  checklistDone: boolean;
}): Promise<void> {
  const cleanCode = params.stationCode.trim();
  if (!cleanCode) return;

  await db.transaction('rw', db.shifts, db.shiftStations, async () => {
    const shift = await db.shifts.get(params.shiftId);
    if (!shift) return;

    const existingStations = await db.shiftStations.where('shiftId').equals(params.shiftId).toArray();
    const duplicate = existingStations.some(
      (s) => s.stationCode.trim().toUpperCase() === cleanCode.toUpperCase()
    );
    if (duplicate) return;

    const maxOrder = existingStations.reduce((max, s) => Math.max(max, s.sortOrder), -1);
    await db.shiftStations.add({
      shiftId: params.shiftId,
      stationCode: cleanCode,
      vehicleType: params.vehicleType,
      location: params.location.trim(),
      startTime: params.startTime.trim(),
      endTime: params.endTime.trim(),
      checklistDone: params.checklistDone,
      sortOrder: maxOrder + 1,
    });

    const today = todayIsoDate();
    if (shift.kind !== 'ASSISTENZA') {
      if (shift.dateIso < today && shift.status !== 'COMPLETATA') {
        await db.shifts.put({ ...shift, status: 'COMPLETATA' });
      } else if (shift.dateIso >= today && shift.status === 'SALTATA') {
        await db.shifts.put({ ...shift, status: 'PROGRAMMATA' });
      }
    }
  });
}

export async function toggleStationChecklist(station: ShiftStationEntity): Promise<void> {
  if (station.id === undefined) return;
  await db.shiftStations.put({ ...station, checklistDone: !station.checklistDone });
}

export async function deleteStation(station: ShiftStationEntity): Promise<void> {
  if (station.id === undefined) return;
  await db.transaction('rw', db.shifts, db.shiftStations, async () => {
    await db.shiftStations.delete(station.id!);
    const remaining = await db.shiftStations.where('shiftId').equals(station.shiftId).count();
    const shift = await db.shifts.get(station.shiftId);
    const today = todayIsoDate();
    if (
      shift &&
      shift.kind !== 'ASSISTENZA' &&
      shift.dateIso < today &&
      remaining === 0 &&
      shift.status !== 'SALTATA'
    ) {
      await db.shifts.put({ ...shift, status: 'SALTATA' });
    }
  });
}

export async function saveIntervention(intervention: InterventionEntity): Promise<number> {
  if (intervention.id !== undefined && intervention.id > 0) {
    await db.interventions.put(intervention);
    return intervention.id;
  }
  const { id: _ignore, ...withoutId } = intervention;
  return db.interventions.add(withoutId);
}

export async function deleteIntervention(id: number): Promise<void> {
  await db.interventions.delete(id);
}

export async function addSecondaryTrip(shiftId: number): Promise<number> {
  return db.interventions.add({
    shiftId,
    stationCode: 'Secondari',
    severity: SECONDARY_TRIP_SEVERITY,
    presumedClassCode: '',
    foundPathologyCode: '',
    dynamicsCsv: '',
    proceduresCsv: '',
    equipmentCsv: '',
    returnOutcome: '',
    locationCode: '',
    notes: '',
  });
}

export async function saveWalletCard(card: WalletCardEntity): Promise<number> {
  if (card.id !== undefined && card.id > 0) {
    await db.walletCards.put(card);
    return card.id;
  }
  const { id: _ignore, ...withoutId } = card;
  return db.walletCards.add(withoutId);
}

export async function deleteWalletCard(id: number): Promise<void> {
  await db.walletCards.delete(id);
}

export async function updateThemeMode(mode: AppThemeMode): Promise<AppSettings> {
  return patchSettings({ themeMode: mode });
}

export async function updateUserName(name: string): Promise<AppSettings> {
  return patchSettings({ userName: name.trim() });
}

export async function updateOrganizationName(name: string): Promise<AppSettings> {
  const clean = name.trim() || DEFAULT_ORGANIZATION_NAME;
  return patchSettings({ organizationName: clean });
}

export async function updateProfilePhotoDataUrl(dataUrl: string): Promise<AppSettings> {
  const clean = dataUrl.startsWith('data:image/') ? dataUrl : '';
  return patchSettings({ profilePhotoDataUrl: clean });
}

export async function updateSquadNumber(squad: number): Promise<AppSettings> {
  const normalized = normalizeSquadNumber(squad);
  return patchSettings({
    squadNumber: normalized,
    anchorDateIso: anchorDateForSquad(normalized),
  });
}

export async function updateHomeSummaryPeriod(period: HomeSummaryPeriod): Promise<AppSettings> {
  return patchSettings({ homeSummaryPeriod: period });
}

export async function updateUserRole(role: VolontarioRoleCode): Promise<AppSettings> {
  return patchSettings({ defaultRole: role });
}

export async function updateTppConfig(extraHours: number, startDateIso: string): Promise<AppSettings> {
  return patchSettings({ tppExtraHours: extraHours, tppStartDateIso: startDateIso });
}

export async function completeOnboarding(
  userName: string,
  squadNumber: number,
  defaultRole: VolontarioRoleCode = 'MILITE',
  organizationName: string = DEFAULT_ORGANIZATION_NAME
): Promise<AppSettings> {
  const normalized = normalizeSquadNumber(squadNumber);
  const role = volontarioRoleFromCode(defaultRole).code;
  const cleanOrg = organizationName.trim() || DEFAULT_ORGANIZATION_NAME;
  return patchSettings({
    userName: userName.trim(),
    organizationName: cleanOrg,
    squadNumber: normalized,
    anchorDateIso: anchorDateForSquad(normalized),
    defaultRole: role,
    onboardingCompleted: true,
    tutorialCompleted: false,
  });
}

export async function completeTutorial(): Promise<AppSettings> {
  return patchSettings({ tutorialCompleted: true });
}

export const gearActions = {
  toggleChecklistItem: (id: string) =>
    updateGearState((s) => toggleGearChecklistItem(s, id)),
  resetChecklist: (markUsedForMaintenance: boolean = false) =>
    updateGearState((s) => resetGearChecklist(s, markUsedForMaintenance)),
  saveChecklistItem: (id: string | null, label: string, linkedDpiIds: string[]) =>
    updateGearState((s) => saveGearChecklistItem(s, id, label, linkedDpiIds)),
  deleteChecklistItem: (id: string) =>
    updateGearState((s) => deleteGearChecklistItem(s, id)),
  incrementDpiWash: (id: string) =>
    updateGearState((s) => incrementDpiWash(s, id)),
  decrementDpiWash: (id: string) =>
    updateGearState((s) => decrementDpiWash(s, id)),
  toggleDpiNeedsMaintenance: (id: string) =>
    updateGearState((s) => toggleDpiNeedsMaintenance(s, id)),
  saveDpiItem: (params: {
    id: string | null;
    name: string;
    maxWashes: number;
    washCount: number;
    maintenanceType: string;
    addToChecklist: boolean;
  }) => updateGearState((s) => saveDpiItem(s, params)),
  deleteDpiItem: (id: string) =>
    updateGearState((s) => deleteDpiItem(s, id)),
};

export async function replaceAllFromBackup(params: {
  shifts: ShiftWithDetails[];
  customEquipment: CustomEquipmentEntity[];
  walletCards: WalletCardEntity[];
  settings: AppSettings;
  gearTracker: GearTrackerState | null;
}): Promise<number> {
  const restoredSettings = await db.transaction(
    'rw',
    [
      db.shifts,
      db.shiftStations,
      db.interventions,
      db.customEquipment,
      db.walletCards,
      db.meta,
    ],
    async () => {
      await Promise.all([
        db.shifts.clear(),
        db.shiftStations.clear(),
        db.interventions.clear(),
        db.customEquipment.clear(),
        db.walletCards.clear(),
      ]);

      for (const eq of params.customEquipment) {
        await db.customEquipment.add({ name: eq.name, isAdvanced: eq.isAdvanced });
      }

      for (const card of params.walletCards) {
        const { id: _id, ...rest } = card;
        await db.walletCards.add(rest);
      }

      for (const bundle of params.shifts) {
        const { id: _sid, ...shiftRest } = bundle.shift;
        const newShiftId = await db.shifts.add(shiftRest);
        for (let idx = 0; idx < bundle.stations.length; idx++) {
          const st = bundle.stations[idx];
          await db.shiftStations.add({
            shiftId: newShiftId,
            stationCode: st.stationCode,
            vehicleType: st.vehicleType,
            location: st.location,
            startTime: st.startTime,
            endTime: st.endTime,
            checklistDone: st.checklistDone,
            sortOrder: idx,
          });
        }
        for (const iv of bundle.interventions) {
          await db.interventions.add({
            shiftId: newShiftId,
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
          });
        }
      }

      const normalizedSettings = normalizeSettings(params.settings);
      await db.meta.put({ key: 'settings', value: normalizedSettings });

      const normalizedGear = params.gearTracker
        ? normalizeGearState(params.gearTracker)
        : defaultGearState();
      await db.meta.put({ key: 'gearTracker', value: normalizedGear });

      await db.meta.put({
        key: 'backupReminder',
        value: {
          lastBackupAtIso: new Date().toISOString(),
          shiftsSinceLastBackup: 0,
        } satisfies BackupReminderMeta,
      });

      return normalizedSettings;
    }
  );

  syncThemeToLocalStorage(restoredSettings.themeMode, restoredSettings.organizationName);
  return params.shifts.length;
}
