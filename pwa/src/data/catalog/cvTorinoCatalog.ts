export type VolontarioRoleCode = 'AGGREGATO' | 'TPP' | 'MILITE' | 'AUTISTA';

export interface VolontarioRoleInfo {
  code: VolontarioRoleCode;
  label: string;
  shortLabel: string;
  subtitle: string;
}

export const VOLONTARIO_ROLES: readonly VolontarioRoleInfo[] = [
  {
    code: 'AGGREGATO',
    label: 'Aggregato',
    shortLabel: 'Aggregato',
    subtitle: 'Osservatore / aiutante',
  },
  {
    code: 'TPP',
    label: 'TPP — Tirocinio Pratico Protetto',
    shortLabel: 'TPP',
    subtitle: '100 ore post-esame teorico',
  },
  {
    code: 'MILITE',
    label: 'Milite Soccorritore',
    shortLabel: 'Milite',
    subtitle: 'Soccorritore 118 effettivo',
  },
  {
    code: 'AUTISTA',
    label: 'Autista Soccorritore',
    shortLabel: 'Autista',
    subtitle: 'Abilitazione guida mezzi 118',
  },
];

export function volontarioRoleFromCode(code: string | null | undefined): VolontarioRoleInfo {
  const trimmed = code?.trim() ?? '';
  if (trimmed === 'AGGREGATO' || trimmed === 'Tirocinante') {
    return VOLONTARIO_ROLES[0];
  }
  if (trimmed === 'TPP') {
    return VOLONTARIO_ROLES[1];
  }
  if (trimmed === 'AUTISTA' || trimmed === 'Autista') {
    return VOLONTARIO_ROLES[3];
  }
  if (trimmed === 'MILITE' || trimmed === 'Soccorritore' || trimmed === 'Capo Squadra') {
    return VOLONTARIO_ROLES[2];
  }
  return VOLONTARIO_ROLES[2];
}

export type VehicleType = 'MSB' | 'MSA1' | 'MSA2' | 'SECONDARI' | 'ASSISTENZA';

export interface VehicleTypeInfo {
  code: VehicleType;
  label: string;
  radioName: string;
  shortLabel: string;
}

export const VEHICLE_TYPES: Record<VehicleType, VehicleTypeInfo> = {
  MSB: {
    code: 'MSB',
    label: 'Base (MSB)',
    radioName: 'MSB',
    shortLabel: 'MSB',
  },
  MSA1: {
    code: 'MSA1',
    label: 'Avanzata MSA1 (India)',
    radioName: 'India',
    shortLabel: 'MSA1',
  },
  MSA2: {
    code: 'MSA2',
    label: 'Avanzata MSA2 (Tango)',
    radioName: 'Tango',
    shortLabel: 'MSA2',
  },
  SECONDARI: {
    code: 'SECONDARI',
    label: 'Secondari (Trasporti)',
    radioName: 'Secondari',
    shortLabel: 'Secondari',
  },
  ASSISTENZA: {
    code: 'ASSISTENZA',
    label: 'Assistenza sanitaria',
    radioName: 'Assistenza',
    shortLabel: 'Assistenza',
  },
};

export interface StationPreset {
  code: string;
  vehicleType: VehicleType;
  location: string;
  notes: string;
}

export type EquipmentCategoryCode =
  | 'BASE_TRASPORTO'
  | 'BASE_VIE_AEREE'
  | 'AVANZATA'
  | 'ALTRO';

export const EQUIPMENT_CATEGORY_LABELS: Record<EquipmentCategoryCode, string> = {
  BASE_TRASPORTO: 'Base — Immobilizzazione e Trasporto',
  BASE_VIE_AEREE: 'Base — Vie Aeree, O2 e DAE',
  AVANZATA: 'Avanzata (MSA1 / MSA2)',
  ALTRO: 'Personalizzati',
};

export interface EquipmentPreset {
  id: string;
  name: string;
  category: EquipmentCategoryCode;
  isAdvanced: boolean;
}

export const STATIONS_CATALOG: readonly StationPreset[] = [
  { code: '003', vehicleType: 'MSA1', location: 'Sede CV TO', notes: 'H24' },
  { code: '007', vehicleType: 'MSA2', location: 'Sede CV TO', notes: 'H24' },
  { code: '011', vehicleType: 'MSA2', location: 'Sede CV TO', notes: 'H24' },
  { code: '055', vehicleType: 'MSA2', location: 'CTO', notes: 'H24 (distaccata)' },
  { code: '360', vehicleType: 'MSB', location: 'Sede CV TO', notes: 'Estemporanea' },
  { code: '400', vehicleType: 'MSB', location: 'Sede CV TO', notes: 'H24' },
  { code: '410', vehicleType: 'MSB', location: 'Sede CV TO', notes: 'H24' },
  { code: '430', vehicleType: 'MSB', location: 'Sede CV TO', notes: 'H24' },
  {
    code: 'Secondari',
    vehicleType: 'SECONDARI',
    location: 'Trasporti interospedalieri',
    notes: 'Ospedale ↔ Ospedale',
  },
];

