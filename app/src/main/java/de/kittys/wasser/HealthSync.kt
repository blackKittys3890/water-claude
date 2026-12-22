// Version 0.2.1
package de.kittys.wasser

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/** Ergebnis eines Health-Connect-Lesevorgangs für einen Tag. */
data class HealthReport(
    val granted: Boolean,      // alle benötigten Berechtigungen vorhanden
    val sessions: Int,         // Anzahl Sporteinheiten
    val exerciseMin: Int,      // Sportminuten insgesamt
    val steps: Long            // Schritte
)

/** Liest Sport und Schritte eines Tages aus Health Connect (Quelle: Mi Fitness / Redmi Watch 5). */
object HealthSync {

    private val exercisePermission = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    private val stepsPermission = HealthPermission.getReadPermission(StepsRecord::class)

    val permissions: Set<String> = setOf(exercisePermission, stepsPermission)

    fun isAvailable(context: Context): Boolean =
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    suspend fun readDay(context: Context, date: LocalDate): HealthReport {
        val client = HealthConnectClient.getOrCreate(context)
        val granted = client.permissionController.getGrantedPermissions()

        val zone = ZoneId.systemDefault()
        val filter = TimeRangeFilter.between(
            date.atStartOfDay(zone).toInstant(),
            date.plusDays(1).atStartOfDay(zone).toInstant()
        )

        val sessions = if (granted.contains(exercisePermission)) {
            client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, timeRangeFilter = filter)).records
        } else {
            emptyList()
        }

        val steps = if (granted.contains(stepsPermission)) {
            client.readRecords(ReadRecordsRequest(StepsRecord::class, timeRangeFilter = filter))
                .records.sumOf { it.count }
        } else {
            0L
        }

        return HealthReport(
            granted = granted.containsAll(permissions),
            sessions = sessions.size,
            exerciseMin = sessions.sumOf { Duration.between(it.startTime, it.endTime).toMinutes().toInt() },
            steps = steps
        )
    }
}
// Version 0.2.1
