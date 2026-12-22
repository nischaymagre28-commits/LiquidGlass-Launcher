package com.liquidglass.launcher.model

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build

enum class PerformanceMode(val id: String, val label: String, val desc: String) {
    ULTRA("ultra", "Ultra Liquid", "Full blur, particles, gyro sheen & springs (Pixel 10a / Flagship)"),
    BALANCED("balanced", "Balanced Glass", "Smooth cached frost + light effects (Great everywhere)"),
    TURBO("turbo", "Lag-Fix Turbo 144Hz", "Zero live blur overhead, max FPS & battery (Realme C83 / 4GB RAM)")
}

enum class GlassTheme(val id: String, val label: String) {
    DARK_FROST("dark_frost", "Dark Frosted"),
    LIGHT_CRYSTAL("light_crystal", "Light Crystal"),
    AURORA_GLASS("aurora_glass", "Aurora Prism"),
    OBSIDIAN_CLEAR("obsidian_clear", "Obsidian AMOLED")
}

enum class PageTransition(val id: String, val label: String) {
    LIQUID_WAVE("liquid_wave", "Liquid Wave"),
    CUBE_3D("cube_3d", "Cube 3D"),
    DEPTH_STACK("depth_stack", "Depth Stack"),
    ACCORDION("accordion", "Accordion Fold"),
    ZOOM_GLASS("zoom_glass", "Zoom Glass"),
    PARALLAX("parallax", "Parallax Glide"),
    CAROUSEL("carousel", "Carousel Arc"),
    FLIP_CARD("flip_card", "Flip Card"),
    SIMPLE_SMOOTH("simple", "Simple Turbo")
}

enum class TouchEffect(val id: String, val label: String) {
    LIQUID_DROP("liquid_drop", "Liquid Drop"),
    NEON_GLOW("neon_glow", "Neon Glow"),
    AURORA_RING("aurora_ring", "Aurora Ring"),
    PRISM_PULSE("prism_pulse", "Prism Pulse"),
    NONE("none", "Off (Fastest)")
}

enum class AmbientEffect(val id: String, val label: String) {
    BUBBLES("bubbles", "Glass Bubbles"),
    STARLIGHT("starlight", "Starlight Dust"),
    AURORA_WAVES("aurora_waves", "Aurora Glow"),
    NONE("none", "Off (Battery Saver)")
}

enum class IconShape(val id: String, val label: String) {
    SQUIRCLE("squircle", "Squircle"),
    CIRCLE("circle", "Circle"),
    TEARDROP("teardrop", "Liquid Drop"),
    ROUNDED("rounded", "Rounded"),
    HEXAGON("hexagon", "Hexagon")
}

enum class WallpaperMode(val id: String, val label: String) {
    SYSTEM("system", "Transparent (Phone Wallpaper)"),
    LIQUID_AURORA("liquid_aurora", "Liquid Aurora"),
    CRYSTAL_OCEAN("crystal_ocean", "Crystal Ocean"),
    SUNSET_PRISM("sunset_prism", "Sunset Prism"),
    MIDNIGHT_OBSIDIAN("obsidian", "Midnight AMOLED"),
    PEARL_MIST("pearl_mist", "Pearl Mist")
}

enum class LaunchAnim(val id: String, val label: String) {
    SPRING_ZOOM("spring", "Spring Liquid Zoom"),
    FADE_GLIDE("fade", "Soft Fade Glide"),
    INSTANT("instant", "Instant (Zero Lag)")
}

enum class RefreshRateMode(val id: String, val label: String) {
    MAX("max", "Max Smooth (120/144Hz)"),
    AUTO("auto", "System Auto"),
    SAVER("saver", "60Hz Battery Saver")
}

object LauncherPrefs {
    private const val PREF_NAME = "liquid_glass_prefs"

