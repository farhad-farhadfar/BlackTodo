package com.blacktodo

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.AttributeSet
import android.view.View

/**
 * Liquid-glass page background: three soft radial gradient blobs.
 * The gradients themselves are already soft; on API 31+ a one-time RenderEffect
 * blur is applied to this whole view (never to list items — INV-4).
 */
class GlassBackgroundView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private class Blob(val cx: Float, val cy: Float, val radius: Float, val colorRes: Int) {
        var gradient: RadialGradient? = null
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    }

    private val blobs = listOf(
        Blob(0.12f, 0.08f, 0.65f, R.color.blob_1),
        Blob(0.95f, 0.35f, 0.60f, R.color.blob_2),
        Blob(0.30f, 1.00f, 0.55f, R.color.blob_3)
    )

    private val pagePaint = Paint()

    init {
        if (Build.VERSION.SDK_INT >= 31) {
            setRenderEffect(RenderEffect.createBlurEffect(28f, 28f, Shader.TileMode.CLAMP))
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w == 0 || h == 0) return
        val max = Math.max(w, h).toFloat()
        for (blob in blobs) {
            val color = context.getColor(blob.colorRes)
            val faded = Color.argb(0, Color.red(color), Color.green(color), Color.blue(color))
            blob.gradient = RadialGradient(
                blob.cx * w, blob.cy * h, blob.radius * max,
                intArrayOf(color, faded),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            blob.paint.shader = blob.gradient
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(context.getColor(R.color.page))
        for (blob in blobs) {
            blob.gradient?.let {
                canvas.drawCircle(blob.cx * width, blob.cy * height, blob.radius * Math.max(width, height), blob.paint)
            }
        }
    }
}
