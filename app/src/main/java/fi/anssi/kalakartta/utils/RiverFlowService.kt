package fi.anssi.kalakartta.utils

import android.content.SharedPreferences
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

data class RiverFlowObservation(val time: Long, val flow: Double?)
data class RiverFlowPage(val observations: List<RiverFlowObservation>, val hasMore: Boolean)
data class RiverFlowSegment(val first: RiverFlowObservation, val last: RiverFlowObservation, val missing: Boolean)

object RiverFlowSeries {
    fun segments(observations: List<RiverFlowObservation>): List<RiverFlowSegment> {
        val measured = observations.sortedBy { it.time }.withIndex().filter { it.value.flow != null }
        return measured.zipWithNext().mapNotNull { (a, b) ->
            val gap = b.value.time - a.value.time
            if (gap > 14L * 86_400_000) null else RiverFlowSegment(
                a.value, b.value, b.index > a.index + 1 || gap > 86_400_000L
            )
        }
    }
}

class RiverFlowService(
    cachePreferences: SharedPreferences? = null,
    requestJson: ((String) -> JSONObject)? = null
) : HydrologyObservationService("Virtaama", 2, cachePreferences, requestJson) {
    fun observations(stationId: Int, before: Long?, count: Int): RiverFlowPage {
        require(count in 1..90)
        val older = before?.let { " and Aika lt datetime'${formatTime(it)}'" }.orEmpty()
        val filter = URLEncoder.encode("Paikka_Id eq $stationId$older", "UTF-8")
        return parseObservations(request("Virtaama?\u0024filter=$filter&\u0024orderby=Aika%20desc&\u0024top=${count + 1}"), count)
    }

    internal fun parseObservations(json: JSONObject, count: Int): RiverFlowPage {
        val rows = results(json)
        val observations = rows.take(count).mapNotNull { row ->
            val time = parseTime(row.optString("Aika")) ?: return@mapNotNull null
            val flow = if (row.isNull("Arvo")) null else row.optString("Arvo").toDoubleOrNull()?.takeIf { it.isFinite() }
            RiverFlowObservation(time, flow)
        }
        return RiverFlowPage(observations, rows.size > count)
    }
}

/** A readable zero-based scale for both small streams and large rivers. */
data class RiverFlowScale(val minimum: Double, val maximum: Double, val step: Double) {
    companion object {
        fun forValues(values: List<Double>): RiverFlowScale {
            val finite = values.filter { it.isFinite() }
            val high = maxOf(0.01, finite.maxOrNull() ?: 1.0)
            val low = minOf(0.0, finite.minOrNull() ?: 0.0)
            val rawStep = (high - low) / 5.0
            val magnitude = 10.0.pow(floor(log10(rawStep)))
            val step = listOf(1.0, 2.0, 5.0, 10.0).first { it * magnitude >= rawStep } * magnitude
            return RiverFlowScale(floor(low / step) * step, ceil(high / step) * step, step)
        }
    }
}

fun formatRiverFlow(value: Double): String = String.format(Locale("fi", "FI"), "%.6f", value).trimEnd('0').trimEnd(',')
