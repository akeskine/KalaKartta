package fi.anssi.kalakartta.ui

import fi.anssi.kalakartta.data.FishDiaryPage
import java.util.Calendar
import java.util.TimeZone

internal data class DiaryPageDateRange(val start: Long, val end: Long) {
    companion object {
        fun from(page: FishDiaryPage): DiaryPageDateRange {
            fun startOfDay(timestamp: Long) = Calendar.getInstance(TimeZone.getTimeZone("Europe/Helsinki")).apply {
                timeInMillis = timestamp
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val start = startOfDay(page.startDate).timeInMillis
            val afterLastDay = startOfDay(page.endDate ?: page.startDate).apply {
                add(Calendar.DAY_OF_MONTH, 1)
            }.timeInMillis
            return DiaryPageDateRange(start, afterLastDay - 1)
        }
    }
}
