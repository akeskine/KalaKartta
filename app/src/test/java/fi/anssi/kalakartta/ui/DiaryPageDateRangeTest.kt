package fi.anssi.kalakartta.ui

import fi.anssi.kalakartta.data.FishDiaryPage
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class DiaryPageDateRangeTest {
    @Test
    fun singleDayIncludesTheWholeHelsinkiDay() {
        val range = DiaryPageDateRange.from(page("2026-11-27T10:12:34Z"))
        assertEquals(timestamp("2026-11-26T22:00:00Z"), range.start)
        assertEquals(timestamp("2026-11-27T21:59:59.999Z"), range.end)
    }

    @Test
    fun dateRangeIncludesTheLastDayEvenWhenStoredAtMidnight() {
        val range = DiaryPageDateRange.from(page("2026-11-26T22:00:00Z", "2026-11-28T22:00:00Z"))
        assertEquals(timestamp("2026-11-26T22:00:00Z"), range.start)
        assertEquals(timestamp("2026-11-29T21:59:59.999Z"), range.end)
    }

    @Test
    fun identicalStartAndEndDatesStillIncludeTheWholeDay() {
        val range = DiaryPageDateRange.from(page("2026-11-26T22:00:00Z", "2026-11-26T22:00:00Z"))
        assertEquals(24 * 60 * 60 * 1000L, range.end - range.start + 1)
    }

    @Test
    fun springClockChangeIncludesTwentyThreeHours() {
        val range = DiaryPageDateRange.from(page("2026-03-28T22:00:00Z"))
        assertEquals(timestamp("2026-03-28T22:00:00Z"), range.start)
        assertEquals(timestamp("2026-03-29T20:59:59.999Z"), range.end)
        assertEquals(23 * 60 * 60 * 1000L, range.end - range.start + 1)
    }

    @Test
    fun autumnClockChangeIncludesTwentyFiveHours() {
        val range = DiaryPageDateRange.from(page("2026-10-24T21:00:00Z"))
        assertEquals(timestamp("2026-10-24T21:00:00Z"), range.start)
        assertEquals(timestamp("2026-10-25T21:59:59.999Z"), range.end)
        assertEquals(25 * 60 * 60 * 1000L, range.end - range.start + 1)
    }

    private fun page(start: String, end: String? = null) = FishDiaryPage(
        startDate = timestamp(start),
        endDate = end?.let(::timestamp),
        location = "Puula",
        fishingMethod = "",
        catch = "",
        story = ""
    )

    private fun timestamp(value: String) = Instant.parse(value).toEpochMilli()
}
