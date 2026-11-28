package fi.anssi.kalakartta.utils

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder

class CopernicusCalendarCatalogTest {
    @Test
    fun monthlyOpticalQueryUsesTheSameTileProductAndCloudFiltersAsTheMap() {
        val client = CopernicusCatalogClient()
        val query = URLDecoder.decode(client.buildMonthUrl("35VMJ", 2026, 10, 37).query, "UTF-8")
        val latest = URLDecoder.decode(client.buildUrl("35VMJ", "2026-11-26", 37).query, "UTF-8")
        assertEquals(latest.substringBefore(" and ContentDate/Start"), query.substringBefore(" and ContentDate/Start"))
        assertTrue(query.contains("cloudCover' and att/OData.CSC.DoubleAttribute/Value le 37"))
        assertTrue(query.contains("ContentDate/Start ge 2026-11-01T00:00:00.000Z"))
        assertTrue(query.contains("ContentDate/Start lt 2026-12-01T00:00:00.000Z"))
        assertTrue(query.contains("\$select=ContentDate"))
        assertFalse(query.contains("\$expand"))
        assertTrue(URLDecoder.decode(client.buildMonthUrl("35VMJ", 2026, 11).query, "UTF-8")
            .contains("ContentDate/Start lt 2027-01-01T00:00:00.000Z"))
        assertTrue(URLDecoder.decode(client.buildMonthUrl("35VMJ", 2024, 1).query, "UTF-8")
            .contains("ContentDate/Start lt 2024-03-01T00:00:00.000Z"))
        assertTrue(runCatching { client.buildMonthUrl("35VMJ", 2026, 12) }.isFailure)
        assertTrue(runCatching { client.buildMonthUrl("35VMJ", 2026, 0, skip = -1) }.isFailure)
    }

    @Test
    fun monthlyRadarQueryUsesFootprintsAndIgnoresTheOpticalCloudLimit() {
        val client = CopernicusCatalogClient()
        val location = CopernicusRadarLocation.key(61.74031, 26.24625)
        val query = URLDecoder.decode(client.buildMonthUrl(location, 2026, 10, 0,
            CopernicusDataset.SENTINEL_1).query, "UTF-8")
        assertTrue(query.contains("Collection/Name eq 'SENTINEL-1'"))
        assertTrue(query.contains("contains(Name,'_IW_GRDH_1SDV_')"))
        assertTrue(query.contains("POINT(26.246 61.740)"))
        assertFalse(query.contains("cloudCover"))
        assertEquals(client.buildMonthUrl(location, 2026, 10, 0, CopernicusDataset.SENTINEL_1),
            client.buildMonthUrl(location, 2026, 10, 100, CopernicusDataset.SENTINEL_1))
    }

    @Test
    fun datesAreDeduplicatedAndLimitedToTheRequestedMonthWithoutDownloadingImages() {
        val connections = mutableListOf<FakeCopernicusHttpURLConnection>()
        val client = CopernicusCatalogClient(CopernicusHttpConnectionFactory { url ->
            FakeCopernicusHttpURLConnection(url, 200, response(
                "2026-11-26T10:00:00Z", "2026-11-26T11:00:00Z", "2026-11-05T10:00:00Z",
                "2026-12-01T00:00:00Z", "2026-10-31T23:59:59Z"
            )).also { connections += it }
        })
        assertEquals(setOf("2026-11-05", "2026-11-26"), client.findSceneDates("35VMJ", 2026, 10))
        assertEquals(1, connections.size)
        assertEquals("GET", connections.single().requestMethod)
        assertEquals(0, connections.single().requestBody.size)
        assertEquals("catalogue.dataspace.copernicus.eu", connections.single().url.host)
    }

    @Test
    fun paginatedMonthsIncludeTheLastPageInsteadOfSilentlyDroppingDates() {
        val queries = mutableListOf<String>()
        val firstPage = JSONObject().put("value", JSONArray().apply {
            repeat(1000) { put(JSONObject().put("ContentDate", JSONObject().put("Start", "2026-11-05T10:00:00Z"))) }
        }).toString().toByteArray()
        val client = CopernicusCatalogClient(CopernicusHttpConnectionFactory { url ->
            queries += URLDecoder.decode(url.query, "UTF-8")
            FakeCopernicusHttpURLConnection(url, 200,
                if (queries.size == 1) firstPage else response("2026-11-26T10:00:00Z"))
        })
        assertEquals(setOf("2026-11-05", "2026-11-26"), client.findSceneDates("35VMJ", 2026, 10))
        assertEquals(2, queries.size)
        assertTrue(queries.first().contains("\$skip=0"))
        assertTrue(queries.last().contains("\$skip=1000"))
    }

    @Test
    fun emptyMonthsAreDistinctFromNetworkAndMalformedResponseFailures() {
        fun client(code: Int, body: String) = CopernicusCatalogClient(CopernicusHttpConnectionFactory { url ->
            FakeCopernicusHttpURLConnection(url, code, body.toByteArray())
        })
        assertTrue(client(200, """{"value":[]}""").findSceneDates("35VMJ", 2026, 10).isEmpty())
        for ((code, body) in listOf(503 to "{}", 200 to "{}", 200 to "not JSON",
            200 to """{"value":[{"ContentDate":{"Start":"2026-11-99T00:00:00Z"}}]}""")) {
            assertTrue(runCatching { client(code, body).findSceneDates("35VMJ", 2026, 10) }.isFailure)
        }
    }

    private fun response(vararg dates: String): ByteArray = JSONObject().put("value", JSONArray().apply {
        dates.forEach { put(JSONObject().put("ContentDate", JSONObject().put("Start", it))) }
    }).toString().toByteArray()
}
