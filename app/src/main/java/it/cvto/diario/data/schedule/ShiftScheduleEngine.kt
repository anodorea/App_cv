package it.cvto.diario.data.schedule

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

enum class ShiftKind(val code: String, val label: String) {
    NOTTURNA(code = "NOTTURNA", label = "Guardia notturna"),
    FESTIVA_DIURNA(code = "FESTIVA_DIURNA", label = "Guardia festiva diurna"),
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
    val DEFAULT_ANCHOR_DATE: LocalDate = LocalDate.of(2026, 12, 6)

    val FESTIVO_DIURNO_START: LocalTime = LocalTime.of(8, 0)
    val FESTIVO_DIURNO_END: LocalTime = LocalTime.of(19, 0)

    val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    val dateFormatterIt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    /**
     * Verifica se la data è festiva secondo il calendario italiano + San Giovanni (24 giugno, Torino).
     */
    fun isFestivo(date: LocalDate): Boolean {
        if (date.dayOfWeek == DayOfWeek.SUNDAY) return true

        val monthDay = date.monthValue to date.dayOfMonth
        val fixedHolidays = setOf(
            1 to 1,   // Capodanno
            1 to 6,   // Epifania
            4 to 25,  // Liberazione
            5 to 1,   // Festa dei Lavoratori
            6 to 2,   // Festa della Repubblica
            6 to 24,  // San Giovanni (Patrono di Torino)
            8 to 15,  // Ferragosto
            11 to 1,  // Tutti i Santi
            12 to 8,  // Immacolata Concezione
            12 to 25, // Natale
            12 to 26  // Santo Stefano
        )
        if (monthDay in fixedHolidays) return true

        val easter = easterSunday(date.year)
        val easterMonday = easter.plusDays(1)
        return date == easter || date == easterMonday
    }

    /**
     * Ritorna true se la notte appartiene al turno della squadra (1 notte ogni 9 giorni, 8 di riposo).
     */
    fun isNightShiftDate(date: LocalDate, anchorDate: LocalDate = DEFAULT_ANCHOR_DATE): Boolean {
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

    fun earlyArrivalTime(start: LocalTime, minutesBefore: Int = 15): LocalTime =
        start.minusMinutes(minutesBefore.toLong())

    fun anchorDateForSquad(squadNumber: Int): LocalDate {
        val sq = squadNumber.coerceIn(1, 9)
        val offsetDays = (sq % 9).toLong()
        return DEFAULT_ANCHOR_DATE.plusDays(offsetDays)
    }

    fun squadNumberForAnchor(anchorDate: LocalDate): Int {
        val diff = ChronoUnit.DAYS.between(DEFAULT_ANCHOR_DATE, anchorDate)
        val mod = (((diff % 9L) + 9L) % 9L).toInt()
        return if (mod == 0) 9 else mod
    }

    fun scheduledNightForDate(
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

    fun upcomingScheduledNights(
        fromDate: LocalDate,
        count: Int,
        anchorDate: LocalDate = DEFAULT_ANCHOR_DATE
    ): List<ScheduledShiftCandidate> {
        val result = mutableListOf<ScheduledShiftCandidate>()
        var cursor = fromDate
        var guard = 0
        while (result.size < count && guard < 365) {
            scheduledNightForDate(cursor, anchorDate)?.let { result.add(it) }
            cursor = cursor.plusDays(1)
            guard++
        }
        return result
    }

    fun scheduledNightsInMonth(
        yearMonth: YearMonth,
        anchorDate: LocalDate = DEFAULT_ANCHOR_DATE
    ): Map<LocalDate, ScheduledShiftCandidate> {
        val result = linkedMapOf<LocalDate, ScheduledShiftCandidate>()
        val daysInMonth = yearMonth.lengthOfMonth()
        for (day in 1..daysInMonth) {
            val date = yearMonth.atDay(day)
            scheduledNightForDate(date, anchorDate)?.let { result[date] = it }
        }
        return result
    }

    private fun easterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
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
        return LocalDate.of(year, month, day)
    }
}
