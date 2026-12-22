package com.liquidglass.launcher.glass

import android.graphics.*
import android.graphics.drawable.Drawable
import com.liquidglass.launcher.model.GlassTheme

/**
 * Zero-allocation-per-frame Liquid Glass drawable inspired by refractive crystal UI.
 * Draws: frosted translucent tint, soft top specular sheen, bottom refraction glow,
 * and a multi-stop prismatic hairline border that shifts with device tilt.
 */
class LiquidGlassDrawable(
    var theme: GlassTheme = GlassTheme.DARK_FROST,
    var opacityPercent: Int = 34,
    var cornerRadiusPx: Float = 56f,
    var prismGlintEnabled: Boolean = true,
    var strokeWidthPx: Float = 2.6f,
    var isEmphasized: Boolean = false
) : Drawable() {

    private val rect = RectF()
    private val innerRect = RectF()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val bottomGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val clipPath = Path()

    private var lastW = -1
    private var lastH = -1
    private var glintX = 0f
    private var glintY = 0f
    private var shadersDirty = true

    fun updateStyle(
        theme: GlassTheme,
        opacityPercent: Int,
        cornerRadiusPx: Float,
        prismGlintEnabled: Boolean,
        isEmphasized: Boolean = this.isEmphasized
    ) {
        this.theme = theme
        this.opacityPercent = opacityPercent.coerceIn(10, 85)
        this.cornerRadiusPx = cornerRadiusPx.coerceAtLeast(0f)
        this.prismGlintEnabled = prismGlintEnabled
        this.isEmphasized = isEmphasized
        shadersDirty = true
        invalidateSelf()
    }

    fun setGlintOffset(nx: Float, ny: Float) {
        if (!prismGlintEnabled) return
        val clampedX = nx.coerceIn(-1f, 1f)
        val clampedY = ny.coerceIn(-1f, 1f)
        if (kotlin.math.abs(clampedX - glintX) > 0.02f || kotlin.math.abs(clampedY - glintY) > 0.02f) {
            glintX = clampedX
            glintY = clampedY
            shadersDirty = true
            invalidateSelf()
        }
    }

    private fun rebuildShaders(w: Float, h: Float) {
        val alphaBase = ((opacityPercent / 100f) * 255f).toInt().coerceIn(18, 225)
        val empBoost = if (isEmphasized) 28 else 0

        val (topFill, bottomFill, borderStart, borderMid, borderEnd) = when (theme) {
            GlassTheme.DARK_FROST -> Quint(
                Color.argb((alphaBase + 16 + empBoost).coerceAtMost(235), 255, 255, 255).let {
                    blendTint(Color.argb((alphaBase + 14 + empBoost).coerceAtMost(235), 18, 28, 48), 0x26FFFFFF)
                },
                Color.argb((alphaBase + 4 + empBoost).coerceAtMost(230), 10, 16, 30),
                if (prismGlintEnabled) 0xCCFFFFFF.toInt() else 0x80FFFFFF.toInt(),
                if (prismGlintEnabled) 0x44A5F3FC else 0x28FFFFFF,
                if (prismGlintEnabled) 0x88C4B5FD.toInt() else 0x55FFFFFF
            )
            GlassTheme.LIGHT_CRYSTAL -> Quint(
                Color.argb((alphaBase + 42 + empBoost).coerceAtMost(238), 250, 252, 255),
                Color.argb((alphaBase + 18 + empBoost).coerceAtMost(220), 220, 232, 248),
                0xEEFFFFFF.toInt(),
                0x88FFFFFF.toInt(),
                0xAA93C5FD.toInt()
            )
            GlassTheme.AURORA_GLASS -> Quint(
                Color.argb((alphaBase + 18 + empBoost).coerceAtMost(235), 24, 58, 92),
                Color.argb((alphaBase + 12 + empBoost).coerceAtMost(230), 48, 26, 84),
                0xD95EEAD4.toInt(),
                0x66FFFFFF,
                0xB3A78BFA.toInt()
            )
            GlassTheme.OBSIDIAN_CLEAR -> Quint(
                Color.argb((alphaBase + 22 + empBoost).coerceAtMost(242), 14, 16, 22),
                Color.argb((alphaBase + 30 + empBoost).coerceAtMost(245), 6, 8, 12),
                0x80FFFFFF.toInt(),
                0x22FFFFFF,
                0x5060A5FA
            )
        }

        val shiftX = glintX * w * 0.25f
        val shiftY = glintY * h * 0.20f

        fillPaint.shader = LinearGradient(
            shiftX, shiftY, w + shiftX * 0.3f, h,
            topFill, bottomFill,
            Shader.TileMode.CLAMP
        )

        // Liquid specular top band
        val sheenTopAlpha = if (theme == GlassTheme.LIGHT_CRYSTAL) 0x7A else if (prismGlintEnabled) 0x42 else 0x26
        sheenPaint.shader = LinearGradient(
            0f, 0f, w * 0.25f + shiftX, h * 0.52f,
            intArrayOf(
                Color.argb(sheenTopAlpha, 255, 255, 255),
                Color.argb(sheenTopAlpha / 4, 255, 255, 255),
                0x00FFFFFF
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )

        // Bottom liquid refraction bounce glow
        val bounceColor = when (theme) {
            GlassTheme.AURORA_GLASS -> 0x305EEAD4
            GlassTheme.LIGHT_CRYSTAL -> 0x3AFFFFFF
            GlassTheme.OBSIDIAN_CLEAR -> 0x1A60A5FA
            GlassTheme.DARK_FROST -> 0x2493C5FD
        }
        bottomGlowPaint.shader = LinearGradient(
            0f, h * 0.65f, 0f, h,
            0x00FFFFFF, bounceColor,
            Shader.TileMode.CLAMP
        )

        borderPaint.strokeWidth = strokeWidthPx
        borderPaint.shader = LinearGradient(
            shiftX, shiftY, w + shiftX, h + shiftY,
            intArrayOf(borderStart, borderMid, borderEnd),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )

        shadersDirty = false
    }

    private fun blendTint(base: Int, overlay: Int): Int {
        val oa = Color.alpha(overlay) / 255f
        val r = (Color.red(base) * (1f - oa) + Color.red(overlay) * oa).toInt().coerceIn(0, 255)
        val g = (Color.green(base) * (1f - oa) + Color.green(overlay) * oa).toInt().coerceIn(0, 255)
        val b = (Color.blue(base) * (1f - oa) + Color.blue(overlay) * oa).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(base), r, g, b)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width()
        val h = b.height()
        if (w <= 0 || h <= 0) return

        val halfStroke = strokeWidthPx * 0.5f
        rect.set(b.left + halfStroke, b.top + halfStroke, b.right - halfStroke, b.bottom - halfStroke)
        innerRect.set(rect.left, rect.top, rect.right, rect.bottom)

        if (shadersDirty || lastW != w || lastH != h) {
            lastW = w
            lastH = h
            rebuildShaders(w.toFloat(), h.toFloat())
        }

        val maxR = (minOf(rect.width(), rect.height()) * 0.5f)
        val r = cornerRadiusPx.coerceAtMost(maxR)

        clipPath.reset()
        clipPath.addRoundRect(rect, r, r, Path.Direction.CW)

        // 1. Base frosted liquid fill
        canvas.drawRoundRect(rect, r, r, fillPaint)

        // 2. Top specular sheen + bottom refractive glow
        val save = canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.56f, sheenPaint)
        canvas.drawRect(rect.left, rect.top + rect.height() * 0.62f, rect.right, rect.bottom, bottomGlowPaint)
        canvas.restoreToCount(save)

        // 3. Crisp prismatic hairline rim
        canvas.drawRoundRect(rect, r, r, borderPaint)
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        sheenPaint.alpha = alpha
        bottomGlowPaint.alpha = alpha
        borderPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private data class Quint(
        val topFill: Int,
        val bottomFill: Int,
        val borderStart: Int,
        val borderMid: Int,
        val borderEnd: Int
    )
}
