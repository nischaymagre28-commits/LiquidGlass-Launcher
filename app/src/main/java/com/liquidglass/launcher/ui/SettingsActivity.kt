package com.liquidglass.launcher.ui

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.liquidglass.launcher.R
import com.liquidglass.launcher.core.AppRepository
import com.liquidglass.launcher.core.Haptics
import com.liquidglass.launcher.core.HomeLayoutStore
import com.liquidglass.launcher.core.PerformanceEngine
import com.liquidglass.launcher.glass.LiquidGlassView
import com.liquidglass.launcher.glass.LiveWallpaperView
import com.liquidglass.launcher.model.*

class SettingsActivity : AppCompatActivity() {

    private lateinit var rootFrame: FrameLayout
    private lateinit var liveBg: LiveWallpaperView
    private lateinit var contentCol: LinearLayout
    private var previewCard: LiquidGlassView? = null
    private var topPad = 0
    private var botPad = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        rootFrame = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#060B18"))
        }

        liveBg = LiveWallpaperView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        rootFrame.addView(liveBg)

        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            clipToPadding = false
        }
        contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(UiHelpers.dp(this@SettingsActivity, 16f), 0, UiHelpers.dp(this@SettingsActivity, 16f), 0)
        }
        scroll.addView(contentCol)
        rootFrame.addView(scroll)
        setContentView(rootFrame)

        ViewCompat.setOnApplyWindowInsetsListener(rootFrame) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topPad = bars.top + UiHelpers.dp(this, 10f)
            botPad = bars.bottom + UiHelpers.dp(this, 24f)
            contentCol.setPadding(UiHelpers.dp(this, 16f), topPad, UiHelpers.dp(this, 16f), botPad)
            insets
        }

        rebuildUi()
    }

    override fun onResume() {
        super.onResume()
        liveBg.setRunning(true)
    }

    override fun onPause() {
        super.onPause()
        liveBg.setRunning(false)
    }

    private fun rebuildUi() {
        liveBg.refreshMode()
        if (LauncherPrefs.getWallpaperMode(this) == WallpaperMode.SYSTEM) {
            rootFrame.setBackgroundColor(Color.parseColor("#071120"))
        }
        contentCol.removeAllViews()

        val primary = if (LauncherPrefs.getWallpaperMode(this) == WallpaperMode.PEARL_MIST && LauncherPrefs.isLightGlass(this)) 0xFF0F172A.toInt() else 0xF5FFFFFF.toInt()
        val secondary = if (primary == 0xFF0F172A.toInt()) 0xAA1E293B.toInt() else 0xB8CBD5E1.toInt()
        val accent = Color.parseColor("#5EEAD4")

        // Header bar
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = UiHelpers.dp(this@SettingsActivity, 14f) }
        }
        val backBtn = LiquidGlassView(this).apply {
            configureGlass(cornerRadiusDp = 16f, opacityBoost = 10, strokeWidthDp = 0.9f)
            layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(this@SettingsActivity, 42f), UiHelpers.dp(this@SettingsActivity, 42f))
            setOnClickListener { finish() }
        }
        backBtn.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_back)
            setColorFilter(primary)
            layoutParams = FrameLayout.LayoutParams(UiHelpers.dp(this@SettingsActivity, 20f), UiHelpers.dp(this@SettingsActivity, 20f), Gravity.CENTER)
        })
        header.addView(backBtn)
        header.addView(TextView(this).apply {
            text = "LiquidGlass Studio"
            textSize = 22f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(primary)
            setPadding(UiHelpers.dp(this@SettingsActivity, 14f), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        contentCol.addView(header)

        // Live Glass Preview Card
        val preview = LiquidGlassView(this).apply {
            configureGlass(emphasized = true, strokeWidthDp = 1.3f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = UiHelpers.dp(this@SettingsActivity, 12f) }
            setPadding(UiHelpers.dp(this@SettingsActivity, 18f), UiHelpers.dp(this@SettingsActivity, 16f), UiHelpers.dp(this@SettingsActivity, 18f), UiHelpers.dp(this@SettingsActivity, 16f))
        }
        previewCard = preview
        val prevCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        prevCol.addView(TextView(this).apply {
            text = "LIVE LIQUID GLASS PREVIEW"
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accent)
            letterSpacing = 0.08f
        })
        prevCol.addView(TextView(this).apply {
            text = PerformanceEngine.buildDeviceSummary(this@SettingsActivity)
            textSize = 12.5f
            setTextColor(LauncherPrefs.primaryTextColor(this@SettingsActivity))
            setPadding(0, UiHelpers.dp(this@SettingsActivity, 6f), 0, 0)
            setLineSpacing(4f, 1f)
        })
        preview.addView(prevCol)
        contentCol.addView(preview)

        // Set Default Launcher button
        val defBtn = LiquidGlassView(this).apply {
            configureGlass(cornerRadiusDp = 22f, emphasized = true, opacityBoost = 22, strokeWidthDp = 1.2f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = UiHelpers.dp(this@SettingsActivity, 16f) }
            setPadding(UiHelpers.dp(this@SettingsActivity, 18f), UiHelpers.dp(this@SettingsActivity, 14f), UiHelpers.dp(this@SettingsActivity, 18f), UiHelpers.dp(this@SettingsActivity, 14f))
            setOnClickListener { promptDefaultLauncher() }
        }
        val defRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        defRow.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_home)
            setColorFilter(accent)
            layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(this@SettingsActivity, 24f), UiHelpers.dp(this@SettingsActivity, 24f))
        })
        val defTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(UiHelpers.dp(this@SettingsActivity, 14f), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        defTextCol.addView(TextView(this).apply {
            text = getString(R.string.default_launcher_title)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(LauncherPrefs.primaryTextColor(this@SettingsActivity))
        })
        defTextCol.addView(TextView(this).apply {
            text = getString(R.string.default_launcher_sub)
            textSize = 11.5f
            setTextColor(LauncherPrefs.secondaryTextColor(this@SettingsActivity))
        })
        defRow.addView(defTextCol)
        defBtn.addView(defRow)
        contentCol.addView(defBtn)

        // SECTION 1: Performance / Lag-Fix
        addSectionHeader("SMOOTHNESS & LAG-FIX ENGINE", secondary)
        addChipPicker(
            PerformanceMode.values().map { it to it.label },
            LauncherPrefs.getPerformanceMode(this)
        ) { mode ->
            LauncherPrefs.setPerformanceMode(this, mode)
            Toast.makeText(this, "${mode.label} applied", Toast.LENGTH_SHORT).show()
            rebuildUi()
        }
        addChipPicker(
            RefreshRateMode.values().map { it to it.label },
            LauncherPrefs.getRefreshRateMode(this),
            title = "Refresh Rate Target"
        ) { mode ->
            LauncherPrefs.setRefreshRateMode(this, mode)
            PerformanceEngine.applyPreferredRefreshRate(this)
            rebuildUi()
        }
        addToggle("Live Window Blur (Android 12+)", "Best on Pixel 10a; turn OFF on Realme C83 if heavy", LauncherPrefs.isLiveBlur(this)) {
            LauncherPrefs.setLiveBlur(this, it)
        }
        addToggle("Live FPS Counter HUD", "Show real-time FPS pill on home screen", LauncherPrefs.isShowFps(this)) {
            LauncherPrefs.setShowFps(this, it)
        }
        addActionRow("⚡ Optimize & Trim Icon Cache Now", "Frees unused bitmap memory safely") {
            val freed = PerformanceEngine.trimAndOptimize()
            val ram = PerformanceEngine.getRamStats(this)
            Toast.makeText(this, "Trimmed ${freed}KB • ${ram.availMb}MB free RAM", Toast.LENGTH_SHORT).show()
        }

        // SECTION 2: Liquid Glass UI Style
        addSectionHeader("LIQUID GLASS APPEARANCE", secondary)
        addChipPicker(
            GlassTheme.values().map { it to it.label },
            LauncherPrefs.getGlassTheme(this),
            title = "Glass Material Theme"
        ) { theme ->
            LauncherPrefs.setGlassTheme(this, theme)
            rebuildUi()
        }
        addSlider("Glass Frost Opacity", "${LauncherPrefs.getGlassOpacity(this)}%", LauncherPrefs.getGlassOpacity(this) - 10, 75) { p ->
            val v = p + 10
            LauncherPrefs.setGlassOpacity(this, v)
            previewCard?.refreshStyle()
            "$v%"
        }
        addSlider("Glass Corner Roundness", "${LauncherPrefs.getCornerRadiusDp(this)} dp", LauncherPrefs.getCornerRadiusDp(this) - 12, 24) { p ->
            val v = p + 12
            LauncherPrefs.setCornerRadiusDp(this, v)
            previewCard?.refreshStyle()
            "$v dp"
        }
        addToggle("Prismatic Specular Rim Glint", "Adds crystal rainbow highlight on glass edges & icons", LauncherPrefs.isPrismGlint(this)) {
            LauncherPrefs.setPrismGlint(this, it)
            AppRepository.invalidateIconCache()
            previewCard?.refreshStyle()
        }
        addToggle("Gyro / Tilt 3D Parallax", "Subtle floating depth & moving light when tilting phone", LauncherPrefs.isGyroParallax(this)) {
            LauncherPrefs.setGyroParallax(this, it)
        }

        // SECTION 3: Wallpapers
        addSectionHeader("WALLPAPER & TRANSPARENCY", secondary)
        addChipPicker(
            WallpaperMode.values().map { it to it.label },
            LauncherPrefs.getWallpaperMode(this),
            title = "Background Source"
        ) { mode ->
            LauncherPrefs.setWallpaperMode(this, mode)
            rebuildUi()
        }
        addActionRow("🖼 Choose Phone Wallpaper", "Works with Transparent Liquid Glass mode") {
            UiHelpers.openSystemWallpaperPicker(this)
        }

        // SECTION 4: Animations & Visual Effects
        addSectionHeader("ANIMATIONS & EFFECTS", secondary)
        addChipPicker(
            PageTransition.values().map { it to it.label },
            LauncherPrefs.getTransition(this),
            title = "Home Page Transition (9 Styles)"
        ) { t ->
            LauncherPrefs.setTransition(this, t)
            Toast.makeText(this, "Transition: ${t.label}", Toast.LENGTH_SHORT).show()
            rebuildUi()
        }
        addChipPicker(
            TouchEffect.values().map { it to it.label },
            LauncherPrefs.getTouchEffect(this),
            title = "Touch Ripple Effect"
        ) { t ->
            LauncherPrefs.setTouchEffect(this, t)
            rebuildUi()
        }
        addChipPicker(
            AmbientEffect.values().map { it to it.label },
            LauncherPrefs.getAmbientEffect(this),
            title = "Ambient Floating Effect"
        ) { t ->
            LauncherPrefs.setAmbientEffect(this, t)
            rebuildUi()
        }
        addChipPicker(
            LaunchAnim.values().map { it to it.label },
            LauncherPrefs.getLaunchAnim(this),
            title = "App Open Animation"
        ) { t ->
            LauncherPrefs.setLaunchAnim(this, t)
            rebuildUi()
        }

        // SECTION 5: Icons & Grid Layout
        addSectionHeader("ICONS & HOME LAYOUT", secondary)
        addChipPicker(
            IconShape.values().map { it to it.label },
            LauncherPrefs.getIconShape(this),
            title = "Icon Mask Shape"
        ) { shape ->
            LauncherPrefs.setIconShape(this, shape)
            AppRepository.invalidateIconCache()
            rebuildUi()
        }
        addSlider("Icon Size", "${LauncherPrefs.getIconSizeDp(this)} dp", LauncherPrefs.getIconSizeDp(this) - 42, 26) { p ->
            val v = p + 42
            LauncherPrefs.setIconSizeDp(this, v)
            "$v dp"
        }
        addChipPicker(
            listOf(4 to "4 Columns", 5 to "5 Columns"),
            LauncherPrefs.getGridCols(this),
            title = "Grid Columns"
        ) { cols ->
            LauncherPrefs.setGridCols(this, cols)
            rebuildUi()
        }
        addToggle("Show App Labels", "Display names under home icons", LauncherPrefs.isShowLabels(this)) {
            LauncherPrefs.setShowLabels(this, it)
        }
        addToggle("Show Liquid Clock Card", "Time, date, battery & free RAM widget on Page 1", LauncherPrefs.isShowClock(this)) {
            LauncherPrefs.setShowClock(this, it)
        }
        addToggle("Show Quick Toggle Bar", "Wi-Fi, Torch, Smooth, Glass & Prefs shortcuts", LauncherPrefs.isShowQuickBar(this)) {
            LauncherPrefs.setShowQuickBar(this, it)
        }
        addToggle("Haptic Feedback", "Crisp subtle vibration on taps & gestures", LauncherPrefs.isHapticsEnabled(this)) {
            LauncherPrefs.setHapticsEnabled(this, it)
        }

        // SECTION 6: Gestures & Apps
        addSectionHeader("GESTURES & PRIVACY", secondary)
        addChipPicker(
            listOf(
                "panel" to "Control Panel",
                "drawer" to "App Drawer",
                "settings" to "Settings",
                "none" to "Off"
            ),
            LauncherPrefs.getDoubleTapAction(this),
            title = "Double-Tap Empty Space"
        ) { act ->
            LauncherPrefs.setDoubleTapAction(this, act)
            rebuildUi()
        }
        addActionRow("🙈 Manage Hidden Apps", "Show or hide apps from the drawer") {
            startActivity(Intent(this, HiddenAppsActivity::class.java))
        }
        addActionRow("↻ Reset Home Screen Layout", "Restores default pages & dock shortcuts") {
            HomeLayoutStore.reset(this)
            Toast.makeText(this, "Home layout will reset when you go Home", Toast.LENGTH_SHORT).show()
        }
    }

    private fun promptDefaultLauncher() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = getSystemService(Context.ROLE_SERVICE) as? RoleManager
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    if (rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                        Toast.makeText(this, "LiquidGlass is already your Default Launcher!", Toast.LENGTH_SHORT).show()
                        return
                    }
                    startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 1001)
                    return
                }
            }
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: Throwable) {
            try {
                val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                startActivity(Intent.createChooser(i, "Select Default Home Launcher"))
            } catch (_: Throwable) {
                Toast.makeText(this, "Open Android Settings > Apps > Default Home App", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun addSectionHeader(title: String, color: Int) {
        contentCol.addView(TextView(this).apply {
            text = title
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(color)
            letterSpacing = 0.09f
            setPadding(UiHelpers.dp(this@SettingsActivity, 4f), UiHelpers.dp(this@SettingsActivity, 14f), 0, UiHelpers.dp(this@SettingsActivity, 8f))
        })
    }

    private fun <T> addChipPicker(
        options: List<Pair<T, String>>,
        selected: T,
        title: String? = null,
        onSelect: (T) -> Unit
    ) {
        val card = LiquidGlassView(this).apply {
            configureGlass(cornerRadiusDp = 20f, opacityBoost = 8, strokeWidthDp = 0.9f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = UiHelpers.dp(this@SettingsActivity, 8f) }
            setPadding(UiHelpers.dp(this@SettingsActivity, 12f), UiHelpers.dp(this@SettingsActivity, 10f), UiHelpers.dp(this@SettingsActivity, 12f), UiHelpers.dp(this@SettingsActivity, 10f))
        }
        val inner = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        if (title != null) {
            inner.addView(TextView(this).apply {
                text = title
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(LauncherPrefs.primaryTextColor(this@SettingsActivity))
                setPadding(UiHelpers.dp(this@SettingsActivity, 2f), 0, 0, UiHelpers.dp(this@SettingsActivity, 8f))
            })
        }
        val scroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val accent = Color.parseColor("#5EEAD4")
        val textPrimary = LauncherPrefs.primaryTextColor(this)

        options.forEach { (value, label) ->
            val isSel = value == selected
            val chip = LiquidGlassView(this).apply {
                configureGlass(
                    cornerRadiusDp = 14f,
                    emphasized = isSel,
                    opacityBoost = if (isSel) 26 else -4,
                    strokeWidthDp = if (isSel) 1.3f else 0.7f
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    UiHelpers.dp(this@SettingsActivity, 36f)
                ).apply { rightMargin = UiHelpers.dp(this@SettingsActivity, 7f) }
                setPadding(UiHelpers.dp(this@SettingsActivity, 13f), 0, UiHelpers.dp(this@SettingsActivity, 13f), 0)
                setOnClickListener {
                    Haptics.tap(this)
                    onSelect(value)
                }
            }
            chip.addView(TextView(this).apply {
                text = label
                textSize = 12f
                typeface = if (isSel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (isSel) accent else textPrimary)
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    Gravity.CENTER
                )
            })
            row.addView(chip)
        }
        scroll.addView(row)
        inner.addView(scroll)
        card.addView(inner)
        contentCol.addView(card)
    }

    private fun addToggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        val card = LiquidGlassView(this).apply {
            configureGlass(cornerRadiusDp = 20f, opacityBoost = 8, strokeWidthDp = 0.9f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = UiHelpers.dp(this@SettingsActivity, 8f) }
            setPadding(UiHelpers.dp(this@SettingsActivity, 16f), UiHelpers.dp(this@SettingsActivity, 12f), UiHelpers.dp(this@SettingsActivity, 14f), UiHelpers.dp(this@SettingsActivity, 12f))
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tc = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = UiHelpers.dp(this@SettingsActivity, 10f)
            }
        }
        tc.addView(TextView(this).apply {
            text = title
            textSize = 14f
            setTextColor(LauncherPrefs.primaryTextColor(this@SettingsActivity))
        })
        tc.addView(TextView(this).apply {
            text = subtitle
            textSize = 11.5f
            setTextColor(LauncherPrefs.secondaryTextColor(this@SettingsActivity))
        })
        val sw = Switch(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, isChecked ->
                Haptics.tap(this)
                onChange(isChecked)
            }
        }
        card.setOnClickListener { sw.toggle() }
        row.addView(tc)
        row.addView(sw)
        card.addView(row)
        contentCol.addView(card)
    }

    private fun addSlider(title: String, valueLabel: String, progress: Int, maxVal: Int, onUpdate: (Int) -> String) {
        val card = LiquidGlassView(this).apply {
            configureGlass(cornerRadiusDp = 20f, opacityBoost = 8, strokeWidthDp = 0.9f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = UiHelpers.dp(this@SettingsActivity, 8f) }
            setPadding(UiHelpers.dp(this@SettingsActivity, 16f), UiHelpers.dp(this@SettingsActivity, 12f), UiHelpers.dp(this@SettingsActivity, 16f), UiHelpers.dp(this@SettingsActivity, 12f))
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topRow.addView(TextView(this).apply {
            text = title
            textSize = 13.5f
            setTextColor(LauncherPrefs.primaryTextColor(this@SettingsActivity))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val valTv = TextView(this).apply {
            text = valueLabel
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#5EEAD4"))
        }
        topRow.addView(valTv)
        col.addView(topRow)

        col.addView(SeekBar(this).apply {
            max = maxVal
            this.progress = progress.coerceIn(0, maxVal)
            setPadding(0, UiHelpers.dp(this@SettingsActivity, 6f), 0, 0)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) valTv.text = onUpdate(p)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) = Unit
            })
        })
        card.addView(col)
        contentCol.addView(card)
    }

    private fun addActionRow(title: String, subtitle: String, onClick: () -> Unit) {
        val card = LiquidGlassView(this).apply {
            configureGlass(cornerRadiusDp = 20f, opacityBoost = 10, strokeWidthDp = 0.95f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = UiHelpers.dp(this@SettingsActivity, 8f) }
            setPadding(UiHelpers.dp(this@SettingsActivity, 16f), UiHelpers.dp(this@SettingsActivity, 13f), UiHelpers.dp(this@SettingsActivity, 16f), UiHelpers.dp(this@SettingsActivity, 13f))
            setOnClickListener {
                Haptics.tap(this)
                onClick()
            }
        }
        UiHelpers.attachSpringPress(card, 0.97f)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = title
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(LauncherPrefs.primaryTextColor(this@SettingsActivity))
        })
        col.addView(TextView(this).apply {
            text = subtitle
            textSize = 11.5f
            setTextColor(LauncherPrefs.secondaryTextColor(this@SettingsActivity))
        })
        card.addView(col)
        contentCol.addView(card)
    }
}
