import type { VitalReferenceItem } from './vitalSignsCatalog.ts';

const COMBINING_MARKS_RE = /[\u0300-\u036f]+/g;
const NON_ALNUM_SPACE_RE = /[^a-z0-9]+/g;
const WHITESPACE_RE = /\s+/g;

const STOPWORDS = new Set<string>([
  'di', 'a', 'da', 'in', 'con', 'su', 'per', 'tra', 'fra',
  'il', 'lo', 'la', 'i', 'gli', 'le', 'un', 'uno', 'una',
  'al', 'allo', 'alla', 'ai', 'agli', 'alle',
  'dal', 'dallo', 'dalla', 'dai', 'dagli', 'dalle',
  'del', 'dello', 'della', 'dei', 'degli', 'delle',
  'nel', 'nello', 'nella', 'nei', 'negli', 'nelle',
  'sul', 'sullo', 'sulla', 'sui', 'sugli', 'sulle',
  'e', 'ed', 'o', 'od', 'ad', 'd', 'l',
]);

const CONCEPT_GROUPS: readonly (readonly string[])[] = [
  ['febbre', 'febbrile', 'ipertermia', 'iperpiressia', 'piressia', 'temperatura', 'febbricola', 'brividi', 'infettiva'],
  ['svenimento', 'sincope', 'lipotimia', 'mancamento', 'collasso', 'coscienza', 'svenuto', 'sviene'],
  ['infarto', 'ima', 'coronarica', 'sca', 'angina', 'stemi', 'nstemi', 'precordiale', 'petto', 'toracico'],
  ['epilessia', 'epilettica', 'epilettico', 'convulsioni', 'convulsiva', 'comiziale', 'spasmi'],
  ['cefalea', 'emicrania', 'testa'],
  ['pancia', 'stomaco', 'addome', 'addominale', 'nausea', 'vomito', 'diarrea', 'gastrite', 'gastroenterologica', 'intestinale', 'ulcera'],
  ['epistassi', 'rinorragia', 'naso'],
  ['alcol', 'alcool', 'etilica', 'etilico', 'ubriaco', 'ebbrezza', 'etilismo', 'vino', 'birra'],
  ['droga', 'stupefacenti', 'overdose', 'eroina', 'cocaina', 'oppioidi', 'oppiacei', 'narcotici', 'tossicodipendenza'],
  ['taglio', 'lacerazione', 'ferita', 'escoriazione', 'lacero'],
  ['schiena', 'colonna', 'vertebrale', 'rachide', 'cervicale', 'lombare', 'dorsale', 'collo'],
  ['osso', 'ossa', 'frattura', 'rotto', 'rottura', 'femore', 'arti', 'gamba', 'braccio', 'polso', 'caviglia', 'spalla', 'bacino'],
  ['bruciatura', 'scottatura', 'ustione', 'ustioni', 'tbsa', 'caustico'],
  ['scossa', 'corrente', 'elettrica', 'folgorazione', 'elettrocuzione', 'fulmine'],
  ['freddo', 'ipotermia', 'assideramento', 'congelamento', 'metallina', 'isotermica', 'termico'],
  ['ipertensione', 'ipertensiva', 'pa', 'psni', 'nibp', 'sistolica', 'diastolica', 'pressione'],
  ['ipotensione', 'shock', 'pressione'],
  ['battito', 'tachicardia', 'bradicardia', 'palpitazioni', 'aritmia', 'cardiopalmo', 'fc', 'bpm', 'polso', 'extrasistole', 'fibrillazione'],
  ['arresto', 'acc', 'rcp', 'bls', 'blsd', 'rianimazione', 'defibrillazione', 'dae', 'aed'],
  ['affanno', 'dispnea', 'respiro', 'respiratoria', 'distress', 'ipossia', 'apnea', 'bpco', 'desaturazione', 'polmoni', 'polmonare', 'fr'],
  ['asma', 'asmatica', 'broncospasmo', 'fischio', 'inalatore', 'broncodilatatore'],
  ['annegamento', 'immersione', 'sommersione', 'acqua', 'piscina', 'mare', 'tuffo'],
  ['ictus', 'tia', 'stroke', 'paralisi', 'paresi', 'emiparesi', 'afasia', 'cincinnati', 'fast', 'ischemico', 'ischemia'],
  ['glicemia', 'diabete', 'zucchero', 'ipoglicemia', 'iperglicemia', 'glic', 'insulina', 'stick'],
  ['rene', 'renale', 'calcoli', 'urina', 'pipi', 'ritenzione', 'urinaria', 'urologica', 'vescica', 'colica'],
  ['occhio', 'occhi', 'oculistica', 'vista', 'pupille', 'perrla', 'midriasi', 'miosi', 'anisocoria'],
  ['orecchio', 'gola', 'otorino', 'otorinolaringoiatrica', 'orl', 'laringe'],
  ['pelle', 'cute', 'prurito', 'orticaria', 'orticaloide', 'pomfi', 'puntura', 'allergia', 'anafilassi', 'anafilattico', 'laringospasmo', 'glottide', 'dermatologica'],
  ['gravidanza', 'incinta', 'parto', 'ostetrico', 'ginecologica', 'aborto', 'contrazioni', 'metrorragia', 'cordone', 'ombelicale', 'vaginale'],
  ['ansia', 'panico', 'psichiatrica', 'psichiatria', 'agitazione', 'psicomotoria', 'tso', 'suicidio', 'autolesionismo', 'depressione', 'delirio'],
  ['tumore', 'cancro', 'neoplastica', 'neoplasia', 'oncologica', 'metastasi', 'chemioterapia'],
  ['avvelenamento', 'intossicazione', 'veleno', 'monossido', 'co', 'gas', 'tossica', 'ingestione', 'alimenti', 'cibo', 'farmaci', 'pasticche', 'chimiche'],
  ['caduta', 'caduto', 'precipitato', 'precipitazione', 'altezza', 'scale', 'balcone', 'tetto'],
  ['macchina', 'automobile', 'vettura', 'sinistro', 'tamponamento', 'auto', 'incidente'],
  ['bici', 'bicicletta', 'ciclista', 'monopattino'],
  ['motorino', 'scooter', 'moto', 'motocicletta', 'centauro'],
  ['camion', 'tir', 'furgone', 'autobus', 'bus', 'tram', 'treno', 'pesante'],
  ['investito', 'investimento', 'pedone'],
  ['coltello', 'lama', 'pugnale', 'fendente', 'taglio'],
  ['pistola', 'fucile', 'sparo', 'proiettile', 'fuoco'],
  ['rissa', 'botte', 'picchiato', 'aggressione', 'percosse'],
  ['cane', 'gatto', 'vipera', 'insetto', 'ape', 'vespa', 'calabrone', 'morso', 'animale'],
  ['fuoco', 'fiamme', 'rogo', 'incendio', 'esplosione', 'scoppio', 'fumo'],
  ['o2', 'ossigeno', 'maschera', 'occhialini', 'reservoir', 'bombola', 'saturimetro', 'pulsossimetro', 'saturazione', 'spo2'],
  ['ambu', 'pallone', 'autoespansibile', 'bvm', 'ventilazione'],
  ['ecg', 'elettrocardiogramma', 'elettro', 'derivazioni', 'telemedicina', 'tracciato'],
  ['ked', 'estricatore', 'incastrato', 'estricazione'],
  ['spinale', 'tavola', 'ragno', 'fermacapo', 'cucchiaio'],
  ['materassino', 'depressione', 'vacuum'],
  ['collare', 'stifneck', 'philadelphia'],
  ['steccobende', 'stecca', 'fasciatura', 'benda', 'bendaggio', 'immobilizzazione'],
  ['emorragia', 'sanguinamento', 'sangue', 'laccio', 'tourniquet', 'melena', 'ematemesi'],
  ['flebo', 'vena', 'cvp', 'agocannula', 'venoso', 'infusione', 'liquidi', 'fisiologica', 'intraosseo', 'intraossea'],
  ['iot', 'tubo', 'intubazione', 'orotracheale', 'endotracheale', 'igel', 'laringea', 'sovraglottico', 'nasofaringeo', 'guedel', 'cannula'],
  ['aspirazione', 'aspiratore', 'secreti', 'catarro'],
  ['soffocato', 'soffocamento', 'boccone', 'heimlich', 'disostruzione', 'ostruzione', 'estraneo'],
  ['pnx', 'pneumotorace'],
  ['pediatrico', 'bambino', 'neonato', 'lattante', 'peso', 'scolare'],
  ['trauma', 'traumatica', 'botta', 'contusione', 'ematoma', 'cranio', 'cranico', 'sbattuto'],
  ['cuore', 'cardiaco', 'cardiocircolatoria', 'scompenso', 'edema'],
  ['dolore', 'algie', 'algico', 'nrs', 'vas', 'flacc'],
  ['vertigini', 'capogiro', 'confusione', 'decadimento', 'demenza', 'alzheimer'],
];

