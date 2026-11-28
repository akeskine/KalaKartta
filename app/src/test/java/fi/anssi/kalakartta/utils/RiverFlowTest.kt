package fi.anssi.kalakartta.utils

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.net.URLDecoder
import java.time.Instant

class RiverFlowTest {
    private fun row(date: String, value: Any) = JSONObject().put("Aika", date).put("Arvo", value)

    @Test fun decimalStringsZeroAndMissingRemainDistinct() {
        val json = JSONObject().put("value", JSONArray(listOf(
            row("2026-11-28T00:00:00", "9.20"), row("2026-11-27T00:00:00Z", "0.00"),
            row("2026-11-26T00:00:00", JSONObject.NULL)
        )))
        val page = RiverFlowService().parseObservations(json, 10)
        assertFalse(page.hasMore)
        assertEquals(9.2, page.observations[0].flow!!, 0.00001)
        assertEquals(0.0, page.observations[1].flow!!, 0.0)
        assertNull(page.observations[2].flow)
    }

    @Test fun paginationUsesExclusiveDateAndKeepsLookaheadForNextPage() {
        var query = ""
        val service = RiverFlowService(requestJson = {
            query = URLDecoder.decode(it, "UTF-8")
            JSONObject().put("value", JSONArray(listOf(
                row("2026-11-27T00:00:00", "0.05"), row("2026-11-26T00:00:00", "0.06")
            )))
        })
        val page = service.observations(909, Instant.parse("2026-11-28T00:00:00Z").toEpochMilli(), 1)
        assertTrue(query.startsWith("Virtaama?"))
        assertTrue("Aika lt datetime'2026-11-28T00:00:00'" in query)
        assertTrue(query.endsWith("top=2"))
        assertTrue(page.hasMore)
        assertEquals(1, page.observations.size)
        assertEquals(0.05, page.observations.single().flow!!, 0.0)
    }

    @Test fun flowStationMetadataIsPaginatedPastFiveHundredStations() {
        val requests = mutableListOf<String>()
        val service = RiverFlowService(requestJson = {
            val query = URLDecoder.decode(it, "UTF-8")
            requests.add(query)
            assertTrue("Suure_Id eq 2" in query)
            val rows = JSONArray()
            val ids = if ("skip=0&" in query) 1..500 else 501..501
            ids.forEach { id -> rows.put(JSONObject().put("Paikka_Id", id).put("Nimi", "Asema $id")
                .put("KuntaNimi", "Kunta").put("KoordLat", "611500").put("KoordLong", "253000")) }
            JSONObject().put("value", rows)
        })
        val stations = service.stations(true)
        assertEquals(501, stations.size)
        assertEquals(2, requests.size)
        assertEquals(61.25, stations.first().latitude, 0.0)
        service.stations(true)
        assertEquals(2, requests.size)
    }

    @Test fun flowRecencyUsesFlowObservationsAndCalendarYearCutoff() {
        val service = RiverFlowService(requestJson = { path ->
            val query = URLDecoder.decode(path, "UTF-8")
            if (query.startsWith("Paikka?")) {
                JSONObject().put("value", JSONArray((1..2).map { id -> JSONObject().put("Paikka_Id", id)
                    .put("Nimi", "Asema $id").put("KuntaNimi", "Kunta").put("KoordLat", "611500").put("KoordLong", "253000") }))
            } else {
                assertTrue(query.startsWith("Virtaama?"))
                assertTrue("Aika gt datetime'2024-11-28T12:00:00'" in query)
                JSONObject().put("value", JSONArray().put(JSONObject().put("Paikka_Id", 2).put("Aika", "2026-11-27T00:00:00")))
            }
        })
        assertEquals(listOf(2), service.stations(false, Instant.parse("2026-11-28T12:00:00Z").toEpochMilli()).map { it.id })
        assertEquals(listOf(1, 2), service.stations(true).map { it.id })
    }

    @Test fun scalesCoverTinyLargeAndReverseFlowsWithDistinctLabels() {
        listOf(listOf(0.0), listOf(0.001, 0.005), listOf(5.0, 1234.56), listOf(-5.0, 2.0)).forEach { values ->
            val scale = RiverFlowScale.forValues(values)
            assertTrue(scale.maximum > scale.minimum)
            assertTrue(scale.minimum <= values.min())
            assertTrue(scale.maximum >= values.max())
            assertTrue(scale.step > 0)
            assertNotEquals(formatRiverFlow(scale.minimum), formatRiverFlow(scale.minimum + scale.step))
        }
        assertEquals("9,2", formatRiverFlow(9.2))
        assertEquals("0", formatRiverFlow(0.0))
        assertEquals("0,002", formatRiverFlow(0.002))
    }

    @Test fun shortMissingIntervalsAreDashedWithoutInventingZerosOrLongBridges() {
        val day = 86_400_000L
        val rows = listOf(RiverFlowObservation(0, 0.0), RiverFlowObservation(day, 1.2),
            RiverFlowObservation(2 * day, null), RiverFlowObservation(3 * day, 2.0), RiverFlowObservation(30 * day, 4.0))
        val segments = RiverFlowSeries.segments(rows)
        assertEquals(2, segments.size)
        assertFalse(segments[0].missing)
        assertTrue(segments[1].missing)
        assertEquals(0.0, segments[0].first.flow!!, 0.0)
        assertEquals(3 * day, segments.last().last.time)
    }
}
