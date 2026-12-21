// Version 0.2.0
package de.kittys.wasser

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import org.json.JSONObject
import java.net.URL

/** Holt den Tageshöchstwert der Temperatur am Standort (Open-Meteo, ohne API-Schlüssel). */
object Weather {

    /** Letzter bekannter Standort, grob genügt. Null, wenn keiner bekannt ist. */
    @SuppressLint("MissingPermission")
    fun lastLocation(context: Context): Location? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
            LocationManager.GPS_PROVIDER
        ).firstNotNullOfOrNull { provider ->
            try {
                manager.getLastKnownLocation(provider)
            } catch (e: SecurityException) {
                null
            }
        }
    }

    /** Höchsttemperatur heute in °C, oder null wenn die Antwort keine Zahl enthält. */
    fun fetchMaxTemp(latitude: Double, longitude: Double): Double? {
        val url = URL(
            "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$latitude&longitude=$longitude" +
                "&daily=temperature_2m_max&timezone=auto&forecast_days=1"
        )
        val json = JSONObject(url.readText())
        val values = json.getJSONObject("daily").getJSONArray("temperature_2m_max")
        return if (values.length() > 0 && !values.isNull(0)) values.getDouble(0) else null
    }
}
// Version 0.2.0
