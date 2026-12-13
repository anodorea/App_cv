package it.cvto.diario.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import it.cvto.diario.MainActivity
import it.cvto.diario.R
import it.cvto.diario.data.db.CvDatabase
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.schedule.NextShiftResolver
import it.cvto.diario.data.schedule.ResolvedNextShift
import it.cvto.diario.data.schedule.ShiftKind
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

class NextShiftWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAllFromStorage(appContext)
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAllFromStorage(appContext)
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_WIDGET_REFRESH) {
            val pendingResult = goAsync()
            val appContext = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    updateAllFromStorage(appContext)
                } catch (_: Throwable) {
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelRefreshAlarm(context.applicationContext)
    }

    companion object {
        const val ACTION_WIDGET_REFRESH = "it.cvto.diario.ACTION_WIDGET_REFRESH"
        private const val REFRESH_REQUEST_CODE = 4102
        private const val OPEN_APP_REQUEST_CODE = 4100

        private val italianLocale: Locale = Locale.ITALY
        private val shortDateFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE dd MMM", italianLocale)
        private val fullDateFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE dd MMMM", italianLocale)

        suspend fun updateAllFromStorage(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, NextShiftWidgetProvider::class.java))
            if (ids.isEmpty()) {
                cancelRefreshAlarm(appContext)
                return
            }
            val prefs = NextShiftResolver.loadPrefsSummary(appContext)
            val shifts = CvDatabase.getInstance(appContext).dao().getAllShiftsForBackup()
            updateAll(
                context = appContext,
                squadNumber = prefs.squadNumber,
                shifts = shifts
            )
        }

        fun updateAll(
            context: Context,
            squadNumber: Int,
            shifts: List<ShiftWithDetails>
        ) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, NextShiftWidgetProvider::class.java))
            if (ids.isEmpty()) {
                cancelRefreshAlarm(appContext)
                return
            }

            val now = LocalDateTime.now()
            val today = now.toLocalDate()
            val byDate = shifts
                .mapNotNull { s ->
                    runCatching { LocalDate.parse(s.shift.dateIso) }.getOrNull()?.let { it to s }
                }
                .groupBy({ it.first }, { it.second })
            val next = NextShiftResolver.resolveCurrentOrNext(now, squadNumber, byDate)
            val openPending = buildOpenPendingIntent(appContext)

            val compactViews = buildCompactViews(appContext, openPending, today, next)
            val wideViews = buildWideViews(appContext, openPending, today, next)
            val squareViews = buildSquareViews(appContext, openPending, today, next)
            val expandedViews = buildExpandedViews(appContext, openPending, today, next)

            ids.forEach { widgetId ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val responsive = RemoteViews(
                        mapOf(
                            SizeF(80f, 36f) to compactViews,
                            SizeF(195f, 36f) to wideViews,
                            SizeF(80f, 115f) to squareViews,
                            SizeF(195f, 115f) to expandedViews
                        )
                    )
                    manager.updateAppWidget(widgetId, responsive)
                } else {
                    val options = manager.getAppWidgetOptions(widgetId)
                    val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 110)
                    val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 40)
                    val chosen = when {
                        minW >= 195 && minH >= 115 -> expandedViews
                        minW >= 195 -> wideViews
                        minH >= 115 -> squareViews
                        else -> compactViews
                    }
                    manager.updateAppWidget(widgetId, chosen)
                }
            }
            scheduleNextRefresh(appContext, now, next)
        }

        private fun buildOpenPendingIntent(context: Context): PendingIntent {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                OPEN_APP_REQUEST_CODE,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun shortKindLabel(kind: ShiftKind): String = when (kind) {
            ShiftKind.NOTTURNA -> "Notturna"
            ShiftKind.FESTIVA_DIURNA -> "Festiva"
            ShiftKind.DIURNA_SABATO -> "Diurna"
            ShiftKind.SUPPORTO -> "Supporto"
            ShiftKind.ASSISTENZA -> "Assistenza"
        }

        private fun compactDaysBadge(daysDiff: Long): String = when {
            daysDiff == 0L -> "OGGI"
            daysDiff == 1L -> "DOMANI"
            daysDiff < 0L -> "IN CORSO"
            else -> "TRA ${daysDiff}g"
        }

        private fun fullDaysBadge(daysDiff: Long): String = when {
            daysDiff == 0L -> "OGGI"
            daysDiff == 1L -> "DOMANI"
            daysDiff < 0L -> "IN CORSO"
            else -> "TRA $daysDiff GIORNI"
        }

        private fun buildCompactViews(
            context: Context,
            openPending: PendingIntent,
            today: LocalDate,
            next: ResolvedNextShift?
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_next_shift_compact)
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            if (next == null) {
                views.setTextViewText(R.id.widget_badge, "CV TO")
                views.setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_next_bg)
                views.setTextViewText(R.id.widget_time, "118")
                views.setTextViewText(R.id.widget_primary, "Nessun turno")
                return views
            }

            val timeFmt = ShiftScheduleEngine.timeFormatter
            val firstStation = next.savedShift?.orderedStations?.firstOrNull()

            if (next.isInProgress) {
                views.setTextViewText(R.id.widget_badge, "IN TURNO")
                views.setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_live_bg)
                views.setTextViewText(R.id.widget_time, "Fine ${next.endTime.format(timeFmt)}")
                views.setTextViewText(
                    R.id.widget_primary,
                    NextShiftResolver.formatRemaining(next.remainingMinutes)
                )
            } else {
                val daysDiff = ChronoUnit.DAYS.between(today, next.date)
                val datePart = next.date.format(shortDateFmt).replaceFirstChar { it.uppercase() }
                val primary = if (firstStation != null && firstStation.stationCode.isNotBlank()) {
                    "$datePart • ${firstStation.stationCode}"
                } else {
                    datePart
                }
                views.setTextViewText(R.id.widget_badge, compactDaysBadge(daysDiff))
                views.setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_next_bg)
                views.setTextViewText(
                    R.id.widget_time,
                    "${next.startTime.format(timeFmt)}–${next.endTime.format(timeFmt)}"
                )
                views.setTextViewText(R.id.widget_primary, primary)
            }
            return views
        }

        private fun buildWideViews(
            context: Context,
            openPending: PendingIntent,
            today: LocalDate,
            next: ResolvedNextShift?
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_next_shift_wide)
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            if (next == null) {
                views.setTextViewText(R.id.widget_label, "NESSUNA GUARDIA")
                views.setTextViewText(R.id.widget_primary, "Nessun turno")
                views.setTextViewText(R.id.widget_secondary, "Tocca per calendario")
                views.setTextViewText(R.id.widget_badge, "CV TO")
                views.setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_next_bg)
                views.setTextViewText(R.id.widget_footer, "118")
                views.setViewVisibility(R.id.widget_footer, View.VISIBLE)
                return views
            }

            val timeFmt = ShiftScheduleEngine.timeFormatter
            val squadInfo = next.savedShift?.shift?.supportSquad
                ?.takeIf { it.isNotBlank() }
                ?.let { " • $it" }
                .orEmpty()
            val stations = next.savedShift?.orderedStations.orEmpty()
            val stationsText = stations.joinToString(" / ") { "${it.stationCode} ${it.vehicleType}" }

            if (next.isInProgress) {
                val saved = next.savedShift
                val secondary = if (stationsText.isNotBlank() && saved != null) {
                    val countPart = if (saved.isOnlySecondari) {
                        "${saved.secondaryTrips.size} uscite"
                    } else {
                        "${saved.emergencyInterventions.size} interventi"
                    }
                    "$stationsText • $countPart"
                } else {
                    "${shortKindLabel(next.kind)} • ${next.startTime.format(timeFmt)} – ${next.endTime.format(timeFmt)}"
                }
                val footer = if (stationsText.isNotBlank()) shortKindLabel(next.kind) else ""
                views.setTextViewText(R.id.widget_label, "IN GUARDIA")
                views.setTextViewText(
                    R.id.widget_primary,
                    NextShiftResolver.formatRemaining(next.remainingMinutes)
                )
                views.setTextViewText(R.id.widget_secondary, secondary)
                views.setTextViewText(R.id.widget_badge, "Fine ${next.endTime.format(timeFmt)}")
                views.setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_live_bg)
                views.setTextViewText(R.id.widget_footer, footer)
                views.setViewVisibility(
                    R.id.widget_footer,
                    if (footer.isNotBlank()) View.VISIBLE else View.GONE
                )
            } else {
                val daysDiff = ChronoUnit.DAYS.between(today, next.date)
                views.setTextViewText(R.id.widget_label, "PROSSIMA GUARDIA")
                views.setTextViewText(
                    R.id.widget_primary,
                    next.date.format(fullDateFmt).replaceFirstChar { it.uppercase() }
                )
                views.setTextViewText(
                    R.id.widget_secondary,
                    "${shortKindLabel(next.kind)}$squadInfo • ${next.startTime.format(timeFmt)} – ${next.endTime.format(timeFmt)}"
                )
                views.setTextViewText(R.id.widget_badge, fullDaysBadge(daysDiff))
                views.setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_next_bg)
                views.setTextViewText(R.id.widget_footer, stationsText)
                views.setViewVisibility(
                    R.id.widget_footer,
                    if (stationsText.isNotBlank()) View.VISIBLE else View.GONE
                )
            }
            return views
        }

        private fun buildSquareViews(
            context: Context,
            openPending: PendingIntent,
            today: LocalDate,
            next: ResolvedNextShift?
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_next_shift_square)
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            if (next == null) {
                views.setTextViewText(R.id.widget_badge, "CV TO")
                views.setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_next_bg)
                views.setTextViewText(R.id.widget_label, "118")
                views.setTextViewText(R.id.widget_primary, "Nessun turno")
                views.setTextViewText(R.id.widget_secondary, "Tocca per\naprire")
                views.setTextViewText(R.id.widget_footer, "Calendario")
                return views
            }

            val timeFmt = ShiftScheduleEngine.timeFormatter
            val stations = next.savedShift?.orderedStations.orEmpty()
            val stationsText = stations.joinToString(" / ") { "${it.stationCode} ${it.vehicleType}" }

            if (next.isInProgress) {
                val saved = next.savedShift
                val footer = if (stationsText.isNotBlank() && saved != null) {
                    val countShort = if (saved.isOnlySecondari) {
                        "${saved.secondaryTrips.size} usc."
                    } else {
                        "${saved.emergencyInterventions.size} int."
                    }
                    "$stationsText • $countShort"
                } else {
                    shortKindLabel(next.kind)
                }
                views.setTextViewText(R.id.widget_badge, "IN TURNO")
                views.setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_live_bg)
                views.setTextViewText(R.id.widget_label, "FINE ${next.endTime.format(timeFmt)}")
                views.setTextViewText(
                    R.id.widget_primary,
                    NextShiftResolver.formatRemaining(next.remainingMinutes)
                )
                views.setTextViewText(
                    R.id.widget_secondary,
                    "${shortKindLabel(next.kind)}\n${next.startTime.format(timeFmt)} – ${next.endTime.format(timeFmt)}"
                )
                views.setTextViewText(R.id.widget_footer, footer)
            } else {
                val daysDiff = ChronoUnit.DAYS.between(today, next.date)
                views.setTextViewText(R.id.widget_badge, compactDaysBadge(daysDiff))
                views.setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_next_bg)
                views.setTextViewText(R.id.widget_label, "")
                views.setTextViewText(
                    R.id.widget_primary,
                    next.date.format(shortDateFmt).replaceFirstChar { it.uppercase() }
                )
                views.setTextViewText(
                    R.id.widget_secondary,
                    "${shortKindLabel(next.kind)}\n${next.startTime.format(timeFmt)} – ${next.endTime.format(timeFmt)}"
                )
                views.setTextViewText(
                    R.id.widget_footer,
                    stationsText.ifBlank { "Da assegnare" }
                )
            }
            return views
        }

        private fun buildExpandedViews(
            context: Context,
            openPending: PendingIntent,
            today: LocalDate,
            next: ResolvedNextShift?
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_next_shift)
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            if (next == null) {
                views.setTextViewText(R.id.widget_label, "NESSUNA GUARDIA")
                views.setTextViewText(R.id.widget_badge, "CV TO")
                views.setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_next_bg)
                views.setTextViewText(R.id.widget_primary, "Nessun turno programmato")
                views.setTextViewText(R.id.widget_secondary, "Tocca per aprire il calendario")
                views.setTextViewText(R.id.widget_footer, "Croce Verde Torino")
                views.setTextViewText(R.id.widget_meta, "")
                views.setViewVisibility(R.id.widget_meta, View.GONE)
                return views
            }

            val timeFmt = ShiftScheduleEngine.timeFormatter
            val squadInfo = next.savedShift?.shift?.supportSquad
                ?.takeIf { it.isNotBlank() }
                ?.let { " • $it" }
                .orEmpty()
            val stations = next.savedShift?.orderedStations.orEmpty()
            val stationsText = stations.joinToString(" / ") { "${it.stationCode} ${it.vehicleType}" }

            if (next.isInProgress) {
                val saved = next.savedShift
                val metaText = if (saved != null) {
                    if (saved.isOnlySecondari) {
                        "${saved.secondaryTrips.size} uscite"
                    } else {
                        "${saved.emergencyInterventions.size} interventi"
                    }
                } else {
                    ""
                }
                views.setTextViewText(R.id.widget_label, "IN GUARDIA")
                views.setTextViewText(R.id.widget_badge, "Fine ${next.endTime.format(timeFmt)}")
                views.setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_live_bg)
                views.setTextViewText(
                    R.id.widget_primary,
                    NextShiftResolver.formatRemaining(next.remainingMinutes)
                )
                views.setTextViewText(
                    R.id.widget_secondary,
                    "${next.kind.label}$squadInfo • ${next.startTime.format(timeFmt)} – ${next.endTime.format(timeFmt)}"
                )
                views.setTextViewText(
                    R.id.widget_footer,
                    stationsText.ifBlank { "Postazione non segnata" }
                )
                views.setTextViewText(R.id.widget_meta, metaText)
                views.setViewVisibility(
                    R.id.widget_meta,
                    if (metaText.isNotBlank()) View.VISIBLE else View.GONE
                )
            } else {
                val daysDiff = ChronoUnit.DAYS.between(today, next.date)
                views.setTextViewText(R.id.widget_label, "PROSSIMA GUARDIA")
                views.setTextViewText(R.id.widget_badge, fullDaysBadge(daysDiff))
                views.setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_next_bg)
                views.setTextViewText(
                    R.id.widget_primary,
                    next.date.format(fullDateFmt).replaceFirstChar { it.uppercase() }
                )
                views.setTextViewText(
                    R.id.widget_secondary,
                    "${next.kind.label}$squadInfo • ${next.startTime.format(timeFmt)} – ${next.endTime.format(timeFmt)}"
                )
                views.setTextViewText(
                    R.id.widget_footer,
                    stationsText.ifBlank { "Postazione non segnata" }
                )
                views.setTextViewText(R.id.widget_meta, "")
                views.setViewVisibility(R.id.widget_meta, View.GONE)
            }

            return views
        }

        private fun scheduleNextRefresh(
            context: Context,
            now: LocalDateTime,
            next: ResolvedNextShift?
        ) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val nextRefresh = if (next == null) {
                now.toLocalDate().plusDays(1).atTime(0, 5)
            } else if (next.isInProgress) {
                val tenMin = now.plusMinutes(10)
                val endPlus = next.endDateTime.plusMinutes(1)
                if (endPlus.isBefore(tenMin)) endPlus else tenMin
            } else {
                val midnight = now.toLocalDate().plusDays(1).atTime(0, 1)
                val startDt = next.startDateTime
                if (startDt.isAfter(now) && startDt.isBefore(midnight)) startDt else midnight
            }

            val refreshIntent = Intent(context, NextShiftWidgetProvider::class.java).apply {
                action = ACTION_WIDGET_REFRESH
            }
            val pending = PendingIntent.getBroadcast(
                context,
                REFRESH_REQUEST_CODE,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerMillis = nextRefresh.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, triggerMillis, pending)
            }
        }

        private fun cancelRefreshAlarm(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val refreshIntent = Intent(context, NextShiftWidgetProvider::class.java).apply {
                action = ACTION_WIDGET_REFRESH
            }
            val existing = PendingIntent.getBroadcast(
                context,
                REFRESH_REQUEST_CODE,
                refreshIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (existing != null) {
                alarmManager.cancel(existing)
                existing.cancel()
            }
        }
    }
}
