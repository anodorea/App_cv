package it.cvto.diario.data.catalog

enum class SeverityCode(val code: String, val label: String) {
    BIANCO(code = "Bianco", label = "Bianco"),
    VERDE(code = "Verde", label = "Verde"),
    GIALLO(code = "Giallo", label = "Giallo"),
    ROSSO(code = "Rosso", label = "Rosso");

    companion object {
        fun fromCode(value: String?): SeverityCode =
            entries.firstOrNull { it.code.equals(value, ignoreCase = true) } ?: VERDE
    }
}

enum class ReturnOutcomeCode(val code: String, val label: String) {
    NONE(code = "", label = "Non specificato"),
    BIANCO(code = "Bianco", label = "Bianco"),
    VERDE(code = "Verde", label = "Verde"),
    GIALLO(code = "Giallo", label = "Giallo"),
    ROSSO(code = "Rosso", label = "Rosso"),
    NERO(code = "Nero", label = "Nero");

    companion object {
        fun fromCode(value: String?): ReturnOutcomeCode = when {
            value.equals("Deceduto", ignoreCase = true) -> NERO
            else -> entries.firstOrNull { it.code.equals(value, ignoreCase = true) } ?: NONE
        }
    }
}

enum class LocationCode(val code: String, val phonetic: String, val label: String) {
    S(code = "S", phonetic = "Sierra", label = "Strada"),
    P(code = "P", phonetic = "Papa", label = "Luogo / esercizio pubblico"),
    Y(code = "Y", phonetic = "Yankee", label = "Impianto sportivo"),
    K(code = "K", phonetic = "Kilo", label = "Casa"),
    L(code = "L", phonetic = "Lima", label = "Lavoro"),
    Q(code = "Q", phonetic = "Quebec", label = "Scuola"),
    Z(code = "Z", phonetic = "Zulu", label = "Altro luogo");

    companion object {
        fun fromCode(value: String?): LocationCode? =
            entries.firstOrNull { it.code.equals(value, ignoreCase = true) }
    }
}

data class PathologyClass(val code: String, val label: String)

data class FoundPathology(val code: String, val classCode: String, val label: String)

data class DynamicCode(val code: String, val label: String)

data class ProcedureCode(val code: String, val label: String, val isAdvanced: Boolean = false)

object Codici118Catalog {

    val pathologyClasses: List<PathologyClass> = listOf(
        PathologyClass("01", "Traumatica"),
        PathologyClass("02", "Cardiocircolatoria"),
        PathologyClass("03", "Respiratoria"),
        PathologyClass("04", "Neurologica"),
        PathologyClass("05", "Psichiatrica"),
        PathologyClass("06", "Neoplastica"),
        PathologyClass("07", "Intossicazione"),
        PathologyClass("08", "Metabolica"),
        PathologyClass("09", "Gastroenterologica"),
        PathologyClass("10", "Urologica"),
        PathologyClass("11", "Oculistica"),
        PathologyClass("12", "Otorinolaringoiatrica"),
        PathologyClass("13", "Dermatologica"),
        PathologyClass("14", "Ostetrico-ginecologica"),
        PathologyClass("15", "Infettiva"),
        PathologyClass("19", "Altra patologia"),
        PathologyClass("20", "Patologia non identificata")
    )

