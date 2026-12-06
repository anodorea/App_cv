package it.cvto.diario.data.schedule

import android.content.Context
import it.cvto.diario.data.db.ShiftStatus
import it.cvto.diario.data.db.ShiftWithDetails
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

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
    val anchorDate: LocalDate,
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

    private val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun loadPrefsSummary(context: Context): ReminderAndSchedulePrefs {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val anchorStr = prefs.getString(KEY_ANCHOR_DATE, null)
        val parsedAnchor = runCatching {
            if (anchorStr != null) LocalDate.parse(anchorStr) else ShiftScheduleEngine.DEFAULT_ANCHOR_DATE
        }.getOrElse { ShiftScheduleEngine.DEFAULT_ANCHOR_DATE }
        val squadNumber = prefs.getInt(
            KEY_SQUAD_NUMBER,
            ShiftScheduleEngine.squadNumberForAnchor(parsedAnchor)
        ).coerceIn(1, 9)
        val effectiveAnchor = ShiftScheduleEngine.anchorDateForSquad(squadNumber)
        val notifyEnabled = prefs.getBoolean(KEY_PRE_SHIFT_NOTIFY_ENABLED, false)
        val notifyMinutes = prefs.getInt(KEY_PRE_SHIFT_NOTIFY_MINUTES, DEFAULT_PRE_SHIFT_MINUTES)
            .coerceIn(15, 720)
        return ReminderAndSchedulePrefs(
            squadNumber = squadNumber,
            anchorDate = effectiveAnchor,
            preShiftNotifyEnabled = notifyEnabled,
            preShiftNotifyMinutes = notifyMinutes
        )
    }

    fun resolveCurrentOrNext(
        now: LocalDateTime,
        anchorDate: LocalDate,
        byDate: Map<LocalDate, List<ShiftWithDetails>>
    ): ResolvedNextShift? {
        val today = now.toLocalDate()
        for (offset in -1L..45L) {
            val date = today.plusDays(offset)
            val valid = candidatesForDate(date, now, anchorDate, byDate)
                .filter { it.endDateTime.isAfter(now) }
                .minByOrNull { it.startDateTime }
            if (valid != null) return valid
        }
        return null
    }

    fun resolveNextForReminder(
        now: LocalDateTime,
        leadMinutes: Int,
        anchorDate: LocalDate,
        byDate: Map<LocalDate, List<ShiftWithDetails>>
    ): Pair<ResolvedNextShift, LocalDateTime>? {
        val today = now.toLocalDate()
        for (offset in 0L..45L) {
            val date = today.plusDays(offset)
            val match = candidatesForDate(date, now, anchorDate, byDate)
                .map { cand -> cand to cand.startDateTime.minusMinutes(leadMinutes.toLong()) }
                .filter { (_, trigger) -> trigger.isAfter(now) }
                .minByOrNull { (_, trigger) -> trigger }
            if (match != null) return match
        }
        return null
    }

    private fun candidatesForDate(
        date: LocalDate,
        now: LocalDateTime,
        anchorDate: LocalDate,
        byDate: Map<LocalDate, List<ShiftWithDetails>>
    ): List<ResolvedNextShift> {
        val savedForDay = byDate[date].orEmpty()
        val candidates = mutableListOf<ResolvedNextShift>()

        savedForDay.filter { it.shift.status != ShiftStatus.SALTATA.code && !it.isAssistenza }.forEach { saved ->
            val start = runCatching { LocalTime.parse(saved.shift.startTime, timeFmt) }
                .getOrElse { LocalTime.of(20, 0) }
            val end = runCatching { LocalTime.parse(saved.shift.endTime, timeFmt) }
                .getOrElse { LocalTime.of(6, 0) }
            val active = isShiftActiveAt(date, start, end, now)
            val endDt = shiftEndDateTime(date, start, end)
            val remaining = if (active) ChronoUnit.MINUTES.between(now, endDt).coerceAtLeast(0L) else 0L
            candidates.add(
                ResolvedNextShift(
                    date = date,
                    kind = ShiftKind.fromCode(saved.shift.kind),
                    startTime = start,
                    endTime = end,
                    savedShift = saved,
                    isInProgress = active,
                    remainingMinutes = remaining
                )
            )
        }

        val autoNight = ShiftScheduleEngine.scheduledNightForDate(date, anchorDate)
        if (autoNight != null) {
            val alreadyHandled = savedForDay.any { it.shift.kind == autoNight.kind.code }
            if (!alreadyHandled) {
                val active = isShiftActiveAt(date, autoNight.startTime, autoNight.endTime, now)
                val endDt = shiftEndDateTime(date, autoNight.startTime, autoNight.endTime)
                val remaining = if (active) ChronoUnit.MINUTES.between(now, endDt).coerceAtLeast(0L) else 0L
                candidates.add(
                    ResolvedNextShift(
                        date = date,
                        kind = autoNight.kind,
                        startTime = autoNight.startTime,
                        endTime = autoNight.endTime,
                        savedShift = null,
                        isInProgress = active,
                        remainingMinutes = remaining
                    )
                )
            }
        }
        return candidates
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
