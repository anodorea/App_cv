package it.cvto.diario.data.catalog

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

/**
 * Motore di ricerca 100% offline per i codici e i parametri 118.
 *
 * Supporta:
 * - normalizzazione (accenti, pedici, punteggiatura, maiuscole/minuscole)
 * - ricerca per codice esatto/prefisso (es. `024.1`, `EM93.59.2`, `K`, `SpO2`)
 * - sinonimi clinici/comuni italiani del soccorso 118 (es. `febbre` -> `stato febbrile`,
 *   `svenimento` -> `perdita di coscienza`, `infarto` -> `sindrome coronarica acuta`)
 * - frasi multi-parola senza stopwords (`mal di testa`, `sangue dal naso`, `pressione alta`)
 * - stemming italiano leggero (`fratture` -> `frattura`, `ustioni` -> `ustione`)
 * - tolleranza errori di battitura (Damerau-Levenshtein limitata per parole >= 4 caratteri)
 * - ordinamento per rilevanza
 */
object CodiciSearchEngine {

    private val COMBINING_MARKS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val NON_ALNUM_SPACE_REGEX = Regex("[^a-z0-9]+")
    private val WHITESPACE_REGEX = Regex("\\s+")

    private val STOPWORDS: Set<String> = setOf(
        "di", "a", "da", "in", "con", "su", "per", "tra", "fra",
        "il", "lo", "la", "i", "gli", "le", "un", "uno", "una",
        "al", "allo", "alla", "ai", "agli", "alle",
        "dal", "dallo", "dalla", "dai", "dagli", "dalle",
        "del", "dello", "della", "dei", "degli", "delle",
        "nel", "nello", "nella", "nei", "negli", "nelle",
        "sul", "sullo", "sulla", "sui", "sugli", "sulle",
        "e", "ed", "o", "od", "ad", "d", "l"
    )

