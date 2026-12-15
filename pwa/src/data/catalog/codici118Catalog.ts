export type SeverityCode = 'Bianco' | 'Verde' | 'Giallo' | 'Rosso';

export const SEVERITY_CODES: readonly SeverityCode[] = ['Bianco', 'Verde', 'Giallo', 'Rosso'];

export function severityFromCode(value: string | null | undefined): SeverityCode {
  const low = value?.trim().toLowerCase();
  if (low === 'bianco') return 'Bianco';
  if (low === 'giallo') return 'Giallo';
  if (low === 'rosso') return 'Rosso';
  return 'Verde';
}

export type ReturnOutcomeCode = '' | 'Bianco' | 'Verde' | 'Giallo' | 'Rosso' | 'Nero';

export const RETURN_OUTCOME_OPTIONS: ReadonlyArray<{ code: ReturnOutcomeCode; label: string }> = [
  { code: '', label: 'Non specificato' },
  { code: 'Bianco', label: 'Bianco' },
  { code: 'Verde', label: 'Verde' },
  { code: 'Giallo', label: 'Giallo' },
  { code: 'Rosso', label: 'Rosso' },
  { code: 'Nero', label: 'Nero' },
];

export function returnOutcomeFromCode(value: string | null | undefined): ReturnOutcomeCode {
  const low = value?.trim().toLowerCase() ?? '';
  if (low === 'deceduto' || low === 'nero') return 'Nero';
  if (low === 'bianco') return 'Bianco';
  if (low === 'verde') return 'Verde';
  if (low === 'giallo') return 'Giallo';
  if (low === 'rosso') return 'Rosso';
  return '';
}

export type LocationCodeChar = 'S' | 'P' | 'Y' | 'K' | 'L' | 'Q' | 'Z';

export interface LocationCodeInfo {
  code: LocationCodeChar;
  phonetic: string;
  label: string;
}

export const LOCATION_CODES: readonly LocationCodeInfo[] = [
  { code: 'S', phonetic: 'Sierra', label: 'Strada' },
  { code: 'P', phonetic: 'Papa', label: 'Luogo / esercizio pubblico' },
  { code: 'Y', phonetic: 'Yankee', label: 'Impianto sportivo' },
  { code: 'K', phonetic: 'Kilo', label: 'Casa' },
  { code: 'L', phonetic: 'Lima', label: 'Lavoro' },
  { code: 'Q', phonetic: 'Quebec', label: 'Scuola' },
  { code: 'Z', phonetic: 'Zulu', label: 'Altro luogo' },
];

export function locationFromCode(value: string | null | undefined): LocationCodeInfo | undefined {
  const upper = value?.trim().toUpperCase();
  return LOCATION_CODES.find((l) => l.code === upper);
}

export interface PathologyClass {
  code: string;
  label: string;
}

export interface FoundPathology {
  code: string;
  classCode: string;
  label: string;
}

export interface DynamicCode {
  code: string;
  label: string;
}

export interface ProcedureCode {
  code: string;
  label: string;
  isAdvanced: boolean;
}

// A) Classe patologia PRESUNTA
export const PATHOLOGY_CLASSES: readonly PathologyClass[] = [
  { code: '01', label: 'Traumatica' },
  { code: '02', label: 'Cardiocircolatoria' },
  { code: '03', label: 'Respiratoria' },
  { code: '04', label: 'Neurologica' },
  { code: '05', label: 'Psichiatrica' },
  { code: '06', label: 'Neoplastica' },
  { code: '07', label: 'Intossicazione' },
  { code: '08', label: 'Metabolica' },
  { code: '09', label: 'Gastroenterologica' },
  { code: '10', label: 'Urologica' },
  { code: '11', label: 'Oculistica' },
  { code: '12', label: 'Otorinolaringoiatrica' },
  { code: '13', label: 'Dermatologica' },
  { code: '14', label: 'Ostetrico-ginecologica' },
  { code: '15', label: 'Infettiva' },
  { code: '19', label: 'Altra patologia' },
  { code: '20', label: 'Patologia non identificata' },
];

