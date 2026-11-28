package fi.anssi.kalakartta.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import fi.anssi.kalakartta.utils.IceObservation
import fi.anssi.kalakartta.utils.IceMeasurement
import fi.anssi.kalakartta.utils.IceObservationSeries
import fi.anssi.kalakartta.utils.IceSegment
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.ceil

/** Two calendar months; swiping right moves to earlier dates. */
class IceObservationGraphView(context: Context, private val onWindowChanged: (Long) -> Unit) : View(context) {
    private val density = resources.displayMetrics.density
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val typed = android.util.TypedValue()
        context.theme.resolveAttribute(android.R.attr.textColorPrimary, typed, true)
        color = if (typed.resourceId != 0) context.getColorStateList(typed.resourceId).defaultColor else typed.data
        textSize = 10 * resources.displayMetrics.scaledDensity
    }
    private val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x88d32f2f.toInt(); strokeWidth = density; style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(4 * density, 4 * density), 0f)
    }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xff2196f3.toInt(); strokeWidth = 2 * density; style = Paint.Style.STROKE
    }
    private val seriesPaints = IceMeasurement.entries.associateWith { measurement ->
        Paint(line).apply {
            color = measurement.color
            strokeWidth = (if (measurement == IceMeasurement.TOTAL) 3.5f else 1.7f) * density
        }
    }
    private val missingPaint = Paint(line).apply {
        color = 0xff9e9e9e.toInt()
        pathEffect = DashPathEffect(floatArrayOf(5 * density, 4 * density), 0f)
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private var measurements = emptyList<IceMeasurement>()
    private var segments = emptyMap<IceMeasurement, List<IceSegment>>()
    private var points = emptyList<IceObservation>()
    private var anchor: Long? = null
    private var timeOffset = 0L
    private var windowDuration = 0L
    private var downOffset = 0L
    private var dragging = false
    private var dragMaximum: Int? = null
    private var activePointer = MotionEvent.INVALID_POINTER_ID
    private var downX = 0f
    private var downY = 0f
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    private fun calendar(time: Long) = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = time }
    private fun bounds(): Pair<Long, Long> {
        val end = (anchor ?: System.currentTimeMillis()) - timeOffset
        val duration = if (windowDuration > 0) windowDuration else {
            end - calendar(end).apply { add(Calendar.MONTH, -2) }.timeInMillis
        }
        return end - duration to end
    }

    fun setObservations(value: List<IceObservation>) {
        points = value.sortedBy { it.time }
        measurements = IceMeasurement.entries.filter { type -> points.any { (it.values[type] ?: -1) >= 0 } }
        segments = measurements.filter { it.centimeters }.associateWith { IceObservationSeries.segments(points, it) }
        if (points.isEmpty()) {
            anchor = null
            timeOffset = 0L
            windowDuration = 0L
            dragging = false
            dragMaximum = null
            activePointer = MotionEvent.INVALID_POINTER_ID
            parent?.requestDisallowInterceptTouchEvent(false)
        }
        else if (anchor == null) {
            val end = calendar(points.last().time).apply { add(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
            anchor = end
            windowDuration = end - calendar(end).apply { add(Calendar.MONTH, -2) }.timeInMillis
        }
        invalidate()
    }

    fun visibleStart(): Long = bounds().first
    fun availableMeasurements(): List<IceMeasurement> = measurements

    override fun performClick(): Boolean { super.performClick(); return true }

    private fun maximumForWindow(): Int {
        val (start, end) = bounds()
        val maximum = points.asSequence().filter { it.time in start..end }
            .flatMap { it.values.asSequence() }.filter { it.key.centimeters }.maxOfOrNull { it.value } ?: 0
        return maxOf(50, ceil(maximum / 10.0).toInt() * 10)
    }

    private fun moveWindow(x: Float) {
        val plotWidth = (width - 58 * density).coerceAtLeast(1f)
        // Keep the time scale constant so each observation tracks the finger one to one.
        val delta = ((x - downX).toDouble() / plotWidth * windowDuration).toLong()
        timeOffset = (downOffset + delta).coerceAtLeast(0L)
        postInvalidateOnAnimation()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointer = event.getPointerId(0)
                downX = event.x
                downY = event.y
                downOffset = timeOffset
                dragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(activePointer)
                if (index < 0) return true
                val x = event.getX(index)
                val y = event.getY(index)
                if (!dragging && anchor != null && abs(x - downX) > slop && abs(x - downX) > abs(y - downY)) {
                    dragging = true
                    dragMaximum = maximumForWindow()
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                if (dragging) moveWindow(x)
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == activePointer) {
                    val next = if (event.actionIndex == 0) 1 else 0
                    activePointer = event.getPointerId(next)
                    downX = event.getX(next)
                    downY = event.getY(next)
                    downOffset = timeOffset
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (dragging) {
                    moveWindow(event.x)
                    dragging = false
                    dragMaximum = null
                    invalidate()
                    onWindowChanged(visibleStart())
                } else performClick()
                activePointer = MotionEvent.INVALID_POINTER_ID
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (dragging) timeOffset = downOffset
                dragging = false
                dragMaximum = null
                activePointer = MotionEvent.INVALID_POINTER_ID
                invalidate()
                return true
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val left = 38 * density
        val right = width - 20 * density
        val top = 20 * density
        val bottom = height - 42 * density
        if (right <= left || bottom <= top) return
        val (start, end) = bounds()
        val visible = points.filter { it.time in start..end }
        val maximum = dragMaximum ?: maximumForWindow()
        fun x(time: Long) = left + ((time - start).toDouble() / (end - start) * (right - left)).toFloat()
        fun y(cm: Int) = bottom - (bottom - top) * cm / maximum

        text.textAlign = Paint.Align.RIGHT
        canvas.drawText("cm", left - 7 * density, top - 6 * density, text)
        for (cm in 0..maximum step 10) {
            canvas.drawLine(left, y(cm), right, y(cm), grid)
            canvas.drawText(cm.toString(), left - 7 * density, y(cm) + text.textSize / 3, text)
        }
        text.textAlign = Paint.Align.CENTER
        val tick = calendar(start).apply { set(Calendar.DAY_OF_MONTH, 1) }
        while (tick.timeInMillis <= end) {
            if (tick.timeInMillis >= start) {
                val at = x(tick.timeInMillis)
                canvas.drawLine(at, top, at, bottom, grid)
                canvas.drawText("${tick.get(Calendar.DAY_OF_MONTH)}.${tick.get(Calendar.MONTH) + 1}.", at, bottom + 16 * density, text)
            }
            if (tick.get(Calendar.DAY_OF_MONTH) == 1) tick.set(Calendar.DAY_OF_MONTH, 15)
            else { tick.set(Calendar.DAY_OF_MONTH, 1); tick.add(Calendar.MONTH, 1) }
        }
        canvas.drawLine(left, top, left, bottom, text)
        canvas.drawLine(left, bottom, right, bottom, text)
        val saved = canvas.save()
        canvas.clipRect(left, top - 3 * density, right, bottom + density)
        measurements.filter { it.centimeters }.forEach { measurement ->
            val paint = seriesPaints.getValue(measurement)
            missingPaint.strokeWidth = paint.strokeWidth
            segments[measurement].orEmpty().filter { it.last.time >= start && it.first.time <= end }.forEach { segment ->
                val firstValue = segment.first.values.getValue(measurement)
                val lastValue = segment.last.values.getValue(measurement)
                canvas.drawLine(x(segment.first.time), y(firstValue), x(segment.last.time), y(lastValue),
                    if (segment.missing) missingPaint else paint)
            }
            dot.color = measurement.color
            visible.forEach { point ->
                point.values[measurement]?.takeIf { it >= 0 }?.let { cm ->
                    canvas.drawCircle(x(point.time), y(cm), 2.5f * density, dot)
                }
            }
        }
        dot.color = IceMeasurement.WEAK.color
        visible.filter { it.values.containsKey(IceMeasurement.WEAK) }.forEach { point ->
            val at = x(point.time)
            val marker = Path().apply {
                moveTo(at, top + 2 * density)
                lineTo(at - 4 * density, top + 9 * density)
                lineTo(at + 4 * density, top + 9 * density)
                close()
            }
            canvas.drawPath(marker, dot)
        }
        canvas.restoreToCount(saved)
        val firstYear = calendar(start).get(Calendar.YEAR)
        val lastYear = calendar(end).get(Calendar.YEAR)
        canvas.drawText(if (firstYear == lastYear) "$firstYear" else "$firstYear – $lastYear", (left + right) / 2, height - 6 * density, text)
        if (visible.isEmpty() && anchor != null) canvas.drawText("Ei havaintoja tältä ajalta", (left + right) / 2, (top + bottom) / 2, text)
    }
}
