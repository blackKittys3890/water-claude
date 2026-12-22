// Version 0.2.0
package de.kittys.wasser

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class Day(
    val ml: Int,
    val exerciseMin: Int,          // aus Health Connect
    val tempMax: Double?,
    val steps: Int = 0,
    val manualSportMin: Int = 0    // von Hand eingetragen, z. B. wenn die Uhr nicht getragen wurde
)

/** Geplanter Sport, wiederkehrend an bestimmten Wochentagen. */
data class SportPlan(
    val name: String,
    val startHour: Int,
    val startMinute: Int,
    val durationMin: Int,
    val days: Set<DayOfWeek>
)

/**
 * Sperrzeit: keine Erinnerungen in dieser Zeit, an den ausgewählten Wochentagen.
 * Läuft die Zeit über Mitternacht (z. B. 22:00 bis 07:30), gehört der Rest dem Vortag.
 */
data class QuietZone(
    val name: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val days: Set<DayOfWeek>
) {
    fun contains(now: LocalDateTime): Boolean {
        val t = now.toLocalTime()
        val start = LocalTime.of(startHour, startMinute)
        val end = LocalTime.of(endHour, endMinute)
        return when {
            start == end -> false
            start < end -> now.dayOfWeek in days && t >= start && t < end
            else -> (now.dayOfWeek in days && t >= start) ||
                (now.minusDays(1).dayOfWeek in days && t < end)
        }
    }
}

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

    /** Health Connect verwenden? Aus heißt: Die App liest keine Daten mehr. */
    var healthEnabled: Boolean
        get() = prefs.getBoolean("healthEnabled", true)
        set(value) = prefs.edit().putBoolean("healthEnabled", value).apply()

    /** Alle Sperrzeiten (Schule, Arbeit, Nacht …). Beim ersten Start gibt es eine Nachtzeit. */
    fun quietZones(): List<QuietZone> {
        val raw = prefs.getString("zones", null)
            ?: return listOf(QuietZone("Nacht", 22, 0, 7, 30, DayOfWeek.values().toSet()))
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            QuietZone(
                name = o.getString("name"),
                startHour = o.getInt("sh"),
                startMinute = o.getInt("sm"),
                endHour = o.getInt("eh"),
                endMinute = o.getInt("em"),
                days = o.getString("days").map { DayOfWeek.of(it.digitToInt()) }.toSet()
            )
        }
    }

    fun saveQuietZones(zones: List<QuietZone>) {
        val arr = JSONArray()
        zones.forEach { z ->
            arr.put(
                JSONObject()
                    .put("name", z.name)
                    .put("sh", z.startHour).put("sm", z.startMinute)
                    .put("eh", z.endHour).put("em", z.endMinute)
                    .put("days", z.days.map { it.value }.sorted().joinToString(""))
            )
        }
        prefs.edit().putString("zones", arr.toString()).apply()
    }

    /** True, wenn gerade eine Sperrzeit läuft. */
    fun isQuiet(now: LocalDateTime): Boolean = quietZones().any { it.contains(now) }

    private fun readAll(): JSONObject =
        JSONObject(prefs.getString("days", "{}") ?: "{}")

    fun day(date: LocalDate): Day {
        val obj = readAll().optJSONObject(date.toString()) ?: return Day(0, 0, null)
        val temp = if (obj.has("temp")) obj.getDouble("temp") else null
        return Day(
            ml = obj.optInt("ml", 0),
            exerciseMin = obj.optInt("ex", 0),
            tempMax = temp,
            steps = obj.optInt("steps", 0),
            manualSportMin = obj.optInt("msport", 0)
        )
    }

    fun saveDay(date: LocalDate, day: Day) {
        val all = readAll()
        val obj = JSONObject()
            .put("ml", day.ml)
            .put("ex", day.exerciseMin)
            .put("steps", day.steps)
            .put("msport", day.manualSportMin)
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

    /** Sportminuten eines Tages: der größere Wert aus Uhr-Daten und Plan/Eintrag, damit nichts doppelt zählt. */
    fun sportMinutes(date: LocalDate): Int {
        val d = day(date)
        val manual = planMinutes(date) + d.manualSportMin
        return maxOf(d.exerciseMin, manual)
    }

    /** Grundziel 35 ml pro kg, plus Sport, Schritte und Hitze-Zuschlag. */
    fun goalMl(date: LocalDate): Int {
        val d = day(date)
        val base = weightKg * 35
        val sport = (sportMinutes(date) / 30) * 500
        return base + sport + stepBonusMl(d.steps) + heatBonusMl(d.tempMax)
    }

    /** Summe der geplanten Sportminuten für den Wochentag von [date]. */
    fun planMinutes(date: LocalDate): Int =
        sportPlans().filter { date.dayOfWeek in it.days }.sumOf { it.durationMin }

    fun sportPlans(): List<SportPlan> {
        val raw = prefs.getString("plans", null) ?: return emptyList()
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            SportPlan(
                name = o.getString("name"),
                startHour = o.getInt("sh"),
                startMinute = o.getInt("sm"),
                durationMin = o.getInt("min"),
                days = o.getString("days").map { DayOfWeek.of(it.digitToInt()) }.toSet()
            )
        }
    }

    fun saveSportPlans(plans: List<SportPlan>) {
        val arr = JSONArray()
        plans.forEach { p ->
            arr.put(
                JSONObject()
                    .put("name", p.name)
                    .put("sh", p.startHour).put("sm", p.startMinute)
                    .put("min", p.durationMin)
                    .put("days", p.days.map { it.value }.sorted().joinToString(""))
            )
        }
        prefs.edit().putString("plans", arr.toString()).apply()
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
