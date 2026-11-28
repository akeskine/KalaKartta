package fi.anssi.kalakartta.utils

import android.content.SharedPreferences
import org.json.JSONObject
import java.net.URLEncoder

typealias IceStation = HydrologyStation

class IceObservationService(
    cachePreferences: SharedPreferences? = null,
    requestJson: ((String) -> JSONObject)? = null
) : HydrologyObservationService("Jaanpaksuus", 9, cachePreferences, requestJson) {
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

}
