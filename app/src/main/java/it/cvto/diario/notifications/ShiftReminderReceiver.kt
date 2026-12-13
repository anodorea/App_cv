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
        when (action) {
            ShiftReminderManager.ACTION_SHIFT_REMINDER ->
                ShiftReminderManager.showNotification(context, intent)
            WalletExpiryReminderManager.ACTION_WALLET_EXPIRY_REMINDER ->
                WalletExpiryReminderManager.showNotification(context, intent)
        }

        val shouldSync = action == ShiftReminderManager.ACTION_SHIFT_REMINDER ||
            action == WalletExpiryReminderManager.ACTION_WALLET_EXPIRY_REMINDER ||
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED

        if (!shouldSync) return

        val syncShiftsAndWidget = action != WalletExpiryReminderManager.ACTION_WALLET_EXPIRY_REMINDER
        val syncWalletExpiry = action != ShiftReminderManager.ACTION_SHIFT_REMINDER

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = CvDatabase.getInstance(appContext).dao()
                if (syncShiftsAndWidget) {
                    val prefs = NextShiftResolver.loadPrefsSummary(appContext)
                    val shifts = dao.getAllShiftsForBackup()
                    ShiftReminderManager.reschedule(
                        context = appContext,
                        enabled = prefs.preShiftNotifyEnabled,
                        leadMinutes = prefs.preShiftNotifyMinutes,
                        squadNumber = prefs.squadNumber,
                        shifts = shifts
                    )
                    NextShiftWidgetProvider.updateAll(
                        context = appContext,
                        squadNumber = prefs.squadNumber,
                        shifts = shifts
                    )
                }

                if (syncWalletExpiry) {
                    val rawPrefs = appContext.getSharedPreferences(NextShiftResolver.PREFS_NAME, Context.MODE_PRIVATE)
                    val expiryEnabled = rawPrefs.getBoolean(WalletExpiryReminderManager.KEY_EXPIRY_NOTIFY_ENABLED, false)
                    val expiryDays = rawPrefs.getInt(
                        WalletExpiryReminderManager.KEY_EXPIRY_NOTIFY_DAYS,
                        WalletExpiryReminderManager.DEFAULT_LEAD_DAYS
                    ).coerceIn(1, 180)
                    if (expiryEnabled) {
                        val cards = dao.getAllWalletCardsForBackup()
                        WalletExpiryReminderManager.reschedule(
                            context = appContext,
                            enabled = true,
                            leadDays = expiryDays,
                            cards = cards
                        )
                    } else {
                        WalletExpiryReminderManager.reschedule(
                            context = appContext,
                            enabled = false,
                            leadDays = expiryDays,
                            cards = emptyList()
                        )
                    }
                }
            } catch (_: Throwable) {
                // Evita crash silenziosi in background su eccezioni di sistema/storage
            } finally {
                pendingResult.finish()
            }
        }
    }
}
