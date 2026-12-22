// Version 0.4.0
package de.kittys.wasser

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

/** Tageswerte. exerciseMin kommt aus Health Connect (Uhr). */
data class Day(
    val ml: Int,
    val exerciseMin: Int,
    val tempMax: Double?,
    val steps: Int = 0,
    /** Anteil der Menge nach Uhrzeit: bis 12 Uhr, 12 bis 18 Uhr, ab 18 Uhr. Nur für heute erfasst. */
    val morningMl: Int = 0,
    val afternoonMl: Int = 0,
    val eveningMl: Int = 0
)

/**
 * Ein Sporteintrag an einem Tag.
 * watchWorn = true: Die Uhr war dabei, der Eintrag wird ignoriert, weil die Uhr die Zeit schon zählt.
 * watchWorn = false: Die Uhr war nicht dabei, die Minuten werden verrechnet.
 */
data class SportEntry(
    val id: String,
    val name: String,
    val minutes: Int,
    val watchWorn: Boolean,
    val planId: String? = null
)

/** Wiederkehrender Sport an festen Wochentagen, z. B. jeden Mi 18:00 bis Ende des Schuljahres. */
data class SportPlan(
    val id: String,
    val name: String,
    val startHour: Int,
    val startMinute: Int,
    val durationMin: Int,
    val days: Set<DayOfWeek>,
    val from: LocalDate,
    val to: LocalDate? = null
) {
    /** 00:00 heißt: keine Uhrzeit angegeben. */
    val hasStartTime: Boolean get() = startHour != 0 || startMinute != 0
}

/** Sportpause für alle Pläne, z. B. Krankheit oder Ferien. Beide Tage gehören dazu. */
data class SportPause(val name: String, val from: LocalDate, val to: LocalDate)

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
 * Tageswerte als JSON: {"2026-12-22": {"ml": 1500, "ex": 30, "temp": 27.4, "steps": 8000}}
 */
class WaterStore(context: Context) {

    private val prefs = context.getSharedPreferences("wasser", Context.MODE_PRIVATE)

    var weightKg: Int
        get() = prefs.getInt("weight", 70)
        set(value) = prefs.edit().putInt("weight", value).apply()

    /** Uhrzeit des Tagesfazits am Abend. */
    var eveningHour: Int
        get() = prefs.getInt("eveningHour", 21)
        set(value) = prefs.edit().putInt("eveningHour", value).apply()

    var eveningMinute: Int
        get() = prefs.getInt("eveningMinute", 0)
        set(value) = prefs.edit().putInt("eveningMinute", value).apply()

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

    // ---------- Sperrzeiten ----------

    /** Alle Sperrzeiten. Beim ersten Start gibt es eine Nachtzeit. */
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

    // ---------- Tageswerte ----------

    private fun readDays(): JSONObject =
        JSONObject(prefs.getString("days", "{}") ?: "{}")

    fun day(date: LocalDate): Day {
        val obj = readDays().optJSONObject(date.toString()) ?: return Day(0, 0, null)
        val temp = if (obj.has("temp")) obj.getDouble("temp") else null
        return Day(
            ml = obj.optInt("ml", 0),
            exerciseMin = obj.optInt("ex", 0),
            tempMax = temp,
            steps = obj.optInt("steps", 0),
            morningMl = obj.optInt("m", 0),
            afternoonMl = obj.optInt("a", 0),
            eveningMl = obj.optInt("e", 0)
        )
    }

    fun saveDay(date: LocalDate, day: Day) {
        val all = readDays()
        val obj = JSONObject()
            .put("ml", day.ml)
            .put("ex", day.exerciseMin)
            .put("steps", day.steps)
            .put("m", day.morningMl)
            .put("a", day.afternoonMl)
            .put("e", day.eveningMl)
        day.tempMax?.let { obj.put("temp", it) }
        all.put(date.toString(), obj)
        prefs.edit().putString("days", all.toString()).apply()
    }

    fun addMl(date: LocalDate, delta: Int) {
        val current = day(date)
        val newMl = (current.ml + delta).coerceAtLeast(0)
        val applied = newMl - current.ml
        var m = current.morningMl
        var a = current.afternoonMl
        var e = current.eveningMl
        // Zeitfenster nur für heute: frühere Tage haben keine Uhrzeit
        if (date == LocalDate.now()) {
            when (java.time.LocalTime.now().hour) {
                in 0..11 -> m = (m + applied).coerceAtLeast(0)
                in 12..17 -> a = (a + applied).coerceAtLeast(0)
                else -> e = (e + applied).coerceAtLeast(0)
            }
        }
        saveDay(date, current.copy(ml = newMl, morningMl = m, afternoonMl = a, eveningMl = e))
    }

    // ---------- Sporteinträge ----------

    private fun readSport(): JSONObject =
        JSONObject(prefs.getString("sport", "{}") ?: "{}")