const PHRASE_ALIASES: ReadonlyArray<readonly [string, readonly string[]]> = (
  [
    ['perdita di coscienza', ['coscienza', 'sincope', 'lipotimia', 'svenimento']],
    ['dolore al petto', ['toracico', 'coronarica', 'infarto', 'angina']],
    ['dolore petto', ['toracico', 'coronarica', 'infarto', 'angina']],
    ['male al petto', ['toracico', 'coronarica', 'infarto', 'angina']],
    ['sangue dal naso', ['epistassi', 'naso', 'emorragia']],
    ['sangue naso', ['epistassi', 'naso', 'emorragia']],
    ['mal di testa', ['cefalea', 'emicrania', 'testa']],
    ['dolore alla testa', ['cefalea', 'emicrania', 'testa']],
    ['dolore testa', ['cefalea', 'emicrania', 'testa']],
    ['male alla testa', ['cefalea', 'emicrania', 'testa']],
    ['mal di pancia', ['addominale', 'addome', 'pancia', 'colica']],
    ['dolore alla pancia', ['addominale', 'addome', 'pancia']],
    ['dolore pancia', ['addominale', 'addome', 'pancia']],
    ['mal di stomaco', ['addominale', 'gastroenterologica', 'stomaco']],
    ['dolore allo stomaco', ['addominale', 'gastroenterologica', 'stomaco']],
    ['mal di schiena', ['rachide', 'schiena', 'colonna']],
    ['dolore alla schiena', ['rachide', 'schiena', 'colonna']],
    ['dolore schiena', ['rachide', 'schiena', 'colonna']],
    ['pressione alta', ['ipertensiva', 'ipertensione', 'pressione']],
    ['pressione bassa', ['ipotensione', 'shock', 'pressione']],
    ['mancanza di respiro', ['dispnea', 'distress', 'respiratorio', 'affanno']],
    ['mancanza d aria', ['dispnea', 'distress', 'respiratorio', 'affanno']],
    ['fame d aria', ['dispnea', 'distress', 'respiratorio', 'affanno']],
    ['fiato corto', ['dispnea', 'distress', 'respiratorio', 'affanno']],
    ['difficolta respiratoria', ['dispnea', 'distress', 'respiratorio', 'affanno']],
    ['difficolta a respirare', ['dispnea', 'distress', 'respiratorio', 'affanno']],
    ['arresto cardiaco', ['arresto', 'cardiocircolatorio', 'rcp', 'acc']],
    ['attacco cardiaco', ['coronarica', 'infarto', 'toracico']],
    ['crisi epilettica', ['convulsioni', 'epilessia']],
    ['attacco epilettico', ['convulsioni', 'epilessia']],
    ['attacco di panico', ['agitazione', 'psicomotoria', 'panico', 'ansia']],
    ['attacco d asma', ['asmatica', 'asma', 'broncospasmo']],
    ['crisi d asma', ['asmatica', 'asma', 'broncospasmo']],
    ['reazione allergica', ['allergia', 'orticaloide', 'anafilattico', 'laringospasmo']],
    ['shock anafilattico', ['anafilattico', 'anafilassi', 'allergia']],
    ['arma da taglio', ['arma', 'bianca', 'coltello', 'ferita']],
    ['arma da fuoco', ['arma', 'fuoco', 'pistola', 'sparo']],
    ['incidente stradale', ['incidente', 'auto', 'moto', 'pedone', 'strada']],
    ['cordone ombelicale', ['cordone', 'ombelicale', 'parto', 'clampaggio']],
    ['vie aeree', ['disostruzione', 'aspirazione', 'iot', 'laringea', 'corpo', 'estraneo']],
    ['palla di fuoco', ['ustione', 'incendio']],
    ['colpo di calore', ['ipertermia', 'febbre']],
    ['colpo della strega', ['rachide', 'lombare', 'schiena']],
    ['sotto zero', ['freddo', 'ipotermia']],
    ['a terra', ['strada', 'caduta', 'coscienza']],
  ] as const
)
  .slice()
  .sort((a, b) => b[0].length - a[0].length);

