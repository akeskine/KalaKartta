package fi.anssi.kalakartta.ui

import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import fi.anssi.kalakartta.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Taustakartan ja karttalähteiden pikavalintojen dialogi. */
class MapSettingsDialog(
    private val activity: AppCompatActivity,
    private val settingsStore: SettingsStore,
    private val onMapSettingsChanged: () -> Unit,
    private val onOpenSettings: () -> Unit,
    private val onOpenCopernicusImageSettings: () -> Unit,
    private val onShowDialog: (AlertDialog) -> Unit
) {

    fun show(requestedSourceId: String = settingsStore.mapSource) {
        val copernicusCredentialsAvailable = settingsStore.copernicusClientId.isNotBlank() &&
                CopernicusCredentialStore(activity).hasClientSecret()
        val sources = linkedMapOf(
            "OSM" to "OpenStreetMap",
            "MML_MAASTO" to "MML Maastokartta",
            "MML_ILMA" to "MML Ilmakuva",
            "TRAFICOM_SEA" to activity.getString(R.string.map_source_traficom),
            "TRAFICOM_BOATING" to activity.getString(R.string.map_source_traficom_boating),
            MapSourceIds.NORGESKART_TOPO to activity.getString(R.string.map_source_norgeskart_topo),
            MapSourceIds.NORGESKART_SEA_RASTER to activity.getString(R.string.map_source_norgeskart_sea_raster),
            MapSourceIds.COPERNICUS_S2 to activity.getString(R.string.map_source_copernicus_s2),
            MapSourceIds.COPERNICUS_S1 to activity.getString(R.string.map_source_copernicus_s1)
        )
        fun isSourceAvailable(sourceId: String): Boolean = MapSourceQuickSelectPolicy.isAvailable(
            sourceId,
            settingsStore.mmlApiKey,
            settingsStore.mmlApiKeyInvalid,
            copernicusCredentialsAvailable
        )

        sources.keys.filterNot(::isSourceAvailable).forEach { sourceId ->
            settingsStore.setQuickMapSourceEnabled(sourceId, false)
        }
        val availableSource = MapSourceQuickSelectPolicy.selectedSourceAfterAvailabilityChange(
            settingsStore.mapSource,
            sources.keys.toList(),
            ::isSourceAvailable,
            { settingsStore.isQuickMapSourceEnabled(it) }
        )
        if (availableSource != settingsStore.mapSource) {
            settingsStore.mapSource = availableSource
            onMapSettingsChanged()
        }

        var selectedSourceId = requestedSourceId.takeIf(::isSourceAvailable) ?: availableSource
        val radioButtons = mutableListOf<RadioButton>()
        val contentLayout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 40, 60, 40)
        }
        val scrollView = ScrollView(activity).apply { addView(contentLayout) }
        val attributionText = TextView(activity).apply {
            text = attribution(selectedSourceId)
            textSize = 12f
            setPadding(0, 40, 0, 0)
            alpha = 0.7f
        }
        val copernicusImageSettingsButton = Button(activity).apply {
            text = activity.getString(if (selectedSourceId == MapSourceIds.COPERNICUS_S1)
                R.string.copernicus_radar_image_settings else R.string.copernicus_image_settings)
            visibility = if (MapSourceIds.isCopernicus(selectedSourceId)) View.VISIBLE else View.GONE
            setOnClickListener { onOpenCopernicusImageSettings() }
        }

        val headerLayout = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 20)
        }
        headerLayout.addView(TextView(activity).apply {
            text = activity.getString(R.string.map_background)
            textSize = 16f
            setTypeface(null, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.7f)
        })
        headerLayout.addView(TextView(activity).apply {
            text = activity.getString(R.string.quick_select)
            textSize = 16f
            setTypeface(null, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.3f)
        })
        contentLayout.addView(headerLayout)

        for ((id, name) in sources) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 10, 0, 10)
            }
            val radioButton = RadioButton(activity).apply {
                text = name
                textSize = 18f
                isChecked = selectedSourceId == id
                isEnabled = isSourceAvailable(id)
                if (!isEnabled) setTextColor(android.graphics.Color.GRAY)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.7f)
                setOnClickListener {
                    radioButtons.forEach { it.isChecked = false }
                    isChecked = true
                    selectedSourceId = id
                    attributionText.text = attribution(id)
                    copernicusImageSettingsButton.setText(if (id == MapSourceIds.COPERNICUS_S1)
                        R.string.copernicus_radar_image_settings else R.string.copernicus_image_settings)
                    copernicusImageSettingsButton.visibility =
                        if (MapSourceIds.isCopernicus(id)) View.VISIBLE else View.GONE
                    val sourceToDisplay = MapSourceQuickSelectPolicy.sourceToDisplayAfterSelection(
                        id, settingsStore.mapSource, ::isSourceAvailable
                    )
                    if (sourceToDisplay != settingsStore.mapSource) {
                        settingsStore.mapSource = sourceToDisplay
                        onMapSettingsChanged()
                    }
                }
            }
            radioButtons.add(radioButton)
            row.addView(radioButton)

            val actionContainer = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.3f)
            }
            val action = if (isSourceAvailable(id)) {
                CheckBox(activity).apply {
                    contentDescription = activity.getString(R.string.map_source_quick_select, name)
                    isChecked = settingsStore.isQuickMapSourceEnabled(id)
                    setOnCheckedChangeListener { _, checked ->
                        settingsStore.setQuickMapSourceEnabled(id, checked)
                        onMapSettingsChanged()
                    }
                }
            } else {
                ImageButton(activity).apply {
                    setImageResource(R.drawable.ic_key)
                    contentDescription = activity.getString(
                        if (MapSourceIds.isCopernicus(id)) {
                            R.string.set_copernicus_credentials
                        } else {
                            R.string.set_mml_api_key
                        }
                    )
                    val touchSize = (48 * resources.displayMetrics.density).toInt()
                    minimumWidth = touchSize
                    minimumHeight = touchSize
                    val background = android.util.TypedValue()
                    activity.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, background, true)
                    setBackgroundResource(background.resourceId)
                    setOnClickListener {
                        val onReturn = { show(selectedSourceId) }
                        if (MapSourceIds.isCopernicus(id)) {
                            showCopernicusCredentialsDialog(onReturn)
                        } else {
                            showMmlApiKeyDialog(id, onReturn)
                        }
                    }
                }
            }
            actionContainer.addView(action, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ))
            row.addView(actionContainer)
            contentLayout.addView(row)
        }

        contentLayout.addView(copernicusImageSettingsButton)
        contentLayout.addView(attributionText)
        val dialog = AlertDialog.Builder(activity)
            .setTitle("Taustakartta")
            .setView(scrollView)
            .setPositiveButton("Takaisin") { _, _ -> onOpenSettings() }
            .create()
        onShowDialog(dialog)
    }

    private fun showMmlApiKeyDialog(sourceId: String, onReturn: () -> Unit) {
        val apiKeyInput = EditText(activity).apply {
            setText(settingsStore.mmlApiKey)
            hint = activity.getString(R.string.mml_api_key_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            setSingleLine()
            isSaveEnabled = false
        }
        val content = credentialLayout().apply { addView(apiKeyInput) }
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.set_mml_api_key)
            .setView(content)
            .setPositiveButton(R.string.set_api_key, null)
            .setNegativeButton(android.R.string.cancel) { _, _ -> onReturn() }
            .setOnCancelListener { onReturn() }
            .create()
        onShowDialog(dialog)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val apiKey = apiKeyInput.text.toString().trim()
            if (apiKey.isBlank()) {
                apiKeyInput.error = activity.getString(R.string.mml_api_key_hint)
                return@setOnClickListener
            }
            apiKeyInput.error = null
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
            apiKeyInput.isEnabled = false
            val layer = if (sourceId == "MML_ILMA") "ortokuva" else "maastokartta"
            activity.lifecycleScope.launch {
                val responseCode = withContext(Dispatchers.IO) {
                    try {
                        val encodedKey = java.net.URLEncoder.encode(apiKey, "UTF-8")
                        val url = java.net.URL(
                            "https://avoin-karttakuva.maanmittauslaitos.fi/avoin/wmts/1.0.0/$layer/default/WGS84_Pseudo-Mercator/0/0/0.png?api-key=$encodedKey"
                        )
                        val connection = url.openConnection() as java.net.HttpURLConnection
                        try {
                            connection.connectTimeout = 5000
                            connection.readTimeout = 5000
                            connection.responseCode
                        } finally {
                            connection.disconnect()
                        }
                    } catch (_: java.io.IOException) {
                        null
                    }
                }
                if (!dialog.isShowing) return@launch
                if (responseCode == 200) {
                    settingsStore.mmlApiKey = apiKey
                    settingsStore.mmlApiKeyInvalid = false
                    onMapSettingsChanged()
                    Toast.makeText(activity, R.string.mml_api_key_valid, Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    onReturn()
                } else {
                    apiKeyInput.isEnabled = true
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true
                    apiKeyInput.error = if (responseCode == null) {
                        activity.getString(R.string.mml_api_key_validation_failed)
                    } else {
                        activity.getString(R.string.mml_api_key_invalid, responseCode)
                    }
                }
            }
        }
    }

    private fun showCopernicusCredentialsDialog(onReturn: () -> Unit) {
        val credentialStore = CopernicusCredentialStore(activity)
        val clientIdInput = EditText(activity).apply {
            setText(settingsStore.copernicusClientId)
            hint = activity.getString(R.string.copernicus_client_id_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            setSingleLine()
        }
        val secretInput = EditText(activity).apply {
            hint = activity.getString(
                if (credentialStore.hasClientSecret()) R.string.copernicus_secret_stored_hint
                else R.string.copernicus_secret_hint
            )
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine()
            isSaveEnabled = false
        }
        val content = credentialLayout().apply {
            addView(TextView(activity).apply { setText(R.string.copernicus_client_id) })
            addView(clientIdInput)
            addView(TextView(activity).apply { setText(R.string.copernicus_client_secret) })
            addView(secretInput)
        }
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.set_copernicus_credentials)
            .setView(ScrollView(activity).apply { addView(content) })
            .setPositiveButton(R.string.save_copernicus_credentials, null)
            .setNegativeButton(android.R.string.cancel) { _, _ -> onReturn() }
            .setNeutralButton(R.string.clear_copernicus_credentials) { _, _ ->
                settingsStore.copernicusClientId = ""
                credentialStore.clearClientSecret()
                onMapSettingsChanged()
                onReturn()
            }
            .setOnCancelListener { onReturn() }
            .create()
        onShowDialog(dialog)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val clientId = clientIdInput.text.toString().trim()
            val secret = secretInput.text.toString().trim()
            if (clientId.isBlank()) {
                clientIdInput.error = activity.getString(R.string.copernicus_client_id_hint)
                return@setOnClickListener
            }
            if (secret.isBlank() && !credentialStore.hasClientSecret()) {
                secretInput.error = activity.getString(R.string.copernicus_secret_hint)
                return@setOnClickListener
            }
            if (secret.isNotBlank()) credentialStore.saveClientSecret(secret)
            settingsStore.copernicusClientId = clientId
            secretInput.text?.clear()
            onMapSettingsChanged()
            Toast.makeText(activity, R.string.copernicus_credentials_saved, Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            onReturn()
        }
    }

    private fun credentialLayout() = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(60, 40, 60, 40)
    }

    private fun attribution(source: String): String = when (source) {
        "TRAFICOM_SEA", "TRAFICOM_BOATING" -> activity.getString(R.string.traficom_attribution)
        MapSourceIds.COPERNICUS_S2 -> activity.getString(R.string.copernicus_attribution)
        MapSourceIds.COPERNICUS_S1 -> activity.getString(R.string.copernicus_radar_attribution)
        MapSourceIds.NORGESKART_TOPO -> activity.getString(R.string.norgeskart_topo_attribution)
        MapSourceIds.NORGESKART_SEA_RASTER -> activity.getString(R.string.norgeskart_sea_attribution)
        "OSM" -> "Lähde: OpenStreetMap-yhteisö. Lisenssi: ODbL."
        else -> "Lähde: Maanmittauslaitos / avoin aineisto. Lisenssi: CC BY 4.0."
    }
}
