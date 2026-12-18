package com.example.sensores

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.hypot

class BubbleLevelView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density
    private val gridColor = context.getColor(R.color.instrument_grid)
    private val levelColor = context.getColor(R.color.accent)
    private val tiltColor = context.getColor(R.color.warning)
    private var reading: DigitalLevel.Reading? = null

    internal fun update(reading: DigitalLevel.Reading?) {
        this.reading = reading
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = minOf(width, height) / 2f - 5 * density
        if (radius <= 0f) return

        val centerX = width / 2f
        val centerY = height / 2f
        paint.color = gridColor
        paint.strokeWidth = density
        paint.style = Paint.Style.STROKE
        canvas.drawCircle(centerX, centerY, radius, paint)
        canvas.drawCircle(centerX, centerY, radius * 0.55f, paint)
        canvas.drawCircle(centerX, centerY, radius * 0.20f, paint)
        canvas.drawLine(centerX - radius, centerY, centerX + radius, centerY, paint)
        canvas.drawLine(centerX, centerY - radius, centerX, centerY + radius, paint)

        val sample = reading ?: return
        val bubbleRadius = radius * 0.12f
        val maximumTravel = radius - bubbleRadius - 2 * density
        val angle = hypot(sample.x, sample.y)
        val pixelsPerDegree = maximumTravel / maxOf(15.0, angle)
        val x = centerX + (sample.x * pixelsPerDegree).toFloat()
        val y = centerY - (sample.y * pixelsPerDegree).toFloat()
        paint.style = Paint.Style.FILL
        paint.color = if (sample.isLevel) levelColor else tiltColor
        canvas.drawCircle(x, y, bubbleRadius, paint)
    }
}