    // Gruppi di sinonimi/concetti bidirezionali (tutte le voci vanno scritte in forma gia' normalizzabile)
    private val CONCEPT_GROUPS: List<List<String>> = listOf(
        listOf("febbre", "febbrile", "ipertermia", "iperpiressia", "piressia", "temperatura", "febbricola", "brividi", "infettiva"),
        listOf("svenimento", "sincope", "lipotimia", "mancamento", "collasso", "coscienza", "svenuto", "sviene"),
        listOf("infarto", "ima", "coronarica", "sca", "angina", "stemi", "nstemi", "precordiale", "petto", "toracico"),
        listOf("epilessia", "epilettica", "epilettico", "convulsioni", "convulsiva", "comiziale", "spasmi"),
        listOf("cefalea", "emicrania", "testa"),
        listOf("pancia", "stomaco", "addome", "addominale", "nausea", "vomito", "diarrea", "gastrite", "gastroenterologica", "intestinale", "ulcera"),
        listOf("epistassi", "rinorragia", "naso"),
        listOf("alcol", "alcool", "etilica", "etilico", "ubriaco", "ebbrezza", "etilismo", "vino", "birra"),
        listOf("droga", "stupefacenti", "overdose", "eroina", "cocaina", "oppioidi", "oppiacei", "narcotici", "tossicodipendenza"),
        listOf("taglio", "lacerazione", "ferita", "escoriazione", "lacero"),
        listOf("schiena", "colonna", "vertebrale", "rachide", "cervicale", "lombare", "dorsale", "collo"),
        listOf("osso", "ossa", "frattura", "rotto", "rottura", "femore", "arti", "gamba", "braccio", "polso", "caviglia", "spalla", "bacino"),
        listOf("bruciatura", "scottatura", "ustione", "ustioni", "tbsa", "caustico"),
        listOf("scossa", "corrente", "elettrica", "folgorazione", "elettrocuzione", "fulmine"),
        listOf("freddo", "ipotermia", "assideramento", "congelamento", "metallina", "isotermica", "termico"),
        listOf("ipertensione", "ipertensiva", "pa", "psni", "nibp", "sistolica", "diastolica", "pressione"),
        listOf("ipotensione", "shock", "pressione"),
        listOf("battito", "tachicardia", "bradicardia", "palpitazioni", "aritmia", "cardiopalmo", "fc", "bpm", "polso", "extrasistole", "fibrillazione"),
        listOf("arresto", "acc", "rcp", "bls", "blsd", "rianimazione", "defibrillazione", "dae", "aed"),
        listOf("affanno", "dispnea", "respiro", "respiratoria", "distress", "ipossia", "apnea", "bpco", "desaturazione", "polmoni", "polmonare", "fr"),
        listOf("asma", "asmatica", "broncospasmo", "fischio", "inalatore", "broncodilatatore"),
        listOf("annegamento", "immersione", "sommersione", "acqua", "piscina", "mare", "tuffo"),
        listOf("ictus", "tia", "stroke", "paralisi", "paresi", "emiparesi", "afasia", "cincinnati", "fast", "ischemico", "ischemia"),
        listOf("glicemia", "diabete", "zucchero", "ipoglicemia", "iperglicemia", "glic", "insulina", "stick"),
        listOf("rene", "renale", "calcoli", "urina", "pipi", "ritenzione", "urinaria", "urologica", "vescica", "colica"),
        listOf("occhio", "occhi", "oculistica", "vista", "pupille", "perrla", "midriasi", "miosi", "anisocoria"),
        listOf("orecchio", "gola", "otorino", "otorinolaringoiatrica", "orl", "laringe"),
        listOf("pelle", "cute", "prurito", "orticaria", "orticaloide", "pomfi", "puntura", "allergia", "anafilassi", "anafilattico", "laringospasmo", "glottide", "dermatologica"),
        listOf("gravidanza", "incinta", "parto", "ostetrico", "ginecologica", "aborto", "contrazioni", "metrorragia", "cordone", "ombelicale", "vaginale"),
        listOf("ansia", "panico", "psichiatrica", "psichiatria", "agitazione", "psicomotoria", "tso", "suicidio", "autolesionismo", "depressione", "delirio"),
        listOf("tumore", "cancro", "neoplastica", "neoplasia", "oncologica", "metastasi", "chemioterapia"),
        listOf("avvelenamento", "intossicazione", "veleno", "monossido", "co", "gas", "tossica", "ingestione", "alimenti", "cibo", "farmaci", "pasticche", "chimiche"),
        listOf("caduta", "caduto", "precipitato", "precipitazione", "altezza", "scale", "balcone", "tetto"),
        listOf("macchina", "automobile", "vettura", "sinistro", "tamponamento", "auto", "incidente"),
        listOf("bici", "bicicletta", "ciclista", "monopattino"),
        listOf("motorino", "scooter", "moto", "motocicletta", "centauro"),
        listOf("camion", "tir", "furgone", "autobus", "bus", "tram", "treno", "pesante"),
        listOf("investito", "investimento", "pedone"),
        listOf("coltello", "lama", "pugnale", "fendente", "taglio"),
        listOf("pistola", "fucile", "sparo", "proiettile", "fuoco"),
        listOf("rissa", "botte", "picchiato", "aggressione", "percosse"),
        listOf("cane", "gatto", "vipera", "insetto", "ape", "vespa", "calabrone", "morso", "animale"),
        listOf("fuoco", "fiamme", "rogo", "incendio", "esplosione", "scoppio", "fumo"),
        listOf("o2", "ossigeno", "maschera", "occhialini", "reservoir", "bombola", "saturimetro", "pulsossimetro", "saturazione", "spo2"),
        listOf("ambu", "pallone", "autoespansibile", "bvm", "ventilazione"),
        listOf("ecg", "elettrocardiogramma", "elettro", "derivazioni", "telemedicina", "tracciato"),
        listOf("ked", "estricatore", "incastrato", "estricazione"),
        listOf("spinale", "tavola", "ragno", "fermacapo", "cucchiaio"),
        listOf("materassino", "depressione", "vacuum"),
        listOf("collare", "stifneck", "philadelphia"),
        listOf("steccobende", "stecca", "fasciatura", "benda", "bendaggio", "immobilizzazione"),
        listOf("emorragia", "sanguinamento", "sangue", "laccio", "tourniquet", "melena", "ematemesi"),
        listOf("flebo", "vena", "cvp", "agocannula", "venoso", "infusione", "liquidi", "fisiologica", "intraosseo", "intraossea"),
        listOf("iot", "tubo", "intubazione", "orotracheale", "endotracheale", "igel", "laringea", "sovraglottico", "nasofaringeo", "guedel", "cannula"),
        listOf("aspirazione", "aspiratore", "secreti", "catarro"),
        listOf("soffocato", "soffocamento", "boccone", "heimlich", "disostruzione", "ostruzione", "estraneo"),
        listOf("pnx", "pneumotorace"),
        listOf("pediatrico", "bambino", "neonato", "lattante", "peso", "scolare"),
        listOf("trauma", "traumatica", "botta", "contusione", "ematoma", "cranio", "cranico", "sbattuto"),
        listOf("cuore", "cardiaco", "cardiocircolatoria", "scompenso", "edema"),
        listOf("dolore", "algie", "algico", "nrs", "vas", "flacc"),
        listOf("vertigini", "capogiro", "confusione", "decadimento", "demenza", "alzheimer")
    )

