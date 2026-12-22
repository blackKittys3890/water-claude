// Version 0.2.0
package de.kittys.wasser

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

data class Day(val ml: Int, val exerciseMin: Int, val tempMax: Double?, val steps: Int = 0)

/**
 * Speichert alle Einstellungen und Tageswerte lokal auf dem Handy (SharedPreferences).
 * Tageswerte als JSON: {"2026-12-22": {"ml": 1500, "ex": 30, "temp": 27.4}, ...}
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

    /** Beginn der Ruhezeit. Die Ruhezeit endet zur Erinnerungszeit am Morgen. */
    var quietHour: Int
        get() = prefs.getInt("quietHour", 22)
        set(value) = prefs.edit().putInt("quietHour", value).apply()

    var quietMinute: Int
        get() = prefs.getInt("quietMinute", 0)
        set(value) = prefs.edit().putInt("quietMinute", value).apply()

    /** True, wenn zu dieser Uhrzeit keine Erinnerung kommen soll. */
    fun isQuiet(time: LocalTime): Boolean {
        val start = LocalTime.of(quietHour, quietMinute)
        val end = LocalTime.of(wakeHour, wakeMinute)
        return when {
            start == end -> false
            start < end -> time >= start && time < end
            else -> time >= start || time < end // Ruhezeit geht über Mitternacht
        }
    }

    private fun readAll(): JSONObject =
        JSONObject(prefs.getString("days", "{}") ?: "{}")

    fun day(date: LocalDate): Day {
        val obj = readAll().optJSONObject(date.toString()) ?: return Day(0, 0, null)
        val temp = if (obj.has("temp")) obj.getDouble("temp") else null
        return Day(obj.optInt("ml", 0), obj.optInt("ex", 0), temp, obj.optInt("steps", 0))
    }

    fun saveDay(date: LocalDate, day: Day) {
        val all = readAll()
        val obj = JSONObject()
            .put("ml", day.ml)
            .put("ex", day.exerciseMin)
            .put("steps", day.steps)
        day.tempMax?.let { obj.put("temp", it) }
        all.put(date.toString(), obj)
        prefs.edit().putString("days", all.toString()).apply()
    }

    fun addMl(date: LocalDate, delta: Int) {
        val current = day(date)
        saveDay(date, current.copy(ml = (current.ml + delta).coerceAtLeast(0)))
    }

    /** Hitze-Zuschlag nach Tageshöchstwert: ab 25 °C +250 ml, ab 30 °C +500 ml. */
    fun heatBonusMl(tempMax: Double?): Int = when {
        tempMax == null -> 0
        tempMax >= 30.0 -> 500
        tempMax >= 25.0 -> 250
        else -> 0
    }

    /** Schritt-Zuschlag: +100 ml pro 1.000 Schritte, höchstens +500 ml. */
    fun stepBonusMl(steps: Int): Int = ((steps / 1000) * 100).coerceAtMost(500)

    /** Grundziel 35 ml pro kg, plus Sport, Schritte und Hitze-Zuschlag. */
    fun goalMl(date: LocalDate): Int {
        val d = day(date)
        val base = weightKg * 35
        val sport = (d.exerciseMin / 30) * 500
        return base + sport + stepBonusMl(d.steps) + heatBonusMl(d.tempMax)
    }

    /** Die letzten [count] Tage, ältester zuerst. */
    fun history(count: Int): List<Pair<LocalDate, Day>> {
        val today = LocalDate.now()
        return (count - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            date to day(date)
        }
    }

    /**
     * Serie: Tage in Folge, an denen das Ziel erreicht wurde. Der heutige Tag zählt erst,
     * wenn das Ziel schon erreicht ist, sonst zählt die Serie bis gestern.
     */
    fun streak(): Int {
        var date = LocalDate.now()
        if (!reached(date)) date = date.minusDays(1)
        var count = 0
        while (reached(date)) {
            count++
            date = date.minusDays(1)
        }
        return count
    }

    private fun reached(date: LocalDate): Boolean {
        val ml = day(date).ml
        return ml > 0 && ml >= goalMl(date)
    }
}
// Version 0.2.0