    val foundPathologies: List<FoundPathology> = listOf(
        FoundPathology("001", "01", "addome"),
        FoundPathology("002", "01", "amputazione"),
        FoundPathology("003", "01", "arti"),
        FoundPathology("004", "01", "contusione"),
        FoundPathology("005", "01", "cranio"),
        FoundPathology("006", "01", "emorragia"),
        FoundPathology("007", "01", "ferita"),
        FoundPathology("008", "01", "folgorazione/elettrocuzione"),
        FoundPathology("009", "01", "frattura"),
        FoundPathology("010", "01", "frattura di femore"),
        FoundPathology("011", "01", "lesione agli occhi"),
        FoundPathology("012", "01", "lesione da freddo"),
        FoundPathology("013", "01", "politraumatismo"),
        FoundPathology("014", "01", "rachide"),
        FoundPathology("015", "01", "torace"),
        FoundPathology("016", "01", "ustione"),
        FoundPathology("017", "01", "altra traumatica"),

        FoundPathology("021", "02", "arresto cardiocircolatorio"),
        FoundPathology("022", "02", "cardiopalmo/aritmia"),
        FoundPathology("023", "02", "crisi ipertensiva"),
        FoundPathology("024", "02", "dolore toracico < 2 H"),
        FoundPathology("024.1", "02", "dolore toracico 2 - 12 H"),
        FoundPathology("024.2", "02", "dolore toracico 12 - 24 H"),
        FoundPathology("024.3", "02", "dolore toracico > 24 H"),
        FoundPathology("025", "02", "scompenso cardiocircolatorio"),
        FoundPathology("026", "02", "sindrome coronarica acuta < 2 H"),
        FoundPathology("026.1", "02", "sindrome coronarica acuta 2 - 12 H"),
        FoundPathology("026.2", "02", "sindrome coronarica acuta 12 - 24 H"),
        FoundPathology("026.3", "02", "sindrome coronarica acuta > 24 H"),
        FoundPathology("027", "02", "altra cardiocircolatoria"),

        FoundPathology("031", "03", "corpo estraneo"),
        FoundPathology("032", "03", "crisi asmatica"),
        FoundPathology("033", "03", "distress respiratorio"),
        FoundPathology("034", "03", "immersione/sommersione"),
        FoundPathology("035", "03", "insufficienza respiratoria cronica"),
        FoundPathology("036", "03", "altra respiratoria"),

        FoundPathology("041", "04", "cefalea"),
        FoundPathology("042", "04", "coma"),
        FoundPathology("043", "04", "convulsioni"),
        FoundPathology("044", "04", "decadimento psichico"),
        FoundPathology("045", "04", "ictus < 3 H"),
        FoundPathology("046", "04", "ictus > 3 H"),
        FoundPathology("047", "04", "perdita di coscienza"),
        FoundPathology("048", "04", "altra neurologica"),

        FoundPathology("051", "05", "agitazione psicomotoria"),
        FoundPathology("052", "05", "tentato suicidio"),
        FoundPathology("053", "05", "altra psichiatrica"),

        FoundPathology("061", "06", "neoplastica"),

        FoundPathology("071", "07", "alimenti"),
        FoundPathology("072", "07", "farmaci"),
        FoundPathology("073", "07", "intossicazione etilica"),
        FoundPathology("074", "07", "ossido di carbonio"),
        FoundPathology("075", "07", "overdose/stupefacenti"),
        FoundPathology("076", "07", "sostanze chimiche"),
        FoundPathology("077", "07", "altra intossicazione"),

        FoundPathology("081", "08", "iperglicemia"),
        FoundPathology("082", "08", "ipoglicemia"),
        FoundPathology("083", "08", "altro"),

        FoundPathology("091", "09", "dolore addominale"),
        FoundPathology("092", "09", "emorragia digestiva"),
        FoundPathology("093", "09", "altro"),

        FoundPathology("101", "10", "colica renale"),
        FoundPathology("102", "10", "ritenzione urinaria"),
        FoundPathology("103", "10", "altro"),

        FoundPathology("111", "11", "ferita penetrante occhio"),
        FoundPathology("112", "11", "altro"),

        FoundPathology("121", "12", "corpo estraneo"),
        FoundPathology("122", "12", "epistassi"),
        FoundPathology("123", "12", "altro"),

        FoundPathology("131", "13", "parassitosi"),
        FoundPathology("132", "13", "allergia reazione orticaloide"),
        FoundPathology("133", "13", "altro"),

        FoundPathology("141", "14", "metrorragia"),
        FoundPathology("142", "14", "minaccia aborto"),
        FoundPathology("143", "14", "parto"),
        FoundPathology("144", "14", "altro"),

        FoundPathology("151", "15", "stato febbrile"),
        FoundPathology("152", "15", "altro"),

        FoundPathology("191", "19", "NBCR (catastrofe o emergenza nucleare, batteriologica, chimica o radioattiva)"),
        FoundPathology("192", "19", "stato febbrile"),
        FoundPathology("193", "19", "allergia-laringospasmo"),
        FoundPathology("194", "19", "allergia-shock anafilattico"),
        FoundPathology("195", "19", "altra patologia"),

        FoundPathology("201", "20", "patologia non identificata")
    )

    // max 2
    val dynamics: List<DynamicCode> = listOf(
        DynamicCode("01", "aggressione"),
        DynamicCode("02", "arma bianca"),
        DynamicCode("03", "arma da fuoco"),
        DynamicCode("04", "esplosione"),
        DynamicCode("05", "incastrato"),
        DynamicCode("06", "incidente auto"),
        DynamicCode("07", "incidente bicicletta"),
        DynamicCode("08", "incidente mezzo pesante"),
        DynamicCode("09", "incidente moto"),
        DynamicCode("10", "incidente pedone"),
        DynamicCode("11", "incendio"),
        DynamicCode("12", "morso di animale"),
        DynamicCode("13", "precipitato < 3 mt"),
        DynamicCode("14", "precipitato > 3 mt"),
        DynamicCode("15", "proiettato"),
        DynamicCode("16", "soccorso a persona"),
        DynamicCode("17", "tuffo/immersione"),
        DynamicCode("18", "violenza sessuale"),
        DynamicCode("19", "altra dinamica"),
        DynamicCode("20", "non definita")
    )

