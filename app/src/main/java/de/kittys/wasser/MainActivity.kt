// Version 0.1.0
package de.kittys.wasser

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF1E88E5))) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    WaterScreen()
                }
            }
        }
    }
}

@Composable
fun WaterScreen() {
    val context = LocalContext.current
    val store = remember { WaterStore(context) }
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()

    var day by remember { mutableStateOf(store.day(today)) }
    var history by remember { mutableStateOf(store.history(7)) }
    var showSettings by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateBusy by remember { mutableStateOf(false) }

    fun refresh() {
        day = store.day(today)
        history = store.history(7)
    }

    fun checkForUpdate(manual: Boolean) {
        scope.launch {
            updateBusy = true
            try {
                val info = withContext(Dispatchers.IO) { UpdateChecker.check() }
                updateInfo = info
                if (manual && info == null) status = "Du hast die neueste Version"
            } catch (e: Exception) {
                if (manual) status = "Update-Prüfung fehlgeschlagen: ${e.message}"
            } finally {
                updateBusy = false
            }
        }
    }

    fun installUpdate(info: UpdateInfo) {
        scope.launch {
            updateBusy = true
            try {
                status = "Lade ${info.tagName} herunter …"
                val apk = withContext(Dispatchers.IO) { UpdateChecker.download(context, info) }
                if (UpdateChecker.canInstall(context)) {
                    UpdateChecker.install(context, apk)
                } else {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${context.packageName}")
                        )
                    )
                    status = "Erlaube die Installation und tippe danach erneut auf den Update-Knopf"
                }
            } catch (e: Exception) {
                status = "Download fehlgeschlagen: ${e.message}"
            } finally {
                updateBusy = false
            }
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val healthLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) {
        scope.launch {
            if (HealthSync.isAvailable(context)) {
                val minutes = HealthSync.exerciseMinutes(context, today)
                store.saveDay(today, store.day(today).copy(exerciseMin = minutes))
                status = if (minutes > 0) "Sport heute: $minutes Min. übernommen" else "Keine Sportdaten gefunden"
            } else {
                status = "Health Connect ist auf diesem Handy nicht verfügbar"
            }
            refresh()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        ReminderScheduler.scheduleNext(context, store)
        if (HealthSync.isAvailable(context)) {
            healthLauncher.launch(HealthSync.permissions)
        }
        checkForUpdate(manual = false)
    }

    val goal = store.goalMl(today)
    val progress = (day.ml.toFloat() / goal).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Heute, ${today.format(DateTimeFormatter.ofPattern("EEEE dd.MM.", Locale.GERMAN))}",
            style = MaterialTheme.typography.titleLarge
        )

        WaterGlass(progress = progress)

        Text(text = "${day.ml} / $goal ml", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "Grundziel ${store.weightKg * 35} ml + ${(day.exerciseMin / 30) * 500} ml Sport (${day.exerciseMin} Min.)",
            style = MaterialTheme.typography.bodySmall
        )

        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(250, 500, 1000).forEach { amount ->
                Button(onClick = {
                    store.addMl(today, amount)
                    refresh()
                }) {
                    Text(if (amount == 1000) "+1 l" else "+$amount ml")
                }
            }
        }

        TextButton(onClick = {
            store.addMl(today, -250)
            refresh()
        }) {
            Text("250 ml zurück")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                if (HealthSync.isAvailable(context)) healthLauncher.launch(HealthSync.permissions)
            }) {
                Text("Sport holen")
            }
            OutlinedButton(onClick = { showSettings = true }) {
                Text("Einstellungen")
            }
        }

        updateInfo?.let { info ->
            Button(onClick = { installUpdate(info) }, enabled = !updateBusy) {
                Text("Update ${info.tagName} installieren")
            }
        }

        OutlinedButton(onClick = { checkForUpdate(manual = true) }, enabled = !updateBusy) {
            Text("Nach Updates suchen")
        }

        if (status.isNotEmpty()) {
            Text(text = status, style = MaterialTheme.typography.bodySmall)
        }

        Text(text = "Letzte 7 Tage", style = MaterialTheme.typography.titleMedium)

        history.forEach { (date, entry) ->
            val dayGoal = store.goalMl(date)
            val dayProgress = (entry.ml.toFloat() / dayGoal).coerceIn(0f, 1f)
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(date.format(DateTimeFormatter.ofPattern("EE dd.MM.", Locale.GERMAN)))
                    Text("${entry.ml} / $dayGoal ml")
                }
                LinearProgressIndicator(
                    progress = { dayProgress },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showSettings) {
        var weight by remember { mutableStateOf(store.weightKg.toString()) }
        var hour by remember { mutableStateOf(store.wakeHour.toString()) }
        var minute by remember { mutableStateOf(store.wakeMinute.toString()) }

        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Einstellungen") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weight,
                        onValueChange = { weight = it.filter(Char::isDigit) },
                        label = { Text("Körpergewicht (kg)") }
                    )
                    OutlinedTextField(
                        value = hour,
                        onValueChange = { hour = it.filter(Char::isDigit) },
                        label = { Text("Erinnerung: Stunde") }
                    )
                    OutlinedTextField(
                        value = minute,
                        onValueChange = { minute = it.filter(Char::isDigit) },
                        label = { Text("Erinnerung: Minute") }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    store.weightKg = weight.toIntOrNull()?.coerceIn(30, 250) ?: store.weightKg
                    store.wakeHour = hour.toIntOrNull()?.coerceIn(0, 23) ?: store.wakeHour
                    store.wakeMinute = minute.toIntOrNull()?.coerceIn(0, 59) ?: store.wakeMinute
                    ReminderScheduler.scheduleNext(context, store)
                    showSettings = false
                    refresh()
                }) {
                    Text("Speichern")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettings = false }) {
                    Text("Abbrechen")
                }
            }
        )
    }
}

/** Ein Glas, das sich je nach Fortschritt mit Wasser füllt. */
@Composable
fun WaterGlass(progress: Float, modifier: Modifier = Modifier) {
    val water = Color(0xFF42A5F5)
    val outline = Color(0xFF90CAF9)

    Canvas(modifier = modifier.size(140.dp, 180.dp)) {
        val w = size.width
        val h = size.height
        val waterTop = h * (1f - progress)

        val glass = Path().apply {
            moveTo(w * 0.1f, 0f)
            lineTo(w * 0.9f, 0f)
            lineTo(w * 0.8f, h)
            lineTo(w * 0.2f, h)
            close()
        }

        drawContext.canvas.save()
        drawContext.clipPath(glass) {
            drawRect(
                color = water,
                topLeft = Offset(0f, waterTop),
                size = Size(w, h - waterTop)
            )
        }
        drawContext.canvas.restore()

        drawPath(path = glass, color = outline, style = Stroke(width = 6f))
    }
}
// Version 0.1.0
