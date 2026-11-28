package fi.anssi.kalakartta.ui

import android.text.InputFilter
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import fi.anssi.kalakartta.R
import fi.anssi.kalakartta.utils.CopernicusCloudCoverage
import fi.anssi.kalakartta.utils.CopernicusCatalogClient
import fi.anssi.kalakartta.utils.CopernicusDataset
import fi.anssi.kalakartta.utils.CopernicusRadarLocation
import fi.anssi.kalakartta.utils.MgrsTileIdResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CopernicusImageSettingsDialog(
    private val activity: AppCompatActivity,
    private val settingsStore: SettingsStore,
    private val onMapSettingsChanged: () -> Unit,
    private val locationProvider: () -> Pair<Double, Double>? = { null },
    private val onShowDialog: (AlertDialog) -> Unit
) {
    fun show(onReturnToMapSettings: (() -> Unit)? = null) {
        val radar = settingsStore.mapSource == MapSourceIds.COPERNICUS_S1
        val density = activity.resources.displayMetrics.density
        val contentLayout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                (24 * density).toInt(),
                (8 * density).toInt(),
                (24 * density).toInt(),
                (8 * density).toInt()
            )
        }

        val maxCloudCoverageLabel = TextView(activity).apply {
            text = activity.getString(R.string.copernicus_max_cloud_coverage)
            textSize = 16f
        }
        contentLayout.addView(maxCloudCoverageLabel)

        val maxCloudCoverageInput = EditText(activity).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            keyListener = DigitsKeyListener.getInstance("0123456789")
            filters = arrayOf(InputFilter.LengthFilter(3))
            setText(settingsStore.copernicusMaxCloudCoveragePercent.toString())
            hint = "${CopernicusCloudCoverage.MIN_PERCENT}–${CopernicusCloudCoverage.MAX_PERCENT}"
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: android.text.Editable?) {
                    val value = s?.toString()?.toIntOrNull()
                    if (value == null || value !in CopernicusCloudCoverage.MIN_PERCENT..CopernicusCloudCoverage.MAX_PERCENT) {
                        error = if (s.isNullOrEmpty()) {
                            null
                        } else {
                            activity.getString(
                                R.string.copernicus_cloud_coverage_range_error,
                                CopernicusCloudCoverage.MIN_PERCENT,
                                CopernicusCloudCoverage.MAX_PERCENT
                            )
                        }
                        return
                    }
                    error = null
                    if (settingsStore.copernicusMaxCloudCoveragePercent != value) {
                        settingsStore.copernicusMaxCloudCoveragePercent = value
                        onMapSettingsChanged()
                    }
                }
            })
        }
        contentLayout.addView(maxCloudCoverageInput)
        if (radar) {
            maxCloudCoverageLabel.visibility = android.view.View.GONE
            maxCloudCoverageInput.visibility = android.view.View.GONE
        }

        val dateButton = Button(activity).apply {
            text = CopernicusDateSettings.display(settingsStore.copernicusTargetDate)
            visibility = if (settingsStore.copernicusCustomDateEnabled) android.view.View.VISIBLE else android.view.View.GONE
            setOnClickListener {
                val location = locationProvider()
                val dataset = if (radar) CopernicusDataset.SENTINEL_1 else CopernicusDataset.SENTINEL_2
                val cloudLimit = settingsStore.copernicusMaxCloudCoveragePercent
                val catalog = CopernicusCatalogClient()
                CopernicusDatePickerDialog(activity, loadDates = { year, month ->
                    withContext(Dispatchers.IO) {
                        requireNotNull(location) { "Map location is unavailable" }
                        val locationKey = if (radar) CopernicusRadarLocation.key(location.first, location.second)
                            else MgrsTileIdResolver().resolve(location.first, location.second)
                        catalog.findSceneDates(locationKey, year, month, cloudLimit, dataset)
                    }
                }, onShowDialog = onShowDialog).show(
                    selectedDate = settingsStore.copernicusTargetDate,
                    onDateSelected = { selectedDate ->
                        settingsStore.copernicusTargetDate = selectedDate
                        onMapSettingsChanged()
                    },
                    onReturn = { show(onReturnToMapSettings) }
                )
            }
        }

        val customDateCheckBox = CheckBox(activity).apply {
            text = activity.getString(R.string.copernicus_custom_date)
            isChecked = settingsStore.copernicusCustomDateEnabled
            setOnCheckedChangeListener { _, isChecked ->
                settingsStore.copernicusCustomDateEnabled = isChecked
                dateButton.visibility = if (isChecked) android.view.View.VISIBLE else android.view.View.GONE
                onMapSettingsChanged()
            }
        }
        contentLayout.addView(customDateCheckBox)
        contentLayout.addView(dateButton)
        contentLayout.addView(TextView(activity).apply {
            text = activity.getString(R.string.copernicus_latest_image_note)
            textSize = 14f
            setPadding(0, (8 * density).toInt(), 0, 0)
        })

        val dialog = AlertDialog.Builder(activity)
            .setTitle(if (radar) R.string.map_source_copernicus_s1 else R.string.map_source_copernicus_s2)
            .setView(contentLayout)
            .setPositiveButton(
                if (onReturnToMapSettings != null) R.string.back else R.string.copernicus_settings_done
            ) { _, _ -> onReturnToMapSettings?.invoke() }
            .create()
        onShowDialog(dialog)
    }
}