package fi.anssi.kalakartta.utils

import fi.anssi.kalakartta.ui.MapSourceIds
import fi.anssi.kalakartta.ui.MapSourceQuickSelectPolicy
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.URLDecoder
import java.nio.file.Files
import java.util.Locale

class CopernicusRadarTest {
    private val radar = CopernicusDataset.SENTINEL_1
    private val date = "2026-11-26"
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 0xFF.toByte(), 0xD9.toByte())

    @Test
    fun radarRequestsUseBrowserVvDecibelGamma0IwDualVHighResolutionAndBothOrbitsWithoutCloudFilter() {
        val body = CopernicusProcessRequest.body(14, 9386, 4590, date, dataset = radar)
        val request = JSONObject(body)
        val data = request.getJSONObject("input").getJSONArray("data").getJSONObject(0)
        val filter = data.getJSONObject("dataFilter")
        assertEquals("sentinel-1-grd", data.getString("type"))
        assertEquals("IW", filter.getString("acquisitionMode"))
        assertEquals("DV", filter.getString("polarization"))
        assertEquals("HIGH", filter.getString("resolution"))
        assertEquals("mostRecent", filter.getString("mosaickingOrder"))
        assertFalse(filter.has("orbitDirection"))
        assertFalse(filter.has("maxCloudCoverage"))
        assertEquals("${date}T00:00:00Z", filter.getJSONObject("timeRange").getString("from"))
        assertEquals("${date}T23:59:59.999Z", filter.getJSONObject("timeRange").getString("to"))
        assertEquals("GAMMA0_ELLIPSOID", data.getJSONObject("processing").getString("backCoeff"))
        assertTrue(data.getJSONObject("processing").getBoolean("orthorectify"))
        assertEquals("COPERNICUS", data.getJSONObject("processing").getString("demInstance"))
        val script = request.getString("evalscript")
        assertTrue(script.contains("Math.max(0, Math.log(s.VV) * 0.21714724095 + 1)"))
        assertTrue(script.contains("return [value, value, value]"))
        assertFalse(script.contains("VH"))
        assertTrue(script.contains("s.VV <= 0"))
        assertEquals(body, CopernicusProcessRequest.body(14, 9386, 4590, date,
            maxCloudCoveragePercent = 100, dataset = radar))
    }

    @Test
    fun radarCatalogUsesGeographicFootprintAndMatchingProductModeWithNoCloudOrOrbitRestriction() {
        val oldLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val location = CopernicusRadarLocation.key(61.74031, 26.24625)
            assertEquals("61.740,26.246", location)
            val query = URLDecoder.decode(CopernicusCatalogClient().buildUrl(
                location, date, dataset = radar).query, "UTF-8")
            assertTrue(query.contains("Collection/Name eq 'SENTINEL-1'"))
            assertTrue(query.contains("contains(Name,'_IW_GRDH_1SDV_')"))
            assertTrue(query.contains("POINT(26.246 61.740)"))
            assertTrue(query.contains("ContentDate/Start lt 2026-11-27T00:00:00.000Z"))
            assertTrue(query.contains("\$orderby=ContentDate/Start desc"))
            assertFalse(query.contains("cloudCover"))
            assertFalse(query.contains("orbitDirection"))
            assertFalse(query.contains("tileId"))
            assertTrue(runCatching { CopernicusRadarLocation.point("NaN,0") }.isFailure)
            assertTrue(runCatching { CopernicusRadarLocation.point("91,26") }.isFailure)
            assertTrue(runCatching { CopernicusRadarLocation.point("61,26')") }.isFailure)
        } finally {
            Locale.setDefault(oldLocale)
        }
    }

    @Test
    fun radarSceneDateCacheIgnoresOpticalCloudLimitAndFindsPreviousDate() {
        var lookups = 0
        val queries = mutableListOf<String>()
        val catalog = CopernicusCatalogClient(CopernicusHttpConnectionFactory { url ->
            lookups++
            queries += URLDecoder.decode(url.query, "UTF-8")
            val resultDate = if (lookups == 1) date else "2026-11-24"
            FakeCopernicusHttpURLConnection(url, 200,
                """{"value":[{"ContentDate":{"Start":"${resultDate}T15:48:04Z"}}]}""".toByteArray())
        })
        val entries = mutableMapOf<String, CopernicusSceneDateCacheEntry>()
        val resolver = CopernicusSceneDateResolver(catalog, object : CopernicusSceneDateCacheStore {
            override fun get(key: String) = entries[key]
            override fun put(key: String, entry: CopernicusSceneDateCacheEntry) { entries[key] = entry }
        })
        val location = CopernicusRadarLocation.key(61.74031, 26.24625)
        assertEquals(date, resolver.resolveSceneDate(location, date, 0, radar))
        assertEquals(date, resolver.resolveSceneDate(location, date, 100, radar))
        assertEquals(1, lookups)
        assertEquals("2026-11-24", resolver.resolvePreviousSceneDate(location, date, dataset = radar))
        assertTrue(queries.last().contains("ContentDate/Start lt 2026-11-26T00:00:00.000Z"))
    }

    @Test
    fun diskCacheSeparatesRadarFromOpticalIncludingGroupLoadsAndSharesTheSizeLimit() {
        val root = Files.createTempDirectory("copernicus-radar-cache").toFile()
        try {
            val cache = CopernicusTileCache(root)
            val oldRgb = jpeg.copyOf().also { it[2] = 3 }
            File(root, "satellite/sentinel1-iw-dv-rgb-v1/$date/0/4/10/9.jpg").apply {
                parentFile?.mkdirs()
                writeBytes(oldRgb)
            }
            val optical = jpeg.copyOf().also { it[2] = 2 }
            cache.putCached(date, 4, 10, 9, optical)
            var loads = 0
            val loaded = cache.getOrLoadGroup(date, 4, 10, 9, dataset = radar, loader = {
                loads++
                jpeg
            }, splitter = { bytes, group -> group.coordinates().associateWith { bytes } })
            assertArrayEquals(jpeg, loaded)
            assertEquals(1, loads)
            assertArrayEquals(optical, cache.getCached(date, 4, 10, 9))
            assertArrayEquals(jpeg, cache.getCached(date, 4, 10, 9, 100, radar))
            assertNotEquals(cache.cacheFile(date, 4, 10, 9), cache.cacheFile(date, 4, 10, 9, dataset = radar))
            cache.remove(date, 4, 10, 9, dataset = radar)
            assertNull(cache.getCached(date, 4, 10, 9, dataset = radar))
            assertArrayEquals(optical, cache.getCached(date, 4, 10, 9))
            cache.trimToSize(0)
            assertEquals(0L, cache.sizeBytes())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun bothDatasetsReuseOneClientCredentialsTokenAndHaveIndependentQuickSelections() {
        var tokenRequests = 0
        val processedCollections = mutableListOf<String>()
        val connections = mutableListOf<FakeCopernicusHttpURLConnection>()
        val factory = CopernicusHttpConnectionFactory { url ->
            if (url.toString() == CopernicusTokenManager.TOKEN_ENDPOINT) {
                tokenRequests++
                FakeCopernicusHttpURLConnection(url, 200,
                    """{"access_token":"shared-token","expires_in":3600}""".toByteArray())
            } else {
                FakeCopernicusHttpURLConnection(url, 200, jpeg).also { connections += it }
            }
        }
        val client = CopernicusProcessClient(CopernicusTokenManager({
            CopernicusClientCredentials("shared-client", "shared-secret")
        }, factory), factory)
        for (dataset in CopernicusDataset.entries) {
            assertArrayEquals(jpeg, client.getTile(14, 9386, 4590, date, dataset = dataset))
        }
        for (connection in connections) {
            processedCollections += JSONObject(connection.requestBody.toString(Charsets.UTF_8))
                .getJSONObject("input").getJSONArray("data").getJSONObject(0).getString("type")
        }
        assertEquals(listOf("sentinel-2-l2a", "sentinel-1-grd"), processedCollections)
        assertEquals(1, tokenRequests)
        for (id in listOf(MapSourceIds.COPERNICUS_S1, MapSourceIds.COPERNICUS_S2)) {
            assertTrue(MapSourceIds.ordered.contains(id))
            assertFalse(MapSourceQuickSelectPolicy.isAvailable(id, "", false, false))
            assertTrue(MapSourceQuickSelectPolicy.isAvailable(id, "", false, true))
        }
        assertEquals(listOf(MapSourceIds.COPERNICUS_S1), MapSourceQuickSelectPolicy.enabledQuickSelectSources(
            MapSourceIds.ordered, "", false, true) { id, _ -> id == MapSourceIds.COPERNICUS_S1 })
    }
}
