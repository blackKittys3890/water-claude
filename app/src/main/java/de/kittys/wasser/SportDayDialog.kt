// Version 0.4.0
package de.kittys.wasser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.UUID

private val germanDate = DateTimeFormatter.ofPattern("dd.MM.yyyy")

internal fun formatDate(date: LocalDate): String = date.format(germanDate)

/** Liest TT.MM.JJJJ. Null, wenn es kein gültiges Datum ist. */
internal fun parseDate(text: String): LocalDate? =
    try {
        LocalDate.parse(text.trim(), germanDate)
    } catch (e: DateTimeParseException) {
        null
    }

/**
 * Sport an einem Tag: Einträge ansehen, nachtragen, den Uhr-Haken setzen und löschen.
 * "Uhr war dabei" heißt: Die Uhr zählt die Zeit schon, der Eintrag wird ignoriert.
 * "Uhr war nicht dabei": Die Minuten werden zum Ziel verrechnet.
 */
@Composable
fun SportDayDialog(store: WaterStore, date: LocalDate, onDismiss: () -> Unit) {
    var entries by remember(date) { mutableStateOf(store.sportEntries(date)) }
    var name by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("") }
    var watch by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf(formatDate(date)) }
    var error by remember { mutableStateOf("") }
    var info by remember { mutableStateOf("") }

    val watchMinutes = store.day(date).exerciseMin
    val manualMinutes = entries.filter { !it.watchWorn }.sumOf { it.minutes }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sport am ${formatDate(date)}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Uhr: $watchMinutes Min. · Eingetragen ohne Uhr: $manualMinutes Min. · " +
                        "Gezählt: ${watchMinutes + manualMinutes} Min.",
                    style = MaterialTheme.typography.bodySmall
                )

                if (entries.isEmpty()) {
                    Text("Kein Sport eingetragen.")
                }

                entries.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(entry.name, style = MaterialTheme.typography.titleSmall)
                            val note = if (entry.watchWorn) "Uhr war dabei, wird ignoriert" else "Uhr nicht dabei, wird gezählt"
                            Text("${entry.minutes} Min. · $note", style = MaterialTheme.typography.bodySmall)
                        }
                        Row {
                            TextButton(onClick = {
                                val updated = entries.map {
                                    if (it.id == entry.id) it.copy(watchWorn = !it.watchWorn) else it
                                }
                                store.saveSportEntries(date, updated)
                                entries = updated
                            }) {
                                Text(if (entry.watchWorn) "Uhr aus" else "Uhr an")
                            }
                            TextButton(onClick = {
                                val updated = entries.filter { it.id != entry.id }
                                store.saveSportEntries(date, updated)
                                entries = updated
                            }) {
                                Text("Löschen")
                            }
                        }
                    }
                }

                Text("Neuer Eintrag", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Was hast du gemacht?") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter(Char::isDigit) },
                    label = { Text("Dauer in Minuten") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("Datum (TT.MM.JJJJ)") },
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Uhr war dabei?")
                    Switch(checked = watch, onCheckedChange = { watch = it })
                }
                if (error.isNotEmpty()) {
                    Text(error, style = MaterialTheme.typography.bodySmall)
                }
                if (info.isNotEmpty()) {
                    Text(info, style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = {
                    val mins = minutes.toIntOrNull()
                    val day = if (target.isBlank()) date else parseDate(target)
                    when {
                        name.isBlank() -> error = "Bitte einen Namen eingeben"
                        mins == null || mins <= 0 -> error = "Bitte eine Dauer in Minuten eingeben"
                        day == null -> error = "Datum bitte als TT.MM.JJJJ eingeben"
                        else -> {
                            val list = store.sportEntries(day) + SportEntry(
                                id = UUID.randomUUID().toString(),
                                name = name.trim(),
                                minutes = mins,
                                watchWorn = watch
                            )
                            store.saveSportEntries(day, list)
                            if (day == date) entries = list
                            info = "Gespeichert für ${formatDate(day)}"
                            error = ""
                            name = ""
                            minutes = ""
                            watch = false
                        }
                    }
                }) {
                    Text("Eintragen")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fertig") }
        }
    )
}
// Version 0.4.0
