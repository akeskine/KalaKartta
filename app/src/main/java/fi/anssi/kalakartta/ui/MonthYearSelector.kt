package fi.anssi.kalakartta.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.Spinner
import fi.anssi.kalakartta.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Compact month/year navigation shared by the diary, sessions and satellite calendar. */
internal class MonthYearSelector(
    context: Context,
    private val years: IntRange,
    initialYear: Int,
    initialMonth: Int
) : LinearLayout(context) {
    var year = initialYear
        private set
    var month = initialMonth
        private set
    var onMonthChanged: (Int, Int) -> Unit = { _, _ -> }
    private var updatingSelectors = false

    val previousButton: ImageButton
    val nextButton: ImageButton
    val monthSpinner: Spinner
    val yearSpinner: Spinner

    init {
        require(initialYear in years && initialMonth in Calendar.JANUARY..Calendar.DECEMBER)
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
        fun navigationButton(icon: Int, description: Int) = ImageButton(context).apply {
            setImageResource(icon)
            contentDescription = context.getString(description)
            setBackgroundResource(android.R.color.transparent)
            setPadding(0, 0, 0, 0)
            layoutParams = LayoutParams(dp(40), dp(48))
        }
        fun <T> selectorAdapter(items: List<T>) =
            ArrayAdapter(context, R.layout.calendar_spinner_item, items).apply {
                setDropDownViewResource(R.layout.calendar_spinner_dropdown_item)
            }
        val locale = Locale.getDefault()
        val monthFormat = SimpleDateFormat("LLLL", locale)
        val monthCalendar = Calendar.getInstance(locale).apply {
            clear()
            set(2000, Calendar.JANUARY, 1)
        }
        val monthNames = List(12) { index ->
            monthCalendar.set(Calendar.MONTH, index)
            monthFormat.format(monthCalendar.time).lowercase(locale)
        }
        previousButton = navigationButton(android.R.drawable.ic_media_previous, R.string.copernicus_previous_month)
        nextButton = navigationButton(android.R.drawable.ic_media_next, R.string.copernicus_next_month)
        monthSpinner = Spinner(context).apply {
            id = R.id.monthYearMonthSpinner
            contentDescription = context.getString(R.string.copernicus_calendar_month)
            adapter = selectorAdapter(monthNames)
            setPadding(0, 0, dp(18), 0)
            layoutParams = LayoutParams(0, dp(48), 1f)
            setSelection(month)
        }
        yearSpinner = Spinner(context).apply {
            id = R.id.monthYearYearSpinner
            contentDescription = context.getString(R.string.copernicus_calendar_year)
            adapter = selectorAdapter(years.toList())
            setPadding(0, 0, dp(24), 0)
            layoutParams = LayoutParams(dp(70), dp(48))
            setSelection(year - years.first)
        }
        addView(previousButton)
        addView(monthSpinner)
        addView(yearSpinner)
        addView(nextButton)
        updateNavigation()
        val listener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!updatingSelectors) {
                    select(years.first + yearSpinner.selectedItemPosition, monthSpinner.selectedItemPosition)
                }
            }
        }
        monthSpinner.onItemSelectedListener = listener
        yearSpinner.onItemSelectedListener = listener
        previousButton.setOnClickListener {
            if (month == Calendar.JANUARY) select(year - 1, Calendar.DECEMBER) else select(year, month - 1)
        }
        nextButton.setOnClickListener {
            if (month == Calendar.DECEMBER) select(year + 1, Calendar.JANUARY) else select(year, month + 1)
        }
    }

    /** Keep the header in sync when a day, diary result or session changes the displayed month. */
    fun setMonth(newYear: Int, newMonth: Int) {
        select(newYear, newMonth, notify = false)
    }

    private fun select(newYear: Int, newMonth: Int, notify: Boolean = true) {
        if (newYear !in years || newMonth !in Calendar.JANUARY..Calendar.DECEMBER) return
        if (year == newYear && month == newMonth) return
        year = newYear
        month = newMonth
        updatingSelectors = true
        monthSpinner.setSelection(month)
        yearSpinner.setSelection(year - years.first)
        updatingSelectors = false
        updateNavigation()
        if (notify) onMonthChanged(year, month)
    }

    private fun updateNavigation() {
        previousButton.isEnabled = year > years.first || month > Calendar.JANUARY
        nextButton.isEnabled = year < years.last || month < Calendar.DECEMBER
    }
}
