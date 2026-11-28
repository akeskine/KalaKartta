package fi.anssi.kalakartta.ui

import android.os.SystemClock
import android.view.View
import android.widget.GridLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.anssi.kalakartta.MainActivity
import fi.anssi.kalakartta.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class CopernicusDatePickerDialogTest {
    @Test
    fun metadataMarksAvailableDaysAndSelectingOneReturnsTheExactDate() {
        val response = CompletableDeferred<Set<String>>()
        withCalendar({ _, _ -> response.await() }) { dialog, result ->
            onMain {
                assertEquals(View.VISIBLE, dialog.findViewById<View>(R.id.copernicusCalendarLoading)!!.visibility)
                assertFalse(day(dialog, "2026-11-26").text.contains('●'))
            }
            response.complete(setOf("2026-11-05", "2026-11-26"))
            waitUntil { day(dialog, "2026-11-26").text.contains('●') }
            onMain {
                assertTrue(day(dialog, "2026-11-05").text.contains('●'))
                assertFalse(day(dialog, "2026-11-06").text.contains('●'))
                assertEquals(dialog.context.getString(R.string.copernicus_calendar_available_day, "26.11.2026"),
                    day(dialog, "2026-11-26").contentDescription)
                day(dialog, "2026-11-26").performClick()
                assertEquals("2026-11-26", result())
                assertFalse(dialog.isShowing)
            }
        }
    }

    @Test
    fun navigatingMonthsDiscardsLateResponsesAndReusesAlreadyLoadedMonths() {
        val november = CompletableDeferred<Set<String>>()
        val december = CompletableDeferred<Set<String>>()
        val requests = mutableListOf<Pair<Int, Int>>()
        withCalendar({ year, month ->
            requests += year to month
            // Simulate a blocking catalog request which finishes after the user changes month.
            withContext(NonCancellable) {
                when (year to month) {
                    2026 to 10 -> november.await()
                    2026 to 11 -> december.await()
                    else -> setOf(CopernicusDateSettings.format(year, month, 3))
                }
            }
        }) { dialog, _ ->
            onMain { dialog.findViewById<Spinner>(R.id.copernicusCalendarMonth)!!.setSelection(11) }
            waitUntil { requests.contains(2026 to 11) }
            december.complete(setOf("2026-12-02"))
            waitUntil { day(dialog, "2026-12-02").text.contains('●') }
            november.complete(setOf("2026-11-26"))
            onMain {
                assertTrue(day(dialog, "2026-12-02").text.contains('●'))
                dialog.findViewById<Spinner>(R.id.copernicusCalendarMonth)!!.setSelection(10)
            }
            waitUntil { requests.count { it == 2026 to 10 } == 2 && day(dialog, "2026-11-26").text.contains('●') }
            onMain { dialog.findViewById<Spinner>(R.id.copernicusCalendarMonth)!!.setSelection(11) }
            waitUntil { day(dialog, "2026-12-02").text.contains('●') }
            onMain { assertEquals(1, requests.count { it == 2026 to 11 }) }
            onMain { dialog.findViewById<Spinner>(R.id.copernicusCalendarMonth)!!.setSelection(0) }
            waitUntil { day(dialog, "2026-01-03").text.contains('●') }
            onMain {
                val previousButtons = ArrayList<View>()
                dialog.window!!.decorView.findViewsWithText(previousButtons,
                    dialog.context.getString(R.string.copernicus_previous_month), View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION)
                previousButtons.single().performClick()
            }
            waitUntil { day(dialog, "2025-12-03").text.contains('●') }
            onMain {
                assertEquals(2025, dialog.findViewById<Spinner>(R.id.copernicusCalendarYear)!!.selectedItem)
                assertEquals(11, dialog.findViewById<Spinner>(R.id.copernicusCalendarMonth)!!.selectedItemPosition)
            }
        }
    }

    @Test
    fun failedMetadataCanBeRetriedAndAnEmptyMonthStillAllowsAnEarlierImageSearch() {
        var requests = 0
        withCalendar({ _, _ ->
            if (++requests == 1) throw IOException("Offline")
            emptySet()
        }) { dialog, result ->
            waitUntil { dialog.findViewById<View>(R.id.copernicusCalendarRetry)!!.visibility == View.VISIBLE }
            onMain {
                assertEquals(dialog.context.getString(R.string.copernicus_calendar_failed),
                    dialog.findViewById<TextView>(R.id.copernicusCalendarStatus)!!.text)
                dialog.findViewById<View>(R.id.copernicusCalendarRetry)!!.performClick()
            }
            waitUntil { requests == 2 && dialog.findViewById<View>(R.id.copernicusCalendarLoading)!!.visibility == View.INVISIBLE }
            onMain {
                assertEquals(dialog.context.getString(R.string.copernicus_calendar_available_count, 0),
                    dialog.findViewById<TextView>(R.id.copernicusCalendarStatus)!!.text)
                day(dialog, "2026-11-04").performClick()
                assertEquals("2026-11-04", result())
            }
        }
    }

    private fun day(dialog: AlertDialog, date: String): TextView =
        requireNotNull(dialog.findViewById<GridLayout>(R.id.copernicusCalendarGrid)).findViewWithTag(date)

    private fun withCalendar(
        load: suspend (Int, Int) -> Set<String>,
        check: (AlertDialog, () -> String?) -> Unit
    ) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var dialog: AlertDialog
            var selected: String? = null
            var returns = 0
            scenario.onActivity { activity ->
                CopernicusDatePickerDialog(activity, load) { next ->
                    dialog = next
                    next.show()
                }.show("2026-11-26", { selected = it }, { returns++ })
            }
            try {
                check(dialog) { selected }
                onMain { if (selected != null) assertEquals(1, returns) }
            } finally {
                onMain { dialog.dismiss() }
            }
        }
    }

    private fun onMain(block: () -> Unit) =
        InstrumentationRegistry.getInstrumentation().runOnMainSync(block)

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 5000
        while (SystemClock.uptimeMillis() < deadline) {
            var ready = false
            onMain { ready = runCatching(condition).getOrDefault(false) }
            if (ready) return
            SystemClock.sleep(25)
        }
        onMain { assertTrue("Calendar did not reach the expected state", condition()) }
    }
}