const EXTRA_CLASS_KEYWORDS: Record<string, string> = {
  '01': 'trauma incidente caduta botte ferita taglio frattura ustione emorragia schiena',
  '02': 'cuore cardiaco infarto ima sca aritmia battito pressione arresto acc petto torace',
  '03': 'respiro dispnea affanno asma ossigeno soffocamento annegamento polmoni bpco',
  '04': 'cervello testa svenimento sincope ictus stroke epilessia convulsioni coma coscienza cefalea vertigini',
  '05': 'psichiatria tso ansia panico agitazione suicidio autolesionismo depressione',
  '06': 'tumore cancro oncologico metastasi chemioterapia',
  '07': 'veleno avvelenamento alcol ubriaco droga overdose farmaci monossido co cibo chimico',
  '08': 'diabete glicemia zucchero ipoglicemia iperglicemia',
  '09': 'stomaco pancia addome nausea vomito diarrea intestino fegato colica',
  '10': 'rene colica calcoli urina pipi vescica',
  '11': 'occhio occhi vista',
  '12': 'orl orecchio naso gola sangue dal naso epistassi',
  '13': 'pelle cute orticaria allergia prurito puntura insetto parassiti',
  '14': 'gravidanza parto incinta aborto ginecologia ostetricia perdite ciclo',
  '15': 'infezione febbre virus batteri sepsi influenza',
  '19': 'altro febbre ipertermia allergia anafilassi laringospasmo nbcr',
  '20': 'sconosciuta ignota nd',
};

