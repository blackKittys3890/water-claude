// Version 0.1.0
package de.kittys.wasser

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate

data class Day(val ml: Int, val exerciseMin: Int)

/**
 * Speichert alle Einstellungen und Tageswerte lokal auf dem Handy (SharedPreferences).
 * Die Tageswerte liegen als JSON: {"2026-12-22": {"ml": 1500, "ex": 30}, ...}
 */
class WaterStore(context: Context) {

    private val prefs = context.getSharedPreferences("wasser", Context.MODE_PRIVATE)

    var weightKg: Int
        get() = prefs.getInt("weight", 70)
        set(value) = prefs.edit().putInt("weight", value).apply()

    var wakeHour: Int
        get() = prefs.getInt("wakeHour", 7)
        set(value) = prefs.edit().putInt("wakeHour", value).apply()

    var wakeMinute: Int
        get() = prefs.getInt("wakeMinute", 30)
        set(value) = prefs.edit().putInt("wakeMinute", value).apply()

    private fun readAll(): JSONObject =
        JSONObject(prefs.getString("days", "{}") ?: "{}")

    fun day(date: LocalDate): Day {
        val obj = readAll().optJSONObject(date.toString()) ?: return Day(0, 0)
        return Day(obj.optInt("ml", 0), obj.optInt("ex", 0))
    }

    fun saveDay(date: LocalDate, day: Day) {
        val all = readAll()
        all.put(date.toString(), JSONObject().put("ml", day.ml).put("ex", day.exerciseMin))
        prefs.edit().putString("days", all.toString()).apply()
    }

    fun addMl(date: LocalDate, delta: Int) {
        val current = day(date)
        saveDay(date, current.copy(ml = (current.ml + delta).coerceAtLeast(0)))
    }

    /** Grundziel 35 ml pro kg Körpergewicht, plus 500 ml pro 30 Minuten Sport. */
    fun goalMl(date: LocalDate): Int {
        val base = weightKg * 35
        val sport = (day(date).exerciseMin / 30) * 500
        return base + sport
    }

    /** Die letzten [count] Tage, ältester zuerst. */
    fun history(count: Int): List<Pair<LocalDate, Day>> {
        val today = LocalDate.now()
        return (count - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            date to day(date)
        }
    }
}
// Version 0.1.0
