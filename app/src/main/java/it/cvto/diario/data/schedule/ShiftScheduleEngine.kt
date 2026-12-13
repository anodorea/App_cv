package it.cvto.diario.data.schedule

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.concurrent.ConcurrentHashMap

enum class ShiftKind(val code: String, val label: String) {
    NOTTURNA(code = "NOTTURNA", label = "Guardia notturna"),
    FESTIVA_DIURNA(code = "FESTIVA_DIURNA", label = "Guardia festiva diurna"),
    DIURNA_SABATO(code = "DIURNA_SABATO", label = "Guardia diurna (Sabato)"),
    SUPPORTO(code = "SUPPORTO", label = "Supporto altra squadra"),
    ASSISTENZA(code = "ASSISTENZA", label = "Assistenza sanitaria");

    companion object {
        fun fromCode(code: String?): ShiftKind = when (code) {
            "NOTTURNA", "NOTTURNA_G1", "NOTTURNA_G2" -> NOTTURNA
            "EXTRA", "SUPPORTO" -> SUPPORTO
            else -> entries.firstOrNull { it.code == code } ?: NOTTURNA
        }
    }
}

data class ScheduledShiftCandidate(
    val date: LocalDate,
    val kind: ShiftKind,
    val startTime: LocalTime,
    val endTime: LocalTime
)

object ShiftScheduleEngine {

    /**
     * Data di riferimento predefinita (notte di guardia della squadra a 9 turni).
     * Corrisponde a: 04/10/2026, 13/10/2026, 22/10/2026, 31/10/2026, 09/11/2026,
     * 18/11/2026, 27/11/2026, 06/12/2026, 15/12/2026, 24/12/2026...
     */
    const val DEFAULT_SQUAD_NUMBER: Int = 9
    const val SATURDAY_SQUAD_NUMBER: Int = 10
    val ALL_SQUADS: List<Int> = (1..9).toList() + SATURDAY_SQUAD_NUMBER
    val DEFAULT_ANCHOR_DATE: LocalDate = LocalDate.of(2026, 12, 6)

    val FESTIVO_DIURNO_START: LocalTime = LocalTime.of(8, 0)
    val FESTIVO_DIURNO_END: LocalTime = LocalTime.of(19, 0)

    fun normalizeSquadNumber(squadNumber: Int): Int =
        if (squadNumber == SATURDAY_SQUAD_NUMBER) SATURDAY_SQUAD_NUMBER else squadNumber.coerceIn(1, 9)

    fun isSaturdaySquad(squadNumber: Int): Boolean = squadNumber == SATURDAY_SQUAD_NUMBER

    fun squadLabel(squadNumber: Int): String =
        if (isSaturdaySquad(squadNumber)) "Squadra del sabato" else "Squadra ${squadNumber.coerceIn(1, 9)}"

    fun squadShortLabel(squadNumber: Int): String =
        if (isSaturdaySquad(squadNumber)) "Sq. Sabato" else "Sq. ${squadNumber.coerceIn(1, 9)}"

    fun nightSquadOnDate(date: LocalDate): Int = squadNumberForAnchor(date)

    val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    val dateFormatterIt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    private val FIXED_HOLIDAYS: Set<Int> = setOf(
        101,  // Capodanno
        106,  // Epifania
        425,  // Liberazione
        501,  // Festa dei Lavoratori
        602,  // Festa della Repubblica
        624,  // San Giovanni (Patrono di Torino)
        815,  // Ferragosto
        1101, // Tutti i Santi
        1208, // Immacolata Concezione
        1225, // Natale
        1226  // Santo Stefano
    )

    private val easterCache = ConcurrentHashMap<Int, LocalDate>()

    /**
     * Verifica se la data è festiva secondo il calendario italiano + San Giovanni (24 giugno, Torino).
     */
    fun isFestivo(date: LocalDate): Boolean {
        if (date.dayOfWeek == DayOfWeek.SUNDAY) return true

        val monthDay = date.monthValue * 100 + date.dayOfMonth
        if (monthDay in FIXED_HOLIDAYS) return true

        val easter = easterSunday(date.year)
        val easterMonday = easter.plusDays(1)
        return date == easter || date == easterMonday
    }

    /**
     * Ritorna true se la notte appartiene al turno della squadra (1 notte ogni 9 giorni, 8 di riposo).
     */
    private fun isNightShiftDate(date: LocalDate, anchorDate: LocalDate = DEFAULT_ANCHOR_DATE): Boolean {
        val diff = ChronoUnit.DAYS.between(anchorDate, date)
        val mod = ((diff % 9L) + 9L) % 9L
        return mod == 0L
    }

