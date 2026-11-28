package fi.anssi.kalakartta.utils

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class IceObservationTest {
    private val day = 86_400_000L
    private fun observation(date: Int, vararg values: Pair<IceMeasurement, Int>) =
        IceObservation(date * day, mapOf(*values))

    @Test fun missingReadingIsInterpolatedBetweenMeasurementsButZeroIsMeasured() {
        val rows = listOf(
            observation(0, IceMeasurement.SNOW to 0),
            observation(10, IceMeasurement.TOTAL to 20),
            observation(20, IceMeasurement.SNOW to 10),
            observation(30, IceMeasurement.SNOW to 0)
        )
        val segments = IceObservationSeries.segments(rows, IceMeasurement.SNOW)
        assertEquals(2, segments.size)
        assertTrue(segments[0].missing)
        assertEquals(0, segments[0].first.values[IceMeasurement.SNOW])
        assertEquals(10, segments[0].last.values[IceMeasurement.SNOW])
        assertFalse(segments[1].missing)
        assertEquals(0, segments[1].last.values[IceMeasurement.SNOW])
    }

    @Test fun missingDatesAreDashedAndSummerIsNeverBridged() {
        val rows = listOf(0, 10, 40, 250).map { observation(it, IceMeasurement.TOTAL to 30) }
        val segments = IceObservationSeries.segments(rows, IceMeasurement.TOTAL)
        assertEquals(2, segments.size)
        assertFalse(segments[0].missing)
        assertTrue(segments[1].missing)
        assertEquals(40 * day, segments.last().last.time)
    }

    @Test fun unavailableSeriesAndOneSidedGapsAreNotInvented() {
        val rows = listOf(
            observation(0, IceMeasurement.TOTAL to 30),
            observation(10, IceMeasurement.STEEL to 20),
            observation(20, IceMeasurement.TOTAL to 40)
        )
        assertTrue(IceObservationSeries.segments(rows, IceMeasurement.STEEL).isEmpty())
        assertTrue(IceObservationSeries.segments(rows, IceMeasurement.SNOW).isEmpty())
        assertFalse(IceMeasurement.WEAK.centimeters)
    }

    @Test fun parserKeepsAllMeasurementsForTheSameDateAndDistinguishesMissingFromZero() {
        val rows = JSONArray()
        fun row(flag: Int, value: Any) = JSONObject().put("Aika", "2025-03-03T00:00:00")
            .put("Lippu_Id", flag).put("Arvo", value)
        rows.put(row(41, 25)).put(row(113, 20)).put(row(37, 0)).put(row(112, JSONObject.NULL))
        val page = IceObservationService().parseObservations(JSONObject().put("value", rows), 10)
        assertFalse(page.hasMore)
        val result = page.observations.single()
        assertEquals(25, result.values[IceMeasurement.TOTAL])
        assertEquals(20, result.values[IceMeasurement.STEEL])
        assertEquals(0, result.values[IceMeasurement.SNOW])
        assertFalse(result.values.containsKey(IceMeasurement.SNOW_ICE))
    }

    @Test fun paginationDiscardsIncompleteLastDateUntilTheNextPage() {
        // A single-day page asks for 18 rows. Three dates with eight measurements each
        // leaves the third date incomplete; it must not leak into the returned page.
        val flags = IceMeasurement.entries.filter { it.centimeters }.map { it.flag }
        val rows = JSONArray()
        for (date in 3 downTo 1) for (flag in flags) {
            if (rows.length() < 18) rows.put(JSONObject().put("Aika", "2025-03-0${date}T00:00:00")
                .put("Lippu_Id", flag).put("Arvo", 10))
        }
        val page = IceObservationService().parseObservations(JSONObject().put("value", rows), 1)
        assertTrue(page.hasMore)
        assertEquals(1, page.observations.size)
        assertEquals(8, page.observations.single().values.size)
        assertEquals(java.time.Instant.parse("2025-03-03T00:00:00Z").toEpochMilli(), page.observations.single().time)
    }
}
