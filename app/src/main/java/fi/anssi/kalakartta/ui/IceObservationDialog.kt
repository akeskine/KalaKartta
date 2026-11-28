package fi.anssi.kalakartta.ui

import android.view.View
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import fi.anssi.kalakartta.utils.IceObservation
import fi.anssi.kalakartta.utils.IceObservationService
import fi.anssi.kalakartta.utils.IceStation
import fi.anssi.kalakartta.utils.IceMeasurement
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class IceObservationDialog(
    private val activity: AppCompatActivity,
    private val settingsStore: SettingsStore,
    private val locationProvider: () -> Pair<Double, Double>?,
    private val onCenterMap: (Double, Double) -> Unit,
    private val onShowDialog: (AlertDialog) -> Unit
) {
    private val service = IceObservationService(activity.getSharedPreferences("ice_observation_cache", AppCompatActivity.MODE_PRIVATE))

    // Each opening owns its views, selection and requests; closed dialogs cannot update a new one.
    fun show() = Session().show()

    private inner class Session {
        private val scope = CoroutineScope(activity.lifecycleScope.coroutineContext +
            SupervisorJob(activity.lifecycleScope.coroutineContext[Job]))
        private var request: Job? = null
        private var requestVersion = 0
        private val loaded = mutableListOf<IceObservation>()
        private var station: IceStation? = null
        private var stationChoices = emptyList<IceStation>()
        private var exhausted = false
        private var loading = false
        private var historyRequested = false
        private val density = activity.resources.displayMetrics.density
        private val stationInfo = TextView(activity).apply { visibility = View.GONE }
        private val latestObservation = TextView(activity).apply {
            visibility = View.GONE
            setPadding(0, (12 * density).toInt(), 0, (8 * density).toInt())
        }
        private val includeOld = CheckBox(activity).apply {
            text = "myös vanhat"
            textSize = 12f
            isChecked = settingsStore.iceIncludeOldStations
        }
        private val selectorHeading = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, (12 * density).toInt(), 0, (4 * density).toInt())
            addView(TextView(activity).apply { text = "Muut havaintopaikat ("; textSize = 12f })
            addView(includeOld)
            addView(TextView(activity).apply { text = ")"; textSize = 12f })
        }
        private val status = TextView(activity).apply { visibility = View.GONE }
        private val legend = TextView(activity).apply {
            textSize = 10f
            includeFontPadding = false
            setLineSpacing(0f, 1f)
            setPadding(0, (2 * density).toInt(), 0, 0)
            visibility = View.GONE
        }
        private val spinner = ProgressBar(activity).apply { visibility = View.GONE }
        private val graph = IceObservationGraphView(activity) {
            historyRequested = true
            if (!loading) loadOlder()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(-1, (280 * density).toInt())
        }
        private val selector = Spinner(activity, Spinner.MODE_DROPDOWN).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2)
            visibility = View.GONE
            addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                dropDownWidth = view.width
            }
        }

        fun show() {
            val layout = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding((16 * density).toInt(), (8 * density).toInt(), (16 * density).toInt(), (8 * density).toInt())
                addView(stationInfo)
                addView(latestObservation)
                addView(status)
                addView(spinner, LinearLayout.LayoutParams((32 * density).toInt(), (32 * density).toInt()).apply {
                    gravity = android.view.Gravity.CENTER_HORIZONTAL
                })
                addView(graph)
                addView(legend)
                addView(selectorHeading)
                addView(selector)
            }
            val dialog = AlertDialog.Builder(activity).setTitle("Jäähavainnot")
                .setView(ScrollView(activity).apply { addView(layout) })
                .setPositiveButton("Takaisin", null).create()
            dialog.setOnDismissListener { scope.cancel() }
            onShowDialog(dialog)
            includeOld.setOnCheckedChangeListener { _, checked ->
                settingsStore.iceIncludeOldStations = checked
                loadStations()
            }
            loadStations()
        }

        private fun message(value: String?) {
            status.text = value.orEmpty()
            status.visibility = if (value.isNullOrEmpty()) View.GONE else View.VISIBLE
        }

        private fun runRequest(block: suspend () -> Unit) {
            val version = ++requestVersion
            request?.cancel()
            spinner.visibility = View.GONE
            loading = true
            request = scope.launch {
                val delayedSpinner = launch {
                    delay(1000)
                    if (version == requestVersion) spinner.visibility = View.VISIBLE
                }
                try {
                    block()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    message("Jäähavaintojen haku epäonnistui. Tarkista verkkoyhteys.")
                } finally {
                    delayedSpinner.cancel()
                    if (version == requestVersion) {
                        spinner.visibility = View.GONE
                        loading = false
                    }
                }
            }
        }

        private fun distanceTo(value: IceStation, latitude: Double, longitude: Double): Float {
            val result = FloatArray(1)
            android.location.Location.distanceBetween(latitude, longitude, value.latitude, value.longitude, result)
            return result[0]
        }

        private fun loadStations() {
            val center = station?.let { it.latitude to it.longitude } ?: locationProvider()
            if (center == null) { message("Kartan sijaintia ei saatu."); return }
            val showOld = includeOld.isChecked
            selector.isEnabled = false
            runRequest {
                stationChoices = withContext(Dispatchers.IO) { service.stations(showOld) }
                val current = station
                val selected = current?.takeIf { selected -> stationChoices.any { it.id == selected.id } }
                    ?: stationChoices.minByOrNull { distanceTo(it, center.first, center.second) }
                if (selected == null) {
                    station = null
                    loaded.clear()
                    graph.setObservations(emptyList())
                    stationInfo.visibility = View.GONE
                    latestObservation.visibility = View.GONE
                    legend.visibility = View.GONE
                    selector.onItemSelectedListener = null
                    selector.visibility = View.GONE
                    message(if (showOld) "Jäähavaintoasemia ei löytynyt." else "Alle kaksi vuotta vanhoja jäähavaintoja ei löytynyt.")
                    return@runRequest
                }
                if (current?.id != selected.id || loaded.isEmpty()) {
                    selectStation(selected, centerMap = current != null)
                } else {
                    refreshStationSelector()
                    message(null)
                }
            }
        }

        private fun refreshStationSelector() {
            val current = station ?: return
            val near = stationChoices.asSequence().filter { it.id != current.id }
                .map { it to distanceTo(it, current.latitude, current.longitude) }
                .filter { it.second <= 300_000f }.sortedBy { it.second }.toList()
            val labels = listOf(if (near.isEmpty()) "Ei muita havaintopaikkoja 300 km säteellä" else "Valitse havaintopaikka") +
                near.map { "${displayName(it.first)} (${(it.second / 1000).toInt()} km)" }
            selector.onItemSelectedListener = null
            selector.adapter = object : ArrayAdapter<String>(activity, android.R.layout.simple_spinner_item, labels) {
                override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View =
                    super.getView(position, convertView, parent).apply {
                        (this as? TextView)?.apply {
                            maxLines = 1
                            ellipsize = android.text.TextUtils.TruncateAt.END
                        }
                    }
            }.apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            selector.setSelection(0, false)
            selector.visibility = View.VISIBLE
            selector.isEnabled = near.isNotEmpty()
            selector.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    val selected = near.getOrNull(position - 1)?.first ?: return
                    selectStation(selected, centerMap = true)
                }
            }
        }

        private fun selectStation(selected: IceStation, centerMap: Boolean) {
            station = selected
            refreshStationSelector()
            stationInfo.text = "Havaintoasema: ${displayName(selected)}."
            stationInfo.visibility = View.VISIBLE
            latestObservation.text = ""
            latestObservation.visibility = View.GONE
            if (centerMap) onCenterMap(selected.latitude, selected.longitude)
            loaded.clear()
            exhausted = false
            historyRequested = false
            graph.setObservations(emptyList())
            legend.text = ""
            legend.visibility = View.GONE
            message(null)
            runRequest {
                appendPage(selected, 10)
                if (loaded.isEmpty()) {
                    latestObservation.text = "Viimeisin havainto: ei havaintoja saatavilla"
                    latestObservation.visibility = View.VISIBLE
                }
            }
        }

        private fun displayName(value: IceStation): String =
            value.name.split(',').take(2).joinToString(", ") { it.trim() }

        private suspend fun appendPage(selected: IceStation, count: Int) {
            val before = loaded.minOfOrNull { it.time }
            val page = withContext(Dispatchers.IO) { service.observations(selected.id, before, count) }
            exhausted = !page.hasMore
            loaded.addAll(page.observations)
            graph.setObservations(loaded.distinctBy { it.time })
            updateLegend()
            loaded.maxByOrNull { it.time }?.let { latest ->
                val date = SimpleDateFormat("d.M.yyyy", Locale("fi", "FI")).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.format(Date(latest.time))
                val total = latest.values[IceMeasurement.TOTAL]
                val description = when {
                    total != null -> "$total cm"
                    latest.values.containsKey(IceMeasurement.WEAK) -> "heikko jää, ei paksuusmittausta"
                    else -> "kokonaispaksuutta ei mitattu"
                }
                latestObservation.text = "Viimeisin havainto: $date: $description"
                latestObservation.visibility = View.VISIBLE
            }
        }

        private fun updateLegend() {
            val latestValues = loaded.maxByOrNull { it.time }?.values.orEmpty()
            val types = graph.availableMeasurements().sortedWith(
                compareBy<IceMeasurement> {
                    when (it) {
                        IceMeasurement.TOTAL -> 0
                        IceMeasurement.WATER_LEVEL -> 1
                        IceMeasurement.WEAK -> 3
                        else -> 2
                    }
                }.thenByDescending { latestValues[it] ?: Int.MIN_VALUE }
            )
            val labels = SpannableStringBuilder()
            types.forEachIndexed { index, type ->
                if (index > 0) labels.append('\n')
                val start = labels.length
                labels.append(if (type.centimeters) "━━" else "▲")
                labels.setSpan(ForegroundColorSpan(type.color), start, labels.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                labels.append('\u00a0').append(type.label)
            }
            if (types.any { it.centimeters }) {
                labels.append('\n')
                val start = labels.length
                labels.append("┄┄")
                labels.setSpan(ForegroundColorSpan(0xff9e9e9e.toInt()), start, labels.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                labels.append(" Puuttuva / interpoloitu · cm")
            }
            legend.text = labels
            legend.visibility = if (types.isEmpty()) View.GONE else View.VISIBLE
        }

        private fun loadOlder() {
            val selected = station ?: return
            if (loaded.isEmpty() || exhausted || !historyRequested || loaded.minOf { it.time } <= graph.visibleStart()) return
            runRequest {
                do {
                    appendPage(selected, 30)
                } while (!exhausted && loaded.minOf { it.time } > graph.visibleStart())
                if (exhausted && loaded.minOf { it.time } > graph.visibleStart()) {
                    message("Vanhempia havaintoja ei ole saatavilla.")
                } else message(null)
            }
        }
    }
}
