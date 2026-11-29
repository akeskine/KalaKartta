package fi.anssi.kalakartta.ui

import fi.anssi.kalakartta.data.FishCatch
import fi.anssi.kalakartta.data.FishDiaryPage
import fi.anssi.kalakartta.data.FishSpecies
import fi.anssi.kalakartta.data.FishingSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class DiaryPageGeneratorTest {
    @Test
    fun severalSessionsOnOneDayProduceOneMissingDay() {
        val sessions = listOf(
            session("2026-11-27T06:00:00Z", "2026-11-27T09:00:00Z"),
            session("2026-11-27T12:00:00Z", "2026-11-27T14:00:00Z")
        )

        assertEquals(listOf(time("2026-11-26T22:00:00Z")), missingDays(sessions))
    }

    @Test
    fun overnightSessionProducesTwoDaysInHelsinkiTime() {
        val sessions = listOf(session("2026-11-27T20:00:00Z", "2026-11-28T04:00:00Z"))

        assertEquals(listOf(time("2026-11-26T22:00:00Z"), time("2026-11-27T22:00:00Z")), missingDays(sessions))
    }

    @Test
    fun existingSingleAndMultiDayPagesCoverTheirWholeDays() {
        val sessions = listOf(session("2026-11-25T10:00:00Z", "2026-11-29T10:00:00Z"))
        val pages = listOf(
            page("2026-11-25T10:00:00Z", "2026-11-27T11:00:00Z"),
            page("2026-11-28T12:00:00Z")
        )

        assertEquals(listOf(time("2026-11-28T22:00:00Z")), missingDays(sessions, pages))
    }

    @Test
    fun partiallyCoveredOvernightSessionStillGeneratesTheMissingDay() {
        val sessions = listOf(session("2026-11-27T20:00:00Z", "2026-11-28T04:00:00Z"))

        assertEquals(listOf(time("2026-11-27T22:00:00Z")), missingDays(sessions, listOf(page("2026-11-27T10:00:00Z"))))
    }

    @Test
    fun generatingAgainFindsNoMissingDays() {
        val sessions = listOf(session("2026-11-27T20:00:00Z", "2026-11-28T04:00:00Z"))
        val generated = missingDays(sessions).map { DiaryPageGenerator.createPage(it, emptyList(), sessions, emptyMap()) }

        assertTrue(missingDays(sessions, generated).isEmpty())
        assertTrue(missingDays(emptyList()).isEmpty())
    }

    @Test
    fun unfinishedSessionStopsAtToday() {
        val sessions = listOf(FishingSession(startedAt = time("2026-11-27T20:00:00Z")))

        assertEquals(
            listOf(time("2026-11-26T22:00:00Z"), time("2026-11-27T22:00:00Z")),
            DiaryPageGenerator.missingDays(sessions, emptyList(), now = time("2026-11-28T10:00:00Z"))
        )
    }

    @Test
    fun springClockChangeKeepsLocalMidnights() {
        val sessions = listOf(session("2026-03-28T18:00:00Z", "2026-03-30T08:00:00Z"))

        assertEquals(
            listOf(time("2026-03-27T22:00:00Z"), time("2026-03-28T22:00:00Z"), time("2026-03-29T21:00:00Z")),
            missingDays(sessions)
        )
    }

    @Test
    fun autumnClockChangeKeepsLocalMidnights() {
        val sessions = listOf(session("2026-10-24T18:00:00Z", "2026-10-26T08:00:00Z"))

        assertEquals(
            listOf(time("2026-10-23T21:00:00Z"), time("2026-10-24T21:00:00Z"), time("2026-10-25T22:00:00Z")),
            missingDays(sessions)
        )
    }

    @Test
    fun uncoveredFishPointsProduceSortedDistinctLocalDaysIncludingNonCatchEvents() {
        val points = listOf(
            point("2026-11-28T22:00:00Z"),
            point("2026-11-27T21:59:59Z"),
            point("2026-11-27T22:00:00Z").copy(eventType = FishCatch.LOST_FISH),
            point("2026-11-28T10:00:00Z")
        )

        assertEquals(
            listOf(time("2026-11-26T22:00:00Z"), time("2026-11-27T22:00:00Z"), time("2026-11-28T22:00:00Z")),
            DiaryPageGenerator.missingCatchDays(points, emptyList())
        )
    }

    @Test
    fun existingPagesCoverFishPointsThroughTheEndOfTheirLastDay() {
        val points = listOf(
            point("2026-11-25T22:00:00Z"), point("2026-11-27T21:59:59Z"),
            point("2026-11-27T22:00:00Z"), point("2026-11-28T21:59:59Z"),
            point("2026-11-28T22:00:00Z")
        )
        val pages = listOf(page("2026-11-26T12:00:00Z", "2026-11-27T08:00:00Z"), page("2026-11-28T10:00:00Z"))

        assertEquals(listOf(time("2026-11-28T22:00:00Z")), DiaryPageGenerator.missingCatchDays(points, pages))
    }

    @Test
    fun undatedPointsAndNonFishMarkersDoNotProduceDiaryDays() {
        val point = point("2026-11-27T10:00:00Z")
        val points = listOf(
            point.copy(species = "UNKNOWN"), point.copy(caughtAt = null),
            point.copy(caughtAt = 0L), point.copy(caughtAt = -1L)
        )

        assertTrue(DiaryPageGenerator.missingCatchDays(points, emptyList()).isEmpty())
    }

    @Test
    fun uncoveredCatchDaysFollowHelsinkiClockChanges() {
        val points = listOf(
            point("2026-03-28T22:00:00Z"), point("2026-03-29T21:00:00Z"),
            point("2026-10-24T21:00:00Z"), point("2026-10-25T22:00:00Z")
        )

        assertEquals(points.map { it.caughtAt }, DiaryPageGenerator.missingCatchDays(points, emptyList()))
    }

    @Test
    fun generatedPageUsesAllFishPointMethodsAndExistingSummaryFormats() {
        val day = time("2026-11-26T22:00:00Z")
        val sessions = listOf(
            session("2026-11-27T06:00:00Z", "2026-11-27T09:00:00Z").copy(notes = "Aamureissu"),
            session("2026-11-27T12:00:00Z", "2026-11-27T14:00:00Z")
        )
        fun point(method: String, species: String = "PERCH", event: String? = null) = FishCatch(
            species = species, method = method, eventType = event,
            latitude = 0.0, longitude = 0.0, caughtAt = day + 1000, weight = 250
        )
        val points = listOf(
            point(" Pilkintä "), point("Pilkintä", event = FishCatch.CAUGHT_FISH),
            point("Heittokalastus", event = FishCatch.LOST_FISH),
            point(" "), point("Ohitettava", species = "UNKNOWN")
        )
        val species = mapOf("PERCH" to FishSpecies("PERCH", "Ahven"))

        val generated = DiaryPageGenerator.createPage(day, points, sessions, species)

        assertEquals(day, generated.startDate)
        assertNull(generated.endDate)
        assertEquals("Tuntematon", generated.location)
        assertEquals("Heittokalastus, Pilkintä", generated.fishingMethod)
        assertEquals("Ahven 3 kpl (250g, 250g, 250g)", generated.catch)
        assertEquals(FishingSessionSummaryFormatter.format(sessions), generated.story)
    }

    @Test
    fun fishlessSessionStillProducesADiaryPage() {
        val sessions = listOf(session("2026-11-27T06:00:00Z", "2026-11-27T09:00:00Z"))
        val generated = DiaryPageGenerator.createPage(missingDays(sessions).single(), emptyList(), sessions, emptyMap())

        assertEquals("", generated.fishingMethod)
        assertEquals("Ei saaliita tältä ajalta.", generated.catch)
        assertEquals(FishingSessionSummaryFormatter.format(sessions), generated.story)
    }

    private fun missingDays(sessions: List<FishingSession>, pages: List<FishDiaryPage> = emptyList()) =
        DiaryPageGenerator.missingDays(sessions, pages, now = time("2026-11-29T12:00:00Z"))

    private fun session(start: String, end: String) = FishingSession(startedAt = time(start), endedAt = time(end))

    private fun point(at: String) = FishCatch(
        species = "PERCH", latitude = 0.0, longitude = 0.0, caughtAt = time(at)
    )

    private fun page(start: String, end: String? = null) = FishDiaryPage(
        startDate = time(start), endDate = end?.let(::time), location = "Puula", fishingMethod = "", catch = "", story = ""
    )

    private fun time(value: String) = Instant.parse(value).toEpochMilli()
}
