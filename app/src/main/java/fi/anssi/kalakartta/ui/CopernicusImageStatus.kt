package fi.anssi.kalakartta.ui

import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import fi.anssi.kalakartta.R
import fi.anssi.kalakartta.utils.CopernicusDataset

internal class CopernicusImageStatus(
    private val container: View,
    onOpenImageSettings: () -> Unit
) {
    private val dateText = container.findViewById<TextView>(R.id.copernicusDateText)
    private val progress = container.findViewById<View>(R.id.copernicusImageLoading)
    private val typeIcon = container.findViewById<ImageView>(R.id.copernicusImageTypeIcon)
    private val handler = Handler(Looper.getMainLooper())
    private val showDate = Runnable {
        dateText.visibility = View.VISIBLE
        progress.visibility = View.GONE
        setContentDescription(container.context.getString(
            R.string.copernicus_image_date_content_description, formattedDate
        ))
    }
    private var formattedDate = ""
    private var sourceName = ""

    init {
        container.setOnClickListener { onOpenImageSettings() }
    }

    fun show(imageDate: String, loading: Boolean, dataset: CopernicusDataset = CopernicusDataset.SENTINEL_2) {
        handler.removeCallbacks(showDate)
        val radar = dataset == CopernicusDataset.SENTINEL_1
        typeIcon.setImageResource(if (radar) R.drawable.ic_radar else R.drawable.ic_satellite_alt)
        sourceName = container.context.getString(
            if (radar) R.string.map_source_copernicus_s1 else R.string.map_source_copernicus_s2
        )
        formattedDate = CopernicusDateSettings.display(imageDate)
        dateText.text = container.context.getString(R.string.copernicus_image_date, formattedDate)
        container.visibility = View.VISIBLE
        if (loading) {
            // INVISIBLE keeps the date's width and height while the bar is shown.
            dateText.visibility = View.INVISIBLE
            progress.visibility = View.VISIBLE
            setContentDescription(container.context.getString(R.string.copernicus_image_loading))
        } else if (progress.visibility == View.VISIBLE) {
            // Bridge the next map draw and short gaps between queued image groups.
            handler.postDelayed(showDate, 300)
        } else {
            showDate.run()
        }
    }

    private fun setContentDescription(status: String) {
        container.contentDescription = container.context.getString(R.string.copernicus_image_status_description, sourceName, status)
    }

    fun hide() {
        handler.removeCallbacks(showDate)
        container.visibility = View.GONE
        progress.visibility = View.GONE
    }
}