export const EQUIPMENT_CATALOG: readonly EquipmentPreset[] = [
  // Base — Immobilizzazione e trasporto
  {
    id: 'telo_portaferiti',
    name: 'Telo portaferiti a 6 maniglie (coltrino)',
    category: 'BASE_TRASPORTO',
    isAdvanced: false,
  },
  {
    id: 'barella_cinghie',
    name: 'Barella',
    category: 'BASE_TRASPORTO',
    isAdvanced: false,
  },
  {
    id: 'barella_cucchiaio',
    name: 'Barella atraumatica a cucchiaio (3 cinghie)',
    category: 'BASE_TRASPORTO',
    isAdvanced: false,
  },
  {
    id: 'sedia_portantina',
    name: 'Sedia portantina pieghevole',
    category: 'BASE_TRASPORTO',
    isAdvanced: false,
  },
  {
    id: 'tavola_spinale',
    name: 'Tavola spinale (ragno, fermacapo e fionde)',
    category: 'BASE_TRASPORTO',
    isAdvanced: false,
  },
  {
    id: 'ked',
    name: 'Estricatore per traumatizzati (KED)',
    category: 'BASE_TRASPORTO',
    isAdvanced: false,
  },
  {
    id: 'collari_cervicali',
    name: 'Set collari cervicali',
    category: 'BASE_TRASPORTO',
    isAdvanced: false,
  },
  {
    id: 'steccobende',
    name: 'Steccobende a depressione',
    category: 'BASE_TRASPORTO',
    isAdvanced: false,
  },
  {
    id: 'pedimate',
    name: 'Pedimate',
    category: 'BASE_TRASPORTO',
    isAdvanced: false,
  },

  // Base — Vie Aeree, O2 e DAE
  {
    id: 'ossigeno_o2',
    name: 'Ossigeno (bombole fisse / portatili)',
    category: 'BASE_VIE_AEREE',
    isAdvanced: false,
  },
  {
    id: 'aspiratore',
    name: 'Aspiratore portatile a batteria',
    category: 'BASE_VIE_AEREE',
    isAdvanced: false,
  },
  {
    id: 'ambu',
    name: 'Ambu',
    category: 'BASE_VIE_AEREE',
    isAdvanced: false,
  },
  {
    id: 'dae',
    name: 'DAE (Defibrillatore Semiautomatico)',
    category: 'BASE_VIE_AEREE',
    isAdvanced: false,
  },

  // Avanzata (MSA1 / MSA2) — solo azioni di competenza del soccorritore
  {
    id: 'lp15_base',
    name: 'Monitoraggio base LP15',
    category: 'AVANZATA',
    isAdvanced: true,
  },
  {
    id: 'lp15_12dev',
    name: 'Monitoraggio 12 derivazioni LP15',
    category: 'AVANZATA',
    isAdvanced: true,
  },
  {
    id: 'deflussaggio',
    name: 'Deflussaggio',
    category: 'AVANZATA',
    isAdvanced: true,
  },
  {
    id: 'lucas3',
    name: 'Lucas',
    category: 'AVANZATA',
    isAdvanced: true,
  },
  {
    id: 'controllo_glicemia',
    name: 'Controllo glicemia',
    category: 'AVANZATA',
    isAdvanced: true,
  },
];

const LEGACY_EQUIPMENT_NAMES: Record<string, string> = {
  lp15_ecg12: 'Monitoraggio 12 derivazioni LP15',
  accessi_venosi: 'Deflussaggio',
  cpap_ventilatore: 'CPAP / Ventilatore',
  set_intubazione: 'Set intubazione',
  'LUCAS 3': 'Lucas',
  'Barella con cinghie di sicurezza': 'Barella',
};

const LEGACY_ADVANCED_KEYS = new Set<string>([
  'lp15_ecg12',
  'accessi_venosi',
  'cpap_ventilatore',
  'set_intubazione',
  'Monitoraggio base LP15',
  'Monitoraggio 12 derivazioni LP15',
  'Deflussaggio',
  'Lucas',
  'LUCAS 3',
  'Controllo glicemia',
]);

export const ASSISTENZA_STATIONS: readonly string[] = ['MSA', 'MSB', 'PMA', 'SAP'];

const stationsByCode = new Map<string, StationPreset>(
  STATIONS_CATALOG.map((s) => [s.code.toUpperCase(), s])
);
const equipmentById = new Map<string, EquipmentPreset>(
  EQUIPMENT_CATALOG.map((e) => [e.id, e])
);
const equipmentByName = new Map<string, EquipmentPreset>(
  EQUIPMENT_CATALOG.map((e) => [e.name, e])
);

export function findStation(code: string): StationPreset | undefined {
  return stationsByCode.get(code.trim().toUpperCase());
}

export function equipmentNameForKey(key: string): string {
  const preset = equipmentById.get(key) ?? equipmentByName.get(key);
  if (preset) return preset.name;
  return Object.hasOwn(LEGACY_EQUIPMENT_NAMES, key) ? LEGACY_EQUIPMENT_NAMES[key] : key;
}

export function isAdvancedEquipmentKey(
  key: string,
  customAdvancedNames: ReadonlySet<string> = new Set()
): boolean {
  const preset = equipmentById.get(key) ?? equipmentByName.get(key);
  if (preset) return preset.isAdvanced;
  if (LEGACY_ADVANCED_KEYS.has(key)) return true;
  return customAdvancedNames.has(key);
}
