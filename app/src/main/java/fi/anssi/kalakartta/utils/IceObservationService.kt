package fi.anssi.kalakartta.utils

import android.location.Location
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.time.ZoneOffset

data class IceStation(val id: Int, val name: String, val latitude: Double, val longitude: Double)
data class IceObservation(val time: Long, val thicknessCm: Int)

class IceObservationService {
    private val base = "https://rajapinnat.ymparisto.fi/api/Hydrologiarajapinta/1.2/odata/"

    fun stationsNear(latitude: Double, longitude: Double): List<Pair<IceStation, Float>> {
        val json = request("Jaanpaksuus?\u0024orderby=Aika%20desc&\u0024top=1000&\u0024expand=Paikka")
        val found = linkedMapOf<Int, IceStation>()
        results(json).forEach { row ->
            val place = row.optJSONObject("Paikka") ?: return@forEach
            val id = row.optInt("Paikka_Id", place.optInt("Paikka_Id", -1))
            if (id < 0 || found.containsKey(id)) return@forEach
            val lat = coordinate(place.optString("KoordLat")) ?: return@forEach
            val lon = coordinate(place.optString("KoordLong")) ?: return@forEach
            val name = listOf(place.optString("Nimi").trim(), place.optString("KuntaNimi").trim())
                .filter { it.isNotBlank() }.distinct().joinToString(", ").ifBlank { "Havaintoasema" }
            found[id] = IceStation(id, name, lat, lon)
        }
        return found.values.mapNotNull { station ->
            val distance = FloatArray(1)
            Location.distanceBetween(latitude, longitude, station.latitude, station.longitude, distance)
            if (distance[0] <= 300_000f) station to distance[0] else null
        }.sortedBy { it.second }
    }

    fun observations(stationId: Int, skip: Int, count: Int): List<IceObservation> {
        // The same table also contains snow, water and individual ice layers.
        // Lippu_Id 41 is the measured total ice thickness, one value per date.
        val query = "Jaanpaksuus?\u0024filter=Paikka_Id%20eq%20$stationId%20and%20Lippu_Id%20eq%2041&\u0024orderby=Aika%20desc&\u0024skip=$skip&\u0024top=$count"
        return results(request(query)).mapNotNull { row ->
            val rawTime = row.optString("Aika").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val time = runCatching { java.time.Instant.parse(rawTime).toEpochMilli() }.getOrNull()
                ?: runCatching { LocalDateTime.parse(rawTime).toInstant(ZoneOffset.UTC).toEpochMilli() }.getOrNull()
                ?: Regex("/Date\\((\\d+)").find(rawTime)?.groupValues?.get(1)?.toLongOrNull()
                ?: return@mapNotNull null
            if (row.isNull("Arvo")) null else IceObservation(time, row.optInt("Arvo"))
        }
    }

    private fun request(path: String): JSONObject {
        val connection = URL(base + path).openConnection() as HttpURLConnection
        connection.connectTimeout = 12_000
        connection.readTimeout = 15_000
        connection.setRequestProperty("Accept", "application/json")
        return try { JSONObject(connection.inputStream.bufferedReader().use { it.readText() }) } finally { connection.disconnect() }
    }

    private fun results(json: JSONObject): List<JSONObject> {
        val d = json.optJSONObject("d") ?: json
        val rows = d.optJSONArray("results") ?: d.optJSONArray("value") ?: return emptyList()
        return (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
    }

    private fun coordinate(raw: String): Double? {
        // Hydrologiarajapinnan KoordLat/KoordLong on usein pakattu DMS-muotoon, esim. 622536 = 62°25'36".
        val compact = raw.trim().removeSuffix(".0")
        if (compact.matches(Regex("\\d{6}"))) {
            return compact.substring(0, 2).toDouble() + compact.substring(2, 4).toDouble() / 60.0 + compact.substring(4, 6).toDouble() / 3600.0
        }
        raw.toDoubleOrNull()?.let { return it }
        val parts = Regex("-?\\d+(?:[.,]\\d+)?").findAll(raw).map { it.value.replace(',', '.').toDouble() }.toList()
        if (parts.isEmpty()) return null
        val sign = if (raw.trimStart().startsWith("-")) -1 else 1
        return sign * (parts[0] + (parts.getOrElse(1) { 0.0 } / 60.0) + (parts.getOrElse(2) { 0.0 } / 3600.0))
    }
}
