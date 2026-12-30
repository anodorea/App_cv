import { minusMonthsPlusOneDay, minusYearsPlusOneDay, type HmTime, type IsoDate } from './schedule/dateUtils.ts';
import { volontarioRoleFromCode, type VehicleType } from './catalog/cvTorinoCatalog.ts';
import type { TppEvaluation } from './tpp/tppEvaluation.ts';

export const SECONDARY_TRIP_SEVERITY = 'SECONDARIO';

export type ShiftStatusCode = 'PROGRAMMATA' | 'COMPLETATA' | 'SALTATA';

export const SHIFT_STATUS_OPTIONS: ReadonlyArray<{ code: ShiftStatusCode; label: string }> = [
  { code: 'PROGRAMMATA', label: 'Programmata' },
  { code: 'COMPLETATA', label: 'Completata' },
  { code: 'SALTATA', label: 'Assente / Saltata' },
];

export function shiftStatusFromCode(code: string | null | undefined): ShiftStatusCode {
  if (code === 'COMPLETATA') return 'COMPLETATA';
  if (code === 'SALTATA') return 'SALTATA';
  return 'PROGRAMMATA';
}

export function shiftStatusLabel(code: string | null | undefined): string {
  const norm = shiftStatusFromCode(code);
  return SHIFT_STATUS_OPTIONS.find((s) => s.code === norm)?.label ?? 'Programmata';
}

export type ServiceBucket = 'BASE' | 'AVANZATA' | 'SECONDARI' | 'ASSISTENZA';

export type ShiftGridCategory =
  | 'EMPTY'
  | 'GRAY_UNASSIGNED_OR_ABSENT'
  | 'BASE_BLUE'
  | 'AVANZATA_RED'
  | 'SECONDARI_GREEN'
  | 'ASSISTENZA_VIOLET';

export type WalletCategoryCode =
  | 'TESSERA_SOCCORRITORE'
  | 'AUTORIZZAZIONE_AED'
  | 'BLSD'
  | 'LUCAS'
  | 'PHTLS_FR'
  | 'CERTIFICAZIONE'
  | 'PATENTE'
  | 'ALTRO';

export const WALLET_CATEGORIES: ReadonlyArray<{ code: WalletCategoryCode; label: string }> = [
  { code: 'TESSERA_SOCCORRITORE', label: 'Socio Volontario / Soccorritore' },
  { code: 'AUTORIZZAZIONE_AED', label: 'Autorizzazione AED / DAE' },
  { code: 'BLSD', label: 'Brevetto BLSD' },
  { code: 'LUCAS', label: 'Brevetto LUCAS' },
  { code: 'PHTLS_FR', label: 'Brevetto PHTLS-FR' },
  { code: 'CERTIFICAZIONE', label: 'Certificazioni / Corsi' },
  { code: 'PATENTE', label: 'Patente / Abilitazione' },
  { code: 'ALTRO', label: 'Altro documento' },
];

export function walletCategoryFromCode(code: string | null | undefined): WalletCategoryCode {
  if (code === 'DAE_BLSD') return 'AUTORIZZAZIONE_AED';
  const match = WALLET_CATEGORIES.find((c) => c.code === code);
  return match ? match.code : 'ALTRO';
}

export function walletCategoryLabel(code: string | null | undefined): string {
  const norm = walletCategoryFromCode(code);
  return WALLET_CATEGORIES.find((c) => c.code === norm)?.label ?? 'Altro documento';
}

export type AppThemeMode = 'SYSTEM' | 'LIGHT' | 'DARK';

export const THEME_MODE_LABELS: Record<AppThemeMode, string> = {
  SYSTEM: 'Sistema',
  LIGHT: 'Chiaro',
  DARK: 'Scuro',
};

export function appThemeModeFromCode(code: string | null | undefined): AppThemeMode {
  if (code === 'SYSTEM') return 'SYSTEM';
  if (code === 'LIGHT') return 'LIGHT';
  return 'DARK';
}

export type StatsPeriod = 'TOTAL' | 'YEAR' | 'MONTH';

export const STATS_PERIOD_LABELS: Record<StatsPeriod, string> = {
  TOTAL: 'Totale',
  YEAR: 'Anno',
  MONTH: 'Mese',
};

export type HomeSummaryPeriod = 'TOTAL' | 'LAST_YEAR' | 'LAST_MONTH';

export const HOME_SUMMARY_PERIOD_OPTIONS: ReadonlyArray<{
  code: HomeSummaryPeriod;
  label: string;
}> = [
  { code: 'TOTAL', label: 'Totale' },
  { code: 'LAST_YEAR', label: 'Ultimo anno' },
  { code: 'LAST_MONTH', label: 'Ultimo mese' },
];

export function homeSummaryPeriodFromCode(code: string | null | undefined): HomeSummaryPeriod {
  if (code === 'LAST_YEAR') return 'LAST_YEAR';
  if (code === 'LAST_MONTH') return 'LAST_MONTH';
  return 'TOTAL';
}

