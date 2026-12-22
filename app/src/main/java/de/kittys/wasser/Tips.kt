// Version 0.6.0
package de.kittys.wasser

import java.time.LocalDate

/** Tagesfazit am Abend und Wochenrückblick. Tipps beruhen auf Menge, Ziel, Sport und Hitze. */
object Tips {

    /** Kurzes Fazit für [date], zum Beispiel für die Abend-Erinnerung. */
    fun dayVerdict(store: WaterStore, date: LocalDate): String {
        val ml = store.day(date).ml
        val goal = store.goalMl(date)
        val ratio = if (goal > 0) ml.toFloat() / goal else 0f

        val head = when {
            ratio >= 1f -> "Ziel geschafft: $ml von $goal ml. Stark!"
            ratio >= 0.75f -> "Fast am Ziel: $ml von $goal ml. Morgen früh ein Glas vorziehen."
            ratio >= 0.5f -> "Halbwegs: $ml von $goal ml. Morgen direkt nach dem Aufstehen ein Glas."
            else -> "Wenig getrunken: $ml von $goal ml. Morgen früh anfangen und alle 2 Stunden ein Glas."
        }

        val extras = mutableListOf<String>()
        val d = store.day(date)
        val timed = d.morningMl + d.afternoonMl + d.eveningMl
        if (timed >= 500) {
            if (d.eveningMl * 2 > timed) {
                extras += "Viel davon am Abend: Morgen früher ansetzen, dann musst du nachts nicht raus."
            } else if (d.morningMl * 100 < timed * 15) {
                extras += "Morgens hast du kaum getrunken: Direkt nach dem Aufstehen ein Glas."
            }
        }
        if (store.sportMinutes(date) > 0) {
            extras += "Sporttag: Nach dem Training noch ein Glas."
        }
        if (store.heatBonusMl(store.day(date).tempMax) > 0) {
            extras += "Heißer Tag: Das Hitze-Extra war heute schon eingerechnet."
        }
        return (listOf(head) + extras).joinToString(" ")
    }

    /** Wochenrückblick der letzten 7 Tage als Text mit einem Tipp. */
    fun weekReview(store: WaterStore): String {
        val days = store.history(7)
        val average = days.map { it.second.ml }.average().toInt()
        val reached = days.count { (date, day) -> day.ml > 0 && day.ml >= store.goalMl(date) }
        val best = days.maxByOrNull { it.second.ml }

        val lines = mutableListOf(
            "Ø $average ml pro Tag in den letzten 7 Tagen.",
            "Ziel erreicht an $reached von 7 Tagen."
        )
        if (best != null && best.second.ml > 0) {
            lines += "Bester Tag: ${formatDate(best.first)} mit ${best.second.ml} ml."
        }
        val morning = days.sumOf { it.second.morningMl }
        val afternoon = days.sumOf { it.second.afternoonMl }
        val evening = days.sumOf { it.second.eveningMl }
        val timed = morning + afternoon + evening
        if (timed > 0) {
            fun pct(v: Int) = v * 100 / timed
            lines += "Verteilung: vormittags ${pct(morning)} %, nachmittags ${pct(afternoon)} %, abends ${pct(evening)} %."
        }
        lines += when {
            reached >= 5 -> "Sehr gut! Halte die Serie, indem du abends kurz das Fazit checkst."
            reached >= 3 -> "Gut dabei. Trink fest zu Pausen, dann klappt es auch an den schwächeren Tagen."
            else -> "Tipp: Feste Zeiten helfen, z. B. ein Glas direkt nach dem Aufstehen, nach dem Mittag und vor dem Abendessen."
        }
        return lines.joinToString("\n")
    }
}
// Version 0.6.0
