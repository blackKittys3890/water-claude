// Version 0.5.0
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

/** Sportpausen für alle Pläne, z. B. wegen Krankheit oder Ferien. */
@Composable
fun SportPauseDialog(store: WaterStore, today: LocalDate, onDismiss: () -> Unit) {
    var pauses by remember { mutableStateOf(store.pauses()) }
    var reason by remember { mutableStateOf("") }
    var fromText by remember { mutableStateOf(formatDate(today)) }
    var toText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    fun save(list: List<SportPause>) {
        pauses = list
        store.savePauses(list)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sportpausen") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "In der Pause trägt die App keinen geplanten Sport ein und schickt keine Vorab-Erinnerung. " +
                        "Schon eingetragener Sport bleibt.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (pauses.isEmpty()) {
                    Text("Keine Pause eingetragen.")
                }
                pauses.forEachIndexed { index, pause ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(pause.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${formatDate(pause.from)} – ${formatDate(pause.to)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(onClick = { save(pauses.filterIndexed { i, _ -> i != index }) }) {
                            Text("Löschen")
                        }
                    }
                }

                Text("Neue Pause", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Grund, z. B. Krank oder Ferien") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = fromText,
                    onValueChange = { fromText = it },
                    label = { Text("Von (TT.MM.JJJJ)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = toText,
                    onValueChange = { toText = it },
                    label = { Text("Bis (TT.MM.JJJJ)") },
                    singleLine = true
                )
                if (error.isNotEmpty()) {
                    Text(error, style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = {
                    val from = parseDate(fromText)
                    val to = parseDate(toText)
                    when {
                        reason.isBlank() -> error = "Bitte einen Grund eingeben"
                        from == null || to == null -> error = "Datum bitte als TT.MM.JJJJ eingeben"
                        to.isBefore(from) -> error = "Das Bis-Datum liegt vor dem Von-Datum"
                        else -> {
                            save(pauses + SportPause(reason.trim(), from, to))
                            reason = ""
                            toText = ""
                            error = ""
                        }
                    }
                }) {
                    Text("Pause eintragen")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fertig") }
        }
    )
}
// Version 0.5.0
