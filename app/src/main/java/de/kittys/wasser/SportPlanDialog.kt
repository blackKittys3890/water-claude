// Version 0.4.0
package de.kittys.wasser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import java.time.LocalDate
import java.util.UUID

/** Sportplan: wiederkehrender Sport an festen Wochentagen, z. B. jeden Mi und Fr 18:00, 60 Min. */
@Composable
fun SportPlanDialog(store: WaterStore, today: LocalDate, onDismiss: () -> Unit) {
    var plans by remember { mutableStateOf(store.sportPlans()) }
    var name by remember { mutableStateOf("") }
    var start by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("") }
    var until by remember { mutableStateOf("") }
    var days by remember { mutableStateOf(setOf<DayOfWeek>()) }
    var error by remember { mutableStateOf("") }

    fun save(newPlans: List<SportPlan>) {
        plans = newPlans
        store.saveSportPlans(newPlans)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sportplan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (plans.isEmpty()) {
                    Text("Noch kein Sport geplant.")
                }
                plans.forEachIndexed { index, plan ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(plan.name, style = MaterialTheme.typography.titleSmall)
                            val time = if (plan.hasStartTime) " um %02d:%02d".format(plan.startHour, plan.startMinute) else ""
                            val dayText = weekDays.filter { it.second in plan.days }.joinToString(" ") { it.first }
                            val end = plan.to?.let { " bis ${formatDate(it)}" } ?: " ohne Ende"
                            Text(
                                "$dayText$time, ${plan.durationMin} Min.$end",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(onClick = { save(plans.filterIndexed { i, _ -> i != index }) }) {
                            Text("Löschen")
                        }
                    }
                }

                Text("Neuer Sport", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name, z. B. Fußball") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = start,
                    onValueChange = { start = it },
                    label = { Text("Uhrzeit (optional, hh:mm)") },
                    placeholder = { Text("18:00") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = duration,
                    onValueChange = { duration = it.filter(Char::isDigit) },
                    label = { Text("Dauer in Minuten") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = until,
                    onValueChange = { until = it },
                    label = { Text("Bis (optional, TT.MM.JJJJ)") },
                    placeholder = { Text("z. B. 30.06.2027") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    weekDays.forEach { (label, day) ->
                        val selected = day in days
                        val toggle = { days = if (selected) days - day else days + day }
                        if (selected) {
                            Button(onClick = toggle) { Text(label) }
                        } else {
                            OutlinedButton(onClick = toggle) { Text(label) }
                        }
                    }
                }
                if (error.isNotEmpty()) {
                    Text(error, style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = {
                    val minutes = duration.toIntOrNull()
                    val time = if (start.isBlank()) (0 to 0) else parseTime(start)
                    val endDate = if (until.isBlank()) null else parseDate(until)
                    when {
                        name.isBlank() -> error = "Bitte einen Namen eingeben"
                        minutes == null || minutes <= 0 -> error = "Bitte eine Dauer in Minuten eingeben"
                        time == null -> error = "Uhrzeit bitte als hh:mm eingeben"
                        until.isNotBlank() && endDate == null -> error = "Enddatum bitte als TT.MM.JJJJ eingeben"
                        days.isEmpty() -> error = "Mindestens einen Wochentag wählen"
                        else -> {
                            save(
                                plans + SportPlan(
                                    id = UUID.randomUUID().toString(),
                                    name = name.trim(),
                                    startHour = time.first,
                                    startMinute = time.second,
                                    durationMin = minutes,
                                    days = days,
                                    from = today,
                                    to = endDate
                                )
                            )
                            name = ""
                            start = ""
                            duration = ""
                            until = ""
                            error = ""
                        }
                    }
                }) {
                    Text("Sport hinzufügen")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fertig") }
        }
    )
}
// Version 0.4.0