    // Frasi composte comuni -> parole target (valutate prima dello split per token)
    private val PHRASE_ALIASES: List<Pair<String, List<String>>> = listOf(
        "perdita di coscienza" to listOf("coscienza", "sincope", "lipotimia", "svenimento"),
        "dolore al petto" to listOf("toracico", "coronarica", "infarto", "angina"),
        "dolore petto" to listOf("toracico", "coronarica", "infarto", "angina"),
        "male al petto" to listOf("toracico", "coronarica", "infarto", "angina"),
        "sangue dal naso" to listOf("epistassi", "naso", "emorragia"),
        "sangue naso" to listOf("epistassi", "naso", "emorragia"),
        "mal di testa" to listOf("cefalea", "emicrania", "testa"),
        "dolore alla testa" to listOf("cefalea", "emicrania", "testa"),
        "dolore testa" to listOf("cefalea", "emicrania", "testa"),
        "male alla testa" to listOf("cefalea", "emicrania", "testa"),
        "mal di pancia" to listOf("addominale", "addome", "pancia", "colica"),
        "dolore alla pancia" to listOf("addominale", "addome", "pancia"),
        "dolore pancia" to listOf("addominale", "addome", "pancia"),
        "mal di stomaco" to listOf("addominale", "gastroenterologica", "stomaco"),
        "dolore allo stomaco" to listOf("addominale", "gastroenterologica", "stomaco"),
        "mal di schiena" to listOf("rachide", "schiena", "colonna"),
        "dolore alla schiena" to listOf("rachide", "schiena", "colonna"),
        "dolore schiena" to listOf("rachide", "schiena", "colonna"),
        "pressione alta" to listOf("ipertensiva", "ipertensione", "pressione"),
        "pressione bassa" to listOf("ipotensione", "shock", "pressione"),
        "mancanza di respiro" to listOf("dispnea", "distress", "respiratorio", "affanno"),
        "mancanza d aria" to listOf("dispnea", "distress", "respiratorio", "affanno"),
        "fame d aria" to listOf("dispnea", "distress", "respiratorio", "affanno"),
        "fiato corto" to listOf("dispnea", "distress", "respiratorio", "affanno"),
        "difficolta respiratoria" to listOf("dispnea", "distress", "respiratorio", "affanno"),
        "difficolta a respirare" to listOf("dispnea", "distress", "respiratorio", "affanno"),
        "arresto cardiaco" to listOf("arresto", "cardiocircolatorio", "rcp", "acc"),
        "attacco cardiaco" to listOf("coronarica", "infarto", "toracico"),
        "crisi epilettica" to listOf("convulsioni", "epilessia"),
        "attacco epilettico" to listOf("convulsioni", "epilessia"),
        "attacco di panico" to listOf("agitazione", "psicomotoria", "panico", "ansia"),
        "attacco d asma" to listOf("asmatica", "asma", "broncospasmo"),
        "crisi d asma" to listOf("asmatica", "asma", "broncospasmo"),
        "reazione allergica" to listOf("allergia", "orticaloide", "anafilattico", "laringospasmo"),
        "shock anafilattico" to listOf("anafilattico", "anafilassi", "allergia"),
        "arma da taglio" to listOf("arma", "bianca", "coltello", "ferita"),
        "arma da fuoco" to listOf("arma", "fuoco", "pistola", "sparo"),
        "incidente stradale" to listOf("incidente", "auto", "moto", "pedone", "strada"),
        "cordone ombelicale" to listOf("cordone", "ombelicale", "parto", "clampaggio"),
        "vie aeree" to listOf("disostruzione", "aspirazione", "iot", "laringea", "corpo", "estraneo"),
        "palla di fuoco" to listOf("ustione", "incendio"),
        "colpo di calore" to listOf("ipertermia", "febbre"),
        "colpo della strega" to listOf("rachide", "lombare", "schiena"),
        "sotto zero" to listOf("freddo", "ipotermia"),
        "a terra" to listOf("strada", "caduta", "coscienza")
    ).sortedByDescending { it.first.length }

    // Parole chiave aggiuntive separate per tabella (evita collisioni su codici identici es. 01, 03, 04)
    private val EXTRA_CLASS_KEYWORDS: Map<String, String> = mapOf(
        "01" to "trauma incidente caduta botte ferita taglio frattura ustione emorragia schiena",
        "02" to "cuore cardiaco infarto ima sca aritmia battito pressione arresto acc petto torace",
        "03" to "respiro dispnea affanno asma ossigeno soffocamento annegamento polmoni bpco",
        "04" to "cervello testa svenimento sincope ictus stroke epilessia convulsioni coma coscienza cefalea vertigini",
        "05" to "psichiatria tso ansia panico agitazione suicidio autolesionismo depressione",
        "06" to "tumore cancro oncologico metastasi chemioterapia",
        "07" to "veleno avvelenamento alcol ubriaco droga overdose farmaci monossido co cibo chimico",
        "08" to "diabete glicemia zucchero ipoglicemia iperglicemia",
        "09" to "stomaco pancia addome nausea vomito diarrea intestino fegato colica",
        "10" to "rene colica calcoli urina pipi vescica",
        "11" to "occhio occhi vista",
        "12" to "orl orecchio naso gola sangue dal naso epistassi",
        "13" to "pelle cute orticaria allergia prurito puntura insetto parassiti",
        "14" to "gravidanza parto incinta aborto ginecologia ostetricia perdite ciclo",
        "15" to "infezione febbre virus batteri sepsi influenza",
        "19" to "altro febbre ipertermia allergia anafilassi laringospasmo nbcr",
        "20" to "sconosciuta ignota nd"
    )

