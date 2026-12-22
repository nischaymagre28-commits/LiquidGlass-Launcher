package com.liquidglass.launcher.glass

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.widget.FrameLayout
import com.liquidglass.launcher.model.LauncherPrefs

class LiquidGlassView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    val glassDrawable = LiquidGlassDrawable()
    private var customCornerDp: Float? = null
    private var customEmphasized = false
    private var customOpacityBoost = 0

    init {
        background = glassDrawable
        refreshStyle()
    }

    fun configureGlass(
        cornerRadiusDp: Float? = null,
        emphasized: Boolean = false,
        opacityBoost: Int = 0,
        strokeWidthDp: Float = 1.0f
    ) {
        customCornerDp = cornerRadiusDp
        customEmphasized = emphasized
        customOpacityBoost = opacityBoost
        glassDrawable.strokeWidthPx = dpToPx(strokeWidthDp)
        refreshStyle()
    }

    fun refreshStyle() {
        val ctx = context
        val theme = LauncherPrefs.getGlassTheme(ctx)
        val opacity = (LauncherPrefs.getGlassOpacity(ctx) + customOpacityBoost).coerceIn(10, 88)
        val radiusDp = customCornerDp ?: LauncherPrefs.getCornerRadiusDp(ctx).toFloat()
        val glint = LauncherPrefs.isPrismGlint(ctx)
        glassDrawable.updateStyle(theme, opacity, dpToPx(radiusDp), glint, customEmphasized)
    }

    fun setGlintOffset(nx: Float, ny: Float) {
        glassDrawable.setGlintOffset(nx, ny)
    }

    private fun dpToPx(dp: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics)
}
