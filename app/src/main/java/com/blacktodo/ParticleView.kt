package com.blacktodo

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.max
import kotlin.random.Random

/**
 * One-shot celebration: a burst of glass-colored particles falls from the top
 * and fades. INV-4/INV-5: alpha/translate only, self-terminating by 1500 ms,
 * zero idle cost when not running (GONE + no invalidate loop).
 */
class ParticleView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private class Particle(
        var x: Float, var y: Float,
        val vx: Float, val vy: Float,
        val size: Float, val color: Int,
        val bornAt: Long, val lifeMs: Long
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var particles: List<Particle> = emptyList()
    private val colors: IntArray by lazy {
        intArrayOf(
            context.getColor(R.color.celebration_1),
            context.getColor(R.color.celebration_2),
            context.getColor(R.color.celebration_3),
            context.getColor(R.color.text_primary)
        )
    }

    fun celebrate() {
        if (particles.isNotEmpty() || width == 0) return
        val now = System.currentTimeMillis()
        val max = max(width, height).toFloat()
        particles = List(42) {
            Particle(
                x = Random.nextFloat() * width,
                y = -(Random.nextFloat() * 0.15f + 0.02f) * height,
                vx = (Random.nextFloat() - 0.5f) * 0.10f * max / 500f,
                vy = 0.55f + Random.nextFloat() * 0.55f,
                size = 5f + Random.nextFloat() * 7f,
                color = colors[Random.nextInt(colors.size)],
                bornAt = now + Random.nextLong(0, 250),
                lifeMs = 900 + Random.nextLong(0, 500)
            )
        }
        visibility = VISIBLE
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        if (particles.isEmpty()) return
        val now = System.currentTimeMillis()
        val alive = ArrayList<Particle>(particles.size)
        for (p in particles) {
            if (now < p.bornAt) { alive.add(p); continue }
            val age = (now - p.bornAt).toFloat()
            if (age > p.lifeMs) continue
            val progress = age / p.lifeMs
            val x = p.x + p.vx * age
            val y = p.y + p.vy * age
            paint.color = p.color
            paint.alpha = ((1f - progress) * 255).toInt()
            canvas.drawCircle(x, y, p.size * (1f - 0.35f * progress), paint)
            alive.add(p)
        }
        particles = alive
        if (particles.isNotEmpty()) {
            postInvalidateOnAnimation()
        } else {
            visibility = GONE
        }
    }
}
