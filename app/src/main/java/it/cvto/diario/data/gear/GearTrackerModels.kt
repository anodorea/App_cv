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
            id = "chk_pantaloni",
            label = "Pantaloni",
            linkedDpiIds = listOf("dpi_pantaloni")
        ),
        GearChecklistItem(
            id = "chk_gilet",
            label = "Gilet",
            linkedDpiIds = listOf("dpi_gilet")
        ),
        GearChecklistItem(
            id = "chk_giacca",
            label = "Giacca",
            linkedDpiIds = listOf("dpi_giacca")
        ),
        GearChecklistItem(
            id = "chk_pile",
            label = "Pile",
            linkedDpiIds = listOf("dpi_pile")
        )
    )

    fun defaultDpiItems(): List<DpiWashItem> = listOf(
        DpiWashItem(
            id = "dpi_pantaloni",
            name = "Pantaloni",
            washCount = 0,
            maxWashes = 25,
            maintenanceType = GearMaintenanceType.LAVAGGIO.code
        ),
        DpiWashItem(
            id = "dpi_gilet",
            name = "Gilet",
            washCount = 0,
            maxWashes = 25,
            maintenanceType = GearMaintenanceType.LAVAGGIO.code
        ),
        DpiWashItem(
            id = "dpi_giacca",
            name = "Giacca",
            washCount = 0,
            maxWashes = 25,
            maintenanceType = GearMaintenanceType.LAVAGGIO.code
        ),
        DpiWashItem(
            id = "dpi_pile",
            name = "Pile",
            washCount = 0,
            maxWashes = 25,
            maintenanceType = GearMaintenanceType.LAVAGGIO.code
        )
    )

    fun defaultState(): GearTrackerState = GearTrackerState(
        checklist = defaultChecklist(),
        dpiItems = defaultDpiItems(),
        schemaVersion = CURRENT_SCHEMA_VERSION
    )

    fun normalize(state: GearTrackerState): GearTrackerState {
        val sanitizedDpi = state.dpiItems.mapNotNull { item ->
            val cleanId = item.id.trim()
            val cleanName = item.name.trim()
            if (cleanId.isEmpty() || cleanName.isEmpty()) return@mapNotNull null
            item.copy(
                id = cleanId,
                name = cleanName,
                washCount = item.washCount.coerceAtLeast(0),
                maxWashes = item.maxWashes.coerceIn(1, 500),
                lastWashIso = item.lastWashIso.trim(),
                maintenanceType = GearMaintenanceType.fromCode(item.maintenanceType).code
            )
        }
        val existingDpiIds = sanitizedDpi.map { it.id }.toSet()
        val migratedChecklist = state.checklist.mapNotNull { item ->
            val cleanId = item.id.trim()
            val cleanLabel = item.label.trim()
            if (cleanId.isEmpty() || cleanLabel.isEmpty()) return@mapNotNull null
            val rawLinks = if (state.schemaVersion < CURRENT_SCHEMA_VERSION && item.linkedDpiIds.isEmpty()) {
                when (cleanId) {
                    "chk_divisa" -> listOf("dpi_pantaloni", "dpi_polo")
                    "chk_gilet" -> listOf("dpi_gilet", "dpi_giacca")
                    "chk_scarpe" -> listOf("dpi_scarpe")
                    "chk_strumenti" -> listOf("dpi_strumenti")
                    else -> emptyList()
                }
            } else {
                item.linkedDpiIds
            }
            item.copy(
                id = cleanId,
                label = cleanLabel,
                linkedDpiIds = rawLinks.map { it.trim() }.filter { it in existingDpiIds }.distinct()
            )
        }
        return state.copy(
            checklist = migratedChecklist,
            dpiItems = sanitizedDpi,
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
