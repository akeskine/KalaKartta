package fi.anssi.kalakartta.utils

/** SYKE Jaanpaksuus.Lippu_Id; water level is measured from the BOTTOM of the ice. */
enum class IceMeasurement(val flag: Int, val label: String, val color: Int, val centimeters: Boolean = true) {
    TOTAL(41, "Jään kokonaispaksuus", 0xff1976d2.toInt()),
    STEEL(113, "Teräsjää", 0xff00838f.toInt()),
    SNOW(37, "Lumi", 0xff81c784.toInt()),
    SNOW_ICE(112, "Kohvajää", 0xffef6c00.toInt()),
    WATER_LAYER(114, "Jään sisäiset vesikerrokset", 0xff795548.toInt()),
    WATER_LEVEL(38, "Vedenpinta jään alapinnasta", 0xff8e24aa.toInt()),
    SNOW_ICE_AND_WATER(40, "Kohva + vesikerrokset", 0xffd81b60.toInt()),
    STAKE(39, "Kohvasauvalukema", 0xff827717.toInt()),
    WEAK(43, "Heikko jää (merkki)", 0xffc62828.toInt(), false);

    companion object {
        fun fromFlag(flag: Int): IceMeasurement? = entries.firstOrNull { it.flag == flag }
    }
}

/** One observation date. A missing key means not measured, a zero means a measured zero. */
data class IceObservation(val time: Long, val values: Map<IceMeasurement, Int>)
data class IceObservationPage(val observations: List<IceObservation>, val hasMore: Boolean)

data class IceSegment(val first: IceObservation, val last: IceObservation, val missing: Boolean)

object IceObservationSeries {
    private const val DAY = 86_400_000L

    fun segments(observations: List<IceObservation>, measurement: IceMeasurement): List<IceSegment> {
        val dates = observations.sortedBy { it.time }
        val measured = dates.withIndex().filter { it.value.values[measurement]?.let { value -> value >= 0 } == true }
        return measured.zipWithNext().mapNotNull { (a, b) ->
            val gap = b.value.time - a.value.time
            // Never interpolate through the summer or across long interruptions.
            if (gap > 45 * DAY) null else IceSegment(a.value, b.value, b.index > a.index + 1 || gap > 20 * DAY)
        }
    }
}
