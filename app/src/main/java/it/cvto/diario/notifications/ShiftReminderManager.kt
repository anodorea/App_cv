package it.cvto.diario.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import it.cvto.diario.MainActivity
import it.cvto.diario.R
import it.cvto.diario.data.db.CvDatabase
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.schedule.NextShiftResolver
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object ShiftReminderManager {

    const val CHANNEL_ID = "cv_shift_reminders"
    const val ACTION_SHIFT_REMINDER = "it.cvto.diario.ACTION_SHIFT_REMINDER"
    private const val REQUEST_CODE = 4101
    private const val NOTIFICATION_ID = 4101

    private const val EXTRA_KIND_LABEL = "extra_kind_label"
    private const val EXTRA_START_TIME = "extra_start_time"
    private const val EXTRA_END_TIME = "extra_end_time"
    private const val EXTRA_STATIONS = "extra_stations"
    private const val EXTRA_LEAD_MINUTES = "extra_lead_minutes"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Promemoria guardie",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Avvisi locali prima dell'inizio delle guardie in programma"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun reschedule(
        context: Context,
        enabled: Boolean,
        leadMinutes: Int,
        anchorDate: LocalDate,
        shifts: List<ShiftWithDetails>
    ) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val cancelIntent = Intent(appContext, ShiftReminderReceiver::class.java).apply {
            action = ACTION_SHIFT_REMINDER
        }
        val existingPending = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            cancelIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existingPending != null) {
            alarmManager.cancel(existingPending)
            existingPending.cancel()
        }

        if (!enabled) return

        val now = LocalDateTime.now()
        val byDate = shifts.groupBy {
            runCatching { LocalDate.parse(it.shift.dateIso) }.getOrElse { now.toLocalDate() }
        }
        val resolved = NextShiftResolver.resolveNextForReminder(
            now = now,
            leadMinutes = leadMinutes,
            anchorDate = anchorDate,
            byDate = byDate
        ) ?: return

        val (shift, triggerTime) = resolved
        val timeFmt = ShiftScheduleEngine.timeFormatter
        val stationsSummary = shift.savedShift?.orderedStations
            ?.joinToString(", ") { "${it.stationCode} (${it.vehicleType})" }
            .orEmpty()
        val squadSuffix = shift.savedShift?.shift?.supportSquad
            ?.takeIf { it.isNotBlank() }
            ?.let { " • $it" }
            .orEmpty()

        val fireIntent = Intent(appContext, ShiftReminderReceiver::class.java).apply {
            action = ACTION_SHIFT_REMINDER
            putExtra(EXTRA_KIND_LABEL, "${shift.kind.label}$squadSuffix")
            putExtra(EXTRA_START_TIME, shift.startTime.format(timeFmt))
            putExtra(EXTRA_END_TIME, shift.endTime.format(timeFmt))
            putExtra(EXTRA_STATIONS, stationsSummary)
            putExtra(EXTRA_LEAD_MINUTES, leadMinutes)
        }
        val firePending = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            fireIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerMillis = triggerTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, firePending)
    }

    suspend fun rescheduleFromStorage(context: Context) {
        val appContext = context.applicationContext
        val prefs = NextShiftResolver.loadPrefsSummary(appContext)
        val shifts = CvDatabase.getInstance(appContext).dao().getAllShiftsForBackup()
        reschedule(
            context = appContext,
            enabled = prefs.preShiftNotifyEnabled,
            leadMinutes = prefs.preShiftNotifyMinutes,
            anchorDate = prefs.anchorDate,
            shifts = shifts
        )
    }

    fun showNotification(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        if (!hasNotificationPermission(appContext)) return
        ensureChannel(appContext)

        val kindLabel = intent.getStringExtra(EXTRA_KIND_LABEL).orEmpty().ifBlank { "Guardia 118" }
        val startStr = intent.getStringExtra(EXTRA_START_TIME).orEmpty()
        val endStr = intent.getStringExtra(EXTRA_END_TIME).orEmpty()
        val stations = intent.getStringExtra(EXTRA_STATIONS).orEmpty()
        val leadMinutes = intent.getIntExtra(
            EXTRA_LEAD_MINUTES,
            NextShiftResolver.DEFAULT_PRE_SHIFT_MINUTES
        )

        val contentText = buildString {
            append(kindLabel)
            if (startStr.isNotBlank() && endStr.isNotBlank()) {
                append(" • $startStr – $endStr")
            }
            if (stations.isNotBlank()) {
                append(" • Post. $stations")
            }
        }

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_cross)
            .setColor(0xFF00873E.toInt())
            .setContentTitle("Guardia tra ${NextShiftResolver.formatLeadMinutes(leadMinutes)}")
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPending)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
        }
    }
}
