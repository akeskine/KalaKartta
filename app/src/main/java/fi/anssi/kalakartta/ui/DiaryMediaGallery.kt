package fi.anssi.kalakartta.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.constraintlayout.helper.widget.Flow
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import fi.anssi.kalakartta.R
import fi.anssi.kalakartta.data.Media
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Wraps diary photos and videos to the available width, followed by named file attachments. */
internal object DiaryMediaGallery {
    fun render(context: Context, container: LinearLayout, media: List<Media>) {
        container.removeAllViews()
        val photos = media.filter { it.mimeType.startsWith("image/") }
        val videos = media.filter { it.mimeType.startsWith("video/") }
        val attachments = media.filterNot { it.mimeType.startsWith("image/") || it.mimeType.startsWith("video/") }
        val inflater = LayoutInflater.from(context)
        if (photos.isNotEmpty() || videos.isNotEmpty()) {
            val grid = inflater.inflate(R.layout.diary_media_gallery, container, false) as ConstraintLayout
            val tileIds = (photos + videos).map { item ->
                val tile = inflater.inflate(R.layout.item_diary_media_thumbnail, grid, false)
                tile.id = View.generateViewId()
                val isVideo = item.mimeType.startsWith("video/")
                tile.contentDescription = context.getString(
                    if (isVideo) R.string.media_open_video else R.string.media_open_photo,
                    item.originalFileName
                )
                val thumbnail = tile.findViewById<ImageView>(R.id.mediaThumbnail)
                thumbnail.setImageResource(if (isVideo) R.drawable.ic_media_video else R.drawable.ic_media_photo)
                tile.findViewById<View>(R.id.mediaVideoBadge).visibility = if (isVideo) View.VISIBLE else View.GONE
                tile.setOnClickListener { MediaComponent.open(context, item) }
                grid.addView(tile)

                val file = File(context.filesDir, "media/${item.fileName}")
                val scope = (context as? LifecycleOwner)?.lifecycleScope
                if (scope != null) {
                    scope.launch {
                        val bitmap = withContext(Dispatchers.IO) {
                            if (isVideo) MediaThumbnailLoader.decodeVideo(file, thumbnail.layoutParams.width)
                            else MediaThumbnailLoader.decode(file, thumbnail.layoutParams.width)
                        }
                        if (bitmap != null) {
                            if (grid.parent === container && tile.parent === grid) {
                                thumbnail.setImageBitmap(bitmap)
                            } else {
                                bitmap.recycle()
                            }
                        }
                    }
                }
                tile.id
            }
            grid.findViewById<Flow>(R.id.mediaThumbnailFlow).referencedIds = tileIds.toIntArray()
            container.addView(grid)
        }
        if (attachments.isNotEmpty()) {
            val fileList = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            val orderedAttachments = attachments.sortedBy { if (it.mimeType.startsWith("audio/")) 0 else 1 }
            MediaComponent.render(context, fileList, orderedAttachments, { false })
            container.addView(fileList)
        }
    }
}