// B) Patologia RISCONTRATA (84 sottocategorie ufficiali)
export const FOUND_PATHOLOGIES: readonly FoundPathology[] = [
  // 01 Traumatica
  { code: '001', classCode: '01', label: 'addome' },
  { code: '002', classCode: '01', label: 'amputazione' },
  { code: '003', classCode: '01', label: 'arti' },
  { code: '004', classCode: '01', label: 'contusione' },
  { code: '005', classCode: '01', label: 'cranio' },
  { code: '006', classCode: '01', label: 'emorragia' },
  { code: '007', classCode: '01', label: 'ferita' },
  { code: '008', classCode: '01', label: 'folgorazione/elettrocuzione' },
  { code: '009', classCode: '01', label: 'frattura' },
  { code: '010', classCode: '01', label: 'frattura di femore' },
  { code: '011', classCode: '01', label: 'lesione agli occhi' },
  { code: '012', classCode: '01', label: 'lesione da freddo' },
  { code: '013', classCode: '01', label: 'politraumatismo' },
  { code: '014', classCode: '01', label: 'rachide' },
  { code: '015', classCode: '01', label: 'torace' },
  { code: '016', classCode: '01', label: 'ustione' },
  { code: '017', classCode: '01', label: 'altra traumatica' },

  // 02 Cardiocircolatoria
  { code: '021', classCode: '02', label: 'arresto cardiocircolatorio' },
  { code: '022', classCode: '02', label: 'cardiopalmo/aritmia' },
  { code: '023', classCode: '02', label: 'crisi ipertensiva' },
  { code: '024', classCode: '02', label: 'dolore toracico < 2 H' },
  { code: '024.1', classCode: '02', label: 'dolore toracico 2 - 12 H' },
  { code: '024.2', classCode: '02', label: 'dolore toracico 12 - 24 H' },
  { code: '024.3', classCode: '02', label: 'dolore toracico > 24 H' },
  { code: '025', classCode: '02', label: 'scompenso cardiocircolatorio' },
  { code: '026', classCode: '02', label: 'sindrome coronarica acuta < 2 H' },
  { code: '026.1', classCode: '02', label: 'sindrome coronarica acuta 2 - 12 H' },
  { code: '026.2', classCode: '02', label: 'sindrome coronarica acuta 12 - 24 H' },
  { code: '026.3', classCode: '02', label: 'sindrome coronarica acuta > 24 H' },
  { code: '027', classCode: '02', label: 'altra cardiocircolatoria' },

  // 03 Respiratoria
  { code: '031', classCode: '03', label: 'corpo estraneo' },
  { code: '032', classCode: '03', label: 'crisi asmatica' },
  { code: '033', classCode: '03', label: 'distress respiratorio' },
  { code: '034', classCode: '03', label: 'immersione/sommersione' },
  { code: '035', classCode: '03', label: 'insufficienza respiratoria cronica' },
  { code: '036', classCode: '03', label: 'altra respiratoria' },

  // 04 Neurologica
  { code: '041', classCode: '04', label: 'cefalea' },
  { code: '042', classCode: '04', label: 'coma' },
  { code: '043', classCode: '04', label: 'convulsioni' },
  { code: '044', classCode: '04', label: 'decadimento psichico' },
  { code: '045', classCode: '04', label: 'ictus < 3 H' },
  { code: '046', classCode: '04', label: 'ictus > 3 H' },
  { code: '047', classCode: '04', label: 'perdita di coscienza' },
  { code: '048', classCode: '04', label: 'altra neurologica' },

  // 05 Psichiatrica
  { code: '051', classCode: '05', label: 'agitazione psicomotoria' },
  { code: '052', classCode: '05', label: 'tentato suicidio' },
  { code: '053', classCode: '05', label: 'altra psichiatrica' },

  // 06 Neoplastica
  { code: '061', classCode: '06', label: 'neoplastica' },

  // 07 Intossicazione (Tossicologica)
  { code: '071', classCode: '07', label: 'alimenti' },
  { code: '072', classCode: '07', label: 'farmaci' },
  { code: '073', classCode: '07', label: 'intossicazione etilica' },
  { code: '074', classCode: '07', label: 'ossido di carbonio' },
  { code: '075', classCode: '07', label: 'overdose/stupefacenti' },
  { code: '076', classCode: '07', label: 'sostanze chimiche' },
  { code: '077', classCode: '07', label: 'altra intossicazione' },

  // 08 Metabolica
  { code: '081', classCode: '08', label: 'iperglicemia' },
  { code: '082', classCode: '08', label: 'ipoglicemia' },
  { code: '083', classCode: '08', label: 'altro' },

  // 09 Gastroenterologica
  { code: '091', classCode: '09', label: 'dolore addominale' },
  { code: '092', classCode: '09', label: 'emorragia digestiva' },
  { code: '093', classCode: '09', label: 'altro' },

  // 10 Urologica
  { code: '101', classCode: '10', label: 'colica renale' },
  { code: '102', classCode: '10', label: 'ritenzione urinaria' },
  { code: '103', classCode: '10', label: 'altro' },

  // 11 Oculistica
  { code: '111', classCode: '11', label: 'ferita penetrante occhio' },
  { code: '112', classCode: '11', label: 'altro' },

  // 12 Otorinolaringoiatrica
  { code: '121', classCode: '12', label: 'corpo estraneo' },
  { code: '122', classCode: '12', label: 'epistassi' },
  { code: '123', classCode: '12', label: 'altro' },

  // 13 Dermatologica
  { code: '131', classCode: '13', label: 'parassitosi' },
  { code: '132', classCode: '13', label: 'allergia reazione orticaloide' },
  { code: '133', classCode: '13', label: 'altro' },

  // 14 Ostetrico-ginecologica
  { code: '141', classCode: '14', label: 'metrorragia' },
  { code: '142', classCode: '14', label: 'minaccia aborto' },
  { code: '143', classCode: '14', label: 'parto' },
  { code: '144', classCode: '14', label: 'altro' },

  // 15 Infettiva
  { code: '151', classCode: '15', label: 'stato febbrile' },
  { code: '152', classCode: '15', label: 'altro' },

  // 19 Altra Patologia
  {
    code: '191',
    classCode: '19',
    label: 'NBCR (catastrofe o emergenza nucleare, batteriologica, chimica o radioattiva)',
  },
  { code: '192', classCode: '19', label: 'stato febbrile' },
  { code: '193', classCode: '19', label: 'allergia-laringospasmo' },
  { code: '194', classCode: '19', label: 'allergia-shock anafilattico' },
  { code: '195', classCode: '19', label: 'altra patologia' },

  // 20 Patologia non identificata
  { code: '201', classCode: '20', label: 'patologia non identificata' },
];

