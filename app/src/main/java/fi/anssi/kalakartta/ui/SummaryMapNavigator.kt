package fi.anssi.kalakartta.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import fi.anssi.kalakartta.MainActivity
import fi.anssi.kalakartta.data.AppDatabase

/** Shares summary filters, drawing limits and map navigation between summary and diary pages. */
internal object SummaryMapNavigator {
    const val EXTRA_RETURN_TO_DIARY = "EXTRA_RETURN_TO_DIARY"

    fun createIntent(context: Context, start: Long?, end: Long?, fisherman: String?, returnToDiary: Boolean): Intent =
        Intent(context, MainActivity::class.java).apply {
            // Keep the diary activity alive, including its expanded page and scroll position.
            addFlags(if (returnToDiary) Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                else Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("EXTRA_ZOOM_TO_SUMMARY", true)
            putExtra(EXTRA_RETURN_TO_DIARY, returnToDiary)
            if (start != null) putExtra("EXTRA_START_TIME", start)
            if (end != null) putExtra("EXTRA_END_TIME", end)
            if (fisherman != null) putExtra("EXTRA_SUMMARY_FISHERMAN", fisherman)
        }

    fun open(
        activity: AppCompatActivity,
        db: AppDatabase,
        start: Long?,
        end: Long?,
        fisherman: String? = null,
        returnToDiary: Boolean = false,
        onOpened: () -> Unit = {}
    ) {
        val filterManager = FilterManager(activity)
        val filters = filterManager.getFilters().copy(
            startDate = start,
            endDate = end,
            startTimeMinutes = null,
            endTimeMinutes = null,
            fisherman = fisherman
        )
        val settings = SettingsStore(activity.getSharedPreferences("settings", Context.MODE_PRIVATE))
        val checkHeatmap = settings.heatmapEnabled
        val checkRoutes = settings.fishingRoutesEnabled

        fun showMap() {
            if (activity.isFinishing || activity.isDestroyed) return
            filterManager.saveFilters(filters)
            activity.startActivity(createIntent(activity, start, end, fisherman, returnToDiary))
            onOpened()
        }

        if (!checkHeatmap && !checkRoutes) {
            showMap()
            return
        }
        SettingsManager.checkLimits(
            context = activity,
            db = db,
            lifecycleScope = activity.lifecycleScope,
            checkHeatmap = checkHeatmap,
            checkRoutes = checkRoutes,
            providedFilters = FilterManager.Filters(startDate = start, endDate = end, fisherman = fisherman),
            onResult = { withinLimits ->
                if (!withinLimits) {
                    settings.heatmapEnabled = false
                    settings.fishingRoutesEnabled = false
                    Toast.makeText(activity, "Reitit ja heat map piilotettiin, koska kehittäjäasetusten rajat ylittyivät", Toast.LENGTH_LONG).show()
                }
                showMap()
            },
            showWarning = false
        )
    }
}
