package fi.anssi.kalakartta.ui

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.anssi.kalakartta.data.AppDatabase
import fi.anssi.kalakartta.data.FishCatch
import fi.anssi.kalakartta.data.FishDiaryPage
import fi.anssi.kalakartta.data.FishSpecies
import fi.anssi.kalakartta.data.FishingSession
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@RunWith(AndroidJUnit4::class)
class DiaryPageGenerationTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java
        ).build()
        db.fishSpeciesDao().insert(FishSpecies("PERCH", "Ahven"))
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun generationGroupsSessionsAndSeparatesCatchesAtLocalMidnight() {
        val overnight = FishingSession(
            startedAt = time("2026-11-27 20:00"), endedAt = time("2026-11-28 06:00"), notes = "Yökalastus"
        )
        val morning = FishingSession(startedAt = time("2026-11-28 08:00"), endedAt = time("2026-11-28 10:00"))
        val nextDay = FishingSession(startedAt = time("2026-11-29 00:00"), endedAt = time("2026-11-29 01:00"))
        listOf(overnight, morning, nextDay).forEach { db.fishingSessionDao().insert(it) }
        fun catchAt(at: String, method: String) = FishCatch(
            species = "PERCH", latitude = 0.0, longitude = 0.0, caughtAt = time(at), method = method
        )
        db.fishCatchDao().insert(catchAt("2026-11-27 23:59", "Heittokalastus"))
        db.fishCatchDao().insert(catchAt("2026-11-28 00:00", "Pilkintä"))
        db.fishCatchDao().insert(catchAt("2026-11-28 12:00", "Pilkintä"))
        db.fishCatchDao().insert(catchAt("2026-11-29 00:00", "Uistelu"))

        assertEquals(
            listOf(time("2026-11-27 00:00"), time("2026-11-28 00:00"), time("2026-11-29 00:00")),
            DiaryPageGenerator.generateMissingPages(db)
        )
        val pages = db.fishDiaryPageDao().getAll().sortedBy { it.startDate }
        assertEquals(listOf("Heittokalastus", "Pilkintä", "Uistelu"), pages.map { it.fishingMethod })
        assertEquals(listOf("Ahven 1 kpl", "Ahven 2 kpl", "Ahven 1 kpl"), pages.map { it.catch })
        assertEquals(FishingSessionSummaryFormatter.format(listOf(overnight)), pages[0].story)
        assertEquals(FishingSessionSummaryFormatter.format(listOf(overnight, morning)), pages[1].story)
        pages.forEach {
            assertEquals("Tuntematon", it.location)
            assertNull(it.endDate)
        }
        assertTrue(DiaryPageGenerator.generateMissingPages(db).isEmpty())
        assertEquals(pages, db.fishDiaryPageDao().getAll().sortedBy { it.startDate })
    }

    @Test
    fun generationPreservesExistingMultiDayPageAndFillsOnlyUncoveredDays() {
        db.fishingSessionDao().insert(FishingSession(
            startedAt = time("2026-11-27 20:00"), endedAt = time("2026-11-29 06:00")
        ))
        val original = FishDiaryPage(
            startDate = time("2026-11-27 00:00"), endDate = time("2026-11-28 00:00"),
            location = "Puula", fishingMethod = "Pilkintä", catch = "Oma saalis", story = "Oma kertomus"
        )
        val id = db.fishDiaryPageDao().insert(original)

        assertEquals(listOf(time("2026-11-29 00:00")), DiaryPageGenerator.generateMissingPages(db))
        assertEquals(original.copy(id = id), db.fishDiaryPageDao().getById(id))
        val generated = db.fishDiaryPageDao().getAll().single { it.id != id }
        assertEquals(time("2026-11-29 00:00"), generated.startDate)
        assertNull(generated.endDate)
        assertEquals("Ei saaliita tältä ajalta.", generated.catch)
    }

    @Test
    fun orphanCatchPagesAreOptionalGroupedByDayAndNotGeneratedTwice() {
        db.fishingSessionDao().insert(FishingSession(
            startedAt = time("2026-11-27 08:00"), endedAt = time("2026-11-27 10:00")
        ))
        val original = FishDiaryPage(
            startDate = time("2026-11-24 12:00"), endDate = time("2026-11-25 08:00"),
            location = "Puula", fishingMethod = "", catch = "Oma saalis", story = "Oma kertomus"
        )
        val originalId = db.fishDiaryPageDao().insert(original)
        fun point(at: String, species: String = "PERCH") = FishCatch(
            species = species, latitude = 0.0, longitude = 0.0, caughtAt = time(at), method = "Pilkintä"
        )
        db.fishCatchDao().insertAll(listOf(
            point("2026-11-25 23:59"), point("2026-11-27 09:00"),
            point("2026-11-27 23:59"), point("2026-11-26 00:00"),
            point("2026-11-26 12:00"), point("2026-11-29 08:00"),
            point("2026-11-30 08:00", species = "UNKNOWN"),
            point("2026-11-30 08:00").copy(caughtAt = null)
        ))
        assertEquals(listOf(time("2026-11-27 00:00")), DiaryPageGenerator.generateMissingPages(db))
        val before = db.fishDiaryPageDao().getAll()
        val expectedDays = listOf(time("2026-11-26 00:00"), time("2026-11-29 00:00"))

        assertEquals(expectedDays, DiaryPageGenerator.missingCatchDays(db.fishCatchDao().getAll(), before))
        assertEquals(2, before.size)
        assertEquals(before, db.fishDiaryPageDao().getAll()) // Preview does not create pages.
        assertEquals(expectedDays, DiaryPageGenerator.generateMissingCatchPages(db))
        val pages = db.fishDiaryPageDao().getAll()
        assertEquals(4, pages.size)
        assertEquals(original.copy(id = originalId), db.fishDiaryPageDao().getById(originalId))
        val generated = pages.filter { it.startDate in expectedDays }.sortedBy { it.startDate }
        assertEquals(listOf("Ahven 2 kpl", "Ahven 1 kpl"), generated.map { it.catch })
        assertTrue(generated.all { it.fishingMethod == "Pilkintä" && it.story == "Ei kalastussessioita tältä ajalta." })
        assertTrue(DiaryPageGenerator.missingCatchDays(db.fishCatchDao().getAll(), pages).isEmpty())
        assertTrue(DiaryPageGenerator.generateMissingCatchPages(db).isEmpty())
    }

    private fun time(value: String): Long = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone("Europe/Helsinki")
    }.parse(value)!!.time
}
