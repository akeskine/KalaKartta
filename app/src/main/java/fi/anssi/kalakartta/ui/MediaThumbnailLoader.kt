package fi.anssi.kalakartta.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException

internal object MediaThumbnailLoader {
    fun decode(file: File, targetSizePx: Int): Bitmap? {
        require(targetSizePx > 0)
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return null

        // Keep enough pixels for the square thumbnail without loading the full camera image.
        val shortestSide = minOf(options.outWidth, options.outHeight)
        options.inSampleSize = 1
        while (shortestSide / options.inSampleSize / 2 >= targetSizePx) {
            options.inSampleSize *= 2
        }
        options.inJustDecodeBounds = false
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        val exif = try {
            ExifInterface(file)
        } catch (_: IOException) {
            return bitmap
        }

        // EXIF defines the rotation after any horizontal reflection.
        val matrix = Matrix().apply {
            if (exif.isFlipped) postScale(-1f, 1f)
            postRotate(exif.rotationDegrees.toFloat())
        }
        if (matrix.isIdentity) return bitmap
        val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (oriented !== bitmap) bitmap.recycle()
        return oriented
    }
}
