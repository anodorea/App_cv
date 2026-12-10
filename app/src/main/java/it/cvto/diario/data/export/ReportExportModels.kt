package it.cvto.diario.data.export

import android.graphics.Color
import it.cvto.diario.data.catalog.Codici118Catalog
import it.cvto.diario.data.catalog.CvTorinoCatalog
import it.cvto.diario.data.catalog.LocationCode
import it.cvto.diario.data.catalog.ReturnOutcomeCode
import it.cvto.diario.data.catalog.SeverityCode
import it.cvto.diario.data.catalog.VolontarioRole
import it.cvto.diario.data.db.CustomEquipmentEntity
import it.cvto.diario.data.db.ShiftEntity
import it.cvto.diario.data.db.ShiftStatus
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.db.WalletCardEntity
import it.cvto.diario.data.db.WalletCategory
import it.cvto.diario.data.schedule.NextShiftResolver
import it.cvto.diario.data.schedule.ShiftKind
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import it.cvto.diario.ui.viewmodel.AppSettings
import it.cvto.diario.ui.viewmodel.DetailedStatsUi
import it.cvto.diario.ui.viewmodel.DiarioViewModel
import it.cvto.diario.ui.viewmodel.StatsPeriod
import it.cvto.diario.ui.viewmodel.TppProgressUi
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

sealed class ReportScope {
    data object Total : ReportScope()
    data class YearScope(val year: Int) : ReportScope()
    data class MonthScope(val yearMonth: YearMonth) : ReportScope()
    data class SingleShift(val shift: ShiftWithDetails) : ReportScope()
    data class Training(val year: Int) : ReportScope()
}

enum class TrainingCertStatus(val sortOrder: Int) {
    EXPIRED(0),
    EXPIRING_SOON(1),
    VALID(2),
    NO_EXPIRY(3)
}

data class TrainingCertRow(
    val title: String,
    val categoryLabel: String,
    val issuer: String,
    val cardNumber: String,
    val issueDateFormatted: String,
    val expiryDateFormatted: String,
    val status: TrainingCertStatus,
    val statusLabel: String
)

data class ShiftReportRow(
    val dateIso: String,
    val dateFormatted: String,
    val kindLabel: String,
    val startTime: String,
    val endTime: String,
    val durationMinutes: Long,
    val durationFormatted: String,
    val stationsLabel: String,
    val statusLabel: String,
    val summaryLabel: String,
    val isAssistenza: Boolean,
    val isSkipped: Boolean
)

data class SingleShiftInterventionRow(
    val index: Int,
    val callCode: String,
    val callBgColor: Int,
    val callTextColor: Int,
    val returnCode: String,
    val returnBgColor: Int,
    val returnTextColor: Int,
    val hasReturn: Boolean,
    val presumedClass: String,
    val foundPathology: String,
    val dynamics: String,
    val procedures: String,
    val equipment: String,
    val notes: String
)

data class SingleShiftReportDetails(
    val dateFormatted: String,
    val kindLabel: String,
    val startTime: String,
    val endTime: String,
    val durationMinutes: Long,
    val durationFormatted: String,
    val statusLabel: String,
    val notes: String,
    val isAssistenza: Boolean,
    val eventName: String,
    val stations: List<String>,
    val checklistSummary: String,
    val interventions: List<SingleShiftInterventionRow>,
    val secondaryTripsCount: Int
)

data class ReportExportData(
    val scope: ReportScope,
    val headerTitle: String,
    val heroTitle: String,
    val periodLabel: String,
    val fileSlug: String,
    val volunteerName: String,
    val squadNumber: Int,
    val role: VolontarioRole,
    val generatedDate: LocalDate,
    val stats: DetailedStatsUi,
    val totalShiftMinutes: Long,
    val assistenzaCount: Int,
    val assistenzaMinutes: Long,
    val secondaryTripsCount: Int,
    val tppProgress: TppProgressUi,
    val certs: List<TrainingCertRow>,
    val shiftRows: List<ShiftReportRow>,
    val singleShift: SingleShiftReportDetails?
) {
    val totalShiftHoursFormatted: String
        get() = ReportExportBuilder.formatDurationMinutes(totalShiftMinutes)

    val totalAssistenzaHoursFormatted: String
        get() = ReportExportBuilder.formatDurationMinutes(assistenzaMinutes)

    val expiredCertsCount: Int
        get() = certs.count { it.status == TrainingCertStatus.EXPIRED }

    val expiringSoonCertsCount: Int
        get() = certs.count { it.status == TrainingCertStatus.EXPIRING_SOON }

    val validCertsCount: Int
        get() = certs.count { it.status == TrainingCertStatus.VALID || it.status == TrainingCertStatus.NO_EXPIRY }
}

