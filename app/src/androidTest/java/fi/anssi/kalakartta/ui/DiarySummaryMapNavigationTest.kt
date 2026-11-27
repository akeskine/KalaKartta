package fi.anssi.kalakartta.ui

import android.content.Intent
import android.graphics.Rect
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.anssi.kalakartta.MainActivity
import fi.anssi.kalakartta.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiarySummaryMapNavigationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun diaryMapKeepsDiaryInStackAndRequestsReturnOnBack() {
        val intent = SummaryMapNavigator.createIntent(instrumentation.targetContext, 100L, 200L, null, true)
        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertTrue(intent.getBooleanExtra("EXTRA_ZOOM_TO_SUMMARY", false))
        assertTrue(intent.getBooleanExtra(SummaryMapNavigator.EXTRA_RETURN_TO_DIARY, false))
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_REORDER_TO_FRONT != 0)
        assertEquals(0, intent.flags and Intent.FLAG_ACTIVITY_CLEAR_TOP)
        assertEquals(100L, intent.getLongExtra("EXTRA_START_TIME", -1))
        assertEquals(200L, intent.getLongExtra("EXTRA_END_TIME", -1))
        assertFalse(intent.hasExtra("EXTRA_SUMMARY_FISHERMAN"))
    }

    @Test
    fun ordinarySummaryRetainsItsExistingNavigationAndFishermanFilter() {
        val intent = SummaryMapNavigator.createIntent(instrumentation.targetContext, null, null, "Anssi", false)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_CLEAR_TOP != 0)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_SINGLE_TOP != 0)
        assertEquals(0, intent.flags and Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        assertFalse(intent.getBooleanExtra(SummaryMapNavigator.EXTRA_RETURN_TO_DIARY, true))
        assertEquals("Anssi", intent.getStringExtra("EXTRA_SUMMARY_FISHERMAN"))
        assertFalse(intent.hasExtra("EXTRA_START_TIME"))
        assertFalse(intent.hasExtra("EXTRA_END_TIME"))
    }

    @Test
    fun mapAndEditIconsAlignAtTheRightEdge() = instrumentation.runOnMainSync {
        val context = ContextThemeWrapper(instrumentation.targetContext, R.style.Theme_KalaKartta)
        val page = LayoutInflater.from(context).inflate(R.layout.item_diary_page, null) as ViewGroup
        page.findViewById<TextView>(R.id.diaryPageDetails).text = "Päivä: 27.11.2026\nPaikka: Puula"
        for (widthDp in listOf(240, 400, 700)) {
            val width = (widthDp * context.resources.displayMetrics.density).toInt()
            page.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            page.layout(0, 0, width, page.measuredHeight)
            val edit = page.findViewById<View>(R.id.editDiaryPageButton)
            val map = page.findViewById<View>(R.id.diaryPageMapButton)
            fun bounds(view: View) = Rect(0, 0, view.width, view.height).also {
                page.offsetDescendantRectToMyCoords(view, it)
            }
            assertEquals(bounds(edit).right, bounds(map).right)
            assertEquals(edit.width, map.width)
            assertEquals(edit.paddingEnd, map.paddingEnd)
            assertTrue(map.isClickable && map.isFocusable)
        }
    }
}