    /**
     * Calcola l'orario ufficiale di guardia notturna Croce Verde Torino:
     * - Inizio: 19:00 se oggi è festivo, altrimenti 20:00
     * - Termine: 08:00 se domani è festivo, 07:00 se domani è sabato (venerdì notte / festivo pre-sabato), altrimenti 06:00
     */
    fun calculateNightShiftHours(date: LocalDate): Pair<LocalTime, LocalTime> {
        val tomorrow = date.plusDays(1)
        val todayFestivo = isFestivo(date)
        val tomorrowFestivo = isFestivo(tomorrow)

        val start = if (todayFestivo) LocalTime.of(19, 0) else LocalTime.of(20, 0)
        val end = when {
            tomorrowFestivo -> LocalTime.of(8, 0)
            tomorrow.dayOfWeek == DayOfWeek.SATURDAY -> LocalTime.of(7, 0)
            else -> LocalTime.of(6, 0)
        }
        return start to end
    }

    fun calculateSaturdayShiftHours(date: LocalDate): Pair<LocalTime, LocalTime> {
        return if (isFestivo(date)) {
            FESTIVO_DIURNO_START to FESTIVO_DIURNO_END
        } else {
            LocalTime.of(7, 0) to LocalTime.of(20, 0)
        }
    }

    fun anchorDateForSquad(squadNumber: Int): LocalDate {
        if (isSaturdaySquad(squadNumber)) return DEFAULT_ANCHOR_DATE
        val sq = squadNumber.coerceIn(1, 9)
        val offsetDays = (sq % 9).toLong()
        return DEFAULT_ANCHOR_DATE.plusDays(offsetDays)
    }

    fun squadNumberForAnchor(anchorDate: LocalDate): Int {
        val diff = ChronoUnit.DAYS.between(DEFAULT_ANCHOR_DATE, anchorDate)
        val mod = (((diff % 9L) + 9L) % 9L).toInt()
        return if (mod == 0) 9 else mod
    }

    private fun scheduledNightForDate(
        date: LocalDate,
        anchorDate: LocalDate = DEFAULT_ANCHOR_DATE
    ): ScheduledShiftCandidate? {
        if (!isNightShiftDate(date, anchorDate)) return null
        val (start, end) = calculateNightShiftHours(date)
        return ScheduledShiftCandidate(
            date = date,
            kind = ShiftKind.NOTTURNA,
            startTime = start,
            endTime = end
        )
    }

    fun scheduledShiftForDate(
        date: LocalDate,
        squadNumber: Int
    ): ScheduledShiftCandidate? {
        if (isSaturdaySquad(squadNumber)) {
            if (date.dayOfWeek != DayOfWeek.SATURDAY) return null
            val (start, end) = calculateSaturdayShiftHours(date)
            return ScheduledShiftCandidate(
                date = date,
                kind = ShiftKind.DIURNA_SABATO,
                startTime = start,
                endTime = end
            )
        }
        return scheduledNightForDate(date, anchorDateForSquad(squadNumber))
    }

    fun upcomingScheduledShifts(
        fromDate: LocalDate,
        count: Int,
        squadNumber: Int
    ): List<ScheduledShiftCandidate> {
        val result = mutableListOf<ScheduledShiftCandidate>()
        var cursor = fromDate
        var guard = 0
        while (result.size < count && guard < 365) {
            scheduledShiftForDate(cursor, squadNumber)?.let { result.add(it) }
            cursor = cursor.plusDays(1)
            guard++
        }
        return result
    }

    fun scheduledShiftsInMonth(
        yearMonth: YearMonth,
        squadNumber: Int
    ): Map<LocalDate, ScheduledShiftCandidate> {
        val result = linkedMapOf<LocalDate, ScheduledShiftCandidate>()
        val daysInMonth = yearMonth.lengthOfMonth()
        for (day in 1..daysInMonth) {
            val date = yearMonth.atDay(day)
            scheduledShiftForDate(date, squadNumber)?.let { result[date] = it }
        }
        return result
    }

    private fun easterSunday(year: Int): LocalDate = easterCache.computeIfAbsent(year) { y ->
        val a = y % 19
        val b = y / 100
        val c = y % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        LocalDate.of(y, month, day)
    }
}
