package com.liquidglass.launcher.core

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Choreographer
import android.view.Display
import android.view.WindowManager
import com.liquidglass.launcher.model.LauncherPrefs
import com.liquidglass.launcher.model.RefreshRateMode
import kotlin.math.roundToInt

object PerformanceEngine {

    data class RamStats(
        val availMb: Long,
        val totalMb: Long,
        val usedPercent: Int
    )

    fun getRamStats(ctx: Context): RamStats {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        val totalMb = (mi.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val availMb = mi.availMem / (1024L * 1024L)
        val usedPct = (((totalMb - availMb).toFloat() / totalMb.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        return RamStats(availMb, totalMb, usedPct)
    }

    fun getMaxSupportedRefreshRate(ctx: Context): Float {
        return try {
            val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return 60f
            display.supportedModes.maxOfOrNull { it.refreshRate } ?: display.refreshRate
        } catch (_: Throwable) {
            60f
        }
    }

    fun applyPreferredRefreshRate(activity: Activity) {
        try {
            val modePref = LauncherPrefs.getRefreshRateMode(activity)
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            } ?: return

            val modes = display.supportedModes
            if (modes.isEmpty()) return

            val lp = activity.window.attributes
            when (modePref) {
                RefreshRateMode.MAX -> {
                    val best = modes
                        .filter { it.physicalWidth == display.mode.physicalWidth && it.physicalHeight == display.mode.physicalHeight }
                        .maxByOrNull { it.refreshRate }
                        ?: modes.maxByOrNull { it.refreshRate }
                    if (best != null) lp.preferredDisplayModeId = best.modeId
                }
                RefreshRateMode.SAVER -> {
                    val saver = modes
                        .filter { it.physicalWidth == display.mode.physicalWidth && it.physicalHeight == display.mode.physicalHeight }
                        .minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
                    if (saver != null) lp.preferredDisplayModeId = saver.modeId
                }
                RefreshRateMode.AUTO -> {
                    lp.preferredDisplayModeId = 0
                }
            }
            activity.window.attributes = lp
        } catch (_: Throwable) {
        }
    }

    fun isCrossWindowBlurSupported(ctx: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            wm?.isCrossWindowBlurEnabled == true
        } else {
            false
        }
    }

    fun applyWindowBlur(activity: Activity, enabled: Boolean, radiusPx: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (enabled && isCrossWindowBlurSupported(activity)) {
                    activity.window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    activity.window.setBackgroundBlurRadius(radiusPx.coerceIn(0, 60))
                } else {
                    activity.window.setBackgroundBlurRadius(0)
                    activity.window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                }
            } catch (_: Throwable) {
            }
        }
    }

    fun buildDeviceSummary(ctx: Context): String {
        val ram = getRamStats(ctx)
        val hz = getMaxSupportedRefreshRate(ctx).roundToInt()
        val blur = if (isCrossWindowBlurSupported(ctx)) "Hardware Blur ON" else "Fast Frost Fallback"
        val rec = LauncherPrefs.detectRecommendedMode(ctx).label
        return "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} • ${ram.totalMb / 1024}GB RAM • ${hz}Hz\n$blur • Recommended: $rec"
    }

    fun trimAndOptimize(): Int {
        val freedKb = AppRepository.trimIconCache(aggressive = false)
        System.gc()
        return freedKb
    }

    class FpsMonitor(private val onFps: (Int) -> Unit) : Choreographer.FrameCallback {
        private var running = false
        private var frameCount = 0
        private var lastTimeNs = 0L

        fun start() {
            if (running) return
            running = true
            frameCount = 0
            lastTimeNs = 0L
            Choreographer.getInstance().postFrameCallback(this)
        }

        fun stop() {
            if (!running) return
            running = false
            Choreographer.getInstance().removeFrameCallback(this)
        }

        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            if (lastTimeNs == 0L) {
                lastTimeNs = frameTimeNanos
            } else {
                frameCount++
                val diffMs = (frameTimeNanos - lastTimeNs) / 1_000_000L
                if (diffMs >= 500L) {
                    val fps = ((frameCount * 1000f) / diffMs.toFloat()).roundToInt().coerceIn(0, 240)
                    onFps(fps)
                    frameCount = 0
                    lastTimeNs = frameTimeNanos
                }
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }
}
