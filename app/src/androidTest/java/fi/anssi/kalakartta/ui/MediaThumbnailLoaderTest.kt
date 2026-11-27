package fi.anssi.kalakartta.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class MediaThumbnailLoaderTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder(
        InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
    )

    @Test
    fun respectsAllExifOrientations() {
        // Expected colors at top-left, top-right, bottom-left and bottom-right.
        val expectedCorners = mapOf(
            ExifInterface.ORIENTATION_UNDEFINED to listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW),
            ExifInterface.ORIENTATION_NORMAL to listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW),
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL to listOf(Color.GREEN, Color.RED, Color.YELLOW, Color.BLUE),
            ExifInterface.ORIENTATION_ROTATE_180 to listOf(Color.YELLOW, Color.BLUE, Color.GREEN, Color.RED),
            ExifInterface.ORIENTATION_FLIP_VERTICAL to listOf(Color.BLUE, Color.YELLOW, Color.RED, Color.GREEN),
            ExifInterface.ORIENTATION_TRANSPOSE to listOf(Color.RED, Color.BLUE, Color.GREEN, Color.YELLOW),
            ExifInterface.ORIENTATION_ROTATE_90 to listOf(Color.BLUE, Color.RED, Color.YELLOW, Color.GREEN),
            ExifInterface.ORIENTATION_TRANSVERSE to listOf(Color.YELLOW, Color.GREEN, Color.BLUE, Color.RED),
            ExifInterface.ORIENTATION_ROTATE_270 to listOf(Color.GREEN, Color.YELLOW, Color.RED, Color.BLUE)
        )
        expectedCorners.forEach { (orientation, colors) ->
            val file = createImage(orientation = orientation)
            val originalBytes = file.readBytes()
            val bitmap = requireNotNull(MediaThumbnailLoader.decode(file, 40))
            try {
                val swapsAxes = orientation in ExifInterface.ORIENTATION_TRANSPOSE..ExifInterface.ORIENTATION_ROTATE_270
                assertEquals("width for orientation $orientation", if (swapsAxes) 40 else 80, bitmap.width)
                assertEquals("height for orientation $orientation", if (swapsAxes) 80 else 40, bitmap.height)
                assertCorners(bitmap, colors)
                assertTrue("Original image must stay intact", originalBytes.contentEquals(file.readBytes()))
            } finally {
                bitmap.recycle()
            }
        }
    }

    @Test
    fun downsamplesLargeImagesBeforeRotating() {
        val file = createImage(width = 1600, height = 800, orientation = ExifInterface.ORIENTATION_ROTATE_90)
        val bitmap = requireNotNull(MediaThumbnailLoader.decode(file, 100))
        try {
            assertEquals(100, bitmap.width)
            assertEquals(200, bitmap.height)
            assertCorners(bitmap, listOf(Color.BLUE, Color.RED, Color.YELLOW, Color.GREEN))
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun handlesImagesWithoutExif() {
        val file = createImage(format = Bitmap.CompressFormat.PNG)
        val bitmap = requireNotNull(MediaThumbnailLoader.decode(file, 40))
        try {
            assertEquals(80, bitmap.width)
            assertEquals(40, bitmap.height)
            assertCorners(bitmap, listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW))
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun skipsMissingAndInvalidImages() {
        assertNull(MediaThumbnailLoader.decode(File(temporaryFolder.root, "missing.jpg"), 60))
        val invalid = temporaryFolder.newFile("invalid.jpg").apply { writeText("invalid image") }
        assertNull(MediaThumbnailLoader.decode(invalid, 60))
    }

    @Test
    fun skipsMissingAndInvalidVideos() {
        assertNull(MediaThumbnailLoader.decodeVideo(File(temporaryFolder.root, "missing.mp4"), 80))
        val invalid = temporaryFolder.newFile("invalid.mp4").apply { writeText("invalid video") }
        assertNull(MediaThumbnailLoader.decodeVideo(invalid, 80))
    }

    private fun createImage(
        width: Int = 80,
        height: Int = 40,
        orientation: Int? = null,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG
    ): File {
        val file = temporaryFolder.newFile()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            val paint = Paint()
            val halfWidth = width / 2f
            val halfHeight = height / 2f
            paint.color = Color.RED
            canvas.drawRect(0f, 0f, halfWidth, halfHeight, paint)
            paint.color = Color.GREEN
            canvas.drawRect(halfWidth, 0f, width.toFloat(), halfHeight, paint)
            paint.color = Color.BLUE
            canvas.drawRect(0f, halfHeight, halfWidth, height.toFloat(), paint)
            paint.color = Color.YELLOW
            canvas.drawRect(halfWidth, halfHeight, width.toFloat(), height.toFloat(), paint)
            file.outputStream().use { assertTrue(bitmap.compress(format, 100, it)) }
        } finally {
            bitmap.recycle()
        }
        if (orientation != null) {
            ExifInterface(file).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
                saveAttributes()
            }
        }
        return file
    }

    private fun assertCorners(bitmap: Bitmap, expected: List<Int>) {
        val positions = listOf(
            bitmap.width / 4 to bitmap.height / 4,
            bitmap.width * 3 / 4 to bitmap.height / 4,
            bitmap.width / 4 to bitmap.height * 3 / 4,
            bitmap.width * 3 / 4 to bitmap.height * 3 / 4
        )
        positions.zip(expected).forEach { (position, color) ->
            val actual = bitmap.getPixel(position.first, position.second)
            // JPEG compression can slightly change the channel values.
            assertTrue(abs(Color.red(color) - Color.red(actual)) <= 10)
            assertTrue(abs(Color.green(color) - Color.green(actual)) <= 10)
            assertTrue(abs(Color.blue(color) - Color.blue(actual)) <= 10)
        }
    }
}
