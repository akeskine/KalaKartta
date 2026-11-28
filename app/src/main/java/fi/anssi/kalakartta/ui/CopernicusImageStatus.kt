package fi.anssi.kalakartta.ui

import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import fi.anssi.kalakartta.R

internal class CopernicusImageStatus(
    private val container: View,
    onOpenImageSettings: () -> Unit
) {
    private val dateText = container.findViewById<TextView>(R.id.copernicusDateText)
    private val progress = container.findViewById<View>(R.id.copernicusImageLoading)
    private val handler = Handler(Looper.getMainLooper())
    private val showDate = Runnable {
        dateText.visibility = View.VISIBLE
        progress.visibility = View.GONE
        container.contentDescription = container.context.getString(
            R.string.copernicus_image_date_content_description, formattedDate
        )
    }
    private var formattedDate = ""

    init {
        container.setOnClickListener { onOpenImageSettings() }
    }

    fun show(imageDate: String, loading: Boolean) {
        handler.removeCallbacks(showDate)
        formattedDate = CopernicusDateSettings.display(imageDate)
        dateText.text = container.context.getString(R.string.copernicus_image_date, formattedDate)
        container.visibility = View.VISIBLE
        if (loading) {
            // INVISIBLE keeps the date's width and height while the bar is shown.
            dateText.visibility = View.INVISIBLE
            progress.visibility = View.VISIBLE
            container.contentDescription = container.context.getString(R.string.copernicus_image_loading)
        } else if (progress.visibility == View.VISIBLE) {
            // Bridge the next map draw and short gaps between queued image groups.
            handler.postDelayed(showDate, 300)
        } else {
            showDate.run()
        }
    }

    fun hide() {
        handler.removeCallbacks(showDate)
        container.visibility = View.GONE
        progress.visibility = View.GONE
    }
}
