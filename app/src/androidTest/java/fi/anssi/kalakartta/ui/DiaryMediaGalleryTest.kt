package fi.anssi.kalakartta.ui

import android.view.ContextThemeWrapper
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.constraintlayout.helper.widget.Flow
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.anssi.kalakartta.R
import fi.anssi.kalakartta.data.Media
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiaryMediaGalleryTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun wrapsToAvailableWidthAndReflowsWhenWidthChanges() = instrumentation.runOnMainSync {
        val container = newContainer()
        DiaryMediaGallery.render(container.context, container, (1..5).map { media("image/jpeg", "photo$it.jpg") })
        val grid = container.getChildAt(0) as ConstraintLayout
        val tiles = grid.findViewById<Flow>(R.id.mediaThumbnailFlow).referencedIds.map { grid.findViewById<View>(it) }

        for ((widthDp, expectedRowCounts) in listOf(
            212 to listOf(3, 2),
            280 to listOf(4, 1),
            76 to listOf(1, 1, 1, 1, 1)
        )) {
            val width = dp(container, widthDp)
            container.requestLayout()
            container.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            container.layout(0, 0, width, container.measuredHeight)
            val rows = tiles.groupBy { it.top }.values.toList()
            assertEquals("rows at width $widthDp dp", expectedRowCounts, rows.map { it.size })
            rows.forEach { row ->
                assertEquals(grid.paddingLeft, row.first().left)
                row.forEach { assertTrue(it.right <= grid.width - grid.paddingRight) }
                row.zipWithNext().forEach { (left, right) -> assertTrue(right.left > left.right) }
            }
        }
    }

    @Test
    fun showsPhotosBeforeVideosAndKeepsVideoBadgeWithoutPreview() = instrumentation.runOnMainSync {
        val container = newContainer()
        DiaryMediaGallery.render(container.context, container, listOf(
            media("video/mp4", "video.mp4"),
            media("image/jpeg", "photo.jpg")
        ))
        val grid = container.getChildAt(0) as ConstraintLayout
        val tiles = grid.findViewById<Flow>(R.id.mediaThumbnailFlow).referencedIds.map { grid.findViewById<View>(it) }
        assertEquals(container.context.getString(R.string.media_open_photo, "photo.jpg"), tiles[0].contentDescription)
        assertEquals(View.GONE, tiles[0].findViewById<View>(R.id.mediaVideoBadge).visibility)
        assertEquals(container.context.getString(R.string.media_open_video, "video.mp4"), tiles[1].contentDescription)
        assertEquals(View.VISIBLE, tiles[1].findViewById<View>(R.id.mediaVideoBadge).visibility)
        assertNotNull(tiles[1].findViewById<ImageView>(R.id.mediaThumbnail).drawable)
        assertTrue(tiles.all { it.isClickable && it.isFocusable })
    }

    @Test
    fun showsAudioAndOtherFileNamesWithIconsAfterPreviews() = instrumentation.runOnMainSync {
        val container = newContainer()
        DiaryMediaGallery.render(container.context, container, listOf(
            media("application/pdf", "notes.pdf"),
            media("audio/mpeg", "recording.mp3"),
            media("image/jpeg", "photo.jpg")
        ))
        assertTrue(container.getChildAt(0) is ConstraintLayout)
        val files = container.getChildAt(1) as LinearLayout
        assertEquals(2, files.childCount)
        assertEquals("recording.mp3", files.getChildAt(0).findViewById<TextView>(R.id.mediaFileName).text.toString())
        assertEquals("notes.pdf", files.getChildAt(1).findViewById<TextView>(R.id.mediaFileName).text.toString())
        for (index in 0 until files.childCount) {
            val row = files.getChildAt(index)
            val name = row.findViewById<TextView>(R.id.mediaFileName)
            val icon = row.findViewById<ImageView>(R.id.mediaThumbnail)
            assertEquals(View.VISIBLE, name.visibility)
            assertEquals(View.VISIBLE, icon.visibility)
            assertNotNull(icon.drawable)
            assertTrue(name.isClickable && icon.isClickable && row.isClickable)
            assertEquals(View.GONE, row.findViewById<View>(R.id.removeMediaButton).visibility)
        }
    }

    @Test
    fun rerenderingWithNoMediaRemovesPreviousContent() = instrumentation.runOnMainSync {
        val container = newContainer()
        DiaryMediaGallery.render(container.context, container, listOf(media("audio/mpeg", "audio.mp3")))
        assertEquals(1, container.childCount)
        DiaryMediaGallery.render(container.context, container, emptyList())
        assertEquals(0, container.childCount)
    }

    private fun newContainer() = LinearLayout(
        ContextThemeWrapper(instrumentation.targetContext, R.style.Theme_KalaKartta)
    ).apply { orientation = LinearLayout.VERTICAL }

    private fun media(mimeType: String, name: String) = Media(
        mimeType = mimeType,
        originalFileName = name,
        fileName = "missing-gallery-test-$name"
    )

    private fun dp(view: View, value: Int) = (value * view.resources.displayMetrics.density + 0.5f).toInt()
}
