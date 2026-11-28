package fi.anssi.kalakartta.ui

import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.anssi.kalakartta.MainActivity
import fi.anssi.kalakartta.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class CopernicusImageStatusTest {
    @Test
    fun loadingReplacesDateWithoutChangingTheShapeAndSettingsRemainAccessible() {
        withStatus { container, status, clicks ->
            onMain { status.show("2026-11-26", loading = false) }
            waitForUi(50)
            var width = 0
            var height = 0
            onMain {
                width = container.width
                height = container.height
                assertTrue(width > height && height > 0)
                status.show("2026-11-26", loading = true)
            }
            waitForUi(50)
            onMain {
                assertEquals(width, container.width)
                assertEquals(height, container.height)
                assertEquals(View.INVISIBLE, container.findViewById<TextView>(R.id.copernicusDateText).visibility)
                val progress = container.findViewById<ProgressBar>(R.id.copernicusImageLoading)
                assertTrue(progress.isShown && progress.isIndeterminate)
                assertEquals(container.context.getString(R.string.copernicus_image_loading), container.contentDescription)
                container.performClick()
                assertEquals(1, clicks())
                status.show("2026-11-26", loading = false)
            }
            waitForUi(400)
            onMain {
                assertEquals(View.GONE, container.findViewById<View>(R.id.copernicusImageLoading).visibility)
                assertEquals(View.VISIBLE, container.findViewById<View>(R.id.copernicusDateText).visibility)
                assertEquals(container.context.getString(R.string.copernicus_image_date, "26.11.2026"),
                    container.findViewById<TextView>(R.id.copernicusDateText).text)
            }
        }
    }

    @Test
    fun aNewLoadOrLeavingTheSatelliteMapCancelsThePendingDateTransition() {
        withStatus { container, status, _ ->
            onMain {
                status.show("2026-11-26", loading = true)
                status.show("2026-11-26", loading = false)
                status.show("2026-11-25", loading = true)
            }
            waitForUi(400)
            onMain {
                assertEquals(View.VISIBLE, container.findViewById<View>(R.id.copernicusImageLoading).visibility)
                status.show("2026-11-25", loading = false)
                status.hide()
            }
            waitForUi(400)
            onMain {
                assertEquals(View.GONE, container.visibility)
                assertEquals(View.GONE, container.findViewById<View>(R.id.copernicusImageLoading).visibility)
                status.show("2026-11-24", loading = false)
                assertEquals(View.VISIBLE, container.findViewById<View>(R.id.copernicusDateText).visibility)
            }
        }
    }

    private fun withStatus(check: (View, CopernicusImageStatus, () -> Int) -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var container: View
            lateinit var status: CopernicusImageStatus
            var clicks = 0
            scenario.onActivity { activity ->
                container = activity.layoutInflater.inflate(R.layout.view_copernicus_image_status, null)
                activity.addContentView(container, FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER
                ))
                status = CopernicusImageStatus(container) { clicks++ }
            }
            try {
                check(container, status) { clicks }
            } finally {
                onMain {
                    status.hide()
                    (container.parent as ViewGroup).removeView(container)
                }
            }
        }
    }

    private fun onMain(block: () -> Unit) =
        InstrumentationRegistry.getInstrumentation().runOnMainSync(block)

    private fun waitForUi(delayMillis: Long) {
        val done = CountDownLatch(1)
        Handler(Looper.getMainLooper()).postDelayed({ done.countDown() }, delayMillis)
        assertTrue(done.await(5, TimeUnit.SECONDS))
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }
}