const EXTRA_FOUND_KEYWORDS: Record<string, string> = {
  '001': 'pancia stomaco trauma addominale',
  '005': 'testa trauma cranico commozione cerebrale botto',
  '006': 'sangue sanguinamento perdita ematica',
  '007': 'taglio lacerazione lacero contusa escoriazione',
  '008': 'scossa corrente elettrica fulmine',
  '009': 'osso rotto rottura traumi ossei',
  '010': 'anca gamba coscia caduta anziano',
  '011': 'vista occhio trauma oculare',
  '012': 'ipotermia assideramento congelamento',
  '013': 'gravi traumi multipli incidente',
  '014': 'schiena colonna vertebrale collo cervicale lombare dorsale',
  '015': 'petto costole coste rotte trauma toracico',
  '016': 'bruciatura scottatura fuoco calore acido',
  '021': 'acc cuore fermo morte improvvisa rcp bls',
  '022': 'tachicardia bradicardia battito palpitazioni fibrillazione extrasistole',
  '023': 'pressione alta ipertensione',
  '024': 'dolore petto precordialgia angina torace',
  '024.1': 'dolore petto precordialgia angina torace',
  '024.2': 'dolore petto precordialgia angina torace',
  '024.3': 'dolore petto precordialgia angina torace',
  '025': 'edema polmonare insufficienza cardiaca cuore affanno',
  '026': 'infarto ima sca angina stemi nstemi dolore petto',
  '026.1': 'infarto ima sca angina stemi nstemi dolore petto',
  '026.2': 'infarto ima sca angina stemi nstemi dolore petto',
  '026.3': 'infarto ima sca angina stemi nstemi dolore petto',
  '031': 'soffocamento boccone ostruzione vie aeree heimlich',
  '032': 'asma broncospasmo fischio respiro',
  '033': 'affanno dispnea fame d aria fiato corto respiro ipossia',
  '034': 'annegamento acqua piscina mare',
  '035': 'bpco enfisema ossigeno cronico',
  '041': 'mal di testa emicrania dolore testa',
  '042': 'incosciente non risponde gcs',
  '043': 'epilessia crisi epilettica comiziale spasmi',
  '044': 'demenza alzheimer confusione disorientamento',
  '045': 'stroke tia emiparesi afasia cincinnati fast ischemia cerebrale',
  '046': 'stroke tia emiparesi afasia cincinnati fast ischemia cerebrale',
  '047': 'svenimento sincope lipotimia mancamento collasso svenuto',
  '051': 'ansia panico crisi nervosismo tso delirio',
  '052': 'autolesionismo overdose taglio vene',
  '061': 'tumore cancro oncologico metastasi',
  '071': 'cibo intossicazione alimentare funghi tossinfezione',
  '072': 'pasticche compresse medicine sovradosaggio',
  '073': 'alcol alcool ubriaco ebbrezza vino birra etilismo',
  '074': 'monossido carbonio caldaia stufa braciere gas fumo',
  '075': 'droga eroina cocaina oppioidi metadone',
  '076': 'detersivi candeggina acidi veleno chimico',
  '081': 'diabete zucchero alto iper',
  '082': 'diabete zucchero basso ipo sudorazione tremore',
  '091': 'mal di pancia mal di stomaco colica nausea vomito diarrea',
  '092': 'ematemesi melena sangue vomito feci',
  '101': 'calcoli rene fianco schiena',
  '102': 'urina pipi vescica globo vescicale catetere',
  '111': 'occhio vista',
  '121': 'orecchio naso gola',
  '122': 'sangue dal naso rinorragia',
  '131': 'zecca zecche pidocchi scabbia parassiti',
  '132': 'orticaria prurito pomfi puntura insetto pelle',
  '141': 'emorragia vaginale ciclo perdite gravidanza',
  '142': 'gravidanza incinta perdite',
  '143': 'gravidanza incinta contrazioni nascituro bambino',
  '151': 'febbre ipertermia iperpiressia febbricola temperatura brividi infezione',
  '191': 'nucleare batteriologica chimica radioattiva radiazioni decontaminazione',
  '192': 'febbre ipertermia iperpiressia febbricola temperatura brividi',
  '193': 'allergia edema glottide vie aeree gonfiore gola',
  '194': 'anafilassi allergia puntura vespa ape epipen adrenalina',
};

