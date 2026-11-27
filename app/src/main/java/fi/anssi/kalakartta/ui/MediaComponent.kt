package fi.anssi.kalakartta.ui

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import fi.anssi.kalakartta.R
import fi.anssi.kalakartta.data.Media
import fi.anssi.kalakartta.data.MediaService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

object MediaComponent {
    fun render(context: Context, container: LinearLayout, media: List<Media>, allowDelete: (Media) -> Boolean, onChanged: () -> Unit = {}, showFileName: Boolean = true) {
        container.removeAllViews()
        media.forEach { item ->
            val view = LayoutInflater.from(context).inflate(R.layout.item_media, container, false)
            val preview = view.findViewById<View>(R.id.mediaPreview)
            val thumb = view.findViewById<ImageView>(R.id.mediaThumbnail)
            thumb.contentDescription = item.originalFileName
            val fileName = view.findViewById<TextView>(R.id.mediaFileName)
            fileName.text = item.originalFileName
            val isImage = item.mimeType.startsWith("image/")
            val isVideo = item.mimeType.startsWith("video/")
            view.findViewById<View>(R.id.mediaVideoBadge).visibility = if (isVideo) View.VISIBLE else View.GONE
            fileName.visibility = if (showFileName || !isImage) View.VISIBLE else View.GONE
            if (isImage) {
                val file = File(context.filesDir, "media/${item.fileName}")
                MediaThumbnailLoader.decode(file, thumb.layoutParams.width)?.let { bitmap ->
                    thumb.setImageBitmap(bitmap)
                    preview.visibility = View.VISIBLE
                }
            } else {
                thumb.setImageResource(when {
                    item.mimeType.startsWith("audio/") -> R.drawable.ic_media_audio
                    isVideo -> R.drawable.ic_media_video
                    else -> R.drawable.ic_media_file
                })
                val iconPadding = (14 * context.resources.displayMetrics.density).toInt()
                thumb.setPadding(iconPadding, iconPadding, iconPadding, iconPadding)
                preview.visibility = View.VISIBLE
            }
            view.setOnClickListener { open(context, item) }
            view.isClickable = true
            fileName.setOnClickListener { open(context, item) }
            thumb.setOnClickListener { open(context, item) }
            val remove = view.findViewById<ImageButton>(R.id.removeMediaButton)
            remove.visibility = if (allowDelete(item)) View.VISIBLE else View.GONE
            remove.setOnClickListener {
                AlertDialog.Builder(context).setTitle("Poista media").setMessage("Haluatko varmasti poistaa tämän median?")
                    .setPositiveButton("Poista") { _, _ ->
                        val ownerScope = (context as? LifecycleOwner)?.lifecycleScope
                        val scope = ownerScope ?: CoroutineScope(Dispatchers.Main)
                        scope.launch(Dispatchers.IO) {
                            MediaService(context).deleteMedia(item)
                            withContext(Dispatchers.Main) { onChanged() }
                        }
                    }
                    .setNegativeButton("Peruuta", null).show()
            }
            container.addView(view)
            if (isVideo) {
                (context as? LifecycleOwner)?.lifecycleScope?.launch {
                    val bitmap = withContext(Dispatchers.IO) {
                        MediaThumbnailLoader.decodeVideo(
                            File(context.filesDir, "media/${item.fileName}"),
                            thumb.layoutParams.width
                        )
                    }
                    if (bitmap != null) {
                        if (view.parent === container) {
                            thumb.setPadding(0, 0, 0, 0)
                            thumb.setImageBitmap(bitmap)
                        } else {
                            bitmap.recycle()
                        }
                    }
                }
            }
        }
    }

    fun open(context: Context, media: Media) {
        val file = File(context.filesDir, "media/${media.fileName}")
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(Intent(Intent.ACTION_VIEW).apply { setDataAndType(uri, media.mimeType); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) })
    }
}
