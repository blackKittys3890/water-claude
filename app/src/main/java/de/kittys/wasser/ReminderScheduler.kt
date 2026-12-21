// Version 0.1.0
package de.kittys.wasser

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Plant die tägliche Morgenerinnerung zur eingestellten Uhrzeit. */
object ReminderScheduler {

    private const val REQUEST_CODE = 1

    fun scheduleNext(context: Context, store: WaterStore) {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(LocalTime.of(store.wakeHour, store.wakeMinute))
        if (!next.isAfter(now)) {
            next = next.plusDays(1)
        }
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
// Version 0.1.0
