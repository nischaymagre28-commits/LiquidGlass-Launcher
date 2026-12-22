package com.liquidglass.launcher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.graphics.Color
import android.graphics.Typeface
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.AlarmClock
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.viewpager2.widget.ViewPager2
import com.liquidglass.launcher.R
import com.liquidglass.launcher.core.AppRepository
import com.liquidglass.launcher.core.Haptics
import com.liquidglass.launcher.core.HomeLayoutStore
import com.liquidglass.launcher.core.PerformanceEngine
import com.liquidglass.launcher.glass.AmbientEffectsView
import com.liquidglass.launcher.glass.GyroParallaxController
import com.liquidglass.launcher.glass.LiquidGlassView
import com.liquidglass.launcher.glass.LiveWallpaperView
import com.liquidglass.launcher.glass.PageTransformers
import com.liquidglass.launcher.model.AppInfo
import com.liquidglass.launcher.model.HomeItem
import com.liquidglass.launcher.model.LauncherPrefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var rootFrame: FrameLayout
    private lateinit var liveWallpaperView: LiveWallpaperView
    private lateinit var ambientEffectsView: AmbientEffectsView
    private lateinit var homeContent: LinearLayout
    private lateinit var viewPager: ViewPager2
    private lateinit var pageDotsRow: LinearLayout
    private lateinit var searchPill: LiquidGlassView
    private lateinit var dockContainer: LiquidGlassView
    private lateinit var dockAppsRow: LinearLayout
    private lateinit var overlayRoot: FrameLayout
    private lateinit var fpsBadge: LiquidGlassView
    private lateinit var fpsText: TextView

    private lateinit var drawerController: AppDrawerController
    private lateinit var folderController: FolderDialogController
    private lateinit var controlPanelController: ControlPanelController
    private lateinit var searchOverlayController: SearchOverlayController

    private var gyroController: GyroParallaxController? = null
    private var fpsMonitor: PerformanceEngine.FpsMonitor? = null
    private lateinit var gestureDetector: GestureDetector

    private var layoutData: HomeLayoutStore.LayoutData = HomeLayoutStore.LayoutData(mutableListOf(mutableListOf()), mutableListOf())
    private var pageAdapter: HomePageAdapter? = null
    private var installedApps: List<AppInfo> = emptyList()

    private val handler = Handler(Looper.getMainLooper())
    private var batteryPct = 100
    private var isCharging = false
    private var statusInsetPx = 0
    private var navInsetPx = 0
    private var contextMenuBackdrop: FrameLayout? = null

    private val clockTick = object : Runnable {
        override fun run() {
            updateClockNow()
            handler.postDelayed(this, 15_000L)
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            if (level >= 0) batteryPct = ((level * 100f) / scale).toInt()
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            updateClockNow()
        }
    }

    private var launcherApps: LauncherApps? = null
    private val launcherAppsCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) = refreshApps()
        override fun onPackageAdded(packageName: String?, user: UserHandle?) = refreshApps()
        override fun onPackageChanged(packageName: String?, user: UserHandle?) = refreshApps()
        override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = refreshApps()
        override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = refreshApps()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // True edge-to-edge transparent window so system wallpaper shows behind Liquid Glass
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        PerformanceEngine.applyPreferredRefreshRate(this)

        buildScene()
        initControllers()
        registerSystemCallbacks()
        setupBackNavigation()

        refreshApps()
        applyVisualSettings()
    }

    private fun buildScene() {
        rootFrame = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.TRANSPARENT)
        }

        // Layer 1: Optional Built-in Liquid Animated Wallpaper (GONE in SYSTEM transparent mode)
        liveWallpaperView = LiveWallpaperView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        rootFrame.addView(liveWallpaperView)

        // Layer 2: Ambient particles (bubbles/starlight/aurora) + Touch Ripples
        ambientEffectsView = AmbientEffectsView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        rootFrame.addView(ambientEffectsView)

        // Layer 3: Main Home content (Pager + Dots + Search Pill + Floating Dock)
        homeContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        viewPager = ViewPager2(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            offscreenPageLimit = 2
            clipChildren = false
            clipToPadding = false
            registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    updatePageDots(position)
                }
            })
        }
        homeContent.addView(viewPager)

        pageDotsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                UiHelpers.dp(this@MainActivity, 18f)
            ).apply {
                bottomMargin = UiHelpers.dp(this@MainActivity, 6f)
            }
        }
        homeContent.addView(pageDotsRow)

        // Floating Liquid Glass Search Pill
        searchPill = LiquidGlassView(this).apply {
            configureGlass(cornerRadiusDp = 24f, emphasized = false, opacityBoost = 4, strokeWidthDp = 1.0f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                UiHelpers.dp(this@MainActivity, 44f)
            ).apply {
                setMargins(
                    UiHelpers.dp(this@MainActivity, 22f),
                    0,
                    UiHelpers.dp(this@MainActivity, 22f),
                    UiHelpers.dp(this@MainActivity, 10f)
                )
            }
            setOnClickListener { searchOverlayController.show() }
        }
        UiHelpers.attachSpringPress(searchPill, 0.95f)
        homeContent.addView(searchPill)

        // Floating Liquid Glass Dock Capsule
        dockContainer = LiquidGlassView(this).apply {
            configureGlass(cornerRadiusDp = 30f, emphasized = true, opacityBoost = 12, strokeWidthDp = 1.25f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                UiHelpers.dp(this@MainActivity, 76f)
            ).apply {
                setMargins(
                    UiHelpers.dp(this@MainActivity, 16f),
                    0,
                    UiHelpers.dp(this@MainActivity, 16f),
                    UiHelpers.dp(this@MainActivity, 8f)
                )
            }
        }
        dockAppsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setPadding(
                UiHelpers.dp(this@MainActivity, 10f),
                0,
                UiHelpers.dp(this@MainActivity, 10f),
                0
            )
        }
        dockContainer.addView(dockAppsRow)
        homeContent.addView(dockContainer)

        rootFrame.addView(homeContent)

        // Layer 4: Optional Live FPS HUD Badge
        fpsBadge = LiquidGlassView(this).apply {
            configureGlass(cornerRadiusDp = 12f, opacityBoost = 18, strokeWidthDp = 0.8f)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply {
                setMargins(0, UiHelpers.dp(this@MainActivity, 44f), UiHelpers.dp(this@MainActivity, 12f), 0)
            }
            setPadding(UiHelpers.dp(this@MainActivity, 8f), UiHelpers.dp(this@MainActivity, 3f), UiHelpers.dp(this@MainActivity, 8f), UiHelpers.dp(this@MainActivity, 3f))
            visibility = View.GONE
        }
        fpsText = TextView(this).apply {
            text = "120 FPS"
            textSize = 10f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#5EEAD4"))
        }
        fpsBadge.addView(fpsText)
        rootFrame.addView(fpsBadge)

        // Layer 5: Modal Overlays (App Drawer, Control Panel, Search, Folders, Context Menu)
        overlayRoot = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        rootFrame.addView(overlayRoot)

        setContentView(rootFrame)

        // Apply system bar insets cleanly (works across notch/punch-hole on Pixel 10a & Realme C83)
        ViewCompat.setOnApplyWindowInsetsListener(rootFrame) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            statusInsetPx = bars.top
            navInsetPx = bars.bottom
            homeContent.setPadding(0, statusInsetPx + UiHelpers.dp(this, 4f), 0, navInsetPx + UiHelpers.dp(this, 6f))
            (fpsBadge.layoutParams as FrameLayout.LayoutParams).topMargin = statusInsetPx + UiHelpers.dp(this, 6f)
            insets
        }
    }

    private fun initControllers() {
        drawerController = AppDrawerController(
            activity = this,
            parentOverlay = overlayRoot,
            onAppClick = { app, view -> UiHelpers.launchApp(this, app, view) },
            onAppLongClick = { app, view -> showAppContextMenu(app, view, null, null, false) },
            onVisibilityChanged = { visible ->
                // Subtle depth zoom behind the frosted drawer sheet
                val targetScale = if (visible) 0.93f else 1f
                val targetAlpha = if (visible) 0.55f else 1f
                homeContent.animate().scaleX(targetScale).scaleY(targetScale).alpha(targetAlpha).setDuration(220).start()
                applyBlurIfEnabled(drawerOpen = visible)
            }
        )

        folderController = FolderDialogController(
            activity = this,
            overlayRoot = overlayRoot,
            onAppClick = { app, view -> UiHelpers.launchApp(this, app, view) },
            onFolderChanged = {
                HomeLayoutStore.save(this, layoutData)
                rebuildHomePages()
            }
        )

        controlPanelController = ControlPanelController(
            activity = this,
            overlayRoot = overlayRoot,
            onOpenSettings = { openSettings() },
            onPresetSwitched = {
                applyVisualSettings()
                rebuildHomePages()
                rebuildDock()
            }
        )

        searchOverlayController = SearchOverlayController(
            activity = this,
            overlayRoot = overlayRoot,
            onAppClick = { app, view -> UiHelpers.launchApp(this, app, view) }
        )

        gyroController = GyroParallaxController(this) { nx, ny ->
            liveWallpaperView.setTilt(nx, ny)
            ambientEffectsView.setTilt(nx, ny)
            dockContainer.setGlintOffset(nx, ny)
            searchPill.setGlintOffset(nx, ny)
            pageAdapter?.updateGlint(nx, ny)

            if (LauncherPrefs.isGyroParallax(this)) {
                val d = resources.displayMetrics.density
                viewPager.translationX = nx * 5f * d
                viewPager.translationY = ny * 3f * d
                dockContainer.translationX = nx * -3f * d
            } else {
                viewPager.translationX = 0f
                viewPager.translationY = 0f
                dockContainer.translationX = 0f
            }
        }

        fpsMonitor = PerformanceEngine.FpsMonitor { fps ->
            fpsText.text = "$fps FPS"
            fpsText.setTextColor(
                when {
                    fps >= 90 -> Color.parseColor("#5EEAD4")
                    fps >= 55 -> Color.parseColor("#60A5FA")
                    else -> Color.parseColor("#FBBF24")
                }
            )
        }

        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (anyOverlayOpen()) return false
                when (LauncherPrefs.getDoubleTapAction(this@MainActivity)) {
                    "panel" -> controlPanelController.show()
                    "drawer" -> drawerController.show()
                    "settings" -> openSettings()
                }
                return true
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null || anyOverlayOpen()) return false
                val dy = e2.y - e1.y
                val dx = e2.x - e1.x
                if (abs(dy) > abs(dx) * 1.25f && abs(dy) > UiHelpers.dpf(this@MainActivity, 52f)) {
                    if (dy < 0 && velocityY < -400f) {
                        // Swipe UP -> App Drawer
                        drawerController.show()
                        return true
                    } else if (dy > 0 && velocityY > 400f) {
                        // Swipe DOWN -> LiquidGlass Quick Control Panel
                        controlPanelController.show()
                        return true
                    }
                }
                return false
            }
        })
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            ambientEffectsView.triggerRipple(ev.rawX, ev.rawY)
        }
        if (!anyOverlayOpen()) {
            gestureDetector.onTouchEvent(ev)
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun anyOverlayOpen(): Boolean {
        return drawerController.isShowing() ||
            folderController.isShowing() ||
            controlPanelController.isShowing() ||
            searchOverlayController.isShowing() ||
            contextMenuBackdrop != null
    }

    private fun registerSystemCallbacks() {
        try {
            val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(batteryReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(batteryReceiver, filter)
            }
        } catch (_: Throwable) {
        }
        try {
            launcherApps = getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            launcherApps?.registerCallback(launcherAppsCallback)
        } catch (_: Throwable) {
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    contextMenuBackdrop != null -> dismissContextMenu()
                    folderController.isShowing() -> folderController.hide()
                    searchOverlayController.isShowing() -> searchOverlayController.hide()
                    controlPanelController.isShowing() -> controlPanelController.hide()
                    drawerController.isShowing() -> drawerController.hide()
                    viewPager.currentItem != 0 -> viewPager.setCurrentItem(0, true)
                }
                // Home launcher intentionally stays on screen on Back press
            }
        })
    }

    private fun refreshApps() {
        AppRepository.loadAppsAsync(this) { apps ->
            installedApps = apps
            drawerController.setApps(apps)
            searchOverlayController.setApps(apps)
            layoutData = HomeLayoutStore.loadOrSeed(this, apps)
            rebuildHomePages()
            rebuildDock()
        }
    }

    private fun applyVisualSettings() {
        PerformanceEngine.applyPreferredRefreshRate(this)

        // Update status/nav bar icon luminance for Light vs Dark Glass themes
        val light = LauncherPrefs.isLightGlass(this) &&
            LauncherPrefs.getWallpaperMode(this) == com.liquidglass.launcher.model.WallpaperMode.PEARL_MIST
        WindowInsetsControllerCompat(window, rootFrame).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }

        liveWallpaperView.refreshMode()
        ambientEffectsView.refreshConfig()
        dockContainer.refreshStyle()
        searchPill.refreshStyle()
        rebuildSearchPillContent()

        viewPager.setPageTransformer(PageTransformers.create(LauncherPrefs.getTransition(this)))

        val showFps = LauncherPrefs.isShowFps(this)
        fpsBadge.visibility = if (showFps) View.VISIBLE else View.GONE
        if (showFps) fpsMonitor?.start() else fpsMonitor?.stop()

        applyBlurIfEnabled(drawerOpen = drawerController.isShowing())
    }

    private fun applyBlurIfEnabled(drawerOpen: Boolean) {
        val wantBlur = LauncherPrefs.isLiveBlur(this) &&
            LauncherPrefs.getPerformanceMode(this) != com.liquidglass.launcher.model.PerformanceMode.TURBO
        val radius = if (wantBlur && drawerOpen) 46 else if (wantBlur) 14 else 0
        PerformanceEngine.applyWindowBlur(this, radius > 0, radius)
    }

    private fun rebuildSearchPillContent() {
        searchPill.removeAllViews()
        val primary = LauncherPrefs.primaryTextColor(this)
        val secondary = LauncherPrefs.secondaryTextColor(this)
        val accent = UiHelpers.accentColor(this)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(UiHelpers.dp(this@MainActivity, 16f), 0, UiHelpers.dp(this@MainActivity, 8f), 0)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        row.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_search)
            setColorFilter(accent)
            layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(this@MainActivity, 18f), UiHelpers.dp(this@MainActivity, 18f))
        })
        row.addView(TextView(this).apply {
            text = getString(R.string.search_hint)
            textSize = 13.5f
            setTextColor(secondary)
            setPadding(UiHelpers.dp(this@MainActivity, 10f), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val settingsShortcut = ImageView(this).apply {
            setImageResource(R.drawable.ic_sparkles)
            setColorFilter(primary)
            val p = UiHelpers.dp(this@MainActivity, 6f)
            setPadding(p, p, p, p)
            layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(this@MainActivity, 32f), UiHelpers.dp(this@MainActivity, 32f))
            setOnClickListener { openSettings() }
        }
        row.addView(settingsShortcut)
        searchPill.addView(row)
    }

    private fun rebuildHomePages() {
        pageAdapter?.clearRefs()
        val adapter = HomePageAdapter(
            pages = layoutData.pages,
            onAppClick = { app, view -> UiHelpers.launchApp(this, app, view) },
            onAppLongClick = { app, view, pageIdx, item ->
                showAppContextMenu(app, view, pageIdx, item, false)
            },
            onFolderClick = { folder, _, _ -> folderController.show(folder) },
            onQuickAction = { action -> handleQuickAction(action) },
            onClockClick = { openClockApp() },
            onEmptyLongClick = { showHomeMenu() }
        )
        adapter.batteryPercent = batteryPct
        adapter.isCharging = isCharging
        pageAdapter = adapter
        val cur = viewPager.currentItem.coerceIn(0, (layoutData.pages.size - 1).coerceAtLeast(0))
        viewPager.adapter = adapter
        viewPager.setCurrentItem(cur, false)
        viewPager.setPageTransformer(PageTransformers.create(LauncherPrefs.getTransition(this)))
        updatePageDots(cur)
        updateClockNow()
    }

    private fun rebuildDock() {
        dockAppsRow.removeAllViews()
        val iconPx = UiHelpers.dp(this, (LauncherPrefs.getIconSizeDp(this) - 2).coerceIn(42, 56).toFloat())
        val primary = LauncherPrefs.primaryTextColor(this)
        val accent = UiHelpers.accentColor(this)

        layoutData.dock.take(4).forEach { key ->
            val app = AppRepository.findByKey(key) ?: return@forEach
            val wrap = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            }
            val iv = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(iconPx, iconPx, Gravity.CENTER)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            AppRepository.loadIconAsync(this, app, iconPx) { bmp ->
                if (bmp != null) iv.setImageBitmap(bmp)
            }
            wrap.addView(iv)
            UiHelpers.attachSpringPress(wrap, 0.85f)
            wrap.setOnClickListener { UiHelpers.launchApp(this, app, iv) }
            wrap.setOnLongClickListener {
                showAppContextMenu(app, wrap, null, null, true)
                true
            }
            dockAppsRow.addView(wrap)
        }

        // App Drawer Liquid Glass Orb Button
        val drawerWrap = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }
        val drawerOrb = LiquidGlassView(this).apply {
            configureGlass(cornerRadiusDp = 26f, emphasized = true, opacityBoost = 22, strokeWidthDp = 1.25f)
            layoutParams = FrameLayout.LayoutParams(iconPx, iconPx, Gravity.CENTER)
        }
        drawerOrb.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_drawer)
            setColorFilter(if (LauncherPrefs.isLightGlass(this@MainActivity)) primary else accent)
            layoutParams = FrameLayout.LayoutParams(
                UiHelpers.dp(this@MainActivity, 24f),
                UiHelpers.dp(this@MainActivity, 24f),
                Gravity.CENTER
            )
        })
        drawerWrap.addView(drawerOrb)
        UiHelpers.attachSpringPress(drawerWrap, 0.85f)
        drawerWrap.setOnClickListener { drawerController.show() }
        dockAppsRow.addView(drawerWrap)
    }

    private fun updatePageDots(selected: Int) {
        pageDotsRow.removeAllViews()
        val count = layoutData.pages.size
        if (count <= 1) return
        val accent = UiHelpers.accentColor(this)
        val dim = if (LauncherPrefs.isLightGlass(this)) 0x440F172A else 0x55FFFFFF
        for (i in 0 until count) {
            val active = i == selected
            val dot = View(this).apply {
                val w = UiHelpers.dp(this@MainActivity, if (active) 18f else 6f)
                val h = UiHelpers.dp(this@MainActivity, 6f)
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                    cornerRadius = h / 2f
                    setColor(if (active) accent else dim)
                }
                layoutParams = LinearLayout.LayoutParams(w, h).apply {
                    setMargins(UiHelpers.dp(this@MainActivity, 3f), 0, UiHelpers.dp(this@MainActivity, 3f), 0)
                }
            }
            pageDotsRow.addView(dot)
        }
    }

    private fun handleQuickAction(action: String) {
        Haptics.tap(rootFrame)
        when (action) {
            "wifi" -> controlPanelController.show()
            "torch" -> controlPanelController.toggleTorchDirect()
            "boost" -> {
                val freedKb = PerformanceEngine.trimAndOptimize()
                val ram = PerformanceEngine.getRamStats(this)
                Toast.makeText(this, "Lag-Fix Trim: ${freedKb}KB • ${ram.availMb}MB RAM free", Toast.LENGTH_SHORT).show()
                updateClockNow()
            }
            "wall" -> {
                // Cycle glass theme quickly for instant delight!
                val themes = com.liquidglass.launcher.model.GlassTheme.values()
                val next = themes[(LauncherPrefs.getGlassTheme(this).ordinal + 1) % themes.size]
                LauncherPrefs.setGlassTheme(this, next)
                Toast.makeText(this, "Glass: ${next.label}", Toast.LENGTH_SHORT).show()
                applyVisualSettings()
                rebuildHomePages()
                rebuildDock()
            }
            "settings" -> openSettings()
        }
    }

    private fun openClockApp() {
        try {
            startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
        } catch (_: Throwable) {
            val clock = installedApps.firstOrNull { it.label.lowercase().contains("clock") }
            if (clock != null) UiHelpers.launchApp(this, clock, null)
        }
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    private fun updateClockNow() {
        val now = Date()
        val time = SimpleDateFormat("hh:mm", Locale.getDefault()).format(now)
        val date = SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(now)
        pageAdapter?.updateClock(this, time, date, batteryPct, isCharging)
    }

    private fun showAppContextMenu(
        app: AppInfo,
        anchor: View,
        pageIdx: Int?,
        homeItem: HomeItem.AppShortcut?,
        fromDock: Boolean
    ) {
        dismissContextMenu()
        Haptics.heavy(anchor)
        val primary = LauncherPrefs.primaryTextColor(this)
        val accent = UiHelpers.accentColor(this)

        val bg = FrameLayout(this).apply {
            setBackgroundColor(0x66000000)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isClickable = true
            setOnClickListener { dismissContextMenu() }
        }

        val card = LiquidGlassView(this).apply {
            configureGlass(cornerRadiusDp = 26f, emphasized = true, opacityBoost = 28, strokeWidthDp = 1.25f)
            layoutParams = FrameLayout.LayoutParams(
                UiHelpers.dp(this@MainActivity, 270f),
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            setPadding(UiHelpers.dp(this@MainActivity, 14f), UiHelpers.dp(this@MainActivity, 14f), UiHelpers.dp(this@MainActivity, 14f), UiHelpers.dp(this@MainActivity, 12f))
            isClickable = true
        }

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = app.label
            textSize = 17f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(accent)
            setPadding(UiHelpers.dp(this@MainActivity, 10f), UiHelpers.dp(this@MainActivity, 2f), UiHelpers.dp(this@MainActivity, 10f), UiHelpers.dp(this@MainActivity, 10f))
        })

        fun addOption(label: String, color: Int = primary, action: () -> Unit) {
            val tv = TextView(this).apply {
                text = label
                textSize = 14.5f
                setTextColor(color)
                setPadding(UiHelpers.dp(this@MainActivity, 12f), UiHelpers.dp(this@MainActivity, 12f), UiHelpers.dp(this@MainActivity, 12f), UiHelpers.dp(this@MainActivity, 12f))
                setOnClickListener {
                    dismissContextMenu()
                    action()
                }
            }
            col.addView(tv)
        }

        addOption("Open App") { UiHelpers.launchApp(this, app, anchor) }
        if (pageIdx != null && homeItem != null) {
            addOption("Remove from Home") {
                layoutData.pages[pageIdx].remove(homeItem)
                HomeLayoutStore.save(this, layoutData)
                rebuildHomePages()
            }
        } else if (fromDock) {
            addOption("Remove from Dock") {
                layoutData.dock.remove(app.componentKey)
                HomeLayoutStore.save(this, layoutData)
                rebuildDock()
            }
        } else {
            addOption("Add to Home Screen") {
                val targetPage = layoutData.pages.lastIndex.coerceAtLeast(0)
                layoutData.pages[targetPage].add(HomeItem.AppShortcut(UUID.randomUUID().toString(), app.componentKey))
                HomeLayoutStore.save(this, layoutData)
                rebuildHomePages()
                Toast.makeText(this, "Added to Page ${targetPage + 1}", Toast.LENGTH_SHORT).show()
            }
            if (layoutData.dock.size < 4 && app.componentKey !in layoutData.dock) {
                addOption("Pin to Dock") {
                    layoutData.dock.add(app.componentKey)
                    HomeLayoutStore.save(this, layoutData)
                    rebuildDock()
                }
            }
        }
        addOption("Hide from Drawer") {
            val h = HomeLayoutStore.getHiddenApps(this)
            h.add(app.componentKey)
            HomeLayoutStore.setHiddenApps(this, h)
            Toast.makeText(this, "${app.label} hidden (manage in Settings)", Toast.LENGTH_SHORT).show()
        }
        addOption("App Info") { UiHelpers.openAppInfo(this, app.packageName) }
        if (!app.isSystemApp) {
            addOption("Uninstall", Color.parseColor("#F87171")) { UiHelpers.requestUninstall(this, app.packageName) }
        }

        card.addView(col)
        bg.addView(card)
        overlayRoot.addView(bg)
        contextMenuBackdrop = bg

        card.scaleX = 0.85f
        card.scaleY = 0.85f
        card.animate().scaleX(1f).scaleY(1f).setDuration(200).setInterpolator(OvershootInterpolator(1.8f)).start()
    }

    private fun showHomeMenu() {
        dismissContextMenu()
        Haptics.heavy(rootFrame)
        val primary = LauncherPrefs.primaryTextColor(this)
        val accent = UiHelpers.accentColor(this)

        val bg = FrameLayout(this).apply {
            setBackgroundColor(0x66000000)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isClickable = true
            setOnClickListener { dismissContextMenu() }
        }

        val card = LiquidGlassView(this).apply {
            configureGlass(cornerRadiusDp = 28f, emphasized = true, opacityBoost = 28, strokeWidthDp = 1.25f)
            layoutParams = FrameLayout.LayoutParams(
                UiHelpers.dp(this@MainActivity, 280f),
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            setPadding(UiHelpers.dp(this@MainActivity, 16f), UiHelpers.dp(this@MainActivity, 16f), UiHelpers.dp(this@MainActivity, 16f), UiHelpers.dp(this@MainActivity, 14f))
            isClickable = true
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = "LiquidGlass Home"
            textSize = 18f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(accent)
            setPadding(UiHelpers.dp(this@MainActivity, 10f), 0, 0, UiHelpers.dp(this@MainActivity, 8f))
        })

        fun addRow(label: String, action: () -> Unit) {
            col.addView(TextView(this).apply {
                text = label
                textSize = 15f
                setTextColor(primary)
                setPadding(UiHelpers.dp(this@MainActivity, 12f), UiHelpers.dp(this@MainActivity, 12f), UiHelpers.dp(this@MainActivity, 12f), UiHelpers.dp(this@MainActivity, 12f))
                setOnClickListener {
                    dismissContextMenu()
                    action()
                }
            })
        }

        addRow("⚙  Launcher Settings & Effects") { openSettings() }
        addRow("🖼  Change Phone Wallpaper") { UiHelpers.openSystemWallpaperPicker(this) }
        addRow("🎛  Open Quick Control Panel") { controlPanelController.show() }
        addRow("➕  Add Blank Home Page") {
            layoutData.pages.add(mutableListOf())
            HomeLayoutStore.save(this, layoutData)
            rebuildHomePages()
            viewPager.setCurrentItem(layoutData.pages.lastIndex, true)
        }
        addRow("↻  Reset Home Layout") {
            HomeLayoutStore.reset(this)
            layoutData = HomeLayoutStore.loadOrSeed(this, installedApps)
            rebuildHomePages()
            rebuildDock()
            Toast.makeText(this, "Layout reset to default", Toast.LENGTH_SHORT).show()
        }

        card.addView(col)
        bg.addView(card)
        overlayRoot.addView(bg)
        contextMenuBackdrop = bg
    }

    private fun dismissContextMenu() {
        val bg = contextMenuBackdrop ?: return
        contextMenuBackdrop = null
        overlayRoot.removeView(bg)
    }

    override fun onResume() {
        super.onResume()
        applyVisualSettings()
        if (installedApps.isNotEmpty()) {
            rebuildHomePages()
            rebuildDock()
        }
        liveWallpaperView.setRunning(true)
        ambientEffectsView.setRunning(true)
        gyroController?.start()
        if (LauncherPrefs.isShowFps(this)) fpsMonitor?.start()
        handler.removeCallbacks(clockTick)
        handler.post(clockTick)
    }

    override fun onPause() {
        super.onPause()
        liveWallpaperView.setRunning(false)
        ambientEffectsView.setRunning(false)
        gyroController?.stop()
        fpsMonitor?.stop()
        handler.removeCallbacks(clockTick)
    }

    override fun onDestroy() {
        super.onDestroy()
        try { unregisterReceiver(batteryReceiver) } catch (_: Throwable) {}
        try { launcherApps?.unregisterCallback(launcherAppsCallback) } catch (_: Throwable) {}
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (Intent.ACTION_MAIN == intent.action) {
            // Pressing Home button smoothly collapses overlays and returns to Page 0
            dismissContextMenu()
            folderController.hide()
            searchOverlayController.hide()
            controlPanelController.hide()
            drawerController.hide()
            viewPager.setCurrentItem(0, true)
        }
    }
}
