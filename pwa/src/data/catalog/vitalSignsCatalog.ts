export type VitalAgeGroup = 'ADULT' | 'PEDIATRIC';

export const VITAL_AGE_GROUP_LABELS: Record<VitalAgeGroup, string> = {
  ADULT: 'Adulto',
  PEDIATRIC: 'Pediatrico',
};

export type VitalCategory = 'VITALS' | 'SCALES';

export const VITAL_CATEGORY_LABELS: Record<VitalCategory, string> = {
  VITALS: 'Parametri vitali',
  SCALES: 'Scale e valutazioni rapide',
};

export interface VitalBandRow {
  label: string;
  range: string;
}

export interface VitalReferenceItem {
  id: string;
  name: string;
  shortCode: string;
  unit: string;
  adultRange: string;
  adultNotes: string;
  pediatricBands: readonly VitalBandRow[];
  pediatricNotes: string;
  category: VitalCategory;
  adultBands: readonly VitalBandRow[];
  onlyPediatric: boolean;
}

export const VITAL_SIGNS_CATALOG: readonly VitalReferenceItem[] = [
  // --- PARAMETRI VITALI ---
  {
    id: 'pa',
    name: 'Pressione arteriosa',
    shortCode: 'PSNI',
    unit: 'mmHg',
    adultRange: '110–120 / 70–80 mmHg',
    adultNotes:
      'Normale: 90–139 / 60–89 • Ipotensione < 90 sist. • Ipertensione ≥ 140/90',
    pediatricBands: [
      { label: 'Neonato (< 1 mese)', range: '60–85 / 35–55 mmHg' },
      { label: 'Lattante (1–12 mesi)', range: '70–100 / 50–65 mmHg' },
      { label: 'Bambino (1–5 anni)', range: '80–110 / 55–75 mmHg' },
      { label: 'Scolare (6–12 anni)', range: '90–120 / 60–80 mmHg' },
    ],
    pediatricNotes:
      'Ipotensione sistolica: neonato < 60, lattante < 70, 1–10a < 70 + 2×età, > 10a < 90',
    category: 'VITALS',
    adultBands: [],
    onlyPediatric: false,
  },
  {
    id: 'fc',
    name: 'Frequenza cardiaca',
    shortCode: 'FC',
    unit: 'bpm',
    adultRange: '60 – 100 bpm',
    adultNotes: 'Bradicardia < 60 • Tachicardia > 100 (sportivi a riposo anche 50–60)',
    pediatricBands: [
      { label: 'Neonato (< 1 mese)', range: '120 – 160 bpm' },
      { label: 'Lattante (1–12 mesi)', range: '100 – 160 bpm' },
      { label: 'Bambino (1–5 anni)', range: '90 – 140 bpm' },
      { label: 'Scolare (6–12 anni)', range: '70 – 120 bpm' },
    ],
    pediatricNotes: 'Valori a riposo/veglia; pianto e febbre aumentano la FC',
    category: 'VITALS',
    adultBands: [],
    onlyPediatric: false,
  },
  {
    id: 'spo2',
    name: 'Saturazione ossigeno',
    shortCode: 'SpO₂',
    unit: '%',
    adultRange: '95 – 100 %',
    adultNotes:
      'Ideale ≥ 97% • Ipossia < 94% • Grave < 90% • BPCO cronico: target 88–92%',
    pediatricBands: [{ label: 'Tutte le età', range: '95 – 100 %' }],
    pediatricNotes:
      'Ideale ≥ 97% • Ipossia < 94% • Grave < 90% • Usare sensore pediatrico',
    category: 'VITALS',
    adultBands: [],
    onlyPediatric: false,
  },
  {
    id: 'fr',
    name: 'Frequenza respiratoria',
    shortCode: 'FR',
    unit: 'atti/min',
    adultRange: '12 – 20 atti/min',
    adultNotes: 'Bradipnea < 12 • Tachipnea > 20 • Allarme < 10 o > 29',
    pediatricBands: [
      { label: 'Neonato (< 1 mese)', range: '30 – 60 atti/min' },
      { label: 'Lattante (1–12 mesi)', range: '30 – 50 atti/min' },
      { label: 'Bambino (1–5 anni)', range: '22 – 34 atti/min' },
      { label: 'Scolare (6–12 anni)', range: '18 – 30 atti/min' },
    ],
    pediatricNotes:
      'Valutare anche lavoro respiratorio, rientramenti e alitamento pinne nasali',
    category: 'VITALS',
    adultBands: [],
    onlyPediatric: false,
  },
  {
    id: 'tc',
    name: 'Temperatura corporea',
    shortCode: 'TC',
    unit: '°C',
    adultRange: '36,0 – 37,2 °C',
    adultNotes:
      'Ipotermia < 35,0 • Febbricola 37,3–37,9 • Febbre ≥ 38,0 • Iperpiressia > 40,0',
    pediatricBands: [{ label: 'Tutte le età', range: '36,5 – 37,5 °C' }],
    pediatricNotes:
      "Ipotermia < 35,5 • Febbre ≥ 38,0 (rettale/timpanica ~0,5 °C più alta dell'ascellare)",
    category: 'VITALS',
    adultBands: [],
    onlyPediatric: false,
  },
  {
    id: 'glic',
    name: 'Glicemia capillare',
    shortCode: 'GLIC',
    unit: 'mg/dL',
    adultRange: '70 – 100 mg/dL',
    adultNotes:
      'A digiuno (post-prandiale < 140) • Ipoglicemia < 70 (grave < 50) • Iperglicemia > 180–200',
    pediatricBands: [
      { label: 'Bambino / Lattante', range: '70 – 110 mg/dL' },
      { label: 'Neonato (< 1 mese)', range: '45 – 100 mg/dL' },
    ],
    pediatricNotes: 'Ipoglicemia < 60–70 mg/dL nel bambino, < 45 mg/dL nel neonato',
    category: 'VITALS',
    adultBands: [],
    onlyPediatric: false,
  },
  {
    id: 'refill',
    name: 'Riempimento capillare',
    shortCode: 'REFILL',
    unit: 'sec',
    adultRange: '< 2 sec',
    adultNotes:
      'Normale < 2 s • ≥ 2 s può indicare ipoperfusione periferica (valutare anche freddo ambientale)',
    pediatricBands: [{ label: 'Tutte le età', range: '< 2 sec' }],
    pediatricNotes:
      'Comprimere 5 s su sterno o letto ungueale; ≥ 3 s è segno di ipoperfusione significativa',
    category: 'VITALS',
    adultBands: [],
    onlyPediatric: false,
  },
  {
    id: 'etco2',
    name: 'Capnometria (MSA)',
    shortCode: 'EtCO₂',
    unit: 'mmHg',
    adultRange: '35 – 45 mmHg',
    adultNotes:
      'Ipercapnia > 45 • Ipocapnia < 35 • In RCP target ≥ 10–20 mmHg (picco improvviso = possibile ROSC)',
    pediatricBands: [{ label: 'Tutte le età', range: '35 – 45 mmHg' }],
    pediatricNotes:
      'Conferma posizionamento tubo endotracheale e monitoraggio ventilazione su MSA1/MSA2',
    category: 'VITALS',
    adultBands: [],
    onlyPediatric: false,
  },

  // --- SCALE E VALUTAZIONI RAPIDE ---
  {
    id: 'gcs',
    name: 'Coscienza (AVPU / GCS)',
    shortCode: 'GCS',
    unit: 'punti',
    adultRange: '15 / 15',
    adultNotes:
      'GCS totale 3–15 • Lieve 14–15 • Moderato 9–13 • Grave ≤ 8 (protezione vie aeree)',
    pediatricBands: [
      { label: 'AVPU', range: 'A vigile • V voce • P dolore • U non risponde' },
      { label: 'Occhi (E)', range: '4 spont. • 3 voce • 2 dolore • 1 nessuna' },
      {
        label: 'Verbale ped. (V)',
        range: '5 sorride/parole • 4 pianto consol. • 3 pianto dolore • 2 gemiti • 1 nessuna',
      },
      {
        label: 'Motorio (M)',
        range: '6 spont./obbed. • 5 local. • 4 ritrae • 3 fless. • 2 estens. • 1 nessuna',
      },
    ],
    pediatricNotes:
      "GCS totale 3–15 • Valutare sempre la reattività rispetto all'età",
    category: 'SCALES',
    adultBands: [
      { label: 'AVPU', range: 'A vigile • V voce • P dolore • U non risponde' },
      { label: 'Occhi (E)', range: '4 spont. • 3 voce • 2 dolore • 1 nessuna' },
      { label: 'Verbale (V)', range: '5 orient. • 4 conf. • 3 parole • 2 suoni • 1 nessuna' },
      {
        label: 'Motorio (M)',
        range: '6 obbed. • 5 local. • 4 ritrae • 3 fless. • 2 estens. • 1 nessuna',
      },
    ],
    onlyPediatric: false,
  },
  {
    id: 'pupils',
    name: 'Pupille (PERRLA)',
    shortCode: 'PUP',
    unit: 'mm',
    adultRange: '2 – 5 mm',
    adultNotes:
      'Verificare diametro, simmetria e riflesso fotomotore diretto e consensuale',
    pediatricBands: [
      { label: 'Normale (2–5 mm)', range: 'Isocoriche, rotonde, fotoreagenti' },
      { label: 'Miosi (< 2 mm)', range: 'Oppioidi, lesioni pontine, colliri' },
      { label: 'Midriasi (> 5 mm)', range: 'Ipossia, simpaticomimetici, trauma' },
      { label: 'Anisocoria', range: 'Differenza > 1 mm — sosp. lesione endocranica' },
    ],
    pediatricNotes:
      'Verificare diametro, simmetria e riflesso fotomotore diretto e consensuale',
    category: 'SCALES',
    adultBands: [
      { label: 'Normale (2–5 mm)', range: 'Isocoriche, rotonde, fotoreagenti' },
      { label: 'Miosi (< 2 mm)', range: 'Oppioidi, lesioni pontine, colliri' },
      { label: 'Midriasi (> 5 mm)', range: 'Ipossia, simpaticomimetici, trauma' },
      { label: 'Anisocoria', range: 'Differenza > 1 mm — sosp. lesione endocranica' },
    ],
    onlyPediatric: false,
  },
  {
    id: 'pain',
    name: 'Scala del dolore',
    shortCode: 'NRS',
    unit: '0–10',
    adultRange: '0 – 10',
    adultNotes:
      'NRS verbale / VAS: chiedere intensità da 0 (nessun dolore) a 10 (peggior dolore)',
    pediatricBands: [
      {
        label: 'FLACC (< 4 anni)',
        range: 'Viso, Gambe, Attività, Pianto, Consolabilità 0–10',
      },
      { label: 'Wong-Baker (3–7 anni)', range: 'Scala delle faccine 0–10' },
      { label: 'NRS (≥ 8 anni)', range: '0 assente • 1–3 lieve • 4–6 mod. • 7–10 severo' },
    ],
    pediatricNotes:
      "Scegliere la scala in base all'età e alla capacità collaborativa del bambino",
    category: 'SCALES',
    adultBands: [
      { label: 'Assente', range: '0' },
      { label: 'Lieve', range: '1 – 3' },
      { label: 'Moderato', range: '4 – 6' },
      { label: 'Severo', range: '7 – 10' },
    ],
    onlyPediatric: false,
  },
  {
    id: 'fast',
    name: 'Scala Cincinnati / FAST',
    shortCode: 'FAST',
    unit: 'ictus',
    adultRange: 'F-A-S-T',
    adultNotes:
      'Anche 1 solo segno positivo = alto sospetto ictus (avvisare subito CO 118)',
    pediatricBands: [
      { label: 'F — Viso (Face)', range: 'Asimmetria sorriso / rima buccale' },
      { label: 'A — Braccia (Arms)', range: 'Slivellamento a occhi chiusi per 10 s' },
      { label: 'S — Linguaggio (Speech)', range: 'Parola impastata, afasia, frasi errate' },
      {
        label: 'T — Tempo (Time)',
        range: 'Annotare ora esordio / ultimo momento visto sano',
      },
    ],
    pediatricNotes:
      'Anche 1 solo segno positivo = alto sospetto ictus (avvisare subito CO 118)',
    category: 'SCALES',
    adultBands: [
      { label: 'F — Viso (Face)', range: 'Asimmetria sorriso / rima buccale' },
      { label: 'A — Braccia (Arms)', range: 'Slivellamento a occhi chiusi per 10 s' },
      { label: 'S — Linguaggio (Speech)', range: 'Parola impastata, afasia, frasi errate' },
      {
        label: 'T — Tempo (Time)',
        range: 'Annotare ora esordio / ultimo momento visto sano',
      },
    ],
    onlyPediatric: false,
  },
  {
    id: 'burns',
    name: 'Ustioni — Regola del 9',
    shortCode: 'TBSA',
    unit: '%',
    adultRange: 'Regola del 9',
    adultNotes:
      'Il palmo della mano del paziente (dita incluse) corrisponde a circa 1% della superficie corporea',
    pediatricBands: [
      { label: 'Capo e collo', range: "18 % — diminuisce con l'età" },
      { label: 'Arto superiore (ciascuno)', range: '9 %' },
      { label: 'Tronco anteriore / posteriore', range: '18 % / 18 %' },
      { label: 'Arto inferiore (ciascuno)', range: "14 % — aumenta con l'età" },
      { label: 'Palmo mano del bambino', range: '1 %' },
    ],
    pediatricNotes:
      "Nel bambino il capo ha superficie maggiore e gli arti inferiori minore rispetto all'adulto",
    category: 'SCALES',
    adultBands: [
      { label: 'Capo e collo', range: '9 %' },
      { label: 'Arto superiore (ciascuno)', range: '9 %' },
      { label: 'Tronco anteriore / posteriore', range: '18 % / 18 %' },
      { label: 'Arto inferiore (ciascuno)', range: '18 %' },
      { label: 'Perineo / palmo mano paziente', range: '1 %' },
    ],
    onlyPediatric: false,
  },
  {
    id: 'ped_weight',
    name: 'Peso stimato pediatrico',
    shortCode: 'PESO',
    unit: 'kg',
    adultRange: '—',
    adultNotes: '',
    pediatricBands: [
      { label: 'Neonato a termine', range: '~ 3,5 kg' },
      { label: 'Lattante (3–12 mesi)', range: '(mesi + 9) / 2 kg' },
      { label: 'Bambino (1–5 anni)', range: '(età × 2) + 8 kg' },
      { label: 'Scolare (6–12 anni)', range: '(età × 3) + 7 kg' },
      { label: 'Formula rapida (1–10 anni)', range: '(età + 4) × 2 kg' },
    ],
    pediatricNotes: 'Stima rapida in emergenza quando il peso reale non è noto',
    category: 'SCALES',
    adultBands: [],
    onlyPediatric: true,
  },
];
