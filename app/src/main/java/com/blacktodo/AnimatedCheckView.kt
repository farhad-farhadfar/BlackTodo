package com.blacktodo

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator

/**
 * Animated checkbox: the ring fills, then the tick draws itself left to right.
 * Self-contained (framework-only), 48dp hit area, 26dp visible circle.
 */
class AnimatedCheckView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    var onCheckedChange: ((Boolean) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val ringStroke = 1.4f * density
    private val tickStroke = 2.6f * density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ring = RectF()
    private val tick = Path()

    private val accent = context.getColor(R.color.accent)
    private val offFill = context.getColor(R.color.check_off_fill)
    private val offStroke = context.getColor(R.color.check_off_stroke)

    private var checked = false
    private var progress = 0f
    private var animator: ValueAnimator? = null

    init {
        isClickable = true
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        setOnClickListener { toggle() }
    }

    fun setChecked(checked: Boolean, animate: Boolean = false) {
        if (this.checked == checked && !animate) return
        this.checked = checked
        animator?.cancel()
        if (!animate) {
            progress = if (checked) 1f else 0f
            invalidate()
            return
        }
        animator = ValueAnimator.ofFloat(progress, if (checked) 1f else 0f).apply {
            duration = if (checked) 260 else 180
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun toggle() {
        val next = !checked
        setChecked(next, true)
        onCheckedChange?.invoke(next)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = (48f * density).toInt()
        setMeasuredDimension(resolveSize(size, widthMeasureSpec), resolveSize(size, heightMeasureSpec))
    }

    override fun draw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val radius = 13f * density

        ring.set(cx - radius, cy - radius, cx + radius, cy + radius)

        // off-state circle (fades out as it fills)
        fill.color = offFill
        fill.alpha = ((1f - progress) * Color.alpha(offFill)).toInt().coerceIn(0, 255)
        canvas.drawCircle(cx, cy, radius, fill)
        paint.color = offStroke
        paint.alpha = ((1f - progress) * Color.alpha(offStroke)).toInt().coerceIn(0, 255)
        paint.strokeWidth = ringStroke
        canvas.drawCircle(cx, cy, radius, paint)

        // on-state accent disc, springs in with progress
        if (progress > 0f) {
            val scale = 0.65f + 0.35f * progress
            fill.color = accent
            fill.alpha = (progress * 255).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, cy, radius * scale, fill)

            // tick draws itself: first leg then second, eased
            val p = progress.coerceIn(0f, 1f)
            val x1 = cx - 5.6f * density
            val y1 = cy + 0.2f * density
            val x2 = cx - 1.8f * density
            val y2 = cy + 4.2f * density
            val x3 = cx + 6.2f * density
            val y3 = cy - 4.4f * density
            tick.reset()
            tick.moveTo(x1, y1)
            if (p < 0.4f) {
                val t = p / 0.4f
                tick.lineTo(x1 + (x2 - x1) * t, y1 + (y2 - y1) * t)
            } else {
                tick.lineTo(x2, y2)
                val t = ((p - 0.4f) / 0.6f).coerceIn(0f, 1f)
                tick.lineTo(x2 + (x3 - x2) * t, y2 + (y3 - y2) * t)
            }
            paint.color = Color.WHITE
            paint.alpha = (p * 255).toInt().coerceIn(0, 255)
            paint.strokeWidth = tickStroke
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            canvas.drawPath(tick, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> animate().scaleX(0.88f).scaleY(0.88f).setDuration(90).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                animate().scaleX(1f).scaleY(1f).setDuration(120).start()
        }
        return super.onTouchEvent(event)
    }
}
