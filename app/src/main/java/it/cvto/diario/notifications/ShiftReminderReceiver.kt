package it.cvto.diario.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import it.cvto.diario.data.db.CvDatabase
import it.cvto.diario.data.schedule.NextShiftResolver
import it.cvto.diario.widget.NextShiftWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ShiftReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == ShiftReminderManager.ACTION_SHIFT_REMINDER) {
            ShiftReminderManager.showNotification(context, intent)
        }

        val shouldSync = action == ShiftReminderManager.ACTION_SHIFT_REMINDER ||
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED

        if (!shouldSync) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = NextShiftResolver.loadPrefsSummary(appContext)
                val shifts = CvDatabase.getInstance(appContext).dao().getAllShiftsForBackup()
                ShiftReminderManager.reschedule(
                    context = appContext,
                    enabled = prefs.preShiftNotifyEnabled,
                    leadMinutes = prefs.preShiftNotifyMinutes,
                    anchorDate = prefs.anchorDate,
                    shifts = shifts
                )
                NextShiftWidgetProvider.updateAll(
                    context = appContext,
                    squadNumber = prefs.squadNumber,
                    anchorDate = prefs.anchorDate,
                    shifts = shifts
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
