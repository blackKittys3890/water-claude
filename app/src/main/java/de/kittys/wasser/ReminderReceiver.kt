// Version 0.4.0
package de.kittys.wasser

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.LocalDateTime

/** Erinnerungen: Hauptnachricht (außer in Sperrzeiten, wenn das Ziel fehlt) oder Vorab vor dem Sport. */
class ReminderReceiver : BroadcastReceiver() {

    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        val store = WaterStore(context)
        val now = LocalDateTime.now()
        val today = LocalDate.now()
        val quiet = store.isQuiet(now)

        if (!quiet && intent.getBooleanExtra(ReminderScheduler.EXTRA_EVENING, false)) {
            show(context, "Tagesfazit", Tips.dayVerdict(store, today))
        } else if (!quiet) {
            if (intent.getBooleanExtra(ReminderScheduler.EXTRA_PRE_SPORT, false)) {
                show(context, "Gleich Sport! Trink vorher ein Glas.", "Heute: ${store.day(today).ml} von ${store.goalMl(today)} ml")
            } else if (store.day(today).ml < store.goalMl(today)) {
                show(context, "Tropfi sagt: Zeit für ein Glas Wasser!", "Heute: ${store.day(today).ml} von ${store.goalMl(today)} ml")
            }
        }
        ReminderScheduler.scheduleNext(context, store)
    }

    private fun show(context: Context, title: String, text: String) {
        createChannel(context)

        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private fun createChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Trink-Erinnerung",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "trinkerinnerung"
        const val NOTIFICATION_ID = 1
    }
}
// Version 0.4.0
