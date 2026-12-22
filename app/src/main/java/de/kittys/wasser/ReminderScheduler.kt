// Version 0.4.0
package de.kittys.wasser

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Plant die Erinnerungen:
 * - Haupterinnerung: solange das Ziel nicht erreicht ist, alle 2 Stunden in der aktiven Zeit,
 *   sonst zur Erinnerungszeit am nächsten Morgen.
 * - Vorab-Erinnerung: 30 Minuten vor einem geplanten Sport, mit Uhrzeit.
 * Während einer Sperrzeit kommt nichts.
 */
object ReminderScheduler {

    private const val REQUEST_MAIN = 1
    private const val REQUEST_PRE_SPORT = 2
    private const val REPEAT_MINUTES = 120L
    private const val PRE_SPORT_MINUTES = 30L

    private const val REQUEST_EVENING = 3

    const val EXTRA_PRE_SPORT = "pre_sport"
    const val EXTRA_EVENING = "evening"

    fun scheduleNext(context: Context, store: WaterStore) {
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val wake = today.atTime(LocalTime.of(store.wakeHour, store.wakeMinute))
        val goalReached = store.day(today).ml >= store.goalMl(today)

        val candidate = now.plusMinutes(REPEAT_MINUTES)
        val repeatOk = !goalReached &&
            !store.isQuiet(now) &&
            candidate.toLocalDate() == today &&
            !store.isQuiet(candidate)

        val next = when {
            repeatOk -> candidate
            wake.isAfter(now) -> wake
            else -> wake.plusDays(1)
        }

        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis(next), mainIntent(context))

        // Vorab-Erinnerung vor dem nächsten geplanten Sport
        val preSport = store.nextPlannedStart(now)?.minusMinutes(PRE_SPORT_MINUTES)
        if (preSport != null && preSport.isAfter(now)) {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis(preSport), preSportIntent(context))
        }

        // Tagesfazit am Abend, heute oder morgen
        val evening = today.atTime(LocalTime.of(store.eveningHour, store.eveningMinute))
            .let { if (it.isAfter(now)) it else it.plusDays(1) }
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis(evening), eveningIntent(context))
    }

    private fun eveningIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_EVENING,
            Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_EVENING, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun millis(time: LocalDateTime): Long =
        time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun mainIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_MAIN,
            Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun preSportIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_PRE_SPORT,
            Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_PRE_SPORT, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
// Version 0.4.0
