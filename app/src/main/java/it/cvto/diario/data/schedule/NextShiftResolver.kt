package it.cvto.diario.data.schedule

import android.content.Context
import it.cvto.diario.data.db.ShiftStatus
import it.cvto.diario.data.db.ShiftWithDetails
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

data class ResolvedNextShift(
    val date: LocalDate,
    val kind: ShiftKind,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val savedShift: ShiftWithDetails?,
    val isInProgress: Boolean,
    val remainingMinutes: Long
) {
    val startDateTime: LocalDateTime
        get() = date.atTime(startTime)

    val endDateTime: LocalDateTime
        get() = NextShiftResolver.shiftEndDateTime(date, startTime, endTime)
}

data class ReminderAndSchedulePrefs(
    val squadNumber: Int,
    val preShiftNotifyEnabled: Boolean,
    val preShiftNotifyMinutes: Int
)

object NextShiftResolver {

    const val PREFS_NAME = "diario_cv_prefs"
    const val KEY_ANCHOR_DATE = "anchor_date_iso"
    const val KEY_SQUAD_NUMBER = "squad_number"
    const val KEY_PRE_SHIFT_NOTIFY_ENABLED = "pre_shift_notify_enabled"
    const val KEY_PRE_SHIFT_NOTIFY_MINUTES = "pre_shift_notify_minutes"
    const val DEFAULT_PRE_SHIFT_MINUTES = 60

    fun loadPrefsSummary(context: Context): ReminderAndSchedulePrefs {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val anchorStr = prefs.getString(KEY_ANCHOR_DATE, null)
        val parsedAnchor = runCatching {
            if (anchorStr != null) LocalDate.parse(anchorStr) else ShiftScheduleEngine.DEFAULT_ANCHOR_DATE
        }.getOrElse { ShiftScheduleEngine.DEFAULT_ANCHOR_DATE }
        val rawSquad = prefs.getInt(
            KEY_SQUAD_NUMBER,
            ShiftScheduleEngine.squadNumberForAnchor(parsedAnchor)
        )
        val squadNumber = ShiftScheduleEngine.normalizeSquadNumber(rawSquad)
        val notifyEnabled = prefs.getBoolean(KEY_PRE_SHIFT_NOTIFY_ENABLED, false)
        val notifyMinutes = prefs.getInt(KEY_PRE_SHIFT_NOTIFY_MINUTES, DEFAULT_PRE_SHIFT_MINUTES)
            .coerceIn(15, 720)
        return ReminderAndSchedulePrefs(
            squadNumber = squadNumber,
            preShiftNotifyEnabled = notifyEnabled,
            preShiftNotifyMinutes = notifyMinutes
        )
    }

    fun resolveCurrentOrNext(
        now: LocalDateTime,
        squadNumber: Int,
        byDate: Map<LocalDate, List<ShiftWithDetails>>
    ): ResolvedNextShift? {
        val today = now.toLocalDate()
        for (offset in -1L..45L) {
            val date = today.plusDays(offset)
            val valid = candidatesForDate(date, now, squadNumber, byDate)
                .filter { it.endDateTime.isAfter(now) }
                .minByOrNull { it.startDateTime }
            if (valid != null) return valid
        }
        return null
    }

    fun resolveNextForReminder(
        now: LocalDateTime,
        leadMinutes: Int,
        squadNumber: Int,
        byDate: Map<LocalDate, List<ShiftWithDetails>>
    ): Pair<ResolvedNextShift, Instant>? {
        val zone = ZoneId.systemDefault()
        val nowInstant = now.atZone(zone).toInstant()
        val today = now.toLocalDate()
        for (offset in 0L..45L) {
            val date = today.plusDays(offset)
            val match = candidatesForDate(date, now, squadNumber, byDate)
                .map { cand ->
                    val triggerInstant = cand.startDateTime.atZone(zone).toInstant()
                        .minusSeconds(leadMinutes.toLong() * 60L)
                    cand to triggerInstant
                }
                .filter { (_, trigger) -> trigger.isAfter(nowInstant) }
                .minByOrNull { (_, trigger) -> trigger }
            if (match != null) return match
        }
        return null
    }

