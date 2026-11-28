package fi.anssi.kalakartta.utils

import org.osmdroid.tileprovider.tilesource.XYTileSource

class CopernicusTileSource(
    val imageDate: String = INITIAL_IMAGE_DATE,
    val sceneAvailable: Boolean = true,
    val maxCloudCoveragePercent: Int = CopernicusCloudCoverage.DEFAULT_PERCENT,
    val dataset: CopernicusDataset = CopernicusDataset.SENTINEL_2,
    onLoadingChanged: ((Boolean) -> Unit)? = null,
    val onBlackTile: ((String) -> Unit)? = null
) : XYTileSource(
    dataset.title,
    0,
    18,
    256,
    ".jpg",
    arrayOf(PROCESS_API_URL)
) {
    internal val loadingState = CopernicusTileLoadingState { onLoadingChanged?.invoke(it) }

    init {
        CopernicusCloudCoverage.requireValid(maxCloudCoveragePercent)
    }

    override fun getTileURLString(pTileIndex: Long): String = ""

    companion object {
        const val INITIAL_IMAGE_DATE = "2026-09-27"
        const val PROCESS_API_URL = "https://sh.dataspace.copernicus.eu/process/v1"
    }
}