    private val EXTRA_FOUND_KEYWORDS: Map<String, String> = mapOf(
        "001" to "pancia stomaco trauma addominale",
        "005" to "testa trauma cranico commozione cerebrale botto",
        "006" to "sangue sanguinamento perdita ematica",
        "007" to "taglio lacerazione lacero contusa escoriazione",
        "008" to "scossa corrente elettrica fulmine",
        "009" to "osso rotto rottura traumi ossei",
        "010" to "anca gamba coscia caduta anziano",
        "011" to "vista occhio trauma oculare",
        "012" to "ipotermia assideramento congelamento",
        "013" to "gravi traumi multipli incidente",
        "014" to "schiena colonna vertebrale collo cervicale lombare dorsale",
        "015" to "petto costole coste rotte trauma toracico",
        "016" to "bruciatura scottatura fuoco calore acido",
        "021" to "acc cuore fermo morte improvvisa rcp bls",
        "022" to "tachicardia bradicardia battito palpitazioni fibrillazione extrasistole",
        "023" to "pressione alta ipertensione",
        "024" to "dolore petto precordialgia angina torace",
        "024.1" to "dolore petto precordialgia angina torace",
        "024.2" to "dolore petto precordialgia angina torace",
        "024.3" to "dolore petto precordialgia angina torace",
        "025" to "edema polmonare insufficienza cardiaca cuore affanno",
        "026" to "infarto ima sca angina stemi nstemi dolore petto",
        "026.1" to "infarto ima sca angina stemi nstemi dolore petto",
        "026.2" to "infarto ima sca angina stemi nstemi dolore petto",
        "026.3" to "infarto ima sca angina stemi nstemi dolore petto",
        "031" to "soffocamento boccone ostruzione vie aeree heimlich",
        "032" to "asma broncospasmo fischio respiro",
        "033" to "affanno dispnea fame d aria fiato corto respiro ipossia",
        "034" to "annegamento acqua piscina mare",
        "035" to "bpco enfisema ossigeno cronico",
        "041" to "mal di testa emicrania dolore testa",
        "042" to "incosciente non risponde gcs",
        "043" to "epilessia crisi epilettica comiziale spasmi",
        "044" to "demenza alzheimer confusione disorientamento",
        "045" to "stroke tia emiparesi afasia cincinnati fast ischemia cerebrale",
        "046" to "stroke tia emiparesi afasia cincinnati fast ischemia cerebrale",
        "047" to "svenimento sincope lipotimia mancamento collasso svenuto",
        "051" to "ansia panico crisi nervosismo tso delirio",
        "052" to "autolesionismo overdose taglio vene",
        "061" to "tumore cancro oncologico metastasi",
        "071" to "cibo intossicazione alimentare funghi tossinfezione",
        "072" to "pasticche compresse medicine sovradosaggio",
        "073" to "alcol alcool ubriaco ebbrezza vino birra etilismo",
        "074" to "monossido carbonio caldaia stufa braciere gas fumo",
        "075" to "droga eroina cocaina oppioidi metadone",
        "076" to "detersivi candeggina acidi veleno chimico",
        "081" to "diabete zucchero alto iper",
        "082" to "diabete zucchero basso ipo sudorazione tremore",
        "091" to "mal di pancia mal di stomaco colica nausea vomito diarrea",
        "092" to "ematemesi melena sangue vomito feci",
        "101" to "calcoli rene fianco schiena",
        "102" to "urina pipi vescica globo vescicale catetere",
        "111" to "occhio vista",
        "121" to "orecchio naso gola",
        "122" to "sangue dal naso rinorragia",
        "131" to "zecca zecche pidocchi scabbia parassiti",
        "132" to "orticaria prurito pomfi puntura insetto pelle",
        "141" to "emorragia vaginale ciclo perdite gravidanza",
        "142" to "gravidanza incinta perdite",
        "143" to "gravidanza incinta contrazioni nascituro bambino",
        "151" to "febbre ipertermia iperpiressia febbricola temperatura brividi infezione",
        "191" to "nucleare batteriologica chimica radioattiva radiazioni decontaminazione",
        "192" to "febbre ipertermia iperpiressia febbricola temperatura brividi",
        "193" to "allergia edema glottide vie aeree gonfiore gola",
        "194" to "anafilassi allergia puntura vespa ape epipen adrenalina"
    )