object ReportExportBuilder {
    private val italianLocale = Locale("it", "IT")
    private val dateItFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", italianLocale)
    private val shortDayFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE dd/MM/yy", italianLocale)
    private val heroDayFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", italianLocale)
    private val monthTitleFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", italianLocale)
    private val monthSlugFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy_MM", italianLocale)

    fun computeShiftDurationMinutes(shift: ShiftEntity): Long {
        val date = runCatching { LocalDate.parse(shift.dateIso) }.getOrNull() ?: return 0L
        val timeFmt = ShiftScheduleEngine.timeFormatter
        val start = runCatching { LocalTime.parse(shift.startTime, timeFmt) }.getOrNull() ?: return 0L
        val end = runCatching { LocalTime.parse(shift.endTime, timeFmt) }.getOrNull() ?: return 0L
        val endDt = NextShiftResolver.shiftEndDateTime(date, start, end)
        return ChronoUnit.MINUTES.between(date.atTime(start), endDt).coerceAtLeast(0L)
    }

    fun formatDurationMinutes(minutes: Long): String {
        val safe = minutes.coerceAtLeast(0L)
        val h = safe / 60L
        val m = safe % 60L
        return if (m > 0L) "${h}h ${m}m" else "${h}h"
    }

    fun build(
        scope: ReportScope,
        allShifts: List<ShiftWithDetails>,
        customEquipment: List<CustomEquipmentEntity>,
        walletCards: List<WalletCardEntity>,
        settings: AppSettings,
        tppProgress: TppProgressUi,
        today: LocalDate = LocalDate.now()
    ): ReportExportData {
        val role = VolontarioRole.fromCode(settings.defaultRole)
        val scopedShifts = filterShiftsForScope(scope, allShifts)

        val stats = when (scope) {
            ReportScope.Total -> DiarioViewModel.computeStatsForPeriod(
                shifts = allShifts,
                customEquipment = customEquipment,
                period = StatsPeriod.TOTAL,
                year = today.year,
                yearMonth = YearMonth.from(today),
                today = today
            )
            is ReportScope.YearScope -> DiarioViewModel.computeStatsForPeriod(
                shifts = allShifts,
                customEquipment = customEquipment,
                period = StatsPeriod.YEAR,
                year = scope.year,
                yearMonth = YearMonth.from(today),
                today = today
            )
            is ReportScope.MonthScope -> DiarioViewModel.computeStatsForPeriod(
                shifts = allShifts,
                customEquipment = customEquipment,
                period = StatsPeriod.MONTH,
                year = scope.yearMonth.year,
                yearMonth = scope.yearMonth,
                today = today
            )
            is ReportScope.Training -> DiarioViewModel.computeStatsForPeriod(
                shifts = allShifts,
                customEquipment = customEquipment,
                period = StatsPeriod.YEAR,
                year = scope.year,
                yearMonth = YearMonth.from(today),
                today = today
            )
            is ReportScope.SingleShift -> DiarioViewModel.computeStatsForPeriod(
                shifts = listOf(scope.shift),
                customEquipment = customEquipment,
                period = StatsPeriod.TOTAL,
                year = today.year,
                yearMonth = YearMonth.from(today),
                today = today
            )
        }

        val activeNonAssistenza = scopedShifts.filter {
            !it.isAssistenza && it.shift.status != ShiftStatus.SALTATA.code
        }
        val activeAssistenza = scopedShifts.filter {
            it.isAssistenza && it.shift.status != ShiftStatus.SALTATA.code
        }

        val totalShiftMinutes = activeNonAssistenza.sumOf { computeShiftDurationMinutes(it.shift) }
        val assistenzaMinutes = activeAssistenza.sumOf { computeShiftDurationMinutes(it.shift) }
        val secondaryTripsCount = activeNonAssistenza.sumOf { it.secondaryTrips.size }

        val certs = buildCertRows(walletCards, today)
        val shiftRows = buildShiftRows(scopedShifts)
        val singleShiftDetails = (scope as? ReportScope.SingleShift)?.let {
            buildSingleShiftDetails(it.shift)
        }

        val (headerTitle, heroTitle, periodLabel, fileSlug) = buildTitles(scope, singleShiftDetails, today)

        return ReportExportData(
            scope = scope,
            headerTitle = headerTitle,
            heroTitle = heroTitle,
            periodLabel = periodLabel,
            fileSlug = fileSlug,
            volunteerName = settings.userName.trim(),
            squadNumber = settings.squadNumber,
            role = role,
            generatedDate = today,
            stats = stats,
            totalShiftMinutes = totalShiftMinutes,
            assistenzaCount = activeAssistenza.size,
            assistenzaMinutes = assistenzaMinutes,
            secondaryTripsCount = secondaryTripsCount,
            tppProgress = tppProgress,
            certs = certs,
            shiftRows = shiftRows,
            singleShift = singleShiftDetails
        )
    }

