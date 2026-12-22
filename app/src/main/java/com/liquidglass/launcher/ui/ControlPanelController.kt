package com.liquidglass.launcher.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.liquidglass.launcher.R
import com.liquidglass.launcher.core.Haptics
import com.liquidglass.launcher.core.PerformanceEngine
import com.liquidglass.launcher.glass.LiquidGlassView
import com.liquidglass.launcher.model.LauncherPrefs
import com.liquidglass.launcher.model.PerformanceMode

class ControlPanelController(
    private val activity: Activity,
    private val overlayRoot: FrameLayout,
    private val onOpenSettings: () -> Unit,
    private val onPresetSwitched: () -> Unit
) {
    private var backdrop: FrameLayout? = null
    private var torchOn = false

    fun isShowing(): Boolean = backdrop != null

    fun show() {
        if (isShowing()) return
        Haptics.tap(overlayRoot)

        val ctx = activity
        val primary = LauncherPrefs.primaryTextColor(ctx)
        val secondary = LauncherPrefs.secondaryTextColor(ctx)
        val accent = UiHelpers.accentColor(ctx)

        val topId = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
        val topPad = (if (topId > 0) ctx.resources.getDimensionPixelSize(topId) else UiHelpers.dp(ctx, 28f)) + UiHelpers.dp(ctx, 10f)

        val bg = FrameLayout(ctx).apply {
            setBackgroundColor(0x55000000)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isClickable = true
            setOnClickListener { hide() }
        }

        val sheet = LiquidGlassView(ctx).apply {
            configureGlass(cornerRadiusDp = 30f, emphasized = true, opacityBoost = 26, strokeWidthDp = 1.2f)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            ).apply {
                setMargins(UiHelpers.dp(ctx, 14f), topPad, UiHelpers.dp(ctx, 14f), 0)
            }
            setPadding(UiHelpers.dp(ctx, 18f), UiHelpers.dp(ctx, 16f), UiHelpers.dp(ctx, 18f), UiHelpers.dp(ctx, 18f))
            isClickable = true
        }

        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }

        // Title Row
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = UiHelpers.dp(ctx, 14f) }
        }
        val title = TextView(ctx).apply {
            text = "LiquidGlass Control"
            textSize = 18f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(primary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeIv = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_close)
            setColorFilter(primary)
            val p = UiHelpers.dp(ctx, 6f)
            setPadding(p, p, p, p)
            layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(ctx, 32f), UiHelpers.dp(ctx, 32f))
            setOnClickListener { hide() }
        }
        header.addView(title)
        header.addView(closeIv)
        col.addView(header)

        // Row 1: Quick tiles (Wi-Fi, Bluetooth, Flashlight, Wallpaper)
        val tileRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = UiHelpers.dp(ctx, 12f) }
        }

        tileRow.addView(buildTile(ctx, R.drawable.ic_wifi, "Wi-Fi", false) {
            safeOpenSetting(Settings.ACTION_WIFI_SETTINGS)
        })
        tileRow.addView(buildTile(ctx, R.drawable.ic_bluetooth, "Bluetooth", false) {
            safeOpenSetting(Settings.ACTION_BLUETOOTH_SETTINGS)
        })
        val torchTileHolder = arrayOfNulls<LiquidGlassView>(1)
        val torchTile = buildTile(ctx, R.drawable.ic_flashlight, if (torchOn) "Torch ON" else "Torch", torchOn) {
            toggleTorch(torchTileHolder[0])
        }
        torchTileHolder[0] = torchTile
        tileRow.addView(torchTile)
        tileRow.addView(buildTile(ctx, R.drawable.ic_wallpaper, "Wallpaper", false) {
            hide()
            UiHelpers.openSystemWallpaperPicker(ctx)
        })
        col.addView(tileRow)

        // Media Volume slider
        val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audio != null) {
            val volCard = LiquidGlassView(ctx).apply {
                configureGlass(cornerRadiusDp = 18f, opacityBoost = 4, strokeWidthDp = 0.8f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    UiHelpers.dp(ctx, 50f)
                ).apply { bottomMargin = UiHelpers.dp(ctx, 12f) }
                setPadding(UiHelpers.dp(ctx, 14f), 0, UiHelpers.dp(ctx, 14f), 0)
            }
            val volRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            val vIcon = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_volume)
                setColorFilter(primary)
                layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(ctx, 20f), UiHelpers.dp(ctx, 20f))
            }
            val seek = SeekBar(ctx).apply {
                max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                progress = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    leftMargin = UiHelpers.dp(ctx, 8f)
                }
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                        if (fromUser) {
                            try { audio.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0) } catch (_: Throwable) {}
                        }
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                    override fun onStopTrackingTouch(sb: SeekBar?) = Unit
                })
            }
            volRow.addView(vIcon)
            volRow.addView(seek)
            volCard.addView(volRow)
            col.addView(volCard)
        }

        // Performance Mode Quick Switcher + Trim Cache
        val perfLabel = TextView(ctx).apply {
            text = "SMOOTHNESS / LAG-FIX MODE"
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(secondary)
            letterSpacing = 0.08f
            setPadding(UiHelpers.dp(ctx, 4f), 0, 0, UiHelpers.dp(ctx, 6f))
        }
        col.addView(perfLabel)

        val currentMode = LauncherPrefs.getPerformanceMode(ctx)
        val perfRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = UiHelpers.dp(ctx, 12f) }
        }
        PerformanceMode.values().forEachIndexed { idx, mode ->
            val selected = mode == currentMode
            val pBtn = LiquidGlassView(ctx).apply {
                configureGlass(
                    cornerRadiusDp = 16f,
                    emphasized = selected,
                    opacityBoost = if (selected) 22 else 0,
                    strokeWidthDp = if (selected) 1.3f else 0.7f
                )
                layoutParams = LinearLayout.LayoutParams(0, UiHelpers.dp(ctx, 40f), 1f).apply {
                    if (idx > 0) leftMargin = UiHelpers.dp(ctx, 7f)
                }
                setOnClickListener {
                    Haptics.tap(this)
                    LauncherPrefs.setPerformanceMode(ctx, mode)
                    Toast.makeText(ctx, "${mode.label} active", Toast.LENGTH_SHORT).show()
                    onPresetSwitched()
                    hide()
                }
            }
            val tv = TextView(ctx).apply {
                text = when (mode) {
                    PerformanceMode.ULTRA -> "Ultra"
                    PerformanceMode.BALANCED -> "Balanced"
                    PerformanceMode.TURBO -> "144Hz Fix"
                }
                textSize = 12f
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (selected) accent else primary)
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            pBtn.addView(tv)
            perfRow.addView(pBtn)
        }
        col.addView(perfRow)

        // Bottom actions: Optimize RAM/Cache + Settings
        val ram = PerformanceEngine.getRamStats(ctx)
        val bottomRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val optBtn = LiquidGlassView(ctx).apply {
            configureGlass(cornerRadiusDp = 18f, opacityBoost = 10, strokeWidthDp = 1f)
            layoutParams = LinearLayout.LayoutParams(0, UiHelpers.dp(ctx, 46f), 1f).apply {
                rightMargin = UiHelpers.dp(ctx, 7f)
            }
            setOnClickListener {
                Haptics.pulse(ctx, 22)
                val freedKb = PerformanceEngine.trimAndOptimize()
                val after = PerformanceEngine.getRamStats(ctx)
                Toast.makeText(ctx, "Trimmed ${freedKb}KB cache • ${after.availMb}MB free RAM", Toast.LENGTH_SHORT).show()
            }
        }
        optBtn.addView(TextView(ctx).apply {
            text = "⚡ Trim Cache (${ram.usedPercent}% RAM)"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accent)
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        })

        val settingsBtn = LiquidGlassView(ctx).apply {
            configureGlass(cornerRadiusDp = 18f, emphasized = true, opacityBoost = 16, strokeWidthDp = 1f)
            layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(ctx, 118f), UiHelpers.dp(ctx, 46f))
            setOnClickListener {
                hide()
                onOpenSettings()
            }
        }
        settingsBtn.addView(TextView(ctx).apply {
            text = "⚙ Settings"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(primary)
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        })

        bottomRow.addView(optBtn)
        bottomRow.addView(settingsBtn)
        col.addView(bottomRow)

        sheet.addView(col)
        bg.addView(sheet)
        overlayRoot.addView(bg)
        backdrop = bg

        bg.alpha = 0f
        bg.animate().alpha(1f).setDuration(180).start()
        sheet.translationY = -UiHelpers.dpf(ctx, 120f)
        sheet.animate()
            .translationY(0f)
            .setDuration(260)
            .setInterpolator(DecelerateInterpolator(2.2f))
            .start()
    }

    private fun buildTile(
        ctx: Context,
        iconRes: Int,
        label: String,
        active: Boolean,
        onClick: () -> Unit
    ): LiquidGlassView {
        val primary = LauncherPrefs.primaryTextColor(ctx)
        val accent = UiHelpers.accentColor(ctx)
        val tile = LiquidGlassView(ctx).apply {
            configureGlass(
                cornerRadiusDp = 20f,
                emphasized = active,
                opacityBoost = if (active) 24 else 4,
                strokeWidthDp = if (active) 1.3f else 0.8f
            )
            layoutParams = LinearLayout.LayoutParams(0, UiHelpers.dp(ctx, 72f), 1f).apply {
                setMargins(UiHelpers.dp(ctx, 3.5f), 0, UiHelpers.dp(ctx, 3.5f), 0)
            }
            setOnClickListener {
                Haptics.tap(this)
                onClick()
            }
        }
        UiHelpers.attachSpringPress(tile, 0.9f)
        val inner = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        val iv = ImageView(ctx).apply {
            setImageResource(iconRes)
            setColorFilter(if (active) accent else primary)
            layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(ctx, 22f), UiHelpers.dp(ctx, 22f))
        }
        val tv = TextView(ctx).apply {
            text = label
            textSize = 10.5f
            setTextColor(if (active) accent else primary)
            setPadding(0, UiHelpers.dp(ctx, 5f), 0, 0)
        }
        inner.addView(iv)
        inner.addView(tv)
        tile.addView(inner)
        return tile
    }

    fun toggleTorchDirect() = toggleTorch(null)

    private fun toggleTorch(tile: LiquidGlassView?) {
        try {
            val cm = activity.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
            val camId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (camId == null) {
                Toast.makeText(activity, "No flashlight found", Toast.LENGTH_SHORT).show()
                return
            }
            torchOn = !torchOn
            cm.setTorchMode(camId, torchOn)
            Toast.makeText(activity, if (torchOn) "Flashlight ON" else "Flashlight OFF", Toast.LENGTH_SHORT).show()
            if (tile != null) {
                hide()
                show()
            }
        } catch (_: Throwable) {
            Toast.makeText(activity, "Flashlight unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    private fun safeOpenSetting(action: String) {
        try {
            hide()
            activity.startActivity(Intent(action).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
        } catch (_: Throwable) {
            Toast.makeText(activity, "Settings screen unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    fun hide() {
        val bg = backdrop ?: return
        backdrop = null
        bg.animate().alpha(0f).setDuration(150).withEndAction {
            overlayRoot.removeView(bg)
        }.start()
    }
}