// C) Dinamica riscontrata (max 2)
export const DYNAMICS: readonly DynamicCode[] = [
  { code: '01', label: 'aggressione' },
  { code: '02', label: 'arma bianca' },
  { code: '03', label: 'arma da fuoco' },
  { code: '04', label: 'esplosione' },
  { code: '05', label: 'incastrato' },
  { code: '06', label: 'incidente auto' },
  { code: '07', label: 'incidente bicicletta' },
  { code: '08', label: 'incidente mezzo pesante' },
  { code: '09', label: 'incidente moto' },
  { code: '10', label: 'incidente pedone' },
  { code: '11', label: 'incendio' },
  { code: '12', label: 'morso di animale' },
  { code: '13', label: 'precipitato < 3 mt' },
  { code: '14', label: 'precipitato > 3 mt' },
  { code: '15', label: 'proiettato' },
  { code: '16', label: 'soccorso a persona' },
  { code: '17', label: 'tuffo/immersione' },
  { code: '18', label: 'violenza sessuale' },
  { code: '19', label: 'altra dinamica' },
  { code: '20', label: 'non definita' },
];

// D) Codici prestazioni per il sistema 118 (27 Base + 35 Avanzata EMUR Piemonte = 62)
export const PROCEDURES: readonly ProcedureCode[] = [
  // Base (MSB)
  { code: '03', label: 'Aspirazione secreti', isAdvanced: false },
  { code: '04', label: 'Bendaggio arti', isAdvanced: false },
  { code: '07', label: 'Clampaggio e taglio cordone ombelicale dopo il parto', isAdvanced: false },
  { code: '09', label: 'Controllo saturazione O2', isAdvanced: false },
  { code: '10', label: 'Controllo emorragia esterna', isAdvanced: false },
  { code: '11', label: 'Controllo pneumotorace (pnx) aperto', isAdvanced: false },
  { code: '14', label: 'Defibrillazione semiautomatica', isAdvanced: false },
  { code: '15', label: 'Determinazione CO ambientale', isAdvanced: false },
  { code: '16', label: 'Disostruzione vie aeree', isAdvanced: false },
  { code: '23', label: 'Elettrocardiogramma', isAdvanced: false },
  { code: '27', label: 'Estricazione di incastrati', isAdvanced: false },
  { code: '30', label: 'Gestione paziente in agitazione psicomotoria', isAdvanced: false },
  { code: '31', label: 'Gestione paziente in agitazione psicomotoria (in crisi)', isAdvanced: false },
  { code: '32', label: 'Glicemia su sangue capillare', isAdvanced: false },
  { code: '37', label: 'Immobilizzazione arti', isAdvanced: false },
  { code: '38', label: 'Immobilizzazione colonna con collare cervicale', isAdvanced: false },
  { code: '39', label: 'Immobilizzazione colonna con estricatore', isAdvanced: false },
  { code: '41', label: 'Immobilizzazione colonna con tavola spinale', isAdvanced: false },
  {
    code: 'EM93.59.2',
    label: 'Immobilizzazione colonna con materassino a depressione',
    isAdvanced: false,
  },
  { code: '45', label: 'Massaggio cardiaco esterno a torace chiuso', isAdvanced: false },
  { code: '47', label: 'Medicazioni varie', isAdvanced: false },
  { code: '48', label: 'Monitoraggio della pressione arteriosa sistemica', isAdvanced: false },
  { code: '51', label: 'Prevenzione ipotermia', isAdvanced: false },
  { code: '55', label: 'Rianimazione cardiopolmonare di base', isAdvanced: false },
  { code: '65', label: 'Somministrazione ossigeno', isAdvanced: false },
  { code: '66', label: 'Supporto psicologico al paziente', isAdvanced: false },
  { code: '73', label: 'Ventilazione con pallone autoespansibile', isAdvanced: false },

  // Avanzata (MSA1 / MSA2 — Flusso EMUR Regione Piemonte)
  { code: 'EM93.90', label: 'Respirazione a pressione positiva continua (CPAP)', isAdvanced: true },
  { code: 'EM93.94', label: 'Somministrazione farmaci con aerosol', isAdvanced: true },
  { code: 'EM96.01', label: 'Inserzione tubo nasotracheale / nasofaringeo', isAdvanced: true },
  { code: 'EM96.02', label: 'Inserzione tubo orotracheale (IOT)', isAdvanced: true },
  {
    code: 'EM96.02.1',
    label: 'Inserzione tubo o maschera laringea (presidio sovraglottico)',
    isAdvanced: true,
  },
  { code: 'EM96.04', label: 'Inserzione tubo endotracheale', isAdvanced: true },
  { code: 'EM96.70', label: 'Ventilazione meccanica', isAdvanced: true },
  { code: 'EM31.1', label: 'Cricotiroidotomia', isAdvanced: true },
  { code: 'EM98.14', label: 'Rimozione corpo estraneo laringe', isAdvanced: true },
  { code: 'EM98.15', label: 'Rimozione corpo estraneo trachea', isAdvanced: true },
  { code: 'EM93.57.1', label: 'Medicazione di ustioni', isAdvanced: true },
  { code: 'EM79.70', label: 'Riduzione chiusa di lussazione', isAdvanced: true },
  { code: 'EM89.65', label: 'Emogasanalisi arteriosa', isAdvanced: true },
  { code: 'EM89.65.4', label: 'Capnometria (EtCO2)', isAdvanced: true },
  { code: 'EM89.66', label: 'Prelievo sangue venoso per determinazione CO', isAdvanced: true },
  { code: 'EM89.7', label: 'Visita medica generale', isAdvanced: true },
  { code: 'EM99.18', label: 'Accesso venoso periferico', isAdvanced: true },
  { code: 'EM38.93', label: 'Accesso venoso centrale', isAdvanced: true },
  { code: 'EM99.29.1', label: 'Accesso intraosseo', isAdvanced: true },
  { code: 'EM99.29.0', label: 'Infusione intraossea per liquidi e farmaci', isAdvanced: true },
  { code: 'EM99.2', label: 'Iniezione o infusione di farmaci e liquidi', isAdvanced: true },
  { code: 'EM99.16', label: 'Somministrazione elettroliti', isAdvanced: true },
  { code: 'EM99.17', label: 'Somministrazione insulina', isAdvanced: true },
  { code: 'EM99.19', label: 'Somministrazione anticoagulanti', isAdvanced: true },
  { code: 'EM99.23', label: 'Somministrazione steroidi', isAdvanced: true },
  { code: 'EM99.10', label: 'Trombolisi', isAdvanced: true },
  { code: 'EM99.01', label: 'Trasfusioni e somministrazione emoderivati', isAdvanced: true },
  { code: 'EM96.07', label: 'Posizionamento sondino nasogastrico', isAdvanced: true },
  { code: 'EM96.33', label: 'Gastrolusi', isAdvanced: true },
  {
    code: 'EM99.62',
    label: 'Terapie cardiache elettriche (cardioversione / pacing / defib. manuale)',
    isAdvanced: true,
  },
  { code: 'EM99.64', label: 'Massaggio carotideo', isAdvanced: true },
  { code: 'EM99.81', label: 'Ipotermia terapeutica', isAdvanced: true },
  { code: 'EM99.84.1', label: 'Decontaminazione singola (NBCR)', isAdvanced: true },
  { code: 'EM99.99.8', label: 'Trasmissione dati (telemedicina / ECG)', isAdvanced: true },
  { code: 'EM00.00', label: 'Altra prestazione', isAdvanced: true },
];

