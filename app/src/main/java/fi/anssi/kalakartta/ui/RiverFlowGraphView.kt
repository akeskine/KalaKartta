package fi.anssi.kalakartta.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import fi.anssi.kalakartta.utils.RiverFlowObservation
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import fi.anssi.kalakartta.utils.RiverFlowScale
import fi.anssi.kalakartta.utils.RiverFlowSegment
import fi.anssi.kalakartta.utils.RiverFlowSeries
import fi.anssi.kalakartta.utils.formatRiverFlow
import kotlin.math.roundToInt

/** Two calendar months; swiping right moves to earlier dates. */
class RiverFlowGraphView(context: Context, private val onWindowChanged: (Long) -> Unit) : View(context) {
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
    private val missingPaint = Paint(line).apply {
        color = 0xff9e9e9e.toInt()
        pathEffect = DashPathEffect(floatArrayOf(5 * density, 4 * density), 0f)
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private var points = emptyList<RiverFlowObservation>()
    private var segments = emptyList<RiverFlowSegment>()
    private var anchor: Long? = null
    private var timeOffset = 0L
    private var windowDuration = 0L
    private var downOffset = 0L
    private var dragging = false
    private var dragScale: RiverFlowScale? = null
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

    fun setObservations(value: List<RiverFlowObservation>) {
        points = value.sortedBy { it.time }
        segments = RiverFlowSeries.segments(points)
        if (points.isEmpty()) {
            anchor = null
            timeOffset = 0L
            windowDuration = 0L
            dragging = false
            dragScale = null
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

    override fun performClick(): Boolean { super.performClick(); return true }

    private fun scaleForWindow(): RiverFlowScale {
        val (start, end) = bounds()
        val visible = points.filter { it.time in start..end }
        // Also include adjacent samples so an interpolated edge is never clipped by its scale.
        val values = visible.mapNotNull { it.flow } +
            listOfNotNull(points.lastOrNull { it.time < start && it.flow != null }?.flow,
                points.firstOrNull { it.time > end && it.flow != null }?.flow)
        return RiverFlowScale.forValues(values)
    }

    private fun moveWindow(x: Float) {
        val plotWidth = (width - 76 * density).coerceAtLeast(1f)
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
                    dragScale = scaleForWindow()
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
                    dragScale = null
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
                dragScale = null
                activePointer = MotionEvent.INVALID_POINTER_ID
                invalidate()
                return true
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val left = 56 * density
        val right = width - 20 * density
        val top = 20 * density
        val bottom = height - 42 * density
        if (right <= left || bottom <= top) return
        val (start, end) = bounds()
        val visible = points.filter { it.time in start..end }
        val scale = dragScale ?: scaleForWindow()
        fun x(time: Long) = left + ((time - start).toDouble() / (end - start) * (right - left)).toFloat()
        fun y(flow: Double) = bottom - ((bottom - top) * (flow - scale.minimum) / (scale.maximum - scale.minimum)).toFloat()

        text.textAlign = Paint.Align.RIGHT
        canvas.drawText("m³/s", left - 7 * density, top - 6 * density, text)
        val tickCount = ((scale.maximum - scale.minimum) / scale.step).roundToInt()
        for (index in 0..tickCount) {
            val value = scale.minimum + index * scale.step
            canvas.drawLine(left, y(value), right, y(value), grid)
            canvas.drawText(formatRiverFlow(value), left - 7 * density, y(value) + text.textSize / 3, text)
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
        segments.forEach { segment ->
            val a = segment.first
            val b = segment.last
            if (b.time >= start && a.time <= end) {
                canvas.drawLine(x(a.time), y(a.flow!!), x(b.time), y(b.flow!!), if (segment.missing) missingPaint else line)
            }
        }
        dot.color = line.color
        visible.forEach { point ->
            point.flow?.let { canvas.drawCircle(x(point.time), y(it), 2.5f * density, dot) }
        }
        canvas.restoreToCount(saved)
        val firstYear = calendar(start).get(Calendar.YEAR)
        val lastYear = calendar(end).get(Calendar.YEAR)
        canvas.drawText(if (firstYear == lastYear) "$firstYear" else "$firstYear – $lastYear", (left + right) / 2, height - 6 * density, text)
        if (visible.none { it.flow != null } && anchor != null) canvas.drawText("Ei havaintoja tältä ajalta", (left + right) / 2, (top + bottom) / 2, text)
    }
}