    private val EXTRA_DYNAMIC_KEYWORDS: Map<String, String> = mapOf(
        "01" to "rissa botte picchiato violenza percosse",
        "02" to "coltello lama pugnale fendente taglio",
        "03" to "pistola fucile sparo proiettile ferita fuoco",
        "04" to "scoppio bomba petardo gas",
        "05" to "lamiere intrappolato estricazione vigili del fuoco",
        "06" to "macchina automobile vettura sinistro tamponamento scontro stradale",
        "07" to "bici ciclista monopattino caduta",
        "08" to "camion tir furgone autobus bus tram treno",
        "09" to "motorino scooter motocicletta centauro casco",
        "10" to "investito investimento strada",
        "11" to "fuoco fiamme rogo fumo",
        "12" to "cane gatto vipera puntura zecca",
        "13" to "caduta caduto scale letto sedia terrazzo",
        "14" to "caduta caduto balcone tetto finestra ponte montagna",
        "15" to "sbalzato fuori abitacolo moto",
        "16" to "apertura porta vigili del fuoco anziano a terra",
        "17" to "acqua piscina mare fiume annegamento"
    )

    private val EXTRA_PROCEDURE_KEYWORDS: Map<String, String> = mapOf(
        "03" to "aspiratore catarro vomito sangue vie aeree",
        "04" to "fasciatura benda garza arto",
        "07" to "parto nascita neonato gravidanza",
        "09" to "saturimetro pulsossimetro spo2 ossigeno dito",
        "10" to "sanguinamento compressione laccio tourniquet medicazione",
        "11" to "pnx pneumotorace medicazione tre lati torace",
        "14" to "dae aed scarica shock arresto cardiaco",
        "15" to "monossido carbonio rilevatore ambiente gas",
        "16" to "heimlich pacche interscapolari corpo estraneo soffocamento",
        "23" to "ecg elettro tracciato 12 derivazioni cuore",
        "27" to "estrazione lamiere incastrato incidente",
        "30" to "psichiatrico contenimento calma agitato",
        "31" to "psichiatrico tso contenimento crisi agitato",
        "32" to "stick glicemico dito zucchero diabete",
        "37" to "steccobende stecca steccaggio frattura gamba braccio",
        "38" to "stifneck philadelphia collo cervicale trauma",
        "39" to "ked corpetto estricatore colonna schiena",
        "41" to "asse spinale fermacapo ragno barella cucchiaio colonna",
        "EM93.59.2" to "vacuum materassino depressione colonna trauma",
        "45" to "rcp compressioni toraciche massaggio cuore",
        "47" to "garza cerotto ferita taglio disinfezione",
        "48" to "sfigmomanometro pa psni nibp bracciale pressione arteriosa",
        "51" to "metallina telo isotermico coperta termica freddo",
        "55" to "rcp bls blsd arresto cardiaco",
        "65" to "o2 bombola maschera reservoir occhialini saturazione",
        "66" to "calma ascolto sostegno ansia panico",
        "73" to "ambu bvm pallone maschera respiro ventilazione",
        "EM93.90" to "cpap niv ventilazione non invasiva maschera",
        "EM93.94" to "aerosol nebulizzazione broncodilatatore",
        "EM96.01" to "cannula nasofaringea tubo naso",
        "EM96.02" to "iot intubazione tubo vie aeree",
        "EM96.02.1" to "igel lma presidio sovraglottico maschera laringea",
        "EM96.04" to "tubo endotracheale intubazione",
        "EM96.70" to "ventilatore automatico respiratore",
        "EM89.65" to "ega emogas arterioso",
        "EM89.65.4" to "etco2 capnografo co2",
        "EM99.18" to "flebo agocannula cvp vena accesso periferico",
        "EM99.29.1" to "trapano io ago intraosseo",
        "EM99.2" to "puntura endovena intramuscolo farmaco fisiologica",
        "EM96.07" to "sng sondino naso gastrico",
        "EM99.62" to "cardioversione pacing defibrillazione manuale scarica",
        "EM99.99.8" to "invio ecg telemedicina centrale 118"
    )

    private val EXTRA_LOCATION_KEYWORDS: Map<String, String> = mapOf(
        "S" to "sierra strada via piazza autostrada marciapiede incrocio",
        "P" to "papa luogo pubblico bar negozio ristorante supermercato stazione ospedale chiesa",
        "Y" to "yankee impianto sportivo palestra stadio piscina campo sportivo",
        "K" to "kilo casa abitazione domicilio appartamento palazzo camera",
        "L" to "lima lavoro azienda fabbrica cantiere ufficio",
        "Q" to "quebec scuola asilo universita liceo istituto classe",
        "Z" to "zulu altro campagna montagna bosco parco"
    )