    private fun filterShiftsForScope(
        scope: ReportScope,
        allShifts: List<ShiftWithDetails>
    ): List<ShiftWithDetails> = when (scope) {
        ReportScope.Total -> allShifts
        is ReportScope.YearScope -> allShifts.filter { bundle ->
            runCatching { LocalDate.parse(bundle.shift.dateIso).year == scope.year }.getOrDefault(false)
        }
        is ReportScope.MonthScope -> allShifts.filter { bundle ->
            runCatching { YearMonth.from(LocalDate.parse(bundle.shift.dateIso)) == scope.yearMonth }
                .getOrDefault(false)
        }
        is ReportScope.Training -> allShifts.filter { bundle ->
            runCatching { LocalDate.parse(bundle.shift.dateIso).year == scope.year }.getOrDefault(false)
        }
        is ReportScope.SingleShift -> listOf(scope.shift)
    }

    private fun buildTitles(
        scope: ReportScope,
        singleShift: SingleShiftReportDetails?,
        today: LocalDate
    ): Array<String> = when (scope) {
        ReportScope.Total -> arrayOf(
            "WRAPPED 118",
            "Il tuo percorso 118",
            "Riepilogo Totale",
            "Diario118_Riepilogo_Totale_${today}"
        )
        is ReportScope.YearScope -> arrayOf(
            "WRAPPED 118",
            "Il tuo ${scope.year}",
            "Anno ${scope.year}",
            "Diario118_Wrapped_${scope.year}"
        )
        is ReportScope.MonthScope -> {
            val formatted = scope.yearMonth.format(monthTitleFmt).replaceFirstChar { it.uppercase() }
            arrayOf(
                "WRAPPED 118",
                formatted,
                formatted,
                "Diario118_Riepilogo_${scope.yearMonth.format(monthSlugFmt)}"
            )
        }
        is ReportScope.Training -> arrayOf(
            "FORMAZIONE 118",
            "Formazione ${scope.year}",
            "Stato Formazione • Anno ${scope.year}",
            "Diario118_Formazione_${scope.year}"
        )
        is ReportScope.SingleShift -> {
            val parsedDate = runCatching { LocalDate.parse(scope.shift.shift.dateIso) }.getOrNull()
            val heroDate = parsedDate?.format(heroDayFmt) ?: scope.shift.shift.dateIso
            val fullDate = singleShift?.dateFormatted ?: scope.shift.shift.dateIso
            val kindLabel = singleShift?.kindLabel ?: ShiftKind.fromCode(scope.shift.shift.kind).label
            arrayOf(
                "SCHEDA GUARDIA 118",
                "Guardia $heroDate",
                "$fullDate • $kindLabel",
                "Diario118_Guardia_${scope.shift.shift.dateIso}"
            )
        }
    }