export const PROCEDURES_BY_PATHOLOGY_CLASS: Record<string, readonly string[]> = {
  '01': ['04', '10', '11', '27', '37', '38', '39', '41', 'EM93.59.2', '47', '51', '65', '66', 'EM99.18', 'EM99.2', 'EM99.29.1', 'EM96.02'],
  '02': ['09', '14', '23', '45', '48', '55', '65', '66', '73', 'EM99.18', 'EM99.2', 'EM99.10', 'EM99.62', 'EM96.02', 'EM96.70', 'EM89.65.4'],
  '03': ['03', '09', '11', '16', '48', '65', '66', '73', 'EM93.90', 'EM93.94', 'EM96.02', 'EM96.02.1', 'EM96.70', 'EM89.65', 'EM89.65.4'],
  '04': ['03', '09', '16', '32', '48', '65', '66', '73', 'EM99.18', 'EM99.2', 'EM96.02', 'EM99.10'],
  '05': ['30', '31', '48', '66', 'EM99.18', 'EM99.2'],
  '06': ['09', '48', '65', '66', 'EM99.18', 'EM99.2'],
  '07': ['03', '09', '15', '16', '32', '48', '65', '66', '73', 'EM99.18', 'EM99.2', 'EM99.84.1'],
  '08': ['09', '32', '48', '65', '66', 'EM99.18', 'EM99.2'],
  '09': ['09', '48', '66', 'EM99.18', 'EM99.2'],
  '10': ['09', '48', '66', 'EM99.18', 'EM99.2'],
  '11': ['47', '66'],
  '12': ['03', '10', '47', '66'],
  '13': ['47', '51', '66', 'EM99.18', 'EM99.2'],
  '14': ['07', '09', '48', '51', '65', '66', 'EM99.18', 'EM99.2'],
  '15': ['09', '48', '65', '66', 'EM99.18', 'EM99.2'],
  '19': ['09', '32', '48', '51', '65', '66', 'EM99.18', 'EM99.2'],
  '20': ['09', '32', '48', '51', '65', '66', 'EM99.99.8'],
};

