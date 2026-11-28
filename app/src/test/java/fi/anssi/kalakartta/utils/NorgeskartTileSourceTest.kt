package fi.anssi.kalakartta.utils

import fi.anssi.kalakartta.ui.MapSourceIds
import fi.anssi.kalakartta.ui.MapSourceQuickSelectPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.osmdroid.util.MapTileIndex

class NorgeskartTileSourceTest {
    @Test
    fun usesWebMercatorAndWmtsRowBeforeColumnWithCapabilitiesMatrixIdentifiers() {
        val tile = MapTileIndex.getTileIndex(7, 68, 35)
        assertEquals(
            "https://cache.kartverket.no/v1/wmts/1.0.0/topo/default/webmercator/07/35/68.png",
            NorgeskartTileSource().getTileURLString(tile)
        )
        assertEquals(
            "https://cache.kartverket.no/v1/wmts/1.0.0/sjokartraster/default/webmercator/07/35/68.png",
            NorgeskartTileSource(NorgeskartTileSource.Layer.SEA_RASTER).getTileURLString(tile)
        )
        assertEquals(
            "https://cache.kartverket.no/v1/wmts/1.0.0/topo/default/webmercator/18/71326/138776.png",
            NorgeskartTileSource().getTileURLString(MapTileIndex.getTileIndex(18, 138776, 71326))
        )
    }

    @Test
    fun layersHaveSeparateCachesAndCreditTheProvider() {
        val topo = NorgeskartTileSource()
        val sea = NorgeskartTileSource(NorgeskartTileSource.Layer.SEA_RASTER)
        assertNotEquals(topo.name(), sea.name())
        for (source in listOf(topo, sea)) {
            assertEquals("© Kartverket", source.copyrightNotice)
            assertEquals(0, source.minimumZoomLevel)
            assertEquals(18, source.maximumZoomLevel)
            assertEquals(256, source.tileSizePixels)
        }
    }

    @Test
    fun bothNorwayMapsParticipateInQuickSelectionWithoutCredentials() {
        val norwaySources = listOf(MapSourceIds.NORGESKART_TOPO, MapSourceIds.NORGESKART_SEA_RASTER)
        val enabled = MapSourceQuickSelectPolicy.enabledQuickSelectSources(
            MapSourceIds.ordered, "", true, false
        ) { id, _ -> id in norwaySources }
        assertEquals(norwaySources, enabled)
        assertTrue(MapSourceQuickSelectPolicy.shouldShowQuickSelect(enabled))
        assertEquals(
            MapSourceIds.NORGESKART_TOPO,
            MapSourceQuickSelectPolicy.selectedSourceAfterAvailabilityChange(
                "MML_MAASTO", MapSourceIds.ordered,
                { MapSourceQuickSelectPolicy.isAvailable(it, "", true, false) },
                { it in norwaySources }
            )
        )
    }
}