    val procedures: List<ProcedureCode> = listOf(
        // base
        ProcedureCode("03", "Aspirazione secreti", false),
        ProcedureCode("04", "Bendaggio arti", false),
        ProcedureCode("07", "Clampaggio e taglio cordone ombelicale dopo il parto", false),
        ProcedureCode("09", "Controllo saturazione O2", false),
        ProcedureCode("10", "Controllo emorragia esterna", false),
        ProcedureCode("11", "Controllo pneumotorace (pnx) aperto", false),
        ProcedureCode("14", "Defibrillazione semiautomatica", false),
        ProcedureCode("15", "Determinazione CO ambientale", false),
        ProcedureCode("16", "Disostruzione vie aeree", false),
        ProcedureCode("23", "Elettrocardiogramma", false),
        ProcedureCode("27", "Estricazione di incastrati", false),
        ProcedureCode("30", "Gestione paziente in agitazione psicomotoria", false),
        ProcedureCode("31", "Gestione paziente in agitazione psicomotoria (in crisi)", false),
        ProcedureCode("32", "Glicemia su sangue capillare", false),
        ProcedureCode("37", "Immobilizzazione arti", false),
        ProcedureCode("38", "Immobilizzazione colonna con collare cervicale", false),
        ProcedureCode("39", "Immobilizzazione colonna con estricatore", false),
        ProcedureCode("41", "Immobilizzazione colonna con tavola spinale", false),
        ProcedureCode("EM93.59.2", "Immobilizzazione colonna con materassino a depressione", false),
        ProcedureCode("45", "Massaggio cardiaco esterno a torace chiuso", false),
        ProcedureCode("47", "Medicazioni varie", false),
        ProcedureCode("48", "Monitoraggio della pressione arteriosa sistemica", false),
        ProcedureCode("51", "Prevenzione ipotermia", false),
        ProcedureCode("55", "Rianimazione cardiopolmonare di base", false),
        ProcedureCode("65", "Somministrazione ossigeno", false),
        ProcedureCode("66", "Supporto psicologico al paziente", false),
        ProcedureCode("73", "Ventilazione con pallone autoespansibile", false),

        // advanced
        ProcedureCode("EM93.90", "Respirazione a pressione positiva continua (CPAP)", true),
        ProcedureCode("EM93.94", "Somministrazione farmaci con aerosol", true),
        ProcedureCode("EM96.01", "Inserzione tubo nasotracheale / nasofaringeo", true),
        ProcedureCode("EM96.02", "Inserzione tubo orotracheale (IOT)", true),
        ProcedureCode("EM96.02.1", "Inserzione tubo o maschera laringea (presidio sovraglottico)", true),
        ProcedureCode("EM96.04", "Inserzione tubo endotracheale", true),
        ProcedureCode("EM96.70", "Ventilazione meccanica", true),
        ProcedureCode("EM31.1", "Cricotiroidotomia", true),
        ProcedureCode("EM98.14", "Rimozione corpo estraneo laringe", true),
        ProcedureCode("EM98.15", "Rimozione corpo estraneo trachea", true),
        ProcedureCode("EM93.57.1", "Medicazione di ustioni", true),
        ProcedureCode("EM79.70", "Riduzione chiusa di lussazione", true),
        ProcedureCode("EM89.65", "Emogasanalisi arteriosa", true),
        ProcedureCode("EM89.65.4", "Capnometria (EtCO2)", true),
        ProcedureCode("EM89.66", "Prelievo sangue venoso per determinazione CO", true),
        ProcedureCode("EM89.7", "Visita medica generale", true),
        ProcedureCode("EM99.18", "Accesso venoso periferico", true),
        ProcedureCode("EM38.93", "Accesso venoso centrale", true),
        ProcedureCode("EM99.29.1", "Accesso intraosseo", true),
        ProcedureCode("EM99.29.0", "Infusione intraossea per liquidi e farmaci", true),
        ProcedureCode("EM99.2", "Iniezione o infusione di farmaci e liquidi", true),
        ProcedureCode("EM99.16", "Somministrazione elettroliti", true),
        ProcedureCode("EM99.17", "Somministrazione insulina", true),
        ProcedureCode("EM99.19", "Somministrazione anticoagulanti", true),
        ProcedureCode("EM99.23", "Somministrazione steroidi", true),
        ProcedureCode("EM99.10", "Trombolisi", true),
        ProcedureCode("EM99.01", "Trasfusioni e somministrazione emoderivati", true),
        ProcedureCode("EM96.07", "Posizionamento sondino nasogastrico", true),
        ProcedureCode("EM96.33", "Gastrolusi", true),
        ProcedureCode("EM99.62", "Terapie cardiache elettriche (cardioversione / pacing / defib. manuale)", true),
        ProcedureCode("EM99.64", "Massaggio carotideo", true),
        ProcedureCode("EM99.81", "Ipotermia terapeutica", true),
        ProcedureCode("EM99.84.1", "Decontaminazione singola (NBCR)", true),
        ProcedureCode("EM99.99.8", "Trasmissione dati (telemedicina / ECG)", true),
        ProcedureCode("EM00.00", "Altra prestazione", true)
    )

