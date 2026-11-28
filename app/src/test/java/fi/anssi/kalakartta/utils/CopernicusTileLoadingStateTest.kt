package fi.anssi.kalakartta.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class CopernicusTileLoadingStateTest {
    @Test
    fun loadingEndsOnlyAfterAllParallelImageGroupsHaveFinished() {
        val events = Collections.synchronizedList(mutableListOf<Boolean>())
        val state = CopernicusTileLoadingState { events += it }
        val firstStarted = CountDownLatch(1)
        val secondStarted = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        val releaseSecond = CountDownLatch(1)
        val workers = Executors.newFixedThreadPool(2)
        try {
            val first = workers.submit {
                state.track {
                    firstStarted.countDown()
                    assertTrue(releaseFirst.await(5, TimeUnit.SECONDS))
                }
            }
            assertTrue(firstStarted.await(5, TimeUnit.SECONDS))
            val second = workers.submit {
                state.track {
                    secondStarted.countDown()
                    assertTrue(releaseSecond.await(5, TimeUnit.SECONDS))
                }
            }
            assertTrue(secondStarted.await(5, TimeUnit.SECONDS))
            releaseFirst.countDown()
            first.get(5, TimeUnit.SECONDS)
            assertEquals(listOf(true), events.toList())
            releaseSecond.countDown()
            second.get(5, TimeUnit.SECONDS)
            assertEquals(listOf(true, false), events.toList())
        } finally {
            releaseFirst.countDown()
            releaseSecond.countDown()
            workers.shutdownNow()
        }
    }

    @Test
    fun failedDownloadStopsLoadingAndTheNextRequestCanStartAgain() {
        val events = mutableListOf<Boolean>()
        val state = CopernicusTileLoadingState { events += it }
        assertTrue(runCatching { state.track { error("Download failed") } }.isFailure)
        assertEquals(listOf(true, false), events)
        assertEquals("image", state.track { "image" })
        assertEquals(listOf(true, false, true, false), events)
    }
}
