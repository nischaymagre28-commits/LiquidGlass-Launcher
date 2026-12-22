package com.liquidglass.launcher.glass

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import com.liquidglass.launcher.model.AmbientEffect
import com.liquidglass.launcher.model.LauncherPrefs
import com.liquidglass.launcher.model.TouchEffect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Single ultra-lightweight overlay canvas for:
 * - Ambient effects: Glass Bubbles, Starlight Dust, Aurora Glow Waves
 * - Touch ripples: Liquid Drop, Neon Glow, Aurora Ring, Prism Pulse
 * Zero CPU usage when idle & ambient effect is set to NONE.
 */
class AmbientEffectsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private class Particle(
        var x: Float, var y: Float,
        var vx: Float, var vy: Float,
        var radius: Float,
        var alpha: Float,
        var phase: Float,
        var hueIndex: Int
    )

    private class Ripple(
        var x: Float, var y: Float,
        var age: Float, var maxAge: Float,
        var maxRadius: Float,
        var effect: TouchEffect
    )

    private val particles = ArrayList<Particle>(26)
    private val ripples = ArrayList<Ripple>(8)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private var ambientEffect = AmbientEffect.BUBBLES
    private var touchEffect = TouchEffect.LIQUID_DROP
    private var initialized = false
    private var running = false
    private var lastFrameMs = 0L
    private var timeSec = 0f

    private var tiltX = 0f
    private var tiltY = 0f

    private val bubbleColors = intArrayOf(
        0xFF5EEAD4.toInt(), 0xFF60A5FA.toInt(), 0xFFA78BFA.toInt(), 0xFFFFFFFF.toInt()
    )

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        refreshConfig()
    }

    fun refreshConfig() {
        ambientEffect = LauncherPrefs.getAmbientEffect(context)
        touchEffect = LauncherPrefs.getTouchEffect(context)
        particles.clear()
        initialized = false
        if (width > 0 && height > 0) {
            seedParticles(width.toFloat(), height.toFloat())
        }
        invalidate()
    }

    fun setRunning(run: Boolean) {
        running = run
        lastFrameMs = 0L
        if (run && (ambientEffect != AmbientEffect.NONE || ripples.isNotEmpty())) {
            postInvalidateOnAnimation()
        }
    }

    fun setTilt(nx: Float, ny: Float) {
        tiltX = nx
        tiltY = ny
    }

    fun triggerRipple(x: Float, y: Float) {
        if (touchEffect == TouchEffect.NONE) return
        if (ripples.size >= 8) ripples.removeAt(0)
        val density = resources.displayMetrics.density
        ripples.add(
            Ripple(
                x = x,
                y = y,
                age = 0f,
                maxAge = if (touchEffect == TouchEffect.PRISM_PULSE) 0.58f else 0.65f,
                maxRadius = (if (touchEffect == TouchEffect.NEON_GLOW) 92f else 118f) * density,
                effect = touchEffect
            )
        )
        lastFrameMs = 0L
        postInvalidateOnAnimation()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            seedParticles(w.toFloat(), h.toFloat())
        }
    }

    private fun seedParticles(w: Float, h: Float) {
        particles.clear()
        val count = when (ambientEffect) {
            AmbientEffect.BUBBLES -> 14
            AmbientEffect.STARLIGHT -> 26
            AmbientEffect.AURORA_WAVES -> 5
            AmbientEffect.NONE -> 0
        }
        val d = resources.displayMetrics.density
        for (i in 0 until count) {
            val r = when (ambientEffect) {
                AmbientEffect.BUBBLES -> (12f + Random.nextFloat() * 30f) * d
                AmbientEffect.STARLIGHT -> (1.5f + Random.nextFloat() * 3.0f) * d
                AmbientEffect.AURORA_WAVES -> (130f + Random.nextFloat() * 140f) * d
                AmbientEffect.NONE -> 0f
            }
            particles.add(
                Particle(
                    x = Random.nextFloat() * w,
                    y = Random.nextFloat() * h,
                    vx = (Random.nextFloat() - 0.5f) * (if (ambientEffect == AmbientEffect.BUBBLES) 18f else 10f) * d,
                    vy = if (ambientEffect == AmbientEffect.BUBBLES) -(10f + Random.nextFloat() * 20f) * d else (Random.nextFloat() - 0.5f) * 8f * d,
                    radius = r,
                    alpha = 0.25f + Random.nextFloat() * 0.45f,
                    phase = Random.nextFloat() * (2f * PI.toFloat()),
                    hueIndex = i % bubbleColors.size
                )
            )
        }
        initialized = true
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.currentTimeMillis()
        val dt = if (lastFrameMs == 0L) 0.016f else ((now - lastFrameMs) / 1000f).coerceIn(0.001f, 0.05f)
        lastFrameMs = now
        timeSec += dt

        val w = width.toFloat()
        val h = height.toFloat()
        if (!initialized && w > 0 && h > 0) seedParticles(w, h)

        val d = resources.displayMetrics.density
        val parallaxShiftX = tiltX * 22f * d
        val parallaxShiftY = tiltY * 18f * d

        // Draw ambient effects
        when (ambientEffect) {
            AmbientEffect.BUBBLES -> drawBubbles(canvas, w, h, dt, parallaxShiftX, parallaxShiftY, d)
            AmbientEffect.STARLIGHT -> drawStarlight(canvas, w, h, dt, parallaxShiftX * 0.5f, parallaxShiftY * 0.5f)
            AmbientEffect.AURORA_WAVES -> drawAuroraWaves(canvas, w, h, dt, parallaxShiftX, parallaxShiftY)
            AmbientEffect.NONE -> Unit
        }

        // Draw touch ripples
        if (ripples.isNotEmpty()) {
            drawRipples(canvas, dt, d)
        }

        val needsNextFrame = (running && ambientEffect != AmbientEffect.NONE) || ripples.isNotEmpty()
        if (needsNextFrame) {
            postInvalidateOnAnimation()
        }
    }

    private fun drawBubbles(canvas: Canvas, w: Float, h: Float, dt: Float, px: Float, py: Float, d: Float) {
        for (p in particles) {
            p.x += (p.vx + sin(timeSec * 0.7f + p.phase) * 8f * d) * dt
            p.y += p.vy * dt
            if (p.y < -p.radius * 1.4f) {
                p.y = h + p.radius * 1.2f
                p.x = Random.nextFloat() * w
            }
            if (p.x < -p.radius) p.x = w + p.radius
            if (p.x > w + p.radius) p.x = -p.radius

            val cx = p.x + px * (p.radius / (42f * d))
            val cy = p.y + py * (p.radius / (42f * d))
            val col = bubbleColors[p.hueIndex]

            paint.style = Paint.Style.FILL
            paint.color = Color.argb((p.alpha * 34).toInt(), Color.red(col), Color.green(col), Color.blue(col))
            canvas.drawCircle(cx, cy, p.radius, paint)

            strokePaint.strokeWidth = 1.4f * d
            strokePaint.color = Color.argb((p.alpha * 95).toInt(), 255, 255, 255)
            canvas.drawCircle(cx, cy, p.radius, strokePaint)

            // tiny specular bubble highlight
            paint.color = Color.argb((p.alpha * 115).toInt(), 255, 255, 255)
            canvas.drawCircle(cx - p.radius * 0.34f, cy - p.radius * 0.34f, p.radius * 0.22f, paint)
        }
    }

    private fun drawStarlight(canvas: Canvas, w: Float, h: Float, dt: Float, px: Float, py: Float) {
        paint.style = Paint.Style.FILL
        for (p in particles) {
            p.x += p.vx * dt
            p.y += p.vy * dt
            if (p.x < 0f) p.x += w
            if (p.x > w) p.x -= w
            if (p.y < 0f) p.y += h
            if (p.y > h) p.y -= h

            val twinkle = 0.35f + 0.65f * ((sin(timeSec * 2.1f + p.phase) + 1f) * 0.5f)
            val col = bubbleColors[p.hueIndex]
            paint.color = Color.argb((twinkle * p.alpha * 220).toInt(), Color.red(col), Color.green(col), Color.blue(col))
            canvas.drawCircle(p.x + px, p.y + py, p.radius, paint)
        }
    }

    private fun drawAuroraWaves(canvas: Canvas, w: Float, h: Float, dt: Float, px: Float, py: Float) {
        paint.style = Paint.Style.FILL
        for (p in particles) {
            p.phase += dt * 0.4f
            val cx = p.x + cos(p.phase) * w * 0.14f + px
            val cy = p.y + sin(p.phase * 0.8f) * h * 0.08f + py
            val col = bubbleColors[p.hueIndex]
            paint.color = Color.argb(36, Color.red(col), Color.green(col), Color.blue(col))
            canvas.drawCircle(cx, cy, p.radius, paint)
        }
    }

    private fun drawRipples(canvas: Canvas, dt: Float, d: Float) {
        val it = ripples.iterator()
        while (it.hasNext()) {
            val r = it.next()
            r.age += dt
            if (r.age >= r.maxAge) {
                it.remove()
                continue
            }
            val t = (r.age / r.maxAge).coerceIn(0f, 1f)
            val eased = 1f - (1f - t) * (1f - t) * (1f - t)
            val inv = 1f - t
            val rad = r.maxRadius * eased

            when (r.effect) {
                TouchEffect.LIQUID_DROP -> {
                    paint.style = Paint.Style.FILL
                    paint.color = Color.argb((inv * 46).toInt(), 220, 248, 255)
                    canvas.drawCircle(r.x, r.y, rad * 0.72f, paint)

                    strokePaint.strokeWidth = (3.4f * inv + 0.8f) * d
                    strokePaint.color = Color.argb((inv * 210).toInt(), 255, 255, 255)
                    canvas.drawCircle(r.x, r.y, rad, strokePaint)

                    strokePaint.strokeWidth = 1.6f * d
                    strokePaint.color = Color.argb((inv * 150).toInt(), 94, 234, 212)
                    canvas.drawCircle(r.x, r.y, rad * 0.64f, strokePaint)
                }
                TouchEffect.NEON_GLOW -> {
                    paint.style = Paint.Style.FILL
                    paint.color = Color.argb((inv * 88).toInt(), 96, 165, 250)
                    canvas.drawCircle(r.x, r.y, rad * 0.6f, paint)

                    strokePaint.strokeWidth = (4f * inv + 1f) * d
                    strokePaint.color = Color.argb((inv * 235).toInt(), 94, 234, 212)
                    canvas.drawCircle(r.x, r.y, rad, strokePaint)
                }
                TouchEffect.AURORA_RING -> {
                    strokePaint.strokeWidth = (3.2f * inv + 1f) * d
                    strokePaint.color = Color.argb((inv * 200).toInt(), 167, 139, 250)
                    canvas.drawCircle(r.x, r.y, rad, strokePaint)
                    strokePaint.strokeWidth = (1.8f * inv + 0.6f) * d
                    strokePaint.color = Color.argb((inv * 185).toInt(), 94, 234, 212)
                    canvas.drawCircle(r.x, r.y, rad * 0.78f, strokePaint)
                }
                TouchEffect.PRISM_PULSE -> {
                    for (k in 0..2) {
                        val subT = (t - k * 0.1f).coerceIn(0f, 1f)
                        if (subT <= 0f) continue
                        val col = bubbleColors[k]
                        strokePaint.strokeWidth = (2.6f * (1f - subT) + 0.8f) * d
                        strokePaint.color = Color.argb(((1f - subT) * 210).toInt(), Color.red(col), Color.green(col), Color.blue(col))
                        canvas.drawCircle(r.x, r.y, r.maxRadius * subT, strokePaint)
                    }
                }
                TouchEffect.NONE -> Unit
            }
        }
    }
}