const classesByCode = new Map<string, PathologyClass>(
  PATHOLOGY_CLASSES.map((c) => [c.code, c])
);
const foundByCode = new Map<string, FoundPathology>(
  FOUND_PATHOLOGIES.map((f) => [f.code, f])
);
const foundByClass = new Map<string, FoundPathology[]>();
for (const fp of FOUND_PATHOLOGIES) {
  const list = foundByClass.get(fp.classCode);
  if (list) {
    list.push(fp);
  } else {
    foundByClass.set(fp.classCode, [fp]);
  }
}
const dynamicsByCode = new Map<string, DynamicCode>(DYNAMICS.map((d) => [d.code, d]));
const proceduresByCode = new Map<string, ProcedureCode>(PROCEDURES.map((p) => [p.code, p]));
const baseProcedures: readonly ProcedureCode[] = PROCEDURES.filter((p) => !p.isAdvanced);
const baseProceduresByClass = new Map<string, readonly ProcedureCode[]>(
  Object.entries(PROCEDURES_BY_PATHOLOGY_CLASS).map(([cls, codes]) => [
    cls,
    codes
      .map((c) => proceduresByCode.get(c))
      .filter((p): p is ProcedureCode => p !== undefined && !p.isAdvanced),
  ])
);

export function proceduresFor(includeAdvanced: boolean): readonly ProcedureCode[] {
  return includeAdvanced ? PROCEDURES : baseProcedures;
}

export function findClass(code: string | null | undefined): PathologyClass | undefined {
  return code ? classesByCode.get(code) : undefined;
}

export function findFoundPathology(code: string | null | undefined): FoundPathology | undefined {
  return code ? foundByCode.get(code) : undefined;
}

export function foundPathologiesForClass(
  classCode: string | null | undefined
): readonly FoundPathology[] {
  if (!classCode || !classCode.trim()) return FOUND_PATHOLOGIES;
  return foundByClass.get(classCode) ?? [];
}

export function findDynamic(code: string | null | undefined): DynamicCode | undefined {
  return code ? dynamicsByCode.get(code) : undefined;
}

export function findProcedure(code: string | null | undefined): ProcedureCode | undefined {
  return code ? proceduresByCode.get(code) : undefined;
}

export function baseProceduresForPathologyClass(classCode: string): readonly ProcedureCode[] {
  return baseProceduresByClass.get(classCode) ?? [];
}
