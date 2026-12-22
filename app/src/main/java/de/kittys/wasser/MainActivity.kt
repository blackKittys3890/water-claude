// Version 0.2.0
package de.kittys.wasser

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Switch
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
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val christmas = isChristmasSeason(LocalDate.now())
            val scheme = if (christmas) {
                lightColorScheme(
                    primary = Color(0xFFC62828),
                    secondary = Color(0xFF2E7D32),
                    background = Color(0xFFFFF8F0),
                    surface = Color(0xFFFFF8F0)
                )
            } else {
                lightColorScheme(primary = Color(0xFF2E9E6B))
            }
            MaterialTheme(colorScheme = scheme) {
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
    var streak by remember { mutableStateOf(store.streak()) }
    var showSettings by remember { mutableStateOf(false) }
    var showQuiet by remember { mutableStateOf(false) }
    var showSportDay by remember { mutableStateOf(false) }
    var sportDate by remember { mutableStateOf(today) }
    var showSportPlan by remember { mutableStateOf(false) }
    var showPause by remember { mutableStateOf(false) }
    var showWeek by remember { mutableStateOf(false) }
    var customText by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var lastAdded by remember { mutableStateOf<Int?>(null) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateBusy by remember { mutableStateOf(false) }

    fun refresh() {
        day = store.day(today)
        history = store.history(7)
        streak = store.streak()
        WaterWidget.refreshAll(context)
    }

    fun addWater(amount: Int) {
        store.addMl(today, amount)
        lastAdded = amount
        refresh()
    }

    fun undo() {
        val amount = lastAdded ?: return
        store.addMl(today, -amount)
        lastAdded = null
        refresh()
    }

    fun loadWeather() {
        scope.launch {
            try {
                val location = withContext(Dispatchers.IO) { Weather.lastLocation(context) }
                if (location == null) {
                    status = "Kein Standort gefunden. Später nochmal versuchen."
                    return@launch
                }
                val temp = withContext(Dispatchers.IO) {
                    Weather.fetchMaxTemp(location.latitude, location.longitude)
                }
                if (temp != null) {
                    store.saveDay(today, store.day(today).copy(tempMax = temp))
                    status = "Höchstwert heute: ${temp.roundToInt()} °C"
                }
                refresh()
            } catch (e: Exception) {
                status = "Wetter nicht abrufbar"
            }
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) loadWeather() else status = "Standort-Freigabe fehlt, Wetter-Zuschlag aus"
    }

    fun requestWeather() {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) loadWeather() else locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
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

    // Die Rückgängig-Zeile verschwindet nach 6 Sekunden
    LaunchedEffect(lastAdded) {
        if (lastAdded != null) {
            delay(6000)
            lastAdded = null
        }
    }

    /** Liest Sport und Schritte von heute aus Health Connect und zeigt das Ergebnis. */
    fun syncHealth() {
        if (!store.healthEnabled) return
        scope.launch {
            try {
                val report = withContext(Dispatchers.IO) { HealthSync.readDay(context, today) }
                if (!report.granted) {
                    status = "Health Connect: Berechtigung fehlt. Tippe auf „Sport holen“ und erlaube alles."
                    return@launch
                }
                store.saveDay(
                    today,
                    store.day(today).copy(exerciseMin = report.exerciseMin, steps = report.steps.toInt())
                )
                status = "Health Connect heute: ${report.sessions} Sporteinheiten, " +
                    "${report.exerciseMin} Min., ${report.steps} Schritte"
                refresh()
            } catch (e: Exception) {
                status = "Health Connect Fehler: ${e.message}"
            }
        }
    }

    val healthLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) {
        syncHealth()
    }

    /** Öffnet die Health-Connect-Seite, auf der man die Rechte der App ändern oder entziehen kann. */
    fun openHealthPermissions() {
        try {
            context.startActivity(
                Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS")
                    .putExtra(Intent.EXTRA_PACKAGE_NAME, context.packageName)
            )
        } catch (e: Exception) {
            status = "Health Connect konnte nicht geöffnet werden"
        }
    }

    /** Fragt die Health-Connect-Berechtigungen an, falls Health Connect verfügbar und aktiv ist. */
    fun requestHealth() {
        if (!store.healthEnabled) return
        if (HealthSync.isAvailable(context)) {
            healthLauncher.launch(HealthSync.permissions)
        } else {
            status = "Health Connect ist auf diesem Handy nicht verfügbar"
        }
    }

    // Berechtigungen nacheinander: erst Benachrichtigungen, dann Health Connect.
    // Zwei Dialoge gleichzeitig verschluckt Android.
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        requestHealth()
    }

    LaunchedEffect(Unit) {
        store.materializePlans(today)
        refresh()
        ReminderScheduler.scheduleNext(context, store)
        if (Build.VERSION.SDK_INT >= 33) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            requestHealth()
        }
        requestWeather()
        checkForUpdate(manual = false)
    }

    val goal = store.goalMl(today)
    val progress = (day.ml.toFloat() / goal).coerceIn(0f, 1f)
    val heatMl = store.heatBonusMl(day.tempMax)
    val sportMl = (store.sportMinutes(today) / 30) * 500
    val stepMl = store.stepBonusMl(day.steps)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Heute, ${today.format(DateTimeFormatter.ofPattern("EEEE dd.MM.", Locale.GERMAN))}",
            style = MaterialTheme.typography.titleLarge
        )

        Mascot(cheer = progress >= 1f, hat = isChristmasSeason(today))

        WaterGlass(progress = progress)

        Text(text = "${day.ml} / $goal ml", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "Grundziel ${store.weightKg * 35} ml + Sport $sportMl ml + Schritte $stepMl ml + Hitze $heatMl ml",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            text = "Serie: $streak ${if (streak == 1) "Tag" else "Tage"} in Folge",
            style = MaterialTheme.typography.titleMedium
        )

        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(250, 500, 1000).forEach { amount ->
                Button(onClick = { addWater(amount) }) {
                    Text(if (amount == 1000) "+1 l" else "+$amount ml")
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = customText,
                onValueChange = { customText = it.filter(Char::isDigit).take(4) },
                label = { Text("Eigene Menge (ml)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                customText.toIntOrNull()?.takeIf { it > 0 }?.let { addWater(it) }
                customText = ""
            }) {
                Text("Hinzufügen")
            }
        }

        if (LocalTime.now() >= LocalTime.of(store.eveningHour, store.eveningMinute)) {
            Text(
                text = Tips.dayVerdict(store, today),
                style = MaterialTheme.typography.bodyMedium
            )
        }

        lastAdded?.let { amount ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("+$amount ml eingetragen", style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { undo() }) { Text("Rückgängig") }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                requestHealth()
            }, modifier = Modifier.weight(1f)) {
                Text("Sport holen", maxLines = 1)
            }
            OutlinedButton(onClick = { requestWeather() }, modifier = Modifier.weight(1f)) {
                Text("Wetter holen", maxLines = 1)
            }
            OutlinedButton(onClick = { showSettings = true }, modifier = Modifier.weight(1f)) {
                Text("Einstellungen", maxLines = 1)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { checkForUpdate(manual = true) }, enabled = !updateBusy) {
                Text("Nach Updates suchen")
            }
            updateInfo?.let { info ->
                Button(onClick = { installUpdate(info) }, enabled = !updateBusy) {
                    Text("Update installieren")
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showWeek = true }) {
                Text("Wochenrückblick")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                sportDate = today
                showSportDay = true
            }) {
                Text("Sport eintragen")
            }
            OutlinedButton(onClick = { showSportPlan = true }) {
                Text("Sportplan")
            }
            OutlinedButton(onClick = { showPause = true }) {
                Text("Pausen")
            }
        }

        if (status.isNotEmpty()) {
            Text(text = status, style = MaterialTheme.typography.bodySmall)
        }

        Text(text = "Letzte 7 Tage", style = MaterialTheme.typography.titleMedium)

        history.forEach { (date, entry) ->
            val dayGoal = store.goalMl(date)
            val dayProgress = (entry.ml.toFloat() / dayGoal).coerceIn(0f, 1f)
            Column(modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    sportDate = date
                    showSportDay = true
                }
            ) {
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

    if (showWeek) {
        AlertDialog(
            onDismissRequest = { showWeek = false },
            title = { Text("Wochenrückblick") },
            text = { Text(Tips.weekReview(store)) },
            confirmButton = {
                TextButton(onClick = { showWeek = false }) { Text("Schließen") }
            }
        )
    }

    if (showSettings) {
        var weight by remember { mutableStateOf(store.weightKg.toString()) }
        var wakeH by remember { mutableStateOf(store.wakeHour.toString()) }
        var wakeM by remember { mutableStateOf(store.wakeMinute.toString()) }
        var eveH by remember { mutableStateOf(store.eveningHour.toString()) }
        var eveM by remember { mutableStateOf(store.eveningMinute.toString()) }
        var healthOn by remember { mutableStateOf(store.healthEnabled) }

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
                        value = wakeH,
                        onValueChange = { wakeH = it.filter(Char::isDigit) },
                        label = { Text("Morgens-Erinnerung: Stunde") }
                    )
                    OutlinedTextField(
                        value = wakeM,
                        onValueChange = { wakeM = it.filter(Char::isDigit) },
                        label = { Text("Morgens-Erinnerung: Minute") }
                    )
                    OutlinedTextField(
                        value = eveH,
                        onValueChange = { eveH = it.filter(Char::isDigit) },
                        label = { Text("Tagesfazit am Abend: Stunde") }
                    )
                    OutlinedTextField(
                        value = eveM,
                        onValueChange = { eveM = it.filter(Char::isDigit) },
                        label = { Text("Tagesfazit am Abend: Minute") }
                    )
                    OutlinedButton(onClick = { showQuiet = true }) {
                        Text("Sperrzeiten verwalten")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Health Connect nutzen")
                        Switch(checked = healthOn, onCheckedChange = { healthOn = it })
                    }
                    OutlinedButton(onClick = { openHealthPermissions() }) {
                        Text("Health-Connect-Rechte ändern")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    store.weightKg = weight.toIntOrNull()?.coerceIn(30, 250) ?: store.weightKg
                    store.wakeHour = wakeH.toIntOrNull()?.coerceIn(0, 23) ?: store.wakeHour
                    store.wakeMinute = wakeM.toIntOrNull()?.coerceIn(0, 59) ?: store.wakeMinute
                    store.eveningHour = eveH.toIntOrNull()?.coerceIn(0, 23) ?: store.eveningHour
                    store.eveningMinute = eveM.toIntOrNull()?.coerceIn(0, 59) ?: store.eveningMinute
                    store.healthEnabled = healthOn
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

    if (showSportDay) {
        SportDayDialog(store = store, date = sportDate, onDismiss = {
            showSportDay = false
            refresh()
        })
    }

    if (showPause) {
        SportPauseDialog(store = store, today = today, onDismiss = {
            showPause = false
            store.materializePlans(today)
            refresh()
            ReminderScheduler.scheduleNext(context, store)
        })
    }

    if (showSportPlan) {
        SportPlanDialog(store = store, today = today, onDismiss = {
            showSportPlan = false
            store.materializePlans(today)
            refresh()
            ReminderScheduler.scheduleNext(context, store)
        })
    }

    if (showQuiet) {
        QuietZonesDialog(store = store, onDismiss = {
            showQuiet = false
            ReminderScheduler.scheduleNext(context, store)
        })
    }
}

/** Ein Glas, das sich je nach Fortschritt mit Wasser füllt. */
@Composable
fun WaterGlass(progress: Float, modifier: Modifier = Modifier) {
    val water = Color(0xFF42A5F5)
    val outline = Color(0xFF90CAF9)

    Canvas(modifier = modifier.size(120.dp, 150.dp)) {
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

        // Wasserfläche als eigenes Polygon, passend zu den schrägen Glasseiten (ohne clipPath)
        val t = waterTop / h
        val left = w * (0.1f + 0.1f * t)
        val right = w * (0.9f - 0.1f * t)
        val water2 = Path().apply {
            moveTo(left, waterTop)
            lineTo(right, waterTop)
            lineTo(w * 0.8f, h)
            lineTo(w * 0.2f, h)
            close()
        }
        drawPath(path = water2, color = water)

        drawPath(path = glass, color = outline, style = Stroke(width = 6f))
    }
}
// Version 0.2.0
