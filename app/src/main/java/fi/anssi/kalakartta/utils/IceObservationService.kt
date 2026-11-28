package fi.anssi.kalakartta.utils

import android.location.Location
import android.content.SharedPreferences
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.net.URLEncoder

data class IceStation(val id: Int, val name: String, val latitude: Double, val longitude: Double)

class IceObservationService(
    private val cachePreferences: SharedPreferences? = null,
    private val requestJson: ((String) -> JSONObject)? = null
) {
    private val base = "https://rajapinnat.ymparisto.fi/api/Hydrologiarajapinta/1.2/odata/"
    @Volatile private var cachedStations: List<IceStation>? = null
    private var cachedRecency: IceStationRecency? = null

    fun stations(includeOld: Boolean, now: Long = System.currentTimeMillis()): List<IceStation> {
        val stations = allStations()
        if (includeOld) return stations
        val recentIds = recentStations(now).stationIds(now)
        return stations.filter { it.id in recentIds }
    }

    @Synchronized private fun recentStations(now: Long): IceStationRecency {
        val saved = cachedRecency ?: runCatching {
            val json = JSONObject(cachePreferences?.getString("recent_stations_v1", null) ?: "{}")
            val times = json.getJSONObject("latest")
            IceStationRecency(json.getLong("checkedAt"), times.keys().asSequence().associate { it.toInt() to times.getLong(it) })
        }.getOrNull()
        if (saved != null && saved.isFresh(now)) {
            cachedRecency = saved
            return saved
        }
        val latest = linkedMapOf<Int, Long>()
        val cutoff = formatTime(IceStationRecency.cutoff(now))
        val upper = formatTime(now)
        // The API caps filter complexity. Start with all stations, then query only
        // unencountered stations in groups of 10 to stay below the 100-node limit.
        fun fetchBatch(ids: List<Int>?): Int {
            val stationFilter = ids?.joinToString(" or ", prefix = " and (", postfix = ")") { "Paikka_Id eq $it" }.orEmpty()
            val filter = URLEncoder.encode("Aika gt datetime'$cutoff' and Aika le datetime'$upper' and Arvo ne null$stationFilter", "UTF-8")
            val rows = results(request("Jaanpaksuus?\u0024filter=$filter&\u0024select=Paikka_Id,Aika&\u0024orderby=Aika%20desc&\u0024top=500"))
            rows.forEach { row ->
                val id = row.getInt("Paikka_Id")
                val time = parseTime(row.getString("Aika")) ?: error("Virheellinen havaintoaika")
                latest[id] = maxOf(latest[id] ?: Long.MIN_VALUE, time)
            }
            return rows.size
        }
        if (fetchBatch(null) == 500) {
            val remaining = allStations().map { it.id }.filterNot { it in latest }
            remaining.chunked(10).forEach { group ->
                var pending = group
                while (pending.isNotEmpty()) {
                    if (fetchBatch(pending) < 500) break
                    val next = pending.filterNot { it in latest }
                    check(next.size < pending.size) { "Asemahaku ei edennyt" }
                    pending = next
                }
            }
        }
        return IceStationRecency(now, latest.toMap()).also { result ->
            val json = JSONObject().put("checkedAt", result.checkedAt)
                .put("latest", JSONObject(result.latestObservations.mapKeys { it.key.toString() }))
            cachePreferences?.edit()?.putString("recent_stations_v1", json.toString())?.apply()
            cachedRecency = result
        }
    }

    private fun formatTime(time: Long): String = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(time), ZoneOffset.UTC)
        .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"))

    private fun parseTime(rawTime: String): Long? =
        runCatching { java.time.Instant.parse(rawTime).toEpochMilli() }.getOrNull()
            ?: runCatching { LocalDateTime.parse(rawTime).toInstant(ZoneOffset.UTC).toEpochMilli() }.getOrNull()
            ?: Regex("/Date\\((\\d+)").find(rawTime)?.groupValues?.get(1)?.toLongOrNull()

    fun stationsNear(latitude: Double, longitude: Double): List<Pair<IceStation, Float>> {
        return allStations().mapNotNull { station ->
            val distance = FloatArray(1)
            Location.distanceBetween(latitude, longitude, station.latitude, station.longitude, distance)
            if (distance[0] <= 300_000f) station to distance[0] else null
        }.sortedBy { it.second }
    }

    private fun allStations(): List<IceStation> {
        cachedStations?.let { return it }
        val json = request("Paikka?\u0024filter=Suure_Id%20eq%209&\u0024top=500")
        val found = linkedMapOf<Int, IceStation>()
        results(json).forEach { row ->
            val place = row
            val id = place.optInt("Paikka_Id", -1)
            if (id < 0 || found.containsKey(id)) return@forEach
            val lat = coordinate(place.optString("KoordLat")) ?: return@forEach
            val lon = coordinate(place.optString("KoordLong")) ?: return@forEach
            val name = listOf(place.optString("Nimi").trim(), place.optString("KuntaNimi").trim())
                .filter { it.isNotBlank() }.distinct().joinToString(", ").ifBlank { "Havaintoasema" }
            found[id] = IceStation(id, name, lat, lon)
        }
        return found.values.toList().also { cachedStations = it }
    }

    fun observations(stationId: Int, before: Long?, count: Int): IceObservationPage {
        require(count in 1..30)
        val beforeFilter = before?.let {
            val date = formatTime(it)
            " and Aika lt datetime'$date'"
        }.orEmpty()
        // Nine possible rows per date. Page by complete dates, never by individual measurements.
        val limit = (count + 1) * IceMeasurement.entries.size
        val filter = URLEncoder.encode("Paikka_Id eq $stationId$beforeFilter", "UTF-8")
        val query = "Jaanpaksuus?\u0024filter=$filter&\u0024orderby=Aika%20desc,Lippu_Id&\u0024top=$limit"
        return parseObservations(request(query), count)
    }

    internal fun parseObservations(json: JSONObject, count: Int): IceObservationPage {
        val limit = (count + 1) * IceMeasurement.entries.size
        val rows = results(json)
        val grouped = linkedMapOf<Long, MutableMap<IceMeasurement, Int>>()
        rows.forEach { row ->
            val rawTime = row.optString("Aika").takeIf { it.isNotBlank() } ?: return@forEach
            val time = parseTime(rawTime) ?: return@forEach
            val values = grouped.getOrPut(time) { linkedMapOf() }
            val type = IceMeasurement.fromFlag(row.optInt("Lippu_Id")) ?: return@forEach
            if (!row.isNull("Arvo")) values[type] = row.getInt("Arvo")
        }
        // If the server limit split the last date, it is fetched in full with the next page.
        val complete = if (rows.size == limit) grouped.entries.toList().dropLast(1) else grouped.entries.toList()
        val days = complete.take(count).map { IceObservation(it.key, it.value.toMap()) }
        return IceObservationPage(days, complete.size > count || rows.size == limit)
    }

    private fun request(path: String): JSONObject {
        requestJson?.let { return it(path) }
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
