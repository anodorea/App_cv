package it.cvto.diario.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import it.cvto.diario.MainActivity
import it.cvto.diario.R
import it.cvto.diario.data.db.WalletCardEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object WalletExpiryReminderManager {

    const val CHANNEL_ID = "cv_wallet_expiry"
    const val ACTION_WALLET_EXPIRY_REMINDER = "it.cvto.diario.ACTION_WALLET_EXPIRY_REMINDER"
    const val KEY_EXPIRY_NOTIFY_ENABLED = "expiry_notify_enabled"
    const val KEY_EXPIRY_NOTIFY_DAYS = "expiry_notify_days"
    const val DEFAULT_LEAD_DAYS = 30

    private const val REQUEST_CODE = 4201
    private const val NOTIFICATION_ID = 4201
    private const val EXTRA_CARD_TITLE = "extra_card_title"
    private const val EXTRA_EXPIRY_ISO = "extra_expiry_iso"
    private const val EXTRA_DAYS_LEFT = "extra_days_left"

    private val dateFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    fun formatLeadDays(days: Int): String = when (days) {
        7 -> "7 giorni"
        14 -> "14 giorni"
        30 -> "30 giorni"
        60 -> "60 giorni"
        else -> "$days giorni"
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Scadenze brevetti e tessere",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Avvisi locali prima della scadenza di tessere, DAE e certificazioni"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun reschedule(
        context: Context,
        enabled: Boolean,
        leadDays: Int,
        cards: List<WalletCardEntity>
    ) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val cancelIntent = Intent(appContext, ShiftReminderReceiver::class.java).apply {
            action = ACTION_WALLET_EXPIRY_REMINDER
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

        if (!enabled || cards.isEmpty()) return

        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val safeLead = leadDays.coerceIn(1, 180)

        var bestTrigger: LocalDateTime? = null
        val matchingPairs = mutableListOf<Pair<String, LocalDate>>()

        for (card in cards) {
            if (card.expiryDateIso.isBlank()) continue
            val expiry = runCatching { LocalDate.parse(card.expiryDateIso) }.getOrNull() ?: continue
            if (expiry.isBefore(today)) continue

            val leadTrigger = expiry.minusDays(safeLead.toLong()).atTime(9, 0)
            val candidateTrigger = if (leadTrigger.isAfter(now)) {
                leadTrigger
            } else {
                expiry.atTime(9, 0)
            }
            if (!candidateTrigger.isAfter(now)) continue

            val title = card.title.ifBlank { "Tessera / Certificato" }
            if (bestTrigger == null || candidateTrigger.isBefore(bestTrigger)) {
                bestTrigger = candidateTrigger
                matchingPairs.clear()
                matchingPairs.add(title to expiry)
            } else if (candidateTrigger == bestTrigger) {
                matchingPairs.add(title to expiry)
            }
        }

        val trigger = bestTrigger ?: return
        val distinctPairs = matchingPairs.distinctBy { it.first to it.second }
        val distinctExpiries = distinctPairs.map { it.second }.distinct()
        val (combinedTitle, expiryExtra, daysLeft) = if (distinctExpiries.size <= 1) {
            val singleExpiry = distinctExpiries.firstOrNull() ?: return
            val distinctTitles = distinctPairs.map { it.first }.distinct()
            val titleSummary = when {
                distinctTitles.size <= 2 -> distinctTitles.joinToString(", ")
                else -> "${distinctTitles[0]}, ${distinctTitles[1]} (+${distinctTitles.size - 2})"
            }
            val remainingDays = ChronoUnit.DAYS.between(trigger.toLocalDate(), singleExpiry).coerceAtLeast(0L)
            Triple(titleSummary, singleExpiry.format(dateFmt), remainingDays)
        } else {
            val mixedSummary = distinctPairs.take(3).joinToString(", ") { (t, d) ->
                "$t (${d.format(dateFmt)})"
            } + if (distinctPairs.size > 3) " (+${distinctPairs.size - 3})" else ""
            Triple(mixedSummary, "", -1L)
        }

        val fireIntent = Intent(appContext, ShiftReminderReceiver::class.java).apply {
            action = ACTION_WALLET_EXPIRY_REMINDER
            putExtra(EXTRA_CARD_TITLE, combinedTitle)
            putExtra(EXTRA_EXPIRY_ISO, expiryExtra)
            putExtra(EXTRA_DAYS_LEFT, daysLeft)
        }
        val firePending = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            fireIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerMillis = trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, firePending)
        }
    }

    fun showNotification(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        if (!ShiftReminderManager.hasNotificationPermission(appContext)) return
        ensureChannel(appContext)

        val title = intent.getStringExtra(EXTRA_CARD_TITLE).orEmpty().ifBlank { "Tessera / Certificato" }
        val expiryFormatted = intent.getStringExtra(EXTRA_EXPIRY_ISO).orEmpty()
        val daysLeft = intent.getLongExtra(EXTRA_DAYS_LEFT, 0L)

        val notifTitle = when {
            daysLeft < 0L -> "Brevetti in scadenza"
            daysLeft == 0L -> "Brevetto in scadenza oggi"
            daysLeft == 1L -> "Brevetto in scadenza domani"
            else -> "Brevetto in scadenza tra $daysLeft giorni"
        }
        val contentText = if (expiryFormatted.isNotBlank()) {
            "$title — scadenza $expiryFormatted"
        } else {
            title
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
            .setContentTitle(notifTitle)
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
