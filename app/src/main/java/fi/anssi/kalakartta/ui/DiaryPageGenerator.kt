package fi.anssi.kalakartta.ui

import fi.anssi.kalakartta.data.AppDatabase
import fi.anssi.kalakartta.data.FishCatch
import fi.anssi.kalakartta.data.FishDiaryPage
import fi.anssi.kalakartta.data.FishSpecies
import fi.anssi.kalakartta.data.FishingSession
import java.util.Calendar
import java.util.TimeZone
import java.util.TreeSet

internal object DiaryPageGenerator {
    fun missingDays(
        sessions: List<FishingSession>,
        pages: List<FishDiaryPage>,
        now: Long = System.currentTimeMillis()
    ): List<Long> {
        val days = TreeSet<Long>()
        sessions.forEach { session ->
            val day = Calendar.getInstance(TimeZone.getTimeZone("Europe/Helsinki")).apply {
                timeInMillis = session.startedAt
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val end = session.endedAt ?: now
            if (end < session.startedAt) return@forEach
            while (day.timeInMillis <= end) {
                days.add(day.timeInMillis)
                day.add(Calendar.DAY_OF_MONTH, 1)
            }
        }
        pages.forEach { page ->
            val range = DiaryPageDateRange.from(page)
            if (range.start <= range.end) days.subSet(range.start, true, range.end, true).clear()
        }
        return days.toList()
    }

    fun catchText(points: List<FishCatch>, species: Map<String, FishSpecies>): String =
        CatchSummaryFormatter.format(points.filter {
            it.species != "UNKNOWN" && (it.eventType == null || it.eventType == FishCatch.CAUGHT_FISH)
        }, species)

    fun createPage(
        day: Long,
        points: List<FishCatch>,
        sessions: List<FishingSession>,
        species: Map<String, FishSpecies>
    ) = FishDiaryPage(
        startDate = day,
        location = "Tuntematon",
        fishingMethod = points.asSequence()
            .filter { it.species != "UNKNOWN" }
            .map { it.method.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
            .joinToString(", "),
        catch = catchText(points, species),
        story = FishingSessionSummaryFormatter.format(sessions)
    )

    fun generateMissingPages(db: AppDatabase): Int {
        var count = 0
        db.runInTransaction {
            val dao = db.fishDiaryPageDao()
            val days = missingDays(db.fishingSessionDao().getAll(), dao.getAll())
            if (days.isNotEmpty()) {
                val species = db.fishSpeciesDao().getAll().associateBy { it.id }
                days.forEach { day ->
                    val range = DiaryPageDateRange.from(day)
                    val points = db.fishCatchDao().getCatchesInRange(range.start, range.end)
                    val sessions = db.fishingSessionDao().getSessionsInRange(range.start, range.end)
                    dao.insert(createPage(day, points, sessions, species))
                }
                count = days.size
            }
        }
        return count
    }
}
