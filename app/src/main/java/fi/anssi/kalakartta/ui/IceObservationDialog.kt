package fi.anssi.kalakartta.ui

import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import fi.anssi.kalakartta.utils.IceObservation
import fi.anssi.kalakartta.utils.IceObservationService
import fi.anssi.kalakartta.utils.IceStation
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class IceObservationDialog(
    private val activity: AppCompatActivity,
    private val locationProvider: () -> Pair<Double, Double>?,
    private val onCenterMap: (Double, Double) -> Unit,
    private val onShowDialog: (AlertDialog) -> Unit
) {
    private val service = IceObservationService()

    // Each opening owns its views, selection and requests; closed dialogs cannot update a new one.
    fun show() = Session().show()

    private inner class Session {
        private val scope = CoroutineScope(activity.lifecycleScope.coroutineContext +
            SupervisorJob(activity.lifecycleScope.coroutineContext[Job]))
        private var request: Job? = null
        private var requestVersion = 0
        private val loaded = mutableListOf<IceObservation>()
        private var station: IceStation? = null
        private var exhausted = false
        private var loading = false
        private var historyRequested = false
        private var offset = 0
        private val density = activity.resources.displayMetrics.density
        private val stationInfo = TextView(activity).apply { visibility = View.GONE }
        private val latestObservation = TextView(activity).apply {
            visibility = View.GONE
            setPadding(0, (12 * density).toInt(), 0, (8 * density).toInt())
        }
        private val selectorHeading = TextView(activity).apply {
            text = "Lähimmät muut havaintopaikat:"
            visibility = View.GONE
            setPadding(0, (12 * density).toInt(), 0, (4 * density).toInt())
        }
        private val status = TextView(activity).apply { visibility = View.GONE }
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
                addView(selectorHeading)
                addView(selector)
            }
            val dialog = AlertDialog.Builder(activity).setTitle("Jäähavainnot")
                .setView(ScrollView(activity).apply { addView(layout) })
                .setPositiveButton("Takaisin", null).create()
            dialog.setOnDismissListener { scope.cancel() }
            onShowDialog(dialog)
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

        private fun loadStations() {
            val center = locationProvider()
            if (center == null) { message("Kartan sijaintia ei saatu."); return }
            runRequest {
                val near = withContext(Dispatchers.IO) { service.stationsNear(center.first, center.second) }
                if (near.isEmpty()) {
                    message("Lähialueelta ei löytynyt jäänpaksuushavaintoja.")
                    return@runRequest
                }
                val labels = near.map {
                    val name = displayName(it.first)
                    "$name (${(it.second / 1000).toInt()} km)"
                }
                selector.adapter = object : ArrayAdapter<String>(activity, android.R.layout.simple_spinner_item, labels) {
                    override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View =
                        super.getView(position, convertView, parent).apply {
                            (this as? TextView)?.apply {
                                maxLines = 1
                                ellipsize = android.text.TextUtils.TruncateAt.END
                            }
                        }
                }.apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
                selector.visibility = View.VISIBLE
                selectorHeading.visibility = View.VISIBLE
                selector.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                    override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                        val selected = near[position].first
                        if (station?.id != selected.id) selectStation(selected, centerMap = true)
                    }
                }
                selectStation(near.first().first, centerMap = false)
            }
        }

        private fun selectStation(selected: IceStation, centerMap: Boolean) {
            station = selected
            stationInfo.text = "Havaintoasema: ${displayName(selected)}."
            stationInfo.visibility = View.VISIBLE
            latestObservation.text = ""
            latestObservation.visibility = View.GONE
            if (centerMap) onCenterMap(selected.latitude, selected.longitude)
            loaded.clear()
            offset = 0
            exhausted = false
            historyRequested = false
            graph.setObservations(emptyList())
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
            val rows = withContext(Dispatchers.IO) { service.observations(selected.id, offset, count) }
            offset += rows.size
            exhausted = rows.size < count
            loaded.addAll(rows)
            graph.setObservations(loaded.distinctBy { it.time })
            loaded.maxByOrNull { it.time }?.let { latest ->
                val date = SimpleDateFormat("d.M.yyyy", Locale("fi", "FI")).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.format(Date(latest.time))
                latestObservation.text = "Viimeisin havainto: $date: ${latest.thicknessCm} cm"
                latestObservation.visibility = View.VISIBLE
            }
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
