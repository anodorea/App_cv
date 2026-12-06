package it.cvto.diario.data.gear

import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class GearMaintenanceType(
    val code: String,
    val label: String,
    val pendingLabel: String,
    val actionButtonLabel: String,
    val lastDonePrefix: String,
    val limitReachedMessage: String
) {
    LAVAGGIO(
        code = "LAVAGGIO",
        label = "Lavaggio",
        pendingLabel = "Da lavare",
        actionButtonLabel = "+1 lavaggio",
        lastDonePrefix = "Ultimo lavaggio",
        limitReachedMessage = "Limite lavaggi raggiunto — verifica rifrangenza"
    ),
    SANIFICAZIONE(
        code = "SANIFICAZIONE",
        label = "Sanificazione",
        pendingLabel = "Da sanificare",
        actionButtonLabel = "+1 sanificazione",
        lastDonePrefix = "Ultima sanificazione",
        limitReachedMessage = "Limite cicli raggiunto — verifica integrità"
    ),
    CONTROLLO(
        code = "CONTROLLO",
        label = "Controllo",
        pendingLabel = "Da controllare",
        actionButtonLabel = "+1 controllo",
        lastDonePrefix = "Ultimo controllo",
        limitReachedMessage = "Controllo / sostituzione consigliata"
    );

    companion object {
        fun fromCode(code: String?): GearMaintenanceType =
            entries.firstOrNull { it.code == code } ?: LAVAGGIO
    }
}

@Serializable
data class GearChecklistItem(
    val id: String,
    val label: String,
    val checked: Boolean = false,
    val linkedDpiIds: List<String> = emptyList()
)

@Serializable
data class DpiWashItem(
    val id: String,
    val name: String,
    val washCount: Int = 0,
    val maxWashes: Int = 25,
    val lastWashIso: String = "",
    val maintenanceType: String = GearMaintenanceType.LAVAGGIO.code,
    val needsMaintenance: Boolean = false
)

@Serializable
data class GearTrackerState(
    val checklist: List<GearChecklistItem> = emptyList(),
    val dpiItems: List<DpiWashItem> = emptyList(),
    val schemaVersion: Int = 1
)

object GearTrackerStore {
    private const val KEY_GEAR_TRACKER_JSON = "gear_tracker_json"
    private const val CURRENT_SCHEMA_VERSION = 2

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun defaultChecklist(): List<GearChecklistItem> = listOf(
        GearChecklistItem(
            id = "chk_divisa",
            label = "Divisa completa (pantaloni + polo/felpa)",
            linkedDpiIds = listOf("dpi_pantaloni", "dpi_polo")
        ),
        GearChecklistItem(
            id = "chk_gilet",
            label = "Gilet / Giacca alta visibilità",
            linkedDpiIds = listOf("dpi_gilet", "dpi_giacca")
        ),
        GearChecklistItem(
            id = "chk_scarpe",
            label = "Scarpe antinfortunistiche",
            linkedDpiIds = listOf("dpi_scarpe")
        ),
        GearChecklistItem(id = "chk_tesserino", label = "Tesserino socio & certificazioni"),
        GearChecklistItem(
            id = "chk_strumenti",
            label = "Stetoscopio / Forbici Robin / Torcia",
            linkedDpiIds = listOf("dpi_strumenti")
        ),
        GearChecklistItem(id = "chk_powerbank", label = "Caricabatterie / Powerbank"),
        GearChecklistItem(id = "chk_acqua", label = "Acqua / Spuntino")
    )

    fun defaultDpiItems(): List<DpiWashItem> = listOf(
        DpiWashItem(
            id = "dpi_pantaloni",
            name = "Pantaloni alta visibilità",
            washCount = 0,
            maxWashes = 25,
            maintenanceType = GearMaintenanceType.LAVAGGIO.code
        ),
        DpiWashItem(
            id = "dpi_gilet",
            name = "Gilet alta visibilità",
            washCount = 0,
            maxWashes = 25,
            maintenanceType = GearMaintenanceType.LAVAGGIO.code
        ),
        DpiWashItem(
            id = "dpi_giacca",
            name = "Giacca alta visibilità",
            washCount = 0,
            maxWashes = 25,
            maintenanceType = GearMaintenanceType.LAVAGGIO.code
        ),
        DpiWashItem(
            id = "dpi_polo",
            name = "Polo / Maglia divisa",
            washCount = 0,
            maxWashes = 50,
            maintenanceType = GearMaintenanceType.LAVAGGIO.code
        ),
        DpiWashItem(
            id = "dpi_scarpe",
            name = "Scarpe antinfortunistiche",
            washCount = 0,
            maxWashes = 40,
            maintenanceType = GearMaintenanceType.SANIFICAZIONE.code
        ),
        DpiWashItem(
            id = "dpi_strumenti",
            name = "Stetoscopio / Forbici / Torcia",
            washCount = 0,
            maxWashes = 50,
            maintenanceType = GearMaintenanceType.CONTROLLO.code
        )
    )

    fun defaultState(): GearTrackerState = GearTrackerState(
        checklist = defaultChecklist(),
        dpiItems = defaultDpiItems(),
        schemaVersion = CURRENT_SCHEMA_VERSION
    )

    fun normalize(state: GearTrackerState): GearTrackerState {
        if (state.schemaVersion >= CURRENT_SCHEMA_VERSION) return state
        val existingDpiIds = state.dpiItems.map { it.id }.toSet()
        val migratedChecklist = state.checklist.map { item ->
            if (item.linkedDpiIds.isNotEmpty()) {
                item
            } else {
                val autoLinks = when (item.id) {
                    "chk_divisa" -> listOf("dpi_pantaloni", "dpi_polo").filter { it in existingDpiIds }
                    "chk_gilet" -> listOf("dpi_gilet", "dpi_giacca").filter { it in existingDpiIds }
                    "chk_scarpe" -> listOf("dpi_scarpe").filter { it in existingDpiIds }
                    "chk_strumenti" -> listOf("dpi_strumenti").filter { it in existingDpiIds }
                    else -> emptyList()
                }
                if (autoLinks.isNotEmpty()) item.copy(linkedDpiIds = autoLinks) else item
            }
        }
        return state.copy(
            checklist = migratedChecklist,
            schemaVersion = CURRENT_SCHEMA_VERSION
        )
    }

    fun load(prefs: SharedPreferences): GearTrackerState {
        val raw = prefs.getString(KEY_GEAR_TRACKER_JSON, null)
        if (raw.isNullOrBlank()) return defaultState()
        val decoded = runCatching {
            json.decodeFromString<GearTrackerState>(raw)
        }.getOrElse {
            return defaultState()
        }
        val normalized = normalize(decoded)
        if (normalized != decoded) {
            save(prefs, normalized)
        }
        return normalized
    }

    fun save(prefs: SharedPreferences, state: GearTrackerState) {
        val encoded = json.encodeToString(state)
        prefs.edit().putString(KEY_GEAR_TRACKER_JSON, encoded).apply()
    }

    fun newId(prefix: String): String = "${prefix}_${System.currentTimeMillis()}_${(100..999).random()}"
}
