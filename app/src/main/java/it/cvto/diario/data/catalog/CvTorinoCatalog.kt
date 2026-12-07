package it.cvto.diario.data.catalog

enum class VolontarioRole(
    val code: String,
    val label: String,
    val shortLabel: String,
    val subtitle: String
) {
    AGGREGATO(
        code = "AGGREGATO",
        label = "Aggregato",
        shortLabel = "Aggregato",
        subtitle = "Osservatore / aiutante"
    ),
    TPP(
        code = "TPP",
        label = "TPP — Tirocinio Pratico Protetto",
        shortLabel = "TPP",
        subtitle = "100 ore post-esame teorico"
    ),
    MILITE(
        code = "MILITE",
        label = "Milite Soccorritore",
        shortLabel = "Milite",
        subtitle = "Soccorritore 118 effettivo"
    ),
    AUTISTA(
        code = "AUTISTA",
        label = "Autista Soccorritore",
        shortLabel = "Autista",
        subtitle = "Abilitazione guida mezzi 118"
    );

    companion object {
        fun fromCode(code: String?): VolontarioRole = when (code?.trim()) {
            "AGGREGATO", "Tirocinante" -> AGGREGATO
            "TPP" -> TPP
            "AUTISTA", "Autista" -> AUTISTA
            "MILITE", "Soccorritore", "Capo Squadra" -> MILITE
            else -> MILITE
        }
    }
}

enum class VehicleType(val label: String, val radioName: String, val shortLabel: String) {
    MSB(label = "Base (MSB)", radioName = "MSB", shortLabel = "MSB"),
    MSA1(label = "Avanzata MSA1 (India)", radioName = "India", shortLabel = "MSA1"),
    MSA2(label = "Avanzata MSA2 (Tango)", radioName = "Tango", shortLabel = "MSA2"),
    SECONDARI(label = "Secondari (Trasporti)", radioName = "Secondari", shortLabel = "Secondari"),
    ASSISTENZA(label = "Assistenza sanitaria", radioName = "Assistenza", shortLabel = "Assistenza")
}

data class StationPreset(
    val code: String,
    val vehicleType: VehicleType,
    val location: String,
    val notes: String
)

enum class EquipmentCategory(val label: String) {
    BASE_TRASPORTO("Base — Immobilizzazione e Trasporto"),
    BASE_VIE_AEREE("Base — Vie Aeree, O2 e DAE"),
    AVANZATA("Avanzata (MSA1 / MSA2)"),
    ALTRO("Personalizzati")
}

data class EquipmentPreset(
    val id: String,
    val name: String,
    val category: EquipmentCategory,
    val isAdvanced: Boolean
)

object CvTorinoCatalog {
    val stations: List<StationPreset> = listOf(
        StationPreset(code = "003", vehicleType = VehicleType.MSA1, location = "Sede CV TO", notes = "H24"),
        StationPreset(code = "007", vehicleType = VehicleType.MSA2, location = "Sede CV TO", notes = "H24"),
        StationPreset(code = "011", vehicleType = VehicleType.MSA2, location = "Sede CV TO", notes = "H24"),
        StationPreset(code = "055", vehicleType = VehicleType.MSA2, location = "CTO", notes = "H24 (distaccata)"),
        StationPreset(code = "360", vehicleType = VehicleType.MSB, location = "Sede CV TO", notes = "Estemporanea"),
        StationPreset(code = "400", vehicleType = VehicleType.MSB, location = "Sede CV TO", notes = "H24"),
        StationPreset(code = "410", vehicleType = VehicleType.MSB, location = "Sede CV TO", notes = "H24"),
        StationPreset(code = "430", vehicleType = VehicleType.MSB, location = "Sede CV TO", notes = "H24"),
        StationPreset(
            code = "Secondari",
            vehicleType = VehicleType.SECONDARI,
            location = "Trasporti interospedalieri",
            notes = "Ospedale ↔ Ospedale"
        )
    )

