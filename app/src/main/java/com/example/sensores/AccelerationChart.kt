package com.example.sensores

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import kotlin.math.abs
import kotlin.math.ceil

class AccelerationChart(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private val axisColors = intArrayOf(
        context.getColor(R.color.axis_x), context.getColor(R.color.axis_y), context.getColor(R.color.axis_z)
    )
    private val gridColor = context.getColor(R.color.instrument_grid)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.text_secondary)
        textSize = 11 * resources.displayMetrics.scaledDensity
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val paths = Array(3) { Path() }
    private val history = ArrayDeque<Sample>()
    private var newestTime = 0L

    private data class Sample(val time: Long, val x: Float, val y: Float, val z: Float)

    fun addSample(timestamp: Long, values: FloatArray) {
        if (newestTime != 0L && timestamp - newestTime < 25_000_000L) return
        if (!values[0].isFinite() || !values[1].isFinite() || !values[2].isFinite()) return
        newestTime = timestamp
        history.addLast(Sample(timestamp, values[0], values[1], values[2]))
        while (history.isNotEmpty() && timestamp - history.first().time > WINDOW_NANOS) {
            history.removeFirst()
        }
        postInvalidateOnAnimation()
    }

    fun clear() {
        history.clear()
        newestTime = 0L
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val top = labelPaint.textSize
        val bottom = height - labelPaint.textSize * 1.7f
        val right = width - 10 * density
        val peak = history.fold(12f) { current, sample ->
            maxOf(current, abs(sample.x), abs(sample.y), abs(sample.z))
        }
        val scale = ceil(peak / 4).toInt() * 4
        val scaleLabel = "−$scale"
        val left = labelPaint.measureText(scaleLabel) + 10 * density
        if (right <= left || bottom <= top) return

        val middle = (top + bottom) / 2
        linePaint.color = gridColor
        linePaint.strokeWidth = density
        for (column in 0..6) {
            val x = left + (right - left) * column / 6
            canvas.drawLine(x, top, x, bottom, linePaint)
        }
        for ((label, y) in listOf("+$scale" to top, "0" to middle, scaleLabel to bottom)) {
            canvas.drawLine(left, y, right, y, linePaint)
            canvas.drawText(label, 0f, y - (labelPaint.ascent() + labelPaint.descent()) / 2, labelPaint)
        }
        val startLabel = context.getString(R.string.chart_start)
        val nowLabel = context.getString(R.string.chart_now)
        canvas.drawText(startLabel, left, height - 3 * density, labelPaint)
        canvas.drawText(nowLabel, right - labelPaint.measureText(nowLabel), height - 3 * density, labelPaint)

        paths.forEach { it.rewind() }
        history.forEachIndexed { index, sample ->
            val age = (newestTime - sample.time).toFloat() / WINDOW_NANOS
            val x = right - age * (right - left)
            val halfHeight = (bottom - top) / 2
            plot(paths[0], index, x, middle - sample.x / scale * halfHeight)
            plot(paths[1], index, x, middle - sample.y / scale * halfHeight)
            plot(paths[2], index, x, middle - sample.z / scale * halfHeight)
        }
        linePaint.strokeWidth = 2 * density
        paths.forEachIndexed { axis, path ->
            linePaint.color = axisColors[axis]
            canvas.drawPath(path, linePaint)
        }
    }

    private fun plot(path: Path, index: Int, x: Float, y: Float) {
        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }

    private companion object {
        const val WINDOW_NANOS = 6_000_000_000L
    }
}
