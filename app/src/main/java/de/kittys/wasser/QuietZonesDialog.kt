// Version 0.3.0
package de.kittys.wasser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.weight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek

internal val weekDays = listOf(
    "Mo" to DayOfWeek.MONDAY,
    "Di" to DayOfWeek.TUESDAY,
    "Mi" to DayOfWeek.WEDNESDAY,
    "Do" to DayOfWeek.THURSDAY,
    "Fr" to DayOfWeek.FRIDAY,
    "Sa" to DayOfWeek.SATURDAY,
    "So" to DayOfWeek.SUNDAY
)

/** Sieben Wochentag-Knöpfe in einer Reihe, passend in jede Dialogbreite. */
@Composable
internal fun WeekDayRow(selected: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        weekDays.forEach { (label, day) ->
            val on = day in selected
            val toggle = { onChange(if (on) selected - day else selected + day) }
            val mod = Modifier.weight(1f)
            val pad = PaddingValues(0.dp)
            if (on) {
                Button(onClick = toggle, modifier = mod, contentPadding = pad) { Text(label) }
            } else {
                OutlinedButton(onClick = toggle, modifier = mod, contentPadding = pad) { Text(label) }
            }
        }
    }
}

/** Liest "8:00" oder "08:30" ein. Null, wenn es kein gültiger Wert ist. */
internal fun parseTime(text: String): Pair<Int, Int>? {
    val match = Regex("""(\d{1,2}):(\d{2})""").matchEntire(text.trim()) ?: return null
    val hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].toInt()
    return if (hour in 0..23 && minute in 0..59) hour to minute else null
}

private fun describe(zone: QuietZone): String {
    val from = "%02d:%02d".format(zone.startHour, zone.startMinute)
    val to = "%02d:%02d".format(zone.endHour, zone.endMinute)
    val days = if (zone.days.size == 7) {
        "täglich"
    } else {
        weekDays.filter { it.second in zone.days }.joinToString(" ") { it.first }
    }
    return "$from – $to, $days"
}

/** Verwaltung der Sperrzeiten: mehrere Zeiträume mit Name und Wochentagen. */
@Composable
fun QuietZonesDialog(store: WaterStore, onDismiss: () -> Unit) {
    var zones by remember { mutableStateOf(store.quietZones()) }
    var name by remember { mutableStateOf("") }
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var days by remember { mutableStateOf(DayOfWeek.values().toSet()) }
    var error by remember { mutableStateOf("") }

    fun save(newZones: List<QuietZone>) {
        zones = newZones
        store.saveQuietZones(newZones)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sperrzeiten") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (zones.isEmpty()) {
                    Text("Keine Sperrzeiten. Du bekommst dann auch nachts Erinnerungen.")
                }
                zones.forEachIndexed { index, zone ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(zone.name, style = MaterialTheme.typography.titleSmall)
                            Text(describe(zone), style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { save(zones.filterIndexed { i, _ -> i != index }) }) {
                            Text("Löschen")
                        }
                    }
                }

                Text("Neue Sperrzeit", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name, z. B. Schule") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = from,
                    onValueChange = { from = it },
                    label = { Text("Von (hh:mm)") },
                    placeholder = { Text("08:00") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = to,
                    onValueChange = { to = it },
                    label = { Text("Bis (hh:mm)") },
                    placeholder = { Text("13:00") },
                    singleLine = true
                )
                WeekDayRow(selected = days) { days = it }
                if (error.isNotEmpty()) {
                    Text(error, style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = {
                    val start = parseTime(from)
                    val end = parseTime(to)
                    when {
                        name.isBlank() -> error = "Bitte einen Namen eingeben"
                        start == null || end == null -> error = "Zeiten bitte als hh:mm eingeben"
                        days.isEmpty() -> error = "Mindestens einen Wochentag wählen"
                        else -> {
                            save(
                                zones + QuietZone(
                                    name = name.trim(),
                                    startHour = start.first,
                                    startMinute = start.second,
                                    endHour = end.first,
                                    endMinute = end.second,
                                    days = days
                                )
                            )
                            name = ""
                            from = ""
                            to = ""
                            error = ""
                        }
                    }
                }) {
                    Text("Sperrzeit hinzufügen")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fertig") }
        }
    )
}
// Version 0.3.0