const EXTRA_DYNAMIC_KEYWORDS: Record<string, string> = {
  '01': 'rissa botte picchiato violenza percosse',
  '02': 'coltello lama pugnale fendente taglio',
  '03': 'pistola fucile sparo proiettile ferita fuoco',
  '04': 'scoppio bomba petardo gas',
  '05': 'lamiere intrappolato estricazione vigili del fuoco',
  '06': 'macchina automobile vettura sinistro tamponamento scontro stradale',
  '07': 'bici ciclista monopattino caduta',
  '08': 'camion tir furgone autobus bus tram treno',
  '09': 'motorino scooter motocicletta centauro casco',
  '10': 'investito investimento strada',
  '11': 'fuoco fiamme rogo fumo',
  '12': 'cane gatto vipera puntura zecca',
  '13': 'caduta caduto scale letto sedia terrazzo',
  '14': 'caduta caduto balcone tetto finestra ponte montagna',
  '15': 'sbalzato fuori abitacolo moto',
  '16': 'apertura porta vigili del fuoco anziano a terra',
  '17': 'acqua piscina mare fiume annegamento',
};

const EXTRA_PROCEDURE_KEYWORDS: Record<string, string> = {
  '03': 'aspiratore catarro vomito sangue vie aeree',
  '04': 'fasciatura benda garza arto',
  '07': 'parto nascita neonato gravidanza',
  '09': 'saturimetro pulsossimetro spo2 ossigeno dito',
  '10': 'sanguinamento compressione laccio tourniquet medicazione',
  '11': 'pnx pneumotorace medicazione tre lati torace',
  '14': 'dae aed scarica shock arresto cardiaco',
  '15': 'monossido carbonio rilevatore ambiente gas',
  '16': 'heimlich pacche interscapolari corpo estraneo soffocamento',
  '23': 'ecg elettro tracciato 12 derivazioni cuore',
  '27': 'estrazione lamiere incastrato incidente',
  '30': 'psichiatrico contenimento calma agitato',
  '31': 'psichiatrico tso contenimento crisi agitato',
  '32': 'stick glicemico dito zucchero diabete',
  '37': 'steccobende stecca steccaggio frattura gamba braccio',
  '38': 'stifneck philadelphia collo cervicale trauma',
  '39': 'ked corpetto estricatore colonna schiena',
  '41': 'asse spinale fermacapo ragno barella cucchiaio colonna',
  'EM93.59.2': 'vacuum materassino depressione colonna trauma',
  '45': 'rcp compressioni toraciche massaggio cuore',
  '47': 'garza cerotto ferita taglio disinfezione',
  '48': 'sfigmomanometro pa psni nibp bracciale pressione arteriosa',
  '51': 'metallina telo isotermico coperta termica freddo',
  '55': 'rcp bls blsd arresto cardiaco',
  '65': 'o2 bombola maschera reservoir occhialini saturazione',
  '66': 'calma ascolto sostegno ansia panico',
  '73': 'ambu bvm pallone maschera respiro ventilazione',
  'EM93.90': 'cpap niv ventilazione non invasiva maschera',
  'EM93.94': 'aerosol nebulizzazione broncodilatatore',
  'EM96.01': 'cannula nasofaringea tubo naso',
  'EM96.02': 'iot intubazione tubo vie aeree',
  'EM96.02.1': 'igel lma presidio sovraglottico maschera laringea',
  'EM96.04': 'tubo endotracheale intubazione',
  'EM96.70': 'ventilatore automatico respiratore',
  'EM89.65': 'ega emogas arterioso',
  'EM89.65.4': 'etco2 capnografo co2',
  'EM99.18': 'flebo agocannula cvp vena accesso periferico',
  'EM99.29.1': 'trapano io ago intraosseo',
  'EM99.2': 'puntura endovena intramuscolo farmaco fisiologica',
  'EM96.07': 'sng sondino naso gastrico',
  'EM99.62': 'cardioversione pacing defibrillazione manuale scarica',
  'EM99.99.8': 'invio ecg telemedicina centrale 118',
};

const EXTRA_LOCATION_KEYWORDS: Record<string, string> = {
  S: 'sierra strada via piazza autostrada marciapiede incrocio',
  P: 'papa luogo pubblico bar negozio ristorante supermercato stazione ospedale chiesa',
  Y: 'yankee impianto sportivo palestra stadio piscina campo sportivo',
  K: 'kilo casa abitazione domicilio appartamento palazzo camera',
  L: 'lima lavoro azienda fabbrica cantiere ufficio',
  Q: 'quebec scuola asilo universita liceo istituto classe',
  Z: 'zulu altro campagna montagna bosco parco',
};

const EXTRA_KEYWORDS_BY_VITAL_ID: Record<string, string> = {
  pa: 'pa psni nibp pressione arteriosa sanguigna alta bassa ipertensione ipotensione sistolica diastolica bracciale sfigmo',
  fc: 'frequenza cardiaca battito cuore bpm polso tachicardia bradicardia aritmia',
  spo2: 'saturazione ossigeno saturimetro pulsossimetro o2 ipossia bpco',
  fr: 'frequenza respiratoria atti respiro affanno dispnea tachipnea bradipnea',
  tc: 'temperatura corporea febbre febbricola ipotermia ipertermia iperpiressia termometro',
  glic: 'glicemia zucchero diabete stick capillare ipoglicemia iperglicemia',
  refill: 'riempimento capillare perfusione shock freddo unghia sterno',
  etco2: 'capnometria co2 anidride carbonica rcp intubazione msa',
  gcs: 'coscienza avpu glasgow coma occhi verbale motorio svenimento',
  pupils: 'pupille perrla occhi diametro miosi midriasi anisocoria fotomotore',
  pain: 'dolore nrs vas flacc faccine wong baker intensita',
  fast: 'ictus stroke cincinnati viso braccia linguaggio tempo ischemia',
  burns: 'ustioni ustione regola del 9 tbsa bruciatura superficie corporea',
  ped_weight: 'peso stimato pediatrico bambino neonato lattante formula kg',
};

