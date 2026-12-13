package it.cvto.diario.data.backup

import it.cvto.diario.data.db.CustomEquipmentEntity
import it.cvto.diario.data.db.InterventionEntity
import it.cvto.diario.data.db.ShiftEntity
import it.cvto.diario.data.db.ShiftStationEntity
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.db.WalletCardEntity
import it.cvto.diario.data.gear.GearTrackerState
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant

@Serializable
data class BackupPayload(
    val version: Int = 3,
    val exportedAt: String = "",
    val anchorDateIso: String = "",
    val showEarlyArrival: Boolean = true,
    val defaultRole: String = "MILITE",
    val userName: String = "",
    val squadNumber: Int = 9,
    val themeMode: String = "DARK",
    val preShiftNotifyEnabled: Boolean = false,
    val preShiftNotifyMinutes: Int = 60,
    val tppExtraHours: Int = 0,
    val tppStartDateIso: String = "",
    val expiryNotifyEnabled: Boolean = false,
    val expiryNotifyDays: Int = 30,
    val homeSummaryPeriod: String = "TOTAL",
    val shifts: List<ShiftBackup> = emptyList(),
    val customEquipment: List<CustomEquipmentBackup> = emptyList(),
    val walletCards: List<WalletCardBackup> = emptyList(),
    val gearTracker: GearTrackerState? = null
)

@Serializable
data class ShiftBackup(
    val dateIso: String,
    val kind: String,
    val startTime: String,
    val endTime: String,
    val role: String,
    val status: String,
    val supportSquad: String = "",
    val notes: String = "",
    val stations: List<StationBackup> = emptyList(),
    val interventions: List<InterventionBackup> = emptyList()
)

@Serializable
data class StationBackup(
    val stationCode: String,
    val vehicleType: String,
    val location: String,
    val startTime: String = "",
    val endTime: String = "",
    val checklistDone: Boolean = false,
    val sortOrder: Int = 0
)

@Serializable
data class InterventionBackup(
    val stationCode: String = "",
    val severity: String,
    val presumedClassCode: String = "",
    val foundPathologyCode: String = "",
    val dynamicsCsv: String = "",
    val proceduresCsv: String = "",
    val equipmentCsv: String = "",
    val returnOutcome: String = "",
    val locationCode: String = "",
    val notes: String = ""
)

@Serializable
data class CustomEquipmentBackup(
    val name: String,
    val isAdvanced: Boolean = false
)

@Serializable
data class WalletCardBackup(
    val title: String,
    val category: String,
    val holderName: String = "",
    val cardNumber: String = "",
    val issuer: String = "",
    val issueDateIso: String = "",
    val expiryDateIso: String = "",
    val notes: String = "",
    val accentColorHex: String = ""
)

data class BackupModels(
    val shifts: List<ShiftWithDetails>,
    val customEquipment: List<CustomEquipmentEntity>,
    val walletCards: List<WalletCardEntity>
)

object BackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun exportToJson(
        anchorDateIso: String,
        showEarlyArrival: Boolean,
        defaultRole: String,
        userName: String = "",
        squadNumber: Int = 9,
        themeMode: String = "DARK",
        preShiftNotifyEnabled: Boolean = false,
        preShiftNotifyMinutes: Int = 60,
        tppExtraHours: Int = 0,
        tppStartDateIso: String = "",
        expiryNotifyEnabled: Boolean = false,
        expiryNotifyDays: Int = 30,
        homeSummaryPeriod: String = "TOTAL",
        shifts: List<ShiftWithDetails>,
        customEquipment: List<CustomEquipmentEntity>,
        walletCards: List<WalletCardEntity>,
        gearTracker: GearTrackerState? = null
    ): String {
        val payload = BackupPayload(
            version = 3,
            exportedAt = Instant.now().toString(),
            anchorDateIso = anchorDateIso,
            showEarlyArrival = showEarlyArrival,
            defaultRole = defaultRole,
            userName = userName,
            squadNumber = squadNumber,
            themeMode = themeMode,
            preShiftNotifyEnabled = preShiftNotifyEnabled,
            preShiftNotifyMinutes = preShiftNotifyMinutes,
            tppExtraHours = tppExtraHours,
            tppStartDateIso = tppStartDateIso,
            expiryNotifyEnabled = expiryNotifyEnabled,
            expiryNotifyDays = expiryNotifyDays,
            homeSummaryPeriod = homeSummaryPeriod,
            shifts = shifts.map { bundle ->
                ShiftBackup(
                    dateIso = bundle.shift.dateIso,
                    kind = bundle.shift.kind,
                    startTime = bundle.shift.startTime,
                    endTime = bundle.shift.endTime,
                    role = bundle.shift.role,
                    status = bundle.shift.status,
                    supportSquad = bundle.shift.supportSquad,
                    notes = bundle.shift.notes,
                    stations = bundle.orderedStations.map { s ->
                        StationBackup(
                            stationCode = s.stationCode,
                            vehicleType = s.vehicleType,
                            location = s.location,
                            startTime = s.startTime,
                            endTime = s.endTime,
                            checklistDone = s.checklistDone,
                            sortOrder = s.sortOrder
                        )
                    },
                    interventions = bundle.orderedInterventions.map { i ->
                        InterventionBackup(
                            stationCode = i.stationCode,
                            severity = i.severity,
                            presumedClassCode = i.presumedClassCode,
                            foundPathologyCode = i.foundPathologyCode,
                            dynamicsCsv = i.dynamicsCsv,
                            proceduresCsv = i.proceduresCsv,
                            equipmentCsv = i.equipmentCsv,
                            returnOutcome = i.returnOutcome,
                            locationCode = i.locationCode,
                            notes = i.notes
                        )
                    }
                )
            },
            customEquipment = customEquipment.map { eq ->
                CustomEquipmentBackup(name = eq.name, isAdvanced = eq.isAdvanced)
            },
            walletCards = walletCards.map { card ->
                WalletCardBackup(
                    title = card.title,
                    category = card.category,
                    holderName = card.holderName,
                    cardNumber = card.cardNumber,
                    issuer = card.issuer,
                    issueDateIso = card.issueDateIso,
                    expiryDateIso = card.expiryDateIso,
                    notes = card.notes,
                    accentColorHex = card.accentColorHex
                )
            },
            gearTracker = gearTracker
        )
        return json.encodeToString(payload)
    }

    fun decodeFromJson(rawJson: String): BackupPayload = json.decodeFromString(rawJson)

    fun toRoomModels(payload: BackupPayload): BackupModels {
        val shiftBundles = payload.shifts.map { sb ->
            ShiftWithDetails(
                shift = ShiftEntity(
                    dateIso = sb.dateIso,
                    kind = sb.kind,
                    startTime = sb.startTime,
                    endTime = sb.endTime,
                    role = sb.role,
                    status = sb.status,
                    supportSquad = sb.supportSquad,
                    notes = sb.notes
                ),
                stations = sb.stations.mapIndexed { idx, st ->
                    ShiftStationEntity(
                        shiftId = 0L,
                        stationCode = st.stationCode,
                        vehicleType = st.vehicleType,
                        location = st.location,
                        startTime = st.startTime,
                        endTime = st.endTime,
                        checklistDone = st.checklistDone,
                        sortOrder = idx
                    )
                },
                interventions = sb.interventions.map { iv ->
                    InterventionEntity(
                        shiftId = 0L,
                        stationCode = iv.stationCode,
                        severity = iv.severity,
                        presumedClassCode = iv.presumedClassCode,
                        foundPathologyCode = iv.foundPathologyCode,
                        dynamicsCsv = iv.dynamicsCsv,
                        proceduresCsv = iv.proceduresCsv,
                        equipmentCsv = iv.equipmentCsv,
                        returnOutcome = iv.returnOutcome,
                        locationCode = iv.locationCode,
                        notes = iv.notes
                    )
                }
            )
        }
        val equipment = payload.customEquipment.map {
            CustomEquipmentEntity(name = it.name, isAdvanced = it.isAdvanced)
        }
        val walletCards = payload.walletCards.map {
            WalletCardEntity(
                title = it.title,
                category = it.category,
                holderName = it.holderName,
                cardNumber = it.cardNumber,
                issuer = it.issuer,
                issueDateIso = it.issueDateIso,
                expiryDateIso = it.expiryDateIso,
                notes = it.notes,
                accentColorHex = it.accentColorHex
            )
        }
        return BackupModels(
            shifts = shiftBundles,
            customEquipment = equipment,
            walletCards = walletCards
        )
    }
}
