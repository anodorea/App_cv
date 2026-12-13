package it.cvto.diario.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import it.cvto.diario.data.catalog.VehicleType
import it.cvto.diario.data.schedule.ShiftKind

const val SECONDARY_TRIP_SEVERITY = "SECONDARIO"

enum class ShiftStatus(val code: String, val label: String) {
    PROGRAMMATA("PROGRAMMATA", "Programmata"),
    COMPLETATA("COMPLETATA", "Completata"),
    SALTATA("SALTATA", "Assente / Saltata");

    companion object {
        fun fromCode(code: String?): ShiftStatus =
            entries.firstOrNull { it.code == code } ?: PROGRAMMATA
    }
}

enum class ServiceBucket {
    BASE,
    AVANZATA,
    SECONDARI,
    ASSISTENZA
}

enum class ShiftGridCategory {
    EMPTY,
    GRAY_UNASSIGNED_OR_ABSENT,
    BASE_BLUE,
    AVANZATA_RED,
    SECONDARI_GREEN,
    ASSISTENZA_VIOLET
}

enum class WalletCategory(val code: String, val label: String) {
    TESSERA_SOCCORRITORE("TESSERA_SOCCORRITORE", "Socio Volontario / Soccorritore"),
    AUTORIZZAZIONE_AED("AUTORIZZAZIONE_AED", "Autorizzazione AED / DAE"),
    BLSD("BLSD", "Brevetto BLSD"),
    LUCAS("LUCAS", "Brevetto LUCAS"),
    PHTLS_FR("PHTLS_FR", "Brevetto PHTLS-FR"),
    CERTIFICAZIONE("CERTIFICAZIONE", "Certificazioni / Corsi"),
    PATENTE("PATENTE", "Patente / Abilitazione"),
    ALTRO("ALTRO", "Altro documento");

    companion object {
        fun fromCode(code: String?): WalletCategory = when (code) {
            "DAE_BLSD" -> AUTORIZZAZIONE_AED
            else -> entries.firstOrNull { it.code == code } ?: ALTRO
        }
    }
}

@Entity(tableName = "shifts")
data class ShiftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateIso: String,       // YYYY-MM-DD
    val kind: String,          // ShiftKind.code
    val startTime: String,     // HH:mm
    val endTime: String,       // HH:mm
    val role: String,
    val status: String,        // ShiftStatus.code
    val supportSquad: String = "", // es. "Squadra 4" se in supporto ad altra squadra
    val notes: String = ""
)

