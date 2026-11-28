package fi.anssi.kalakartta.utils

import java.util.Calendar
import java.util.TimeZone

internal data class IceStationRecency(val checkedAt: Long, val latestObservations: Map<Int, Long>) {
    fun isFresh(now: Long): Boolean = now >= checkedAt && now - checkedAt < 86_400_000L

    fun stationIds(now: Long): Set<Int> {
        val cutoff = cutoff(now)
        return latestObservations.filterValues { it > cutoff && it <= now }.keys
    }

    companion object {
        fun cutoff(now: Long): Long = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = now
            add(Calendar.YEAR, -2)
        }.timeInMillis
    }
}