    private fun buildCertRows(
        cards: List<WalletCardEntity>,
        today: LocalDate
    ): List<TrainingCertRow> {
        return cards.map { card ->
            val category = WalletCategory.fromCode(card.category).label
            val issueFmt = card.issueDateIso.trim().takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { LocalDate.parse(raw).format(dateItFmt) }.getOrElse { raw }
            } ?: "—"

            val expiryRaw = card.expiryDateIso.trim()
            val expiryDate = expiryRaw.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { LocalDate.parse(raw) }.getOrNull()
            }

            val (status, statusLabel, expiryFmt) = when {
                expiryDate == null -> Triple(
                    TrainingCertStatus.NO_EXPIRY,
                    "Attivo",
                    if (expiryRaw.isBlank()) "Nessuna" else expiryRaw
                )
                expiryDate.isBefore(today) -> {
                    val daysAgo = ChronoUnit.DAYS.between(expiryDate, today)
                    Triple(
                        TrainingCertStatus.EXPIRED,
                        if (daysAgo == 1L) "Scaduto 1g fa" else "Scaduto (${daysAgo}g fa)",
                        expiryDate.format(dateItFmt)
                    )
                }
                else -> {
                    val daysLeft = ChronoUnit.DAYS.between(today, expiryDate)
                    if (daysLeft <= 60L) {
                        val msg = when (daysLeft) {
                            0L -> "Scade oggi"
                            1L -> "Scade domani"
                            else -> "Tra ${daysLeft}g"
                        }
                        Triple(TrainingCertStatus.EXPIRING_SOON, msg, expiryDate.format(dateItFmt))
                    } else {
                        Triple(TrainingCertStatus.VALID, "Valido", expiryDate.format(dateItFmt))
                    }
                }
            }

