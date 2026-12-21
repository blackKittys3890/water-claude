// Version 0.2.0
package de.kittys.wasser

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Plant die nächste Erinnerung:
 * - solange das Ziel nicht erreicht ist, alle 2 Stunden während der aktiven Zeit,
 * - sonst zur Erinnerungszeit am nächsten Morgen.
 * Während der Ruhezeit kommt nichts.
 */
object ReminderScheduler {

    private const val REQUEST_CODE = 1
    private const val REPEAT_MINUTES = 120L

    fun scheduleNext(context: Context, store: WaterStore) {
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val wake = today.atTime(LocalTime.of(store.wakeHour, store.wakeMinute))
        val goalReached = store.day(today).ml >= store.goalMl(today)

        val candidate = now.plusMinutes(REPEAT_MINUTES)
        val repeatOk = !goalReached &&
            !store.isQuiet(now.toLocalTime()) &&
            candidate.toLocalDate() == today &&
            !store.isQuiet(candidate.toLocalTime())

        val next = when {
            repeatOk -> candidate
            wake.isAfter(now) -> wake
            else -> wake.plusDays(1)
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
// Version 0.2.0