    private val EXTRA_KEYWORDS_BY_VITAL_ID: Map<String, String> = mapOf(
        "pa" to "pa psni nibp pressione arteriosa sanguigna alta bassa ipertensione ipotensione sistolica diastolica bracciale sfigmo",
        "fc" to "frequenza cardiaca battito cuore bpm polso tachicardia bradicardia aritmia",
        "spo2" to "saturazione ossigeno saturimetro pulsossimetro o2 ipossia bpco",
        "fr" to "frequenza respiratoria atti respiro affanno dispnea tachipnea bradipnea",
        "tc" to "temperatura corporea febbre febbricola ipotermia ipertermia iperpiressia termometro",
        "glic" to "glicemia zucchero diabete stick capillare ipoglicemia iperglicemia",
        "refill" to "riempimento capillare perfusione shock freddo unghia sterno",
        "etco2" to "capnometria co2 anidrde carbonica rcp intubazione msa",
        "gcs" to "coscienza avpu glasgow coma occhi verbale motorio svenimento",
        "pupils" to "pupille perrla occhi diametro miosi midriasi anisocoria fotomotore",
        "pain" to "dolore nrs vas flacc faccine wong baker intensita",
        "fast" to "ictus stroke cincinnati viso braccia linguaggio tempo ischemia",
        "burns" to "ustioni ustione regola del 9 tbsa bruciatura superficie corporea",
        "ped_weight" to "peso stimato pediatrico bambino neonato lattante formula kg"
    )

    // Mappe precalcolate in init
    private val termToGroupWords: Map<String, Set<String>>
    private val dictionaryTerms: List<String>

    init {
        val map = HashMap<String, MutableSet<String>>(256)
        for (group in CONCEPT_GROUPS) {
            val normalizedGroup = group.map { normalizeText(it) }.filter { it.isNotEmpty() }.toSet()
            for (term in normalizedGroup) {
                val bucket = map.getOrPut(term) { LinkedHashSet() }
                bucket.addAll(normalizedGroup)
                val stem = italianStem(term)
                if (stem != term) {
                    map.getOrPut(stem) { LinkedHashSet() }.addAll(normalizedGroup)
                }
            }
        }
        termToGroupWords = map
        dictionaryTerms = map.keys.filter { it.length >= 4 }.distinct()
    }

    data class QueryUnit(
        val token: String,
        val stem: String,
        val synonymTerms: Set<String>,
        val synonymStems: Set<String>,
        val maxFuzzyDist: Int
    )

