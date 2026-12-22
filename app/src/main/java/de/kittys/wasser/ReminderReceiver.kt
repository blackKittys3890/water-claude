// Version 0.2.0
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

/** Zur Erinnerungszeit: zeigt Tropfis Nachricht (außer in der Ruhezeit) und plant die nächste. */
class ReminderReceiver : BroadcastReceiver() {

    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        val store = WaterStore(context)
        val today = LocalDate.now()
        val goal = store.goalMl(today)
        val drank = store.day(today).ml
        val quiet = store.isQuiet(LocalDateTime.now())

        if (!quiet && drank < goal) {
            showNotification(context, goal, drank)
        }
        ReminderScheduler.scheduleNext(context, store)
    }

    private fun showNotification(context: Context, goal: Int, drank: Int) {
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
            .setContentTitle("Tropfi sagt: Zeit für ein Glas Wasser!")
            .setContentText("Heute: $drank von $goal ml")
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
// Version 0.2.0