    val equipment: List<EquipmentPreset> = listOf(
        // Base — Immobilizzazione e trasporto
        EquipmentPreset("telo_portaferiti", "Telo portaferiti a 6 maniglie (coltrino)", EquipmentCategory.BASE_TRASPORTO, false),
        EquipmentPreset("barella_cinghie", "Barella", EquipmentCategory.BASE_TRASPORTO, false),
        EquipmentPreset("barella_cucchiaio", "Barella atraumatica a cucchiaio (3 cinghie)", EquipmentCategory.BASE_TRASPORTO, false),
        EquipmentPreset("sedia_portantina", "Sedia portantina pieghevole", EquipmentCategory.BASE_TRASPORTO, false),
        EquipmentPreset("tavola_spinale", "Tavola spinale (ragno, fermacapo e fionde)", EquipmentCategory.BASE_TRASPORTO, false),
        EquipmentPreset("ked", "Estricatore per traumatizzati (KED)", EquipmentCategory.BASE_TRASPORTO, false),
        EquipmentPreset("collari_cervicali", "Set collari cervicali", EquipmentCategory.BASE_TRASPORTO, false),
        EquipmentPreset("steccobende", "Steccobende a depressione", EquipmentCategory.BASE_TRASPORTO, false),
        EquipmentPreset("pedimate", "Pedimate", EquipmentCategory.BASE_TRASPORTO, false),

        // Base — Vie Aeree, O2 e DAE
        EquipmentPreset("ossigeno_o2", "Ossigeno (bombole fisse / portatili)", EquipmentCategory.BASE_VIE_AEREE, false),
        EquipmentPreset("aspiratore", "Aspiratore portatile a batteria", EquipmentCategory.BASE_VIE_AEREE, false),
        EquipmentPreset("ambu", "Ambu", EquipmentCategory.BASE_VIE_AEREE, false),
        EquipmentPreset("dae", "DAE (Defibrillatore Semiautomatico)", EquipmentCategory.BASE_VIE_AEREE, false),

        // Avanzata (MSA1 / MSA2) — solo azioni di competenza del soccorritore
        EquipmentPreset("lp15_base", "Monitoraggio base LP15", EquipmentCategory.AVANZATA, true),
        EquipmentPreset("lp15_12dev", "Monitoraggio 12 derivazioni LP15", EquipmentCategory.AVANZATA, true),
        EquipmentPreset("deflussaggio", "Deflussaggio", EquipmentCategory.AVANZATA, true),
        EquipmentPreset("lucas3", "Lucas", EquipmentCategory.AVANZATA, true),
        EquipmentPreset("controllo_glicemia", "Controllo glicemia", EquipmentCategory.AVANZATA, true)
    )

    private val legacyEquipmentNames: Map<String, String> = mapOf(
        "lp15_ecg12" to "Monitoraggio 12 derivazioni LP15",
        "accessi_venosi" to "Deflussaggio",
        "cpap_ventilatore" to "CPAP / Ventilatore",
        "set_intubazione" to "Set intubazione",
        "LUCAS 3" to "Lucas",
        "Barella con cinghie di sicurezza" to "Barella"
    )

    private val legacyAdvancedKeys: Set<String> = setOf(
        "lp15_ecg12",
        "accessi_venosi",
        "cpap_ventilatore",
        "set_intubazione",
        "Monitoraggio base LP15",
        "Monitoraggio 12 derivazioni LP15",
        "Deflussaggio",
        "Lucas",
        "LUCAS 3",
        "Controllo glicemia"
    )

    val defaultRoles: List<String> = listOf(
        "Soccorritore",
        "Autista",
        "Capo Squadra",
        "Tirocinante"
    )

    val assistenzaStations: List<String> = listOf(
        "MSA",
        "MSB",
        "PMA",
        "SAP"
    )

    private val stationsByCode: Map<String, StationPreset> =
        stations.associateBy { it.code.uppercase() }
    private val equipmentById: Map<String, EquipmentPreset> =
        equipment.associateBy { it.id }
    private val equipmentByName: Map<String, EquipmentPreset> =
        equipment.associateBy { it.name }

    fun findStation(code: String): StationPreset? =
        stationsByCode[code.trim().uppercase()]

    fun equipmentNameForKey(key: String): String =
        (equipmentById[key] ?: equipmentByName[key])?.name
            ?: legacyEquipmentNames[key]
            ?: key

    fun isAdvancedEquipmentKey(key: String, customAdvancedNames: Set<String> = emptySet()): Boolean {
        val preset = equipmentById[key] ?: equipmentByName[key]
        if (preset != null) return preset.isAdvanced
        if (key in legacyAdvancedKeys) return true
        return key in customAdvancedNames
    }
}