export function normalizeSearchText(input: string): string {
  if (!input || !input.trim()) return '';
  const withSubscripts = input
    .replaceAll('₂', '2')
    .replaceAll('₀', '0')
    .replaceAll('₁', '1')
    .replaceAll('₃', '3');
  const decomposed = withSubscripts.normalize('NFD');
  const ascii = decomposed.replace(COMBINING_MARKS_RE, '');
  return ascii
    .toLowerCase()
    .replace(NON_ALNUM_SPACE_RE, ' ')
    .trim()
    .replace(WHITESPACE_RE, ' ');
}

function splitWords(normalizedText: string): string[] {
  if (!normalizedText.trim()) return [];
  return normalizedText.trim().split(' ').filter((w) => w.length > 0);
}

function italianStem(word: string): string {
  if (word.length < 5) return word;
  if (
    word.length >= 6 &&
    (word.endsWith('che') ||
      word.endsWith('chi') ||
      word.endsWith('ghe') ||
      word.endsWith('ghi'))
  ) {
    return word.slice(0, -2);
  }
  const last = word[word.length - 1];
  if (last === 'a' || last === 'e' || last === 'i' || last === 'o') {
    return word.slice(0, -1);
  }
  return word;
}

function damerauLevenshtein(a: string, b: string, maxDist: number): number {
  const m = a.length;
  const n = b.length;
  if (Math.abs(m - n) > maxDist) return maxDist + 1;
  if (m === 0) return n;
  if (n === 0) return m;

  const dp: number[][] = Array.from({ length: m + 1 }, () => new Array<number>(n + 1).fill(0));
  for (let i = 0; i <= m; i++) dp[i][0] = i;
  for (let j = 0; j <= n; j++) dp[0][j] = j;

  for (let i = 1; i <= m; i++) {
    const ai = a[i - 1];
    let rowMin = Number.MAX_SAFE_INTEGER;
    for (let j = 1; j <= n; j++) {
      const cost = ai === b[j - 1] ? 0 : 1;
      let v = Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost);
      if (i > 1 && j > 1 && ai === b[j - 2] && a[i - 2] === b[j - 1]) {
        v = Math.min(v, dp[i - 2][j - 2] + 1);
      }
      dp[i][j] = v;
      if (v < rowMin) rowMin = v;
    }
    if (rowMin > maxDist) return maxDist + 1;
  }
  return dp[m][n];
}

// Precomputed synonym lookup maps
const termToGroupWords = new Map<string, Set<string>>();
for (const group of CONCEPT_GROUPS) {
  const normalizedGroup = Array.from(
    new Set(group.map((t) => normalizeSearchText(t)).filter((t) => t.length > 0))
  );
  for (const term of normalizedGroup) {
    let bucket = termToGroupWords.get(term);
    if (!bucket) {
      bucket = new Set<string>();
      termToGroupWords.set(term, bucket);
    }
    for (const w of normalizedGroup) bucket.add(w);

    const stem = italianStem(term);
    if (stem !== term) {
      let stemBucket = termToGroupWords.get(stem);
      if (!stemBucket) {
        stemBucket = new Set<string>();
        termToGroupWords.set(stem, stemBucket);
      }
      for (const w of normalizedGroup) stemBucket.add(w);
    }
  }
}

const dictionaryTerms: string[] = Array.from(termToGroupWords.keys()).filter(
  (k) => k.length >= 4
);

export interface QueryUnit {
  token: string;
  stem: string;
  synonymTerms: Set<string>;
  synonymStems: Set<string>;
  maxFuzzyDist: number;
}

export class CompiledQuery {
  readonly normQuery: string;
  readonly compactQuery: string;
  private readonly units: QueryUnit[];

  constructor(normQuery: string, compactQuery: string, units: QueryUnit[]) {
    this.normQuery = normQuery;
    this.compactQuery = compactQuery;
    this.units = units;
  }

  get isEmpty(): boolean {
    return this.normQuery.length === 0;
  }