    val proceduresByPathologyClass: Map<String, List<String>> = mapOf(
        "01" to listOf("04", "10", "11", "27", "37", "38", "39", "41", "EM93.59.2", "47", "51", "65", "66", "EM99.18", "EM99.2", "EM99.29.1", "EM96.02"),
        "02" to listOf("09", "14", "23", "45", "48", "55", "65", "66", "73", "EM99.18", "EM99.2", "EM99.10", "EM99.62", "EM96.02", "EM96.70", "EM89.65.4"),
        "03" to listOf("03", "09", "11", "16", "48", "65", "66", "73", "EM93.90", "EM93.94", "EM96.02", "EM96.02.1", "EM96.70", "EM89.65", "EM89.65.4"),
        "04" to listOf("03", "09", "16", "32", "48", "65", "66", "73", "EM99.18", "EM99.2", "EM96.02", "EM99.10"),
        "05" to listOf("30", "31", "48", "66", "EM99.18", "EM99.2"),
        "06" to listOf("09", "48", "65", "66", "EM99.18", "EM99.2"),
        "07" to listOf("03", "09", "15", "16", "32", "48", "65", "66", "73", "EM99.18", "EM99.2", "EM99.84.1"),
        "08" to listOf("09", "32", "48", "65", "66", "EM99.18", "EM99.2"),
        "09" to listOf("09", "48", "66", "EM99.18", "EM99.2"),
        "10" to listOf("09", "48", "66", "EM99.18", "EM99.2"),
        "11" to listOf("47", "66"),
        "12" to listOf("03", "10", "47", "66"),
        "13" to listOf("47", "51", "66", "EM99.18", "EM99.2"),
        "14" to listOf("07", "09", "48", "51", "65", "66", "EM99.18", "EM99.2"),
        "15" to listOf("09", "48", "65", "66", "EM99.18", "EM99.2"),
        "19" to listOf("09", "32", "48", "51", "65", "66", "EM99.18", "EM99.2"),
        "20" to listOf("09", "32", "48", "51", "65", "66", "EM99.99.8")
    )

    private val classesByCode: Map<String, PathologyClass> = pathologyClasses.associateBy { it.code }
    private val foundByCode: Map<String, FoundPathology> = foundPathologies.associateBy { it.code }
    private val foundByClass: Map<String, List<FoundPathology>> = foundPathologies.groupBy { it.classCode }
    private val dynamicsByCode: Map<String, DynamicCode> = dynamics.associateBy { it.code }
    private val proceduresByCode: Map<String, ProcedureCode> = procedures.associateBy { it.code }
    private val baseProcedures: List<ProcedureCode> = procedures.filter { !it.isAdvanced }
    private val baseProceduresByClass: Map<String, List<ProcedureCode>> =
        proceduresByPathologyClass.mapValues { (_, codes) ->
            codes.mapNotNull { proceduresByCode[it] }.filter { !it.isAdvanced }
        }

    fun proceduresFor(includeAdvanced: Boolean): List<ProcedureCode> =
        if (includeAdvanced) procedures else baseProcedures

    fun findClass(code: String?): PathologyClass? =
        if (code == null) null else classesByCode[code]

    fun findFoundPathology(code: String?): FoundPathology? =
        if (code == null) null else foundByCode[code]

    fun foundPathologiesForClass(classCode: String?): List<FoundPathology> =
        if (classCode.isNullOrBlank()) foundPathologies
        else foundByClass[classCode].orEmpty()

    fun findDynamic(code: String?): DynamicCode? =
        if (code == null) null else dynamicsByCode[code]

    fun findProcedure(code: String?): ProcedureCode? =
        if (code == null) null else proceduresByCode[code]

    fun baseProceduresForPathologyClass(classCode: String): List<ProcedureCode> =
        baseProceduresByClass[classCode].orEmpty()
}