    private fun candidatesForDate(
        date: LocalDate,
        now: LocalDateTime,
        squadNumber: Int,
        byDate: Map<LocalDate, List<ShiftWithDetails>>
    ): List<ResolvedNextShift> {
        val savedForDay = byDate[date].orEmpty()
        val candidates = mutableListOf<ResolvedNextShift>()

        savedForDay.filter { it.shift.status != ShiftStatus.SALTATA.code && !it.isAssistenza }.forEach { saved ->
            val kind = ShiftKind.fromCode(saved.shift.kind)
            val (start, end) = parseShiftTimes(saved.shift.startTime, saved.shift.endTime, kind)
            val active = isShiftActiveAt(date, start, end, now)
            val remaining = if (active) remainingMinutesUntilEnd(date, start, end, now) else 0L
            candidates.add(
                ResolvedNextShift(
                    date = date,
                    kind = kind,
                    startTime = start,
                    endTime = end,
                    savedShift = saved,
                    isInProgress = active,
                    remainingMinutes = remaining
                )
            )
        }

        val autoShift = ShiftScheduleEngine.scheduledShiftForDate(date, squadNumber)
        if (autoShift != null) {
            val alreadyHandled = savedForDay.any { ShiftKind.fromCode(it.shift.kind) == autoShift.kind }
            if (!alreadyHandled) {
                val active = isShiftActiveAt(date, autoShift.startTime, autoShift.endTime, now)
                val remaining = if (active) {
                    remainingMinutesUntilEnd(date, autoShift.startTime, autoShift.endTime, now)
                } else {
                    0L
                }
                candidates.add(
                    ResolvedNextShift(
                        date = date,
                        kind = autoShift.kind,
                        startTime = autoShift.startTime,
                        endTime = autoShift.endTime,
                        savedShift = null,
                        isInProgress = active,
                        remainingMinutes = remaining
                    )
                )
            }
        }
        return candidates
    }

    fun remainingMinutesUntilEnd(
        date: LocalDate,
        start: LocalTime,
        end: LocalTime,
        now: LocalDateTime = LocalDateTime.now()
    ): Long {
        val zone = ZoneId.systemDefault()
        val endZoned = shiftEndDateTime(date, start, end).atZone(zone)
        return Duration.between(now.atZone(zone), endZoned).toMinutes().coerceAtLeast(0L)
    }

    fun parseShiftTimes(
        startTime: String,
        endTime: String,
        kind: ShiftKind = ShiftKind.NOTTURNA
    ): Pair<LocalTime, LocalTime> {
        val defaultStart = when (kind) {
            ShiftKind.DIURNA_SABATO -> LocalTime.of(7, 0)
            ShiftKind.ASSISTENZA, ShiftKind.FESTIVA_DIURNA -> LocalTime.of(8, 0)
            ShiftKind.NOTTURNA, ShiftKind.SUPPORTO -> LocalTime.of(20, 0)
        }
        val defaultEnd = when (kind) {
            ShiftKind.DIURNA_SABATO -> LocalTime.of(20, 0)
            ShiftKind.FESTIVA_DIURNA -> LocalTime.of(19, 0)
            ShiftKind.ASSISTENZA -> LocalTime.of(18, 0)
            ShiftKind.NOTTURNA, ShiftKind.SUPPORTO -> LocalTime.of(6, 0)
        }
        val fmt = ShiftScheduleEngine.timeFormatter
        val start = runCatching { LocalTime.parse(startTime.trim(), fmt) }.getOrElse { defaultStart }
        val end = runCatching { LocalTime.parse(endTime.trim(), fmt) }.getOrElse { defaultEnd }
        return start to end
    }

    fun isShiftEnded(
        date: LocalDate,
        start: LocalTime,
        end: LocalTime,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean = !shiftEndDateTime(date, start, end).isAfter(now)

    fun isShiftEnded(
        date: LocalDate,
        startTime: String,
        endTime: String,
        kind: ShiftKind = ShiftKind.NOTTURNA,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        val (start, end) = parseShiftTimes(startTime, endTime, kind)
        return isShiftEnded(date, start, end, now)
    }

    fun isShiftActiveAt(
        date: LocalDate,
        start: LocalTime,
        end: LocalTime,
        now: LocalDateTime
    ): Boolean {
        val startDt = date.atTime(start)
        val endDt = shiftEndDateTime(date, start, end)
        return !now.isBefore(startDt) && now.isBefore(endDt)
    }

    fun shiftEndDateTime(date: LocalDate, start: LocalTime, end: LocalTime): LocalDateTime {
        val endDate = if (end.isAfter(start)) date else date.plusDays(1)
        return endDate.atTime(end)
    }

    fun formatRemaining(remainingMinutes: Long): String {
        val clamped = remainingMinutes.coerceAtLeast(0L)
        val remH = clamped / 60
        val remM = clamped % 60
        return when {
            remH > 0 && remM > 0 -> "Mancano ${remH}h ${remM}m"
            remH > 0 -> "Mancano ${remH}h"
            else -> "Mancano ${remM}m"
        }
    }

    fun formatLeadMinutes(minutes: Int): String = when (minutes) {
        30 -> "30 min"
        60 -> "1 ora"
        120 -> "2 ore"
        180 -> "3 ore"
        else -> "$minutes min"
    }
}
