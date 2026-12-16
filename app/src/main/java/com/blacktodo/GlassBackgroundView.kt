package com.blacktodo

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/**
 * Minimal page background: flat page colour with one faint glow at the top.
 * No blur effect (INV-4: one-time, cheap, never per-frame).
 */
class GlassBackgroundView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pageColor = context.getColor(R.color.page)
    private val glowColor = context.getColor(R.color.blob_1)
    private var shader: RadialGradient? = null

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w == 0 || h == 0) return
        val faded = Color.argb(0, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor))
        shader = RadialGradient(
            w * 0.5f, -h * 0.04f, Math.max(w, h) * 0.62f,
            intArrayOf(glowColor, faded),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        paint.shader = shader
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(pageColor)
        if (shader != null) canvas.drawPaint(paint)
    }
}
