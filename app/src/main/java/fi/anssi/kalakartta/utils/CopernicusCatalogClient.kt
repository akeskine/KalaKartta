package fi.anssi.kalakartta.utils

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object CopernicusCloudCoverage {
    const val DEFAULT_PERCENT = 20
    const val MIN_PERCENT = 0
    const val MAX_PERCENT = 100

    fun normalize(percent: Int): Int = percent.coerceIn(MIN_PERCENT, MAX_PERCENT)

    fun requireValid(percent: Int) {
        require(percent in MIN_PERCENT..MAX_PERCENT) { "Cloud coverage must be between 0 and 100" }
    }
}

class CopernicusCatalogClient(
    private val connectionFactory: CopernicusHttpConnectionFactory = CopernicusHttpConnectionFactory {
        it.openConnection() as HttpURLConnection
    }
) {
    fun findLatestSceneDate(
        tileId: String,
        targetDate: String,
        maxCloudCoveragePercent: Int = CopernicusCloudCoverage.DEFAULT_PERCENT,
        dataset: CopernicusDataset = CopernicusDataset.SENTINEL_2
    ): String? {
        val connection = connectionFactory.open(buildUrl(tileId, targetDate, maxCloudCoveragePercent, dataset))
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECTION_TIMEOUT_MILLIS
            connection.readTimeout = CONNECTION_TIMEOUT_MILLIS
            connection.useCaches = false
            connection.setRequestProperty("Accept", "application/json")

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) throw IOException("Copernicus catalog returned HTTP $responseCode")
            val response = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            val products = JSONObject(response).optJSONArray("value") ?: return null
            if (products.length() == 0) return null

            val contentDate = products.getJSONObject(0).optJSONObject("ContentDate") ?: return null
            val start = contentDate.optString("Start").takeIf { it.isNotBlank() } ?: return null
            val sceneDate = start.substringBefore('T')
            validateDate(sceneDate)
            return sceneDate.takeIf { it <= targetDate }
        } finally {
            connection.disconnect()
        }
    }

    fun buildUrl(
        tileId: String,
        targetDate: String,
        maxCloudCoveragePercent: Int = CopernicusCloudCoverage.DEFAULT_PERCENT,
        dataset: CopernicusDataset = CopernicusDataset.SENTINEL_2
    ): URL {
        val filter = collectionFilter(tileId, maxCloudCoveragePercent, dataset) +
                " and ContentDate/Start lt ${followingDate(targetDate)}"
        val query = listOf(
            "\$filter=${encode(filter)}",
            "\$orderby=${encode("ContentDate/Start desc")}",
            "\$top=1",
            "\$select=${encode("Name,ContentDate")}"
        ).joinToString("&")
        return URL("$CATALOG_ENDPOINT?$query")
    }

    /** Fetch acquisition dates only, without downloading or processing imagery. Month is zero-based. */
    fun findSceneDates(
        tileId: String,
        year: Int,
        month: Int,
        maxCloudCoveragePercent: Int = CopernicusCloudCoverage.DEFAULT_PERCENT,
        dataset: CopernicusDataset = CopernicusDataset.SENTINEL_2
    ): Set<String> {
        val monthStart = monthStart(year, month)
        val monthEnd = nextMonthStart(year, month)
        val dates = sortedSetOf<String>()
        var skip = 0
        while (true) {
            val products = readProducts(buildMonthUrl(tileId, year, month, maxCloudCoveragePercent, dataset, skip))
            for (index in 0 until products.length()) {
                val start = products.getJSONObject(index).getJSONObject("ContentDate").getString("Start")
                val date = start.substringBefore('T')
                validateDate(date)
                if (date >= monthStart && date < monthEnd) dates += date
            }
            if (products.length() < MONTH_PAGE_SIZE) return dates
            skip += MONTH_PAGE_SIZE
        }
    }

    fun buildMonthUrl(
        tileId: String,
        year: Int,
        month: Int,
        maxCloudCoveragePercent: Int = CopernicusCloudCoverage.DEFAULT_PERCENT,
        dataset: CopernicusDataset = CopernicusDataset.SENTINEL_2,
        skip: Int = 0
    ): URL {
        require(skip >= 0)
        val start = monthStart(year, month)
        val end = nextMonthStart(year, month)
        val filter = collectionFilter(tileId, maxCloudCoveragePercent, dataset) +
                " and ContentDate/Start ge ${start}T00:00:00.000Z" +
                " and ContentDate/Start lt ${end}T00:00:00.000Z"
        val query = listOf(
            "\$filter=${encode(filter)}",
            "\$orderby=${encode("ContentDate/Start asc")}",
            "\$top=$MONTH_PAGE_SIZE",
            "\$skip=$skip",
            "\$select=ContentDate"
        ).joinToString("&")
        return URL("$CATALOG_ENDPOINT?$query")
    }

    private fun readProducts(url: URL): JSONArray {
        val connection = connectionFactory.open(url)
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECTION_TIMEOUT_MILLIS
            connection.readTimeout = CONNECTION_TIMEOUT_MILLIS
            connection.useCaches = false
            connection.setRequestProperty("Accept", "application/json")
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("Copernicus catalog returned HTTP $code")
            val response = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            return JSONObject(response).optJSONArray("value")
                ?: throw IOException("Copernicus catalog returned no product list")
        } finally {
            connection.disconnect()
        }
    }

    private fun monthStart(year: Int, month: Int): String {
        require(year in 1900..9998 && month in Calendar.JANUARY..Calendar.DECEMBER)
        return String.format(Locale.US, "%04d-%02d-01", year, month + 1)
    }

    private fun nextMonthStart(year: Int, month: Int): String {
        monthStart(year, month)
        return if (month == Calendar.DECEMBER) String.format(Locale.US, "%04d-01-01", year + 1)
        else monthStart(year, month + 1)
    }

    private fun collectionFilter(
        tileId: String,
        maxCloudCoveragePercent: Int,
        dataset: CopernicusDataset
    ): String {
        if (dataset == CopernicusDataset.SENTINEL_2) require(tileId.matches(MGRS_TILE_ID_PATTERN)) { "Invalid Sentinel MGRS tileId" }
        CopernicusCloudCoverage.requireValid(maxCloudCoveragePercent)
        return if (dataset == CopernicusDataset.SENTINEL_1) {
            "Collection/Name eq 'SENTINEL-1'" +
                " and contains(Name,'_IW_GRDH_1SDV_')" +
                " and OData.CSC.Intersects(area=geography'SRID=4326;${CopernicusRadarLocation.point(tileId)}')"
        } else "Collection/Name eq 'SENTINEL-2'" +
                " and Attributes/OData.CSC.StringAttribute/any(att:att/Name eq 'productType'" +
                " and att/OData.CSC.StringAttribute/Value eq 'S2MSI2A')" +
                " and Attributes/OData.CSC.StringAttribute/any(att:att/Name eq 'tileId'" +
                " and att/OData.CSC.StringAttribute/Value eq '$tileId')" +
                " and Attributes/OData.CSC.DoubleAttribute/any(att:att/Name eq 'cloudCover'" +
                " and att/OData.CSC.DoubleAttribute/Value le $maxCloudCoveragePercent)"
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    private fun followingDate(value: String): String {
        val formatter = SimpleDateFormat(DATE_FORMAT, Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val parsed = formatter.parse(value) ?: throw IllegalArgumentException("Invalid target date")
        require(formatter.format(parsed) == value) { "Invalid target date" }
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            time = parsed
            add(Calendar.DAY_OF_MONTH, 1)
        }
        return "${formatter.format(calendar.time)}T00:00:00.000Z"
    }

    private fun validateDate(value: String) {
        val formatter = SimpleDateFormat(DATE_FORMAT, Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val parsed = formatter.parse(value) ?: throw IOException("Catalog returned an invalid scene date")
        if (formatter.format(parsed) != value) throw IOException("Catalog returned an invalid scene date")
    }

    companion object {
        const val CATALOG_ENDPOINT = "https://catalogue.dataspace.copernicus.eu/odata/v1/Products"
        const val FILTER_VERSION = "sentinel2-l2a-cloud-v3"
        private const val CONNECTION_TIMEOUT_MILLIS = 20_000
        private const val MONTH_PAGE_SIZE = 1000
        private const val DATE_FORMAT = "yyyy-MM-dd"
        private val MGRS_TILE_ID_PATTERN = Regex("(?:[1-9]|[1-5][0-9]|60)[C-HJ-NP-X][A-HJ-NP-Z]{2}")
    }
}
