package fi.anssi.kalakartta.ui

import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.RadioButton
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.anssi.kalakartta.MainActivity
import fi.anssi.kalakartta.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MapSettingsDialogTest {
    @Test
    fun norwayMapsAreSelectableWithoutKeysAndKeepTheirQuickSelections() {
        withDialog { activity, settings, show, current ->
            onMain {
                show()
                val norwayMaps = listOf(
                    Triple(MapSourceIds.NORGESKART_TOPO, R.string.map_source_norgeskart_topo, R.string.norgeskart_topo_attribution),
                    Triple(MapSourceIds.NORGESKART_SEA_RASTER, R.string.map_source_norgeskart_sea_raster, R.string.norgeskart_sea_attribution)
                )
                for ((id, name, attribution) in norwayMaps) {
                    val label = activity.getString(name)
                    val radio = current().views<RadioButton>().single { it.text == label }
                    assertTrue(radio.isEnabled)
                    radio.performClick()
                    assertEquals(id, settings.mapSource)
                    assertTrue(current().views<TextView>().any {
                        it.text.toString() == activity.getString(attribution)
                    })
                    val quick = current().views<CheckBox>().single {
                        it.contentDescription == activity.getString(R.string.map_source_quick_select, label)
                    }
                    assertFalse(quick.isChecked)
                    quick.performClick()
                    show()
                    assertTrue(settings.isQuickMapSourceEnabled(id))
                    assertTrue(current().views<RadioButton>().single { it.text == label }.isChecked)
                }
            }
        }
    }

    @Test
    fun missingKeysOpenSeparateDialogsAndCancelPreservesSelectionAndDetails() {
        withDialog { activity, settings, show, current ->
            onMain {
                show()
                val initial = current()
                assertEquals(4, initial.views<ImageButton>().size)
                assertEquals(5, initial.views<CheckBox>().size)
                assertTrue(initial.views<CheckBox>().none { it.isChecked })
                assertTrue(initial.views<EditText>().isEmpty())

                val unavailableSources = initial.views<RadioButton>().filter {
                    it.text.startsWith("MML") || it.text == activity.getString(R.string.map_source_copernicus_s2) ||
                            it.text == activity.getString(R.string.map_source_copernicus_s1)
                }
                assertEquals(4, unavailableSources.size)
                unavailableSources.forEach {
                    assertFalse(it.isEnabled)
                    assertFalse(it.isChecked)
                    assertEquals(android.graphics.Color.GRAY, it.currentTextColor)
                }
                assertTrue(initial.views<ImageButton>().all { it.isEnabled && it.isClickable })
                initial.views<ImageButton>().last {
                    it.contentDescription == activity.getString(R.string.set_mml_api_key)
                }.performClick()
                assertEquals(1, current().views<EditText>().size)
                current().getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
            }

            onMain {
                assertTrue(current().views<EditText>().isEmpty())
                assertTrue(current().views<RadioButton>().single { it.text == "OpenStreetMap" }.isChecked)
                assertFalse(current().views<RadioButton>().single { it.text == "MML Ilmakuva" }.isEnabled)
                assertTrue(current().views<TextView>().any { it.text.startsWith("Lähde: OpenStreetMap") })
                assertEquals("OSM", settings.mapSource)
                assertEquals("", settings.mmlApiKey)

                current().views<RadioButton>().single {
                    it.text == activity.getString(R.string.map_source_traficom)
                }.performClick()
                assertTrue(current().views<TextView>().any {
                    it.text == activity.getString(R.string.traficom_attribution)
                })
                assertEquals("TRAFICOM_SEA", settings.mapSource)
            }
        }
    }

    @Test
    fun configuredMmlSourcesHaveUncheckedQuickSelectionsAndKeepExplicitSelections() {
        withDialog { _, settings, show, current ->
            onMain {
                settings.mmlApiKey = "configured-key"
                show()
                assertEquals(2, current().views<ImageButton>().size)
                assertEquals(7, current().views<CheckBox>().size)
                assertTrue(current().views<CheckBox>().none { it.isChecked })
                assertTrue(current().views<RadioButton>().filter { it.text.startsWith("MML") }.all { it.isEnabled })
                current().views<CheckBox>().single {
                    it.contentDescription.toString().startsWith("MML Ilmakuva:")
                }.performClick()
                show()
                assertTrue(settings.isQuickMapSourceEnabled("MML_ILMA"))
                assertTrue(current().views<CheckBox>().single {
                    it.contentDescription.toString().startsWith("MML Ilmakuva:")
                }.isChecked)
                assertFalse(settings.isQuickMapSourceEnabled("MML_MAASTO"))
            }
        }
    }

    @Test
    fun savingCopernicusCredentialsReplacesKeyWithUncheckedQuickSelection() {
        withDialog { activity, settings, show, current ->
            onMain {
                val credentials = CopernicusCredentialStore(activity)
                val originalSecret = credentials.getClientSecret()
                try {
                    show()
                    assertFalse(current().views<RadioButton>().single {
                        it.text == activity.getString(R.string.map_source_copernicus_s2)
                    }.isEnabled)
                    current().views<ImageButton>().last {
                        it.contentDescription == activity.getString(R.string.set_copernicus_credentials)
                    }.performClick()
                    val inputs = current().views<EditText>()
                    assertEquals(2, inputs.size)
                    current().getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                    assertTrue(inputs.first().error != null)
                    inputs[0].setText("test-client")
                    inputs[1].setText("test-secret")
                    current().getButton(AlertDialog.BUTTON_POSITIVE).performClick()

                    assertTrue(current().views<EditText>().isEmpty())
                    assertEquals(2, current().views<ImageButton>().size)
                    assertEquals(7, current().views<CheckBox>().size)
                    assertFalse(current().views<CheckBox>().single {
                        it.contentDescription.toString().startsWith(activity.getString(R.string.map_source_copernicus_s2))
                    }.isChecked)
                    assertEquals("OSM", settings.mapSource)
                    val copernicusRadioButton = current().views<RadioButton>().single {
                        it.text == activity.getString(R.string.map_source_copernicus_s2)
                    }
                    assertTrue(copernicusRadioButton.isEnabled)
                    assertFalse(copernicusRadioButton.isChecked)
                    copernicusRadioButton.performClick()
                    assertEquals(MapSourceIds.COPERNICUS_S2, settings.mapSource)
                    assertTrue(current().views<TextView>().any {
                        it.text == activity.getString(R.string.copernicus_attribution)
                    })
                    val radarRadio = current().views<RadioButton>().single {
                        it.text == activity.getString(R.string.map_source_copernicus_s1)
                    }
                    assertTrue(radarRadio.isEnabled)
                    radarRadio.performClick()
                    assertEquals(MapSourceIds.COPERNICUS_S1, settings.mapSource)
                    assertTrue(current().views<TextView>().any {
                        it.text == activity.getString(R.string.copernicus_radar_attribution)
                    })
                    assertFalse(settings.isQuickMapSourceEnabled(MapSourceIds.COPERNICUS_S1))
                    current().views<CheckBox>().single {
                        it.contentDescription == activity.getString(R.string.map_source_quick_select, radarRadio.text)
                    }.performClick()
                    show()
                    assertTrue(settings.isQuickMapSourceEnabled(MapSourceIds.COPERNICUS_S1))
                    assertTrue(current().views<RadioButton>().single {
                        it.text == activity.getString(R.string.map_source_copernicus_s1)
                    }.isChecked)
                    assertEquals("test-client", settings.copernicusClientId)
                    assertEquals("test-secret", credentials.getClientSecret())
                } finally {
                    if (originalSecret == null) credentials.clearClientSecret()
                    else credentials.saveClientSecret(originalSecret)
                }
            }
        }
    }

    @Test
    fun radarSettingsOfferDateWithoutCloudLimitAndShareTheSelectedDateWithOptical() {
        withDialog { activity, settings, _, _ ->
            onMain {
                settings.mapSource = MapSourceIds.COPERNICUS_S1
                settings.copernicusMaxCloudCoveragePercent = 37
                settings.copernicusTargetDate = "2026-11-26"
                var imageDialog: AlertDialog? = null
                val images = CopernicusImageSettingsDialog(activity, settings, {}) { next ->
                    imageDialog?.dismiss()
                    imageDialog = next
                    next.show()
                }
                try {
                    images.show()
                    assertTrue(imageDialog!!.views<EditText>().none { it.visibility == View.VISIBLE })
                    assertFalse(imageDialog!!.views<TextView>().any {
                        it.text == activity.getString(R.string.copernicus_max_cloud_coverage) && it.visibility == View.VISIBLE
                    })
                    imageDialog!!.views<CheckBox>().single().performClick()
                    assertTrue(settings.copernicusCustomDateEnabled)
                    assertEquals(37, settings.copernicusMaxCloudCoveragePercent)
                    settings.mapSource = MapSourceIds.COPERNICUS_S2
                    images.show()
                    assertEquals("37", imageDialog!!.views<EditText>().single { it.visibility == View.VISIBLE }.text.toString())
                    assertTrue(imageDialog!!.views<CheckBox>().single().isChecked)
                    assertTrue(imageDialog!!.views<TextView>().any { it.text == "26.11.2026" })
                    assertEquals("2026-11-26", settings.copernicusTargetDate)
                } finally {
                    imageDialog?.dismiss()
                }
            }
        }
    }

    private fun withDialog(
        check: (MainActivity, SettingsStore, () -> Unit, () -> AlertDialog) -> Unit
    ) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var activity: MainActivity
            lateinit var settings: SettingsStore
            lateinit var dialog: MapSettingsDialog
            var current: AlertDialog? = null
            scenario.onActivity { host ->
                activity = host
                val preferences = host.getSharedPreferences("map_settings_dialog_test", 0)
                preferences.edit().clear().commit()
                settings = SettingsStore(preferences)
                dialog = MapSettingsDialog(host, settings, {}, {}, {}) { next ->
                    current?.dismiss()
                    current = next
                    next.show()
                }
            }
            try {
                check(activity, settings, { dialog.show() }, { requireNotNull(current) })
            } finally {
                scenario.onActivity { host ->
                    current?.dismiss()
                    host.getSharedPreferences("map_settings_dialog_test", 0).edit().clear().commit()
                }
            }
        }
    }

    private fun onMain(block: () -> Unit) =
        InstrumentationRegistry.getInstrumentation().runOnMainSync(block)

    private inline fun <reified T : View> AlertDialog.views(): List<T> =
        descendants(requireNotNull(window).decorView).filterIsInstance<T>().toList()

    private fun descendants(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) yieldAll(descendants(view.getChildAt(index)))
        }
    }
}
