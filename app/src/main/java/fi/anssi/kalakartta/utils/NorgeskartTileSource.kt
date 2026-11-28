package fi.anssi.kalakartta.utils

import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.MapTileIndex

/** Kartverket's public WMTS in Web Mercator, matching osmdroid's tile grid. */
class NorgeskartTileSource(private val layer: Layer = Layer.TOPO) : XYTileSource(
    layer.cacheName, 0, 18, 256, ".png",
    arrayOf("https://cache.kartverket.no/v1/wmts/1.0.0/"),
    "© Kartverket"
) {
    enum class Layer(val serviceId: String, val cacheName: String) {
        TOPO("topo", "Norgeskart Topo"),
        SEA_RASTER("sjokartraster", "Norgeskart Sea Raster")
    }

    override fun getTileURLString(pTileIndex: Long): String {
        val zoom = MapTileIndex.getZoom(pTileIndex)
        val column = MapTileIndex.getX(pTileIndex)
        val row = MapTileIndex.getY(pTileIndex)
        // WMTS REST uses matrix / row / column, unlike the usual XYZ order.
        val matrix = zoom.toString().padStart(2, '0')
        return "${baseUrl}${layer.serviceId}/default/webmercator/$matrix/$row/$column.png"
    }
}
