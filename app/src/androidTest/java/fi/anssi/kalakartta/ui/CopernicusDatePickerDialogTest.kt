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
            waitUntil {
                val month = dialog.findViewById<Spinner>(R.id.copernicusCalendarMonth)!!.selectedView as? TextView
                val year = dialog.findViewById<Spinner>(R.id.copernicusCalendarYear)!!.selectedView as? TextView
                month?.width?.let { it > 0 } == true && year?.width?.let { it > 0 } == true
            }
            onMain {
                for (id in listOf(R.id.copernicusCalendarMonth, R.id.copernicusCalendarYear)) {
                    val spinner = dialog.findViewById<Spinner>(id)!!
                    val label = spinner.selectedView as TextView
                    assertEquals(spinner.selectedItem.toString(), label.text.toString())
                    val availableWidth = label.width - label.compoundPaddingLeft - label.compoundPaddingRight
                    assertTrue("Calendar selector text must fit without clipping",
                        label.paint.measureText(label.text.toString()) <= availableWidth)
                }
                val months = dialog.findViewById<Spinner>(R.id.copernicusCalendarMonth)!!
                val locale = java.util.Locale.getDefault()
                val monthNames = (0..11).map { index ->
                    java.text.SimpleDateFormat("LLLL", locale).format(java.util.Calendar.getInstance().apply {
                        set(2026, index, 1)
                    }.time).lowercase(locale)
                }
                for (index in 0 until months.count) {
                    assertEquals(monthNames[index], months.getItemAtPosition(index).toString())
                }
                val title = dialog.findViewById<TextView>(androidx.appcompat.R.id.alertTitle)!!
                val legend = dialog.findViewById<TextView>(R.id.copernicusCalendarLegend)!!
                val titlePosition = IntArray(2).also { title.getLocationInWindow(it) }
                val legendPosition = IntArray(2).also { legend.getLocationInWindow(it) }
                assertEquals(titlePosition[0] + title.compoundPaddingLeft, legendPosition[0] + legend.compoundPaddingLeft)
                assertEquals(View.VISIBLE, dialog.findViewById<View>(R.id.copernicusCalendarLoading)!!.visibility)
                assertFalse(hasImage(dialog, "2026-11-26"))
            }
            response.complete(setOf("2026-11-05", "2026-11-26"))
            waitUntil { hasImage(dialog, "2026-11-26") &&
                day(dialog, "2026-11-26").findViewById<View>(R.id.sessionIndicator).width > 0 }
            onMain {
                val marker = day(dialog, "2026-11-26").findViewById<View>(R.id.sessionIndicator)
                val markerSize = dialog.context.resources.getDimensionPixelSize(R.dimen.calendar_day_indicator_size)
                assertEquals(markerSize, marker.width)
                assertEquals(markerSize, marker.height)
                assertTrue(hasImage(dialog, "2026-11-05"))
                assertFalse(hasImage(dialog, "2026-11-06"))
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
            waitUntil { hasImage(dialog, "2026-12-02") }
            november.complete(setOf("2026-11-26"))
            onMain {
                assertTrue(hasImage(dialog, "2026-12-02"))
                dialog.findViewById<Spinner>(R.id.copernicusCalendarMonth)!!.setSelection(10)
            }
            waitUntil { requests.count { it == 2026 to 10 } == 2 && hasImage(dialog, "2026-11-26") }
            onMain { dialog.findViewById<Spinner>(R.id.copernicusCalendarMonth)!!.setSelection(11) }
            waitUntil { hasImage(dialog, "2026-12-02") }
            onMain { assertEquals(1, requests.count { it == 2026 to 11 }) }
            onMain { dialog.findViewById<Spinner>(R.id.copernicusCalendarMonth)!!.setSelection(0) }
            waitUntil { hasImage(dialog, "2026-01-03") }
            onMain {
                val previousButtons = ArrayList<View>()
                dialog.window!!.decorView.findViewsWithText(previousButtons,
                    dialog.context.getString(R.string.copernicus_previous_month), View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION)
                previousButtons.single().performClick()
            }
            waitUntil { hasImage(dialog, "2025-12-03") }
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
                assertEquals(View.GONE, dialog.findViewById<TextView>(R.id.copernicusCalendarStatus)!!.visibility)
                day(dialog, "2026-11-04").performClick()
                assertEquals("2026-11-04", result())
            }
        }
    }

    private fun day(dialog: AlertDialog, date: String): View =
        requireNotNull(dialog.findViewById<GridLayout>(R.id.copernicusCalendarGrid)).findViewWithTag(date)

    private fun hasImage(dialog: AlertDialog, date: String): Boolean =
        day(dialog, date).findViewById<View>(R.id.sessionIndicator).visibility == View.VISIBLE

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
