package fi.anssi.kalakartta.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ThumbnailUtils
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException

internal object MediaThumbnailLoader {
    fun decodeVideo(file: File, targetSizePx: Int): Bitmap? {
        require(targetSizePx > 0)
        if (!file.isFile) return null
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ThumbnailUtils.createVideoThumbnail(file, Size(targetSizePx, targetSizePx), null)
            } else {
                @Suppress("DEPRECATION")
                val bitmap = ThumbnailUtils.createVideoThumbnail(file.absolutePath, MediaStore.Video.Thumbnails.MINI_KIND)
                    ?: return null
                val longestSide = maxOf(bitmap.width, bitmap.height)
                if (longestSide <= targetSizePx) return bitmap
                val scale = targetSizePx.toFloat() / longestSide
                val scaled = Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== bitmap) bitmap.recycle()
                scaled
            }
        } catch (_: IOException) {
            null
        } catch (_: RuntimeException) {
            // Unsupported or damaged videos still retain their video icon and open action.
            null
        }
    }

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
