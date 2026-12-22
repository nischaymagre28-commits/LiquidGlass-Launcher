package com.liquidglass.launcher.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.liquidglass.launcher.R
import com.liquidglass.launcher.core.AppRepository
import com.liquidglass.launcher.core.PerformanceEngine
import com.liquidglass.launcher.glass.LiquidGlassView
import com.liquidglass.launcher.model.AppInfo
import com.liquidglass.launcher.model.HomeItem
import com.liquidglass.launcher.model.LauncherPrefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HomePageAdapter(
    private val pages: List<MutableList<HomeItem>>,
    private val onAppClick: (AppInfo, View) -> Unit,
    private val onAppLongClick: (AppInfo, View, Int, HomeItem.AppShortcut) -> Unit,
    private val onFolderClick: (HomeItem.Folder, View, Int) -> Unit,
    private val onQuickAction: (String) -> Unit,
    private val onClockClick: () -> Unit,
    private val onEmptyLongClick: () -> Unit
) : RecyclerView.Adapter<HomePageAdapter.PageVH>() {

    var batteryPercent: Int = 100
    var isCharging: Boolean = false
    var currentTimeText: String = ""
    var currentDateText: String = ""

    private val activeGlassWidgets = ArrayList<LiquidGlassView>()
    private val clockRefs = ArrayList<ClockRefs>()

    private data class ClockRefs(
        val timeTv: TextView,
        val dateTv: TextView,
        val statusTv: TextView
    )

    override fun getItemCount(): Int = pages.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageVH {
        val root = LinearLayout(parent.context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(
                UiHelpers.dp(context, 14f),
                UiHelpers.dp(context, 6f),
                UiHelpers.dp(context, 14f),
                UiHelpers.dp(context, 4f)
            )
        }
        return PageVH(root)
    }

    override fun onBindViewHolder(holder: PageVH, position: Int) {
        val ctx = holder.root.context
        holder.root.removeAllViews()
        holder.root.setOnLongClickListener {
            onEmptyLongClick()
            true
        }

        val primaryText = LauncherPrefs.primaryTextColor(ctx)
        val secondaryText = LauncherPrefs.secondaryTextColor(ctx)
        val cols = LauncherPrefs.getGridCols(ctx)
        val showLabels = LauncherPrefs.isShowLabels(ctx)
        val iconDp = LauncherPrefs.getIconSizeDp(ctx).toFloat()
        val iconPx = UiHelpers.dp(ctx, iconDp)

        // Page 0 header: Sleek Liquid Glass Clock Widget + Quick Toggle Bar
        if (position == 0 && LauncherPrefs.isShowClock(ctx)) {
            val clockCard = buildClockCard(ctx, primaryText, secondaryText)
            holder.root.addView(clockCard)
        }
        if (position == 0 && LauncherPrefs.isShowQuickBar(ctx)) {
            val quickBar = buildQuickToggleBar(ctx, primaryText)
            holder.root.addView(quickBar)
        }

        // App Grid for this page
        val items = pages[position]
        val grid = GridLayout(ctx).apply {
            columnCount = cols
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply {
                topMargin = UiHelpers.dp(ctx, if (position == 0) 10f else 18f)
            }
            useDefaultMargins = false
        }

        for (item in items) {
            val cell = when (item) {
                is HomeItem.AppShortcut -> {
                    val app = AppRepository.findByKey(item.componentKey) ?: continue
                    buildAppCell(ctx, app, iconPx, showLabels, primaryText) { view ->
                        onAppLongClick(app, view, position, item)
                    }
                }
                is HomeItem.Folder -> {
                    buildFolderCell(ctx, item, iconPx, showLabels, primaryText, position)
                }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                topMargin = UiHelpers.dp(ctx, 8f)
                bottomMargin = UiHelpers.dp(ctx, 10f)
            }
            cell.layoutParams = lp
            grid.addView(cell)
        }

        holder.root.addView(grid)
    }

    private fun buildClockCard(ctx: Context, primaryText: Int, secondaryText: Int): View {
        val card = LiquidGlassView(ctx).apply {
            configureGlass(cornerRadiusDp = 28f, emphasized = true, opacityBoost = 4, strokeWidthDp = 1.2f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = UiHelpers.dp(ctx, 4f)
            }
            setPadding(
                UiHelpers.dp(ctx, 20f),
                UiHelpers.dp(ctx, 16f),
                UiHelpers.dp(ctx, 20f),
                UiHelpers.dp(ctx, 16f)
            )
            setOnClickListener { onClockClick() }
        }
        UiHelpers.attachSpringPress(card, 0.97f)
        activeGlassWidgets.add(card)

        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val left = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val timeTv = TextView(ctx).apply {
            text = currentTimeText.ifEmpty { SimpleDateFormat("hh:mm", Locale.getDefault()).format(Date()) }
            textSize = 46f
            typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
            setTextColor(primaryText)
            letterSpacing = -0.02f
            includeFontPadding = false
            setShadowLayer(8f, 0f, 2f, 0x33000000)
        }

        val dateTv = TextView(ctx).apply {
            text = currentDateText.ifEmpty { SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(Date()) }
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(secondaryText)
            setPadding(UiHelpers.dp(ctx, 2f), UiHelpers.dp(ctx, 2f), 0, 0)
        }

        left.addView(timeTv)
        left.addView(dateTv)

        val right = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }

        val badgeGlass = LiquidGlassView(ctx).apply {
            configureGlass(cornerRadiusDp = 16f, opacityBoost = 8, strokeWidthDp = 0.8f)
            setPadding(
                UiHelpers.dp(ctx, 11f),
                UiHelpers.dp(ctx, 6f),
                UiHelpers.dp(ctx, 11f),
                UiHelpers.dp(ctx, 6f)
            )
        }
        activeGlassWidgets.add(badgeGlass)

        val ram = PerformanceEngine.getRamStats(ctx)
        val statusTv = TextView(ctx).apply {
            val bolt = if (isCharging) "⚡ " else ""
            text = "${bolt}${batteryPercent}%\n${ram.availMb / 1024f} GB free".let {
                val gb = String.format(Locale.US, "%.1f", ram.availMb / 1024f)
                "${bolt}${batteryPercent}% • ${gb}G"
            }
            textSize = 11.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(primaryText)
            gravity = Gravity.CENTER
        }
        badgeGlass.addView(statusTv)

        val hintTv = TextView(ctx).apply {
            text = LauncherPrefs.getPerformanceMode(ctx).let {
                when (it) {
                    com.liquidglass.launcher.model.PerformanceMode.ULTRA -> "Ultra Liquid"
                    com.liquidglass.launcher.model.PerformanceMode.BALANCED -> "Balanced"
                    com.liquidglass.launcher.model.PerformanceMode.TURBO -> "144Hz Turbo"
                }
            }
            textSize = 10.5f
            setTextColor(UiHelpers.accentColor(ctx))
            setPadding(0, UiHelpers.dp(ctx, 5f), UiHelpers.dp(ctx, 2f), 0)
        }

        right.addView(badgeGlass)
        right.addView(hintTv)

        row.addView(left)
        row.addView(right)
        card.addView(row)

        clockRefs.add(ClockRefs(timeTv, dateTv, statusTv))
        return card
    }

    private fun buildQuickToggleBar(ctx: Context, primaryText: Int): View {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = UiHelpers.dp(ctx, 10f)
            }
        }

        val actions = listOf(
            Triple("wifi", R.drawable.ic_wifi, "Wi-Fi"),
            Triple("torch", R.drawable.ic_flashlight, "Torch"),
            Triple("boost", R.drawable.ic_bolt, "Smooth"),
            Triple("wall", R.drawable.ic_wallpaper, "Glass"),
            Triple("settings", R.drawable.ic_settings, "Prefs")
        )

        actions.forEachIndexed { idx, (key, iconRes, label) ->
            val pill = LiquidGlassView(ctx).apply {
                configureGlass(cornerRadiusDp = 18f, opacityBoost = 2, strokeWidthDp = 0.9f)
                layoutParams = LinearLayout.LayoutParams(0, UiHelpers.dp(ctx, 48f), 1f).apply {
                    if (idx > 0) leftMargin = UiHelpers.dp(ctx, 7f)
                }
                setOnClickListener { onQuickAction(key) }
            }
            UiHelpers.attachSpringPress(pill, 0.92f)
            activeGlassWidgets.add(pill)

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
                setColorFilter(primaryText)
                layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(ctx, 18f), UiHelpers.dp(ctx, 18f))
            }
            val tv = TextView(ctx).apply {
                text = label
                textSize = 9.5f
                setTextColor(primaryText)
                alpha = 0.85f
                setPadding(0, UiHelpers.dp(ctx, 2f), 0, 0)
            }
            inner.addView(iv)
            inner.addView(tv)
            pill.addView(inner)
            row.addView(pill)
        }
        return row
    }

    private fun buildAppCell(
        ctx: Context,
        app: AppInfo,
        iconPx: Int,
        showLabel: Boolean,
        labelColor: Int,
        onLong: (View) -> Unit
    ): View {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(UiHelpers.dp(ctx, 4f), UiHelpers.dp(ctx, 4f), UiHelpers.dp(ctx, 4f), UiHelpers.dp(ctx, 4f))
        }
        val iv = ImageView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        box.addView(iv)

        if (showLabel) {
            val tv = TextView(ctx).apply {
                text = app.label
                textSize = 11.5f
                setTextColor(labelColor)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setShadowLayer(6f, 0f, 1.5f, 0x99000000.toInt())
                setPadding(0, UiHelpers.dp(ctx, 5f), 0, 0)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            box.addView(tv)
        }

        // Immediate cache hit or smooth async decode
        val cached = AppRepository.getIcon(ctx, app, iconPx)
        if (cached != null) {
            iv.setImageBitmap(cached)
        } else {
            AppRepository.loadIconAsync(ctx, app, iconPx) { bmp ->
                if (bmp != null) iv.setImageBitmap(bmp)
            }
        }

        UiHelpers.attachSpringPress(box, 0.88f)
        box.setOnClickListener { onAppClick(app, iv) }
        box.setOnLongClickListener {
            onLong(box)
            true
        }
        return box
    }

    private fun buildFolderCell(
        ctx: Context,
        folder: HomeItem.Folder,
        iconPx: Int,
        showLabel: Boolean,
        labelColor: Int,
        pageIndex: Int
    ): View {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(UiHelpers.dp(ctx, 4f), UiHelpers.dp(ctx, 4f), UiHelpers.dp(ctx, 4f), UiHelpers.dp(ctx, 4f))
        }

        val folderGlass = LiquidGlassView(ctx).apply {
            configureGlass(cornerRadiusDp = 18f, emphasized = true, opacityBoost = 10, strokeWidthDp = 1.1f)
            layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
            val pad = UiHelpers.dp(ctx, 6f)
            setPadding(pad, pad, pad, pad)
        }
        activeGlassWidgets.add(folderGlass)

        val miniGrid = GridLayout(ctx).apply {
            columnCount = 2
            rowCount = 2
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        val miniSize = ((iconPx - UiHelpers.dp(ctx, 18f)) / 2).coerceAtLeast(16)
        folder.appKeys.take(4).forEach { key ->
            val app = AppRepository.findByKey(key) ?: return@forEach
            val miv = ImageView(ctx).apply {
                layoutParams = GridLayout.LayoutParams().apply {
                    width = miniSize
                    height = miniSize
                    setMargins(UiHelpers.dp(ctx, 1.5f), UiHelpers.dp(ctx, 1.5f), UiHelpers.dp(ctx, 1.5f), UiHelpers.dp(ctx, 1.5f))
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            AppRepository.loadIconAsync(ctx, app, miniSize) { bmp ->
                if (bmp != null) miv.setImageBitmap(bmp)
            }
            miniGrid.addView(miv)
        }
        folderGlass.addView(miniGrid)
        box.addView(folderGlass)

        if (showLabel) {
            val tv = TextView(ctx).apply {
                text = folder.name
                textSize = 11.5f
                setTextColor(labelColor)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setShadowLayer(6f, 0f, 1.5f, 0x99000000.toInt())
                setPadding(0, UiHelpers.dp(ctx, 5f), 0, 0)
            }
            box.addView(tv)
        }

        UiHelpers.attachSpringPress(box, 0.89f)
        box.setOnClickListener { onFolderClick(folder, folderGlass, pageIndex) }
        return box
    }

    @SuppressLint("SetTextI18n")
    fun updateClock(ctx: Context, time: String, date: String, battery: Int, charging: Boolean) {
        currentTimeText = time
        currentDateText = date
        batteryPercent = battery
        isCharging = charging
        val ram = PerformanceEngine.getRamStats(ctx)
        val gb = String.format(Locale.US, "%.1f", ram.availMb / 1024f)
        val bolt = if (charging) "⚡ " else ""
        val status = "${bolt}${battery}% • ${gb}G"

        val it = clockRefs.iterator()
        while (it.hasNext()) {
            val ref = it.next()
            if (!ref.timeTv.isAttachedToWindow) {
                it.remove()
                continue
            }
            ref.timeTv.text = time
            ref.dateTv.text = date
            ref.statusTv.text = status
        }
    }

    fun updateGlint(nx: Float, ny: Float) {
        val it = activeGlassWidgets.iterator()
        while (it.hasNext()) {
            val g = it.next()
            if (!g.isAttachedToWindow) {
                it.remove()
                continue
            }
            g.setGlintOffset(nx, ny)
        }
    }

    fun clearRefs() {
        activeGlassWidgets.clear()
        clockRefs.clear()
    }

    class PageVH(val root: LinearLayout) : RecyclerView.ViewHolder(root)
}