    fun sportEntries(date: LocalDate): List<SportEntry> {
        val arr = readSport().optJSONArray(date.toString()) ?: return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            SportEntry(
                id = o.getString("id"),
                name = o.getString("name"),
                minutes = o.getInt("min"),
                watchWorn = o.getBoolean("watch"),
                planId = if (o.has("plan")) o.getString("plan") else null
            )
        }
    }

    fun saveSportEntries(date: LocalDate, entries: List<SportEntry>) {
        val all = readSport()
        val arr = JSONArray()
        entries.forEach { e ->
            val o = JSONObject()
                .put("id", e.id)
                .put("name", e.name)
                .put("min", e.minutes)
                .put("watch", e.watchWorn)
            e.planId?.let { o.put("plan", it) }
            arr.put(o)
        }
        all.put(date.toString(), arr)
        prefs.edit().putString("sport", all.toString()).apply()
    }

    /** Sportminuten eines Tages: Uhr-Minuten plus alle Einträge, bei denen die Uhr NICHT dabei war. */
    fun sportMinutes(date: LocalDate): Int {
        val watch = day(date).exerciseMin
        val manual = sportEntries(date).filter { !it.watchWorn }.sumOf { it.minutes }
        return watch + manual
    }

    // ---------- Sportpläne ----------

    fun sportPlans(): List<SportPlan> {
        val raw = prefs.getString("plans", null) ?: return emptyList()
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val name = o.getString("name")
            val sh = o.getInt("sh")
            val sm = o.getInt("sm")
            SportPlan(
                // Alte Pläne (ohne id) bekommen eine feste ID aus Name und Uhrzeit
                id = o.optString("id", "legacy-$name-$sh-$sm"),
                name = name,
                startHour = sh,
                startMinute = sm,
                durationMin = o.getInt("min"),
                days = o.getString("days").map { DayOfWeek.of(it.digitToInt()) }.toSet(),
                from = LocalDate.parse(o.optString("from", "2000-01-01")),
                to = o.optString("to", "").takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }
            )
        }
    }

    fun saveSportPlans(plans: List<SportPlan>) {
        val arr = JSONArray()
        plans.forEach { p ->
            val o = JSONObject()
                .put("id", p.id)
                .put("name", p.name)
                .put("sh", p.startHour).put("sm", p.startMinute)
                .put("min", p.durationMin)
                .put("days", p.days.map { it.value }.sorted().joinToString(""))
                .put("from", p.from.toString())
            p.to?.let { o.put("to", it.toString()) }
            arr.put(o)
        }
        prefs.edit().putString("plans", arr.toString()).apply()
    }

    // ---------- Sportpausen ----------

    fun pauses(): List<SportPause> {
        val raw = prefs.getString("pauses", null) ?: return emptyList()
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            SportPause(
                name = o.getString("name"),
                from = LocalDate.parse(o.getString("from")),
                to = LocalDate.parse(o.getString("to"))
            )
        }
    }

    fun savePauses(list: List<SportPause>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject()
                    .put("name", p.name)
                    .put("from", p.from.toString())
                    .put("to", p.to.toString())
            )
        }
        prefs.edit().putString("pauses", arr.toString()).apply()
    }

    /** True, wenn [date] in einer Sportpause liegt. */
    fun isPaused(date: LocalDate): Boolean =
        pauses().any { !date.isBefore(it.from) && !date.isAfter(it.to) }

    /**
     * Trägt geplanten Sport der letzten 30 Tage als normalen Eintrag ein (einmal pro Tag).
     * Was der Nutzer danach löscht, kommt nicht wieder.
     */
    fun materializePlans(today: LocalDate) {
        val generated = HashSet(prefs.getStringSet("generated", emptySet()) ?: emptySet())
        var changed = false
        sportPlans().forEach { plan ->
            val first = maxOf(plan.from, today.minusDays(30))
            val last = plan.to?.let { minOf(it, today) } ?: today
            var d = first
            while (!d.isAfter(last)) {
                val key = "${plan.id}|$d"
                if (d.dayOfWeek in plan.days && key !in generated && !isPaused(d)) {
                    val entries = sportEntries(d).toMutableList()
                    entries.add(SportEntry(UUID.randomUUID().toString(), plan.name, plan.durationMin, false, plan.id))
                    saveSportEntries(d, entries)
                    generated.add(key)
                    changed = true
                }
                d = d.plusDays(1)
            }
        }
        if (changed) prefs.edit().putStringSet("generated", generated).apply()
    }

    /** Nächster geplanter Sportbeginn heute nach [now], oder null. */
    fun nextPlannedStart(now: LocalDateTime): LocalDateTime? {
        val today = now.toLocalDate()
        return sportPlans()
            .filter { plan ->
                plan.hasStartTime &&
                    !isPaused(today) &&
                    now.dayOfWeek in plan.days &&
                    !plan.from.isAfter(today) &&
                    (plan.to?.let { !it.isBefore(today) } ?: true)
            }
            .map { today.atTime(it.startHour, it.startMinute) }
            .filter { it.isAfter(now) }
            .minOrNull()
    }

    // ---------- Ziel ----------

    /** Hitze-Zuschlag nach Tageshöchstwert: ab 25 °C +250 ml, ab 30 °C +500 ml. */
    fun heatBonusMl(tempMax: Double?): Int = when {
        tempMax == null -> 0
        tempMax >= 30.0 -> 500
        tempMax >= 25.0 -> 250
        else -> 0
    }

    /** Schritt-Zuschlag: +100 ml pro 1.000 Schritte, höchstens +500 ml. */
    fun stepBonusMl(steps: Int): Int = ((steps / 1000) * 100).coerceAtMost(500)

    /** Grundziel 35 ml pro kg, plus Sport (pro 30 Min. +500 ml), Schritte und Hitze. */
    fun goalMl(date: LocalDate): Int {
        val d = day(date)
        val base = weightKg * 35
        val sport = (sportMinutes(date) / 30) * 500
        return base + sport + stepBonusMl(d.steps) + heatBonusMl(d.tempMax)
    }

    // ---------- Verlauf ----------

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
// Version 0.4.0
