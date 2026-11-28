package fi.anssi.kalakartta.ui

import android.graphics.Rect
import android.content.res.Configuration
import android.os.SystemClock
import android.view.View
import android.view.ContextThemeWrapper
import android.widget.GridLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.anssi.kalakartta.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Calendar
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class CalendarMonthYearNavigationTest {
    @Test
    fun allFullMonthNamesAndYearsFitInNarrowSelectorsAndLargerText() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale("fi", "FI"))
            instrumentation.runOnMainSync {
                for (fontScale in listOf(1f, 1.3f)) {
                    val base = instrumentation.targetContext
                    val configuration = Configuration(base.resources.configuration).apply { this.fontScale = fontScale }
                    val context = ContextThemeWrapper(base.createConfigurationContext(configuration), R.style.Theme_KalaKartta)
                    val selector = MonthYearSelector(context, 1990..2030, 2026, Calendar.JANUARY)
                    val names = listOf("tammikuu", "helmikuu", "maaliskuu", "huhtikuu", "toukokuu", "kesäkuu",
                        "heinäkuu", "elokuu", "syyskuu", "lokakuu", "marraskuu", "joulukuu")
                    for (widthDp in listOf(240, 280, 320)) {
                        val width = (widthDp * context.resources.displayMetrics.density).toInt()
                        for (month in 0..11) {
                            selector.setMonth(2026, month)
                            repeat(2) {
                                selector.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                                selector.layout(0, 0, width, selector.measuredHeight)
                            }
                            assertEquals(names[month], (selector.monthSpinner.selectedView as TextView).text.toString())
                            assertTrue(selector.monthSpinner.width > selector.yearSpinner.width)
                            for (spinner in listOf(selector.monthSpinner, selector.yearSpinner)) {
                                val label = spinner.selectedView as TextView
                                assertTrue("${label.text} must fit at ${widthDp}dp with font scale $fontScale; " +
                                    "text=${label.paint.measureText(label.text.toString())}, " +
                                    "width=${label.width - label.compoundPaddingLeft - label.compoundPaddingRight}, " +
                                    "size=${label.textSize}",
                                    label.paint.measureText(label.text.toString()) <=
                                        label.width - label.compoundPaddingLeft - label.compoundPaddingRight)
                            }
                        }
                    }
                }
            }
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun diaryShowsSelectorsAboveTheCalendarAndChangesMonthImmediately() =
        verifyCalendar(DiaryActivity::class.java)

    @Test
    fun sessionsShowSelectorsAboveTheCalendarAndChangesMonthImmediately() =
        verifyCalendar(FishingSessionActivity::class.java)

    private fun <T : AppCompatActivity> verifyCalendar(activityClass: Class<T>) {
        ActivityScenario.launch(activityClass).use { scenario ->
            waitUntil(scenario) { activity ->
                activity.findViewById<Spinner>(R.id.monthYearMonthSpinner)?.selectedView?.width?.let { it > 0 } == true &&
                    days(activity).isNotEmpty()
            }
            scenario.onActivity { activity ->
                val navigation = activity.findViewById<View>(R.id.calendarNavigation)
                assertTrue("Month/year controls must be visible directly on the activity",
                    navigation.isShown && navigation.getGlobalVisibleRect(Rect()))
                for (id in listOf(R.id.monthYearMonthSpinner, R.id.monthYearYearSpinner)) {
                    val spinner = activity.findViewById<Spinner>(id)
                    val label = spinner.selectedView as TextView
                    assertTrue(spinner.isShown)
                    assertEquals(spinner.selectedItem.toString(), label.text.toString())
                    assertTrue(label.paint.measureText(label.text.toString()) <=
                        label.width - label.compoundPaddingLeft - label.compoundPaddingRight)
                }
                activity.findViewById<Spinner>(R.id.monthYearYearSpinner).setSelection(2025 - 1)
                activity.findViewById<Spinner>(R.id.monthYearMonthSpinner).setSelection(Calendar.FEBRUARY)
            }
            waitUntil(scenario) { activity ->
                val selector = activity.findViewById<Spinner>(R.id.monthYearMonthSpinner).parent as MonthYearSelector
                selector.year == 2025 && selector.month == Calendar.FEBRUARY && days(activity).size == 28
            }
            scenario.onActivity { activity ->
                val selector = activity.findViewById<Spinner>(R.id.monthYearMonthSpinner).parent as MonthYearSelector
                selector.nextButton.performClick()
            }
            waitUntil(scenario) { activity ->
                val selector = activity.findViewById<Spinner>(R.id.monthYearMonthSpinner).parent as MonthYearSelector
                selector.month == Calendar.MARCH && days(activity).size == 31
            }
            scenario.onActivity { activity ->
                val selector = activity.findViewById<Spinner>(R.id.monthYearMonthSpinner).parent as MonthYearSelector
                selector.previousButton.performClick()
            }
            waitUntil(scenario) { activity -> days(activity).size == 28 }
            scenario.onActivity { activity ->
                days(activity).last().let { (it.parent as View).performClick() }
                val selector = activity.findViewById<Spinner>(R.id.monthYearMonthSpinner).parent as MonthYearSelector
                assertEquals(2025, selector.year)
                assertEquals(Calendar.FEBRUARY, selector.month)
                assertEquals(28, days(activity).size)
            }
        }
    }

    private fun days(activity: AppCompatActivity): List<TextView> {
        val grid = activity.findViewById<GridLayout>(R.id.calendarGrid)
        return (0 until grid.childCount).mapNotNull { grid.getChildAt(it).findViewById(R.id.dayText) }
    }

    private fun <T : AppCompatActivity> waitUntil(scenario: ActivityScenario<T>, condition: (T) -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 5000
        while (SystemClock.uptimeMillis() < deadline) {
            var ready = false
            scenario.onActivity { ready = condition(it) }
            if (ready) return
            SystemClock.sleep(25)
        }
        scenario.onActivity { assertTrue("Calendar did not reach the expected state", condition(it)) }
    }
}