  score(code: string, primaryText: string, extraKeywords: string = ''): number {
    if (this.isEmpty) return 1;

    const normCode = code
      .replaceAll('₂', '2')
      .replaceAll('₀', '0')
      .replaceAll('₁', '1')
      .replaceAll('₃', '3')
      .trim()
      .toLowerCase();
    const compactCode = normCode.replace(/[^a-z0-9]/g, '');

    let codeBonus = 0;
    if (
      normCode === this.normQuery ||
      (this.compactQuery.length > 0 && compactCode === this.compactQuery)
    ) {
      codeBonus = 1200;
    } else if (
      normCode.startsWith(this.normQuery) ||
      (this.compactQuery.length > 0 && compactCode.startsWith(this.compactQuery))
    ) {
      codeBonus = 850;
    } else if (
      this.normQuery.length >= 2 &&
      (normCode.includes(this.normQuery) ||
        (this.compactQuery.length >= 2 && compactCode.includes(this.compactQuery)))
    ) {
      codeBonus = 500;
    }

    if (this.units.length === 0) {
      return codeBonus;
    }

    const normPrimary = normalizeSearchText(primaryText);
    const normExtra = normalizeSearchText(extraKeywords);
    const primaryWords = splitWords(normPrimary);
    const extraWords = splitWords(normExtra);
    const allWords = extraWords.length === 0 ? primaryWords : [...primaryWords, ...extraWords];
    const allStems = new Set(allWords.map((w) => italianStem(w)));

    let totalScore = codeBonus;
    let matchedUnits = 0;

    for (const unit of this.units) {
      const unitScore = this.scoreUnit(
        unit,
        normPrimary,
        primaryWords,
        extraWords,
        allWords,
        allStems,
        normCode,
        compactCode
      );
      if (unitScore > 0) {
        matchedUnits++;
        totalScore += unitScore;
      } else if (codeBonus === 0) {
        return 0;
      }
    }

    if (this.normQuery.length >= 3 && normPrimary.includes(this.normQuery)) {
      totalScore += 320;
    }
    if (matchedUnits === this.units.length && codeBonus > 0) {
      totalScore += 200;
    }

    return totalScore;
  }

  private scoreUnit(
    unit: QueryUnit,
    normPrimary: string,
    primaryWords: string[],
    extraWords: string[],
    allWords: string[],
    allStems: Set<string>,
    normCode: string,
    compactCode: string
  ): number {
    const tok = unit.token;
    if (tok === normCode || tok === compactCode) return 420;
    if (normCode.startsWith(tok) && tok.length >= 2) return 280;

    let best = 0;

    for (const w of primaryWords) {
      if (w === tok) best = Math.max(best, 300);
      else if (w.startsWith(tok)) best = Math.max(best, 240);
      else if (tok.length >= 4 && w.startsWith(unit.stem)) best = Math.max(best, 210);
      else if (tok.length >= 3 && w.includes(tok)) best = Math.max(best, 160);
      if (best >= 300) return best;
    }

    for (const w of extraWords) {
      if (w === tok) best = Math.max(best, 200);
      else if (w.startsWith(tok)) best = Math.max(best, 175);
      else if (tok.length >= 4 && w.startsWith(unit.stem)) best = Math.max(best, 155);
      else if (tok.length >= 3 && w.includes(tok)) best = Math.max(best, 125);
    }

    if (unit.synonymTerms.size > 0) {
      for (const w of primaryWords) {
        const wStem = italianStem(w);
        if (unit.synonymTerms.has(w) || unit.synonymStems.has(wStem)) {
          best = Math.max(best, 190);
          break;
        }
        for (const s of unit.synonymStems) {
          if (s.length >= 4 && w.startsWith(s)) {
            best = Math.max(best, 170);
          }
        }
      }
      if (best < 150) {
        for (const w of extraWords) {
          const wStem = italianStem(w);
          let hasPrefix = false;
          if (allStems.has(wStem)) {
            for (const t of unit.synonymTerms) {
              if (t.length >= 4 && w.startsWith(t)) {
                hasPrefix = true;
                break;
              }
            }
          }
          if (unit.synonymTerms.has(w) || unit.synonymStems.has(wStem) || hasPrefix) {
            best = Math.max(best, 145);
            break;
          }
        }
      }
    }

    if (best > 0) return best;

    if (unit.maxFuzzyDist > 0) {
      let minDist = Number.MAX_SAFE_INTEGER;
      let isPrimaryHit = false;
      for (let i = 0; i < allWords.length; i++) {
        const w = allWords[i];
        if (w.length < 4 || Math.abs(w.length - tok.length) > unit.maxFuzzyDist) continue;
        const dist = damerauLevenshtein(tok, w, unit.maxFuzzyDist);
        if (dist <= unit.maxFuzzyDist && dist < minDist) {
          minDist = dist;
          isPrimaryHit = i < primaryWords.length;
          if (minDist === 1 && isPrimaryHit) break;
        }
      }
      if (minDist <= unit.maxFuzzyDist) {
        return isPrimaryHit ? 120 - minDist * 15 : 95 - minDist * 15;
      }
    }

    if (tok.length >= 3 && normPrimary.includes(tok)) return 140;

    return 0;
  }
}

