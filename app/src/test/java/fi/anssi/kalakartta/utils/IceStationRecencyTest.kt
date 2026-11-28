package fi.anssi.kalakartta.utils

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.net.URLDecoder
import java.time.Instant

class IceStationRecencyTest {
    private val now = Instant.parse("2026-11-28T12:00:00Z").toEpochMilli()

    @Test fun cutoffUsesCalendarYearsAndExcludesExactlyTwoYearsOldAndFutureObservations() {
        val cutoff = Instant.parse("2024-11-28T12:00:00Z").toEpochMilli()
        assertEquals(cutoff, IceStationRecency.cutoff(now))
        val cache = IceStationRecency(now, mapOf(1 to cutoff, 2 to cutoff + 1, 3 to now, 4 to now + 86_400_000L, 5 to cutoff - 1))
        assertEquals(setOf(2, 3), cache.stationIds(now))
        assertEquals(setOf(3), cache.stationIds(now + 1))
        val leapDay = Instant.parse("2024-02-29T12:00:00Z").toEpochMilli()
        assertEquals(Instant.parse("2022-02-28T12:00:00Z").toEpochMilli(), IceStationRecency.cutoff(leapDay))
    }

    @Test fun cacheExpiresAfterOneDayAndAfterClockMovesBack() {
        val cache = IceStationRecency(now, emptyMap())
        assertTrue(cache.isFresh(now))
        assertTrue(cache.isFresh(now + 86_399_999L))
        assertFalse(cache.isFresh(now + 86_400_000L))
        assertFalse(cache.isFresh(now - 1))
    }

    @Test fun batchedRecencySearchIncludesRareStationsAndReusesCache() {
        val queries = mutableListOf<String>()
        fun place(id: Int) = JSONObject().put("Paikka_Id", id).put("KoordLat", "611500")
            .put("KoordLong", "253000").put("Nimi", "Asema $id").put("KuntaNimi", "Kunta")
        val service = IceObservationService(requestJson = { path ->
            val query = URLDecoder.decode(path, "UTF-8")
            if (query.startsWith("Paikka?")) {
                JSONObject().put("value", JSONArray(listOf(place(1), place(2), place(3))))
            } else {
                queries.add(query)
                val rows = JSONArray()
                if ("Paikka_Id eq 2" !in query) {
                    repeat(500) { rows.put(JSONObject().put("Paikka_Id", 1).put("Aika", "2026-11-20T00:00:00")) }
                } else {
                    rows.put(JSONObject().put("Paikka_Id", 2).put("Aika", "2025-01-01T00:00:00"))
                }
                JSONObject().put("value", rows)
            }
        })
        assertEquals(listOf(1, 2), service.stations(false, now).map { it.id })
        assertEquals(2, queries.size)
        assertTrue("Paikka_Id eq 2 or Paikka_Id eq 3" in queries[1])
        assertTrue(queries.all { "Aika gt datetime'2024-11-28T12:00:00'" in it })
        assertEquals(listOf(1, 2), service.stations(false, now + 1000).map { it.id })
        assertEquals(2, queries.size)
        assertEquals(listOf(1, 2, 3), service.stations(true, now).map { it.id })
        assertEquals(2, queries.size)
        service.stations(false, now + 86_400_000L)
        assertEquals(4, queries.size)
    }

    @Test fun manyStationsDoNotProduceAnOversizedFilterOrHideRareStations() {
        val service = IceObservationService(requestJson = { path ->
            val query = URLDecoder.decode(path, "UTF-8")
            val rows = JSONArray()
            if (query.startsWith("Paikka?")) {
                for (id in 1..65) rows.put(JSONObject().put("Paikka_Id", id).put("KoordLat", "611500")
                    .put("KoordLong", "253000").put("Nimi", "Asema $id").put("KuntaNimi", "Kunta"))
            } else {
                val ids = Regex("Paikka_Id eq (\\d+)").findAll(query).map { it.groupValues[1].toInt() }.toList()
                assertTrue("Station batches must fit the API filter limit", ids.size <= 10)
                if (ids.isEmpty()) repeat(500) {
                    rows.put(JSONObject().put("Paikka_Id", it % 46 + 1).put("Aika", "2026-11-20T00:00:00"))
                } else if (55 in ids) {
                    rows.put(JSONObject().put("Paikka_Id", 55).put("Aika", "2025-01-01T00:00:00"))
                }
            }
            JSONObject().put("value", rows)
        })
        assertEquals((1..46).toSet() + 55, service.stations(false, now).map { it.id }.toSet())
    }
}
