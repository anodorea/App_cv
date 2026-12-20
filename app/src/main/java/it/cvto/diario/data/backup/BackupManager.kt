package it.cvto.diario.data.backup

import it.cvto.diario.data.catalog.LocationCode
import it.cvto.diario.data.catalog.ReturnOutcomeCode
import it.cvto.diario.data.catalog.SeverityCode
import it.cvto.diario.data.catalog.VehicleType
import it.cvto.diario.data.catalog.VolontarioRole
import it.cvto.diario.data.db.CustomEquipmentEntity
import it.cvto.diario.data.db.InterventionEntity
import it.cvto.diario.data.db.SECONDARY_TRIP_SEVERITY
import it.cvto.diario.data.db.ShiftEntity
import it.cvto.diario.data.db.ShiftStationEntity
import it.cvto.diario.data.db.ShiftStatus
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.db.WalletCardEntity
import it.cvto.diario.data.db.WalletCategory
import it.cvto.diario.data.gear.GearTrackerState
import it.cvto.diario.data.schedule.ShiftKind
import it.cvto.diario.data.tpp.TppEvaluation
import it.cvto.diario.data.tpp.TppEvaluationCodec
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant
import java.time.LocalDate

@Serializable
data class BackupPayload(
    val version: Int = 2,
    val exportedAt: String = "",
    val anchorDateIso: String = "",
    val showEarlyArrival: Boolean = true,
    val defaultRole: String = "MILITE",
    val userName: String = "",
    val squadNumber: Int = 0,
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
    val tppEvaluation: TppEvaluation? = null,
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
    private const val MAX_BACKUP_CHARS = 25 * 1024 * 1024
    private val ISO_DATE_RE = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val HH_MM_RE = Regex("""^(\d{1,2}):(\d{2})$""")
    private val HEX_COLOR_RE = Regex("""^#[0-9A-Fa-f]{6}$""")

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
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
                    tppEvaluation = TppEvaluationCodec.decodeFromJson(bundle.shift.tppEvaluationJson),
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

    fun decodeFromJson(rawJson: String): BackupPayload {
        if (rawJson.length > MAX_BACKUP_CHARS) {
            throw IllegalArgumentException("Il file è troppo grande (limite 25 MB).")
        }
        val element = json.parseToJsonElement(rawJson)
        val obj = element as? JsonObject
            ?: throw IllegalArgumentException("Il file selezionato non è un backup JSON valido.")
        val hasShifts = obj["shifts"] is JsonArray
        val anchorPrimitive = obj["anchorDateIso"] as? JsonPrimitive
        val anchorRaw = if (anchorPrimitive?.isString == true) anchorPrimitive.content.trim() else ""
        val hasValidAnchor = isValidIsoDate(anchorRaw)
        if (!hasShifts && !hasValidAnchor) {
            throw IllegalArgumentException("File JSON non valido: non corrisponde a un backup di Diario CV Torino.")
        }
        return json.decodeFromJsonElement(BackupPayload.serializer(), obj)
    }

    private fun isValidIsoDate(raw: String): Boolean {
        val clean = raw.trim()
        if (!ISO_DATE_RE.matches(clean)) return false
        val parsed = runCatching { LocalDate.parse(clean) }.getOrNull() ?: return false
        return parsed.year in 1900..2200
    }

    private fun normalizeTimeHHmm(raw: String, fallback: String): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return fallback
        val m = HH_MM_RE.matchEntire(clean) ?: return fallback
        val h = m.groupValues[1].toIntOrNull() ?: return fallback
        val min = m.groupValues[2].toIntOrNull() ?: return fallback
        if (h !in 0..23 || min !in 0..59) return fallback
        return "%02d:%02d".format(h, min)
    }

    private fun normalizeVehicleType(raw: String): String {
        val clean = raw.trim()
        return VehicleType.entries.firstOrNull { it.name.equals(clean, ignoreCase = true) }?.name
            ?: VehicleType.MSB.name
    }

    private fun normalizeCsv(raw: String): String =
        raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.joinToString(",")

    fun toRoomModels(payload: BackupPayload): BackupModels {
        val shiftBundles = payload.shifts.mapNotNull { sb ->
            val cleanDate = sb.dateIso.trim()
            if (!isValidIsoDate(cleanDate)) return@mapNotNull null

            val normalizedKind = ShiftKind.fromCode(sb.kind.trim())
            val defaultStart = when (normalizedKind) {
                ShiftKind.DIURNA_SABATO -> "07:00"
                ShiftKind.ASSISTENZA, ShiftKind.FESTIVA_DIURNA -> "08:00"
                ShiftKind.NOTTURNA, ShiftKind.SUPPORTO -> "20:00"
            }
            val defaultEnd = when (normalizedKind) {
                ShiftKind.DIURNA_SABATO -> "20:00"
                ShiftKind.FESTIVA_DIURNA -> "19:00"
                ShiftKind.ASSISTENZA -> "18:00"
                ShiftKind.NOTTURNA, ShiftKind.SUPPORTO -> "06:00"
            }
            val cleanStations = sb.stations.mapNotNull { st ->
                val code = st.stationCode.trim()
                if (code.isEmpty()) return@mapNotNull null
                ShiftStationEntity(
                    shiftId = 0L,
                    stationCode = code,
                    vehicleType = normalizeVehicleType(st.vehicleType),
                    location = st.location.trim(),
                    startTime = normalizeTimeHHmm(st.startTime, ""),
                    endTime = normalizeTimeHHmm(st.endTime, ""),
                    checklistDone = st.checklistDone,
                    sortOrder = st.sortOrder
                )
            }.mapIndexed { idx, st -> st.copy(sortOrder = idx) }

            val cleanInterventions = sb.interventions.map { iv ->
                val rawSev = iv.severity.trim()
                val isSecondary = rawSev.equals(SECONDARY_TRIP_SEVERITY, ignoreCase = true)
                val normalizedSeverity = if (isSecondary) {
                    SECONDARY_TRIP_SEVERITY
                } else {
                    SeverityCode.fromCode(rawSev).code
                }
                InterventionEntity(
                    shiftId = 0L,
                    stationCode = iv.stationCode.trim(),
                    severity = normalizedSeverity,
                    presumedClassCode = if (isSecondary) "" else iv.presumedClassCode.trim(),
                    foundPathologyCode = if (isSecondary) "" else iv.foundPathologyCode.trim(),
                    dynamicsCsv = if (isSecondary) "" else normalizeCsv(iv.dynamicsCsv),
                    proceduresCsv = if (isSecondary) "" else normalizeCsv(iv.proceduresCsv),
                    equipmentCsv = if (isSecondary) "" else normalizeCsv(iv.equipmentCsv),
                    returnOutcome = if (isSecondary) "" else ReturnOutcomeCode.fromCode(iv.returnOutcome.trim()).code,
                    locationCode = if (isSecondary) "" else LocationCode.fromCode(iv.locationCode.trim())?.code.orEmpty(),
                    notes = iv.notes.trim()
                )
            }

            ShiftWithDetails(
                shift = ShiftEntity(
                    dateIso = cleanDate,
                    kind = normalizedKind.code,
                    startTime = normalizeTimeHHmm(sb.startTime, defaultStart),
                    endTime = normalizeTimeHHmm(sb.endTime, defaultEnd),
                    role = VolontarioRole.fromCode(sb.role).code,
                    status = ShiftStatus.fromCode(sb.status.trim().uppercase()).code,
                    supportSquad = sb.supportSquad.trim(),
                    notes = sb.notes.trim(),
                    tppEvaluationJson = TppEvaluationCodec.encodeToJson(
                        TppEvaluationCodec.sanitize(sb.tppEvaluation)
                    )
                ),
                stations = cleanStations,
                interventions = cleanInterventions
            )
        }
        val equipment = payload.customEquipment.mapNotNull { eq ->
            val cleanName = eq.name.trim()
            if (cleanName.isEmpty()) null else CustomEquipmentEntity(name = cleanName, isAdvanced = eq.isAdvanced)
        }
        val walletCards = payload.walletCards.map { card ->
            val issue = card.issueDateIso.trim().let { if (isValidIsoDate(it)) it else "" }
            val expiry = card.expiryDateIso.trim().let { if (isValidIsoDate(it)) it else "" }
            val hex = card.accentColorHex.trim().let { if (HEX_COLOR_RE.matches(it)) it.uppercase() else "" }
            WalletCardEntity(
                title = card.title.trim().ifBlank { "Tessera" },
                category = WalletCategory.fromCode(card.category.trim().uppercase()).code,
                holderName = card.holderName.trim(),
                cardNumber = card.cardNumber.trim(),
                issuer = card.issuer.trim(),
                issueDateIso = issue,
                expiryDateIso = expiry,
                notes = card.notes.trim(),
                accentColorHex = hex
            )
        }
        return BackupModels(
            shifts = shiftBundles,
            customEquipment = equipment,
            walletCards = walletCards
        )
    }
}
