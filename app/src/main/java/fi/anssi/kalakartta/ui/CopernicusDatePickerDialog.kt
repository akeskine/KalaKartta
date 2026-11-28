package fi.anssi.kalakartta.ui

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.GridLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.color.MaterialColors
import fi.anssi.kalakartta.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

/** A month calendar with acquisition markers; unmarked days retain the earlier-image fallback. */
internal class CopernicusDatePickerDialog(
    private val activity: AppCompatActivity,
    private val loadDates: suspend (year: Int, month: Int) -> Set<String>,
    private val onShowDialog: (AlertDialog) -> Unit
) {
    fun show(selectedDate: String, onDateSelected: (String) -> Unit, onReturn: () -> Unit) {
        val locale = Locale.getDefault()
        val calendar = CopernicusDateSettings.calendarFor(selectedDate).apply { set(Calendar.DAY_OF_MONTH, 1) }
        val firstYear = minOf(2014, calendar.get(Calendar.YEAR))
        val lastYear = maxOf(Calendar.getInstance().get(Calendar.YEAR), calendar.get(Calendar.YEAR))
        val years = (firstYear..lastYear).toList()
        var year = calendar.get(Calendar.YEAR)
        var month = calendar.get(Calendar.MONTH)
        var updatingSelectors = false
        var availableDates: Set<String>? = null
        var request: Job? = null
        val cache = mutableMapOf<Pair<Int, Int>, Set<String>>()
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(8))
        }
        val navigation = LinearLayout(activity).apply { gravity = Gravity.CENTER_VERTICAL }
        fun navigationButton(icon: Int, description: Int) = ImageButton(activity).apply {
            setImageResource(icon)
            contentDescription = activity.getString(description)
            setBackgroundResource(android.R.color.transparent)
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        }
        val previous = navigationButton(android.R.drawable.ic_media_previous, R.string.copernicus_previous_month)
        val next = navigationButton(android.R.drawable.ic_media_next, R.string.copernicus_next_month)
        fun <T> selectorAdapter(items: List<T>) =
            ArrayAdapter(activity, R.layout.copernicus_calendar_spinner_item, items).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
        val monthSpinner = Spinner(activity).apply {
            id = R.id.copernicusCalendarMonth
            contentDescription = activity.getString(R.string.copernicus_calendar_month)
            adapter = selectorAdapter(DateFormatSymbols(locale).months.take(12).map { it.take(3).uppercase(locale) })
            setPadding(dp(2), 0, dp(20), 0)
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
            setSelection(month)
        }
        val yearSpinner = Spinner(activity).apply {
            id = R.id.copernicusCalendarYear
            contentDescription = activity.getString(R.string.copernicus_calendar_year)
            adapter = selectorAdapter(years)
            setPadding(dp(2), 0, dp(20), 0)
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(48))
            setSelection(years.indexOf(year))
        }
        navigation.addView(previous)
        navigation.addView(monthSpinner)
        navigation.addView(yearSpinner)
        navigation.addView(next)
        content.addView(navigation)
        val progress = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            id = R.id.copernicusCalendarLoading
            isIndeterminate = true
        }
        content.addView(progress, LinearLayout.LayoutParams(-1, dp(3)))
        val grid = GridLayout(activity).apply {
            id = R.id.copernicusCalendarGrid
            columnCount = 7
        }
        content.addView(grid)
        val status = TextView(activity).apply {
            id = R.id.copernicusCalendarStatus
            setPadding(dp(4), dp(8), dp(4), dp(4))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        content.addView(status)
        val retry = Button(activity).apply {
            id = R.id.copernicusCalendarRetry
            setText(R.string.copernicus_calendar_retry)
            visibility = View.GONE
        }
        content.addView(retry)
        content.addView(TextView(activity).apply {
            setText(R.string.copernicus_calendar_legend)
            setPadding(dp(4), dp(8), dp(4), 0)
            textSize = 13f
        })
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.copernicus_custom_date)
            .setView(ScrollView(activity).apply { addView(content) })
            .setNegativeButton(R.string.back) { _, _ -> onReturn() }
            .setOnCancelListener { onReturn() }
            .create()
        dialog.setOnDismissListener { request?.cancel() }
        val accent = MaterialColors.getColor(content, androidx.appcompat.R.attr.colorPrimary)
        val normalText = MaterialColors.getColor(content, android.R.attr.textColorPrimary)

        fun renderDays() {
            grid.removeAllViews()
            val firstDayOfWeek = calendar.firstDayOfWeek
            val weekdays = DateFormatSymbols(locale).shortWeekdays
            fun addCell(view: View, row: Int, column: Int, height: Int) {
                grid.addView(view, GridLayout.LayoutParams(
                    GridLayout.spec(row), GridLayout.spec(column, 1f)
                ).apply { width = 0; this.height = dp(height) })
            }
            for (column in 0..6) {
                val dayOfWeek = (firstDayOfWeek - 1 + column) % 7 + 1
                addCell(TextView(activity).apply {
                    text = weekdays[dayOfWeek]
                    gravity = Gravity.CENTER
                    textSize = 12f
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, 0, column, 32)
            }
            val offset = (calendar.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
            for (day in 1..calendar.getActualMaximum(Calendar.DAY_OF_MONTH)) {
                val date = CopernicusDateSettings.format(year, month, day)
                val hasImage = availableDates?.contains(date) == true
                val cell = activity.layoutInflater.inflate(R.layout.item_calendar_day, grid, false).apply {
                    tag = date
                    val label = findViewById<TextView>(R.id.dayText).apply {
                        text = day.toString()
                        setTextColor(normalText)
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }
                    findViewById<View>(R.id.sessionIndicator).apply {
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(accent)
                        }
                        visibility = if (hasImage) View.VISIBLE else View.INVISIBLE
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }
                    isFocusable = true
                    val background = TypedValue()
                    activity.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, background, true)
                    setBackgroundResource(background.resourceId)
                    if (date == selectedDate) {
                        label.setTypeface(null, Typeface.BOLD)
                        this.background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setStroke(dp(2), accent)
                        }
                    }
                    contentDescription = if (hasImage) activity.getString(
                        R.string.copernicus_calendar_available_day, CopernicusDateSettings.display(date)
                    ) else CopernicusDateSettings.display(date)
                    setOnClickListener {
                        onDateSelected(date)
                        dialog.dismiss()
                        onReturn()
                    }
                }
                val index = offset + day - 1
                addCell(cell, 1 + index / 7, index % 7, 48)
            }
        }

        fun loadMonth() {
            request?.cancel()
            val requestedYear = year
            val requestedMonth = month
            val key = year to month
            availableDates = cache[key]
            retry.visibility = View.GONE
            renderDays()
            previous.isEnabled = year > firstYear || month > Calendar.JANUARY
            next.isEnabled = year < lastYear || month < Calendar.DECEMBER
            fun finishLoading() {
                progress.visibility = View.INVISIBLE
                status.text = ""
                status.visibility = View.GONE
            }
            if (cache.containsKey(key)) {
                finishLoading()
                return
            }
            progress.visibility = View.VISIBLE
            status.visibility = View.VISIBLE
            status.setText(R.string.copernicus_calendar_loading)
            request = activity.lifecycleScope.launch {
                try {
                    val dates = loadDates(requestedYear, requestedMonth)
                    if (!dialog.isShowing || year != requestedYear || month != requestedMonth) return@launch
                    cache[key] = dates
                    availableDates = dates
                    renderDays()
                    finishLoading()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    if (!dialog.isShowing || year != requestedYear || month != requestedMonth) return@launch
                    progress.visibility = View.INVISIBLE
                    status.setText(R.string.copernicus_calendar_failed)
                    retry.visibility = View.VISIBLE
                }
            }
        }

        fun changeMonth(newYear: Int, newMonth: Int) {
            if (year == newYear && month == newMonth) return
            year = newYear
            month = newMonth
            calendar.set(year, month, 1)
            updatingSelectors = true
            monthSpinner.setSelection(month)
            yearSpinner.setSelection(years.indexOf(year))
            updatingSelectors = false
            loadMonth()
        }
        val selectionListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (updatingSelectors) return
                changeMonth(years[yearSpinner.selectedItemPosition], monthSpinner.selectedItemPosition)
            }
        }
        monthSpinner.onItemSelectedListener = selectionListener
        yearSpinner.onItemSelectedListener = selectionListener
        previous.setOnClickListener {
            val earlier = calendar.clone() as Calendar
            earlier.add(Calendar.MONTH, -1)
            changeMonth(earlier.get(Calendar.YEAR), earlier.get(Calendar.MONTH))
        }
        next.setOnClickListener {
            val later = calendar.clone() as Calendar
            later.add(Calendar.MONTH, 1)
            changeMonth(later.get(Calendar.YEAR), later.get(Calendar.MONTH))
        }
        retry.setOnClickListener { loadMonth() }
        onShowDialog(dialog)
        loadMonth()
    }
}