            TrainingCertRow(
                title = card.title.ifBlank { category },
                categoryLabel = category,
                issuer = card.issuer.trim(),
                cardNumber = card.cardNumber.trim(),
                issueDateFormatted = issueFmt,
                expiryDateFormatted = expiryFmt,
                status = status,
                statusLabel = statusLabel
            )
        }.sortedWith(
            compareBy<TrainingCertRow> { it.status.sortOrder }
                .thenBy { it.expiryDateFormatted }
                .thenBy { it.title.lowercase(italianLocale) }
        )
    }

    private fun buildShiftRows(shifts: List<ShiftWithDetails>): List<ShiftReportRow> {
        return shifts
            .sortedWith(compareBy({ it.shift.dateIso }, { it.shift.id }))
            .map { bundle ->
                val shift = bundle.shift
                val dateObj = runCatching { LocalDate.parse(shift.dateIso) }.getOrNull()
                val dateFmt = dateObj?.format(shortDayFmt)?.replaceFirstChar { it.uppercase() } ?: shift.dateIso
                val isSkipped = shift.status == ShiftStatus.SALTATA.code
                val durationMin = if (isSkipped) 0L else computeShiftDurationMinutes(shift)
                val durationFmt = if (isSkipped) "—" else formatDurationMinutes(durationMin)

                val kindBase = ShiftKind.fromCode(shift.kind).label
                val kindLabel = when {
                    bundle.isAssistenza && shift.supportSquad.isNotBlank() -> "Assistenza (${shift.supportSquad})"
                    shift.supportSquad.isNotBlank() -> "$kindBase (${shift.supportSquad})"
                    else -> kindBase
                }

                val stationsLabel = bundle.orderedStations
                    .joinToString(" / ") { st ->
                        if (st.stationCode.equals(st.vehicleType, ignoreCase = true)) {
                            st.stationCode
                        } else {
                            "${st.stationCode} ${st.vehicleType}".trim()
                        }
                    }
                    .ifBlank { "—" }

                val statusLabel = when (ShiftStatus.fromCode(shift.status)) {
                    ShiftStatus.COMPLETATA -> "Presente"
                    ShiftStatus.SALTATA -> "Assente"
                    ShiftStatus.PROGRAMMATA -> "Programmata"
                }

                val emergCount = bundle.emergencyInterventions.size
                val secCount = bundle.secondaryTrips.size
                val summaryLabel = when {
                    isSkipped -> "Assente"
                    bundle.isAssistenza -> "Evento"
                    emergCount > 0 && secCount > 0 -> "$emergCount int. + $secCount sec."
                    emergCount > 0 -> if (emergCount == 1) "1 intervento" else "$emergCount interventi"
                    secCount > 0 -> if (secCount == 1) "1 secondario" else "$secCount secondari"
                    else -> "0 servizi"
                }

                ShiftReportRow(
                    dateIso = shift.dateIso,
                    dateFormatted = dateFmt,
                    kindLabel = kindLabel,
                    startTime = shift.startTime,
                    endTime = shift.endTime,
                    durationMinutes = durationMin,
                    durationFormatted = durationFmt,
                    stationsLabel = stationsLabel,
                    statusLabel = statusLabel,
                    summaryLabel = summaryLabel,
                    isAssistenza = bundle.isAssistenza,
                    isSkipped = isSkipped
                )
            }
    }

    private fun buildSingleShiftDetails(bundle: ShiftWithDetails): SingleShiftReportDetails {
        val shift = bundle.shift
        val dateObj = runCatching { LocalDate.parse(shift.dateIso) }.getOrNull()
        val dateFormatted = dateObj?.format(dateItFmt) ?: shift.dateIso
        val isSkipped = shift.status == ShiftStatus.SALTATA.code
        val durationMin = if (isSkipped) 0L else computeShiftDurationMinutes(shift)
        val statusLabel = when (ShiftStatus.fromCode(shift.status)) {
            ShiftStatus.COMPLETATA -> "Presente"
            ShiftStatus.SALTATA -> "Assente"
            ShiftStatus.PROGRAMMATA -> "Programmata"
        }

        val kindBase = ShiftKind.fromCode(shift.kind).label
        val kindLabel = if (!bundle.isAssistenza && shift.supportSquad.isNotBlank()) {
            "$kindBase — ${shift.supportSquad}"
        } else {
            kindBase
        }

        val stationsList = bundle.orderedStations.map { st ->
            val check = if (st.checklistDone) " ✓" else ""
            if (st.location.isNotBlank()) {
                "${st.stationCode} (${st.vehicleType}) — ${st.location}$check"
            } else {
                "${st.stationCode} (${st.vehicleType})$check"
            }
        }

        val totalSt = bundle.orderedStations.size
        val doneSt = bundle.orderedStations.count { it.checklistDone }
        val checklistSummary = when {
            totalSt == 0 -> "Nessuna postazione"
            bundle.isAssistenza -> "Postazione evento"
            doneSt == totalSt -> "Checklist $doneSt/$totalSt ✓"
            else -> "Checklist $doneSt/$totalSt"
        }

        val ivRows = bundle.emergencyInterventions.mapIndexed { idx, iv ->
            val sev = SeverityCode.fromCode(iv.severity)
            val ret = ReturnOutcomeCode.fromCode(iv.returnOutcome)
            val loc = LocationCode.fromCode(iv.locationCode)
            val locLetter = loc?.code.orEmpty()

            val callCode = when {
                iv.presumedClassCode.isNotBlank() && locLetter.isNotBlank() -> "${iv.presumedClassCode}$locLetter"
                iv.presumedClassCode.isNotBlank() -> iv.presumedClassCode
                locLetter.isNotBlank() -> "${sev.label.uppercase()} $locLetter"
                else -> sev.label.uppercase()
            }
            val retEffective = iv.foundPathologyCode.ifBlank { iv.presumedClassCode }
            val returnCode = when {
                retEffective.isNotBlank() && locLetter.isNotBlank() -> "$retEffective$locLetter"
                retEffective.isNotBlank() -> retEffective
                locLetter.isNotBlank() -> "${ret.label.uppercase()} $locLetter"
                else -> ret.label.uppercase()
            }

            val presumedClass = Codici118Catalog.findClass(iv.presumedClassCode)
                ?.let { "${it.code} ${it.label}" }
                ?: iv.presumedClassCode
            val foundPathology = Codici118Catalog.findFoundPathology(iv.foundPathologyCode)
                ?.let { "${it.code} ${it.label}" }
                ?: iv.foundPathologyCode
            val dynamics = iv.dynamicsCsv.split(",")
                .filter { it.isNotBlank() }
                .joinToString(", ") { code ->
                    Codici118Catalog.findDynamic(code)?.let { "${it.code} ${it.label}" } ?: code
                }
            val procedures = iv.proceduresCsv.split(",")
                .filter { it.isNotBlank() }
                .joinToString(", ") { code ->
                    Codici118Catalog.findProcedure(code)?.let { "${it.code} ${it.label}" } ?: code
                }
            val equipment = iv.equipmentCsv.split(",")
                .filter { it.isNotBlank() }
                .joinToString(", ") { key -> CvTorinoCatalog.equipmentNameForKey(key) }

            SingleShiftInterventionRow(
                index = idx + 1,
                callCode = callCode,
                callBgColor = severityColorInt(sev),
                callTextColor = severityTextColorInt(sev),
                returnCode = returnCode,
                returnBgColor = returnColorInt(ret),
                returnTextColor = returnTextColorInt(ret),
                hasReturn = ret != ReturnOutcomeCode.NONE,
                presumedClass = presumedClass,
                foundPathology = foundPathology,
                dynamics = dynamics,
                procedures = procedures,
                equipment = equipment,
                notes = iv.notes.trim()
            )
        }

        return SingleShiftReportDetails(
            dateFormatted = dateFormatted,
            kindLabel = kindLabel,
            startTime = shift.startTime,
            endTime = shift.endTime,
            durationMinutes = durationMin,
            durationFormatted = formatDurationMinutes(durationMin),
            statusLabel = statusLabel,
            notes = shift.notes.trim(),
            isAssistenza = bundle.isAssistenza,
            eventName = shift.supportSquad.trim(),
            stations = stationsList,
            checklistSummary = checklistSummary,
            interventions = ivRows,
            secondaryTripsCount = bundle.secondaryTrips.size
        )
    }

    private fun severityColorInt(sev: SeverityCode): Int = when (sev) {
        SeverityCode.BIANCO -> Color.rgb(245, 245, 245)
        SeverityCode.VERDE -> Color.rgb(46, 125, 50)
        SeverityCode.GIALLO -> Color.rgb(249, 168, 37)
        SeverityCode.ROSSO -> Color.rgb(198, 40, 40)
    }

    private fun severityTextColorInt(sev: SeverityCode): Int = when (sev) {
        SeverityCode.BIANCO -> Color.rgb(38, 50, 56)
        SeverityCode.GIALLO -> Color.rgb(26, 20, 0)
        else -> Color.WHITE
    }

    private fun returnColorInt(ret: ReturnOutcomeCode): Int = when (ret) {
        ReturnOutcomeCode.BIANCO -> Color.rgb(245, 245, 245)
        ReturnOutcomeCode.VERDE -> Color.rgb(46, 125, 50)
        ReturnOutcomeCode.GIALLO -> Color.rgb(249, 168, 37)
        ReturnOutcomeCode.ROSSO -> Color.rgb(198, 40, 40)
        ReturnOutcomeCode.NERO -> Color.rgb(28, 28, 28)
        ReturnOutcomeCode.NONE -> Color.rgb(207, 216, 220)
    }

    private fun returnTextColorInt(ret: ReturnOutcomeCode): Int = when (ret) {
        ReturnOutcomeCode.BIANCO, ReturnOutcomeCode.NONE -> Color.rgb(38, 50, 56)
        ReturnOutcomeCode.GIALLO -> Color.rgb(26, 20, 0)
        else -> Color.WHITE
    }
}