export function compileSearchQuery(rawQuery: string): CompiledQuery {
  const normQuery = normalizeSearchText(rawQuery);
  const compactQuery = normQuery.replaceAll(' ', '');
  if (!normQuery) {
    return new CompiledQuery('', '', []);
  }

  const units: QueryUnit[] = [];
  let remaining = ` ${normQuery} `;

  for (const [phrase, targets] of PHRASE_ALIASES) {
    const paddedPhrase = ` ${phrase} `;
    if (remaining.includes(paddedPhrase)) {
      remaining = remaining.replaceAll(paddedPhrase, ' ');
      const synTerms = new Set<string>();
      for (const t of targets) {
        const nt = normalizeSearchText(t);
        if (nt) {
          synTerms.add(nt);
          const group = termToGroupWords.get(nt);
          if (group) {
            for (const g of group) synTerms.add(g);
          }
        }
      }
      const synStems = new Set<string>();
      for (const s of synTerms) synStems.add(italianStem(s));
      const lead = targets[0];
      units.push({
        token: lead,
        stem: italianStem(lead),
        synonymTerms: synTerms,
        synonymStems: synStems,
        maxFuzzyDist: 0,
      });
    }
  }

  const normalizedRemaining = remaining.trim().replace(WHITESPACE_RE, ' ');
  const rawTokens = splitWords(normalizedRemaining);
  const filtered = rawTokens.filter((t) => !STOPWORDS.has(t));
  const contentTokens = filtered.length > 0 ? filtered : rawTokens;

  for (const tok of contentTokens) {
    const stem = italianStem(tok);
    const maxDist = tok.length >= 7 ? 2 : tok.length >= 4 ? 1 : 0;

    const synTerms = new Set<string>();
    const g1 = termToGroupWords.get(tok);
    if (g1) for (const g of g1) synTerms.add(g);
    const g2 = termToGroupWords.get(stem);
    if (g2) for (const g of g2) synTerms.add(g);

    if (synTerms.size === 0 && maxDist > 0) {
      let bestDictDist = Number.MAX_SAFE_INTEGER;
      const fuzzyMatches: string[] = [];
      for (const dictKey of dictionaryTerms) {
        if (Math.abs(dictKey.length - tok.length) > maxDist) continue;
        const dist = damerauLevenshtein(tok, dictKey, maxDist);
        if (dist <= maxDist) {
          if (dist < bestDictDist) {
            bestDictDist = dist;
            fuzzyMatches.length = 0;
            fuzzyMatches.push(dictKey);
          } else if (dist === bestDictDist) {
            fuzzyMatches.push(dictKey);
          }
        }
      }
      for (const mk of fuzzyMatches) {
        const g = termToGroupWords.get(mk);
        if (g) for (const item of g) synTerms.add(item);
      }
    }

    const synStems = new Set<string>();
    for (const s of synTerms) synStems.add(italianStem(s));

    units.push({
      token: tok,
      stem,
      synonymTerms: synTerms,
      synonymStems: synStems,
      maxFuzzyDist: maxDist,
    });
  }

  return new CompiledQuery(normQuery, compactQuery, units);
}

export function keywordsForClass(code: string): string {
  return Object.hasOwn(EXTRA_CLASS_KEYWORDS, code) ? EXTRA_CLASS_KEYWORDS[code] : '';
}

export function keywordsForFound(code: string): string {
  return Object.hasOwn(EXTRA_FOUND_KEYWORDS, code) ? EXTRA_FOUND_KEYWORDS[code] : '';
}

export function keywordsForDynamic(code: string): string {
  return Object.hasOwn(EXTRA_DYNAMIC_KEYWORDS, code) ? EXTRA_DYNAMIC_KEYWORDS[code] : '';
}

export function keywordsForProcedure(code: string): string {
  return Object.hasOwn(EXTRA_PROCEDURE_KEYWORDS, code) ? EXTRA_PROCEDURE_KEYWORDS[code] : '';
}

export function keywordsForLocation(code: string): string {
  return Object.hasOwn(EXTRA_LOCATION_KEYWORDS, code) ? EXTRA_LOCATION_KEYWORDS[code] : '';
}

export function keywordsForVital(item: VitalReferenceItem): string {
  const extra = Object.hasOwn(EXTRA_KEYWORDS_BY_VITAL_ID, item.id)
    ? EXTRA_KEYWORDS_BY_VITAL_ID[item.id]
    : '';
  const parts: string[] = [
    item.shortCode,
    item.unit,
    item.adultRange,
    item.adultNotes,
    item.pediatricNotes,
    ...item.adultBands.map((b) => `${b.label} ${b.range}`),
    ...item.pediatricBands.map((b) => `${b.label} ${b.range}`),
    extra,
  ];
  return parts.join(' ');
}