    private const val KEY_AUTO_CONFIGURED = "auto_configured_v1"
    private const val KEY_PERF_MODE = "perf_mode"
    private const val KEY_GLASS_THEME = "glass_theme"
    private const val KEY_GLASS_OPACITY = "glass_opacity"       // 10..85 (%)
    private const val KEY_CORNER_RADIUS = "corner_radius"       // 12..34 (dp)
    private const val KEY_TRANSITION = "page_transition"
    private const val KEY_TOUCH_EFFECT = "touch_effect"
    private const val KEY_AMBIENT_EFFECT = "ambient_effect"
    private const val KEY_ICON_SHAPE = "icon_shape"
    private const val KEY_ICON_SIZE_DP = "icon_size_dp"         // 44..66
    private const val KEY_GRID_COLS = "grid_cols"               // 4 or 5
    private const val KEY_GRID_ROWS = "grid_rows"               // 4, 5, or 6
    private const val KEY_SHOW_LABELS = "show_labels"
    private const val KEY_SHOW_CLOCK = "show_clock"
    private const val KEY_SHOW_QUICK_BAR = "show_quick_bar"
    private const val KEY_GYRO_PARALLAX = "gyro_parallax"
    private const val KEY_WALLPAPER_MODE = "wallpaper_mode"
    private const val KEY_LAUNCH_ANIM = "launch_anim"
    private const val KEY_REFRESH_RATE = "refresh_rate_mode"
    private const val KEY_SHOW_FPS = "show_fps"
    private const val KEY_HAPTICS = "haptics_enabled"
    private const val KEY_DOUBLE_TAP_ACTION = "double_tap_action" // "settings", "drawer", "panel", "none"
    private const val KEY_LIVE_BLUR = "live_blur_enabled"
    private const val KEY_PRISM_GLINT = "prism_glint"

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun detectRecommendedMode(ctx: Context): PerformanceMode {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        val totalRamGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0)
        val model = Build.MODEL.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()