    class CompiledQuery internal constructor(
        val normQuery: String,
        val compactQuery: String,
        private val units: List<QueryUnit>
    ) {
        val isEmpty: Boolean get() = normQuery.isEmpty()

        /**
         * Restituisce > 0 se il candidato corrisponde alla query (piu' alto = piu' rilevante),
         * 0 se non corrisponde.
         */
        fun score(
            code: String,
            primaryText: String,
            extraKeywords: String = ""
        ): Int {
            if (isEmpty) return 1

            val normCode = code.trim().lowercase(Locale.ITALIAN)
            val compactCode = normCode.filter { it.isLetterOrDigit() }

            // 1. Match diretto su codice
            var codeBonus = 0
            if (normCode == normQuery || (compactQuery.isNotEmpty() && compactCode == compactQuery)) {
                codeBonus = 1200
            } else if (normCode.startsWith(normQuery) || (compactQuery.isNotEmpty() && compactCode.startsWith(compactQuery))) {
                codeBonus = 850
            } else if (normQuery.length >= 2 && (normCode.contains(normQuery) || (compactQuery.length >= 2 && compactCode.contains(compactQuery)))) {
                codeBonus = 500
            }

            if (units.isEmpty()) {
                return codeBonus
            }

            val normPrimary = normalizeText(primaryText)
            val normExtra = normalizeText(extraKeywords)
            val primaryWords = splitWords(normPrimary)
            val extraWords = splitWords(normExtra)
            val allWords = if (extraWords.isEmpty()) primaryWords else primaryWords + extraWords
            val allStems = allWords.mapTo(HashSet()) { italianStem(it) }

            var totalScore = codeBonus
            var matchedUnits = 0

            for (unit in units) {
                val unitScore = scoreUnit(unit, normPrimary, primaryWords, extraWords, allWords, allStems, normCode, compactCode)
                if (unitScore > 0) {
                    matchedUnits++
                    totalScore += unitScore
                } else if (codeBonus == 0) {
                    // Tutte le unita' della query devono trovare riscontro (AND logico)
                    return 0
                }
            }

            // Bonus se la query normalizzata compare letteralmente per esteso nel testo principale
            if (normQuery.length >= 3 && normPrimary.contains(normQuery)) {
                totalScore += 320
            }
            if (matchedUnits == units.size && codeBonus > 0) {
                totalScore += 200
            }

            return totalScore
        }

        private fun scoreUnit(
            unit: QueryUnit,
            normPrimary: String,
            primaryWords: List<String>,
            extraWords: List<String>,
            allWords: List<String>,
            allStems: Set<String>,
            normCode: String,
            compactCode: String
        ): Int {
            val tok = unit.token
            if (tok == normCode || tok == compactCode) return 420
            if (normCode.startsWith(tok) && tok.length >= 2) return 280

            var best = 0

            // Match diretto sulle parole del testo principale
            for (w in primaryWords) {
                when {
                    w == tok -> best = maxOf(best, 300)
                    w.startsWith(tok) -> best = maxOf(best, 240)
                    tok.length >= 4 && w.startsWith(unit.stem) -> best = maxOf(best, 210)
                    tok.length >= 3 && w.contains(tok) -> best = maxOf(best, 160)
                }
                if (best >= 300) return best
            }

            // Match su parole chiave extra / sinonimi dell'item
            for (w in extraWords) {
                when {
                    w == tok -> best = maxOf(best, 200)
                    w.startsWith(tok) -> best = maxOf(best, 175)
                    tok.length >= 4 && w.startsWith(unit.stem) -> best = maxOf(best, 155)
                    tok.length >= 3 && w.contains(tok) -> best = maxOf(best, 125)
                }
            }

            // Match via espansione sinonimi
            if (unit.synonymTerms.isNotEmpty()) {
                for (w in primaryWords) {
                    val wStem = italianStem(w)
                    if (w in unit.synonymTerms || wStem in unit.synonymStems) {
                        best = maxOf(best, 190)
                        break
                    }
                    if (unit.synonymStems.any { s -> s.length >= 4 && w.startsWith(s) }) {
                        best = maxOf(best, 170)
                    }
                }
                if (best < 150) {
                    for (w in extraWords) {
                        val wStem = italianStem(w)
                        if (w in unit.synonymTerms || wStem in unit.synonymStems ||
                            (wStem in allStems && unit.synonymTerms.any { it.length >= 4 && w.startsWith(it) })
                        ) {
                            best = maxOf(best, 145)
                            break
                        }
                    }
                }
            }

            if (best > 0) return best

            // Ultima spiaggia: fuzzy match (typo tolerance) sulle parole reali dell'item
            if (unit.maxFuzzyDist > 0) {
                var minDist = Int.MAX_VALUE
                var isPrimaryHit = false
                for (i in allWords.indices) {
                    val w = allWords[i]
                    if (w.length < 4 || abs(w.length - tok.length) > unit.maxFuzzyDist) continue
                    val dist = damerauLevenshtein(tok, w, unit.maxFuzzyDist)
                    if (dist <= unit.maxFuzzyDist && dist < minDist) {
                        minDist = dist
                        isPrimaryHit = i < primaryWords.size
                        if (minDist == 1 && isPrimaryHit) break
                    }
                }
                if (minDist <= unit.maxFuzzyDist) {
                    return if (isPrimaryHit) 120 - (minDist * 15) else 95 - (minDist * 15)
                }
            }

            // Fallback su substring nella stringa intera
            if (tok.length >= 3 && normPrimary.contains(tok)) return 140

            return 0
        }
    }

    fun compileQuery(rawQuery: String): CompiledQuery {
        val normQuery = normalizeText(rawQuery)
        val compactQuery = normQuery.replace(" ", "")
        if (normQuery.isEmpty()) {
            return CompiledQuery("", "", emptyList())
        }

        val units = ArrayList<QueryUnit>(4)
        var remaining = " $normQuery "

        // Estrae eventuali frasi idiomatiche multi-parola prima di dividere in singoli token
        for ((phrase, targets) in PHRASE_ALIASES) {
            val paddedPhrase = " $phrase "
            if (remaining.contains(paddedPhrase)) {
                remaining = remaining.replace(paddedPhrase, " ")
                val synTerms = LinkedHashSet<String>()
                for (t in targets) {
                    val nt = normalizeText(t)
                    synTerms.add(nt)
                    termToGroupWords[nt]?.let { synTerms.addAll(it) }
                }
                val synStems = synTerms.mapTo(HashSet()) { italianStem(it) }
                val lead = targets.first()
                units.add(
                    QueryUnit(
                        token = lead,
                        stem = italianStem(lead),
                        synonymTerms = synTerms,
                        synonymStems = synStems,
                        maxFuzzyDist = 0
                    )
                )
            }
        }

        val normalizedRemaining = remaining.trim().replace(WHITESPACE_REGEX, " ")
        val rawTokens = splitWords(normalizedRemaining)
        val contentTokens = rawTokens.filterNot { it in STOPWORDS }.ifEmpty { rawTokens }

        for (tok in contentTokens) {
            val stem = italianStem(tok)
            val maxDist = when {
                tok.length >= 7 -> 2
                tok.length >= 4 -> 1
                else -> 0
            }

            val synTerms = LinkedHashSet<String>()
            termToGroupWords[tok]?.let { synTerms.addAll(it) }
            termToGroupWords[stem]?.let { synTerms.addAll(it) }

            // Se nessuna chiave esatta nel dizionario sinonimi, prova recupero fuzzy sulle chiavi dizionario
            if (synTerms.isEmpty() && maxDist > 0) {
                var bestDictDist = Int.MAX_VALUE
                val fuzzyMatches = ArrayList<String>()
                for (dictKey in dictionaryTerms) {
                    if (abs(dictKey.length - tok.length) > maxDist) continue
                    val dist = damerauLevenshtein(tok, dictKey, maxDist)
                    if (dist <= maxDist) {
                        if (dist < bestDictDist) {
                            bestDictDist = dist
                            fuzzyMatches.clear()
                            fuzzyMatches.add(dictKey)
                        } else if (dist == bestDictDist) {
                            fuzzyMatches.add(dictKey)
                        }
                    }
                }
                for (matchedKey in fuzzyMatches) {
                    termToGroupWords[matchedKey]?.let { synTerms.addAll(it) }
                }
            }

            val synStems = synTerms.mapTo(HashSet()) { italianStem(it) }
            units.add(
                QueryUnit(
                    token = tok,
                    stem = stem,
                    synonymTerms = synTerms,
                    synonymStems = synStems,
                    maxFuzzyDist = maxDist
                )
            )
        }

        return CompiledQuery(normQuery, compactQuery, units)
    }

