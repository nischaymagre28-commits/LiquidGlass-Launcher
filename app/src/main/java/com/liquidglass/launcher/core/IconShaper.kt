package com.liquidglass.launcher.core

import android.graphics.*
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import com.liquidglass.launcher.model.IconShape
import kotlin.math.cos
import kotlin.math.sin

object IconShaper {

    fun createShapedIcon(
        drawable: Drawable,
        sizePx: Int,
        shape: IconShape,
        addGlassRim: Boolean = true
    ): Bitmap {
        val s = sizePx.coerceIn(48, 220)
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // Render raw icon onto a temp bitmap with clean padding for non-adaptive icons
        val src = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val srcCanvas = Canvas(src)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
            drawable.setBounds(0, 0, s, s)
            drawable.draw(srcCanvas)
        } else if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            val pad = (s * 0.08f).toInt()
            // Subtle frosted backdrop behind legacy non-square icons
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x28FFFFFF
            }
            srcCanvas.drawRect(0f, 0f, s.toFloat(), s.toFloat(), bgPaint)
            drawable.setBounds(pad, pad, s - pad, s - pad)
            drawable.draw(srcCanvas)
        } else {
            drawable.setBounds(0, 0, s, s)
            drawable.draw(srcCanvas)
        }

        // Clip into desired icon shape using PorterDuff SRC_IN (super fast hardware-friendly bitmap)
        val path = buildShapePath(s.toFloat(), shape)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawPath(path, maskPaint)

        val xferPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            isFilterBitmap = true
        }
        canvas.drawBitmap(src, 0f, 0f, xferPaint)
        xferPaint.xfermode = null
        src.recycle()

        if (addGlassRim) {
            // Top subtle specular sheen inside the icon for Liquid Glass cohesive look
            val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, s * 0.48f,
                    intArrayOf(0x46FFFFFF, 0x10FFFFFF, 0x00FFFFFF),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                style = Paint.Style.FILL
            }
            canvas.save()
            canvas.clipPath(path)
            canvas.drawRect(0f, 0f, s.toFloat(), s * 0.48f, sheenPaint)
            canvas.restore()

            // Hairline crystal rim highlight
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (s * 0.028f).coerceAtLeast(1.5f)
                shader = LinearGradient(
                    0f, 0f, s.toFloat(), s.toFloat(),
                    intArrayOf(0xB8FFFFFF.toInt(), 0x30FFFFFF, 0x55A5F3FC),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(path, rimPaint)
        }

        return out
    }

    private fun buildShapePath(size: Float, shape: IconShape): Path {
        val path = Path()
        val inset = size * 0.02f
        val left = inset
        val top = inset
        val right = size - inset
        val bottom = size - inset
        val w = right - left
        val h = bottom - top
        val cx = size / 2f
        val cy = size / 2f

        when (shape) {
            IconShape.CIRCLE -> {
                path.addOval(left, top, right, bottom, Path.Direction.CW)
            }
            IconShape.ROUNDED -> {
                val r = w * 0.24f
                path.addRoundRect(left, top, right, bottom, r, r, Path.Direction.CW)
            }
            IconShape.SQUIRCLE -> {
                val r = w * 0.34f
                path.moveTo(cx, top)
                path.cubicTo(right - r * 0.15f, top, right, top + r * 0.15f, right, cy)
                path.cubicTo(right, bottom - r * 0.15f, right - r * 0.15f, bottom, cx, bottom)
                path.cubicTo(left + r * 0.15f, bottom, left, bottom - r * 0.15f, left, cy)
                path.cubicTo(left, top + r * 0.15f, left + r * 0.15f, top, cx, top)
                path.close()
            }
            IconShape.TEARDROP -> {
                val radii = floatArrayOf(
                    w * 0.48f, h * 0.48f,
                    w * 0.48f, h * 0.48f,
                    w * 0.14f, h * 0.14f,
                    w * 0.48f, h * 0.48f
                )
                path.addRoundRect(RectF(left, top, right, bottom), radii, Path.Direction.CW)
            }
            IconShape.HEXAGON -> {
                val radius = w * 0.50f
                for (i in 0 until 6) {
                    val angle = Math.toRadians((60 * i - 30).toDouble())
                    val px = cx + (radius * cos(angle)).toFloat()
                    val py = cy + (radius * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
        }
        return path
    }
}
