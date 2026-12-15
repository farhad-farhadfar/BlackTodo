package com.blacktodo

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator

/** 7-day "done" chart for the stats dialog; bars grow from the baseline. */
class StatsView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 10f * density
        color = context.getColor(R.color.text_secondary)
    }
    private val accent = context.getColor(R.color.accent)
    private val rect = RectF()
    private val labels = arrayOf("", "", "", "", "", "", "")
    private var values = IntArray(7)
    private var maxValue = 1
    private var grow = 1f
    private var animator: ValueAnimator? = null

    fun setData(values: IntArray, labels: Array<String>, animate: Boolean) {
        this.values = values.copyOf()
        this.maxValue = values.maxOrNull()?.coerceAtLeast(1) ?: 1
        for (i in 0 until minOf(7, labels.size)) this.labels[i] = labels[i]
        animator?.cancel()
        if (!animate) {
            grow = 1f
            invalidate()
            return
        }
        grow = 0f
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 520
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                grow = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = (150f * density).toInt()
        setMeasuredDimension(resolveSize((280f * density).toInt(), widthMeasureSpec), resolveSize(height, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val labelArea = 22f * density
        val topArea = 18f * density
        val baseline = height - labelArea
        val chartTop = topArea
        val chartHeight = (baseline - chartTop).coerceAtLeast(1f)
        val gap = 10f * density
        val slot = (width - gap * 8f) / 7f
        val barWidth = slot.coerceAtMost(26f * density)

        for (i in 0 until 7) {
            val centerX = gap + i * (slot + gap) + slot / 2f
            val value = values[i]
            val fraction = if (value <= 0) 0f else (value.toFloat() / maxValue) * grow
            val h = (chartHeight * fraction).coerceAtLeast(if (value > 0 && grow > 0.05f) 4f * density else 0f)
            if (h > 0f) {
                rect.set(centerX - barWidth / 2f, baseline - h, centerX + barWidth / 2f, baseline)
                bar.color = if (i == 6) accent else accent
                bar.alpha = if (i == 6) 255 else 110
                canvas.drawRoundRect(rect, barWidth / 2f, barWidth / 2f, bar)
                if (value > 0 && grow > 0.6f) {
                    text.color = context.getColor(R.color.text_secondary)
                    canvas.drawText(value.toString(), centerX, baseline - h - 5f * density, text)
                }
            }
            text.color = context.getColor(R.color.text_secondary)
            canvas.drawText(labels[i], centerX, baseline + 16f * density, text)
        }
    }
}