    fun keywordsForClass(code: String): String =
        EXTRA_CLASS_KEYWORDS[code].orEmpty()

    fun keywordsForFound(code: String): String =
        EXTRA_FOUND_KEYWORDS[code].orEmpty()

    fun keywordsForDynamic(code: String): String =
        EXTRA_DYNAMIC_KEYWORDS[code].orEmpty()

    fun keywordsForProcedure(code: String): String =
        EXTRA_PROCEDURE_KEYWORDS[code].orEmpty()

    fun keywordsForLocation(code: String): String =
        EXTRA_LOCATION_KEYWORDS[code].orEmpty()

    fun keywordsForVital(item: VitalReferenceItem): String {
        val extra = EXTRA_KEYWORDS_BY_VITAL_ID[item.id].orEmpty()
        return buildString {
            append(item.shortCode).append(' ')
            append(item.unit).append(' ')
            append(item.adultRange).append(' ')
            append(item.adultNotes).append(' ')
            append(item.pediatricNotes).append(' ')
            item.adultBands.forEach { append(it.label).append(' ').append(it.range).append(' ') }
            item.pediatricBands.forEach { append(it.label).append(' ').append(it.range).append(' ') }
            append(extra)
        }
    }

    fun normalizeText(input: String): String {
        if (input.isBlank()) return ""
        val withSubscripts = input
            .replace('₂', '2')
            .replace('₀', '0')
            .replace('₁', '1')
            .replace('₃', '3')
        val decomposed = Normalizer.normalize(withSubscripts, Normalizer.Form.NFD)
        val ascii = COMBINING_MARKS_REGEX.replace(decomposed, "")
        return NON_ALNUM_SPACE_REGEX
            .replace(ascii.lowercase(Locale.ITALIAN), " ")
            .trim()
            .replace(WHITESPACE_REGEX, " ")
    }

    private fun splitWords(normalizedText: String): List<String> =
        if (normalizedText.isBlank()) emptyList()
        else normalizedText.trim().split(' ').filter { it.isNotEmpty() }

    private fun italianStem(word: String): String {
        if (word.length < 5) return word
        if (word.length >= 6 && (word.endsWith("che") || word.endsWith("chi") || word.endsWith("ghe") || word.endsWith("ghi"))) {
            return word.dropLast(2)
        }
        val last = word.last()
        return if (last == 'a' || last == 'e' || last == 'i' || last == 'o') {
            word.dropLast(1)
        } else {
            word
        }
    }

    /**
     * Distanza Damerau-Levenshtein (OSA) troncata a [maxDist] per gestire errori di battitura
     * e trasposizioni adiacenti (es. "febre" -> "febbre", "conuvlsioni" -> "convulsioni").
     */
    private fun damerauLevenshtein(a: String, b: String, maxDist: Int): Int {
        val m = a.length
        val n = b.length
        if (abs(m - n) > maxDist) return maxDist + 1
        if (m == 0) return n
        if (n == 0) return m

        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in 0..m) dp[i][0] = i
        for (j in 0..n) dp[0][j] = j

        for (i in 1..m) {
            val ai = a[i - 1]
            var rowMin = Int.MAX_VALUE
            for (j in 1..n) {
                val cost = if (ai == b[j - 1]) 0 else 1
                var v = min(
                    min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                )
                if (i > 1 && j > 1 && ai == b[j - 2] && a[i - 2] == b[j - 1]) {
                    v = min(v, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = v
                if (v < rowMin) rowMin = v
            }
            if (rowMin > maxDist) return maxDist + 1
        }
        return dp[m][n]
    }
}