export function homeSummaryStartDate(period: HomeSummaryPeriod, todayIso: IsoDate): IsoDate | null {
  if (period === 'TOTAL') return null;
  if (period === 'LAST_YEAR') return minusYearsPlusOneDay(todayIso, 1);
  return minusMonthsPlusOneDay(todayIso, 1);
}

export type ShiftKindCode =
  | 'NOTTURNA'
  | 'FESTIVA_DIURNA'
  | 'DIURNA_SABATO'
  | 'SUPPORTO'
  | 'ASSISTENZA';

export interface ShiftEntity {
  id?: number;
  dateIso: IsoDate;
  kind: string;
  startTime: HmTime;
  endTime: HmTime;
  role: string;
  status: string;
  supportSquad: string;
  notes: string;
  tppEvaluation?: TppEvaluation | null;
  // solo locale, esclusa dal backup
  tppSheetPhotoDataUrl?: string;
}

export interface ShiftStationEntity {
  id?: number;
  shiftId: number;
  stationCode: string;
  vehicleType: VehicleType | string;
  location: string;
  startTime: string;
  endTime: string;
  checklistDone: boolean;
  sortOrder: number;
}

export interface InterventionEntity {
  id?: number;
  shiftId: number;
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

export interface CustomEquipmentEntity {
  id?: number;
  name: string;
  isAdvanced: boolean;
}

export interface WalletCardEntity {
  id?: number;
  title: string;
  category: string;
  holderName: string;
  cardNumber: string;
  issuer: string;
  issueDateIso: string;
  expiryDateIso: string;
  notes: string;
  accentColorHex: string;
  // solo locale, esclusa dal backup
  photoDataUrl?: string;
}

export interface ShiftWithDetails {
  shift: ShiftEntity;
  stations: ShiftStationEntity[];
  interventions: InterventionEntity[];
}

export function isSecondaryTrip(iv: InterventionEntity): boolean {
  return iv.severity === SECONDARY_TRIP_SEVERITY;
}

export function getOrderedStations(bundle: ShiftWithDetails): ShiftStationEntity[] {
  if (bundle.stations.length <= 1) return bundle.stations;
  return [...bundle.stations].sort((a, b) => {
    const orderDiff = (a.sortOrder ?? 0) - (b.sortOrder ?? 0);
    if (orderDiff !== 0) return orderDiff;
    return (a.id ?? 0) - (b.id ?? 0);
  });
}

export function getOrderedInterventions(bundle: ShiftWithDetails): InterventionEntity[] {
  if (bundle.interventions.length <= 1) return bundle.interventions;
  return [...bundle.interventions].sort((a, b) => (a.id ?? 0) - (b.id ?? 0));
}

export function isAssistenzaShift(bundle: ShiftWithDetails): boolean {
  return bundle.shift.kind === 'ASSISTENZA';
}

export function isTppShift(bundle: ShiftWithDetails): boolean {
  return !isAssistenzaShift(bundle) && volontarioRoleFromCode(bundle.shift.role).code === 'TPP';
}

export function getEventName(bundle: ShiftWithDetails): string {
  return isAssistenzaShift(bundle) ? bundle.shift.supportSquad : '';
}

export function getEventLocation(bundle: ShiftWithDetails): string {
  if (!isAssistenzaShift(bundle)) return '';
  const raw = (getOrderedStations(bundle)[0]?.location ?? '').trim();
  if (!raw || raw === 'Evento' || raw === getEventName(bundle).trim()) return '';
  return raw;
}

export function getServiceBuckets(bundle: ShiftWithDetails): ServiceBucket[] {
  if (bundle.shift.status === 'SALTATA') return [];
  if (isAssistenzaShift(bundle)) return ['ASSISTENZA'];
  if (bundle.stations.length === 0) return [];

  let hasBase = false;
  let hasAvanzata = false;
  let hasSecondari = false;
  for (const st of bundle.stations) {
    if (st.vehicleType === 'MSB') hasBase = true;
    else if (st.vehicleType === 'MSA1' || st.vehicleType === 'MSA2') hasAvanzata = true;
    else if (st.vehicleType === 'SECONDARI') hasSecondari = true;
  }
  const result: ServiceBucket[] = [];
  if (hasBase) result.push('BASE');
  if (hasAvanzata) result.push('AVANZATA');
  if (hasSecondari) result.push('SECONDARI');
  return result;
}

export function isOnlySecondari(bundle: ShiftWithDetails): boolean {
  const buckets = getServiceBuckets(bundle);
  return buckets.length === 1 && buckets[0] === 'SECONDARI';
}

export function getPrimaryStatBucket(bundle: ShiftWithDetails): ServiceBucket | null {
  if (isAssistenzaShift(bundle)) return null;
  const buckets = getServiceBuckets(bundle);
  if (buckets.includes('AVANZATA')) return 'AVANZATA';
  if (buckets.includes('BASE')) return 'BASE';
  if (buckets.includes('SECONDARI')) return 'SECONDARI';
  return null;
}

export function getGridCategory(bundle: ShiftWithDetails): ShiftGridCategory {
  const buckets = getServiceBuckets(bundle);
  if (buckets.length === 0) return 'GRAY_UNASSIGNED_OR_ABSENT';
  if (buckets.includes('AVANZATA')) return 'AVANZATA_RED';
  if (buckets.includes('BASE')) return 'BASE_BLUE';
  if (buckets.includes('SECONDARI')) return 'SECONDARI_GREEN';
  if (buckets.includes('ASSISTENZA')) return 'ASSISTENZA_VIOLET';
  return 'GRAY_UNASSIGNED_OR_ABSENT';
}

export function hasAdvancedVehicle(bundle: ShiftWithDetails): boolean {
  return bundle.stations.some(
    (s) => s.vehicleType === 'MSA1' || s.vehicleType === 'MSA2'
  );
}

export function hasSecondariStation(bundle: ShiftWithDetails): boolean {
  return getServiceBuckets(bundle).includes('SECONDARI');
}

export function getEmergencyInterventions(bundle: ShiftWithDetails): InterventionEntity[] {
  return getOrderedInterventions(bundle).filter((i) => !isSecondaryTrip(i));
}

export function getSecondaryTrips(bundle: ShiftWithDetails): InterventionEntity[] {
  return getOrderedInterventions(bundle).filter(isSecondaryTrip);
}

export function resolveDayServiceBuckets(dayShifts: ShiftWithDetails[]): ServiceBucket[] {
  const active = dayShifts.filter((d) => d.shift.status !== 'SALTATA');
  if (active.length === 0) return [];
  const set = new Set<ServiceBucket>();
  for (const s of active) {
    for (const b of getServiceBuckets(s)) set.add(b);
  }
  const ordered: ServiceBucket[] = [];
  if (set.has('AVANZATA')) ordered.push('AVANZATA');
  if (set.has('BASE')) ordered.push('BASE');
  if (set.has('SECONDARI')) ordered.push('SECONDARI');
  if (set.has('ASSISTENZA')) ordered.push('ASSISTENZA');
  return ordered;
}

export interface AppSettings {
  anchorDateIso: IsoDate;
  showEarlyArrival: boolean;
  defaultRole: string;
  themeMode: AppThemeMode;
  userName: string;
  organizationName: string;
  squadNumber: number;
  onboardingCompleted: boolean;
  tutorialCompleted: boolean;
  preShiftNotifyEnabled: boolean;
  preShiftNotifyMinutes: number;
  tppExtraHours: number;
  tppStartDateIso: string;
  expiryNotifyEnabled: boolean;
  expiryNotifyDays: number;
  homeSummaryPeriod: HomeSummaryPeriod;
  // solo locale, esclusa dal backup
  profilePhotoDataUrl?: string;
}

export interface BackupReminderMeta {
  lastBackupAtIso: string;
  shiftsSinceLastBackup: number;
}

export interface TppProgressUi {
  completedMinutesFromShifts: number;
  countedShifts: number;
  extraHours: number;
  targetHours: number;
}

export interface NextShiftUi {
  dateIso: IsoDate;
  kind: ShiftKindCode;
  startTime: HmTime;
  endTime: HmTime;
  savedShift: ShiftWithDetails | null;
  isInProgress: boolean;
  remainingMinutes: number;
}

export interface NextAssistenzaUi {
  shiftId: number;
  dateIso: IsoDate;
  startTime: HmTime;
  endTime: HmTime;
  eventName: string;
  location: string;
  stationCode: string;
  isInProgress: boolean;
  remainingMinutes: number;
}

export interface UsageStatItem {
  label: string;
  count: number;
}

export interface ShiftInterventionsBar {
  dateIso: IsoDate;
  stationLabel: string;
  interventionCount: number;
  primaryBucket: ServiceBucket | null;
  secondaryBucket: ServiceBucket | null;
}

export interface DetailedStatsUi {
  totalActiveShifts: number;
  yearShifts: number;
  baseCount: number;
  avanzataCount: number;
  secondariCount: number;
  unassignedOrAbsentCount: number;
  totalInterventions: number;
  avgInterventionsPerShift: number;
  avgBaseInterventions: number;
  avgAvanzataInterventions: number;
  shiftBars: ShiftInterventionsBar[];
  callRosso: number;
  callGiallo: number;
  callVerde: number;
  callBianco: number;
  returnNero: number;
  returnRosso: number;
  returnGiallo: number;
  returnVerde: number;
  returnBianco: number;
  baseEquipmentUsage: UsageStatItem[];
  advancedEquipmentUsage: UsageStatItem[];
  procedureUsage: UsageStatItem[];
  pathologyClassUsage: UsageStatItem[];
}
