package fi.anssi.kalakartta.utils

import java.util.Locale

enum class CopernicusDataset(val processType: String, val title: String) {
    SENTINEL_2("sentinel-2-l2a", "Sentinel-2 ilmakuva"),
    SENTINEL_1("sentinel-1-grd", "Sentinel-1 tutkakuva");

    val supportsCloudCoverage: Boolean get() = this == SENTINEL_2
}

/** Sentinel-1 footprints are not MGRS tiles. Query a point near the map centre. */
object CopernicusRadarLocation {
    fun key(latitude: Double, longitude: Double): String {
        require(latitude.isFinite() && latitude in -90.0..90.0)
        require(longitude.isFinite() && longitude in -180.0..180.0)
        return String.format(Locale.US, "%.3f,%.3f", latitude, longitude)
    }

    fun point(location: String): String {
        val parts = location.split(',')
        require(parts.size == 2) { "Invalid Sentinel-1 location" }
        val latitude = parts[0].toDouble()
        val longitude = parts[1].toDouble()
        key(latitude, longitude) // Validate before including coordinates in the query.
        return String.format(Locale.US, "POINT(%.3f %.3f)", longitude, latitude)
    }
}
