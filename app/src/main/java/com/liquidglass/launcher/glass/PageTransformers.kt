package com.liquidglass.launcher.glass

import android.view.View
import androidx.viewpager2.widget.ViewPager2
import com.liquidglass.launcher.model.PageTransition
import kotlin.math.abs

/**
 * 9 silky-smooth, zero-allocation ViewPager2 PageTransformers for 120Hz/144Hz screens.
 */
object PageTransformers {

    fun create(transition: PageTransition): ViewPager2.PageTransformer {
        return ViewPager2.PageTransformer { page, position ->
            val w = page.width.toFloat().coerceAtLeast(1f)
            val h = page.height.toFloat().coerceAtLeast(1f)
            page.cameraDistance = w * 12f

            when (transition) {
                PageTransition.LIQUID_WAVE -> {
                    val absPos = abs(position)
                    if (absPos >= 1f) {
                        page.alpha = 0f
                    } else {
                        page.alpha = 1f - absPos * 0.42f
                        val scale = 0.88f + (1f - absPos) * 0.12f
                        page.scaleX = scale
                        page.scaleY = scale
                        page.rotation = position * -4.2f
                        page.rotationY = position * -16f
                        page.translationX = -position * w * 0.08f
                        page.translationY = absPos * absPos * h * 0.045f
                    }
                }
                PageTransition.CUBE_3D -> {
                    val absPos = abs(position)
                    page.alpha = if (absPos >= 1f) 0f else 1f - absPos * 0.2f
                    page.pivotX = if (position < 0f) w else 0f
                    page.pivotY = h * 0.5f
                    page.rotationY = position * -48f
                    page.rotation = 0f
                    page.scaleX = 1f
                    page.scaleY = 1f
                    page.translationX = 0f
                    page.translationY = 0f
                }
                PageTransition.DEPTH_STACK -> {
                    when {
                        position <= 0f -> {
                            page.alpha = 1f + position * 0.35f
                            page.translationX = 0f
                            page.scaleX = 1f
                            page.scaleY = 1f
                            page.rotation = 0f
                            page.rotationY = 0f
                            page.translationY = 0f
                        }
                        position <= 1f -> {
                            page.alpha = 1f - position
                            page.translationX = -position * w * 0.45f
                            val scale = 0.84f + (1f - position) * 0.16f
                            page.scaleX = scale
                            page.scaleY = scale
                            page.rotation = 0f
                            page.rotationY = 0f
                            page.translationY = 0f
                        }
                        else -> page.alpha = 0f
                    }
                }
                PageTransition.ACCORDION -> {
                    val absPos = abs(position)
                    page.alpha = if (absPos >= 1f) 0f else 1f - absPos * 0.28f
                    page.pivotX = if (position < 0f) 0f else w
                    page.pivotY = h * 0.5f
                    page.scaleX = (1f - absPos).coerceAtLeast(0.05f)
                    page.scaleY = 1f
                    page.rotation = 0f
                    page.rotationY = 0f
                    page.translationX = 0f
                    page.translationY = 0f
                }
                PageTransition.ZOOM_GLASS -> {
                    val absPos = abs(position)
                    if (absPos >= 1f) {
                        page.alpha = 0f
                    } else {
                        val scale = 0.82f + (1f - absPos) * 0.18f
                        page.scaleX = scale
                        page.scaleY = scale
                        page.alpha = 1f - absPos * 0.65f
                        page.translationX = -position * w * 0.14f
                        page.translationY = 0f
                        page.rotation = 0f
                        page.rotationY = 0f
                    }
                }
                PageTransition.PARALLAX -> {
                    val absPos = abs(position)
                    page.alpha = if (absPos >= 1f) 0f else 1f - absPos * 0.22f
                    page.translationX = -position * w * 0.22f
                    page.translationY = 0f
                    page.scaleX = 1f - absPos * 0.04f
                    page.scaleY = 1f - absPos * 0.04f
                    page.rotation = 0f
                    page.rotationY = 0f
                }
                PageTransition.CAROUSEL -> {
                    val absPos = abs(position)
                    page.alpha = if (absPos >= 1f) 0f else 1f - absPos * 0.35f
                    page.pivotX = w * 0.5f
                    page.pivotY = h * 1.45f
                    page.rotation = position * 14f
                    page.rotationY = 0f
                    page.scaleX = 0.94f + (1f - absPos) * 0.06f
                    page.scaleY = 0.94f + (1f - absPos) * 0.06f
                    page.translationX = 0f
                    page.translationY = 0f
                }
                PageTransition.FLIP_CARD -> {
                    val absPos = abs(position)
                    page.alpha = if (absPos >= 0.5f) 0f else 1f - absPos * 0.5f
                    page.pivotX = w * 0.5f
                    page.pivotY = h * 0.5f
                    page.rotationY = position * 140f
                    page.rotation = 0f
                    page.translationX = -position * w
                    page.translationY = 0f
                    val scale = 0.92f + (1f - absPos) * 0.08f
                    page.scaleX = scale
                    page.scaleY = scale
                }
                PageTransition.SIMPLE_SMOOTH -> {
                    page.alpha = 1f
                    page.scaleX = 1f
                    page.scaleY = 1f
                    page.rotation = 0f
                    page.rotationY = 0f
                    page.translationX = 0f
                    page.translationY = 0f
                }
            }
        }
    }
}
