package app.locationjournal.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

object NominatimNames {
    fun parse(body: String): String? {
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val direct = json.optString("name").trim()
        if (direct.isNotEmpty()) return direct.take(80)
        val address = json.optJSONObject("address")
        val fromAddress = listOf(
            "tourism", "amenity", "shop", "building", "suburb", "neighbourhood", "village", "town", "city",
        ).firstNotNullOfOrNull { key ->
            address?.optString(key)?.trim()?.takeIf { it.isNotEmpty() }
        }
        if (fromAddress != null) return fromAddress.take(80)
        val display = json.optString("display_name").substringBefore(",").trim()
        return display.takeIf { it.isNotEmpty() }?.take(80)
    }
}

/**
 * The same free OpenStreetMap place-name service the 1.4.0 map used.
 * One request at a time, and only for a stay the user has not named.
 */
@Singleton
class PlaceNamer @Inject constructor() {
    private val gate = Mutex()
    private var lastRequestAt = 0L

    suspend fun lookup(lat: Double, lng: Double): String? {
        if (!lat.isFinite() || !lng.isFinite()) return null
        return gate.withLock {
            val wait = 1_100L - (System.currentTimeMillis() - lastRequestAt)
            if (wait > 0) delay(wait)
            lastRequestAt = System.currentTimeMillis()
            withContext(Dispatchers.IO) { fetch(lat, lng) }
        }
    }

    private fun fetch(lat: Double, lng: Double): String? {
        val latText = String.format(Locale.US, "%.6f", lat)
        val lngText = String.format(Locale.US, "%.6f", lng)
        val connection = (URL(
            "https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=18&lat=$latText&lon=$lngText",
        ).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", "LocationJournal/2.2.0 (https://github.com/aiwithsudip/location-journal)")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (connection.responseCode !in 200..299) return null
            NominatimNames.parse(connection.inputStream.bufferedReader().use { it.readText() })
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }
}