        // Pixel 10a / Flagships with >= 7GB RAM & API 31+ shine in ULTRA mode
        if (totalRamGb >= 7.0 && Build.VERSION.SDK_INT >= 31 &&
            (manufacturer.contains("google") || model.contains("pixel") || totalRamGb >= 9.0)
        ) {
            return PerformanceMode.ULTRA
        }
        // Budget / Realme C-series / <= 6GB RAM gets ultra-smooth BALANCED with optional TURBO
        return if (totalRamGb <= 4.5 || model.contains("c83") || model.contains("c7") || model.contains("c6")) {
            PerformanceMode.TURBO
        } else {
            PerformanceMode.BALANCED
        }
    }

    fun ensureAutoConfigured(ctx: Context) {
        val p = prefs(ctx)
        if (p.getBoolean(KEY_AUTO_CONFIGURED, false)) return
        val recommended = detectRecommendedMode(ctx)
        applyPreset(ctx, recommended)
        p.edit()
            .putBoolean(KEY_AUTO_CONFIGURED, true)
            .apply()
    }

    fun applyPreset(ctx: Context, mode: PerformanceMode) {
        val ed = prefs(ctx).edit().putString(KEY_PERF_MODE, mode.id)
        when (mode) {
            PerformanceMode.ULTRA -> {
                ed.putBoolean(KEY_LIVE_BLUR, true)
                ed.putBoolean(KEY_GYRO_PARALLAX, true)
                ed.putBoolean(KEY_PRISM_GLINT, true)
                ed.putString(KEY_AMBIENT_EFFECT, AmbientEffect.BUBBLES.id)
                ed.putString(KEY_TOUCH_EFFECT, TouchEffect.LIQUID_DROP.id)
                ed.putString(KEY_TRANSITION, PageTransition.LIQUID_WAVE.id)
                ed.putString(KEY_LAUNCH_ANIM, LaunchAnim.SPRING_ZOOM.id)
                ed.putString(KEY_REFRESH_RATE, RefreshRateMode.MAX.id)
            }
            PerformanceMode.BALANCED -> {
                ed.putBoolean(KEY_LIVE_BLUR, false)
                ed.putBoolean(KEY_GYRO_PARALLAX, true)
                ed.putBoolean(KEY_PRISM_GLINT, true)
                ed.putString(KEY_AMBIENT_EFFECT, AmbientEffect.STARLIGHT.id)
                ed.putString(KEY_TOUCH_EFFECT, TouchEffect.LIQUID_DROP.id)
                ed.putString(KEY_TRANSITION, PageTransition.DEPTH_STACK.id)
                ed.putString(KEY_LAUNCH_ANIM, LaunchAnim.SPRING_ZOOM.id)
                ed.putString(KEY_REFRESH_RATE, RefreshRateMode.MAX.id)
            }
            PerformanceMode.TURBO -> {
                ed.putBoolean(KEY_LIVE_BLUR, false)
                ed.putBoolean(KEY_GYRO_PARALLAX, false)
                ed.putBoolean(KEY_PRISM_GLINT, false)
                ed.putString(KEY_AMBIENT_EFFECT, AmbientEffect.NONE.id)
                ed.putString(KEY_TOUCH_EFFECT, TouchEffect.AURORA_RING.id)
                ed.putString(KEY_TRANSITION, PageTransition.PARALLAX.id)
                ed.putString(KEY_LAUNCH_ANIM, LaunchAnim.FADE_GLIDE.id)
                ed.putString(KEY_REFRESH_RATE, RefreshRateMode.MAX.id)
            }
        }
        ed.apply()
    }

    fun getPerformanceMode(ctx: Context): PerformanceMode {
        val v = prefs(ctx).getString(KEY_PERF_MODE, PerformanceMode.BALANCED.id)
        return PerformanceMode.values().find { it.id == v } ?: PerformanceMode.BALANCED
    }

    fun setPerformanceMode(ctx: Context, mode: PerformanceMode) = applyPreset(ctx, mode)

    fun getGlassTheme(ctx: Context): GlassTheme {
        val v = prefs(ctx).getString(KEY_GLASS_THEME, GlassTheme.DARK_FROST.id)
        return GlassTheme.values().find { it.id == v } ?: GlassTheme.DARK_FROST
    }

    fun setGlassTheme(ctx: Context, theme: GlassTheme) =
        prefs(ctx).edit().putString(KEY_GLASS_THEME, theme.id).apply()

    fun getGlassOpacity(ctx: Context): Int = prefs(ctx).getInt(KEY_GLASS_OPACITY, 34).coerceIn(10, 85)
    fun setGlassOpacity(ctx: Context, value: Int) =
        prefs(ctx).edit().putInt(KEY_GLASS_OPACITY, value.coerceIn(10, 85)).apply()

    fun getCornerRadiusDp(ctx: Context): Int = prefs(ctx).getInt(KEY_CORNER_RADIUS, 26).coerceIn(12, 36)
    fun setCornerRadiusDp(ctx: Context, value: Int) =
        prefs(ctx).edit().putInt(KEY_CORNER_RADIUS, value.coerceIn(12, 36)).apply()

    fun getTransition(ctx: Context): PageTransition {
        val v = prefs(ctx).getString(KEY_TRANSITION, PageTransition.LIQUID_WAVE.id)
        return PageTransition.values().find { it.id == v } ?: PageTransition.LIQUID_WAVE
    }

    fun setTransition(ctx: Context, value: PageTransition) =
        prefs(ctx).edit().putString(KEY_TRANSITION, value.id).apply()

    fun getTouchEffect(ctx: Context): TouchEffect {
        val v = prefs(ctx).getString(KEY_TOUCH_EFFECT, TouchEffect.LIQUID_DROP.id)
        return TouchEffect.values().find { it.id == v } ?: TouchEffect.LIQUID_DROP
    }

    fun setTouchEffect(ctx: Context, value: TouchEffect) =
        prefs(ctx).edit().putString(KEY_TOUCH_EFFECT, value.id).apply()

    fun getAmbientEffect(ctx: Context): AmbientEffect {
        val v = prefs(ctx).getString(KEY_AMBIENT_EFFECT, AmbientEffect.BUBBLES.id)
        return AmbientEffect.values().find { it.id == v } ?: AmbientEffect.BUBBLES
    }

    fun setAmbientEffect(ctx: Context, value: AmbientEffect) =
        prefs(ctx).edit().putString(KEY_AMBIENT_EFFECT, value.id).apply()

    fun getIconShape(ctx: Context): IconShape {
        val v = prefs(ctx).getString(KEY_ICON_SHAPE, IconShape.SQUIRCLE.id)
        return IconShape.values().find { it.id == v } ?: IconShape.SQUIRCLE
    }

    fun setIconShape(ctx: Context, value: IconShape) =
        prefs(ctx).edit().putString(KEY_ICON_SHAPE, value.id).apply()

    fun getIconSizeDp(ctx: Context): Int = prefs(ctx).getInt(KEY_ICON_SIZE_DP, 54).coerceIn(42, 68)
    fun setIconSizeDp(ctx: Context, value: Int) =
        prefs(ctx).edit().putInt(KEY_ICON_SIZE_DP, value.coerceIn(42, 68)).apply()

    fun getGridCols(ctx: Context): Int = prefs(ctx).getInt(KEY_GRID_COLS, 4).coerceIn(4, 5)
    fun setGridCols(ctx: Context, value: Int) =
        prefs(ctx).edit().putInt(KEY_GRID_COLS, value.coerceIn(4, 5)).apply()

    fun getGridRows(ctx: Context): Int = prefs(ctx).getInt(KEY_GRID_ROWS, 5).coerceIn(4, 6)
    fun setGridRows(ctx: Context, value: Int) =
        prefs(ctx).edit().putInt(KEY_GRID_ROWS, value.coerceIn(4, 6)).apply()

    fun isShowLabels(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SHOW_LABELS, true)
    fun setShowLabels(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SHOW_LABELS, v).apply()

    fun isShowClock(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SHOW_CLOCK, true)
    fun setShowClock(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SHOW_CLOCK, v).apply()

    fun isShowQuickBar(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SHOW_QUICK_BAR, true)
    fun setShowQuickBar(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SHOW_QUICK_BAR, v).apply()

    fun isGyroParallax(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_GYRO_PARALLAX, true)
    fun setGyroParallax(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_GYRO_PARALLAX, v).apply()

    fun isPrismGlint(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PRISM_GLINT, true)
    fun setPrismGlint(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_PRISM_GLINT, v).apply()

    fun isLiveBlur(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_LIVE_BLUR, Build.VERSION.SDK_INT >= 31)
    fun setLiveBlur(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_LIVE_BLUR, v).apply()

    fun getWallpaperMode(ctx: Context): WallpaperMode {
        val v = prefs(ctx).getString(KEY_WALLPAPER_MODE, WallpaperMode.SYSTEM.id)
        return WallpaperMode.values().find { it.id == v } ?: WallpaperMode.SYSTEM
    }

    fun setWallpaperMode(ctx: Context, value: WallpaperMode) =
        prefs(ctx).edit().putString(KEY_WALLPAPER_MODE, value.id).apply()

    fun getLaunchAnim(ctx: Context): LaunchAnim {
        val v = prefs(ctx).getString(KEY_LAUNCH_ANIM, LaunchAnim.SPRING_ZOOM.id)
        return LaunchAnim.values().find { it.id == v } ?: LaunchAnim.SPRING_ZOOM
    }

    fun setLaunchAnim(ctx: Context, value: LaunchAnim) =
        prefs(ctx).edit().putString(KEY_LAUNCH_ANIM, value.id).apply()

    fun getRefreshRateMode(ctx: Context): RefreshRateMode {
        val v = prefs(ctx).getString(KEY_REFRESH_RATE, RefreshRateMode.MAX.id)
        return RefreshRateMode.values().find { it.id == v } ?: RefreshRateMode.MAX
    }

    fun setRefreshRateMode(ctx: Context, value: RefreshRateMode) =
        prefs(ctx).edit().putString(KEY_REFRESH_RATE, value.id).apply()

    fun isShowFps(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SHOW_FPS, false)
    fun setShowFps(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SHOW_FPS, v).apply()

    fun isHapticsEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HAPTICS, true)
    fun setHapticsEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_HAPTICS, v).apply()

    fun getDoubleTapAction(ctx: Context): String = prefs(ctx).getString(KEY_DOUBLE_TAP_ACTION, "panel") ?: "panel"
    fun setDoubleTapAction(ctx: Context, v: String) = prefs(ctx).edit().putString(KEY_DOUBLE_TAP_ACTION, v).apply()

    fun isLightGlass(ctx: Context): Boolean = getGlassTheme(ctx) == GlassTheme.LIGHT_CRYSTAL

    fun primaryTextColor(ctx: Context): Int = if (isLightGlass(ctx)) 0xFF0F172A.toInt() else 0xF5FFFFFF.toInt()
    fun secondaryTextColor(ctx: Context): Int = if (isLightGlass(ctx)) 0xB31E293B.toInt() else 0xB8E2E8F0.toInt()
}
