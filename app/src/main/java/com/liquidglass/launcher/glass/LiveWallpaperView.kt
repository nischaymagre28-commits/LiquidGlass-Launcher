package com.liquidglass.launcher.glass

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import com.liquidglass.launcher.model.LauncherPrefs
import com.liquidglass.launcher.model.WallpaperMode
import kotlin.math.cos
import kotlin.math.sin

/**
 * Built-in smooth animated Liquid Glass gradients.
 * Stays completely GONE when WallpaperMode.SYSTEM is selected so the user's real wallpaper shows transparently.
 */
class LiveWallpaperView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var mode = WallpaperMode.SYSTEM
    private var running = false
    private var timeSec = 0f
    private var lastMs = 0L
    private var tiltX = 0f
    private var tiltY = 0f
    private var isTurbo = false

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        refreshMode()
    }

    fun refreshMode() {
        mode = LauncherPrefs.getWallpaperMode(context)
        isTurbo = LauncherPrefs.getPerformanceMode(context) == com.liquidglass.launcher.model.PerformanceMode.TURBO
        visibility = if (mode == WallpaperMode.SYSTEM) GONE else VISIBLE
        lastMs = 0L
        invalidate()
    }

    fun setRunning(run: Boolean) {
        running = run
        lastMs = 0L
        if (run && mode != WallpaperMode.SYSTEM) {
            postInvalidateOnAnimation()
        }
    }

    fun setTilt(nx: Float, ny: Float) {
        tiltX = nx
        tiltY = ny
    }

    override fun onDraw(canvas: Canvas) {
        if (mode == WallpaperMode.SYSTEM) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val now = System.currentTimeMillis()
        val dt = if (lastMs == 0L) 0.016f else ((now - lastMs) / 1000f).coerceIn(0.001f, 0.05f)
        lastMs = now
        timeSec += dt * 0.45f

        val (cTop, cBot, orb1, orb2, orb3) = when (mode) {
            WallpaperMode.LIQUID_AURORA -> Palette(0xFF071226.toInt(), 0xFF141838.toInt(), 0x555EEAD4, 0x556366F1, 0x4838BDF8)
            WallpaperMode.CRYSTAL_OCEAN -> Palette(0xFF031926.toInt(), 0xFF0B3C5D.toInt(), 0x6022D3EE, 0x482DD4BF, 0x403B82F6)
            WallpaperMode.SUNSET_PRISM -> Palette(0xFF1A0B2E.toInt(), 0xFF3E1833.toInt(), 0x58FB7185, 0x55F59E0B, 0x50A78BFA)
            WallpaperMode.MIDNIGHT_OBSIDIAN -> Palette(0xFF000000.toInt(), 0xFF050811.toInt(), 0x2638BDF8, 0x24A78BFA, 0x1A5EEAD4)
            WallpaperMode.PEARL_MIST -> Palette(0xFFE0ECFF.toInt(), 0xFFF5E8FF.toInt(), 0x7093C5FD, 0x60F9A8D4, 0x66A5F3FC)
            WallpaperMode.SYSTEM -> return
        }

        bgPaint.shader = LinearGradient(0f, 0f, w, h, cTop, cBot, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        val ox = tiltX * w * 0.06f
        val oy = tiltY * h * 0.04f

        drawSoftOrb(canvas, w * (0.25f + 0.14f * sin(timeSec)) + ox, h * (0.22f + 0.08f * cos(timeSec * 0.9f)) + oy, w * 0.72f, orb1)
        drawSoftOrb(canvas, w * (0.78f + 0.12f * cos(timeSec * 0.7f)) - ox, h * (0.48f + 0.10f * sin(timeSec * 1.1f)) - oy, w * 0.68f, orb2)
        drawSoftOrb(canvas, w * (0.46f + 0.18f * sin(timeSec * 0.6f + 1.5f)) + ox * 0.5f, h * (0.82f + 0.07f * cos(timeSec)) + oy * 0.5f, w * 0.76f, orb3)

        if (running && mode != WallpaperMode.SYSTEM && !isTurbo) {
            postInvalidateOnAnimation()
        }
    }

    private fun drawSoftOrb(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        orbPaint.shader = RadialGradient(
            cx, cy, radius,
            color, Color.argb(0, Color.red(color), Color.green(color), Color.blue(color)),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, radius, orbPaint)
    }

    private data class Palette(val top: Int, val bot: Int, val orb1: Int, val orb2: Int, val orb3: Int)
}