@Entity(
    tableName = "shift_stations",
    foreignKeys = [
        ForeignKey(
            entity = ShiftEntity::class,
            parentColumns = ["id"],
            childColumns = ["shiftId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["shiftId"])]
)
data class ShiftStationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val shiftId: Long,
    val stationCode: String,   // es. "410", "011", oppure nome personalizzato
    val vehicleType: String,   // MSB / MSA1 / MSA2
    val location: String,
    val startTime: String = "",
    val endTime: String = "",
    val checklistDone: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "interventions",
    foreignKeys = [
        ForeignKey(
            entity = ShiftEntity::class,
            parentColumns = ["id"],
            childColumns = ["shiftId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["shiftId"])]
)
data class InterventionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val shiftId: Long,
    val stationCode: String = "",
    val severity: String,                   // Codice chiamata: Bianco / Verde / Giallo / Rosso
    val presumedClassCode: String = "",     // Tabella A
    val foundPathologyCode: String = "",    // Tabella B
    val dynamicsCsv: String = "",           // Tabella C (max 2 codici separati da virgola)
    val proceduresCsv: String = "",         // Tabella D (codici separati da virgola)
    val equipmentCsv: String = "",          // ID o nomi presidi separati da virgola
    val returnOutcome: String = "",         // Codice rientro (Bianco/Verde/Giallo/Rosso/Nero)
    val locationCode: String = "",          // Localita (S/P/Y/K/L/Q/Z)
    val notes: String = ""
) {
    val isSecondaryTrip: Boolean
        get() = severity == SECONDARY_TRIP_SEVERITY
}

@Entity(tableName = "custom_equipment")
data class CustomEquipmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val isAdvanced: Boolean = false
)

@Entity(tableName = "wallet_cards")
data class WalletCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val category: String,          // WalletCategory.code
    val holderName: String = "",
    val cardNumber: String = "",
    val issuer: String = "",
    val issueDateIso: String = "", // YYYY-MM-DD opzionale
    val expiryDateIso: String = "", // YYYY-MM-DD opzionale
    val notes: String = "",
    val photoPath: String = "",     // Percorso locale dentro filesDir/wallet_photos
    val accentColorHex: String = "" // Colore estratto dalla tessera scansionata (es. "#B71C1C")
)

data class ShiftWithDetails(
    @Embedded val shift: ShiftEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "shiftId"
    )
    val stations: List<ShiftStationEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "shiftId"
    )
    val interventions: List<InterventionEntity>
) {
    val orderedStations: List<ShiftStationEntity>
        get() = if (stations.size <= 1) stations else stations.sortedWith(compareBy({ it.sortOrder }, { it.id }))

    val orderedInterventions: List<InterventionEntity>
        get() = if (interventions.size <= 1) interventions else interventions.sortedBy { it.id }

    val isAssistenza: Boolean
        get() = shift.kind == ShiftKind.ASSISTENZA.code

    val eventName: String
        get() = if (isAssistenza) shift.supportSquad else ""

    val eventLocation: String
        get() {
            if (!isAssistenza) return ""
            val raw = orderedStations.firstOrNull()?.location?.trim().orEmpty()
            if (raw.isBlank() || raw == "Evento" || raw == eventName.trim()) return ""
            return raw
        }

    val serviceBuckets: List<ServiceBucket>
        get() {
            if (shift.status == ShiftStatus.SALTATA.code) {
                return emptyList()
            }
            if (isAssistenza) {
                return listOf(ServiceBucket.ASSISTENZA)
            }
            if (stations.isEmpty()) {
                return emptyList()
            }
            if (stations.size == 1) {
                return when (stations[0].vehicleType) {
                    VehicleType.MSB.name -> listOf(ServiceBucket.BASE)
                    VehicleType.MSA1.name, VehicleType.MSA2.name -> listOf(ServiceBucket.AVANZATA)
                    VehicleType.SECONDARI.name -> listOf(ServiceBucket.SECONDARI)
                    else -> emptyList()
                }
            }
            var hasBase = false
            var hasAvanzata = false
            var hasSecondari = false
            for (st in stations) {
                when (st.vehicleType) {
                    VehicleType.MSB.name -> hasBase = true
                    VehicleType.MSA1.name, VehicleType.MSA2.name -> hasAvanzata = true
                    VehicleType.SECONDARI.name -> hasSecondari = true
                }
            }
            return buildList(3) {
                if (hasBase) add(ServiceBucket.BASE)
                if (hasAvanzata) add(ServiceBucket.AVANZATA)
                if (hasSecondari) add(ServiceBucket.SECONDARI)
            }
        }

    val isOnlySecondari: Boolean
        get() {
            val buckets = serviceBuckets
            return buckets.size == 1 && buckets[0] == ServiceBucket.SECONDARI
        }

    val primaryStatBucket: ServiceBucket?
        get() {
            if (isAssistenza) return null
            val buckets = serviceBuckets
            return when {
                ServiceBucket.AVANZATA in buckets -> ServiceBucket.AVANZATA
                ServiceBucket.BASE in buckets -> ServiceBucket.BASE
                ServiceBucket.SECONDARI in buckets -> ServiceBucket.SECONDARI
                else -> null
            }
        }

    val gridCategory: ShiftGridCategory
        get() {
            val buckets = serviceBuckets
            if (buckets.isEmpty()) return ShiftGridCategory.GRAY_UNASSIGNED_OR_ABSENT
            return when {
                ServiceBucket.AVANZATA in buckets -> ShiftGridCategory.AVANZATA_RED
                ServiceBucket.BASE in buckets -> ShiftGridCategory.BASE_BLUE
                ServiceBucket.SECONDARI in buckets -> ShiftGridCategory.SECONDARI_GREEN
                ServiceBucket.ASSISTENZA in buckets -> ShiftGridCategory.ASSISTENZA_VIOLET
                else -> ShiftGridCategory.GRAY_UNASSIGNED_OR_ABSENT
            }
        }

    val hasAdvancedVehicle: Boolean
        get() = stations.any {
            it.vehicleType == VehicleType.MSA1.name || it.vehicleType == VehicleType.MSA2.name
        }

    val hasSecondariStation: Boolean
        get() = ServiceBucket.SECONDARI in serviceBuckets

    val emergencyInterventions: List<InterventionEntity>
        get() = orderedInterventions.filterNot { it.isSecondaryTrip }

    val secondaryTrips: List<InterventionEntity>
        get() = orderedInterventions.filter { it.isSecondaryTrip }
}
